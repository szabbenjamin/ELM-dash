package hu.elmdash.connection

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import org.robolectric.Shadows.shadowOf
import hu.elmdash.obd.*
import hu.elmdash.trip.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OdometerTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val store get() = Odometer(context)
    private fun date(month: Int, day: Int) = LocalDate.of(2026, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun live(speed: Double = 0.0) = DashboardState(phase = Phase.LIVE, nowMs = 1000,
        telemetry = Telemetry(mapOf(Pid.SPEED to Reading(speed, 900, Quality.OK))))

    @Test fun onlyStoppedFreshLiveData() {
        val now = date(1, 1)
        assertTrue(store.due(live(), now))
        assertFalse(store.due(live(1.0), now))
        assertFalse(store.due(live().copy(simulated = true), now))
        assertFalse(store.due(live().copy(phase = Phase.RETRY), now))
        assertFalse(store.due(live().copy(nowMs = 8000), now))
        assertFalse(store.due(live().copy(telemetry = Telemetry()), now))
        store.enabled = false
        assertFalse(store.due(live(), now))
    }

    @Test fun oneNotificationOpensTheReadingAndIsClearedOnSave() {
        val manager = context.getSystemService(NotificationManager::class.java)
        val activity = ComponentName(context, "test.Launcher")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(activity)
            addIntentFilterForActivity(activity, IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            })
        }
        val now = date(3, 10)
        shadowOf(manager).setNotificationsEnabled(false)
        store.tick(live(), now)
        assertTrue(store.due(live(), now))
        shadowOf(manager).setNotificationsEnabled(true)
        store.tick(live(), now)
        val notification = manager.activeNotifications.single().notification
        assertEquals(Odometer.ACTION, shadowOf(notification.contentIntent).savedIntent.action)
        assertFalse(store.due(live(), now + 1))
        store.save(132500.0, JourneyLogState(), now + 2)
        assertTrue(manager.activeNotifications.isEmpty())
        assertFalse(store.due(live(), date(4, 9)))
        assertTrue(store.due(live(), date(4, 11)))
    }

    @Test fun savesHistoryAndCalendarMonth() {
        context.getSharedPreferences("elm-maintenance", 0).edit().putString("odometer", "100.0").commit()
        store.save(101.0, JourneyLogState(), date(1, 31))
        assertEquals(101.0, MaintenanceStore(context).odometer!!, 0.0)
        assertEquals(listOf(101.0, 100.0), store.history().map { it.km })
        assertFalse(store.due(live(), date(2, 27)))
        assertTrue(store.due(live(), date(2, 28)))
        assertThrows(IllegalArgumentException::class.java) { store.save(Double.NaN, JourneyLogState()) }
    }

    @Test fun activeTripOnlyCountsDistanceAfterSave() {
        fun trip(id: String, start: Long, km: Double) = JourneyRecord(id, start, start, summary = TripSummary(distanceKm = km))
        val now = date(1, 1)
        store.save(123000.0, JourneyLogState(active = trip("a", now-10, 500.0)), now)
        val log = JourneyLogState(journeys = listOf(trip("a", now-10, 800.0), trip("old", now-20, 600.0)),
            active = trip("b", now+1, 700.0))
        assertEquals(1000.0, store.distance(log), 0.0)
        assertTrue(store.due(live().copy(journal = log), now+2))
        store.save(124000.0, log, now+3)
        assertFalse(store.due(live().copy(journal = log), now+4))
    }
}
