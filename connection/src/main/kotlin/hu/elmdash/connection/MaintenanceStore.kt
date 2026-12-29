package hu.elmdash.connection

import android.content.Context
import hu.elmdash.trip.ServiceEntry
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class MaintenanceStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("elm-maintenance", Context.MODE_PRIVATE)
    val odometer: Double? get() = prefs.getString("odometer", null)?.toDoubleOrNull()
    var inspectionDue: LocalDate? get() = prefs.getString("inspectionDue", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        set(value) { prefs.edit().putString("inspectionDue", value?.toString()).apply(); MaintenanceWorker.schedule(context) }
    fun entries(): List<ServiceEntry> = runCatching {
        val array = JSONArray(prefs.getString("entries", "[]"))
        (0 until array.length()).mapNotNull { i -> runCatching {
            val j = array.getJSONObject(i)
            ServiceEntry(j.getString("id"),j.getString("name"),LocalDate.parse(j.getString("date")),j.getDouble("km"),
                if (j.isNull("intervalKm")) null else j.getDouble("intervalKm"),
                if (j.isNull("months")) null else j.getInt("months"), j.optString("note"), if (j.isNull("costHuf")) null else j.getDouble("costHuf"))
        }.getOrNull() }
    }.getOrDefault(emptyList()).sortedByDescending { it.performed }
    fun save(entry: ServiceEntry) { write(listOf(entry) + entries().filterNot { it.id == entry.id }); MaintenanceWorker.schedule(context) }
    fun remove(id: String) = write(entries().filterNot { it.id == id })
    private fun write(entries: List<ServiceEntry>) {
        val array = JSONArray()
        entries.take(500).forEach { e -> array.put(JSONObject().put("id",e.id).put("name",e.name).put("date",e.performed.toString()).put("km",e.odometerKm)
            .put("intervalKm",e.intervalKm ?: JSONObject.NULL).put("months",e.intervalMonths ?: JSONObject.NULL).put("note",e.note).put("costHuf",e.costHuf ?: JSONObject.NULL)) }
        prefs.edit().putString("entries",array.toString()).apply()
    }
    fun latest() = entries().groupBy { it.name.lowercase() }.values.map { group -> group.maxBy { it.performed } }
}
