package hu.elmdash.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import hu.elmdash.connection.Diagnostics

@Composable
fun DiagnosticsScreen() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Diagnostics.enabled(context)) }
    var dsn by remember { mutableStateOf(Diagnostics.dsn(context)) }
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Opcionális hibajelentés saját Sentry szerverre vagy Sentry Cloudba. Összeomlások, alkalmazáslefagyások és kezelt naplózási hibák; app-/Android-verzió és műszaki hibaverem.")
        Row { Switch(enabled, { enabled = it }); Text("Hibajelentések küldése", Modifier.padding(12.dp)) }
        OutlinedTextField(dsn, { dsn = it }, label = { Text("Projekt DSN (HTTPS)") }, modifier = Modifier.fillMaxWidth())
        Text("Sentry → projekt → Settings → Client Keys (DSN). Nem a szerver főoldala és nem adminisztrátori token kell. GPS, útvonal, blokkfotó, jelszó és nyers hibaüzenet nem kerül a jelentésbe. Képernyőfelvétel és teljesítménykövetés nincs.")
        Button(onClick = { status = runCatching { Diagnostics.save(context, enabled, dsn); "Mentve." }.getOrElse { it.message ?: "Nem sikerült menteni." } }) { Text("Mentés") }
        OutlinedButton(onClick = { status = runCatching { "Tesztjelentés sorba állítva: ${Diagnostics.test()}. Ellenőrizd a Sentry Issues nézetben; ez még nem szerver-visszaigazolás." }.getOrElse { it.message ?: "Sikertelen teszt." } }) { Text("Tesztjelentés küldése") }
        Text(status)
    }
}
