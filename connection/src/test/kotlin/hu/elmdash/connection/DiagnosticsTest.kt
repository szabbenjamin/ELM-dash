package hu.elmdash.connection
import io.sentry.SentryEvent
import io.sentry.protocol.User
import org.junit.Assert.*
import org.junit.Test
class DiagnosticsTest {
    @Test fun validatesDsnAndRemovesPersonalContext() {
        Diagnostics.validate("https://public@example.org/sentry/12")
        for (dsn in listOf("http://public@example.org/1", "https://example.org", "https://user:secret@example.org/1")) {
            assertTrue(runCatching { Diagnostics.validate(dsn) }.isFailure)
        }
        val event = SentryEvent()
        event.user = User().apply { email = "private@example.org" }
        event.setExtra("gps", "private")
        Diagnostics.scrub(event)
        assertNull(event.user)
        assertTrue(event.extras.orEmpty().isEmpty())
    }
}
