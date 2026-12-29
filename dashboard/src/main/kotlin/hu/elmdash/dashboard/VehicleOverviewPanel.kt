package hu.elmdash.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    val review by controller.reviews.collectAsStateWithLifecycle()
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
        Observations(records, comparison, review, report.report, accounts)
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
internal fun TripReviewDialog(controller: DashboardController, close: () -> Unit) {
    val review by controller.reviews.collectAsStateWithLifecycle()
    AlertDialog(onDismissRequest = close, title = { Text("Szokatlan értékek") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                ReviewDetails(review)
                Text("Az eltérés önmagában nem igazol hibát.", color = muted)
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Rendben") } })
}

@Composable
private fun ReviewDetails(review: ReviewStatus) {
    val last = review.last
    if (last != null) {
        val reason = if (last.distanceTriggered) "100 km-es ellenőrzés" else "Heti ellenőrzés"
        Text(reason, fontWeight = FontWeight.SemiBold)
        Text(whenRead(last.atMs), style = MaterialTheme.typography.bodySmall, color = muted)
        Text("${last.trips} út · ${format(last.distanceKm)} km · ${last.compared} összevethető út",
            style = MaterialTheme.typography.bodySmall, color = muted)
        if (last.compared == 0) Text("Még nincs elég összehasonlítható mérés.")
        else if (last.findings.isEmpty()) Text("Az összevethető utakon nem látszott jelentős eltérés.")
        else {
            Text("${last.flaggedTrips} úton volt eltérés. Mutatónként a legnagyobb különbség látható.",
                style = MaterialTheme.typography.bodySmall)
            var all by remember(last.atMs) { mutableStateOf(false) }
            for ((start, metric) in if (all) last.findings else last.findings.take(3)) {
                Text("${metric.title} · ${format(metric.actual)} ${metric.unit}", color = MaterialTheme.colorScheme.tertiary)
                Text("Jellemzően ${format(metric.usual)} ${metric.unit} · ${whenRead(start)}",
                    style = MaterialTheme.typography.bodySmall, color = muted)
            }
            if (last.findings.size > 3) TextButton(onClick = { all = !all }) {
                Text(if (all) "Kevesebb" else "További ${last.findings.size - 3} eltérés")
            }
        }
    }
    val due = review.dueAtMs
    if (due != null) {
        Text("Következő ellenőrzés · ${format(review.pendingKm.coerceAtMost(99.9))} / 100 km",
            style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { (review.pendingKm / ReviewSchedule.INTERVAL_KM).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth())
        Text("Tervezett időpont · ${whenRead(due)}", style = MaterialTheme.typography.bodySmall, color = muted)
    } else Text("A következő ellenőrzéshez új útra van szükség.", style = MaterialTheme.typography.bodySmall, color = muted)
}

@Composable
private fun Observations(records: List<JourneyRecord>, comparison: TripComparison, review: ReviewStatus, faults: FaultReport?, accounts: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf(false) }
    var answer by remember(records, faults) { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val target = comparison.target
    val last = review.last
    val hasNewTrip = target != null && (last == null || target.endedAtMs!! > last.atMs)
    val first = comparison.observations.firstOrNull()?.takeIf { hasNewTrip }
    val hasFindings = last != null && last.flaggedTrips > 0
    val label = when {
        first != null -> "${first.title} · ${format(first.actual)} ${first.unit}"
        hasFindings -> "Legutóbbi ellenőrzés · ${last.flaggedTrips} úton volt eltérés"
        last != null && last.compared > 0 -> "Legutóbbi ellenőrzés · nincs jelentős eltérés"
        target == null -> "Automatikus ellenőrzés hetente vagy 100 km után"
        comparison.peers < 5 -> "Tanulás · ${comparison.peers}/5 hasonló út"
        comparison.checked == 0 -> "Kevés összevethető mérés"
        else -> "Nem látszik jelentős eltérés a hasonló utaktól"
    }
    Disclosure(R.drawable.dash_pulse, "Szokatlan értékek", label, highlight = first != null || hasFindings) {
        ReviewDetails(review)
        if (target != null && hasNewTrip) {
            HorizontalDivider()
            Text("Legutóbbi út · ${whenRead(target.startedAtMs)} · ${format(target.summary.distanceKm)} km",
                style = MaterialTheme.typography.bodyMedium)
            for (value in comparison.observations) {
                Text("${value.title} · ${format(value.actual)} ${value.unit}, jellemzően ${format(value.usual)} ${value.unit}")
            }
        }
        Text("A telefon hetente vagy 100 km után ellenőrzi az új, lezárt utakat. Legalább öt hasonló korábbi út kell az összevetéshez. Csak eltérésről küld értesítést. Az eltérés önmagában nem igazol hibát.",
            style = MaterialTheme.typography.bodySmall, color = muted)
        Text("A vizsgálat kiterjed a fogyasztásra, a bemelegedésre, a meleg alapjáratra, a töltésre, a terhelésre, a levegőellátásra és a támogatott keverékkorrekciókra. A méréseket a Naplóban, az út részleteinél találod.",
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
