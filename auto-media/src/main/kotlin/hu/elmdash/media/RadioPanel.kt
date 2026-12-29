package hu.elmdash.media

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
private fun PlayerIcon(icon: Int, title: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), title, Modifier.size(24.dp))
    }
}

@Composable
fun RadioPanel() {
    val context = LocalContext.current
    val store = remember { RadioGraph.get(context) }
    val state by store.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var reorder by rememberSaveable { mutableStateOf(false) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    fun command(action: String, id: String? = null) {
        runCatching {
            val intent = Intent(context, DashboardMediaService::class.java).setAction(action).putExtra("station", id)
            if (action in setOf(DashboardMediaService.ACTION_PLAY, DashboardMediaService.ACTION_NEXT, DashboardMediaService.ACTION_PREVIOUS)) context.startForegroundService(intent) else context.startService(intent)
        }.onFailure { formError = "A rádió nem indítható: ${it.message}" }
    }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addError by remember { mutableStateOf<String?>(null) }
    val playing = state.playing || state.buffering
    val visible = state.stations.filter { station ->
        reorder || (RadioStore.matches(station.name, query) && (!favoritesOnly || station.id in state.favorites))
    }
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.selected.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(state.error ?: state.recoveryMessage ?: when {
                        state.buffering -> "Kapcsolódás…"
                        state.playing -> "Élő adás"
                        else -> "Szünetel"
                    }, style = MaterialTheme.typography.bodySmall, color = muted)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        PlayerIcon(R.drawable.radio_previous, "Előző állomás") { command(DashboardMediaService.ACTION_PREVIOUS) }
                        FilledIconButton(onClick = {
                            if (playing) command(DashboardMediaService.ACTION_PAUSE)
                            else command(DashboardMediaService.ACTION_PLAY, state.selected.id)
                        }) {
                            Icon(painterResource(if (playing) R.drawable.radio_pause else R.drawable.radio_play),
                                if (playing) "Szünet" else "Lejátszás")
                        }
                        PlayerIcon(R.drawable.radio_next, "Következő állomás") { command(DashboardMediaService.ACTION_NEXT) }
                        PlayerIcon(R.drawable.radio_stop, "Rádió leállítása") { command(DashboardMediaService.ACTION_STOP) }
                    }
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Automatikus indítás Android Autóval", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(state.autoPlayOnAa, onCheckedChange = store::autoPlay)
            }
            if (!reorder) {
                OutlinedTextField(query, { query = it }, placeholder = { Text("Állomás keresése") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!reorder) FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text("Kedvencek") })
                FilterChip(selected = reorder, onClick = { reorder = !reorder }, label = { Text(if (reorder) "Kész" else "Sorrend") })
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { adding = true }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("+ Saját") }
            }
        }
        if (visible.isEmpty()) item { Text("Nincs találat. Módosítsd a keresést vagy a kedvencszűrőt.") }
        items(visible, key = { it.id }) { station ->
            val favorite = station.id in state.favorites
            val selected = station.id == state.selectedId
            Surface(shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (reorder) {
                        Text(station.name, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                        TextButton(enabled = state.stations.first().id != station.id, onClick = { store.move(station.id, -1) }) { Text("↑ Fel") }
                        TextButton(enabled = state.stations.last().id != station.id, onClick = { store.move(station.id, 1) }) { Text("↓ Le") }
                    } else {
                        Row(Modifier.weight(1f).heightIn(min = 52.dp)
                            .clickable(onClickLabel = "Hallgatás") { command(DashboardMediaService.ACTION_PLAY, station.id) }
                            .padding(start = 12.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Icon(painterResource(R.drawable.radio_play), null, Modifier.size(18.dp), tint = if (selected) primary else muted)
                            Text(station.name, fontSize = 15.sp, lineHeight = 19.sp,
                                color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
                        }
                        IconToggleButton(checked = favorite, onCheckedChange = { store.toggleFavorite(station.id) }) {
                            Icon(painterResource(R.drawable.radio_favorite), "Kedvenc · ${station.name}", Modifier.size(21.dp),
                                tint = if (favorite) primary else muted.copy(alpha = .46f))
                        }
                        if (!station.builtIn) TextButton(enabled = !selected || !playing,
                            onClick = { store.remove(station.id) }) { Text("Törlés") }
                    }
                }
            }
        }
        item {
            Text("A rádió az OBD-től függetlenül mobilnetet vagy Wi-Fi-t használ. Térerőkiesés után újracsatlakozik, a kézi szünet elsőbbséget élvez.",
                style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    if (adding) AlertDialog(onDismissRequest = { adding = false },
        title = { Text("Saját rádió hozzáadása") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Állomás neve") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("Közvetlen stream URL") }, singleLine = true)
                Text("MP3, AAC, Ogg vagy HLS adatfolyamot adj meg. A weboldal címe, a védett vagy belépést igénylő adás nem használható.",
                    style = MaterialTheme.typography.bodySmall)
                addError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { store.add(name, url) }.onSuccess {
                    name = ""; url = ""; addError = null; adding = false
                }.onFailure { addError = it.message }
            }) { Text("Mentés") }
        },
        dismissButton = { TextButton(onClick = { adding = false }) { Text("Mégse") } })
}
