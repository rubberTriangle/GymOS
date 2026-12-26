package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import kotlin.math.abs

fun isValue(ex: Exercise, s: SetEntry) = when (ex.measure) { "reps" -> s.reps; "time" -> s.seconds; else -> s.meters }
fun withValue(ex: Exercise, s: SetEntry, v: Double?) = when (ex.measure) { "reps" -> s.copy(reps = v); "time" -> s.copy(seconds = v); else -> s.copy(meters = v) }

/** Quedan series efectivas por hacer (el calentamiento no cuenta si hay series normales). */
fun pending(e: WorkoutExercise): Boolean {
    val main = e.sets.filter { it.type != "warmup" }
    return (main.ifEmpty { e.sets }).any { !it.done }
}

/** Tira de miniaturas: un toque cambia de ejercicio. */
@Composable
fun ExerciseStrip(w: Workout, selected: String?, onSelect: (String) -> Unit, onAdd: () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        w.exercises.forEach { e ->
            val color = if (e.id == selected) pal().accent else if (!pending(e) && e.sets.isNotEmpty()) pal().done else Color.Transparent
            Box(Modifier.border(2.dp, color, RoundedCornerShape(14.dp)).clickable { onSelect(e.id) }.padding(4.dp)) {
                Thumb(e.exId, Repo.state.map[e.exId]?.name ?: "?")
            }
        }
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(pal().card).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
            Txt("+", bold = true, size = 24, color = pal().accentInk)
        }
    }
}

private val NUMBER = 40.dp
private val RIR = 42.dp
private val RM = 56.dp
private val CHECK = 52.dp

@Composable
private fun Head(weight: String, value: String, rm: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Txt("#", Modifier.width(NUMBER), dim = true, size = 12, align = TextAlign.Center)
        Txt(weight.uppercase(), Modifier.weight(1f), dim = true, size = 12, align = TextAlign.Center)
        Txt(value.uppercase(), Modifier.weight(1f), dim = true, size = 12, align = TextAlign.Center)
        Txt("RIR", Modifier.width(RIR), dim = true, size = 12, align = TextAlign.Center)
        if (rm) Txt("10RM", Modifier.width(RM), dim = true, size = 12, align = TextAlign.Center)
        Spacer(Modifier.width(CHECK))
    }
}

