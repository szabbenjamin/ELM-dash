package hu.elmdash.trip

import hu.elmdash.obd.Pid
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln

/** Keep only the totals needed for long-term averages when a detailed entry ages out. */
data class TripTotal(
    val id: String, val start: Long, val distance: Double, val pairedKm: Double, val pairedFuel: Double,
    val estimated: Boolean, val partial: Boolean
) {
    companion object {
        fun from(record: JourneyRecord) = with(record.summary) {
            TripTotal(record.id, record.startedAtMs, distanceKm, pairedDistanceKm, pairedFuelLiters,
                containsEstimate, hasGaps || distanceKm > pairedDistanceKm + .01)
        }
    }
}

data class DistancePeriod(val days: Int, val km: Double?, val trips: Int)
data class VehicleOverview(
    val firstDay: LocalDate?, val trips: Int, val totalKm: Double?, val pairedKm: Double, val average: Double?,
    val estimated: Boolean, val partial: Boolean, val periods: List<DistancePeriod>
) {
    companion object {
        fun calculate(records: List<JourneyRecord>, earlier: List<TripTotal>, today: LocalDate,
                      zone: ZoneId = ZoneId.systemDefault()): VehicleOverview {
            val totals = (records.filter { it.endedAtMs != null }.map(TripTotal::from) + earlier)
                .filter { it.id.isNotBlank() && it.start > 0 && it.distance.isFinite() && it.distance >= 0.0 &&
                    it.pairedKm.isFinite() && it.pairedKm >= 0 && it.pairedFuel.isFinite() && it.pairedFuel >= 0 }
                .distinctBy { it.id }
                .map { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() to it }
                .filter { (day, _) -> !day.isAfter(today) }
            val pairedKm = totals.sumOf { it.second.pairedKm }
            val average = if (pairedKm >= .1) totals.sumOf { it.second.pairedFuel } * 100 / pairedKm else null
            val periods = listOf(7, 30, 90).map { days ->
                val from = today.minusDays(days - 1L)
                val subset = totals.filter { it.first >= from }
                DistancePeriod(days, subset.takeIf { it.isNotEmpty() }?.sumOf { it.second.distance }, subset.size)
            }
            return VehicleOverview(totals.minOfOrNull { it.first }, totals.size,
                totals.takeIf { it.isNotEmpty() }?.sumOf { it.second.distance }, pairedKm, average,
                totals.any { it.second.estimated }, totals.any { it.second.partial }, periods)
        }
    }
}

data class UpcomingWork(val name: String, val date: LocalDate?, val km: Double?, val due: Boolean, val soon: Boolean)

fun upcomingWork(entries: List<ServiceEntry>, inspection: LocalDate?, today: LocalDate, km: Double?): List<UpcomingWork> {
    val items = entries.groupBy { it.name.trim().lowercase() }.values.map { group -> group.maxBy { it.performed } }
        .filter { it.intervalMonths != null || it.intervalKm != null }
        .map { item ->
            UpcomingWork(item.name, item.intervalMonths?.let { item.performed.plusMonths(it.toLong()) },
                item.intervalKm?.let { item.odometerKm + it }, item.due(today, km), item.soon(today, km))
        }.toMutableList()
    inspection?.let { items += UpcomingWork("Műszaki vizsga", it, null, it <= today, inspectionSoon(it, today)) }
    return items.sortedWith(compareByDescending<UpcomingWork> { it.due }.thenByDescending { it.soon }
        .thenBy { it.date ?: LocalDate.MAX }.thenBy { it.km ?: Double.MAX_VALUE })
}

data class UnusualValue(val title: String, val unit: String, val actual: Double, val usual: Double)
data class TripComparison(val target: JourneyRecord?, val peers: Int, val observations: List<UnusualValue>, val checked: Int = 0)

/** A local nearest-neighbour model. Compare a journey to similar previous drives, never to itself. */
object TripPatterns {
    private const val MIN_PEERS = 5
    private fun List<Double>.median(): Double {
        val sorted = sorted()
        return (sorted[(size - 1) / 2] + sorted[size / 2]) / 2
    }

