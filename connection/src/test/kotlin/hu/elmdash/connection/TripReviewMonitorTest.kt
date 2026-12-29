package hu.elmdash.connection

import android.app.NotificationManager
import android.content.Context
import hu.elmdash.obd.Pid
import hu.elmdash.trip.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class TripReviewMonitorTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val base = 1700000000000L
    private fun trip(i: Int, km: Double = 10.0, l100: Double = 7.0): JourneyRecord {
        val at = base - i * 3600000L
        val liters = km * l100 / 100
        return JourneyRecord("trip-$i", at - 600000, at, at, JourneyEnd.STOPPED,
            TripSummary(true, km, liters, km, liters), JourneyStats(speedSeconds = 600.0))
    }

    @Test fun scheduledReviewPersistsOnlyOneAlertAcrossProcessRestart() {
        var time = base
        val manager = context.getSystemService(NotificationManager::class.java)
        val requests = mutableListOf<Long>()
        val records = listOf(trip(0, l100 = 12.0)) + (1..5).map { trip(it) }
        fun monitor() = TripReviewMonitor(context, { records }, { time }) { requests.add(it) }
        monitor().refresh()
        val delay = ReviewSchedule.WEEK_MS - 5 * 3600000
        assertEquals(delay, requests.single())
        assertTrue(manager.activeNotifications.isEmpty())
        time += delay + 30000
        val worker = monitor()
        worker.refresh()
        val report = worker.status.value.last!!
        assertEquals(6, report.trips)
        assertEquals(1, report.flaggedTrips)
        assertEquals("trip-review", manager.activeNotifications.single().notification.channelId)
        manager.cancelAll()
        val restarted = monitor()
        assertEquals(report, restarted.status.value.last)
        time += 2 * ReviewSchedule.WEEK_MS
        restarted.refresh()
        assertTrue(manager.activeNotifications.isEmpty())
        assertEquals(1, requests.size)
        assertEquals(report, restarted.status.value.last)
    }

    @Test fun normalHundredKilometresAreRecordedSilentlyAndResetTheTimer() {
        var records = emptyList<JourneyRecord>()
        val requests = mutableListOf<Long>()
        val monitor = TripReviewMonitor(context, { records }, { base }) { requests.add(it) }
        monitor.refresh()
        assertTrue(requests.isEmpty())
        records = (1..9).map { trip(it) }
        monitor.refresh()
        assertEquals(90.0, monitor.status.value.pendingKm, .001)
        records = listOf(trip(0)) + records
        monitor.refresh()
        assertEquals(5, monitor.status.value.last!!.compared)
        assertNull(monitor.status.value.dueAtMs)
        assertTrue(context.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
    }

    @Test fun engineStatsRoundTripWithoutChangingOldEntriesOrTheArchive() {
        val rpm = SignalStats(9, 800.0, 900.0, 820.0, 11.0)
        val engine = EngineMeasurements(12.0, 13.0, 300.0, 600.0, 7.2, 8.3, 6.7, 600.0,
            mapOf(Pid.RPM to rpm), mapOf(Pid.RPM to rpm))
        val trip = trip(0).copy(stats = JourneyStats(engine = engine))
        val all = listOf(trip, trip(1))
        JourneyStore(context).save(JourneyLogState(journeys = all))
        assertEquals(all, JourneyStore(context).load().journeys)
        val s = RouteReport.summary(trip).getJSONObject("engine")
        assertEquals(engine, EngineData.decode(s))
        assertEquals("Fordulatszám", s.getJSONObject("labels").getJSONArray("RPM").getString(0))
    }

    @Test fun oldSamplesAreReadOncePerTimestampAndLateRecordingIsNotAColdStart() {
        val record = trip(0)
        val dir = RouteRecorder.directory(context).apply { mkdirs() }
        val file = dir.resolve("${record.id}-123.jsonl")
        fun raw(startDelay: Long) = buildString {
            appendLine("""{"type":"header","journeyId":"${record.id}"}""")
            for (i in 0..10) {
                val utc = Instant.ofEpochMilli(record.startedAtMs + startDelay + i * 3000)
                val temp = 20 + i * 6
                appendLine("""{"type":"sample","elapsedRealtimeMs":${i * 3000},"utc":"$utc","obd":{"RPM":{"value":900,"quality":"OK","ageMs":0},"COOLANT":{"value":$temp,"quality":"OK","ageMs":0}}}""")
            }
            appendLine("""{"type":"end"}""")
        }
        val history = EngineHistory(context)
        file.writeText(raw(0))
        val e = history.supplement(listOf(record)).single().stats.engine
        assertEquals(30.0, e.secondsTo80!!, .001)
        assertEquals(11, e.running[Pid.RPM]?.samples)
        assertNull(e.warmupKm)
        assertNull(e.warmL100)
        assertEquals(raw(0), file.readText())
        file.writeText(raw(60000) + " ")
        assertNull(history.supplement(listOf(record)).single().stats.engine.secondsTo80)
    }
}
