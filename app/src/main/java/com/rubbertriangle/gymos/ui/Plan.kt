package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import kotlin.math.roundToInt

@Composable
private fun Pill(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(pal().field).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Txt(text, bold = true, size = 13)
    }
}

/** Plan de una rutina: días en pestañas y los ejercicios del día. */
@Composable
fun PlanEditor(initial: Routine, startDay: Int, onClose: () -> Unit) {
    var r by remember { mutableStateOf(initial) }
    var day by remember { mutableIntStateOf(startDay) }
    var pick by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    var item by remember { mutableStateOf<Int?>(null) }
    val st = Repo.state
    val i = day.coerceIn(0, r.days.lastIndex.coerceAtLeast(0))
    val d = r.days.getOrNull(i) ?: RoutineDay(tx("Día 1", "Day 1"))
    fun upDay(next: RoutineDay) { r = r.copy(days = if (r.days.isEmpty()) listOf(next) else r.days.mapIndexed { k, x -> if (k == i) next else x }) }
    fun upItem(k: Int, x: RoutineItem) = upDay(d.copy(items = d.items.mapIndexed { n, old -> if (n == k) x else old }))
    fun addDay() { r = r.copy(days = r.days + RoutineDay(tx("Día ${r.days.size + 1}", "Day ${r.days.size + 1}"))); day = r.days.lastIndex }
    fun close() { if (r == initial) onClose() else Confirm.ask(tx("¿Descartar los cambios?", "Discard changes?"), onClose) }

    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(pal().bg).safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(tx("Cancelar", "Cancel"), Modifier.clickable { close() }.padding(vertical = 8.dp), bold = true, color = pal().accentInk)
                Txt("${r.name}  ⚙", Modifier.weight(1f).clickable { plan = true }.padding(vertical = 8.dp), bold = true, color = pal().accentInk, align = TextAlign.End)
            }
            Chips(r.days.mapIndexed { n, x -> n to x.name.ifBlank { tx("Día ${n + 1}", "Day ${n + 1}") } }, i) { day = it; item = null }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Txt(d.name, Modifier.weight(1f, false), bold = true, size = 24)
                            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(pal().card).clickable { menu = true }.padding(horizontal = 14.dp, vertical = 8.dp)) { Txt("•••", bold = true, color = pal().accentInk) }
                        }
                        Txt(tx("Día ${i + 1} · ${d.items.size} ejercicios · ${d.items.sumOf { it.sets }} series · ~${estimatedMinutes(d.items, st.settings.rest)} min", "Day ${i + 1} · ${d.items.size} exercises · ${d.items.sumOf { it.sets }} sets · ~${estimatedMinutes(d.items, st.settings.rest)} min"), dim = true, size = 13)
                    }
                    val loadOf = mutableMapOf<String, Float>()
                    d.items.forEach { x ->
                        val ex = st.map[x.exId] ?: return@forEach
                        loadOf[ex.primary] = 1f
                        ex.secondary.forEach { m -> if (m !in loadOf) loadOf[m] = 0.4f }
                    }
                    BodyFigures(loadOf, Modifier.width(104.dp))
                }
                if (d.items.isEmpty()) Empty(tx("Este día aún no tiene ejercicios.", "This day has no exercises yet."))
                else Box2 {
                    d.items.forEachIndexed { k, x ->
                        val ex = st.map[x.exId]
                        val name = ex?.name ?: "—"
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Thumb(x.exId, name)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Column(Modifier.fillMaxWidth().clickable { item = k }) {
                                    Txt(name, bold = true)
                                    val linked = x.group != null && (d.items.getOrNull(k - 1)?.group == x.group || d.items.getOrNull(k + 1)?.group == x.group)
                                    Txt((ex?.let { tv(it.equipment) } ?: "") + if (linked) tx(" · superserie", " · superset") else "", dim = true, size = 13)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill(tx("${x.sets} series", "${x.sets} sets"), Modifier.weight(1f)) { item = k }
                                    Pill(if (x.min == x.max) "${num(x.min)} reps" else "${num(x.min)}–${num(x.max)} reps", Modifier.weight(1f)) { item = k }
                                }
                            }
                        }
                    }
                }
                Btn(tx("+ Ejercicio", "+ Exercise"), Modifier.fillMaxWidth()) { pick = true }
            }
            Btn(tx("Guardar rutina", "Save routine"), Modifier.fillMaxWidth().height(56.dp), primary = true, enabled = r.name.isNotBlank()) { Repo.saveRoutine(r); onClose() }
        }
    }

    if (plan) Panel(tx("Rutina", "Routine"), { plan = false }) {
        Input(r.name, { r = r.copy(name = it) }, label = tx("Nombre", "Name"))
        Input(r.goal, { r = r.copy(goal = it) }, label = tx("Objetivo", "Goal"))
        Txt(tx("Días de entreno (el resto son descanso)", "Training days (the rest are rest days)"), dim = true, size = 11)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dayLetters().forEachIndexed { n, label -> Btn(label, Modifier.weight(1f), primary = n in r.weekdays) { r = r.copy(weekdays = if (n in r.weekdays) r.weekdays - n else r.weekdays + n) } }
        }
        NumField(r.mesoWeeks.toDouble(), { if (it != null) r = r.copy(mesoWeeks = it.roundToInt()) }, label = tx("Semanas del mesociclo", "Mesocycle weeks"), min = 2.0, max = 16.0)
        Toggle(tx("Última semana de descarga", "Deload on last week"), r.deload) { r = r.copy(deload = it) }
    }
    if (menu) Panel(d.name, { menu = false }) {
        Input(d.name, { upDay(d.copy(name = it)) }, label = tx("Nombre del día", "Day name"))
        if (d.items.size > 1) MenuItem(tx("Reordenar ejercicios", "Reorder exercises")) { menu = false; sorting = true }
        MenuItem(tx("+ Día", "+ Day")) { menu = false; addDay() }
        if (r.days.size > 1) MenuItem(tx("Quitar día", "Remove day"), danger = true) {
            menu = false
            Confirm.ask(tx("¿Eliminar este día?", "Delete this day?")) { r = r.copy(days = r.days.filterIndexed { n, _ -> n != i }); day = 0 }
        }
    }
    if (sorting) Panel(tx("Orden de ejercicios", "Exercise order"), { sorting = false }) {
        DragList(d.items.mapIndexed { n, x -> "$n:${x.exId}" to x }, { it.first }, { from, to -> upDay(d.copy(items = reorder(d.items, from, to, { it.group }) { x, g -> x.copy(group = g) })) }) { (_, x) ->
            val name = st.map[x.exId]?.name ?: "—"
            Thumb(x.exId, name)
            Txt(name, Modifier.weight(1f), bold = true)
        }
    }
    val k = item
    val it = k?.let { n -> d.items.getOrNull(n) }
    if (k != null && it != null) Panel(st.map[it.exId]?.name ?: "—", { item = null }) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumField(it.sets.toDouble(), { v -> if (v != null) upItem(k, it.copy(sets = v.roundToInt())) }, Modifier.weight(1f), label = tx("Series", "Sets"), min = 1.0, max = 20.0)
            NumField(it.min, { v -> if (v != null) upItem(k, it.copy(min = v)) }, Modifier.weight(1f), label = tx("Reps mín.", "Min reps"), min = 1.0)
            NumField(it.max, { v -> if (v != null) upItem(k, it.copy(max = v)) }, Modifier.weight(1f), label = tx("Reps máx.", "Max reps"), min = 1.0)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumField(it.weight?.let { x -> toDisp(x) }, { v -> upItem(k, it.copy(weight = v?.let { x -> toKg(x) })) }, Modifier.weight(1f), label = tx("Peso (${st.settings.unit})", "Weight (${st.settings.unit})"))
            NumField(it.rir, { v -> upItem(k, it.copy(rir = v)) }, Modifier.weight(1f), label = "RIR", max = 10.0)
            NumField(it.rest, { v -> upItem(k, it.copy(rest = v)) }, Modifier.weight(1f), label = tx("Descanso s", "Rest s"))
        }
        Drop(it.method, METHODS.toList(), label = tx("Progresión", "Progression")) { v -> upItem(k, it.copy(method = v)) }
        if (it.method == "percent") NumField(it.pct ?: 75.0, { v -> upItem(k, it.copy(pct = v)) }, label = tx("% del 1RM estimado", "% of estimated 1RM"), min = 30.0, max = 100.0)
        if (k < d.items.lastIndex) Toggle(tx("Superserie con el siguiente", "Superset with next"), it.group != null && d.items[k + 1].group == it.group) { on ->
            val g = it.group ?: uid()
            upDay(d.copy(items = d.items.mapIndexed { n, x -> if (n == k) x.copy(group = if (on) g else x.group) else if (n == k + 1) x.copy(group = if (on) g else null) else x }))
        }
        MenuItem(tx("Quitar ejercicio", "Remove exercise"), danger = true) { upDay(d.copy(items = d.items.filterIndexed { n, _ -> n != k })); item = null }
    }
    if (pick) ExercisePicker(onClose = { pick = false }) { ex ->
        upDay(d.copy(items = d.items + RoutineItem(ex.id, rir = 2.0, rest = ex.rest ?: st.settings.rest)))
        pick = false
    }
}