/** Un ejercicio de la sesión en curso: series, objetivo y la sesión anterior. */
@Composable
fun LiveExercise(
    w: Workout, e: WorkoutExercise, ex: Exercise,
    onSet: (String, (SetEntry) -> SetEntry) -> Unit, onAddSet: () -> Unit, onExercise: (WorkoutExercise) -> Unit,
    onComplete: (SetEntry, SetEntry?) -> Unit, onDetails: (String) -> Unit, onMenu: () -> Unit, onInfo: (String) -> Unit,
) {
    val st = Repo.state
    var warmups by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    val history = st.workouts.filter { it.id != w.id && it.start < w.start }
    val last = sessions(history, ex, st.settings.formula).lastOrNull()
    val prevAll = lastSets(st.workouts, ex.id)
    val advice = e.target?.let { advise(history, ex, st.settings.formula, it) }
    val rmShown = ex.measure == "reps"
    val weightHead = when (ex.mode) { "bodyweight" -> tx("Lastre", "Added"); "assisted" -> tx("Ayuda", "Assist"); "perHand" -> tx("${st.settings.unit}/manc.", "${st.settings.unit}/db"); else -> st.settings.unit }
    val valueHead = when (ex.measure) { "reps" -> if (ex.unilateral) tx("Reps/lado", "Reps/side") else "Reps"; "time" -> tx("Seg", "Sec"); else -> tx("Metros", "Meters") }
    fun tenRm(s: SetEntry, bw: Double?): String {
        val reps = s.reps ?: return "–"
        val one = e1rm(load(ex, s, bw), reps, st.settings.formula)
        return if (one > 0) num(toDisp(nrm(one, 10, st.settings.formula))) else "–"
    }
    val warm = e.sets.filter { it.type == "warmup" }
    val main = e.sets.filter { it.type != "warmup" }
    val shown = (if (warmups || main.isEmpty()) warm else emptyList()) + main
    val current = shown.firstOrNull { !it.done }?.id
    val size = w.exercises.count { it.group != null && it.group == e.group }

    if (size > 1) Txt(if (size == 2) tx("Superserie (biserie)", "Superset") else if (size == 3) tx("Triserie", "Tri-set") else tx("Circuito", "Circuit"), bold = true, size = 12, color = pal().accentInk)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Txt(ex.name, Modifier.weight(1f, false).clickable { onInfo("info") }, bold = true, size = 22, color = pal().accentInk)
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(pal().card).clickable(onClick = onMenu).padding(horizontal = 14.dp, vertical = 8.dp)) { Txt("•••", bold = true, color = pal().accentInk) }
    }
    val range = e.target?.let { " · ${num(it.min)}–${num(it.max)} reps" } ?: ""
    val rest = st.settings.exRest[ex.id] ?: e.target?.rest ?: ex.rest ?: st.settings.rest
    Txt("${tv(ex.equipment)}$range · ⏱ ${clock(rest)}", dim = true, size = 13)
    st.settings.exNotes[ex.id]?.takeIf { it.isNotBlank() }?.let { Txt("📌 $it", size = 13, dim = true) }
    e.notes?.takeIf { it.isNotBlank() }?.let { Txt("✎ $it", size = 13, dim = true) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (warm.isEmpty()) Btn(tx("+ Calentamiento", "+ Warm-up")) { onExercise(e.copy(sets = listOf(SetEntry(type = "warmup")) + e.sets)); warmups = true }
        else Btn(tx("${warm.size} de calentamiento", "${warm.size} warm-up") + if (warmups) " ▴" else " ▾") { warmups = !warmups }
    }

    Head(weightHead, valueHead, rmShown)
    var n = 0
    shown.forEach { s ->
        key(s.id) {
            val isWarm = s.type == "warmup"
            if (!isWarm) n++
            val prev = prevAll.filter { (it.type == "warmup") == isWarm }.getOrNull((if (isWarm) warm else main).indexOfFirst { it.id == s.id })
            val badge = when (s.type) { "warmup" -> "C"; "failure" -> "F"; "drop" -> "D"; "restpause" -> "RP"; "myo" -> "M"; "descending" -> "DS"; else -> "$n" }
            val on = s.id == current
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(NUMBER, 46.dp).clip(RoundedCornerShape(12.dp)).background(if (on) pal().field else Color.Transparent).clickable { onDetails(s.id) }, contentAlignment = Alignment.Center) {
                    Txt(badge, bold = on, dim = !on && !s.done, size = 16)
                }
                // Solo la serie actual lleva casillas rellenas; las demás se editan igual.
                NumField(s.weight?.let { toDisp(it) }, { v -> onSet(s.id) { it.copy(weight = v?.let { x -> toKg(x) }) } }, Modifier.weight(1f), placeholder = if (on) prev?.weight?.let { num(toDisp(it)) } ?: "–" else "–", center = true, plain = !on)
                NumField(isValue(ex, s), { v -> onSet(s.id) { withValue(ex, it, v) } }, Modifier.weight(1f), placeholder = if (on) prev?.let { isValue(ex, it) }?.let { num(it) } ?: "–" else "–", center = true, plain = !on)
                NumField(s.rir, { v -> onSet(s.id) { it.copy(rir = v) } }, Modifier.width(RIR), placeholder = if (on) e.target?.rir?.let { num(it) } ?: "–" else "–", center = true, max = 10.0, plain = !on)
                if (rmShown) Txt(tenRm(s, w.bodyweight), Modifier.width(RM), bold = on, dim = !on && !s.done, size = 14, align = TextAlign.Center)
                Box(
                    Modifier.size(CHECK, 46.dp).clip(RoundedCornerShape(14.dp)).background(if (on) pal().done else if (s.done) pal().done.copy(alpha = 0.2f) else Color.Transparent).clickable { onComplete(s, prev) },
                    contentAlignment = Alignment.Center,
                ) { Txt("✓", bold = true, size = 22, color = if (on) Color.White else if (s.done) pal().done else pal().line) }
            }
            val oldWeight = prev?.weight
            if (oldWeight != null && s.weight != null && abs(s.weight - oldWeight) > oldWeight * 0.3)
                Txt(tx("¿Seguro del peso? Difiere mucho de la sesión anterior.", "Is that weight right? It differs a lot from last session."), size = 11, color = pal().danger)

            if (on) {
                // Objetivo de la serie: un toque lo copia.
                val weight = if (isWarm) prev?.weight else advice?.weight ?: prev?.weight ?: e.target?.weight
                val value = (if (isWarm || !rmShown) null else advice?.reps) ?: prev?.let { isValue(ex, it) } ?: e.target?.min?.takeIf { rmShown }
                if (weight != null || value != null) Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(pal().accent.copy(alpha = 0.18f))
                        .clickable { onSet(s.id) { withValue(ex, it.copy(weight = weight ?: it.weight), value ?: isValue(ex, it)) } }.heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Txt("◎", Modifier.width(NUMBER), bold = true, size = 20, color = pal().accentInk, align = TextAlign.Center)
                    Txt(weight?.let { num(toDisp(it)) } ?: "–", Modifier.weight(1f), bold = true, color = pal().accentInk, align = TextAlign.Center)
                    Txt(value?.let { num(it) } ?: "–", Modifier.weight(1f), bold = true, color = pal().accentInk, align = TextAlign.Center)
                    Txt(e.target?.rir?.let { num(it) } ?: "–", Modifier.width(RIR), bold = true, color = pal().accentInk, align = TextAlign.Center)
                    if (rmShown) Txt(tenRm(SetEntry(weight = weight, reps = value), w.bodyweight), Modifier.width(RM), bold = true, size = 14, color = pal().accentInk, align = TextAlign.Center)
                    Spacer(Modifier.width(CHECK))
                }
            }
        }
    }
    if (ex.measure == "time") Stopwatch(tx("Temporizador", "Timer"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn(tx("+ Serie", "+ Set"), Modifier.weight(1f)) { onAddSet() }
        Btn(tx("− Serie", "− Set"), Modifier.weight(1f), enabled = e.sets.any { !it.done }) {
            val drop = e.sets.lastOrNull { !it.done }
            if (drop != null) onExercise(e.copy(sets = e.sets.filter { it.id != drop.id }))
        }
    }

    if (last != null) Box2(onClick = { onInfo("historial") }) {
        Txt("${date(last.date)} · ${last.workout.name}", dim = true, size = 12)
        Row { listOf("#", weightHead.uppercase(), valueHead.uppercase()).plus(if (rmShown) listOf("10RM") else emptyList()).forEach { Txt(it, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.Center) } }
        var k = 0
        last.sets.forEach { s ->
            Row {
                listOf("${++k}", s.weight?.let { num(toDisp(it)) } ?: "–", isValue(ex, s)?.let { num(it) } ?: "–").plus(if (rmShown) listOf(tenRm(s, last.workout.bodyweight)) else emptyList())
                    .forEach { Txt(it, Modifier.weight(1f), size = 13, align = TextAlign.Center) }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn(tx("Récords y RM", "Records and RM"), Modifier.weight(1f)) { onInfo("records") }
        Btn(tx("Ayuda", "Help"), Modifier.weight(1f)) { help = true }
    }
    if (help) Panel(tx("Ayuda", "Help"), { help = false }) {
        advice?.let { Txt(tx("Por qué este objetivo: ${it.why}", "Why this target: ${it.why}")) }
        Txt(tx("◎ es el objetivo de la serie: tócalo para copiarlo. ✓ la registra y arranca el descanso.", "◎ is the target for the set: tap it to copy it. ✓ logs the set and starts the rest timer."), size = 14)
        Txt(tx("10RM es el peso estimado que podrías mover 10 veces. Toca el número de serie para cambiar su tipo, RPE, tempo, o borrarla.", "10RM is the estimated weight you could lift 10 times. Tap the set number to change its type, RPE, tempo, or delete it."), size = 14)
    }
}
