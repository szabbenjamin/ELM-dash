package hu.elmdash.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.elmdash.connection.*
import hu.elmdash.connection.receiptai.ChatGptReceipts
import hu.elmdash.connection.receiptai.ReceiptAiException
import hu.elmdash.trip.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val locale = Locale.forLanguageTag("hu-HU")
private fun format(n: Double?, digits: Int = 1) = n?.let { String.format(locale, "%,.${digits}f", it) } ?: "—"
private fun whenRead(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("yyyy. MM. dd. HH:mm"))
private val muted get() = androidx.compose.ui.graphics.Color(0xFFA8AFBA)

@Composable
internal fun VehicleOverviewPanel(controller: DashboardController, state: DashboardState, odo: Double?,
                                connect: () -> Unit, service: () -> Unit, journal: () -> Unit, accounts: () -> Unit) {
    val context = LocalContext.current
    val records = state.journal.journeys
    val report by controller.faults.collectAsStateWithLifecycle()
    val stats by produceState<VehicleOverview?>(null, records, state.today) {
        value = controller.overview(records, state.today)
    }
    val comparison = remember(records) { TripPatterns.compare(records) }
    val jobs = remember(context, state.today, odo) {
        val store = MaintenanceStore(context)
        upcomingWork(store.entries(), store.inspectionDue, state.today, odo)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats?.let { HistoryCard(it, journal) }
        val next = jobs.firstOrNull()
        if (next == null) {
            MenuRow(R.drawable.dash_tool, "Karbantartás", "Szerviz vagy vizsgahatáridő megadása", onClick = service)
        } else {
            Disclosure(R.drawable.dash_tool, "Következő karbantartás", workLabel(next), highlight = next.soon) {
                for (work in jobs) Text(workLabel(work), style = MaterialTheme.typography.bodyMedium,
                    color = if (work.soon) MaterialTheme.colorScheme.tertiary else LocalContentColor.current)
                if (jobs.any { it.km != null }) Text(odo?.let { "Utoljára rögzített óraállás · ${format(it, 0)} km" }
                    ?: "A kilométeres határidőhöz rögzíts óraállást.", style = MaterialTheme.typography.bodySmall, color = muted)
                TextButton(onClick = service) { Text("Szerviz megnyitása") }
            }
        }
        FaultPanel(state, report, controller::requestFaultScan, connect)
        Observations(records, comparison, report.report, accounts)
    }
}

private fun workLabel(job: UpcomingWork): String {
    val whenDue = listOfNotNull(job.date?.format(DateTimeFormatter.ofPattern("yyyy. MM. dd.")),
        job.km?.let { "${format(it, 0)} km" }).joinToString(" vagy ")
    val suffix = if (job.due) " · Esedékes" else if (job.soon) " · Hamarosan" else ""
    return "${job.name} · $whenDue$suffix"
}

