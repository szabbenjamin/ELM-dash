package hu.elmdash.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.elmdash.connection.CarAppearance
import kotlin.math.roundToInt

private val paints = listOf(
    "Piros" to CarAppearance.RED, "Bordó" to 0x961830, "Narancs" to 0xFA681D,
    "Sárga" to 0xFFC52E, "Zöld" to 0x128654, "Türkiz" to 0x16B9BD,
    "Kék" to 0x1762E4, "Sötétkék" to 0x173461, "Fehér" to 0xF9FBFF,
    "Ezüst" to 0xB4BDC8, "Grafit" to 0x545A62, "Fekete" to 0x13161B
)

private fun hex(rgb: Int) = rgb.toString(16).padStart(6, '0').uppercase()
private fun color(rgb: Int) = Color(rgb or 0xFF000000.toInt())

@Composable
internal fun AppearanceScreen(saved: CarAppearance, onSave: (CarAppearance) -> Unit) {
    val scene = rememberShowroomState(67f)
    var carName by rememberSaveable { mutableStateOf(saved.name) }
    var tinted by rememberSaveable { mutableStateOf(saved.tintedRearWindows) }
    var text by rememberSaveable { mutableStateOf(saved.plate) }
    var rgb by rememberSaveable { mutableIntStateOf(saved.rgb) }
    var code by rememberSaveable { mutableStateOf(hex(saved.rgb)) }
    var custom by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val plate = CarAppearance.normalizedPlate(text)
    val valid = CarAppearance.validPlate(plate)
    val preview = CarAppearance(if (valid) plate else saved.plate, rgb, carName.trim(), tinted)
    fun choose(value: Int) {
        rgb = value
        code = hex(value)
    }

    val form: @Composable ColumnScope.() -> Unit = {
        OutlinedTextField(carName, { if (it.length <= CarAppearance.MAX_NAME_LENGTH) carName = it },
            Modifier.fillMaxWidth(), label = { Text("Autó neve") }, placeholder = { Text(CarAppearance.DEFAULT_NAME) },
            supportingText = { Text("Üresen a Chevrolet Kalos név jelenik meg.") },
            singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        OutlinedTextField(text, { text = it.uppercase() }, Modifier.fillMaxWidth(),
            label = { Text("Rendszám") }, placeholder = { Text("ABC-123 vagy AB CD-123") },
            singleLine = true, isError = !valid,
            supportingText = {
                if (!valid) Text("Legfeljebb ${CarAppearance.MAX_PLATE_LENGTH} karakter. Betűt, számot, szóközt és kötőjelet használhatsz.")
                else if (plate.isEmpty()) Text("Üresen a KALOS felirat marad.")
                else Text("Az első és a hátsó táblán is megjelenik.")
            },
            textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val name = paints.firstOrNull { it.second == rgb }?.first ?: "#${hex(rgb)}"
            Text("Fényezés · $name", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                focus.clearFocus()
                code = hex(rgb)
                custom = !custom
            }) {
                Text("Egyéni szín")
                Box(Modifier.rotate(if (custom) -90f else 90f)) { DashIcon(R.drawable.dash_chevron, size = 17) }
            }
        }
        PaintPalette(rgb) {
            focus.clearFocus()
            choose(it)
        }
        if (custom) {
            OutlinedTextField(code, { input ->
                val next = input.trim().removePrefix("#").uppercase()
                if (next.length <= 6 && next.all { it in "0123456789ABCDEF" }) {
                    code = next
                    if (next.length == 6) rgb = next.toInt(16)
                }
            }, modifier = Modifier.fillMaxWidth(), singleLine = true, isError = code.length != 6,
                label = { Text("Színkód (HEX)") }, prefix = { Text("#") },
                trailingIcon = { Box(Modifier.size(28.dp).background(color(rgb), CircleShape).border(1.dp, Color.Gray, CircleShape)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
            Column {
                ColorChannel("Piros", 16, rgb, Color(0xFFFF706E), ::choose)
                ColorChannel("Zöld", 8, rgb, Color(0xFF60DB99), ::choose)
                ColorChannel("Kék", 0, rgb, Color(0xFF70AEFF), ::choose)
            }
        }
        Row(Modifier.fillMaxWidth().toggleable(tinted, role = Role.Checkbox, onValueChange = {
            focus.clearFocus()
            tinted = it
            scene.pauseRotation()
        }).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = tinted, onCheckedChange = null)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Sötétített hátsó ablakok", style = MaterialTheme.typography.titleMedium)
                Text("Hátsó oldalablakok és hátsó szélvédő", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                focus.clearFocus()
                carName = ""
                tinted = CarAppearance().tintedRearWindows
                text = ""
                choose(CarAppearance.RED)
                custom = false
            }, modifier = Modifier.weight(1f)) { Text("Alaphelyzet") }
            Button(onClick = { focus.clearFocus(); onSave(preview) }, enabled = valid && code.length == 6,
                modifier = Modifier.weight(1f)) { Text("Mentés") }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scroll = rememberScrollState()
        val height = maxHeight
        if (maxWidth >= 680.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Showroom(Modifier.weight(1f), height, preview, scene, preview = true)
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = form)
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Showroom(Modifier.widthIn(max = 480.dp).fillMaxWidth(), height * .47f, preview, scene, preview = true)
                Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(scroll).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = form)
            }
        }
    }
}

@Composable
private fun PaintPalette(selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth >= 288.dp) 6 else 4
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in paints.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for ((name, value) in row) {
                        val paint = color(value)
                        val checked = value == selected
                        Box(Modifier.size(48.dp).selectable(checked, role = Role.RadioButton) { onSelect(value) }
                            .semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
                            if (checked) Box(Modifier.size(46.dp).border(2.dp, Color.White, CircleShape))
                            val shading = Brush.verticalGradient(listOf(
                                androidx.compose.ui.graphics.lerp(paint, Color.White, .24f), paint,
                                androidx.compose.ui.graphics.lerp(paint, Color.Black, .26f)))
                            Box(Modifier.size(36.dp).background(shading, CircleShape)
                                .border(1.dp, Color.White.copy(alpha = .22f), CircleShape), contentAlignment = Alignment.Center) {
                                if (checked) DashIcon(R.drawable.dash_check, size = 20,
                                    tint = if (paint.luminance() > .38f) Color.Black else Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannel(label: String, shift: Int, rgb: Int, tint: Color, onSelect: (Int) -> Unit) {
    val channel = (rgb shr shift) and 255
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(54.dp), style = MaterialTheme.typography.bodyMedium)
        Slider(channel.toFloat(), { onSelect((rgb and (255 shl shift).inv()) or (it.roundToInt() shl shift)) },
            Modifier.weight(1f).semantics { contentDescription = label }, valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint))
        Text("$channel", Modifier.width(42.dp).padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
