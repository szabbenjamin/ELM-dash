package hu.elmdash.obd

import hu.elmdash.elm.ElmSession
import hu.elmdash.elm.ElmTransport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ExtendedPidTest {
    @Test fun supportedScalarDecodersAndShortFrameChecks() {
        assertEquals(Pid.entries.size, Pid.entries.distinctBy { it.code }.size)
        for (pid in Pid.entries) assertNull(pid.decode(List(pid.size - 1) { 0 }))
        assertEquals(-12.5, Pid.STFT1.decode(listOf(112))!!, .001)
        assertEquals(10.0, Pid.TIMING.decode(listOf(148))!!, .001)
        assertEquals(.45, Pid.O2_1.decode(listOf(90, 255))!!, .0001)
        assertEquals(1.0, Pid.O2_RATIO_1.decode(listOf(128, 0, 16, 0))!!, .0001)
        assertEquals(-1.0, Pid.EVAP.decode(listOf(255, 252))!!, .001)
        assertEquals(-2.0, Pid.EVAP_ALT.decode(listOf(255, 254))!!, .001)
        assertEquals(88.0, Pid.OIL_TEMP.decode(listOf(128))!!, .001)
        assertEquals(360.0, Pid.CAT_1.decode(listOf(15, 160))!!, .001)
    }

    @Test fun extendedRequestsRequirePositiveSupportAndLeaveRoomForCore() = runTest {
        var time = 0L
        val commands = mutableListOf<String>()
        val port = object : ElmTransport {
            override suspend fun connect() = Unit
            override fun close() = Unit
            override suspend fun exchange(command: String, timeoutMs: Long): String {
                commands += command
                time += 500
                return when (command) {
                    "0100" -> "41 00 04 18 00 00"
                    "010C" -> "41 0C 0C 80"
                    "010D" -> "41 0D 14"
                    "0106" -> "41 06 90"
                    "ATRV" -> "14.1V"
                    else -> error("Unsupported command requested")
                }
            }
        }
        val repo = PidRepository(ElmSession(port)) { time }
        repo.discover()
        repeat(45) { repo.pollNext() }
        assertTrue(commands.count { it == "010C" } > 12)
        assertTrue(commands.count { it == "0106" } in 1..5)
        assertEquals(listOf(144), repo.telemetry.readings[Pid.STFT1]?.bytes)
        assertFalse(repo.telemetry.readings.containsKey(Pid.LTFT1))
    }
}