@Composable
private fun HistoryCard(data: VehicleOverview, open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                DashIcon(R.drawable.dash_road, size = 20, tint = Coral)
                Text("Összesített átlag", Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                if (data.average != null) Text((if (data.estimated) "≈" else "") + "${format(data.average)} l/100 km",
                    fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                DashIcon(R.drawable.dash_chevron, size = 15, tint = muted)
            }
            if (data.trips == 0) Text("Az első lezárt út után itt látod a távokat és az átlagot.",
                style = MaterialTheme.typography.bodyMedium, color = muted)
            else {
                if (data.average == null) Text("Még nincs elég fogyasztással együtt mért útszakasz.", color = muted,
                    style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = muted.copy(alpha = .17f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.periods.forEach { period ->
                        Column(Modifier.weight(1f)) {
                            Text("${period.days} nap", color = muted, fontSize = 13.sp, lineHeight = 17.sp)
                            Text("${format(period.km, if ((period.km ?: 0.0) < 100) 1 else 0)} km",
                                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
                        }
                    }
                }
                Text("${data.trips} mentett út · ${format(data.totalKm, 1)} km · ${data.firstDay} óta",
                    color = muted, style = MaterialTheme.typography.bodySmall)
                if (data.partial && data.average != null) Text("Részleges adatok · az átlag alapja ${format(data.pairedKm, 1)} km",
                    color = muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun FaultPanel(state: DashboardState, status: FaultStatus, scan: () -> Unit, connect: () -> Unit) {
    val report = status.report
    val label = when {
        status.reading -> "Kiolvasás folyamatban…"
        status.error != null -> "Sikertelen kiolvasás"
        report == null -> "Még nincs mentett kiolvasás"
        else -> {
            val count = if (report.stored == null || report.pending == null) "Részleges · ${report.count} kód"
                else "${report.count} kód"
            "$count · ${whenRead(report.at)}"
        }
    }
    Disclosure(R.drawable.dash_engine, "OBD-hibakódok", label, highlight = (report?.count ?: 0) > 0) {
        if (report != null) {
            fun codes(values: List<String>?) = values?.joinToString()?.ifBlank { "Nincs kód" } ?: "Nincs értékelhető válasz"
            Text("Utolsó leolvasás · ${whenRead(report.at)}", style = MaterialTheme.typography.bodySmall, color = muted)
            Text("Tárolt · ${codes(report.stored)}")
            Text("Függő · ${codes(report.pending)}")
        }
        status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("A motorvezérlő szabványos, károsanyag-kibocsátáshoz kapcsolódó kódjait olvassa. Kódot nem töröl.",
            style = MaterialTheme.typography.bodySmall, color = muted)
        if (!state.active) OutlinedButton(onClick = connect) { Text("OBD csatlakoztatása") }
        else {
            if (!state.canReadCodes()) Text("Élő kapcsolatra és friss, 0 km/h-s mérésre van szükség.",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = scan, enabled = !status.reading && state.canReadCodes()) { Text("Hibakódok kiolvasása") }
        }
    }
}

@Composable
private fun Observations(records: List<JourneyRecord>, comparison: TripComparison, faults: FaultReport?, accounts: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf(false) }
    var answer by remember(records, faults) { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val target = comparison.target
    val first = comparison.observations.firstOrNull()
    val label = when {
        first != null -> "${first.title} · ${format(first.actual)} ${first.unit}"
        target == null -> "Még nincs összehasonlítható út"
        comparison.peers < 5 -> "Tanulás · ${comparison.peers}/5 hasonló út"
        comparison.checked == 0 -> "Kevés összevethető mérés"
        else -> "Nem látszik jelentős eltérés a hasonló utaktól"
    }
    Disclosure(R.drawable.dash_pulse, "Szokatlan értékek", label, highlight = first != null) {
        if (target != null) Text("${whenRead(target.startedAtMs)} · ${format(target.summary.distanceKm)} km",
            style = MaterialTheme.typography.bodyMedium)
        for (value in comparison.observations) {
            Text("${value.title} · ${format(value.actual)} ${value.unit}, jellemzően ${format(value.usual)} ${value.unit}")
        }
        Text("A telefon a legutóbbi értékelhető utat hasonló hosszúságú és tempójú korábbi utakkal veti össze. Legalább öt hasonló út kell. Az eltérés önmagában nem igazol hibát.",
            style = MaterialTheme.typography.bodySmall, color = muted)
        if (target != null || faults != null) {
            HorizontalDivider()
            Text("Kérésedre legfeljebb 12 út műszaki összesítése és a legutóbbi hibakódok kerülnek a ChatGPT-hez. Név, rendszám, GPS és útvonal nélkül.",
                style = MaterialTheme.typography.bodySmall, color = muted)
            Button(enabled = !waiting, onClick = {
                waiting = true
                error = null
                answer = null
                scope.launch {
                    try {
                        val ai = ChatGptReceipts(context)
                        if (ai.store.selected() == null) accounts()
                        else answer = ai.analyzeVehicle(records, faults)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ReceiptAiException) {
                        error = e.message
                    } catch (_: Exception) {
                        error = "Az elemzés nem sikerült. Ellenőrizd a kapcsolatot és a ChatGPT-belépést."
                    } finally {
                        waiting = false
                    }
                }
            }) { Text(if (waiting) "Elemzés…" else "Elemzés ChatGPT-vel") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            answer?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
