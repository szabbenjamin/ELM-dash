package hu.elmdash.connection

import android.content.Context
import hu.elmdash.connection.receiptai.vehicleMeasurements
import hu.elmdash.elm.ElmTransport
import hu.elmdash.trip.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class OverviewTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun record(index: Int): JourneyRecord {
        val start = 1700000000000L + index * 60000L
        return JourneyRecord("trip-$index", start, start + 30000L, start + 30000L,
            JourneyEnd.STOPPED, TripSummary(true, 10.0, .75, 10.0, .75),
            JourneyStats(maxCoolant = 91.0), profile = "Private vehicle and plate")
    }

    @Test fun livePanelsHideDuringDiscoveryRetryAndAfterStopping() {
        for (phase in Phase.entries) {
            val state = DashboardState(phase = phase)
            assertEquals(phase == Phase.LIVE || phase == Phase.DEMO, state.showLiveMetrics)
            assertFalse(state.canReadCodes())
        }
    }

    @Test fun parkedManualScanReusesSessionPersistsReportAndNeverClearsCodes() = runTest {
        val requests = mutableListOf<String>()
        var valid = true
        val controller = DashboardController(context, { currentTime }, backgroundScope) { _, _, _ ->
            val delegate = DemoTransport { currentTime }
            object : ElmTransport by delegate {
                override suspend fun exchange(command: String, timeoutMs: Long): String {
                    if (command !in setOf("03", "04", "07")) return delegate.exchange(command, timeoutMs)
                    requests += command
                    if (!valid) return "NO DATA\r>"
                    return if (command == "03") "7E8 04 43 01 01 33\r>" else "7E8 02 47 00\r>"
                }
            }
        }
        controller.startLive("00:11:22:33:44:55", false)
        advanceTimeBy(3000); runCurrent()
        assertTrue(controller.state.value.canReadCodes())
        assertFalse(controller.state.value.canReadCodes(currentTime + 60000))
        assertTrue(requests.isEmpty())
        controller.requestFaultScan()
        controller.requestFaultScan()
        advanceTimeBy(500); runCurrent()
        val report = controller.faults.value.report!!
        assertEquals(listOf("03", "07"), requests)
        assertEquals(listOf("P0133"), report.stored)
        assertEquals(emptyList<String>(), report.pending)
        assertEquals(report, FaultScan(context).state.value.report)
        valid = false
        controller.requestFaultScan()
        advanceTimeBy(500); runCurrent()
        assertNotNull(controller.faults.value.error)
        assertEquals(report, controller.faults.value.report)
        assertEquals(report, FaultScan(context).state.value.report)
        advanceTimeBy(8000); runCurrent()
        assertFalse(controller.state.value.canReadCodes())
        controller.requestFaultScan()
        advanceTimeBy(500); runCurrent()
        assertEquals(listOf("03", "07", "03", "07"), requests)
        controller.stop()
        assertFalse(controller.state.value.showLiveMetrics)
    }

    @Test fun archivedRouteIsCountedOnceAndUnfinishedFilesAreSkipped() {
        val dir = RouteRecorder.directory(context).apply { mkdirs() }
        val trip = record(7)
        val header = """{"type":"header","startedUtc":"${Instant.ofEpochMilli(trip.startedAtMs)}","journeyId":"${trip.id}"}"""
        val end = RouteReport.summary(trip).put("type", "end")
        for (part in 1..2) dir.resolve("${trip.id}-$part.jsonl").writeText("$header\n$end\n")
        dir.resolve("unfinished-0.jsonl").writeText(header + "\n" + """{"type":"sample"}""")
        dir.resolve("broken-0.jsonl").writeText("{")
        assertEquals(TripTotal.from(trip), VehicleHistory.earlier(context, emptySet()).single())
        assertTrue(VehicleHistory.earlier(context, setOf(trip.id)).isEmpty())
    }

    @Test fun aPartialHistoricalFileSuppliesDistanceButNeverInventsAFuelReading() {
        val dir = RouteRecorder.directory(context).apply { mkdirs() }
        val header = """{"type":"header","startedUtc":"2026-12-01T07:21:00Z","journeyId":"old"}"""
        val end = """{"type":"end","distanceKm":10,"sources":"MAF-becslés"}"""
        dir.resolve("old-0.jsonl").writeText("$header\n$end\n")
        val item = VehicleHistory.earlier(context, emptySet()).single()
        assertTrue(item.estimated && item.partial)
        val overview = VehicleOverview.calculate(emptyList(), listOf(item), LocalDate.of(2026, 12, 31))
        assertEquals(10.0, overview.totalKm!!, .001)
        assertNull(overview.average)
    }

    @Test fun oldTripSurvivesDetailLimitAndAnotherStartupInGlobalAverage() {
        JourneyStore(context).save(JourneyLogState(journeys = (200 downTo 1).map(::record)))
        val store = JourneyStore(context)
        val loaded = store.load()
        store.save(loaded.copy(journeys = listOf(record(201)) + loaded.journeys.take(199)))
        val after = JourneyStore(context).load().journeys
        assertEquals(200, after.size)
        val earlier = VehicleHistory.earlier(context, after.map { it.id }.toSet())
        assertEquals(TripTotal.from(record(1)), earlier.single())
        val result = VehicleOverview.calculate(after, earlier, LocalDate.of(2026, 12, 1))
        assertEquals(201, result.trips)
        assertEquals(2010.0, result.totalKm!!, .0001)
    }

    @Test fun analysisUsesOnlyWhitelistedMeasurementsAndValidCodes() {
        val report = FaultReport(1700000011111L, listOf("P0420", "Private vehicle"), null)
        val data = vehicleMeasurements((0..19).map(::record) + record(20).copy(endedAtMs = null), report)
        assertEquals(12, data.getJSONArray("tripsNewestFirst").length())
        assertEquals("P0420", data.getJSONArray("lastStoredCodes").getString(0))
        assertFalse(data.has("lastPendingCodes"))
        for (part in listOf("trip-", "1700000", "Private", "profile", "latitude", "longitude", "plate")) {
            assertFalse(data.toString().contains(part))
        }
    }
}