    private fun candidates(records: List<JourneyRecord>) = records.filter {
        it.endedAtMs != null && it.summary.distanceKm >= 1.0 && it.stats.speedSeconds >= 60 &&
            it.averageSpeed != null && it.summary.distanceKm.isFinite()
    }.distinctBy { it.id }.sortedByDescending { it.startedAtMs }

    fun compare(records: List<JourneyRecord>): TripComparison {
        val trips = candidates(records)
        return compareToHistory(trips.firstOrNull() ?: return TripComparison(null, 0, emptyList()), trips)
    }

    internal fun compareBatch(records: List<JourneyRecord>, ids: Set<String>): List<TripComparison> {
        val trips = candidates(records)
        return trips.filter { it.id in ids }.map { compareToHistory(it, trips) }
    }

    private fun compareToHistory(target: JourneyRecord, trips: List<JourneyRecord>): TripComparison {
        val peers = trips.filter { it.profile == target.profile && it.startedAtMs < target.startedAtMs }
            .map { trip ->
                val length = ln(trip.summary.distanceKm / target.summary.distanceKm)
                val speed = (trip.averageSpeed!! - target.averageSpeed!!) / 20
                val idle = (trip.stats.idleSeconds / trip.stats.speedSeconds -
                    target.stats.idleSeconds / target.stats.speedSeconds) * 2
                trip to (length*length + speed*speed + idle*idle)
            }.filter { it.second <= 2.25 }.sortedBy { it.second }.take(15).map { it.first }
        var checked = 0
        val unusual = mutableListOf<UnusualValue>()
        fun compareMetric(name: String, unit: String, minimum: Double, higherOnly: Boolean = false, metric: (JourneyRecord) -> Double?) {
            val current = metric(target)?.takeIf { it.isFinite() } ?: return
            val values = peers.mapNotNull(metric).filter { it.isFinite() }
            if (values.size < MIN_PEERS) return
            checked++
            val median = values.median()
            val mad = values.map { abs(it - median) }.median()
            if (higherOnly && current < median) return
            if (abs(current - median) >= maxOf(minimum, 3.5 * 1.4826 * mad)) {
                unusual += UnusualValue(name, unit, current, median)
            }
        }
        compareMetric("Átlagfogyasztás", "l/100 km", 1.8) {
            it.summary.averageL100?.takeIf { _ -> it.summary.pairedDistanceKm >= .9 * it.summary.distanceKm &&
                it.summary.containsEstimate == target.summary.containsEstimate }
        }
        compareMetric("Legmagasabb vízhőfok", "°C", 10.0) { it.stats.maxCoolant }
        compareMetric("Legalacsonyabb feszültség", "V", .9) { it.stats.minVoltage }
        compareMetric("Legmagasabb feszültség", "V", .8) { it.stats.maxVoltage }
        compareMetric("Átlagos motorterhelés", "%", 14.0) { it.stats.averageLoad }
        compareMetric("Legnagyobb fordulatszám", "rpm", 950.0) { it.stats.maxRpm }

        val engine = target.stats.engine
        fun similarStart(trip: JourneyRecord): Boolean {
            val other = trip.stats.engine
            val start = engine.startCoolant ?: return false
            if (abs(start - (other.startCoolant ?: return false)) > 10) return false
            return engine.startIat == null || other.startIat == null || abs(engine.startIat - other.startIat) <= 12
        }
        fun sameFuel(trip: JourneyRecord) = trip.sources == target.sources &&
            trip.summary.containsEstimate == target.summary.containsEstimate
        compareMetric("Bemelegedés 60 °C-ig", "perc", 2.0) {
            if (similarStart(it)) it.stats.engine.secondsTo60?.div(60) else null
        }
        if (engine.secondsTo80 == null) {
            compareMetric("80 °C-ot még nem ért el ennyi idő alatt", "perc", 3.0, higherOnly = true) {
                if (!similarStart(it)) null else if (it === target) engine.observedColdSeconds?.div(60)
                else it.stats.engine.secondsTo80?.div(60)
            }
        } else {
            compareMetric("Bemelegedés 80 °C-ig", "perc", 3.0) {
                if (similarStart(it)) it.stats.engine.secondsTo80?.div(60) else null
            }
            compareMetric("Táv 80 °C-ig", "km", 2.0) { if (similarStart(it)) it.stats.engine.warmupKm else null }
        }
        compareMetric("Fogyasztás 80 °C előtt", "l/100 km", 2.5) {
            if (similarStart(it) && sameFuel(it)) it.stats.engine.coldL100 else null
        }
        compareMetric("Fogyasztás 80 °C után", "l/100 km", 1.8) {
            if (sameFuel(it)) it.stats.engine.warmL100 else null
        }
        compareMetric("Álló helyzeti fogyasztás", "ml/perc", 4.0) {
            val stats = it.stats
            if (sameFuel(it) && stats.idleSeconds >= 60 && it.summary.coveragePercent >= 95 && stats.idleFuelLiters > 0)
                stats.idleFuelLiters * 60000.0 / stats.idleSeconds else null
        }
        compareMetric("Szívólevegő melegedése", "°C", 12.0) {
            val high = it.stats.maxIat
            val low = it.stats.minIat
            if (high != null && low != null && similarStart(it)) high - low else null
        }
        for (pid in engine.running.keys) {
            // Difference floors express sensitivity, not mechanical limits. Exclude cumulative
            // counters, tank level and weather data: these change naturally with use or location.
            val floor = when (pid) {
                Pid.RPM -> 450.0
                Pid.MAP -> 10.0
                Pid.TPS, Pid.REL_TPS, Pid.TPS_B, Pid.TPS_C, Pid.CMD_TPS,
                Pid.PEDAL_D, Pid.PEDAL_E, Pid.PEDAL_F, Pid.REL_PEDAL -> 8.0
                Pid.MAF -> 3.0
                Pid.STFT1, Pid.STFT2, Pid.LTFT1, Pid.LTFT2 -> 7.0
                Pid.TIMING, Pid.INJECTION -> 9.0
                Pid.FUEL_PRESSURE, Pid.RAIL_REL -> 50.0
                Pid.RAIL_GAUGE, Pid.RAIL_ABS -> 1500.0
                Pid.COOLANT, Pid.OIL_TEMP -> 12.0
                Pid.CAT_1, Pid.CAT_2, Pid.CAT_3, Pid.CAT_4 -> 120.0
                Pid.EGR, Pid.EGR_ERROR, Pid.PURGE, Pid.ABS_LOAD -> 15.0
                Pid.EVAP, Pid.EVAP_ALT -> 350.0
                Pid.EVAP_ABS -> 2.0
                else -> when {
                    pid.code in 0x14..0x1B -> .19
                    pid.unit == "λ" -> .1
                    else -> null
                }
            }
            if (floor != null) compareMetric("Átlag · ${pid.title}", pid.unit, floor) {
                if ((pid == Pid.COOLANT || pid == Pid.OIL_TEMP) && !similarStart(it)) null
                else it.stats.engine.running[pid]?.takeIf { s -> s.samples >= 8 }?.mean
            }
            val idleFloor = when (pid) {
                Pid.RPM -> 150.0
                Pid.MAP -> 7.0
                Pid.MAF -> .9
                Pid.TPS -> 3.0
                Pid.VOLTAGE -> .55
                Pid.LOAD -> 10.0
                Pid.COOLANT -> 8.0
                else -> floor
            }
            if (idleFloor != null) compareMetric("Meleg alapjárat · ${pid.title}", pid.unit, idleFloor) {
                it.stats.engine.warmIdle[pid]?.takeIf { s -> s.samples >= 5 }?.mean
            }
        }
        compareMetric("Meleg alapjárat ingadozása", "rpm", 80.0, higherOnly = true) {
            it.stats.engine.warmIdle[Pid.RPM]?.takeIf { s -> s.samples >= 15 }?.deviation
        }
        return TripComparison(target, peers.size, unusual, checked)
    }
}
