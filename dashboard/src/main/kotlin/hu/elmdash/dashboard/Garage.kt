package hu.elmdash.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import hu.elmdash.connection.CarAppearance
import hu.elmdash.connection.DashboardState
import hu.elmdash.connection.OdometerReading
import hu.elmdash.connection.Phase
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

internal val Coral = Color(0xFFFF706E)
private val mist = Color(0xFFA8AFBA)
private val snow = Color(0xFFF3F5F8)
private val card = Color(0xFF202328)

@Composable
internal fun DashIcon(icon: Int, label: String? = null, size: Int = 22, tint: Color = LocalContentColor.current) {
    Icon(painterResource(icon), label, Modifier.size(size.dp), tint)
}

@Composable
internal fun GarageAction(icon: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick, modifier = Modifier.size(48.dp)) {
        Box(Modifier.size(40.dp).background(Color.White.copy(.066f), CircleShape), contentAlignment = Alignment.Center) {
            DashIcon(icon, label, 21, snow)
        }
    }
}

// Keep the switches and rotation above the portrait / unfolded layout branches.
@Stable
internal class ShowroomState(yaw: Float, illuminated: Boolean = false, flashing: Boolean = false) {
    var angle by mutableFloatStateOf(yaw)
    var headlights by mutableStateOf(illuminated)
    var hazards by mutableStateOf(flashing)
    var interaction by mutableIntStateOf(0)
        private set

    fun pauseRotation() { interaction++ }

    fun turnTo(degrees: Float) {
        pauseRotation()
        angle = degrees % 360f
    }

    companion object {
        val saver = listSaver<ShowroomState, Any>(
            save = { listOf(it.angle, it.headlights, it.hazards) },
            restore = { ShowroomState(it[0] as Float, it[1] as Boolean, it[2] as Boolean) }
        )
    }
}

@Composable
internal fun rememberShowroomState(initialAngle: Float) =
    rememberSaveable(saver = ShowroomState.saver) { ShowroomState(initialAngle) }

@Composable
internal fun Showroom(modifier: Modifier, viewportHeight: Dp, appearance: CarAppearance,
                      scene: ShowroomState, preview: Boolean = false) {
    var unavailable by remember { mutableStateOf(false) }
    var flash by remember(scene.hazards) { mutableStateOf(scene.hazards) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var touching by remember(scene) { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    if (visible && !touching && !unavailable) LaunchedEffect(lifecycle, scene, scene.interaction) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(4_000)
            var previous = withFrameNanos { it }
            while (isActive) {
                withFrameNanos { time ->
                    // Limit rendering to about 30 fps. Avoid jumping after a stalled frame.
                    val elapsed = time - previous
                    if (elapsed >= 31_000_000L && !touching) {
                        scene.angle = (scene.angle - 7f * elapsed.coerceAtMost(125_000_000L) / 1e9f) % 360f
                        previous = time
                    }
                }
            }
        }
    }
    if (visible && scene.hazards && !unavailable) LaunchedEffect(lifecycle, scene) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            flash = true
            while (isActive) {
                delay(350)
                flash = !flash
            }
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        // The dashboard grid measures its rows with unbounded height, even in landscape.
        val controlsHeight = if (preview) 48.dp else 16.dp
        val carWidth = (viewportHeight - controlsHeight - 2.dp).coerceAtLeast(112.dp) * 1.82f
        Box(Modifier.widthIn(max = carWidth).fillMaxWidth().padding(bottom = controlsHeight).aspectRatio(1.82f).drawBehind {
            drawRect(Brush.radialGradient(listOf(Color(0xff444952), Color(0xff25292f), Color.Transparent),
                Offset(size.width * .49f, size.height * .57f), size.width * .5f))
            val bg = Color(0xff121416)
            drawRect(Brush.verticalGradient(0f to bg, .32f to bg.copy(alpha = 0f),
                .68f to bg.copy(alpha = 0f), 1f to bg))
        }.onGloballyPositioned {
            visible = !it.boundsInWindow().isEmpty
        }.pointerInput(scene) {
            // Observe without consuming, including a long press or a parent taking over scrolling.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touching = true
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    touching = false
                    scene.pauseRotation()
                }
            }
        }.pointerInput(scene) {
            detectHorizontalDragGestures { change, dx ->
                change.consume()
                scene.angle = (scene.angle + dx * 245 / size.width) % 360f
            }
        }.pointerInput(scene) {
            detectTapGestures(
                onDoubleTap = { scene.hazards = !scene.hazards },
                onTap = { scene.headlights = !scene.headlights }
            )
        }.semantics {
            contentDescription = "Ötajtós Chevrolet Kalos, 2005. Vízszintesen húzva forgatható."
            stateDescription = (if (scene.headlights) "Világítás bekapcsolva" else "Világítás kikapcsolva") +
                (if (scene.hazards) ", elakadásjelző bekapcsolva" else ", elakadásjelző kikapcsolva")
            onClick("Világítás kapcsolása") { scene.pauseRotation(); scene.headlights = !scene.headlights; true }
            customActions = listOf(
                CustomAccessibilityAction("Elakadásjelző kapcsolása") { scene.pauseRotation(); scene.hazards = !scene.hazards; true },
                CustomAccessibilityAction("Forgatás balra") { scene.turnTo(scene.angle - 45); true },
                CustomAccessibilityAction("Forgatás jobbra") { scene.turnTo(scene.angle + 45); true }
            )
        }, contentAlignment = Alignment.Center) {
            if (unavailable) Text("A 3D-nézet nem érhető el.", color = mist)
            else AndroidView(factory = { KalosView(it).apply { onUnavailable = { unavailable = true } } },
                modifier = Modifier.matchParentSize(), update = {
                    it.lights = ModelLights(scene.headlights, flash)
                    it.appearance = appearance
                    it.yaw = scene.angle
                })
        }
        if (!unavailable) Row(Modifier.align(Alignment.BottomCenter),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (preview) TextButton(onClick = { scene.turnTo(90f) }) { Text("Elöl") }
            if (!preview) {
                Text("1×", fontSize = 11.sp, color = mist)
                DashIcon(R.drawable.dash_beam, size = 16, tint = if (scene.headlights) Color(0xFF97D9FF) else mist)
                Spacer(Modifier.width(14.dp))
                Text("2×", fontSize = 11.sp, color = mist)
                DashIcon(R.drawable.dash_hazard, size = 16, tint = if (scene.hazards) Color(0xFFFFB342) else mist)
            }
            if (preview) TextButton(onClick = { scene.turnTo(270f) }) { Text("Hátul") }
        }
    }
}

