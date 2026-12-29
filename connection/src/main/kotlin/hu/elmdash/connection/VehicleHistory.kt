package hu.elmdash.connection

import android.content.Context
import android.content.SharedPreferences
import hu.elmdash.trip.FuelSource
import hu.elmdash.trip.JourneyRecord
import hu.elmdash.trip.TripTotal
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant

internal object VehicleHistory {
    private const val PREFIX = "trip-total:"

    fun retain(editor: SharedPreferences.Editor, trip: JourneyRecord) {
        val t = TripTotal.from(trip)
        val json = JSONObject().put("start", t.start).put("km", t.distance).put("pairedKm", t.pairedKm)
            .put("fuel", t.pairedFuel).put("estimated", t.estimated).put("partial", t.partial)
        editor.putString(PREFIX + t.id, json.toString())
    }

    /** Read only the header and end summary. Skip incomplete files and repeated recording segments. */
    private fun summary(file: File): TripTotal? = runCatching {
        RandomAccessFile(file, "r").use { input ->
            val start = JSONObject(input.readLine() ?: return null)
            val id = start.getString("journeyId")
            val length = minOf(input.length(), 16_384L).toInt()
            input.seek(input.length() - length)
            val bytes = ByteArray(length)
            input.readFully(bytes)
            val last = JSONObject(bytes.decodeToString().trimEnd().substringAfterLast('\n'))
            if (last.optString("type") != "end" || last.isNull("distanceKm")) return null
            val paired = !last.isNull("pairedDistanceKm") && !last.isNull("pairedFuelLiters")
            val estimated = if (last.has("containsEstimate")) last.optBoolean("containsEstimate")
                else FuelSource.entries.any { it.estimated && it.label in last.optString("sources") }
            TripTotal(id, Instant.parse(start.getString("startedUtc")).toEpochMilli(), last.getDouble("distanceKm"),
                if (paired) last.getDouble("pairedDistanceKm") else 0.0,
                if (paired) last.getDouble("pairedFuelLiters") else 0.0,
                estimated, last.optBoolean("partial") || !paired ||
                    last.getDouble("distanceKm") > last.getDouble("pairedDistanceKm") + .01)
        }
    }.getOrNull()

    fun earlier(context: Context, current: Set<String>): List<TripTotal> {
        val totals = mutableMapOf<String, TripTotal>()
        val prefs = context.getSharedPreferences("elm-journal", Context.MODE_PRIVATE)
        for ((key, value) in prefs.all) {
            if (!key.startsWith(PREFIX)) continue
            val id = key.removePrefix(PREFIX)
            if (id in current) continue
            runCatching {
                val j = JSONObject(value as String)
                totals[id] = TripTotal(id, j.getLong("start"), j.getDouble("km"), j.getDouble("pairedKm"),
                    j.getDouble("fuel"), j.getBoolean("estimated"), j.getBoolean("partial"))
            }
        }
        for (file in RouteRecorder.directory(context).listFiles().orEmpty()) {
            if (file.extension != "jsonl") continue
            val id = file.nameWithoutExtension.substringBeforeLast('-')
            if (id in current || id in totals) continue
            val t = summary(file) ?: continue
            if (t.id !in current && t.id !in totals) totals[t.id] = t
        }
        return totals.values.toList()
    }
}
