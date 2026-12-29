package hu.elmdash.trip

import hu.elmdash.trip.ReviewSchedule.WEEK_MS
import hu.elmdash.trip.ReviewSchedule.evaluate
import org.junit.Assert.*
import org.junit.Test

class TripReviewTest {
    private val now = 1700000000000L
    private fun trip(id: String, end: Long, km: Double = 10.0, l100: Double = 7.0): JourneyRecord {
        val fuel = km * l100 / 100
        return JourneyRecord(id, end - 600000, end, end, JourneyEnd.STOPPED,
            TripSummary(true, km, fuel, km, fuel), JourneyStats(speedSeconds = 600.0))
    }

    @Test fun noActivityOrOldArchiveDoesNotTriggerReview() {
        val inactive = listOf(trip("old", now - WEEK_MS - 1, 150.0), trip("parked", now, 0.0),
            trip("active", now, 130.0).copy(endedAtMs = null), trip("future", now + 5))
        assertEquals(ReviewStatus(), evaluate(inactive, ReviewStatus(), now))
    }

    @Test fun useStartsWeekAndFurtherTripsDoNotMoveDeadline() {
        val first = trip("1", now)
        val state = evaluate(listOf(first), ReviewStatus(), now)
        assertEquals(now + WEEK_MS, state.dueAtMs)
        val trips = listOf(trip("2", now + 5000000L), first, first)
        val next = evaluate(trips, state, now + WEEK_MS - 1)
        assertEquals(state.dueAtMs, next.dueAtMs)
        assertEquals(20.0, next.pendingKm, .001)
        assertNull(next.last)
        val result = evaluate(trips, next, now + WEEK_MS)
        assertEquals(2, result.last!!.trips)
        assertFalse(result.last!!.distanceTriggered)
        assertNull(result.dueAtMs)
        assertEquals(result, evaluate(trips, result, now + 4 * WEEK_MS))
    }

    @Test fun exactlyOneHundredAcrossTripsAndNoRepeatedDistance() {
        val first = trip("first", now, 99.75)
        val state = evaluate(listOf(first), ReviewStatus(), now)
        assertNull(state.last)
        val trips = listOf(trip("second", now + 600000, .25), first)
        val done = evaluate(trips, state, now + 600000)
        assertTrue(done.last!!.distanceTriggered)
        assertEquals(0.0, done.pendingKm, .001)
        assertEquals(0, done.last!!.compared)
        assertEquals(done, evaluate(trips, done, now + WEEK_MS))
        val next = evaluate(listOf(trip("third", now + 1800000, 100.0)) + trips, done, now + 1800000)
        assertEquals("third", next.last!!.throughId)
        assertEquals(1, next.last!!.trips)
    }

    @Test fun delayedFirstWorkerStillReviewsUseWithoutOpeningDashboard() {
        val trips = listOf(trip("first", now))
        val pending = evaluate(trips, ReviewStatus(), now)
        val done = evaluate(trips, pending, now + WEEK_MS + 3600000)
        assertEquals(1, done.last!!.trips)
        assertNull(done.dueAtMs)
    }

    @Test fun earlierOutlierIsNotHiddenByANormalFinalTripAndOnlyOlderPeersCount() {
        val records = (0..9).map { trip("id$it", now - it * 3600000L, l100 = if (it == 2 || it == 8) 12.0 else 7.0) }
        val report = evaluate(records, ReviewStatus(), now).last!!
        assertEquals(5, report.compared)
        assertEquals(1, report.flaggedTrips)
        assertEquals(records[2].startedAtMs, report.findings.single().tripStartMs)
        assertEquals(12.0, report.findings.single().value.actual, .01)
        assertEquals(7.0, report.findings.single().value.usual, .01)
    }

    @Test fun distanceReviewResetsWeeklyTimerAndCursorCanAgeOut() {
        val old = trip("old", now, 100.0)
        val done = evaluate(listOf(old), ReviewStatus(), now)
        val later = listOf(trip("a", now + 1000000), trip("older", now - 1000000, 150.0))
        val pending = evaluate(later, done, now + WEEK_MS - 1)
        assertEquals(now + WEEK_MS, pending.dueAtMs)
        assertEquals(10.0, pending.pendingKm, .001)
        assertEquals(1, evaluate(later, pending, now + WEEK_MS).last!!.trips)
    }
}
