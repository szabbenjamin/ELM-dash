package hu.elmdash.connection

import android.content.Context
import hu.elmdash.elm.ElmSession
import hu.elmdash.elm.FaultService
import hu.elmdash.obd.Pid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class FaultReport(val at: Long, val stored: List<String>?, val pending: List<String>?) {
    val count get() = (stored.orEmpty() + pending.orEmpty()).distinct().size
}

data class FaultStatus(val report: FaultReport? = null, val reading: Boolean = false, val error: String? = null)

fun DashboardState.canReadCodes(now: Long = nowMs) = phase == Phase.LIVE && !simulated &&
    telemetry.readings[Pid.SPEED]?.measuredFresh(now) == 0.0

/** Queued on the live controller's single polling loop. A failed read never replaces the last report. */
internal class FaultScan(context: Context) {
    private val prefs = context.getSharedPreferences("elm-dashboard", Context.MODE_PRIVATE)
    private var requested: ElmSession? = null
    private val mutable = MutableStateFlow(FaultStatus(load()))
    val state = mutable.asStateFlow()

    fun request(session: ElmSession) {
        if (requested != null) return
        requested = session
        mutable.value = FaultStatus(mutable.value.report, reading = true)
    }

    fun disconnected(session: ElmSession) {
        if (requested === session) fail("A kiolvasás megszakadt. Az előző eredmény megmaradt.")
    }

    private fun fail(message: String) {
        requested = null
        mutable.value = FaultStatus(mutable.value.report, error = message)
    }

    suspend fun poll(session: ElmSession, wallClock: () -> Long, allowed: () -> Boolean) {
        if (requested !== session) return
        if (!allowed()) return fail("Kiolvasáshoz friss, álló helyzetet jelző mérés kell.")
        val stored = session.readCodes(FaultService.STORED)
        val pending = if (allowed()) session.readCodes(FaultService.PENDING) else null
        if (requested !== session) return
        if (stored == null && pending == null) return fail("Az ECU nem adott értékelhető hibakódválaszt.")
        val report = FaultReport(wallClock(), stored, pending)
        val json = JSONObject().put("at", report.at)
            .put("stored", stored?.let { JSONArray(it) }).put("pending", pending?.let { JSONArray(it) })
        prefs.edit().putString("lastFaultScan", json.toString()).apply()
        requested = null
        mutable.value = FaultStatus(report)
    }

    private fun load(): FaultReport? = runCatching {
        val json = JSONObject(prefs.getString("lastFaultScan", null) ?: return null)
        fun codes(key: String) = json.optJSONArray(key)?.let { data ->
            List(data.length()) { data.getString(it) }.also { list ->
                require(list.all { it.matches(Regex("[PCBU][0-3][0-9A-F]{3}")) })
            }
        }
        FaultReport(json.getLong("at"), codes("stored"), codes("pending"))
    }.getOrNull()
}
