package hu.elmdash.elm

import org.junit.Assert.*
import org.junit.Test

class TroubleCodesTest {
    private fun stored(raw: String) = TroubleCodes.parse(raw, FaultService.STORED)

    @Test fun legacyWithHeadersChecksumEchoAndPadding() {
        assertEquals(listOf("P0133", "U0123"), stored("03\r48 6B 10 43 01 33 C1 23 00 00 AB\r>"))
        assertEquals(listOf("C1234", "B2001"), stored("87 F1 10 43 52 34 A0 01 00 00 11"))
        assertEquals(listOf("P0420"), stored("43042000000000"))
        assertEquals(emptyList<String>(), stored("48 6B 10 43 00 00 00 00 00 00 13"))
    }

    @Test fun canCountAndMultipleResponders() {
        assertEquals(listOf("P0133", "P0420"), stored("7E8 04 43 01 01 33 00 00 00\r7E9 06 43 02 04 20 01 33"))
        assertEquals(listOf("P0133"), stored("18DAF110 04 43 01 01 33"))
        assertEquals(emptyList<String>(), TroubleCodes.parse("18 DA F1 10 02 47 00 00 00 00 00 00", FaultService.PENDING))
        assertEquals(listOf("P0456"), TroubleCodes.parse("47 04 56 00 00", FaultService.PENDING))
    }

    @Test fun interleavedIsoTpAndCounterValidation() {
        val first = "7E8 10 0A 43 04 01 33 C1 23\r7E9 02 43 00\r"
        assertEquals(listOf("P0133", "U0123", "P0420", "B2001"), stored(first + "7E8 21 04 20 A0 01 00 00 00"))
        assertNull(stored(first))
        assertNull(stored(first + "7E8 22 04 20 A0 01"))
        assertNull(stored(first + "7EA 21 04 20 A0 01"))
    }

    @Test fun missingOrCorruptIsNeverAnAllClear() {
        for (raw in listOf("", "NO DATA", "?", "7E8 03 43 01 33", "7E8 04 43 01 00 00",
                "7E8 04 43 02 01 33", "7E8 06 43 01 01 33", "7E8 02 47 00", "7E8 03 7F 03 11",
                "7E8 02 43 00\rSTOPPED", "48 6B 10 43 01 33", "7E8 10 09 43 04 01 33 C1 23")) {
            assertNull(raw, stored(raw))
        }
    }
}
