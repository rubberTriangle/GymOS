package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val PERIODS get() = listOf(30 to tx("1 mes", "1 month"), 90 to tx("3 meses", "3 months"), 182 to tx("6 meses", "6 months"), 365 to tx("1 año", "1 year"), 0 to tx("Todo", "All"))

/** Tarjeta de gráfica: título en color, etiqueta a la derecha y los valores extremos. */
@Composable
private fun GraphCard(
    title: String, tag: String, color: Color, data: List<Point>, bars: Boolean = false,
    soft: List<Double>? = null, onRemove: (() -> Unit)? = null, onClick: () -> Unit,
) {
    Box2(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(title, Modifier.weight(1f), bold = true, color = color)
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(pal().field).padding(horizontal = 10.dp, vertical = 6.dp)) { Txt(tag, bold = true, size = 12, color = color) }
            if (onRemove != null) IconBtn("✕", onClick = onRemove)
        }
        if (data.isEmpty()) { Empty(tx("Sin datos en este periodo.", "No data for this period.")); return@Box2 }
        val values = data.map { it.value } + soft.orEmpty()
        val low = values.min(); val high = values.max()
        val y0 = if (bars) minOf(0.0, low) else low
        val y1 = if (bars) maxOf(0.0, high) else high
        val span = (y1 - y0).takeIf { it > 0 } ?: 1.0
        Txt(num(y1), size = 11, color = color)
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val width = size.width; val height = size.height
            fun py(v: Double) = height - ((v - y0) / span).toFloat() * (height - 4f) - 2f
            if (bars) {
                val slot = width / data.size
                data.forEachIndexed { k, p ->
                    val a = py(p.value); val zero = py(0.0)
                    drawRect(color, Offset(k * slot + slot * 0.08f, minOf(a, zero)), Size(slot * 0.84f, kotlin.math.abs(zero - a).coerceAtLeast(2f)))
                }
            } else {
                fun px(k: Int, n: Int) = if (n == 1) width / 2 else k * (width - 12f) / (n - 1) + 6f
                soft?.let { raw -> for (k in 1..raw.lastIndex) drawLine(color.copy(alpha = 0.35f), Offset(px(k - 1, raw.size), py(raw[k - 1])), Offset(px(k, raw.size), py(raw[k])), 1.dp.toPx()) }
                for (k in 1..data.lastIndex) drawLine(color, Offset(px(k - 1, data.size), py(data[k - 1].value)), Offset(px(k, data.size), py(data[k].value)), 3.dp.toPx())
                if (data.size == 1) drawCircle(color, 4.dp.toPx(), Offset(width / 2, py(data[0].value)))
            }
        }
        Txt(num(y0), size = 11, color = color)
        Row {
            Txt(data.first().label, Modifier.weight(1f), size = 11, color = color)
            Txt(data.last().label, Modifier.weight(1f), size = 11, color = color, align = TextAlign.End)
        }
    }
}

/** Gráficas de la portada de Progreso. */
@Composable
fun ProgressCards() {
    val st = Repo.state
    var days by remember { mutableIntStateOf(90) }
    var choosing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    fun inPeriod(t: Double) = days == 0 || localDate(t) > today.minusDays(days.toLong())
    val format = DateTimeFormatter.ofPattern("d MMM", ES)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).clickable { choosing = true }.heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
            Txt((PERIODS.firstOrNull { it.first == days }?.second ?: "") + " ▾", bold = true, size = 17, color = pal().accentInk)
        }
        Box(Modifier.clickable { adding = true }.heightIn(min = 44.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Txt(tx("Añadir", "Add"), bold = true, size = 17, color = pal().accentInk)
        }
    }

    // Entrenamientos por semana, incluidas las semanas sin ninguno.
    val workouts = st.workouts.filter { inPeriod(it.start) }
    val perWeek = workouts.groupBy { weekStart(it.start) }.mapValues { it.value.size }
    val first = perWeek.keys.minOrNull()
    val weeks = if (first == null) emptyList() else (0..ChronoUnit.WEEKS.between(first, weekStart(today)).toInt()).map { first.plusWeeks(it.toLong()) }
    GraphCard(tx("Entrenamiento", "Training"), tx("Entrenos", "Workouts"), pal().chart, weeks.map { Point(it.format(format), (perWeek[it] ?: 0).toDouble()) }, bars = true) { Nav.go("progreso/general") }

    // Ejercicios elegidos o, si no hay, los dos últimos con peso.
    val recent = st.workouts.sortedByDescending { it.start }.flatMap { w -> w.exercises.map { it.exId } }.distinct()
        .filter { id -> st.map[id]?.let { it.measure == "reps" && sessions(st.workouts, it, st.settings.formula).any { s -> s.e1rm > 0 } } == true }.take(2)
    val chosen = st.settings.charts.ifEmpty { recent }
    chosen.forEach { id ->
        val ex = st.map[id]
        if (ex != null) key(id) {
            val data = sessions(st.workouts, ex, st.settings.formula).filter { it.e1rm > 0 && inPeriod(it.date) }
                .map { Point(date(it.date), toDisp(nrm(it.e1rm, 10, st.settings.formula))) }
            GraphCard(
                "${ex.name} · ${tv(ex.equipment)}", "10RM", pal().done, data,
                onRemove = if (id in st.settings.charts) ({ Repo.saveSettings { it.copy(charts = it.charts - id) } }) else null,
            ) { Nav.go("progreso/ejercicio") }
        }
    }

    val weights = st.body.filter { it.weight != null && inPeriod(it.date) }.sortedBy { it.date }
    val raw = weights.map { toDisp(it.weight!!) }
    // Media móvil de los últimos siete registros.
    val smooth = raw.indices.map { k -> raw.subList(maxOf(0, k - 6), k + 1).average() }
    GraphCard(tx("Peso corporal", "Body weight"), tx("Valor", "Value"), pal().record, weights.mapIndexed { k, b -> Point(date(b.date), smooth[k]) }, soft = raw) { Nav.go("progreso/cuerpo") }
    val byWeek = weights.groupBy { weekStart(it.date) }.toSortedMap().map { (week, list) -> week to list.map { toDisp(it.weight!!) }.average() }
    val change = byWeek.zipWithNext { a, b -> Point(b.first.format(format), b.second - a.second) }
    GraphCard(tx("Peso corporal", "Body weight"), tx("Cambio", "Change"), pal().chart, change, bars = true) { Nav.go("progreso/cuerpo") }

    if (choosing) Panel(tx("Periodo", "Period"), { choosing = false }) {
        PERIODS.forEach { (v, label) -> MenuItem(if (v == days) "✓ $label" else label) { days = v; choosing = false } }
    }
    if (adding) ExercisePicker(onClose = { adding = false }) { ex ->
        Repo.saveSettings { it.copy(charts = (chosen + ex.id).distinct()) }
        adding = false
    }
}
