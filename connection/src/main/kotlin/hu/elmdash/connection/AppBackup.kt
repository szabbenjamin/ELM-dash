package hu.elmdash.connection

import android.content.Context
import android.util.Xml
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Only application-owned data. Never copy platform databases, login stores or WorkManager queues. */
internal object BackupArchive {
    private val stores = listOf("elm-dashboard", "elm-journal", "elm-maintenance", "elm-parking",
        "elm-radio", "elm-petrol-price", "elm-journey-notifications", "elm-route-settings", "nearby")

    private fun preferences(out: OutputStream, values: Map<String, *>) {
        val xml = Xml.newSerializer()
        xml.setOutput(out, "UTF-8")
        xml.startDocument("UTF-8", true)
        xml.startTag(null, "map")
        values.forEach { (key, value) ->
            val type = when (value) {
                is Boolean -> "boolean"
                is Int -> "int"
                is Long -> "long"
                is Float -> "float"
                is String -> "string"
                is Set<*> -> "set"
                else -> error("Unsupported preference")
            }
            xml.startTag(null, type).attribute(null, "name", key)
            when (value) {
                is String -> xml.text(value)
                is Set<*> -> value.forEach { xml.startTag(null, "string").text(it as String).endTag(null, "string") }
                else -> xml.attribute(null, "value", value.toString())
            }
            xml.endTag(null, type)
        }
        xml.endTag(null, "map")
        xml.endDocument()
        xml.flush()
    }

    fun create(context: Context, target: File, checkActive: () -> Unit = {}) {
        val routes = RouteRecorder.directory(context)
        val photos = File(context.noBackupFilesDir, "receipt-photos")
        fun files(dir: File): List<File> {
            if (!dir.exists()) return emptyList()
            return (dir.listFiles() ?: throw IOException()).filter { it.isFile && it.canonicalFile == File(dir.canonicalFile, it.name) }
        }
        val logs = files(routes)
        if (logs.any { it.extension == "open" }) throw IOException("Active trip")
        val sources = logs.filter { it.extension in setOf("jsonl", "html", "sent") } +
            files(photos).filter { it.extension == "jpg" }
        val snapshot = sources.associateWith { it.length() to it.lastModified() }
        val prefs = stores.associateWith { name ->
            val values = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (name == "elm-route-settings") values.filterKeys { it in setOf("record", "storageLimitGb", "folder") }
            else values.filterKeys { it !in setOf("password", "secret", "token", "access_token", "refresh_token") }
        }
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            zip.setLevel(3)
            zip.putNextEntry(ZipEntry("format.txt"))
            zip.write("ELM Dash v1\n${context.packageName}\n${java.time.Instant.now()}\n".toByteArray())
            zip.closeEntry()
            for ((name, values) in prefs) {
                if (values.isEmpty()) continue
                zip.putNextEntry(ZipEntry("shared_prefs/$name.xml"))
                preferences(zip, values)
                zip.closeEntry()
            }
            val buffer = ByteArray(65536)
            for (file in sources) {
                checkActive()
                zip.putNextEntry(ZipEntry("no_backup/${file.parentFile!!.name}/${file.name}"))
                file.inputStream().use { input ->
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        checkActive()
                        zip.write(buffer, 0, count)
                    }
                }
                zip.closeEntry()
            }
        }
        if (snapshot.any { (file, before) -> !file.exists() || before != (file.length() to file.lastModified()) } ||
            files(routes).any { it.extension == "open" } ||
            prefs["elm-journal"] != context.getSharedPreferences("elm-journal", Context.MODE_PRIVATE).all) {
            throw IOException("Data changed")
        }
    }
}

object AppBackup {
    const val FOLDER = "ELM-Dash-mentes"
    private const val WORK = "elm-full-backup"
    internal val lock = Mutex()
    internal fun prefs(c: Context) = c.getSharedPreferences(WORK, Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).contains("target")
    fun status(c: Context): String = with(prefs(c)) {
        listOfNotNull(getString("status", null), getString("last", null)).joinToString("\n")
    }

    fun configure(c: Context, enable: Boolean) {
        val wm = WorkManager.getInstance(c)
        val settings = prefs(c)
        if (!enable) {
            settings.edit().remove("target").putString("status", "Automatikus mentés kikapcsolva").apply()
            wm.cancelAllWorkByTag(WORK)
            return
        }
        val config = RouteSettings(c).load()
        require(config.password.isNotBlank() && config.username.isNotBlank())
        val target = config.targetId()
        val editor = settings.edit()
        if (settings.getString("target", null) != target) {
            editor.putString("prefix", UUID.randomUUID().toString()).putInt("slot", 1).remove("last")
        }
        check(editor.putString("target", target).putString("status", "Mentés ütemezve").commit())
        val request = PeriodicWorkRequestBuilder<AppBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints()).addTag(WORK).build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
        .setRequiresStorageNotLow(true).build()

    fun now(c: Context) {
        if (!enabled(c)) return
        prefs(c).edit().putString("status", "Mentés ütemezve").apply()
        WorkManager.getInstance(c).enqueueUniqueWork("$WORK-now", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<AppBackupWorker>().setConstraints(constraints()).addTag(WORK).build())
    }
}

class AppBackupWorker(c: Context, params: WorkerParameters) : CoroutineWorker(c, params) {
    override suspend fun doWork() = withContext(Dispatchers.IO) {
        AppBackup.lock.withLock { backup() }
    }

    private suspend fun backup(): Result {
        val context = applicationContext
        val prefs = AppBackup.prefs(context)
        val target = prefs.getString("target", null) ?: return Result.success()
        val prefix = prefs.getString("prefix", null) ?: return Result.failure()
        val slot = prefs.getInt("slot", 1)
        val file = File(context.cacheDir, "ELM-$prefix-$slot.zip")
        val task = currentCoroutineContext()
        fun active() {
            task.ensureActive()
            if (isStopped || prefs.getString("prefix", null) != prefix ||
                prefs.getString("target", null) != target) throw CancellationException()
        }
        fun status(text: String) { prefs.edit().putString("status", text).apply() }
        return try {
            val config = RouteSettings(context).load()
            if (config.targetId() != target || config.password.isBlank()) {
                status("A WebDAV-cél megváltozott. Engedélyezd újra a mentést.")
                return Result.failure()
            }
            status("Mentés összeállítása…")
            BackupArchive.create(context, file, ::active)
            active()
            if (RouteSettings(context).load().targetId() != target) throw IOException()
            status("Mentés feltöltése…")
            val destination = config.copy(folder = config.folder.trimEnd('/') + "/" + AppBackup.FOLDER)
            val client = WebDavClient()
            client.upload(destination, file)
            active()
            client.checkBackup(destination, file)
            active()
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd. HH:mm"))
            check(prefs.edit().putString("last", "Utolsó sikeres mentés: $stamp · $slot/3")
                .putString("status", "Mentés kész").putInt("slot", slot % 3 + 1).commit())
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val retry = (e is IOException || e is DavFailure && e.retryable) && runAttemptCount < 4
            status(when {
                retry -> "A mentés később újrapróbálkozik."
                e is DavFailure -> "WebDAV-hiba (HTTP ${e.code}). Ellenőrizd a hozzáférést."
                else -> "Sikertelen mentés. Ellenőrizd a tárhelyet és a WebDAV-beállításokat."
            })
            if (retry) Result.retry() else Result.failure()
        } finally { file.delete() }
    }
}
