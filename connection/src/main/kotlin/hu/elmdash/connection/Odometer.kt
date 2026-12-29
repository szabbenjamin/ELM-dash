package hu.elmdash.connection

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import hu.elmdash.obd.Pid
import hu.elmdash.trip.JourneyLogState
import hu.elmdash.trip.JourneyRecord
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

data class OdometerReading(val km: Double, val time: Long)

/** A reminder is anchored to the last delivery or confirmed reading, including a partial trip. */
class Odometer(private val context: Context) {
    private val prefs = context.getSharedPreferences("elm-maintenance", Context.MODE_PRIVATE)
    private val manager = context.getSystemService(NotificationManager::class.java)
    var enabled: Boolean
        get() = prefs.getBoolean("odoEnabled", true)
        set(value) {
            prefs.edit().putBoolean("odoEnabled", value).apply()
            if (!value) manager.cancel(ID)
        }

    fun notificationsAllowed(): Boolean = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun latest(): OdometerReading? = prefs.getString("odometer", null)?.toDoubleOrNull()?.let {
        OdometerReading(it, prefs.getLong("odoSavedAt", 0))
    }

    fun history(): List<OdometerReading> {
        val array = JSONArray(prefs.getString("odoHistory", "[]"))
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            OdometerReading(item.getDouble("km"), item.getLong("at"))
        }
    }

    private fun anchor(now: Long, log: JourneyLogState) = prefs.edit()
        .putLong("odoAnchor", now)
        .putString("odoTrip", log.active?.id)
        .putString("odoPartial", log.active?.summary?.distanceKm?.toString())

    fun save(km: Double, log: JourneyLogState, now: Long = System.currentTimeMillis()) {
        require(km.isFinite() && km in 0.0..999999.9)
        val entries = history().toMutableList()
        if (entries.isEmpty()) latest()?.let { entries.add(it) }
        entries.add(0, OdometerReading(km, now))
        val data = JSONArray()
        entries.forEach { data.put(JSONObject().put("km", it.km).put("at", it.time)) }
        check(anchor(now, log).putString("odometer", km.toString()).putLong("odoSavedAt", now)
            .putString("odoHistory", data.toString()).commit())
        manager.cancel(ID)
    }

    internal fun distance(log: JourneyLogState): Double {
        val since = prefs.getLong("odoAnchor", 0)
        if (since == 0L) return 0.0
        val partialId = prefs.getString("odoTrip", null)
        val partial = prefs.getString("odoPartial", null)?.toDoubleOrNull() ?: 0.0
        fun km(trip: JourneyRecord) = when {
            trip.id == partialId -> (trip.summary.distanceKm - partial).coerceAtLeast(0.0)
            trip.startedAtMs > since -> trip.summary.distanceKm
            else -> 0.0
        }
        return log.journeys.sumOf(::km) + (log.active?.let(::km) ?: 0.0)
    }

    internal fun due(state: DashboardState, now: Long): Boolean {
        if (state.simulated || state.phase != Phase.LIVE ||
            state.telemetry.readings[Pid.SPEED]?.measuredFresh(state.nowMs, 2500) != 0.0 || !enabled) return false
        val at = prefs.getLong("odoAnchor", 0)
        if (at == 0L) return true
        val next = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).plusMonths(1)
        return now >= next.toInstant().toEpochMilli() || distance(state.journal) >= INTERVAL_KM
    }

    private var nextCheck = 0L

    internal fun tick(state: DashboardState, now: Long) {
        if (state.nowMs < nextCheck || !due(state, now)) return
        nextCheck = state.nowMs + 60_000
        if (!notificationsAllowed()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Kilométeróra", NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            action = ACTION
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        } ?: return
        val distance = distance(state.journal).roundToInt()
        val message = (if (distance > 0) "Kb. $distance km-t naplóztunk. " else "") +
            "Parkolás után fotózd le az összesített kilométeróra-állást."
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Ideje frissíteni a kilométerórát")
            .setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(PendingIntent.getActivity(context, ID, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true).setOnlyAlertOnce(true).build()
        try {
            manager.notify(ID, notification)
            anchor(now, state.journal).apply()
        } catch (_: SecurityException) { /* Permission can change during delivery. */ }
    }

    companion object {
        const val ACTION = "hu.elmdash.OPEN_ODOMETER"
        const val INTERVAL_KM = 1000
        private const val CHANNEL = "odometer"
        private const val ID = 361
    }
}
