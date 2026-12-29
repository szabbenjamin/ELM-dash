package hu.elmdash.connection

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBackupTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test fun archiveIncludesUserFilesAndTypedSettingsWithoutCredentials() {
        context.getSharedPreferences("elm-radio", 0).edit().putStringSet("favorites", setOf("A&B"))
            .putBoolean("active", true).commit()
        context.getSharedPreferences("elm-chatgpt", 0).edit().putString("secret", "private").commit()
        context.getSharedPreferences("elm-route-settings", 0).edit().putString("secret", "private")
            .putInt("storageLimitGb", 10).commit()
        val route = File(RouteRecorder.directory(context).apply { mkdirs() }, "test.jsonl")
        route.writeText("test")
        val photo = File(context.noBackupFilesDir, "receipt-photos/test.jpg")
        photo.parentFile!!.mkdirs()
        photo.writeBytes(byteArrayOf(1, 2, 3))
        val out = File(context.cacheDir, "backup.zip")
        BackupArchive.create(context, out)
        ZipFile(out).use { zip ->
            fun bytes(name: String) = zip.getInputStream(zip.getEntry(name)).use { it.readBytes() }
            assertArrayEquals(route.readBytes(), bytes("no_backup/routes-v1/test.jsonl"))
            assertArrayEquals(photo.readBytes(), bytes("no_backup/receipt-photos/test.jpg"))
            assertNull(zip.getEntry("shared_prefs/elm-chatgpt.xml"))
            val config = bytes("shared_prefs/elm-route-settings.xml").decodeToString()
            assertFalse(config.contains("private"))
            assertTrue(config.contains("storageLimitGb"))
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(bytes("shared_prefs/elm-radio.xml").inputStream())
            assertEquals("A&B", doc.getElementsByTagName("set").item(0).textContent.trim())
        }
    }

    @Test fun deferWhileRecording() {
        val file = File(RouteRecorder.directory(context).apply { mkdirs() }, "test.open")
        file.writeText("active")
        assertThrows(java.io.IOException::class.java) {
            BackupArchive.create(context, File(context.cacheDir, "backup.zip"))
        }
        assertEquals("active", file.readText())
    }
}
