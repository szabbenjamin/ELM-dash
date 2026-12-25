package hu.elmdash.traffic

import org.junit.Assert.*
import org.junit.Test

class NearbyTest {
    private val here = GeoPoint(47.0, 19.0)
    private fun road(id: String, type: String, extra: String = "") = """
        {"properties":{"id":"$id","situationRecordType":"$type","roadNumber":"M1",
        "overallStartTimeEpoch":1000,"centerX":19,"centerY":47.01$extra}}
    """
    private fun parse(vararg rows: String) = NearbyParser.parse(BulletinSource.ACTIVE,
        """{"features":[${rows.joinToString()}]}""")
    private val crash = road("1", "ACCIDENT")
    private val police = road("2", "AUTHORITYOPERATION", ""","secondaryType":"x.ACCIDENT_INVESTIGATION_WORK",
        "numberOfLanesRestricted":1,"originalNumberOfLanes":3,"overallEndTimeEpoch":8000""")

    @Test fun mergeBeforeHidingObstacles() {
        val events = parse(police, crash, crash, road("3","CONSTRUCTIONWORKS"))
        val options = NearbyOptions(obstacles = false)
        val match = nearbyItems(events, here, 2000, options).single()
        assertTrue(match.event.accident)
        assertEquals(3, match.event.details.size)
        assertTrue("1 sáv lezárva (3 sávból)" in match.event.details)
        assertTrue(nearbyItems(events, here, 2000, options.copy(roadKm = 1)).isEmpty())
        assertTrue(nearbyItems(parse(police), here, 2000, options).isEmpty())
    }

    @Test fun ignoreStaleFutureAndInvalid() {
        val events = parse(crash, police, "{}", road("x","MAINTENANCEWORKS"),
            road("y","GENERALOBSTRUCTION", ""","overallEndTimeEpoch":999999"""))
        assertEquals(2, events.size)
        assertTrue(nearbyItems(events, here, 999, NearbyOptions()).isEmpty())
        assertTrue(nearbyItems(events, here, 11800, NearbyOptions()).isEmpty())
        assertTrue(nearbyItems(events, here, 8000, NearbyOptions()).single().event.details.isEmpty())
    }

    @Test fun brokenFeedIsNotAnEmptyList() {
        assertTrue(parse().isEmpty())
        assertTrue(runCatching { parse("{}") }.isFailure)
        assertTrue(runCatching { NearbyParser.parse(BulletinSource.RESCUE, "eventMessages: [") }.isFailure)
    }

    @Test fun rescueTimeAndRadius() {
        val rows = NearbyParser.parse(BulletinSource.RESCUE, """
            <script>map({eventMessages: [{"event_id":42,"event_date":"1970-01-01T01:00",
            "expire_date":"1970-01-01T02:00","location":"47.01,19","msg_title":"T%C5%B1z+van",
            "msg_details":"%3Cb%3EF%C3%BCst%3C%2Fb%3E"}]});</script>
        """)
        val item = nearbyItems(rows, here, 1000, NearbyOptions(roadKm = 1, obstacles = false)).single()
        assertEquals("Tűz van", item.event.title)
        assertEquals(listOf("Füst"), item.event.details)
        assertTrue(nearbyItems(rows, here, 3600, NearbyOptions()).isEmpty())
        assertTrue(nearbyItems(rows, here, 1000, NearbyOptions(rescueKm = 1)).isEmpty())
    }
}
