package hu.elmdash.dashboard

import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import hu.elmdash.connection.*
import hu.elmdash.connection.receiptai.ChatGptReceipts
import hu.elmdash.obd.Pid
import hu.elmdash.trip.OdometerParser
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume

internal fun Double.kmLabel(): String = String.format(Locale.forLanguageTag("hu-HU"),
    if (this % 1.0 == 0.0) "%,.0f" else "%,.1f", this)

private fun OdometerReading.date() = if (time == 0L) "Korábbi adat" else
    Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy. MM. dd."))

private suspend fun readLocally(image: InputImage): Int? = suspendCancellableCoroutine { result ->
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    reader.process(image).addOnCompleteListener { task ->
        reader.close()
        if (result.isActive) result.resume(if (task.isSuccessful) OdometerParser.suggest(task.result.text) else null)
    }
}

private fun decode(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT < 28) return null
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val scale = minOf(1.0, 2048.0 / maxOf(info.size.width, info.size.height))
        decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
            (info.size.height * scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

@Composable
internal fun OdometerDialog(state: DashboardState, store: Odometer, close: () -> Unit) {
    val context = LocalContext.current
    val current = remember { store.latest() }
    val history = remember { store.history() }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(store.enabled) }
    var value by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pending by rememberSaveable { mutableStateOf(false) }
    val photoPath = rememberSaveable {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        File.createTempFile("odometer-", ".jpg", dir).absolutePath
    }
    val photo = remember(photoPath) { File(photoPath) }
    val uri = remember(photo) { FileProvider.getUriForFile(context, "${context.packageName}.receipts", photo) }
    DisposableEffect(photo) { onDispose { if (!pending) photo.delete() } }

    fun suggest(number: Int?) {
        value = number?.toString().orEmpty()
        message = if (number == null) "Nem egyértelmű az óraállás. Fotózd közelebbről vagy írd be kézzel."
            else "Ellenőrizd a számot az összesített óraállással."
    }

    fun scan(source: Uri) {
        busy = true
        confirm = false
        value = ""
        preview = null
        message = "Leolvasás a telefonon…"
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decode(context, source) }
                preview = bitmap
                val image = if (bitmap != null) InputImage.fromBitmap(bitmap, 0)
                    else withContext(Dispatchers.IO) { InputImage.fromFilePath(context, source) }
                suggest(readLocally(image))
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { suggest(null) }
            finally { busy = false; photo.delete() }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        pending = false
        if (taken) scan(uri) else photo.delete()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let(::scan) }
    var allowed by remember { mutableStateOf(store.notificationsAllowed()) }
    val notificationSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        allowed = store.notificationsAllowed()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted && store.notificationsAllowed()
        if (!allowed) message = "Engedélyezd az értesítéseket az Android beállításaiban."
    }
    val blocked = state.simulated || (state.phase == Phase.LIVE && state.telemetry.readings[Pid.SPEED]?.measuredFresh(state.nowMs, 2500) != 0.0)
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(12.dp).imePadding(),
            shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kilométeróra", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = close) { Text("Bezárás") }
                }
                current?.let { Text("Legutóbb ${it.km.kmLabel()} km  ·  ${it.date()}", style = MaterialTheme.typography.bodyMedium) }
                Text(when {
                    state.simulated -> "Demóban az óraállás nem módosítható."
                    blocked -> "Parkolj le, és várd meg a 0 km/h sebességjelzést."
                    else -> "Parkolás után fotózd le közelről az összesített számlálót (ODO). A napi számláló (TRIP) maradjon ki a képből."
                }, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !busy && !blocked, onClick = {
                        runCatching { pending = true; camera.launch(uri) }.onFailure {
                            pending = false; message = "Nincs elérhető kamera. Válassz fotót."
                        }
                    }) { Text("Fotózás") }
                    OutlinedButton(enabled = !busy && !blocked, onClick = {
                        runCatching { picker.launch("image/*") }.onFailure { message = "Nem nyitható meg a képválasztó." }
                    }) { Text("Képválasztás") }
                }
                preview?.let { image ->
                    Image(image.asImageBitmap(), "Fotó az óraállásról", Modifier.fillMaxWidth().heightIn(max = 170.dp))
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedTextField(value, {
                    value = it.replace(" ", "").take(9)
                    confirm = false
                    message = ""
                }, label = { Text("Óraállás (km)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), enabled = !busy && !blocked,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                val km = value.replace(',', '.').toDoubleOrNull()?.takeIf {
                    it in 0.0..999999.9 && value.matches(Regex("""\d{1,6}([.,]\d)?"""))
                }
                val unusual = current != null && km != null && (km < current.km || km - current.km > 10000)
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
                if (unusual) Text("Az érték kisebb a korábbinál vagy több mint 10 000 km az eltérés. Ellenőrizd még egyszer.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Button(enabled = km != null && !busy && !blocked, modifier = Modifier.fillMaxWidth(), onClick = {
                    if (unusual && !confirm) confirm = true
                    else runCatching { store.save(checkNotNull(km), state.journal) }.onSuccess { close() }
                        .onFailure { message = "A mentés nem sikerült." }
                }) { Text(if (confirm) "Megerősítem és mentem" else "Óraállás mentése") }
                preview?.let { image ->
                    Text("A fotót helyben olvassuk be. Csak az alábbi gombbal küldöd el az OpenAI-nak, helyadat nélkül.",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(enabled = !busy && !blocked, onClick = {
                        busy = true
                        confirm = false
                        message = "ChatGPT-leolvasás…"
                        scope.launch {
                            try {
                                val ai = ChatGptReceipts(context)
                                if (ai.store.selected() == null) {
                                    message = "Előbb lépj be a Bejelentkezés és fiókok menüben."
                                } else {
                                    val bytes = withContext(Dispatchers.Default) {
                                        ByteArrayOutputStream().use { out ->
                                            check(image.compress(Bitmap.CompressFormat.JPEG, 90, out))
                                            out.toByteArray()
                                        }
                                    }
                                    suggest(ai.readOdometer(bytes))
                                }
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { message = "A ChatGPT-leolvasás nem sikerült. Ellenőrizd a belépést vagy írd be kézzel." }
                            finally { busy = false }
                        }
                    }) { Text("Leolvasás ChatGPT-vel") }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Havi vagy ${Odometer.INTERVAL_KM} km-es emlékeztető", Modifier.weight(1f))
                    Switch(enabled, { requested ->
                        store.enabled = requested
                        enabled = requested
                        if (requested && !allowed && Build.VERSION.SDK_INT >= 33)
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    })
                }
                if (enabled && !allowed) {
                    TextButton(onClick = {
                        notificationSettings.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    }) { Text("Értesítések engedélyezése az Androidban") }
                } else if (enabled) {
                    Text("Az első élő kapcsolatnál, utána havonta vagy ${Odometer.INTERVAL_KM} naplózott km után szól, amikor az autó áll.",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (history.size > 1) {
                    Text("Korábbi óraállások", style = MaterialTheme.typography.titleMedium)
                    history.drop(1).take(6).forEach { Text("${it.date()}    ·    ${it.km.kmLabel()} km") }
                }
            }
        }
    }
}
