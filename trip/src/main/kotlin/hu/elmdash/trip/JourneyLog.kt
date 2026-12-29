package hu.elmdash.trip

import hu.elmdash.obd.Pid
import hu.elmdash.obd.Telemetry
import java.util.UUID

const val KALOS_TANK_LITERS = 45.0
const val JOURNEY_DISCONNECT_MS = 180_000L

data class TankEstimate(
    val capacityLiters: Double = KALOS_TANK_LITERS,
    val fullAtMs: Long? = null,
    val consumedLiters: Double = 0.0,
    val hasGaps: Boolean = false,
    val containsEstimate: Boolean = false,
    val learnedFactor: Double = 1.0,
    val learningSamples: Int = 0,
    val addedLiters: Double = 0.0
) {
    init { require(capacityLiters.isFinite() && capacityLiters > 0); require(consumedLiters.isFinite() && consumedLiters >= 0) }
    // Raw consumption remains unchanged for calibration; reserve affects display only.
    val reserveLiters: Double get() = if (fullAtMs == null) 0.0 else
        (if (hasGaps) 4.5 else 2.0) + consumedLiters * learnedFactor * 0.05
    val remainingLiters: Double? get() = fullAtMs?.let {
        (capacityLiters + addedLiters - consumedLiters * learnedFactor - reserveLiters).coerceIn(0.0, capacityLiters)
    }
    val percent: Double? get() = remainingLiters?.let { it * 100 / capacityLiters }
}

enum class JourneyEnd(val label: String) {
    STOPPED("Mérés leállítva"), ENGINE_OFF("Motor leállt"), ENGINE_RESTART("Új motorindítás"),
    CONNECTION_LOST("Tartós kapcsolatvesztés"), APP_RESTART("Alkalmazás megszakadt"),
    RESET("Új mérés / beállítás")
}

data class JourneyStats(
    val speedSeconds: Double = 0.0, val movingSeconds: Double = 0.0,
    val idleSeconds: Double = 0.0, val idleFuelLiters: Double = 0.0,
    val maxSpeed: Double? = null, val maxRpm: Double? = null,
    val minCoolant: Double? = null, val maxCoolant: Double? = null,
    val loadIntegral: Double = 0.0, val loadSeconds: Double = 0.0,
    val minVoltage: Double? = null, val maxVoltage: Double? = null,
    val minIat: Double? = null, val maxIat: Double? = null,
    val engine: EngineMeasurements = EngineMeasurements()
) { val averageLoad: Double? get() = if (loadSeconds > 0) loadIntegral / loadSeconds else null }

data class JourneyRecord(
    val id: String, val startedAtMs: Long, val updatedAtMs: Long,
    val endedAtMs: Long? = null, val end: JourneyEnd? = null,
    val summary: TripSummary = TripSummary(), val stats: JourneyStats = JourneyStats(),
    val sources: Set<FuelSource> = emptySet(), val profile: String = "",
    val petrolPrice: PetrolPrice? = null
) {
    val estimatedCostHuf: Double? get() = petrolPrice?.takeIf { sources.isNotEmpty() }?.let { summary.fuelLiters * it.hufPerLiter }
    val durationSeconds: Double get() = ((endedAtMs ?: updatedAtMs) - startedAtMs).coerceAtLeast(0) / 1000.0
    val averageSpeed: Double? get() = if (stats.speedSeconds > 0) summary.distanceKm * 3600 / stats.speedSeconds else null
}

data class FullRefill(
    val id: String, val atMs: Long, val pumpedLiters: Double? = null,
    val previousConsumedLiters: Double? = null, val previousHasGaps: Boolean = false,
    val totalPaidHuf: Double? = null, val fuelName: String? = null, val receiptPhoto: String? = null,
    val isFull: Boolean = true, val cyclePumpedLiters: Double? = null, val station: String? = null
) {
    /** Positive error means the app underestimated consumption. Never auto-calibrate a gap. */
    val differenceLiters: Double? get() = (cyclePumpedLiters ?: pumpedLiters)?.takeIf { isFull }?.let { actual -> previousConsumedLiters?.let { actual - it } }
    val differencePercent: Double? get() = differenceLiters?.let { difference ->
        previousConsumedLiters?.takeIf { it > 0 }?.let { difference * 100 / it }
    }
    val suggestedMultiplier: Double? get() = if (previousHasGaps || !isFull) null else (cyclePumpedLiters ?: pumpedLiters)?.let { actual ->
        previousConsumedLiters?.takeIf { it > 0 }?.let { actual / it }
    }
    val hufPerLiter: Double? get() = totalPaidHuf?.let { total -> pumpedLiters?.takeIf { it > 0 }?.let { total / it } }
}

