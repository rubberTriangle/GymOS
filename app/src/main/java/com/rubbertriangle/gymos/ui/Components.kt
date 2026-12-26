package com.rubbertriangle.gymos.ui

import com.rubbertriangle.gymos.domain.tx
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rubbertriangle.gymos.data.Repo
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import com.rubbertriangle.gymos.domain.localDate
import com.rubbertriangle.gymos.domain.Lang
import com.rubbertriangle.gymos.domain.tv

// ---------- Formato ----------
val ES: Locale get() = if (Lang.en) Locale.UK else Locale.forLanguageTag("es-ES")
fun dayLetters() = if (Lang.en) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("L", "M", "X", "J", "V", "S", "D")
const val LB = 2.2046226
fun toDisp(kg: Double) = if (Repo.state.settings.unit == "lb") kg * LB else kg
fun toKg(v: Double) = if (Repo.state.settings.unit == "lb") v / LB else v
fun num(v: Double, decimals: Int = 1): String {
    val s = String.format(ES, "%.${decimals}f", v)
    return if (decimals > 0) s.trimEnd('0').trimEnd(',', '.') else s
}
fun wt(kg: Double, decimals: Int = 1) = "${num(toDisp(kg), decimals)} ${Repo.state.settings.unit}"
fun dur(s: Double) = if (s >= 3600) "${(s / 3600).toInt()} h ${((s % 3600) / 60).roundToInt()} min" else "${(s / 60).roundToInt()} min"
fun clock(seconds: Double): String {
    val s = maxOf(0, seconds.roundToInt()); val h = s / 3600; val m = s / 60 % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s % 60) else "%d:%02d".format(m, s % 60)
}
private val DATE get() = DateTimeFormatter.ofPattern("EEE d MMM yy", ES)
fun date(t: Double): String = localDate(t).format(DATE)

// ---------- Confirmaciones ----------
object Confirm {
    var pending by mutableStateOf<Pair<String, () -> Unit>?>(null)
    fun ask(message: String, onOk: () -> Unit) { pending = message to onOk }
}

@Composable
fun ConfirmHost() {
    val p = Confirm.pending ?: return
    AlertDialog(
        onDismissRequest = { Confirm.pending = null },
        text = { Text(p.first) },
        confirmButton = { TextButton(onClick = { Confirm.pending = null; p.second() }) { Text(tx("Confirmar", "Confirm")) } },
        dismissButton = { TextButton(onClick = { Confirm.pending = null }) { Text(tx("Volver", "Back")) } },
    )
}

// ---------- Piezas ----------
@Composable
fun Txt(text: String, modifier: Modifier = Modifier, dim: Boolean = false, bold: Boolean = false, size: Int = 15, color: Color? = null, align: TextAlign? = null) {
    Text(text, modifier, color = color ?: if (dim) pal().dim else pal().ink, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align)
}

@Composable
fun Box2(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color? = null, highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var m = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color ?: pal().card).border(1.dp, if (highlight) pal().accent else pal().line, RoundedCornerShape(16.dp))
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box2(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(title, Modifier.weight(1f), bold = true, size = 16)
            action?.invoke()
        }
        content()
    }
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, primary: Boolean = false, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = if (primary) pal().accent else pal().field
    val fg = if (primary) Color.White else if (danger) pal().danger else pal().ink
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(bg.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg.copy(alpha = if (enabled) 1f else 0.5f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center) }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Box2(modifier) {
        Txt(label, dim = true, size = 11)
        Txt(value, bold = true, size = 19)
    }
}

/** Rejilla sencilla: reparte los elementos en filas de [columns]. */
@Composable
fun <T> Grid(items: List<T>, columns: Int, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun Empty(text: String) = Txt(text, Modifier.fillMaxWidth().padding(vertical = 10.dp), dim = true, align = TextAlign.Center)

@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) pal().ink else pal().field).clickable { onSelect(v) }.heightIn(min = 40.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(label, color = if (on) pal().bg else pal().ink, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun Drop(value: String, options: List<Pair<String, String>>, modifier: Modifier = Modifier, label: String? = null, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) Txt(label, dim = true, size = 11)
        Box {
            Btn((options.firstOrNull { it.first == value }?.second ?: value) + "  ▾", Modifier.fillMaxWidth()) { open = true }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                options.forEach { (v, l) -> DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onChange(v) }) }
            }
        }
    }
}
fun opts(list: List<String>) = list.map { it to tv(it) }

@Composable
fun Input(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, label: String? = null, placeholder: String = "", keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, center: Boolean = false, error: Boolean = false, plain: Boolean = false, onFocus: (Boolean) -> Unit = {}) {
    Column(modifier) {
        if (label != null) Txt(label, dim = true, size = 11)
        val style = TextStyle(color = pal().ink, fontSize = 16.sp, textAlign = if (center) TextAlign.Center else TextAlign.Start)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = singleLine, textStyle = style,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard), cursorBrush = SolidColor(pal().ink),
            modifier = Modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) },
            decorationBox = { inner ->
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (plain) Color.Transparent else pal().field)
                        .border(1.dp, if (error) Color(0xFFEF4444) else Color.Transparent, RoundedCornerShape(12.dp))
                        .heightIn(min = 46.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                    contentAlignment = if (center) Alignment.Center else Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) Text(placeholder, color = pal().dim, fontSize = 15.sp, modifier = Modifier.fillMaxWidth(), textAlign = if (center) TextAlign.Center else TextAlign.Start)
                    inner()
                }
            },
        )
    }
}

