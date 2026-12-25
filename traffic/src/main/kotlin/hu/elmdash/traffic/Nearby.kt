package hu.elmdash.traffic

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class BulletinSource(val url: String) {
    ACCIDENT("https://www.utinform.hu/api/public/situations/accident"),
    ACTIVE("https://www.utinform.hu/api/public/situations/active"),
    RESCUE("https://www.katasztrofavedelem.hu/modules/vesz/esemenyterkep")
}

private val budapest = ZoneId.of("Europe/Budapest")
private val stamp = DateTimeFormatter.ofPattern("MM.dd. HH:mm").withZone(budapest)
fun Long.eventTime(): String = stamp.format(Instant.ofEpochSecond(this))
fun Double.kilometers(): String = String.format(Locale.forLanguageTag("hu-HU"), "%.1f km", this)

data class Bulletin(
    val id: String, val point: GeoPoint, val title: String, val place: String,
    val start: Long, val until: Long, val details: List<String>,
    val accident: Boolean = false, val road: String? = null
) {
    val rescue get() = road == null
    val link get() = if (rescue) "https://www.katasztrofavedelem.hu/modules/vesz/esemeny/${id.removePrefix("k:")}"
        else "https://www.utinform.hu/hu/map?d=0&n=1&l=abc&v=${point.lon},${point.lat},15"
}

data class NearbyItem(val event: Bulletin, val km: Double)
data class NearbyOptions(val roadKm: Int = 15, val rescueKm: Int = 7, val obstacles: Boolean = true,
                         val alerts: Boolean = false, val autoStart: Boolean = false)

fun nearbyItems(events: List<Bulletin>, here: GeoPoint, now: Long, options: NearbyOptions): List<NearbyItem> {
    val result = mutableListOf<NearbyItem>()
    events.filter { now >= it.start && now < it.until }.sortedByDescending { it.accident }.forEach { e ->
        val km = here.distance(e.point) / 1000
        if (km > (if (e.rescue) options.rescueKm else options.roadKm)) return@forEach
        val index = result.indexOfFirst { (prev, _) ->
            prev.id == e.id || (!e.road.isNullOrBlank() && prev.road == e.road &&
                prev.point.distance(e.point) <= 500 && !(prev.accident && e.accident))
        }
        if (index < 0) result.add(NearbyItem(e, km))
        else {
            val (main, distance) = result[index]
            val extra = if (e.details.isEmpty() && e.title != main.title) listOf(e.title) else e.details
            result[index] = NearbyItem(main.copy(start = minOf(main.start, e.start),
                details = (main.details + extra).distinct()), minOf(distance, km))
        }
    }
    return result.filter { options.obstacles || it.event.accident || it.event.rescue }
        .sortedWith(compareByDescending<NearbyItem> { it.event.accident }.thenBy { it.km })
}