data class JourneyLogState(
    val tank: TankEstimate = TankEstimate(), val journeys: List<JourneyRecord> = emptyList(),
    val refills: List<FullRefill> = emptyList(), val active: JourneyRecord? = null
)

/** Real observations only. Persist one snapshot for both trip and tank so a restart cannot double debit fuel. */
class JourneyLog(initial: JourneyLogState = JourneyLogState(), private val id: () -> String = { UUID.randomUUID().toString() }) {
    var state = initial; private set
    private var computer = TripComputer()
    private var sampler = EngineSampler()
    private data class Point(val at: Long, val rpm: Double?, val speed: Double?, val rate: Double?, val load: Double?)
    private var previous: Point? = null
    private var previousTank: Point? = null
    private var lastRpmAt: Long? = null
    private var stoppedAt: Long? = null

    init {
        // A checkpoint contains totals, never enough evidence to bridge a dead process or reboot.
        initial.active?.let {
            state = initial.copy(active = null, tank = initial.tank.copy(hasGaps = initial.tank.fullAtMs != null || initial.tank.hasGaps),
                journeys = (listOf(it.copy(endedAtMs = it.updatedAtMs, end = JourneyEnd.APP_RESTART,
                    summary = it.summary.copy(hasGaps = true))) + initial.journeys.filterNot { j -> j.id == it.id }).take(200))
        }
    }

    /** Explicit user-requested backfill: only missing prices, never rewrite a known historical price. */
    fun backfillMissingPrices(price: PetrolPrice) {
        if (price.cached) return
        state = state.copy(journeys = state.journeys.map { record ->
            if (record.petrolPrice == null) record.copy(petrolPrice = price.copy(appliedAfterStart = true)) else record
        })
    }

    fun attachPetrolPrice(journeyId: String, price: PetrolPrice) {
        val active = state.active ?: return
        if (active.id == journeyId && active.petrolPrice == null) state = state.copy(active = active.copy(petrolPrice = price))
    }

    fun resetTankLearning() {
        state = state.copy(tank = state.tank.copy(learnedFactor = 1.0, learningSamples = 0,
            hasGaps = state.tank.fullAtMs != null || state.tank.hasGaps))
    }

    fun partialTank(atMs: Long, liters: Double, paid: Double?, name: String?, photo: String?, station: String? = null) {
        require(liters.isFinite() && liters > 0 && liters <= state.tank.capacityLiters)
        require(paid == null || (paid.isFinite() && paid > 0 && paid / liters in 200.0..2000.0))
        val old = state.tank
        val refill = FullRefill(id(), atMs, liters, totalPaidHuf=paid, fuelName=name,
            receiptPhoto=photo, isFull=false, station=station?.trim()?.take(240)?.takeIf { it.isNotBlank() })
        state = state.copy(tank=old.copy(addedLiters=old.addedLiters+liters),
            refills=(listOf(refill)+state.refills).take(100))
        previousTank = null
    }

