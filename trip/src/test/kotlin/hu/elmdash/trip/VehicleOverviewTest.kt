package hu.elmdash.trip

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class VehicleOverviewTest {
    private val zone = ZoneId.of("Europe/Budapest")
    private val today = LocalDate.of(2026, 3, 30)
    private fun start(daysAgo: Int) = today.minusDays(daysAgo.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    private fun trip(daysAgo: Int, km: Double = 10.0, fuel: Double = .7) = JourneyRecord(
        "t$daysAgo", start(daysAgo), start(daysAgo) + 600000, start(daysAgo) + 600000, JourneyEnd.STOPPED,
        TripSummary(true, km, fuel, km, fuel), JourneyStats(speedSeconds = 600.0))

    @Test fun averageIsWeightedAndKeepsIdleFuelWithoutExtrapolatingGaps() {
        val missing = trip(2).copy(summary = TripSummary(true, 12.0, 1.0, 5.0, .5, hasGaps = true, containsEstimate = true))
        val data = VehicleOverview.calculate(listOf(trip(0, 20.0, 1.0), trip(1, 0.0, .25), missing), emptyList(), today, zone)
        assertEquals(7.0, data.average!!, .0001)
        assertEquals(32.0, data.totalKm!!, .001)
        assertEquals(25.0, data.pairedKm, .001)
        assertTrue(data.estimated && data.partial)
    }

    @Test fun localCalendarPeriodsAcrossDstAndArchiveDeduplication() {
        val records = listOf(0, 6, 7, 29, 30, 89, 90, -1).map { trip(it) } + trip(5).copy(endedAtMs = null)
        val earlier = listOf(TripTotal.from(trip(6, 500.0)), TripTotal.from(trip(100)))
        val data = VehicleOverview.calculate(records, earlier, today, zone)
        assertEquals(listOf(20.0, 40.0, 60.0), data.periods.map { it.km })
        assertEquals(8, data.trips)
        assertEquals(80.0, data.totalKm!!, .01)
        assertEquals(today.minusDays(100), data.firstDay)
    }

    @Test fun absentSamplesAreNotZero() {
        val data = VehicleOverview.calculate(emptyList(), emptyList(), today, zone)
        assertNull(data.average)
        assertNull(data.totalKm)
        assertTrue(data.periods.all { it.km == null })
        assertNull(TripPatterns.compare(emptyList()).target)
        val gaps = (0..6).map { trip(it).copy(summary = TripSummary(true, 12.0, hasGaps = true)) }
        assertEquals(0, TripPatterns.compare(gaps).checked)
    }

    @Test fun comparesAgainstFiveEarlierComparableJourneysOnly() {
        val latest = trip(0, fuel = 1.25)
        val trips = listOf(latest, trip(1, 230.0), trip(2).copy(profile = "other"),
            trip(3).copy(endedAtMs = null), trip(4), trip(5), trip(6), trip(7), trip(7))
        val tooFew = TripPatterns.compare(trips)
        assertEquals(4, tooFew.peers)
        assertTrue(tooFew.observations.isEmpty())
        val result = TripPatterns.compare(trips.reversed() + trip(8))
        assertEquals(1, result.checked)
        assertEquals(7.0, result.observations.single().usual, .01)
        assertEquals(12.5, result.observations.single().actual, .01)
        assertTrue(TripPatterns.compare((0..10).map { trip(it) }).observations.isEmpty())
    }

    @Test fun dueWorkIncludingInspectionUsesLatestServiceAndKnownOdometerOnly() {
        val oil = ServiceEntry("old", "Olaj", today.minusMonths(14), 100.0, 1000.0, 12)
        val current = oil.copy(id = "new", name = " olaj ", performed = today.minusMonths(1), odometerKm = 2000.0)
        val jobs = upcomingWork(listOf(oil, current), today.plusDays(2), today, 3100.0)
        assertEquals(2, jobs.size)
        assertEquals(3000.0, jobs.first().km!!, .01)
        assertTrue(jobs.first().due)
        assertTrue(jobs.last().soon)
        assertFalse(upcomingWork(listOf(oil, current), null, today, null).single().due)
    }
}
