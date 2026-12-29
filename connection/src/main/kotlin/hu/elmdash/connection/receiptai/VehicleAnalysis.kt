package hu.elmdash.connection.receiptai

import hu.elmdash.connection.FaultReport
import hu.elmdash.trip.JourneyRecord
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.round

/** Allowlist measurements, never serialize a whole journey, user text, IDs, dates, locations or credentials. */
internal fun vehicleMeasurements(records: List<JourneyRecord>, faults: FaultReport?): JSONObject {
    fun Double?.metric() = this?.takeIf { it.isFinite() }?.let { round(it * 100) / 100 }
    val trips = JSONArray()
    records.asSequence().filter { it.endedAtMs != null && it.summary.distanceKm >= 1 }
        .distinctBy { it.id }.sortedByDescending { it.startedAtMs }.take(12).forEach { record ->
            val t = record.summary
            val v = record.stats
            trips.put(JSONObject().put("km", t.distanceKm.metric()).put("litersPer100km", t.averageL100.metric())
                .put("coveragePercent", t.coveragePercent.metric()).put("estimated", t.containsEstimate)
                .put("partial", t.hasGaps).put("meanKmh", record.averageSpeed.metric())
                .put("maxCoolantC", v.maxCoolant.metric()).put("minV", v.minVoltage.metric())
                .put("maxV", v.maxVoltage.metric()).put("meanLoadPercent", v.averageLoad.metric())
                .put("maxRpm", v.maxRpm.metric()))
        }
    fun codes(input: List<String>?) = input?.let { codes ->
        JSONArray(codes.filter { it.matches(Regex("[PCBU][0-3][0-9A-F]{3}")) }.take(32))
    }
    return JSONObject().put("tripsNewestFirst", trips)
        .put("lastStoredCodes", codes(faults?.stored)).put("lastPendingCodes", codes(faults?.pending))
}
