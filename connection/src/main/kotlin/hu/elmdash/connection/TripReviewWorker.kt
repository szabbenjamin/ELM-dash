package hu.elmdash.connection

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import hu.elmdash.trip.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** The deadline and the trip-end path share a single checkpoint. No network or vehicle access. */
internal class TripReviewMonitor(
    private val context: Context,
    private val trips: () -> List<JourneyRecord>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val schedule: (Long) -> Unit = { delay -> TripReviewWorker.schedule(context, delay) }
) {
    private val prefs = context.getSharedPreferences("elm-dashboard", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(restore())
    val status = mutable.asStateFlow()

    // Read the latest journal inside the lock. A simultaneous worker and new trip cannot post twice.
    @Synchronized fun refresh() {
        val now = clock()
        val previous = mutable.value
        val current = ReviewSchedule.evaluate(trips(), previous, now, EngineHistory(context)::supplement)
        if (previous != current) {
            val editor = prefs.edit()
            current.dueAtMs?.let { editor.putLong(DEADLINE, it) } ?: editor.remove(DEADLINE)
            if (current.last != previous.last) current.last?.let { editor.putString(REPORT, encode(it)) }
            editor.apply()
            mutable.value = current
            if (current.last != previous.last) current.last?.let { publish(it) }
        }
        // Only a used car needs a timer. Re-arm on startup in case app data was restored.
        current.dueAtMs?.let { schedule((it - now).coerceAtLeast(0)) }
    }

    private fun encode(r: TripReview): String {
        val findings = JSONArray()
        for ((start, metric) in r.findings) {
            findings.put(JSONObject().put("start", start).put("title", metric.title).put("unit", metric.unit)
                .put("actual", metric.actual).put("usual", metric.usual))
        }
        return JSONObject().put("at", r.atMs).put("through", r.throughId).put("km", r.distanceKm)
            .put("trips", r.trips).put("compared", r.compared).put("flagged", r.flaggedTrips)
            .put("findings", findings).toString()
    }

    private fun restore(): ReviewStatus {
        val report = runCatching {
            val j = JSONObject(prefs.getString(REPORT, null) ?: return@runCatching null)
            val a = j.getJSONArray("findings")
            TripReview(j.getLong("at"), j.getString("through"), j.getDouble("km"), j.getInt("trips"),
                j.getInt("compared"), j.getInt("flagged"), List(a.length()) { i ->
                    val f = a.getJSONObject(i)
                    TripFinding(f.getLong("start"), UnusualValue(f.getString("title"), f.getString("unit"),
                        f.getDouble("actual"), f.getDouble("usual")))
                })
        }.getOrNull()
        return ReviewStatus(report, dueAtMs = prefs.getLong(DEADLINE, 0).takeIf { it > 0 })
    }

    private fun publish(report: TripReview) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (report.findings.isEmpty()) {
            manager.cancel(ID)
            return
        }
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Szokatlan értékek", NotificationManager.IMPORTANCE_DEFAULT))
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            action = TripReviewWorker.ACTION
            flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val text = report.findings.joinToString(" • ") { it.value.title }
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Szokatlan értékek · ${report.flaggedTrips} úton")
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true).setOnlyAlertOnce(true)
        if (open != null) builder.setContentIntent(PendingIntent.getActivity(context, ID, open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        try {
            manager.notify(ID, builder.build())
        } catch (_: SecurityException) { /* A revoked permission must not discard the saved review. */ }
    }

    private companion object {
        const val REPORT = "tripReview"
        const val DEADLINE = "tripReviewDue"
        const val CHANNEL = "trip-review"
        const val ID = 363
    }
}

class TripReviewWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        DashboardGraph.get(applicationContext).reviewMonitor.refresh()
        Result.success()
    }

    companion object {
        const val ACTION = "hu.elmdash.OPEN_TRIP_REVIEW"

        internal fun schedule(context: Context, delayMs: Long) {
            val request = OneTimeWorkRequestBuilder<TripReviewWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(context).enqueueUniqueWork("trip-review", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