private fun show(v: Double?) = if (v == null) "" else ((v * 100).roundToInt() / 100.0).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }

/** Campo numérico: admite coma o punto y marca en rojo los valores fuera de rango. */
@Composable
fun NumField(value: Double?, onChange: (Double?) -> Unit, modifier: Modifier = Modifier, label: String? = null, placeholder: String = "", center: Boolean = false, min: Double = 0.0, max: Double = 100000.0, plain: Boolean = false) {
    var text by remember { mutableStateOf(show(value)) }
    var focus by remember { mutableStateOf(false) }
    LaunchedEffect(value, focus) { if (!focus) text = show(value) }
    val parsed = text.replace(',', '.').toDoubleOrNull()
    val bad = text.isNotEmpty() && (parsed == null || parsed < min || parsed > max)
    Input(text, { t ->
        text = t
        val v = t.replace(',', '.').toDoubleOrNull()
        if (t.isEmpty()) onChange(null) else if (v != null && v >= min && v <= max) onChange(v)
    }, modifier, label, placeholder, KeyboardType.Decimal, center = center, error = bad, plain = plain, onFocus = { focus = it })
}

@Composable
fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Ventana a pantalla completa. Con scroll = false el contenido gestiona su propio desplazamiento. */
@Composable
fun Sheet(title: String, onClose: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(pal().bg).safeDrawingPadding().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(title, Modifier.weight(1f), bold = true, size = 19)
                Btn(tx("Cerrar", "Close"), onClick = onClose)
            }
            Spacer(Modifier.height(10.dp))
            var m: Modifier = Modifier.weight(1f).fillMaxWidth()
            if (scroll) m = m.verticalScroll(rememberScrollState())
            Column(m, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

data class Point(val label: String, val value: Double)

/** Gráfico de una serie (línea o barras). Toca o arrastra para ver cada valor. */
@Composable
fun Chart(data: List<Point>, bars: Boolean = false, format: (Double) -> String = { num(it) }) {
    if (data.isEmpty()) { Empty(tx("Sin datos en este periodo.", "No data for this period.")); return }
    var hit by remember(data.size) { mutableIntStateOf(data.lastIndex) }
    val i = hit.coerceIn(0, data.lastIndex)
    val color = pal().chart; val grid = pal().line; val dim = pal().dim
    val lo = if (bars) 0.0 else data.minOf { it.value }
    val hi = data.maxOf { it.value }
    val pad = if (bars) 0.0 else ((hi - lo) * 0.1).takeIf { it > 0 } ?: (abs(hi) * 0.05).takeIf { it > 0 } ?: 1.0
    val y0 = if (bars) 0.0 else lo - pad
    val y1 = (hi + pad).takeIf { it > y0 } ?: (y0 + 1)
    Row {
        Txt(data[i].label, Modifier.weight(1f), dim = true, size = 13)
        Txt(format(data[i].value), bold = true)
    }
    fun index(x: Float, width: Int): Int = if (data.size == 1) 0 else
        (if (bars) (x / width * data.size).toInt() else (x / width * (data.size - 1)).roundToInt()).coerceIn(0, data.lastIndex)
    Canvas(
        Modifier.fillMaxWidth().height(140.dp)
            .pointerInput(data) { detectTapGestures { hit = index(it.x, size.width) } }
            .pointerInput(data) { detectHorizontalDragGestures { change, _ -> hit = index(change.position.x, size.width) } },
    ) {
        val w = size.width; val h = size.height
        val slot = w / data.size
        fun px(k: Int) = if (bars) slot * k + slot / 2 else if (data.size == 1) w / 2 else 8f + k * (w - 16f) / (data.size - 1)
        fun py(v: Double) = h - ((v - y0) / (y1 - y0)).toFloat() * (h - 12f)
        listOf(0f, 0.5f, 1f).forEach { f -> drawLine(grid, Offset(0f, h - f * (h - 12f)), Offset(w, h - f * (h - 12f)), 1.dp.toPx()) }
        if (bars) data.forEachIndexed { k, p ->
            val bw = minOf(24.dp.toPx(), slot - 2.dp.toPx()).coerceAtLeast(1f)
            val top = py(p.value)
            drawRoundRect(color.copy(alpha = if (k == i) 1f else 0.65f), Offset(px(k) - bw / 2, top), Size(bw, (h - top).coerceAtLeast(0f)), CornerRadius(4.dp.toPx()))
        } else {
            for (k in 1..data.lastIndex) drawLine(color, Offset(px(k - 1), py(data[k - 1].value)), Offset(px(k), py(data[k].value)), 2.dp.toPx())
            drawLine(dim, Offset(px(i), 0f), Offset(px(i), h), 1.dp.toPx())
            drawCircle(color, 5.dp.toPx(), Offset(px(i), py(data[i].value)))
        }
    }
    Row {
        Txt(data.first().label, Modifier.weight(1f), dim = true, size = 11)
        Txt(if (bars) tx("máx. ${format(hi)}", "max ${format(hi)}") else "${format(lo)} – ${format(hi)}", dim = true, size = 11)
        Txt(data.last().label, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.End)
    }
}

@Composable
fun BarRow(label: String, value: Double, max: Double, right: String) {
    Column {
        Row { Txt(label, Modifier.weight(1f), size = 14); Txt(right, dim = true, size = 12) }
        Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(pal().field)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(if (max > 0) (value / max).toFloat().coerceIn(0f, 1f) else 0f).background(pal().chart))
        }
    }
}