    fun fullTank(atMs: Long, pumpedLiters: Double? = null, totalPaidHuf: Double? = null, fuelName: String? = null, receiptPhoto: String? = null, station: String? = null) {
        require(pumpedLiters == null || (pumpedLiters.isFinite() && pumpedLiters > 0 && pumpedLiters <= state.tank.capacityLiters))
        require(totalPaidHuf == null || (totalPaidHuf.isFinite() && totalPaidHuf > 0 && pumpedLiters != null && totalPaidHuf / pumpedLiters in 200.0..2000.0))
        val old = state.tank
        val refill = FullRefill(id(), atMs, pumpedLiters, old.fullAtMs?.let { old.consumedLiters }, old.hasGaps, totalPaidHuf, fuelName?.trim()?.take(120)?.takeIf { it.isNotBlank() }, receiptPhoto, cyclePumpedLiters=pumpedLiters?.let { it + old.addedLiters }, station=station?.trim()?.take(240)?.takeIf { it.isNotBlank() })
        val ratio = refill.suggestedMultiplier
        // Small top-ups and extreme discrepancies are not reliable calibration evidence.
        val eligible = old.fullAtMs != null && !old.hasGaps &&
            old.consumedLiters >= 10 && pumpedLiters != null && pumpedLiters >= 10 &&
            ratio != null && ratio.isFinite() && ratio in 0.5..2.0
        // One-sided learning: never reduce the safety correction from a single optimistic refill.
        val factor = if (eligible) maxOf(old.learnedFactor, ratio!!) else old.learnedFactor
        state = state.copy(tank = TankEstimate(old.capacityLiters, atMs,
            learnedFactor = factor, learningSamples = old.learningSamples + if (eligible) 1 else 0),
            refills = (listOf(refill) + state.refills).take(100))
        previousTank = null // Do not debit the part of an interval before the new full-tank anchor.
    }

    private fun latestRefillPrice(): PetrolPrice? = state.refills.firstOrNull { it.hufPerLiter != null }?.let {
        PetrolPrice(it.hufPerLiter!!, it.atMs, sourceUrl = PetrolPrice.MANUAL_SOURCE)
    }

    fun update(data: Telemetry, fuel: FuelReading, now: Long, wallMs: Long, profile: String) {
        fun v(pid: Pid) = data.value(pid, now)?.takeIf { it.isFinite() }
        val point = Point(now, v(Pid.RPM), v(Pid.SPEED), fuel.litersPerHour?.takeIf { it.isFinite() && it >= 0 }, v(Pid.LOAD))
        updateTank(point, fuel.source)
        val rpm = point.rpm
        if (rpm != null) lastRpmAt = data.readings[Pid.RPM]?.lastKnownAtMs ?: now
        if (state.active == null) {
            if (rpm == null || rpm <= 0) { previous = null; return }
            computer = TripComputer()
            sampler = EngineSampler()
            state = state.copy(active = JourneyRecord(id(), wallMs, wallMs, profile = profile, petrolPrice = latestRefillPrice()))
            previous = null; stoppedAt = null
        }
        if (rpm == null && checkTimeout(now, wallMs)) return
        val summary = computer.update(data, fuel, now)
        if (computer.engineRestarted) {
            // The old active record still holds its previous summary; archive it before replacing it.
            archive(JourneyEnd.ENGINE_RESTART, wallMs)
            sampler = EngineSampler()
            state = state.copy(active = JourneyRecord(id(), wallMs, wallMs, profile = profile, petrolPrice = latestRefillPrice()))
            previous = null; stoppedAt = null
        }
        val record = state.active!!
        var stats = record.stats
        val dt = previous?.let { (now - it.at) / 1000.0 } ?: 0.0
        val prev = previous
        if (prev != null && dt > 0 && dt <= 10) {
            val speedOk = prev.speed != null && point.speed != null
            val idle = speedOk && prev.speed!! < 1 && point.speed!! < 1 && (prev.rpm ?: 0.0) > 0 && (rpm ?: 0.0) > 0
            val moving = speedOk && (if (dt > 2) prev.speed!! else (prev.speed!! + point.speed!!) / 2) >= 1
            val loadOk = prev.load != null && point.load != null
            stats = stats.copy(
                speedSeconds = stats.speedSeconds + if (speedOk) dt else 0.0,
                movingSeconds = stats.movingSeconds + if (moving) dt else 0.0,
                idleSeconds = stats.idleSeconds + if (idle) dt else 0.0,
                idleFuelLiters = stats.idleFuelLiters + if (idle && prev.rate != null && point.rate != null) (prev.rate + point.rate) / 2 * dt / 3600 else 0.0,
                loadIntegral = stats.loadIntegral + if (loadOk) (prev.load!! + point.load!!) / 2 * dt else 0.0,
                loadSeconds = stats.loadSeconds + if (loadOk) dt else 0.0)
        }
        fun maximum(a: Double?, b: Double?) = if (a == null) b else if (b == null) a else maxOf(a, b)
        fun minimum(a: Double?, b: Double?) = if (a == null) b else if (b == null) a else minOf(a, b)
        stats = stats.copy(engine = sampler.sample(data, now, summary),
            maxSpeed = maximum(stats.maxSpeed, point.speed), maxRpm = maximum(stats.maxRpm, rpm),
            minCoolant = minimum(stats.minCoolant, v(Pid.COOLANT)), maxCoolant = maximum(stats.maxCoolant, v(Pid.COOLANT)),
            minVoltage = minimum(stats.minVoltage, v(Pid.VOLTAGE)), maxVoltage = maximum(stats.maxVoltage, v(Pid.VOLTAGE)),
            minIat = minimum(stats.minIat, v(Pid.IAT)), maxIat = maximum(stats.maxIat, v(Pid.IAT)))
        state = state.copy(active = record.copy(updatedAtMs = wallMs, summary = summary, stats = stats,
            sources = record.sources + if (fuel.source in setOf(FuelSource.ECU, FuelSource.MAF_ESTIMATE, FuelSource.MAP_ESTIMATE)) setOf(fuel.source) else emptySet()))
        previous = point
        if (rpm == 0.0) {
            if (stoppedAt == null) stoppedAt = now
            if (now - stoppedAt!! >= 120_000) finish(JourneyEnd.ENGINE_OFF, wallMs)
        } else stoppedAt = null
    }

