package hu.elmdash.dashboard

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.elmdash.connection.NearbyRuntime
import hu.elmdash.connection.NearbyState
import hu.elmdash.traffic.*
import kotlin.math.roundToInt

private val warning = Color(0xFFFF7178)
private val caution = Color(0xFFFFBE61)

private fun NearbyState.summary(): String {
    if (!running || (!roadsReady && !rescueReady && items.isEmpty())) return status
    val roads = if (roadsReady) items.count { !it.event.rescue }.toString() else "—"
    val rescue = if (rescueReady) items.count { it.event.rescue }.toString() else "—"
    return "Közút  $roads    ·    Katasztrófavédelem  $rescue"
}

@Composable
internal fun NearbySummary(open: () -> Unit) {
    val state by NearbyRuntime.state.collectAsStateWithLifecycle()
    Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val accident = state.items.firstOrNull()?.takeIf { it.event.accident }
                Text(if (accident == null) "Közeli események" else "Baleset a közelben · ${accident.km.kilometers()}",
                    fontWeight = FontWeight.Bold, color = if (accident != null) warning else MaterialTheme.colorScheme.onSurface)
                Text(if (state.running) state.summary() else "Útinform és Katasztrófavédelem", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("→", fontSize = 23.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun NearbyScreen() {
    val context = LocalContext.current
    val state by NearbyRuntime.state.collectAsStateWithLifecycle()
    var options by remember { mutableStateOf(NearbyRuntime.options(context)) }
    var expanded by remember { mutableStateOf(!state.running) }
    var denied by remember { mutableStateOf(false) }
    fun save(value: NearbyOptions) {
        options = value
        NearbyRuntime.save(context, value)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        denied = it[Manifest.permission.ACCESS_FINE_LOCATION] != true
        if (!denied) {
            expanded = false
            NearbyRuntime.start(context)
        }
    }
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        save(options.copy(alerts = it))
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Közeli események", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                state.updated?.let { Text(it.eventTime().takeLast(5), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (state.running && state.summary() != state.status) Text(state.summary(), Modifier.padding(top = 8.dp))
            Text(if (denied) "Engedélyezd a pontos helyet a figyeléshez." else state.status,
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                Button(onClick = {
                    if (state.running) NearbyRuntime.stop(context)
                    else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Text(if (state.running) "Leállítás" else "Indítás") }
                OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Elrejtés" else "Beállítások") }
            }
        }
        if (expanded || denied) item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Az országos listák 5 percenként frissülnek. A GPS-helyedet a figyelés nem menti és nem küldi el. A távolság légvonalban értendő.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Radius("Közút", options.roadKm) { save(options.copy(roadKm = it)) }
                Radius("Katasztrófavédelem", options.rescueKm) { save(options.copy(rescueKm = it)) }
                Toggle("Baleseteken kívüli közúti akadályok", options.obstacles) { save(options.copy(obstacles = it)) }
                Toggle("Értesítés új eseményről", options.alerts) {
                    if (it && Build.VERSION.SDK_INT >= 33) notification.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else save(options.copy(alerts = it))
                }
                Toggle("Indítás Android Autóval", options.autoStart) { save(options.copy(autoStart = it)) }
                Text(if (options.autoStart) "Automatikus induláshoz a helyengedély legyen „Mindig”. Az így indult figyelés leválasztáskor leáll."
                    else "A kézzel indított figyelés a háttérben is fut, amíg le nem állítod.", fontSize = 14.sp)
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) {
                    Text("Alkalmazásengedélyek")
                }
            }
        }
        items(state.items, key = { it.event.id }) { IncidentCard(it) }
    }
}

@Composable
private fun Radius(label: String, km: Int, change: (Int) -> Unit) {
    Text("$label · $km km", fontWeight = FontWeight.SemiBold)
    Slider(km.toFloat(), { change(it.roundToInt()) }, valueRange = 1f..100f)
}

@Composable
private fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp))
        Switch(value, change)
    }
}

@Composable
private fun IncidentCard(item: NearbyItem) {
    val event = item.event
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { Toast.makeText(context, "Nincs böngésző vagy térképalkalmazás.", Toast.LENGTH_SHORT).show() }
    }
    Surface(shape = RoundedCornerShape(18.dp), color = if (event.rescue || event.accident) warning else caution) {
        Column(Modifier.padding(start = 5.dp).background(MaterialTheme.colorScheme.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(event.title, Modifier.weight(1f).padding(end = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(item.km.kilometers(), fontWeight = FontWeight.SemiBold)
            }
            if (event.place.isNotBlank()) Text(event.place)
            Text("Kezdete: ${event.start.eventTime()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            event.details.forEach { Text("•  $it") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { open("https://www.google.com/maps/search/?api=1&query=${event.point.lat},${event.point.lon}") },
                    contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Térkép") }
                FilledTonalButton(onClick = { open(event.link) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(if (event.rescue) "Katasztrófavédelem" else "Útinform")
                }
            }
        }
    }
}