object NearbyParser {
    private val types = mapOf(
        "ACCIDENT" to "Baleset", "VEHICLEOBSTRUCTION" to "Akadályozó jármű",
        "GENERALOBSTRUCTION" to "Akadály az úton", "ENVIRONMENTALOBSTRUCTION" to "Környezeti akadály",
        "NONWEATHERRELATEDROADCONDITIONS" to "Útállapot", "WEATHERRELATEDROADCONDITIONS" to "Időjárási útviszony",
        "AUTHORITYOPERATION" to "Hatósági intézkedés", "ANIMALPRESENCEOBSTRUCTION" to "Állat az úton",
        "ROADORCARRIAGEWAYORLANEMANAGEMENT" to "Forgalomkorlátozás", "ABNORMALTRAFFIC" to "Torlódás"
    )
    private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key).trim()

    fun parse(source: BulletinSource, body: String): List<Bulletin> {
        val rescue = source == BulletinSource.RESCUE
        val rows = if (rescue) {
            val marker = Regex("""eventMessages\s*:\s*\[""").find(body) ?: error("Missing event list")
            val script = body.substring(marker.range.last).substringBefore("</script>")
            JSONArray(script.substring(0, script.lastIndexOf(']') + 1))
        } else JSONObject(body).getJSONArray("features")
        var validRows = 0
        val parsed = (0 until rows.length()).mapNotNull { i ->
            try {
                val row = rows.getJSONObject(i)
                val event = if (rescue) rescueEvent(row) else roadEvent(row, source)
                validRows++
                event
            } catch (_: Exception) {
                null // A single broken record must not invalidate the other events.
            }
        }
        check(rows.length() == 0 || validRows > 0) { "Invalid event data" }
        return parsed
    }

    private fun rescueEvent(row: JSONObject): Bulletin {
        fun decode(key: String) = URLDecoder.decode(row.text(key), "UTF-8").replace(Regex("<[^>]+>"), " ").trim()
        fun epoch(key: String) = LocalDateTime.parse(row.getString(key)).atZone(budapest).toEpochSecond()
        val coords = row.getString("location").split(',')
        val start = epoch("event_date")
        val end = if (row.text("expire_date").isBlank()) start + 86400 else epoch("expire_date")
        return Bulletin("k:${row.getLong("event_id")}", GeoPoint(coords[0].toDouble(), coords[1].toDouble()),
            decode("msg_title").ifBlank { "Katasztrófavédelem" },
            listOf(row.text("mainCategoryName"), decode("address")).filter(String::isNotBlank).joinToString("\n"),
            start, minOf(end, start + 86400),
            listOf(decode("msg_details").ifBlank { decode("msg_mobile") }).filter(String::isNotBlank))
    }

    private fun roadEvent(row: JSONObject, source: BulletinSource): Bulletin? {
        val p = row.getJSONObject("properties")
        val type = if (source == BulletinSource.ACCIDENT) "ACCIDENT" else p.getString("situationRecordType")
        val title = types[type] ?: return null
        val accident = type == "ACCIDENT"
        val start = p.getLong("overallStartTimeEpoch")
        val end = p.optLong("overallEndTimeEpoch")
        val updated = p.optLong("situationRecordVersionTimeEpoch", p.optLong("publishDateEpoch", start))
        if (!accident && end - start > 3 * 86400) return null
        val until = when {
            accident && end <= 0 -> updated + 10800
            accident -> end
            else -> minOf(start + 3 * 86400, end.takeIf { it > 0 } ?: Long.MAX_VALUE)
        }
        val point = if (!p.isNull("centerY") && !p.isNull("centerX")) GeoPoint(p.getDouble("centerY"), p.getDouble("centerX"))
        else {
            var coords = row.getJSONObject("geometry").getJSONArray("coordinates")
            while (coords.optJSONArray(0) != null) coords = coords.getJSONArray(0)
            GeoPoint(coords.getDouble(1), coords.getDouble(0))
        }
        val road = p.text("roadNumber")
        val section = buildString {
            append(if (road.toIntOrNull() != null) "$road. sz. út" else road)
            if (!p.isNull("startPointKm")) append(" " + (p.getDouble("startPointKm") + p.optInt("startPointM") / 1000.0).kilometers())
        }
        val details = buildList {
            when (p.text("secondaryType").substringAfterLast('.')) {
                "ACCIDENT_INVESTIGATION_WORK" -> add("Baleset-helyszínelés")
                "EMERGENCY_SERVICES" -> add("Mentés folyik")
                "POLICE_INVESTIGATION" -> add("Rendőrségi intézkedés")
            }
            val lanes = p.optInt("originalNumberOfLanes")
            val closed = p.optInt("numberOfLanesRestricted")
            if (closed > 0) add("$closed sáv lezárva" + if (lanes > 0) " ($lanes sávból)" else "")
            else if (p.text("constrictionType") == "CARRIAGEWAY_BLOCKED" || p.optDouble("capacityRemaining") == 0.0) add("Úttest lezárva")
            if (p.optInt("temporarySpeedLimit") > 0) add("${p.optInt("temporarySpeedLimit")} km/h sebességkorlátozás")
            listOf("generalPublicCommentHu", "titleHu", "description").map { p.text(it) }.firstOrNull { it.isNotBlank() }?.let { add(it) }
            if (end > 0) add("Várható vége: ${end.eventTime()}")
        }
        return Bulletin("u:" + p.text("id").ifBlank { return null }, point, title,
            listOf(p.text("roadName"), section).filter(String::isNotBlank).joinToString("\n"),
            start, until, details, accident, road)
    }
}
