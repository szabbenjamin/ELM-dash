package hu.elmdash.trip

import hu.elmdash.obd.Pid
import hu.elmdash.obd.Telemetry
import kotlin.math.sqrt

/** One contribution per distinct successful PID response, independent of the dashboard refresh rate. */
data class SignalStats(val samples: Int, val min: Double, val max: Double, val mean: Double, val deviation: Double)
data class EngineMeasurements(
    val startCoolant: Double? = null,
    val startIat: Double? = null,
    val secondsTo60: Double? = null,
    val secondsTo80: Double? = null,
    val warmupKm: Double? = null,
    val coldL100: Double? = null,
    val warmL100: Double? = null,
    val observedColdSeconds: Double? = null,
    val running: Map<Pid, SignalStats> = emptyMap(),
    val warmIdle: Map<Pid, SignalStats> = emptyMap()
)

/** 60 and 80 °C are repeatable comparison points, not a thermostat specification. */
class EngineSampler {
    private class Accumulator {
        private var samples = 0
        private var min = Double.POSITIVE_INFINITY
        private var max = Double.NEGATIVE_INFINITY
        private var mean = 0.0
        private var m2 = 0.0
        fun add(value: Double) {
            min = minOf(min, value)
            max = maxOf(max, value)
            val delta = value - mean
            mean += delta / ++samples
            m2 += delta * (value - mean)
        }
        fun snapshot() = SignalStats(samples, min, max, mean, sqrt((m2 / samples).coerceAtLeast(0.0)))
    }

    private val seen = mutableMapOf<Pid, Long>()
    private val running = mutableMapOf<Pid, Accumulator>()
    private val idle = mutableMapOf<Pid, Accumulator>()
    private var start: Long? = null
    private var lastEngine: Long? = null
    private var lastCoolant: Long? = null
    private var broken = false
    private var warmStart: TripSummary? = null
    private var metrics = EngineMeasurements()

    fun interrupt() { broken = true }

    fun sample(data: Telemetry, now: Long, summary: TripSummary): EngineMeasurements {
        fun measured(pid: Pid) = data.readings[pid]?.measuredFresh(now)?.takeIf { it.isFinite() }
        val rpm = measured(Pid.RPM)
        if (rpm == null || rpm <= 0) {
            if (start != null && (rpm == 0.0 || now - (lastEngine ?: now) > 10_000)) interrupt()
            return metrics
        }
        val first = start ?: now.also { start = it }
        if (lastEngine?.let { now - it !in 0..10_000 } == true) interrupt()
        lastEngine = now
        val elapsed = (now - first) / 1000.0
        val coolant = measured(Pid.COOLANT)
        val runtime = measured(Pid.RUN_TIME)
        if (runtime != null && runtime > elapsed + 30.0) interrupt() // joined a running engine
        if (elapsed <= 30.0) metrics = metrics.copy(
            startCoolant = metrics.startCoolant ?: coolant,
            startIat = metrics.startIat ?: measured(Pid.IAT))
        val isIdle = (coolant ?: 0.0) >= 80.0 && measured(Pid.SPEED)?.let { it < 1.0 } == true
        var changed = false
        for ((pid, reading) in data.readings) {
            val value = measured(pid) ?: continue
            if (reading.atMs <= (seen[pid] ?: Long.MIN_VALUE)) continue
            seen[pid] = reading.atMs
            running.getOrPut(pid) { Accumulator() }.add(value)
            if (isIdle) idle.getOrPut(pid) { Accumulator() }.add(value)
            changed = true
            if (pid != Pid.COOLANT) continue
            if (lastCoolant?.let { reading.atMs - it > 10_000 } == true) interrupt()
            lastCoolant = reading.atMs
            if (value >= 80.0 && warmStart == null) warmStart = summary
            if (broken || (metrics.startCoolant ?: 100.0) > 50.0 || metrics.secondsTo80 != null) continue
            val seconds = ((reading.atMs - first) / 1000.0).coerceAtLeast(0.0)
            metrics = metrics.copy(observedColdSeconds = seconds)
            if (value >= 60.0 && metrics.secondsTo60 == null) metrics = metrics.copy(secondsTo60 = seconds)
            if (value >= 80.0) metrics = metrics.copy(secondsTo80 = seconds, warmupKm = summary.distanceKm,
                coldL100 = rate(summary, TripSummary()))
        }
        if (changed) metrics = metrics.copy(
            running = running.mapValues { it.value.snapshot() },
            warmIdle = idle.mapValues { it.value.snapshot() })
        warmStart?.let { metrics = metrics.copy(warmL100 = rate(summary, it)) }
        return metrics
    }

    private fun rate(end: TripSummary, from: TripSummary): Double? {
        val km = end.pairedDistanceKm - from.pairedDistanceKm
        val fuel = end.pairedFuelLiters - from.pairedFuelLiters
        return if (km >= 1.0 && km >= .9 * (end.distanceKm - from.distanceKm) && fuel >= 0.0) fuel * 100 / km else null
    }
}
