package hu.elmdash.dashboard

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import hu.elmdash.connection.*
import hu.elmdash.connection.receiptai.ChatGptReceipts
import kotlinx.coroutines.*

@Composable
internal fun AccountsDialog(controller: DashboardController, close: () -> Unit) {
    var page by remember { mutableStateOf("") }
    val back = { if (page.isEmpty()) close() else page = "" }
    Dialog(onDismissRequest = back, properties = DialogProperties(
        usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn
    )) {
        Surface(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(12.dp).imePadding(),
            shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(page.ifEmpty { "Bejelentkezés" }, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = back) { Text(if (page.isEmpty()) "Bezárás" else "Vissza") }
                }
                when (page) {
                    "WebDAV" -> WebDavLogin(controller, back)
                    "Útinform · NAP" -> TrafficSettingsScreen()
                    else -> AccountList(controller) { page = it }
                }
            }
        }
    }
}

@Composable
private fun AccountList(controller: DashboardController, open: (String) -> Unit) {
    val context = LocalContext.current
    val ai = remember { ChatGptReceipts(context) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var message by remember { mutableStateOf("") }
    var signed by remember { mutableStateOf(runCatching {
        ai.store.selected()?.optString("access_token")?.isNotBlank() == true
    }.getOrDefault(false)) }
    val route = controller.routeConfig()
    val nap = remember { runCatching { TrafficSettings(context).load() }.getOrNull() }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ChatGPT", style = MaterialTheme.typography.titleMedium)
        Text(if (signed) "Mentett fiók a blokkfelismeréshez." else "A tankolási blokkok felismeréséhez.")
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            if (job != null) {
                job?.cancel()
                message = "A bejelentkezést megszakítottad."
            } else {
                message = "Lépj be a böngészőben, majd térj vissza az appba."
                job = scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        ai.login(if (signed) ai.store.active else null) { url ->
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                        signed = true
                        message = "Sikeres bejelentkezés."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = "A belépés nem sikerült. Ellenőrizd a böngészőt és próbáld újra."
                    } finally { job = null }
                }
                job?.start()
            }
        }) { Text(if (job != null) "Megszakítás" else if (signed) "Újbóli bejelentkezés" else "Belépés a ChatGPT-be") }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text("WebDAV", style = MaterialTheme.typography.titleMedium)
        Text(when {
            route.password.isBlank() -> "Az útvonalak feltöltéséhez add meg a belépési adatokat."
            route.upload -> "Adatok mentve · automatikus feltöltés aktív"
            else -> "Adatok mentve · feltöltés kikapcsolva"
        })
        OutlinedButton({ open("WebDAV") }, Modifier.fillMaxWidth(), enabled = job == null) {
            Text(if (route.password.isBlank()) "WebDAV-belépés" else "WebDAV-fiók módosítása")
        }
        if (route.password.isNotBlank()) BackupControls()
        HorizontalDivider()
        Text("Útinform · NAP", style = MaterialTheme.typography.titleMedium)
        Text(when {
            nap == null || nap.url.isBlank() -> "Előfizetési link szükséges. A Közeli események enélkül is működik."
            nap.enabled -> "Link mentve · figyelés engedélyezve"
            else -> "Link mentve · figyelés kikapcsolva"
        })
        OutlinedButton({ open("Útinform · NAP") }, Modifier.fillMaxWidth(), enabled = job == null) {
            Text("NAP-portál és előfizetési link")
        }
    }
}

@Composable
private fun WebDavLogin(controller: DashboardController, done: () -> Unit) {
    val initial = remember { controller.routeConfig() }
    var server by remember { mutableStateOf(initial.server) }
    var folder by remember { mutableStateOf(initial.folder) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf("") }
    var upload by remember { mutableStateOf(initial.upload) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(server, { server = it.trim() }, Modifier.fillMaxWidth(), enabled = !busy,
            label = { Text("WebDAV alap-URL (HTTPS)") }, singleLine = true)
        OutlinedTextField(folder, { folder = it }, Modifier.fillMaxWidth(), enabled = !busy,
            label = { Text("Célmappa") }, singleLine = true)
        OutlinedTextField(username, { username = it }, Modifier.fillMaxWidth(), enabled = !busy,
            label = { Text("Felhasználónév") }, singleLine = true)
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), enabled = !busy,
            label = { Text("Jelszó / alkalmazásjelszó") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            visualTransformation = PasswordVisualTransformation())
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Útvonalak automatikus feltöltése", Modifier.weight(1f))
            Switch(upload, { upload = it }, enabled = !busy)
        }
        Text("A próba csak a szerver elérését ellenőrzi. Bekapcsolt feltöltésnél mentés után a függő utak is elindulhatnak.",
            style = MaterialTheme.typography.bodySmall)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && username.isNotBlank() && password.isNotBlank() && server.isNotBlank(),
            onClick = {
                val config = initial.copy(server = server, folder = folder, username = username.trim(), password = password, upload = upload)
                busy = true
                error = ""
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { WebDavClient().checkAccess(config) }
                        controller.saveRouteConfig(config)
                        done()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: DavFailure) {
                        error = if (e.code == 401 || e.code == 403) "A szerver elutasította a belépést. Ellenőrizd a felhasználónevet és az alkalmazásjelszót."
                            else "Ellenőrizd a WebDAV alapcímet. A szerver válasza HTTP ${e.code}."
                    } catch (_: IllegalArgumentException) {
                        error = "Ellenőrizd a HTTPS-címet, a mappát és a felhasználónevet."
                    } catch (_: Exception) {
                        error = "A kapcsolat ellenőrzése vagy a mentés nem sikerült."
                    } finally { busy = false }
                }
            }) { Text(if (busy) "Ellenőrzés…" else "Belépés és mentés") }
    }
}

@Composable
internal fun BackupControls() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AppBackup.enabled(context)) }
    var status by remember { mutableStateOf(AppBackup.status(context)) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        while (isActive) {
            status = AppBackup.status(context)
            delay(2000)
        }
    }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("Napi adatmentés", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(enabled, { value ->
            error = runCatching { AppBackup.configure(context, value) }.isFailure
            enabled = AppBackup.enabled(context)
        })
    }
    Text("A mentett WebDAV-cél ELM-Dash-mentes mappájába kerül az útnapló, a beállítások, a GPS-adatok és a blokkfotók. Három váltott ZIP, jelszavak nélkül, nem díjköteles hálózaton.",
        style = MaterialTheme.typography.bodySmall)
    if (error) Text("Előbb mentsd a WebDAV-belépési adatokat.", color = MaterialTheme.colorScheme.error)
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    if (enabled) OutlinedButton(onClick = { AppBackup.now(context) }, modifier = Modifier.fillMaxWidth()) {
        Text("Mentés most")
    }
}