    private fun updateTank(p: Point, source: FuelSource) {
        val old = state.tank
        if (old.fullAtMs != null) {
            val prev = previousTank
            val dt = prev?.let { (p.at - it.at) / 1000.0 } ?: 0.0
            val valid = prev != null && dt > 0 && dt <= 10 && prev.rate != null && p.rate != null
            val amount = if (valid) (if (dt > 2) prev!!.rate!! else (prev!!.rate!! + p.rate!!) / 2) * dt / 3600 else 0.0
            val gap = (p.rpm ?: prev?.rpm ?: 0.0) > 0 && p.rate == null || prev != null && (dt > 10 || dt < 0)
            state = state.copy(tank = old.copy(consumedLiters = old.consumedLiters + amount,
                hasGaps = old.hasGaps || gap, containsEstimate = old.containsEstimate || (amount > 0 && source.estimated)))
        }
        previousTank = p
    }

    /** Also runs after finite connection retries end, without integrating stale samples. */
    fun checkTimeout(now: Long, wallMs: Long): Boolean {
        if (state.active != null && lastRpmAt?.let { now - it >= JOURNEY_DISCONNECT_MS } == true) {
            finish(JourneyEnd.CONNECTION_LOST, wallMs)
            return true
        }
        return false
    }

    fun gap() {
        sampler.interrupt()
        computer.gap()
        if (state.active != null) state = state.copy(active = state.active!!.copy(summary = computer.summary.copy(hasGaps = true)))
        if (state.tank.fullAtMs != null && (previousTank?.rpm ?: 0.0) > 0)
            state = state.copy(tank = state.tank.copy(hasGaps = true))
        previous = null; previousTank = null
    }
    fun finish(reason: JourneyEnd, wallMs: Long) {
        if (reason !in setOf(JourneyEnd.ENGINE_OFF, JourneyEnd.RESET)) gap()
        archive(reason, wallMs)
        computer = TripComputer(); previous = null; stoppedAt = null; lastRpmAt = null
    }
    private fun archive(reason: JourneyEnd, wallMs: Long) {
        val record = state.active ?: return
        val ended = record.copy(endedAtMs = wallMs.coerceAtLeast(record.startedAtMs), updatedAtMs = wallMs, end = reason)
        state = state.copy(active = null, journeys = (listOf(ended) + state.journeys.filterNot { it.id == record.id }).take(200))
    }
}
