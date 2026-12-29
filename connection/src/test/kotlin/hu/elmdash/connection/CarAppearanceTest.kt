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
class CarAppearanceTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("elm-dashboard", 0)

    @Test fun existingInstallKeepsRedShowroomWithoutWritingNewPreferences() {
        prefs.edit().putString("address", "adapter").commit()
        val before = prefs.all
        val car = SessionStore(context).carAppearance
        assertEquals("", car.plate)
        assertEquals(0xFF0810, car.rgb)
        assertTrue(car.tintedRearWindows)
        assertEquals(before, prefs.all)
    }

    @Test fun oldAndNewPlateLayoutsKeepSpacingAndHyphens() {
        assertEquals("ABC-123", CarAppearance.normalizedPlate(" abc–123 "))
        assertEquals("AB CD-123", CarAppearance.normalizedPlate("ab  cd-123"))
        assertTrue(CarAppearance.validPlate(""))
        assertTrue(CarAppearance.validPlate("AB CD-123"))
        assertFalse(CarAppearance.validPlate("---"))
        assertFalse(CarAppearance.validPlate("AB*123"))
        assertFalse(CarAppearance.validPlate("A".repeat(CarAppearance.MAX_PLATE_LENGTH + 1)))
    }

    @Test fun customPaintAndPlateSurviveReloadWithoutChangingTheCarProfileOrTrip() {
        val store = SessionStore(context)
        prefs.edit().putString("lastTrip", "saved").putString("daily-v1", "days").putFloat("correction", 1.12f).commit()
        val before = prefs.all
        store.carAppearance = CarAppearance("abc-123", 0x001FC7)
        assertEquals(CarAppearance("ABC-123", 0x001FC7), SessionStore(context).carAppearance)
        store.carAppearance = CarAppearance()
        assertEquals(CarAppearance(), SessionStore(context).carAppearance)
        assertEquals(before, prefs.all.filterKeys { it !in setOf("carPaintRgb", "carPlate", "carName", "tintedRearWindows") })
    }

    @Test fun invalidSettingsFallBackIndependentlyAndBlackIsValid() {
        prefs.edit().putString("carPlate", "A@B").putInt("carPaintRgb", 0).commit()
        assertEquals(CarAppearance("", 0), SessionStore(context).carAppearance)
        prefs.edit().putString("carPlate", "ABC-123").putInt("carPaintRgb", 0x1000000).commit()
        assertEquals(CarAppearance("ABC-123"), SessionStore(context).carAppearance)
    }

    @Test fun nameDefaultsToModelAndPreservesCustomLettersOnRestart() {
        val store = SessionStore(context)
        assertEquals("Chevrolet Kalos", store.carAppearance.displayName)
        store.carAppearance = CarAppearance("ABC-123", 0xA1121E, "  Csöpi  ")
        assertEquals("Csöpi", SessionStore(context).carAppearance.displayName)
        store.carAppearance = store.carAppearance.copy(name = "    ")
        assertEquals("Chevrolet Kalos", SessionStore(context).carAppearance.displayName)
        assertEquals("ABC-123", SessionStore(context).carAppearance.plate)
    }

    @Test fun rearTintCanBeTurnedOffWithoutLosingNamePlateOrPaint() {
        val store = SessionStore(context)
        val custom = CarAppearance("ABC-123", 0x001FC7, "Csöpi", tintedRearWindows = false)
        store.carAppearance = custom
        assertEquals(custom, SessionStore(context).carAppearance)
        store.carAppearance = store.carAppearance.copy(tintedRearWindows = true)
        assertEquals(custom.copy(tintedRearWindows = true), SessionStore(context).carAppearance)
    }

    @Test fun appBackupKeepsAllAppearanceSettingsInTheDashboardStore() {
        SessionStore(context).carAppearance = CarAppearance("AB CD-123", 0x13ABC0, "Csöpi & Társa", tintedRearWindows = false)
        val out = File(context.cacheDir, "appearance-test.zip")
        BackupArchive.create(context, out)
        ZipFile(out).use { zip ->
            val entry = zip.getEntry("shared_prefs/elm-dashboard.xml")
            val doc = zip.getInputStream(entry).use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
            val strings = doc.getElementsByTagName("string")
            val plate = (0 until strings.length).map { strings.item(it) }.single { it.attributes.getNamedItem("name").nodeValue == "carPlate" }
            assertEquals("carPlate", plate.attributes.getNamedItem("name").nodeValue)
            assertEquals("AB CD-123", plate.textContent)
            val name = (0 until strings.length).map { strings.item(it) }.single { it.attributes.getNamedItem("name").nodeValue == "carName" }
            assertEquals("Csöpi & Társa", name.textContent)
            val tint = doc.getElementsByTagName("boolean").item(0)
            assertEquals("tintedRearWindows", tint.attributes.getNamedItem("name").nodeValue)
            assertEquals("false", tint.attributes.getNamedItem("value").nodeValue)
            val paint = doc.getElementsByTagName("int").item(0)
            assertEquals("carPaintRgb", paint.attributes.getNamedItem("name").nodeValue)
            assertEquals(0x13ABC0, paint.attributes.getNamedItem("value").nodeValue.toInt())
        }
    }
}
