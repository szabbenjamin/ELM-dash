package hu.elmdash.trip

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ln

/** Keep only the totals needed for long-term averages when a detailed entry ages out. */
data class TripTotal(
    val id: String, val start: Long, val distance: Double, val pairedKm: Double, val pairedFuel: Double,
    val estimated: Boolean, val partial: Boolean
) {
    companion object {
        fun from(record: JourneyRecord) = with(record.summary) {
            TripTotal(record.id, record.startedAtMs, distanceKm, pairedDistanceKm, pairedFuelLiters,
                containsEstimate, hasGaps || distanceKm > pairedDistanceKm + .01)
        }
    }
}

data class DistancePeriod(val days: Int, val km: Double?, val trips: Int)
data class VehicleOverview(
    val firstDay: LocalDate?, val trips: Int, val totalKm: Double?, val pairedKm: Double, val average: Double?,
    val estimated: Boolean, val partial: Boolean, val periods: List<DistancePeriod>
) {
    companion object {
        fun calculate(records: List<JourneyRecord>, earlier: List<TripTotal>, today: LocalDate,
                      zone: ZoneId = ZoneId.systemDefault()): VehicleOverview {
            val totals = (records.filter { it.endedAtMs != null }.map(TripTotal::from) + earlier)
                .filter { it.id.isNotBlank() && it.start > 0 && it.distance.isFinite() && it.distance >= 0.0 &&
                    it.pairedKm.isFinite() && it.pairedKm >= 0 && it.pairedFuel.isFinite() && it.pairedFuel >= 0 }
                .distinctBy { it.id }
                .map { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() to it }
                .filter { (day, _) -> !day.isAfter(today) }
            val pairedKm = totals.sumOf { it.second.pairedKm }
            val average = if (pairedKm >= .1) totals.sumOf { it.second.pairedFuel } * 100 / pairedKm else null
            val periods = listOf(7, 30, 90).map { days ->
                val from = today.minusDays(days - 1L)
                val subset = totals.filter { it.first >= from }
                DistancePeriod(days, subset.takeIf { it.isNotEmpty() }?.sumOf { it.second.distance }, subset.size)
            }
            return VehicleOverview(totals.minOfOrNull { it.first }, totals.size,
                totals.takeIf { it.isNotEmpty() }?.sumOf { it.second.distance }, pairedKm, average,
                totals.any { it.second.estimated }, totals.any { it.second.partial }, periods)
        }
    }
}

data class UpcomingWork(val name: String, val date: LocalDate?, val km: Double?, val due: Boolean, val soon: Boolean)

fun upcomingWork(entries: List<ServiceEntry>, inspection: LocalDate?, today: LocalDate, km: Double?): List<UpcomingWork> {
    val items = entries.groupBy { it.name.trim().lowercase() }.values.map { group -> group.maxBy { it.performed } }
        .filter { it.intervalMonths != null || it.intervalKm != null }
        .map { item ->
            UpcomingWork(item.name, item.intervalMonths?.let { item.performed.plusMonths(it.toLong()) },
                item.intervalKm?.let { item.odometerKm + it }, item.due(today, km), item.soon(today, km))
        }.toMutableList()
    inspection?.let { items += UpcomingWork("Műszaki vizsga", it, null, it <= today, inspectionSoon(it, today)) }
    return items.sortedWith(compareByDescending<UpcomingWork> { it.due }.thenByDescending { it.soon }
        .thenBy { it.date ?: LocalDate.MAX }.thenBy { it.km ?: Double.MAX_VALUE })
}

data class UnusualValue(val title: String, val unit: String, val actual: Double, val usual: Double)
data class TripComparison(val target: JourneyRecord?, val peers: Int, val observations: List<UnusualValue>, val checked: Int = 0)

/** A local nearest-neighbour model. Compare a journey to similar previous drives, never to itself. */
object TripPatterns {
    private const val MIN_PEERS = 5
    private fun List<Double>.median(): Double {
        val sorted = sorted()
        return (sorted[(size - 1) / 2] + sorted[size / 2]) / 2
    }

    fun compare(records: List<JourneyRecord>): TripComparison {
        val trips = records.filter { it.endedAtMs != null && it.summary.distanceKm >= 1.0 &&
            it.stats.speedSeconds >= 60 && it.averageSpeed != null && it.summary.distanceKm.isFinite() }
            .distinctBy { it.id }.sortedByDescending { it.startedAtMs }
        val target = trips.firstOrNull() ?: return TripComparison(null, 0, emptyList())
        val peers = trips.drop(1).filter { it.profile == target.profile && it.startedAtMs < target.startedAtMs }
            .map { trip ->
                val length = ln(trip.summary.distanceKm / target.summary.distanceKm)
                val speed = (trip.averageSpeed!! - target.averageSpeed!!) / 20
                val idle = (trip.stats.idleSeconds / trip.stats.speedSeconds -
                    target.stats.idleSeconds / target.stats.speedSeconds) * 2
                trip to (length*length + speed*speed + idle*idle)
            }.filter { it.second <= 2.25 }.sortedBy { it.second }.take(15).map { it.first }
        var checked = 0
        val unusual = mutableListOf<UnusualValue>()
        fun compareMetric(name: String, unit: String, minimum: Double, metric: (JourneyRecord) -> Double?) {
            val current = metric(target)?.takeIf { it.isFinite() } ?: return
            val values = peers.mapNotNull(metric).filter { it.isFinite() }
            if (values.size < MIN_PEERS) return
            checked++
            val median = values.median()
            val mad = values.map { abs(it - median) }.median()
            if (abs(current - median) >= maxOf(minimum, 3.5 * 1.4826 * mad)) {
                unusual += UnusualValue(name, unit, current, median)
            }
        }
        compareMetric("Átlagfogyasztás", "l/100 km", 1.8) {
            it.summary.averageL100?.takeIf { _ -> it.summary.pairedDistanceKm >= .9 * it.summary.distanceKm &&
                it.summary.containsEstimate == target.summary.containsEstimate }
        }
        compareMetric("Legmagasabb vízhőfok", "°C", 10.0) { it.stats.maxCoolant }
        compareMetric("Legalacsonyabb feszültség", "V", .9) { it.stats.minVoltage }
        compareMetric("Legmagasabb feszültség", "V", .8) { it.stats.maxVoltage }
        compareMetric("Átlagos motorterhelés", "%", 14.0) { it.stats.averageLoad }
        return TripComparison(target, peers.size, unusual, checked)
    }
}
