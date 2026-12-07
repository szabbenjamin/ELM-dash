package hu.elmdash.connection

import org.junit.Assert.assertEquals
import org.junit.Test

class RouteStorageTest {
    @Test fun warningAndStopBoundariesUseLongBytes() {
        val limit = 10_000_000_000L
        val free = 20_000_000_000L
        assertEquals(0, RouteStorage.level(207_000_000, limit, free))
        assertEquals(0, RouteStorage.level(7_999_999_999, limit, free))
        assertEquals(1, RouteStorage.level(8_000_000_000, limit, free))
        assertEquals(2, RouteStorage.level(limit, limit, free))
        assertEquals(3, RouteStorage.level(0, limit, 499_999_999))
        assertEquals(0, RouteStorage.level(0, limit, 500_000_000))
        assertEquals(10, RouteConfig().storageLimitGb)
    }
}