@Composable
private fun Stat(modifier: Modifier, icon: Int, label: String, value: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, color = card, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DashIcon(icon, size = 19, tint = Coral)
                Spacer(Modifier.width(7.dp))
                Text(label, Modifier.weight(1f), color = mist, fontSize = 13.sp, lineHeight = 16.sp)
                DashIcon(R.drawable.dash_chevron, size = 14, tint = mist)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.6).sp,
                    maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Text(" km", fontSize = 14.sp, color = mist)
            }
        }
    }
}

@Composable
internal fun Garage(state: DashboardState, odo: OdometerReading?, appearance: CarAppearance, onOdometer: () -> Unit, onFuel: () -> Unit,
                    onJournal: () -> Unit, onConnect: () -> Unit, viewportHeight: Dp) {
    val scene = rememberShowroomState(52f)
    val tank = state.journal.tank
    val range = state.range.displayKm
    val active = state.phase == Phase.LIVE && !state.simulated
    val percentage = tank.percent
    val metrics: @Composable ColumnScope.() -> Unit = {
        Surface(onClick = onConnect, shape = RoundedCornerShape(18.dp), color = card, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                DashIcon(R.drawable.dash_bluetooth, size = 20, tint = if (active) Color(0xFF75E6B1) else mist)
                Spacer(Modifier.width(9.dp))
                Text(if (state.simulated) "Demó" else state.phase.label, Modifier.weight(1f), fontSize = 14.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (state.active) "Kapcsolat" else "Csatlakozás", color = Coral, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                DashIcon(R.drawable.dash_chevron, size = 16, tint = Coral)
            }
        }
        Surface(onClick = onFuel, shape = RoundedCornerShape(16.dp), color = card) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DashIcon(R.drawable.dash_fuel, size = 19, tint = mist)
                    Spacer(Modifier.width(8.dp))
                    Text("Becsült hatótáv", Modifier.weight(1f), color = mist, fontSize = 13.sp)
                    Text(range?.let { "≈ $it km" } ?: "— km", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                }
                Box(Modifier.fillMaxWidth().height(5.dp).background(Color.White.copy(.12f), CircleShape)) {
                    if (percentage != null) Box(Modifier.fillMaxHeight().fillMaxWidth((percentage / 100).toFloat().coerceIn(0f,1f))
                        .background(Coral, CircleShape))
                }
                Text(if (percentage == null) "Az első teletankolás után lesz becslés."
                    else "≈ ${percentage.roundToInt()}%   ·   ${String.format(Locale.forLanguageTag("hu-HU"), "%.1f", tank.remainingLiters)} l",
                    fontSize = 13.sp, lineHeight = 17.sp, color = mist)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
            Stat(Modifier.weight(1f).fillMaxHeight(), R.drawable.dash_camera, "Óraállás", odo?.km?.kmLabel() ?: "—", onOdometer)
            Stat(Modifier.weight(1f).fillMaxHeight(), R.drawable.dash_road, "Ma",
                if (state.daily.started) String.format(Locale.forLanguageTag("hu-HU"), "%.1f", state.daily.distanceKm) else "—", onJournal)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 650.dp) {
            Row(verticalAlignment = if (viewportHeight < 280.dp) Alignment.Top else Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Showroom(Modifier.weight(1.2f), viewportHeight, appearance, scene)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), content = metrics)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Showroom(Modifier.fillMaxWidth(), viewportHeight, appearance, scene)
                metrics()
            }
        }
    }
}
