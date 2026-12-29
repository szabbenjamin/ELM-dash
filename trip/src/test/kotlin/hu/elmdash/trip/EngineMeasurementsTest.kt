package hu.elmdash.trip

import hu.elmdash.obd.*
import org.junit.Assert.*
import org.junit.Test

class EngineMeasurementsTest {
    private fun sample(t: Long, temp: Double, rpm: Double = 900.0, runtime: Double? = null,
                       quality: Quality = Quality.OK) = Telemetry(
        mapOf(Pid.RPM to rpm, Pid.SPEED to 0.0, Pid.IAT to 16.0, Pid.MAP to 32.0, Pid.COOLANT to temp,
            Pid.RUN_TIME to runtime).mapValues { Reading(it.value, t, if (it.key == Pid.COOLANT) quality else Quality.OK) })

    @Test fun noRuntimePidStillObservesWarmupAndSeparatesConsumption() {
        val sampler = EngineSampler()
        var e = EngineMeasurements()
        for (t in 0..900 step 3) {
            val km = t / 100.0
            val liters = .11 * minOf(km, 6.0) + .06 * maxOf(0.0, km - 6)
            e = sampler.sample(sample(t * 1000L, 20.0 + minOf(t, 600) / 10.0), t * 1000L,
                TripSummary(true, km, liters, km, liters))
        }
        assertEquals(402.0, e.secondsTo60!!, .01)
        assertEquals(600.0, e.secondsTo80!!, .01)
        assertEquals(6.0, e.warmupKm!!, .001)
        assertEquals(11.0, e.coldL100!!, .001)
        assertEquals(6.0, e.warmL100!!, .001)
        assertEquals(101, e.warmIdle.getValue(Pid.MAP).samples)
    }

    @Test fun sameResponseOnlyCountsOnceAndMissingOrStaleSamplesDoNotCount() {
        val sampler = EngineSampler()
        val telemetry = sample(0, 80.0, 800.0)
        repeat(8) { sampler.sample(telemetry, it * 250L, TripSummary()) }
        sampler.sample(sample(2500, 94.0, 1000.0, quality = Quality.ERROR), 2500, TripSummary())
        val e = sampler.sample(sample(3000, 150.0), 18000, TripSummary())
        assertEquals(1, e.running.getValue(Pid.COOLANT).samples)
        assertEquals(2, e.running.getValue(Pid.RPM).samples)
        assertEquals(900.0, e.running.getValue(Pid.RPM).mean, .01)
        assertEquals(100.0, e.running.getValue(Pid.RPM).deviation, .01)
        assertNull(e.secondsTo80)
    }

    @Test fun hotStartsLateConnectionsAndGapsDoNotMakeUpColdStartTimes() {
        for (scenario in 0..4) {
            val sampler = EngineSampler()
            val runtime = if (scenario == 1) 400.0 else null
            sampler.sample(sample(0, if (scenario == 0) 72.0 else 20.0, runtime = runtime), 0, TripSummary())
            if (scenario == 2) sampler.interrupt()
            if (scenario == 3) sampler.sample(sample(1000, 35.0, 0.0), 1000, TripSummary())
            val t = if (scenario == 4) 20000L else 5000L
            val e = sampler.sample(sample(t, 82.0), t, TripSummary())
            assertNull(e.secondsTo80)
            assertNull(e.warmupKm)
        }
    }

    @Test fun comparesColdStartsOnlyWithSimilarTemperaturesAndSeparatesWarmIdle() {
        fun trip(i: Int, start: Double, seconds: Double?, rpm: Double): JourneyRecord {
            val at = 1700000000000L - i * 3600000L
            val signal = SignalStats(30, rpm, rpm, rpm, 0.0)
            val e = EngineMeasurements(start, 15.0, secondsTo80 = seconds, observedColdSeconds = 1200.0,
                running = mapOf(Pid.RPM to signal), warmIdle = mapOf(Pid.RPM to signal))
            return JourneyRecord("id$i", at, at+1800000, at+1800000, JourneyEnd.STOPPED,
                TripSummary(true, 12.0), JourneyStats(speedSeconds = 1200.0, engine = e))
        }
        val baseline = (1..5).map { trip(it, 15.0, 480.0, 800.0) }
        fun compare(start: Double, sec: Double?) = TripPatterns.compare(listOf(trip(0, start, sec, 1050.0)) + baseline)
        val result = compare(18.0, 960.0)
        assertTrue(result.observations.any { it.title.contains("80 °C") && it.actual == 16.0 && it.usual == 8.0 })
        assertTrue(result.observations.any { it.title.contains("alapjárat") })
        assertFalse(compare(-2.0, 960.0).observations.any { it.title.contains("80 °C") })
        assertTrue(compare(18.0, null).observations.any { it.title.contains("még nem") })
    }
}
