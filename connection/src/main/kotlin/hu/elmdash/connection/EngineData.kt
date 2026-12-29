package hu.elmdash.connection

import hu.elmdash.obd.Pid
import hu.elmdash.trip.EngineMeasurements
import hu.elmdash.trip.SignalStats
import org.json.JSONArray
import org.json.JSONObject

/** Compact numerical journal representation. Display labels always come from the app. */
internal object EngineData {
    fun encode(e: EngineMeasurements): JSONObject? {
        if (e == EngineMeasurements()) return null
        fun signals(data: Map<Pid, SignalStats>) = JSONObject().apply {
            for ((pid, s) in data) put(pid.name, JSONArray(listOf(s.samples, s.min, s.mean, s.max, s.deviation)))
        }
        return JSONObject().put("startCoolant", e.startCoolant).put("startIat", e.startIat)
            .put("secondsTo60", e.secondsTo60).put("secondsTo80", e.secondsTo80).put("warmupKm", e.warmupKm)
            .put("coldL100", e.coldL100).put("warmL100", e.warmL100).put("observedColdSeconds", e.observedColdSeconds)
            .put("running", signals(e.running)).put("warmIdle", signals(e.warmIdle))
    }

    fun decode(j: JSONObject?): EngineMeasurements {
        if (j == null) return EngineMeasurements()
        fun number(key: String) = j.optDouble(key, Double.NaN).takeIf { it.isFinite() }
        fun signals(key: String): Map<Pid, SignalStats> {
            val rows = j.optJSONObject(key) ?: return emptyMap()
            return buildMap {
                for (pid in Pid.entries) {
                    val a = rows.optJSONArray(pid.name) ?: continue
                    if (a.length() != 5 || a.optInt(0) <= 0 || (1..4).any { !a.optDouble(it, Double.NaN).isFinite() }) continue
                    put(pid, SignalStats(a.getInt(0), a.getDouble(1), a.getDouble(3), a.getDouble(2), a.getDouble(4)))
                }
            }
        }
        return EngineMeasurements(number("startCoolant"), number("startIat"), number("secondsTo60"),
            number("secondsTo80"), number("warmupKm"), number("coldL100"), number("warmL100"),
            number("observedColdSeconds"), signals("running"), signals("warmIdle"))
    }

    fun forReport(e: EngineMeasurements): JSONObject? {
        val j = encode(e) ?: return null
        val labels = JSONObject()
        for (pid in e.running.keys + e.warmIdle.keys) labels.put(pid.name, JSONArray(listOf(pid.title, pid.unit)))
        return j.put("labels", labels)
    }
}
