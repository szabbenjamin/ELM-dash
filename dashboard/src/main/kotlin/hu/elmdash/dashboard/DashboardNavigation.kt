package hu.elmdash.dashboard

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.elmdash.connection.CarAppearance
import hu.elmdash.connection.CarWidget
import hu.elmdash.connection.DashboardState

internal enum class Page(val title: String, val icon: Int) {
    HOME("Műszerfal", R.drawable.dash_gauge),
    FUEL("Üzemanyag", R.drawable.dash_fuel),
    JOURNAL("Napló", R.drawable.dash_book),
    SERVICE("Szerviz", R.drawable.dash_tool),
    RADIO("Rádió", R.drawable.dash_radio),
    NEARBY("Közeli események", R.drawable.dash_pin),
    SETTINGS("Beállítások", R.drawable.dash_settings),
    CONNECTION("Kapcsolat", R.drawable.dash_bluetooth),
    APPEARANCE("Autó neve és megjelenése", R.drawable.dash_car),
    PROFILE("Autó és fogyasztás", R.drawable.dash_fuel),
    ROUTE("Útvonal és WebDAV", R.drawable.dash_map),
    TRAFFIC("Útinform · Android Auto", R.drawable.dash_road),
    DIAGNOSTICS("Hibajelentés · Sentry", R.drawable.dash_tool)
}

private val mainTabs = listOf(Page.HOME, Page.FUEL, Page.JOURNAL, Page.SERVICE, Page.RADIO)

@Composable
internal fun TabBar(current: Page, radio: Boolean, select: (Page) -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(NavigationBarDefaults.windowInsets).selectableGroup()) {
        for (page in mainTabs) {
            if (page == Page.RADIO && !radio) continue
            val selected = current == page
            val tint = if (selected) Coral else MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.weight(1f).selectable(selected, role = Role.Tab) { select(page) }
                .heightIn(min = 60.dp).padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(46.dp, 29.dp)
                    .background(Coral.copy(alpha = if (selected) .15f else 0f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center) {
                    DashIcon(page.icon, size = 21, tint = tint)
                }
                Text(page.title, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun PageHeader(page: Page, carName: String, canGoBack: Boolean, active: Boolean, back: () -> Unit,
                        accounts: () -> Unit, settings: () -> Unit, stop: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (page == Page.HOME) 62.dp else 54.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (canGoBack) {
            IconButton(onClick = back, modifier = Modifier.rotate(180f)) {
                DashIcon(R.drawable.dash_chevron, "Vissza", 25)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(if (page == Page.HOME) carName else page.title,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontSize = if (page == Page.HOME) 25.sp else 22.sp, lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = (-.6).sp)
            if (page == Page.HOME) Text(if (carName.equals(CarAppearance.DEFAULT_NAME, ignoreCase = true))
                "1.2 8V  ·  2005" else "Chevrolet Kalos  ·  2005", fontSize = 13.sp, lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!canGoBack) {
            if (!active) GarageAction(R.drawable.dash_person, "Bejelentkezés és fiókok", accounts)
            GarageAction(R.drawable.dash_settings, "Kapcsolat és beállítások", settings)
        }
        if (active) TextButton(onClick = stop) { Text("Leállítás") }
    }
}

@Composable
internal fun MenuRow(icon: Int, title: String, detail: String? = null, expanded: Boolean? = null,
                     highlight: Boolean = false, onClick: () -> Unit) {
    val modifier = if (expanded == null) Modifier else Modifier.semantics {
        stateDescription = if (expanded) "Kinyitva" else "Összecsukva"
    }
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
        Row(Modifier.heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DashIcon(icon, size = 20, tint = Coral)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 19.sp,
                    color = if (highlight) MaterialTheme.colorScheme.tertiary else LocalContentColor.current)
                if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp, lineHeight = 17.sp)
            }
            Box(Modifier.rotate(when (expanded) { true -> -90f; false -> 90f; null -> 0f })) {
                DashIcon(R.drawable.dash_chevron, size = 17, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun Disclosure(icon: Int, title: String, detail: String? = null,
                        highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(15.dp)) {
        Column {
            MenuRow(icon, title, detail, open, highlight) { open = !open }
            if (open) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
        }
    }
}

@Composable
internal fun SettingsMenu(state: DashboardState, accounts: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        MenuRow(Page.CONNECTION.icon, "OBD-kapcsolat", state.phase.label) { open(Page.CONNECTION) }
        MenuRow(R.drawable.dash_person, "Bejelentkezés és fiókok", onClick = accounts)
        for (item in listOf(Page.APPEARANCE, Page.PROFILE, Page.ROUTE, Page.TRAFFIC, Page.DIAGNOSTICS)) {
            MenuRow(item.icon, item.title) { open(item) }
        }
        MenuRow(R.drawable.dash_gauge, "Autó-widget hozzáadása") {
            val manager = AppWidgetManager.getInstance(context)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(ComponentName(context, CarWidget::class.java), null, null)
            } else {
                Toast.makeText(context, "Kezdőképernyő → Widgetek → Chevrolet Kalos · Autó", Toast.LENGTH_LONG).show()
            }
        }
        val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
        Text("Chevrolet Kalos  ·  $version", modifier = Modifier.padding(vertical = 8.dp),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
