package hu.elmdash.trip

import org.junit.Assert.*
import org.junit.Test

class OdometerParserTest {
    @Test fun preferTotalAndRejectAmbiguousReadings() {
        assertEquals(123456, OdometerParser.suggest("60 80 100\nODO 123 456 km\nTRIP 904.2"))
        assertEquals(45678, OdometerParser.suggest("045678 km"))
        assertEquals(1234, OdometerParser.suggest("ODO 1234"))
        assertNull(OdometerParser.suggest("TRIP 145678\n15:32\n160 km/h"))
        assertNull(OdometerParser.suggest("123456\n345678"))
        assertNull(OdometerParser.suggest("TRIP A 00012.4"))
    }
}
