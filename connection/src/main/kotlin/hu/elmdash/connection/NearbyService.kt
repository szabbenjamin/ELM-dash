package hu.elmdash.connection

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import hu.elmdash.traffic.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.util.concurrent.TimeUnit

data class NearbyState(
    val running: Boolean = false, val status: String = "Figyelés kikapcsolva",
    val items: List<NearbyItem> = emptyList(), val updated: Long? = null,
    val roadsReady: Boolean = false, val rescueReady: Boolean = false
)

object NearbyRuntime {
    private val current = MutableStateFlow(NearbyState())
    val state = current.asStateFlow()
    internal fun show(value: NearbyState) { current.value = value }
    private fun prefs(c: Context) = c.getSharedPreferences("nearby", Context.MODE_PRIVATE)
    fun options(c: Context) = with(prefs(c)) {
        NearbyOptions(getInt("road", 15), getInt("rescue", 7), getBoolean("obstacles", true),
            getBoolean("alerts", false), getBoolean("aa", false))
    }
    fun save(c: Context, o: NearbyOptions) {
        prefs(c).edit().putInt("road", o.roadKm).putInt("rescue", o.rescueKm)
            .putBoolean("obstacles", o.obstacles).putBoolean("alerts", o.alerts)
            .putBoolean("aa", o.autoStart).apply()
    }
    private var automatic = false
    internal fun connectionChanged(c: Context, connected: Boolean) {
        if (!connected && automatic) stop(c)
        if (connected && options(c).autoStart && !state.value.running) {
            if (RouteGps.allowed(c)) start(c, true)
            else show(NearbyState(status = "Automatikus induláshoz mindig engedélyezett pontos hely kell."))
        }
    }
    fun start(c: Context, auto: Boolean = false) {
        if (c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            show(NearbyState(status = "Pontos helyengedély szükséges."))
            return
        }
        automatic = auto
        runCatching { c.startForegroundService(Intent(c, NearbyService::class.java)) }
            .onFailure { show(NearbyState(status = "A figyelés nem indult el. Próbáld a telefonról.")) }
    }
    fun stop(c: Context) {
        automatic = false
        c.stopService(Intent(c, NearbyService::class.java))
        show(NearbyState())
    }
}

class NearbyService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gps by lazy { getSystemService(LocationManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val client = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).followRedirects(false).build()
    private var location: Location? = null
    private var session: Job? = null
    private val listener = object : LocationListener {
        override fun onLocationChanged(value: Location) { location = value }
        override fun onProviderDisabled(provider: String) { location = null }
        override fun onProviderEnabled(provider: String) = Unit
        @Deprecated("Legacy") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }
    override fun onBind(intent: Intent?) = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            NearbyRuntime.stop(this)
            return START_NOT_STICKY
        }
        try {
            notifications.createNotificationChannel(NotificationChannel("nearby", "Eseményfigyelés", NotificationManager.IMPORTANCE_LOW))
            notifications.createNotificationChannel(NotificationChannel("incidents", "Új közeli esemény", NotificationManager.IMPORTANCE_DEFAULT))
            val stop = PendingIntent.getService(this, 0, Intent(this, NearbyService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
            val note = NotificationCompat.Builder(this, "nearby").setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("Közeli események").setContentText("GPS-figyelés • Útinform és Katasztrófavédelem")
                .setOngoing(true).addAction(0, "Leállítás", stop).build()
            ServiceCompat.startForeground(this, 330, note, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
            if (session?.isActive != true) {
                gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3000, 0f, listener, Looper.getMainLooper())
                session = scope.launch { watch() }
            }
        } catch (_: Exception) {
            NearbyRuntime.show(NearbyState(status = "Ellenőrizd a GPS-t és a pontos helyengedélyt."))
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private suspend fun download(source: BulletinSource) = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(source.url).build()).execute().use { response ->
            check(response.isSuccessful)
            val stream = checkNotNull(response.body).source()
            check(!stream.request(8L * 1024 * 1024 + 1))
            NearbyParser.parse(source, stream.readUtf8())
        }
    }

    private suspend fun watch() = coroutineScope {
        val feeds = mutableMapOf<BulletinSource, List<Bulletin>>()
        var updated: Long? = null
        var attempted = false
        val seen = mutableSetOf<String>()
        val initialized = mutableSetOf<Boolean>()
        launch {
            while (isActive) {
                val results = BulletinSource.entries.map { source ->
                    async {
                        try { source to download(source) }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { null }
                    }
                }.awaitAll()
                feeds.clear()
                feeds.putAll(results.filterNotNull())
                attempted = true
                updated = if (feeds.isEmpty()) null else Instant.now().epochSecond
                delay(300_000)
            }
        }
        while (isActive) {
            val now = Instant.now().epochSecond
            val options = NearbyRuntime.options(this@NearbyService)
            val fix = location?.takeIf { it.hasAccuracy() && it.accuracy in 0f..100f &&
                SystemClock.elapsedRealtime() - it.elapsedRealtimeNanos / 1_000_000 in 0..20_000 }
            val fresh = updated?.let { now - it in 0..900 } == true
            val roads = BulletinSource.ACCIDENT in feeds && BulletinSource.ACTIVE in feeds
            val rescue = BulletinSource.RESCUE in feeds
            val ready = fix != null && fresh
            val items = if (!ready) emptyList() else nearbyItems(feeds.values.flatten(),
                GeoPoint(fix!!.latitude, fix.longitude), now, options)
            val status = buildList {
                if (fix == null) add("Pontos GPS-jelre vár")
                if (!attempted) add("Letöltés…")
                else if (!fresh) add("Nincs friss adat")
                else {
                    if (!roads) add("Hiányos Útinform-adatok")
                    if (!rescue) add("Katasztrófavédelem nem elérhető")
                }
                if (isEmpty()) add(if (items.isEmpty()) "Nincs közeli esemény" else "GPS • figyelés aktív")
            }.joinToString(" · ")
            NearbyRuntime.show(NearbyState(true, status, items, updated, ready && roads, ready && rescue))
            if (ready) {
                val new = items.filter { seen.add(it.event.id) && it.event.rescue in initialized }
                if (roads) initialized.add(false)
                if (rescue) initialized.add(true)
                if (options.alerts && new.isNotEmpty()) alert(new)
            }
            delay(3000)
        }
    }

    @SuppressLint("MissingPermission")
    private fun alert(items: List<NearbyItem>) {
        if (!notifications.areNotificationsEnabled()) return
        val (event, km) = items.first()
        val open = packageManager.getLaunchIntentForPackage(packageName) ?: return
        val note = NotificationCompat.Builder(this, "incidents").setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("${event.title} · ${km.kilometers()}" + if (items.size > 1) " (+${items.size - 1})" else "")
            .setContentText(event.place.replace('\n', ' ')).setAutoCancel(true).setTimeoutAfter(300_000)
            .setContentIntent(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE)).build()
        runCatching { notifications.notify(331, note) }
    }

    override fun onDestroy() {
        scope.cancel()
        client.dispatcher.cancelAll()
        runCatching { gps.removeUpdates(listener) }
        if (NearbyRuntime.state.value.running) NearbyRuntime.show(NearbyState())
        super.onDestroy()
    }
}
