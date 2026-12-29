package hu.elmdash.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.elmdash.connection.DashboardController
import hu.elmdash.connection.DashboardState
import hu.elmdash.trip.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun value(n: Double?, digits: Int = 1) = n?.let { String.format(Locale.forLanguageTag("hu-HU"), "%.${digits}f", it) } ?: "—"
private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy.MM.dd. HH:mm"))
@Composable
private fun TankCard(tank: TankEstimate, range: RangeEstimate) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(onClick = { expanded = !expanded }, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Becsült üzemanyagszint", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Box(Modifier.rotate(if (expanded) -90f else 90f)) {
                    DashIcon(R.drawable.dash_chevron, if (expanded) "Becslés elrejtése" else "Becslés részletei", 18, Coral)
                }
            }
            if (tank.percent == null) {
                Text("A szint és a hatótáv az első teletankolás után becsülhető.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("≈${value(tank.percent, 0)}% · ${value(tank.remainingLiters)} l", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium)
                    Text(range.displayKm?.let { "≈$it km" } ?: "— km", fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold, color = Coral)
                }
                LinearProgressIndicator(progress = { ((tank.percent ?: 0.0) / 100).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceVariant)
            }
            if (tank.hasGaps || (range.uncertain && range.km != null)) {
                Text("Hiányos mérés. A valós hatótáv kisebb is lehet.", color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall)
            }
            if (expanded) {
                tank.fullAtMs?.let { at ->
                    Text("Az utolsó teletankolás (${date(at)}) óta mért fogyasztás ${value(tank.consumedLiters, 2)} l.",
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(if (range.km != null) "${value(range.averageL100)} l/100 km · ${range.basis}"
                    else "A hatótávhoz legalább 1 km fogyasztással együtt mért szakasz kell.", fontSize = 13.sp)
                Text("45 literes tank. A becslés a teletankolás óta mért fogyasztásból készül. Levont tartalék ${value(tank.reserveLiters)} l.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Tanult szorzó ${value(tank.learnedFactor, 3)}× · ${tank.learningSamples} értékelhető tankolás",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun FuelScreen(controller: DashboardController, state: DashboardState) {
    val log = state.journal
    var refuelDialog by rememberSaveable { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<String?>(null) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { TankCard(log.tank, state.range) }
        item {
            Button(onClick = { refuelDialog = true }, enabled = !state.simulated, modifier = Modifier.fillMaxWidth()) {
                Text("Tankoltam")
            }
            if (state.simulated) Text("Demó alatt a valódi tank és napló nem módosul.", fontSize = 12.sp)
            Text("Részleges vagy teletankolás blokkról vagy kézzel.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        item { Text("Tankolási napló", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        if (log.refills.isEmpty()) item { Text("Még nincs rögzített tankolás.") }
        items(log.refills, key = { "refill:${it.id}" }) { refill ->
            var expanded by rememberSaveable(refill.id) { mutableStateOf(false) }
            Surface(onClick = { expanded = !expanded }, shape = RoundedCornerShape(15.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(date(refill.atMs) + if (refill.isFull) " · Tele tank" else " · Részleges",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Text("${value(refill.pumpedLiters, 2)} l  ·  ${value(refill.totalPaidHuf, 0)} Ft",
                                fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                            refill.station?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                        refill.receiptPhoto?.let { photo ->
                            IconButton(onClick = { receipt = photo }) {
                                DashIcon(R.drawable.dash_camera, "Blokkfotó megnyitása", 20, Coral)
                            }
                        }
                        Box(Modifier.rotate(if (expanded) -90f else 90f)) {
                            DashIcon(R.drawable.dash_chevron, if (expanded) "Bezárás" else "Tankolás részletei", 18, Coral)
                        }
                    }
                    if (!expanded) return@Column
                    Text(refill.fuelName ?: "Benzintípus nincs megadva", fontWeight = FontWeight.Medium)
                    refill.totalPaidHuf?.let { Text("${value(refill.hufPerLiter, 1)} Ft/l", fontSize = 13.sp) }
                    refill.differenceLiters?.let { difference ->
                        Text("Teljes ciklus tankolása − becslés: ${value(difference, 2)} l (${value(refill.differencePercent)}%). Pozitív: az app kevesebbet becsült.", fontSize = 12.sp)
                        Text(if (refill.previousHasGaps) "Adathiány miatt ez nem tiszta becslési hiba; kalibrációra nem használható."
                            else "Mért tankolás / nyers becslés: ${value(refill.suggestedMultiplier, 3)}. Megbízható, legalább 10 literes szakasznál automatikus, csak felfelé történő tanulás.", fontSize = 12.sp)
                    }
                    refill.previousConsumedLiters?.let {
                        Text("Előző teletankolás óta megfigyelt: ${value(it, 2)} l" + if (refill.previousHasGaps) " • adathiányos" else "", fontSize = 12.sp)
                    }
                }
            }
        }
    }
    if (refuelDialog) RefuelDialog(onDismiss = { refuelDialog = false }, onSave = { name, liters, total, photo, full, station ->
        controller.recordRefill(liters, total, name, photo, full, station)
        refuelDialog = false
    })
    receipt?.let { ReceiptPhotoDialog(it) { receipt = null } }
}
