package hu.elmdash.app

import android.content.Intent
import androidx.compose.runtime.mutableIntStateOf
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import hu.elmdash.connection.DashboardGraph
import hu.elmdash.dashboard.ElmDashboard

class ElmApplication : Application() {
    override fun onCreate() { super.onCreate(); hu.elmdash.connection.Diagnostics.initialize(this); DashboardGraph.get(this); initializeAutoConnection(this) }
}

class MainActivity : ComponentActivity() {
    private val reviewRequest = mutableIntStateOf(0)
    private val odometerRequest = mutableIntStateOf(0)
    private val fuelRequest = mutableIntStateOf(0)
    private fun handleRequest(intent: Intent) {
        when (intent.action) {
            "hu.elmdash.OPEN_FUEL" -> fuelRequest.intValue++
            hu.elmdash.connection.TripReviewWorker.ACTION -> reviewRequest.intValue++
            hu.elmdash.connection.Odometer.ACTION -> odometerRequest.intValue++
            else -> return
        }
        intent.action = null
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRequest(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleRequest(intent)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { ElmDashboard(DashboardGraph.get(this), BuildConfig.FLAVOR, radioContent(), openReviewRequest = reviewRequest.intValue, openFuelRequest = fuelRequest.intValue, openOdometerRequest = odometerRequest.intValue, parkingPreview = BuildConfig.DEBUG && intent.getBooleanExtra("parking_preview", false)) }
    }
}
