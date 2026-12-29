package hu.elmdash.connection

import android.content.Context
import hu.elmdash.obd.*
import hu.elmdash.trip.*
import org.json.JSONObject
import java.io.File
import java.time.Instant

/** Read-only support for old 1 Hz archives. Never rewrite a route, access GPS fields or invent fuel splits. */
internal class EngineHistory(private val context: Context) {
    private val cache = File(context.cacheDir, "engine-history-v1")

    fun supplement(records: List<JourneyRecord>): List<JourneyRecord> {
        if (records.none { it.stats.engine.running.isEmpty() }) return records
        val files = RouteRecorder.directory(context).listFiles().orEmpty()
            .filter { it.extension == "jsonl" }.groupBy { it.nameWithoutExtension.substringBeforeLast('-') }
        return records.map { record ->
            if (record.stats.engine.running.isNotEmpty()) return@map record
            val archive = files[record.id]?.minByOrNull { it.name } ?: return@map record
            val engine = runCatching { cached(archive, record) }.getOrNull() ?: return@map record
            record.copy(stats = record.stats.copy(engine = engine))
        }
    }

    private fun cached(file: File, trip: JourneyRecord): EngineMeasurements? {
        val path = File(cache, "${file.name}.${file.lastModified()}.${file.length()}")
        if (path.isFile) runCatching { EngineData.decode(JSONObject(path.readText())) }.getOrNull()?.let { return it }
        val value = read(file, trip) ?: return null
        runCatching {
            cache.mkdirs()
            EngineData.encode(value)?.let { path.writeText(it.toString()) }
        }
        return value
    }

    private fun read(file: File, trip: JourneyRecord): EngineMeasurements? = file.bufferedReader().use { input ->
        val header = JSONObject(input.readLine() ?: return null)
        if (header.optString("journeyId") != trip.id) return null
        val sampler = EngineSampler()
        var last: EngineMeasurements? = null
        var end = false
        var previous = -1L
        while (true) {
            val row = JSONObject(input.readLine() ?: break)
            if (row.optString("type") == "end") { end = true; break }
            val obd = row.optJSONObject("obd") ?: continue
            val now = row.optLong("elapsedRealtimeMs", -1)
            if (now < 0 || now <= previous) continue
            previous = now
            val values = mutableMapOf<Pid, Reading>()
            for (name in obd.keys()) {
                val pid = runCatching { Pid.valueOf(name) }.getOrNull() ?: continue
                val r = obd.optJSONObject(name) ?: continue
                val age = r.optLong("ageMs", -1)
                val value = r.optDouble("value", Double.NaN)
                if (r.optString("quality") == "OK" && age in 0..5000 && value.isFinite()) {
                    values[pid] = Reading(value, now - age, Quality.OK)
                }
            }
            if (last == null) {
                if ((values[Pid.RPM]?.value ?: 0.0) <= 0.0) continue
                val time = runCatching { Instant.parse(row.getString("utc")).toEpochMilli() }.getOrNull()
                if (time == null || time - trip.startedAtMs !in 0..30000) sampler.interrupt()
            }
            last = sampler.sample(Telemetry(values), now, TripSummary())
        }
        if (end) last?.copy(warmupKm = null) else null
    }
}
