package hu.elmdash.dashboard

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import hu.elmdash.connection.ParkedCar
import hu.elmdash.connection.ParkingStore
import hu.elmdash.connection.RouteGps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@SuppressLint("MissingPermission")
@Composable
internal fun ParkingCard(previewRequested: Boolean = false) {
    var details by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf(previewRequested) }
    var previewCar by remember { mutableStateOf<ParkedCar?>(null) }
    val bearing = remember { kotlin.random.Random.nextDouble(0.0, 2.0 * Math.PI) }
    LaunchedEffect(preview) { if (preview) { delay(600_000); preview = false } }
    val context = LocalContext.current
    val store = remember { ParkingStore(context) }
    var car by remember { mutableStateOf(store.load()) }
    var current by remember { mutableStateOf<Location?>(null) }
    var permission by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    var backgroundAllowed by remember { mutableStateOf(RouteGps.allowed(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permission = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(permission, lifecycle, preview) {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { if (location.hasAccuracy()) current = Location(location) }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) { current = null }
            @Suppress("OVERRIDE_DEPRECATION") // Required by LocationListener on Android 8 and 9.
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        fun sync() {
            manager.removeUpdates(listener)
            current = null
            permission = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            backgroundAllowed = RouteGps.allowed(context)
            if (permission && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
                runCatching {
                    manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5_000, 0f, listener, Looper.getMainLooper())
                    if (preview) manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5_000, 0f, listener, Looper.getMainLooper())
                }
        }
        val observer = LifecycleEventObserver { _, _ -> sync() }
        lifecycle.addObserver(observer); sync()
        onDispose { lifecycle.removeObserver(observer); manager.removeUpdates(listener) }
    }
    // Also let a pending stop mature and expire stale fixes when no new GPS callback arrives.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(store) {
        while (true) {
            car = store.load()
            now = System.currentTimeMillis()
            current?.let { if (SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos > 20_000_000_000L) current = null }
            delay(2_000)
        }
    }
    val fix = current?.takeIf { SystemClock.elapsedRealtime() - it.elapsedRealtimeNanos / 1_000_000 in 0..20_000 && it.accuracy <= if (preview) 500 else 25 }
    LaunchedEffect(fix, preview) {
        if (preview && previewCar == null && fix != null) {
            val angular = 2500.0 / 6371000.0
            val lat = Math.toRadians(fix.latitude)
            val lon = Math.toRadians(fix.longitude)
            val targetLat = kotlin.math.asin(kotlin.math.sin(lat) * kotlin.math.cos(angular) + kotlin.math.cos(lat) * kotlin.math.sin(angular) * kotlin.math.cos(bearing))
            val targetLon = lon + kotlin.math.atan2(kotlin.math.sin(bearing) * kotlin.math.sin(angular) * kotlin.math.cos(lat), kotlin.math.cos(angular) - kotlin.math.sin(lat) * kotlin.math.sin(targetLat))
            previewCar = ParkedCar(Math.toDegrees(targetLat), (Math.toDegrees(targetLon) + 540) % 360 - 180, 5f, System.currentTimeMillis(), true)
        }
    }
    val displayedCar = if (preview) previewCar else car
    val parked = displayedCar?.takeIf { it.confirmed || now - it.atMs >= 120_000 }
    val distance = if (fix != null && parked != null) fix.distanceTo(parked.location()) else null
    val away = fix != null && parked != null && distance != null &&
        distance - fix.accuracy - parked.accuracy > 50
    val time = parked?.let {
        val parkedAt = Instant.ofEpochMilli(it.atMs).atZone(ZoneId.systemDefault())
        val today = LocalDate.now()
        val date = when (parkedAt.toLocalDate()) {
            today -> "Ma"
            today.minusDays(1) -> "Tegnap"
            else -> parkedAt.format(DateTimeFormatter.ofPattern("MMM d.", Locale.forLanguageTag("hu-HU")))
        }
        "$date ${parkedAt.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    }
    val summary = when {
        preview -> "TESZT · Kitalált parkolóhely"
        parked != null -> if (distance == null) "Mentett hely  ·  $time" else "Kb. ${distance.toInt()} m-re  ·  $time"
        displayedCar != null -> "Parkolás megerősítésére várunk"
        !permission || !backgroundAllowed -> "Helyengedély beállítása"
        else -> "Még nincs mentett parkolóhely"
    }
    val open = { details = true }
    Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DashIcon(R.drawable.dash_map, size = 23, tint = Coral)
                Column(Modifier.weight(1f)) {
                    Text("Hol hagytam az autót?", fontWeight = FontWeight.SemiBold)
                    Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                DashIcon(R.drawable.dash_chevron, size = 19, tint = Coral)
            }
            // Keep the automatic overview when the two accuracy circles are over 50 m apart.
            if (away) {
                Box(Modifier.fillMaxWidth().height(150.dp)) {
                    ParkingMap(parked, Modifier.matchParentSize(), interactive = false)
                    Box(Modifier.matchParentSize().clickable(onClick = open).clearAndSetSemantics { })
                }
            }
        }
    }
    if (!details) return
    Dialog(onDismissRequest = { details = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val maxPanelHeight = (LocalConfiguration.current.screenHeightDp * .42f).dp
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashIcon(R.drawable.dash_map, tint = Coral)
                    Text("Parkolóhely", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { details = false }) { Text("Bezárás") }
                }
                if (parked != null) {
                    ParkingMap(parked, Modifier.fillMaxWidth().weight(1f), interactive = true)
                }
                val panel = if (parked == null) Modifier.weight(1f) else Modifier.heightIn(max = maxPanelHeight)
                Column(panel.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (preview) {
                        Text("TESZT · Az autó helye kitalált, kb. 2,5 km-re. Tíz perc után megszűnik.", color = Coral)
                        TextButton(onClick = { preview = false }) { Text("Előnézet bezárása") }
                    }
                    if (parked != null) {
                        Text(if (distance == null) "Utolsó mentett hely" else "Kb. ${distance.toInt()} m-re légvonalban",
                            style = MaterialTheme.typography.titleMedium)
                        Text("$time  ·  Pontosság ±${parked.accuracy.toInt()} m", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(modifier = Modifier.align(Alignment.CenterHorizontally), onClick = {
                            val navigation = Intent(Intent.ACTION_VIEW,
                                Uri.parse("google.navigation:q=${parked.latitude},${parked.longitude}&mode=w"))
                                .setPackage("com.google.android.apps.maps")
                            try {
                                context.startActivity(navigation)
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, "A gyalogos navigációhoz engedélyezd a Google Térképet.",
                                    android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Text("Navigálás az autóhoz · gyalog") }
                        Text("A térképcsempéket az OpenStreetMap szolgáltatja. A gyalogos útvonalat a Google Térkép tervezi.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        DashIcon(R.drawable.dash_pin, size = 36, tint = Coral)
                        Text(when {
                            preview -> "Friss helyzetre várunk…"
                            displayedCar != null -> "A motor leállt"
                            else -> "Még nincs mentett parkolóhely"
                        }, style = MaterialTheme.typography.titleMedium)
                        Text(if (displayedCar != null)
                            "A motor leállítása után két percet várunk. Ha addig nem indul újra, itt jelenik meg a parkolóhely."
                        else "Ha az app kapcsolódik az autóhoz, a motor leállításakor automatikusan elmenti a helyet. Ehhez pontos GPS-jel és háttérbeli helyhozzáférés kell.")
                    }
                    if (!permission) {
                        OutlinedButton(onClick = {
                            launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }) { Text("Pontos hely engedélyezése") }
                    } else if (!backgroundAllowed) {
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")))
                        }) { Text("Háttérbeli helyhozzáférés · Mindig") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkingMap(parked: ParkedCar, modifier: Modifier, interactive: Boolean) {
    BoxWithConstraints(modifier) {
        // Some WebViews report a zero-height CSS viewport during initial layout.
        // Set the map height explicitly and rebuild on a fold or resize.
        val height = maxHeight.value.toInt()
        if (height > 0) ParkingMapContent(parked, height, interactive)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ParkingMapContent(parked: ParkedCar, height: Int, interactive: Boolean) {
    val context = LocalContext.current
    val html = remember(parked, height, interactive) {
        val js = context.assets.open("leaflet/leaflet.js").bufferedReader().use { it.readText() }
        val css = context.assets.open("leaflet/leaflet.css").bufferedReader().use { it.readText() }
        """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>$css
        html,body,#map{margin:0;width:100%;height:${height}px;background:#25292f}
        .car{display:grid;place-items:center;background:#ff706e;border:3px solid white;color:#200b08;
             font:bold 20px system-ui;border-radius:50%;box-sizing:border-box;box-shadow:0 2px 6px #0005}
        #notice{display:none;position:absolute;bottom:22px;left:8px;right:8px;background:#202328;
             border-radius:12px;padding:10px;color:white;font:14px system-ui;z-index:1000}
        </style></head><body><div id="map"></div><div id="notice">A térkép nem tölthető be. Ellenőrizd az internetkapcsolatot.</div>
        <script>$js</script><script>
        const p=[${parked.latitude},${parked.longitude}];
        const m=L.map('map',{zoomControl:$interactive,dragging:$interactive,touchZoom:$interactive,
            doubleClickZoom:$interactive,scrollWheelZoom:$interactive,keyboard:$interactive}).setView(p,17);
        const tiles=L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',
            {attribution:'<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>',maxZoom:19});
        let loaded=0;
        tiles.on('tileload',()=>{loaded++;document.getElementById('notice').style.display='none'});
        tiles.on('load',()=>{if(!loaded)document.getElementById('notice').style.display='block'});
        tiles.addTo(m);
        L.circle(p,{radius:${parked.accuracy},color:'#cb292c',weight:2,fillOpacity:.13}).addTo(m);
        L.marker(p,{title:'Parkolóhely',icon:L.divIcon({className:'car',html:'P',iconSize:[36,36]})}).addTo(m);
        new ResizeObserver(()=>m.invalidateSize()).observe(document.getElementById('map'));
        </script></body></html>"""
    }
    key(parked, height, interactive) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.userAgentString += " ChevroletKalos/0.32.0 (+https://github.com/szabbenjamin/ELM-dash)"
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val uri = request.url
                        if (interactive && request.hasGesture() && uri.scheme == "https" &&
                            uri.host in setOf("www.openstreetmap.org", "leafletjs.com")) {
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                        return true
                    }
                }
                loadDataWithBaseURL("https://appassets.androidplatform.net/parking/", html, "text/html", "UTF-8", null)
            }
        }, onRelease = { it.stopLoading(); it.destroy() })
    }
}
