package hu.elmdash.connection

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import java.io.File

/** Checks at most once per minute on the recorder's IO consumer. Never deletes route history. */
internal class RouteStorage(private val context: Context, private val directory: File) {
    private var nextCheck = 0L
    private var lastLimit = 0
    private var allowed = true
    private val prefs = context.getSharedPreferences("elm-route-storage", Context.MODE_PRIVATE)
    fun check(limitGb: Int): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < nextCheck && lastLimit == limitGb) return allowed
        nextCheck = now + 60_000; lastLimit = limitGb
        val used = directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val level = level(used, limitGb * 1_000_000_000L, directory.usableSpace)
        allowed = level < 2
        val settings = RouteSettings(context)
        if (allowed && settings.status.startsWith("A helyi útvonalnapló elérte a 200 MB")) settings.status = "Útvonalnapló tárhelykorlátja megemelve; rögzítés engedélyezett."
        val text = when(level) {
            3 -> "Útvonalrögzítés szünetel: kevesebb mint 500 MB szabad tárhely. Szabadíts fel helyet a telefonon."
            2 -> "Útvonalrögzítés szünetel: elérted a $limitGb GB naplókorlátot. Emeld a korlátot az Útvonal és WebDAV beállításban."
            1 -> "Az útvonalnapló tárhelye legalább 80%-ban megtelt ($limitGb GB korlát)."
            else -> ""
        }
        prefs.edit().putString("status", text).apply()
        val previous = prefs.getInt("notifiedLevel", 0)
        val manager = context.getSystemService(NotificationManager::class.java)
        if(level == 0) {
            manager.cancel(331)
            prefs.edit().putInt("notifiedLevel", 0).apply()
        } else if(level != previous) {
            manager.createNotificationChannel(NotificationChannel("route-storage", "Útvonalnapló tárhely", NotificationManager.IMPORTANCE_HIGH))
            val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val intent = launch?.let { android.app.PendingIntent.getActivity(context, 331, it, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE) }
            runCatching {
                manager.notify(331, NotificationCompat.Builder(context, "route-storage")
                    .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Útvonalnapló tárhely")
                    .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setContentIntent(intent).setAutoCancel(true).build())
                prefs.edit().putInt("notifiedLevel", level).apply()
            }
        }
        return allowed
    }
    companion object {
        fun level(used: Long, limit: Long, free: Long): Int = when {
            free < 500_000_000L -> 3
            used >= limit -> 2
            used >= limit * 8 / 10 -> 1
            else -> 0
        }
        fun status(context: Context) = context.getSharedPreferences("elm-route-storage", Context.MODE_PRIVATE).getString("status", "").orEmpty()
    }
}
