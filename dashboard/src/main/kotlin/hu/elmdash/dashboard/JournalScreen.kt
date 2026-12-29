package hu.elmdash.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.elmdash.connection.DashboardController
import hu.elmdash.connection.DashboardState
import hu.elmdash.trip.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun value(n: Double?, digits: Int = 1) = n?.let { String.format(Locale.forLanguageTag("hu-HU"), "%.${digits}f", it) } ?: "—"
private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy.MM.dd. HH:mm"))
private fun duration(seconds: Double): String {
    val minutes = seconds.toLong() / 60
    return if (minutes >= 60) "${minutes / 60} ó ${minutes % 60} p ${seconds.toLong() % 60} mp" else "$minutes p ${seconds.toLong() % 60} mp"
}

@Composable
internal fun JournalScreen(controller: DashboardController, state: DashboardState) {
    val log = state.journal
    var resetDialog by rememberSaveable { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestLog by rememberUpdatedState(log)
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val snapshot = latestLog
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val output = checkNotNull(context.contentResolver.openOutputStream(uri))
                    output.bufferedWriter(Charsets.UTF_8).use { it.write(JourneyCsv.export(snapshot)) }
                }.isSuccess
            }
            exportMessage = if (ok) "A CSV napló mentve." else "A fájl nem menthető. Próbáld újra másik helyre."
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            val daily = state.daily
            val summary = if (!daily.started) "Még nincs mért út"
                else "${value(daily.distanceKm, 2)} km · ${if (daily.containsEstimate) "≈" else ""}${value(daily.averageL100)} l/100 km" +
                    if (daily.hasGaps) " · részleges" else ""
            Disclosure(R.drawable.dash_road, "Ma · ${state.today}", summary) {
                Text("${value(daily.fuelLiters, 2)} l · ${duration(daily.observedSeconds)}", fontSize = 14.sp)
                TripDetails(daily)
                Text("A napi összesítés éjfélkor újraindul. A demó külön számol.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { StatisticsPanel(log) }
        log.active?.let { record -> item(key = "active:${record.id}") { JourneyCard(record, active = true) } }
        if (state.simulated) item {
            Text("Aktuális demómérés", fontWeight = FontWeight.SemiBold)
            TripDetails(state.trip)
        }
        if (log.active != null || state.simulated) item {
            OutlinedButton(onClick = { resetDialog = true }) { Text("Útmérés nullázása") }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Utazások", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.align(Alignment.CenterVertically))
                TextButton(onClick = { exporter.launch("elm-utnaplo-${state.today}.csv") }, enabled = log.journeys.isNotEmpty() || log.active != null) { Text("CSV mentése") }
            }
            exportMessage?.let { Text(it, fontSize = 12.sp) }
            if (log.journeys.isNotEmpty()) Text("${log.journeys.size} mentett út · legfeljebb 200",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (log.journeys.isEmpty() && log.active == null) item {
            Text("Még nincs naplózott út. A következő valódi OBD-mérés automatikusan ide kerül.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(log.journeys, key = { it.id }) { JourneyCard(it) }
    }
    if (resetDialog) AlertDialog(onDismissRequest = { resetDialog = false }, title = { Text("Új mérés indítása?") },
        text = { Text("Az aktuális út lezárul és új mérés kezdődik. A napi összesítés és a mentett utak megmaradnak.") },
        confirmButton = { TextButton(onClick = { controller.resetTrip(); resetDialog = false }) { Text("Nullázás") } },
        dismissButton = { TextButton(onClick = { resetDialog = false }) { Text("Mégse") } })
}

@Composable
private fun JourneyCard(record: JourneyRecord, active: Boolean = false) {
    var expanded by rememberSaveable(record.id) { mutableStateOf(false) }
    val t = record.summary
    var priceDetails by rememberSaveable(record.id) { mutableStateOf(false) }
    Surface(onClick = { expanded = true }, shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (active) "Folyamatban · " else "") + date(record.startedAtMs), Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                DashIcon(R.drawable.dash_map, "Út részletei és térkép", 18, Coral)
            }
            val cost = record.estimatedCostHuf?.let { "≈${value(it, 0)} Ft" } ?: "— Ft"
            val price = record.petrolPrice
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${value(t.distanceKm, 2)}\u00a0km  ·  ${if (t.containsEstimate) "≈" else ""}${value(t.averageL100)}\u00a0l/100\u00a0km",
                        fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text("${duration(record.durationSeconds)} · ${value(t.fuelLiters, 2)} l" +
                        if (t.hasGaps) " · részleges" else "", style = MaterialTheme.typography.bodyMedium)
                }
                if (price == null) Text(cost, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else TextButton(onClick = { priceDetails = !priceDetails }, contentPadding = PaddingValues(0.dp)) {
                    Text(cost)
                    Box(Modifier.rotate(if (priceDetails) -90f else 90f)) {
                        DashIcon(R.drawable.dash_chevron, "Benzinköltség részletei", 16)
                    }
                }
            }
            val engine = record.stats.engine
            engine.secondsTo80?.let { time ->
                Text("80 °C · ${duration(time)}" + (engine.warmupKm?.let { " · ${value(it)} km" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (priceDetails && price != null) {
                val source = if (price.sourceUrl == PetrolPrice.MANUAL_SOURCE) "Saját tankolás" else "Holtankoljak.hu"
                Text("${value(price.hufPerLiter)} Ft/l · $source · ${date(price.fetchedAtMs)}" +
                    (if (price.cached) " · korábbi mentett ár" else "") +
                    (if (price.appliedAfterStart) " · utólag rögzített ár" else ""), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (expanded) JourneyDialog(record) { expanded = false }
}
