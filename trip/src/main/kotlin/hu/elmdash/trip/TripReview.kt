package hu.elmdash.trip

import kotlin.math.abs

data class TripFinding(val tripStartMs: Long, val value: UnusualValue)

data class TripReview(
    val atMs: Long, val throughId: String, val distanceKm: Double, val trips: Int,
    val compared: Int, val flaggedTrips: Int, val findings: List<TripFinding>
) {
    val distanceTriggered: Boolean get() = distanceKm >= ReviewSchedule.INTERVAL_KM
}

data class ReviewStatus(val last: TripReview? = null, val pendingKm: Double = 0.0, val dueAtMs: Long? = null)

/** Check closed trips in journal order, newest first. A pending first week survives a delayed worker. */
object ReviewSchedule {
    const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    const val INTERVAL_KM = 100.0

    fun evaluate(records: List<JourneyRecord>, previous: ReviewStatus, now: Long,
                 supplement: (List<JourneyRecord>) -> List<JourneyRecord> = { it }): ReviewStatus {
        val last = previous.last
        val closed = records.filter { it.endedAtMs != null && it.endedAtMs <= now &&
            it.summary.distanceKm.isFinite() && it.summary.distanceKm > 0.0 }.distinctBy { it.id }
        val cursor = closed.indexOfFirst { it.id == last?.throughId }
        val pending = when {
            cursor >= 0 -> closed.take(cursor)
            last != null -> closed.filter { it.endedAtMs!! > last.atMs }
            else -> {
                // On upgrade, start with at most the last week. Never alert on the whole archive.
                val start = (previous.dueAtMs ?: now) - WEEK_MS
                closed.filter { it.endedAtMs!! >= start }
            }
        }
        if (pending.isEmpty()) return ReviewStatus(last)
        val km = pending.sumOf { it.summary.distanceKm }
        val due = previous.dueAtMs ?: ((last?.atMs ?: pending.minOf { it.endedAtMs!! }) + WEEK_MS)
        if (now < due && km < INTERVAL_KM) return ReviewStatus(last, km, due)

        val comparisons = TripPatterns.compareBatch(supplement(closed), pending.mapTo(hashSetOf()) { it.id })
        // Retain the strongest difference for each metric, including outliers before a normal final trip.
        val findings = comparisons.flatMap { c -> c.observations.map { TripFinding(c.target!!.startedAtMs, it) } }
            .groupBy { it.value.title }.values.map { group -> group.maxBy { abs(it.value.actual - it.value.usual) } }
            .sortedByDescending { it.tripStartMs }
        return ReviewStatus(TripReview(now, pending.first().id, km, pending.size,
            comparisons.count { it.checked > 0 }, comparisons.count { it.observations.isNotEmpty() }, findings))
    }
}
