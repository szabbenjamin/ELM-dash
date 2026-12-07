package hu.elmdash.connection

import android.content.Context
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import java.net.URI

object Diagnostics {
    private fun prefs(context: Context) = context.getSharedPreferences("elm-diagnostics", Context.MODE_PRIVATE)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)
    fun dsn(context: Context) = prefs(context).getString("dsn", "").orEmpty()
    fun validate(value: String) {
        val uri = URI(value)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && !uri.rawUserInfo.isNullOrBlank() &&
            !uri.rawUserInfo.contains(':') && uri.query == null && uri.fragment == null &&
            uri.path.substringAfterLast('/').toLongOrNull() != null) { "HTTPS Sentry DSN szükséges: https://nyilvánoskulcs@szerver/projektazonosító" }
    }
    fun save(context: Context, enabled: Boolean, dsn: String) {
        if(enabled || dsn.isNotBlank()) validate(dsn.trim())
        Sentry.close()
        // Clear queued events before changing destination or disabling consent.
        java.io.File(context.cacheDir, "elm-sentry").deleteRecursively()
        check(prefs(context).edit().putBoolean("enabled", enabled).putString("dsn", dsn.trim()).commit())
        initialize(context)
    }
    fun initialize(context: Context) {
        if(!enabled(context)) return
        runCatching {
            validate(dsn(context))
            SentryAndroid.init(context) { options ->
                options.dsn = dsn(context)
                options.cacheDirPath = java.io.File(context.cacheDir, "elm-sentry").absolutePath
                options.isSendDefaultPii = false
                options.isAnrReportInDebug = true
                options.isEnableAutoSessionTracking = false
                options.isEnableActivityLifecycleBreadcrumbs = false
                options.isEnableAppLifecycleBreadcrumbs = false
                options.isEnableSystemEventBreadcrumbs = false
                options.isEnableAppComponentBreadcrumbs = false
                options.isEnableNetworkEventBreadcrumbs = false
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.maxBreadcrumbs = 0
                options.setBeforeSend { event, _ -> scrub(event) }
            }
        }
    }
    internal fun scrub(event: SentryEvent): SentryEvent {
        event.user = null; event.request = null; event.breadcrumbs = null; event.serverName = null
        event.message = null
        event.exceptions?.forEach { it.value = null }
        event.contexts.device?.name = null
        event.contexts.device?.id = null
        event.extras?.clear()
        return event
    }
    fun report(error: Throwable, area: String) {
        if(!Sentry.isEnabled()) return
        val event = SentryEvent(error)
        event.setTag("component", area)
        Sentry.captureEvent(event)
    }
    fun test(): String {
        check(Sentry.isEnabled()) { "Előbb engedélyezd és mentsd a Sentry-beállítást." }
        val event = SentryEvent(IllegalStateException("ELM Dash test"))
        event.setTag("component", "manual-test")
        return Sentry.captureEvent(event).toString()
    }
}
