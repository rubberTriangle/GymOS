package com.rubbertriangle.gymos.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import com.rubbertriangle.gymos.rest.RestAlarm
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil

private fun bodyweight() = Repo.state.body.lastOrNull { it.weight != null }?.weight

private fun begin(w: () -> Workout) {
    val run = { Repo.setActive(w()); Nav.tab("entrenar") }
    if (Repo.state.active != null) Confirm.ask(tx("Ya hay un entrenamiento en curso. ¿Descartarlo y empezar otro?", "A workout is already in progress. Discard it and start another?"), run) else run()
}
fun startEmpty() = begin { Workout(uid(), tx("Entrenamiento libre", "Empty workout"), System.currentTimeMillis().toDouble(), bodyweight = bodyweight()) }
fun startRoutine(r: Routine, day: Int) = begin { fromRoutine(r, day, Repo.state.workouts, Repo.state.map, Repo.state.settings.formula, bodyweight()) }
fun repeatWorkout(w: Workout) = begin { repeatOf(w, bodyweight()) }

private fun finish(w: Workout) {
    val exercises = w.exercises.map { e -> e.copy(sets = e.sets.filter { it.done }) }.filter { it.sets.isNotEmpty() }
    if (exercises.isEmpty()) return Confirm.ask(tx("No hay ninguna serie completada. ¿Descartar el entrenamiento?", "No sets completed. Discard the workout?")) { Repo.discardActive() }
    val pending = w.exercises.sumOf { e -> e.sets.count { !it.done } }
    Confirm.ask(if (pending > 0) tx("Quedan $pending series sin marcar y no se guardarán. ¿Finalizar?", "$pending unchecked sets will not be saved. Finish?") else tx("¿Finalizar y guardar el entrenamiento?", "Finish and save the workout?")) {
        Repo.saveWorkout(w.copy(exercises = exercises, end = System.currentTimeMillis().toDouble(), restEndsAt = null, restPaused = null))
        Repo.discardActive()
        Nav.go("workout/${w.id}")
    }
}

@Composable
fun rememberNow(period: Long = 500): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(period) { while (true) { now = System.currentTimeMillis(); delay(period) } }
    return now
}

/** Barra del temporizador de descanso, visible en toda la app. */
@Composable
fun RestBar(w: Workout) {
    val now = rememberNow(250)
    val left = w.restPaused ?: w.restEndsAt?.let { (it - now) / 1000 } ?: 0.0
    if (left <= 0) return
    val total = w.restFor?.toDoubleOrNull() ?: Repo.state.settings.rest
    fun add(s: Double) = Repo.setActive(if (w.restPaused != null) w.copy(restPaused = w.restPaused + s) else w.copy(restEndsAt = w.restEndsAt!! + s * 1000))
    Column(Modifier.fillMaxWidth().background(pal().card).padding(10.dp)) {
        LinearProgressIndicator(progress = { (left / total).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = pal().accent, trackColor = pal().field)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Txt(clock(ceil(left)), Modifier.weight(1f), bold = true, size = 28)
            Btn("+15") { add(15.0) }
            Btn("+30") { add(30.0) }
            Btn("↺") { Repo.setActive(if (w.restPaused != null) w.copy(restPaused = total) else w.copy(restEndsAt = System.currentTimeMillis() + total * 1000)) }
            Btn(if (w.restPaused != null) "▶" else "❚❚") {
                Repo.setActive(if (w.restPaused != null) w.copy(restPaused = null, restEndsAt = System.currentTimeMillis() + w.restPaused * 1000) else w.copy(restPaused = left))
            }
            Btn(tx("Saltar", "Skip"), primary = true) { Repo.setActive(w.copy(restEndsAt = null, restPaused = null)) }
        }
    }
}

@Composable
fun Stopwatch(label: String, countdown: Boolean = false) {
    val context = LocalContext.current
    val now = rememberNow(200)
    var from by remember { mutableStateOf<Long?>(null) }
    var acc by remember { mutableDoubleStateOf(0.0) }
    var target by remember { mutableDoubleStateOf(30.0) }
    val elapsed = acc + (from?.let { maxOf(0L, now - it) / 1000.0 } ?: 0.0)
    if (countdown && from != null && elapsed >= target) SideEffect {
        from = null; acc = 0.0
        val s = Repo.state.settings
        RestAlarm.alert(context, s.sound, s.vibrate, s.notify)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(label, Modifier.weight(1f), dim = true, size = 13)
        if (countdown) NumField(target, { if (it != null && it > 0) target = it }, Modifier.width(72.dp), center = true)
        Txt(clock(if (countdown) ceil(target - elapsed) else elapsed), bold = true, size = 20)
        Btn(if (from != null) tx("Parar", "Stop") else tx("Iniciar", "Start")) { if (from != null) { acc = elapsed; from = null } else from = System.currentTimeMillis() }
        Btn("↺") { from = null; acc = 0.0 }
    }
}

@Composable
fun PlatesView(initial: Double?) {
    val s = Repo.state.settings
    var target by remember { mutableDoubleStateOf(initial ?: 60.0) }
    var bar by remember { mutableDoubleStateOf(s.bar) }
    val r = platesFor(target, bar, s.plates)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(toDisp(target), { if (it != null) target = toKg(it) }, Modifier.weight(1f), label = tx("Peso total (${s.unit})", "Total weight (${s.unit})"))
        NumField(toDisp(bar), { if (it != null) bar = toKg(it) }, Modifier.weight(1f), label = tx("Barra (${s.unit})", "Bar (${s.unit})"))
    }
    Txt(if (r.side.isEmpty()) tx("Solo la barra", "Just the bar") else r.side.joinToString(" + ") { num(toDisp(it), 2) }, bold = true, size = 24)
    Txt(tx("a cada lado", "per side") + if (r.exact) "" else tx(" — no es exacto: queda en ${wt(r.total)}", " — not exact: it comes to ${wt(r.total)}"), dim = r.exact, color = if (r.exact) null else Color(0xFFEF4444))
}

/** Editor de entrenamiento: en vivo y para corregir sesiones pasadas. */
@Composable
fun Editor(w: Workout, live: Boolean, onChange: (Workout) -> Unit) {
    val st = Repo.state
    var picker by remember { mutableStateOf<Int?>(null) } // -1 = añadir
    var option by remember { mutableStateOf<Pair<String, String>?>(null) }
    var plates by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) } // ejercicio de la sesión y pestaña
    var sorting by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<String?>(null) } // null = el que toca
    var collapsed by remember { mutableStateOf(setOf<String>()) }
    val history = st.workouts.filter { it.id != w.id && it.start < w.start }

    fun upEx(i: Int, e: WorkoutExercise) = onChange(w.copy(exercises = w.exercises.mapIndexed { k, x -> if (k == i) e else x }))
    fun upSet(i: Int, id: String, change: (SetEntry) -> SetEntry) = upEx(i, w.exercises[i].copy(sets = w.exercises[i].sets.map { if (it.id == id) change(it) else it }))
    fun sort(from: Int, to: Int) = onChange(w.copy(exercises = reorder(w.exercises, from, to, { it.group }) { e, g -> e.copy(group = g) }))
    fun addSet(i: Int) {
        val e = w.exercises[i]
        val l = e.sets.lastOrNull()
        val fresh = if (l == null) SetEntry() else SetEntry(type = if (l.type == "warmup") "normal" else l.type, weight = l.weight, reps = l.reps, seconds = l.seconds, meters = l.meters)
        upEx(i, e.copy(sets = e.sets + fresh))
    }
    fun complete(i: Int, s: SetEntry, prev: SetEntry?) {
        if (s.done) return upSet(i, s.id) { it.copy(done = false) }
        val e = w.exercises[i]
        val ex = st.map[e.exId] ?: return
        val filled = s.copy(weight = s.weight ?: prev?.weight, reps = s.reps ?: prev?.reps, seconds = s.seconds ?: prev?.seconds, meters = s.meters ?: prev?.meters)
        val value = isValue(ex, filled)
        if (value == null || value <= 0) return Confirm.ask(tx("Falta indicar las repeticiones, el tiempo o la distancia de esta serie.", "Enter the reps, time or distance for this set.")) {}
        val rest = s.rest ?: if (s.type == "warmup") st.settings.warmupRest else st.settings.exRest[ex.id] ?: e.target?.rest ?: ex.rest ?: st.settings.rest
        val sets = e.sets.map { if (it.id == s.id) filled.copy(done = true, rest = rest) else it }
        var next = w.copy(exercises = w.exercises.mapIndexed { k, x -> if (k == i) x.copy(sets = sets) else x })
        // En una superserie o circuito, el descanso empieza tras el último ejercicio.
        val notLast = e.group != null && w.exercises.getOrNull(i + 1)?.group == e.group
        if (live && !notLast) next = next.copy(restEndsAt = System.currentTimeMillis() + rest * 1000, restPaused = null, restFor = rest.toString())
        onChange(next)
        // En superseries se alterna de ejercicio; al acabar uno se pasa al siguiente pendiente.
        if (live) {
            val done = next.exercises[i]
            val group = if (e.group == null) emptyList() else next.exercises.filter { it.group == e.group }
            chosen = when {
                notLast -> next.exercises[i + 1].id
                group.any { pending(it) } -> group.first { pending(it) }.id
                pending(done) -> done.id
                else -> null
            }
        }
    }

    val shown = w.exercises.firstOrNull { it.id == chosen } ?: w.exercises.firstOrNull { pending(it) } ?: w.exercises.lastOrNull()
    if (live) {
        ExerciseStrip(w, shown?.id, { chosen = it }) { picker = -1 }
        val i = w.exercises.indexOfFirst { it.id == shown?.id }
        val ex = shown?.let { st.map[it.exId] }
        if (shown != null && ex != null) key(shown.id) {
            LiveExercise(
                w, shown, ex,
                onSet = { id, change -> upSet(i, id, change) }, onAddSet = { addSet(i) }, onExercise = { upEx(i, it) },
                onComplete = { s, prev -> chosen = shown.id; complete(i, s, prev) }, onDetails = { option = shown.id to it },
                onMenu = { menu = shown.id }, onInfo = { info = shown.id to it },
            )
        } else if (shown != null) Box2 { Txt(tx("Ejercicio no disponible.", "Exercise not available.")); Btn(tx("Quitar", "Remove")) { onChange(w.copy(exercises = w.exercises - shown)) } }
        else Empty(tx("Añade un ejercicio con +.", "Add an exercise with +."))
    } else w.exercises.forEachIndexed { i, e ->
        key(e.id) {
            val ex = st.map[e.exId]
            if (ex == null) {
                Box2 { Txt(tx("Ejercicio no disponible.", "Exercise not available.")); Btn(tx("Quitar", "Remove")) { onChange(w.copy(exercises = w.exercises - e)) } }
            } else {
                val prevAll = if (live) lastSets(st.workouts, ex.id) else emptyList()
                val size = w.exercises.count { it.group != null && it.group == e.group }
                val advice = if (live && e.target != null) advise(history, ex, st.settings.formula, e.target) else null
                val weightHead = when (ex.mode) { "bodyweight" -> tx("Lastre", "Added"); "assisted" -> tx("Ayuda", "Assist"); "perHand" -> tx("${st.settings.unit}/manc.", "${st.settings.unit}/db"); else -> st.settings.unit }
                val valueHead = when (ex.measure) { "reps" -> if (ex.unilateral) tx("Reps/lado", "Reps/side") else "Reps"; "time" -> tx("Seg", "Sec"); else -> tx("Metros", "Meters") }
                val done = e.sets.count { it.done }
                val closed = e.id in collapsed
                val rest = st.settings.exRest[ex.id] ?: e.target?.rest ?: ex.rest ?: st.settings.rest

                Box2 {
                    if (size > 1) Txt(if (size == 2) tx("Superserie (biserie)", "Superset") else if (size == 3) tx("Triserie", "Tri-set") else tx("Circuito", "Circuit"), bold = true, size = 12, color = pal().accentInk)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.clickable { info = e.id to "info" }) { Thumb(ex.id, ex.name) }
                        Column(Modifier.weight(1f).clickable { collapsed = if (closed) collapsed - e.id else collapsed + e.id }) {
                            Txt(ex.name, bold = true, size = 17)
                            Txt("${tv(ex.primary)} · $done/${e.sets.size} ${tx("series", "sets")} ${if (closed) "▾" else "▴"}", dim = true, size = 12)
                        }
                        IconBtn("⋮") { menu = e.id }
                    }
                    if (!closed) {
                        val t = e.target
                        val plan = listOfNotNull(
                            t?.let { "${it.sets} × ${num(it.min)}–${num(it.max)}" },
                            t?.rir?.let { tx("RIR objetivo ${num(it)}", "target RIR ${num(it)}") },
                            "⏱ ${clock(rest)}",
                        ).joinToString(" · ")
                        Txt(plan, dim = true, size = 12)
                        advice?.let { a ->
                            Txt(tx("Sugerencia: ${a.weight?.let { wt(it) } ?: ""}${a.reps?.let { " × ${num(it)}" } ?: ""} — ${a.why}", "Suggestion: ${a.weight?.let { wt(it) } ?: ""}${a.reps?.let { " × ${num(it)}" } ?: ""} — ${a.why}"), size = 12, color = pal().accentInk)
                        }
                        st.settings.exNotes[ex.id]?.takeIf { it.isNotBlank() }?.let { Txt("📌 $it", size = 12, dim = true) }
                        e.notes?.takeIf { it.isNotBlank() }?.let { Txt("✎ $it", size = 12, dim = true) }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Txt(tx("Serie", "Set"), Modifier.width(34.dp), dim = true, size = 11, align = TextAlign.Center)
                            Txt(weightHead, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.Center)
                            Txt(valueHead, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.Center)
                            Txt("RIR", Modifier.width(40.dp), dim = true, size = 11, align = TextAlign.Center)
                            Txt("✓", Modifier.width(46.dp), dim = true, size = 11, align = TextAlign.Center)
                        }
                        var n = 0
                        e.sets.forEach { s ->
                            key(s.id) {
                                val warm = s.type == "warmup"
                                if (!warm) n++
                                val prev = prevAll.filter { (it.type == "warmup") == warm }.getOrNull(e.sets.filter { (it.type == "warmup") == warm }.indexOfFirst { it.id == s.id })
                                val badge = when (s.type) { "warmup" -> "C"; "failure" -> "F"; "drop" -> "D"; "restpause" -> "RP"; "myo" -> "M"; "descending" -> "DS"; else -> "$n" }
                                val oldWeight = prev?.weight
                                val suspicious = oldWeight != null && s.weight != null && abs(s.weight - oldWeight) > oldWeight * 0.3
                                Row(
                                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (s.done) pal().done.copy(alpha = 0.22f) else Color.Transparent),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Cell(badge, Modifier.width(34.dp), strong = true) { option = e.id to s.id }
                                    NumField(s.weight?.let { toDisp(it) }, { v -> upSet(i, s.id) { it.copy(weight = v?.let { x -> toKg(x) }) } }, Modifier.weight(1f), placeholder = prev?.weight?.let { num(toDisp(it)) } ?: "–", center = true)
                                    NumField(isValue(ex, s), { v -> upSet(i, s.id) { withValue(ex, it, v) } }, Modifier.weight(1f), placeholder = prev?.let { isValue(ex, it) }?.let { num(it) } ?: "–", center = true)
                                    NumField(s.rir, { v -> upSet(i, s.id) { it.copy(rir = v) } }, Modifier.width(40.dp), placeholder = t?.rir?.let { num(it) } ?: "–", center = true, max = 10.0)
                                    Box(
                                        Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(if (s.done) pal().done else pal().field).clickable { complete(i, s, prev) },
                                        contentAlignment = Alignment.Center,
                                    ) { Txt("✓", bold = true, size = 20, color = if (s.done) Color.White else pal().dim) }
                                }
                                if (suspicious) Txt(tx("¿Seguro del peso? Difiere mucho de la sesión anterior.", "Is that weight right? It differs a lot from last session."), size = 11, color = pal().danger)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Btn(tx("+ Serie", "+ Set"), Modifier.weight(1f)) { addSet(i) }
                            Btn(tx("− Serie", "− Set"), Modifier.weight(1f), enabled = e.sets.any { !it.done }) {
                                val last = e.sets.lastOrNull { !it.done }
                                if (last != null) upEx(i, e.copy(sets = e.sets.filter { it.id != last.id }))
                            }
                            Btn(tx("Historial", "History"), Modifier.weight(1f)) { info = e.id to "historial" }
                            Btn(tx("Récords", "Records"), Modifier.weight(1f)) { info = e.id to "records" }
                        }
                    }
                }
            }
        }
    }
    if (!live) Btn(tx("+ Añadir ejercicio", "+ Add exercise"), Modifier.fillMaxWidth().height(56.dp)) { picker = -1 }

    menu?.let { id ->
        val i = w.exercises.indexOfFirst { it.id == id }
        val e = w.exercises.getOrNull(i)
        val ex = e?.let { st.map[it.exId] }
        if (e != null && ex != null) Panel(ex.name, { menu = null }) {
            fun then(action: () -> Unit) { menu = null; action() }
            MenuItem(tx("Técnica e información", "Technique and info")) { then { info = e.id to "info" } }
            MenuItem(tx("Historial y evolución", "History and trend")) { then { info = e.id to "historial" } }
            MenuItem(tx("Récords y RM", "Records and RM")) { then { info = e.id to "records" } }
            MenuItem(tx("Notas", "Notes")) { then { info = e.id to "notas" } }
            MenuItem(tx("Alternativas", "Alternatives")) { then { info = e.id to "alternativas" } }
            MenuItem(tx("Cambiar ejercicio", "Swap exercise")) { then { picker = i } }
            MenuItem(tx("Añadir calentamiento", "Add warm-up set")) { then { upEx(i, e.copy(sets = listOf(SetEntry(type = "warmup")) + e.sets)) } }
            if (ex.equipment == "Barra olímpica") MenuItem(tx("Calculadora de discos", "Plate calculator")) { then { plates = e.id } }
            NumField(st.settings.exRest[ex.id], { v -> Repo.saveSettings { it.copy(exRest = if (v == null) it.exRest - ex.id else it.exRest + (ex.id to v)) } }, label = tx("Descanso de este ejercicio (s)", "Rest for this exercise (s)"), placeholder = tx("Automático", "Automatic"))
            if (i > 0) MenuItem(tx("Subir", "Move up")) { then { sort(i, i - 1) } }
            if (i < w.exercises.lastIndex) MenuItem(tx("Bajar", "Move down")) { then { sort(i, i + 1) } }
            if (w.exercises.size > 1) MenuItem(tx("Reordenar arrastrando", "Reorder by dragging")) { then { sorting = true } }
            if (i < w.exercises.lastIndex) MenuItem(if (e.group != null && w.exercises[i + 1].group == e.group) tx("Separar superserie", "Unlink superset") else tx("Unir con el siguiente (superserie)", "Superset with next")) { then { onChange(w.copy(exercises = toggleLink(w.exercises, i))) } }
            MenuItem(tx("Quitar ejercicio", "Remove exercise"), danger = true) { then { Confirm.ask(tx("¿Quitar ${ex.name}?", "Remove ${ex.name}?")) { onChange(w.copy(exercises = w.exercises.filter { it.id != e.id })) } } }
        }
    }
    info?.let { (id, tab) ->
        val i = w.exercises.indexOfFirst { it.id == id }
        val e = w.exercises.getOrNull(i)
        val ex = e?.let { st.map[it.exId] }
        if (e != null && ex != null) ExerciseDetail(
            ex, tab, onClose = { info = null },
            onAlternative = { alt ->
                val fresh = if (live) newExercise(st.workouts, alt, st.settings.formula) else WorkoutExercise(exId = alt.id, sets = listOf(SetEntry()))
                Confirm.ask(tx("¿Cambiar ${ex.name} por ${alt.name}?", "Swap ${ex.name} for ${alt.name}?")) {
                    upEx(i, fresh.copy(group = e.group)); info = null
                }
            },
            sessionNotes = e.notes ?: "", onSessionNotes = { upEx(i, e.copy(notes = it)) },
        )
    }
    if (sorting) Panel(tx("Orden de ejercicios", "Exercise order"), { sorting = false }) {
        DragList(w.exercises, { it.id }, { from, to -> sort(from, to) }) { e ->
            val name = st.map[e.exId]?.name ?: "—"
            Thumb(e.exId, name)
            Txt(name, Modifier.weight(1f), bold = true)
        }
    }
    picker?.let { at ->
        ExercisePicker(onClose = { picker = null }) { ex ->
            val fresh = if (live) newExercise(st.workouts, ex, st.settings.formula) else WorkoutExercise(exId = ex.id, sets = listOf(SetEntry()))
            onChange(w.copy(exercises = if (at < 0) w.exercises + fresh else w.exercises.mapIndexed { k, x -> if (k == at) fresh.copy(group = x.group) else x }))
            chosen = fresh.id
            picker = null
        }
    }
    option?.let { (exId, setId) ->
        val i = w.exercises.indexOfFirst { it.id == exId }
        val e = w.exercises.getOrNull(i)
        val s = e?.sets?.firstOrNull { it.id == setId }
        if (e != null && s != null) Panel(tx("Detalle de la serie", "Set details"), { option = null }) {
            val ex = st.map[e.exId]
            if (ex != null) {
                // Ajuste rápido sin abrir el teclado.
                val step = if (st.settings.unit == "lb") toKg(5.0) else ex.increment ?: 2.5
                val amount = if (ex.measure == "reps") 1.0 else 5.0
                Txt("${s.weight?.let { wt(it) } ?: "–"} × ${isValue(ex, s)?.let { num(it) } ?: "–"}", bold = true, size = 20)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Btn("−${num(toDisp(step))} ${st.settings.unit}", Modifier.weight(1f)) { upSet(i, s.id) { it.copy(weight = maxOf(0.0, (it.weight ?: 0.0) - step)) } }
                    Btn("+${num(toDisp(step))} ${st.settings.unit}", Modifier.weight(1f)) { upSet(i, s.id) { it.copy(weight = (it.weight ?: 0.0) + step) } }
                    Btn("−${num(amount)}", Modifier.weight(1f)) { upSet(i, s.id) { withValue(ex, it, maxOf(0.0, (isValue(ex, it) ?: 0.0) - amount)) } }
                    Btn("+${num(amount)}", Modifier.weight(1f)) { upSet(i, s.id) { withValue(ex, it, (isValue(ex, it) ?: 0.0) + amount) } }
                }
            }
            Drop(s.type, SET_TYPES.toList(), label = tx("Tipo de serie", "Set type")) { v -> upSet(i, s.id) { it.copy(type = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(s.rpe, { v -> upSet(i, s.id) { it.copy(rpe = v) } }, Modifier.weight(1f), label = "RPE (1–10)", min = 1.0, max = 10.0)
                NumField(s.rir, { v -> upSet(i, s.id) { it.copy(rir = v) } }, Modifier.weight(1f), label = "RIR", max = 10.0)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(s.tut, { v -> upSet(i, s.id) { it.copy(tut = v) } }, Modifier.weight(1f), label = tx("Tiempo bajo tensión (s)", "Time under tension (s)"))
                NumField(s.rest, { v -> upSet(i, s.id) { it.copy(rest = v) } }, Modifier.weight(1f), label = tx("Descanso (s)", "Rest (s)"))
            }
            Input(s.tempo ?: "", { v -> upSet(i, s.id) { it.copy(tempo = v) } }, label = tx("Tempo (p. ej. 3-1-1-0)", "Tempo (e.g. 3-1-1-0)"))
            Btn(tx("Duplicar serie", "Duplicate set"), Modifier.fillMaxWidth()) { upEx(i, e.copy(sets = e.sets.flatMap { if (it.id == s.id) listOf(it, it.copy(id = uid(), done = false)) else listOf(it) })); option = null }
            Btn(tx("Eliminar serie", "Delete set"), Modifier.fillMaxWidth(), danger = true) { upEx(i, e.copy(sets = e.sets.filter { it.id != s.id })); option = null }
            Btn(tx("Listo", "Done"), Modifier.fillMaxWidth(), primary = true) { option = null }
        }
    }
    plates?.let { id ->
        val sets = w.exercises.firstOrNull { it.id == id }?.sets.orEmpty()
        Panel(tx("Discos por lado", "Plates per side"), { plates = null }) { PlatesView((sets.firstOrNull { !it.done } ?: sets.lastOrNull())?.weight) }
    }
}

val FEELINGS get() = listOf("effort" to tx("Esfuerzo (RPE)", "Effort (RPE)"), "quality" to tx("Calidad", "Quality"), "fatigue" to tx("Fatiga", "Fatigue"), "soreness" to tx("Agujetas", "Soreness"), "sleep" to tx("Sueño", "Sleep"), "energy" to tx("Energía", "Energy"), "motivation" to tx("Motivación", "Motivation"))

@Composable
fun Feelings(w: Workout, onChange: (Workout) -> Unit) {
    Section(tx("Sensaciones y notas", "Feelings and notes")) {
        Grid(FEELINGS, 2) { (k, label), m ->
            NumField(w.feelings?.get(k), { v -> onChange(w.copy(feelings = w.feelings.orEmpty() + (k to v))) }, m, label = "$label 1–10", min = 1.0, max = 10.0)
        }
        Input(w.notes ?: "", { onChange(w.copy(notes = it)) }, placeholder = tx("Notas del entrenamiento", "Workout notes"), singleLine = false)
    }
}

@Composable
fun Cell(text: String, modifier: Modifier = Modifier, strong: Boolean = false, onClick: () -> Unit) {
    Box(modifier.height(46.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Txt(text, bold = strong, dim = !strong, size = if (strong) 16 else 12, align = TextAlign.Center)
    }
}

@Composable
fun LiveWorkout(w: Workout) {
    val context = LocalContext.current
    val st = Repo.state
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && st.settings.notify && !RestAlarm.allowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        RestAlarm.sync(context, w, st.settings)
    }
    var menu by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    val now = rememberNow(1000)
    val s = summary(w, st.map, now)
    val total = w.exercises.sumOf { it.sets.size }
    val done = w.exercises.sumOf { e -> e.sets.count { it.done } }
    val newRecords = remember(w.exercises, st.workouts) {
        w.exercises.mapNotNull { st.map[it.exId] }.distinct().flatMap { ex ->
            records(st.workouts + w, ex, st.settings.formula).filter { it.workoutId == w.id && it.prev != null && it.kind in listOf("weight", "e1rm", "time", "distance") }.map { ex.name to it }
        }
    }
    Column(Modifier.fillMaxSize()) {
        // Cabecera fija: tiempo y avance a la izquierda; sesión a la derecha.
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).clickable { details = true }) {
                    Txt(clock(s.duration), bold = true, size = 17)
                    Txt("$done/$total ${tx("series", "sets")} · ${wt(s.volume, 0)}", dim = true, size = 12)
                }
                Btn(tx("Finalizar", "Finish")) { finish(w) }
                Box(Modifier.weight(1.2f).heightIn(min = 44.dp).clickable { menu = true }, contentAlignment = Alignment.CenterEnd) {
                    Txt("${w.name.substringAfterLast(" · ")}  ⚙", bold = true, color = pal().accentInk, align = TextAlign.End)
                }
            }
            LinearProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth(), color = pal().done, trackColor = pal().field)
        }
        Box(Modifier.weight(1f)) {
            Screen {
                if (newRecords.isNotEmpty()) Box2(color = pal().record) { newRecords.forEach { (name, p) -> Txt("🏆 $name: ${PR_NAMES[p.kind]}", bold = true, color = Color(0xFF111318)) } }
                Editor(w, live = true) { Repo.setActive(it) }
                Feelings(w) { Repo.setActive(it) }
                Btn(tx("Finalizar entrenamiento", "Finish workout"), Modifier.fillMaxWidth().height(56.dp), primary = true) { finish(w) }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(64.dp, 48.dp).clip(RoundedCornerShape(16.dp)).background(pal().card).clickable { timer = true }, contentAlignment = Alignment.Center) {
                Txt("⏱", size = 22, color = pal().accentInk)
            }
        }
    }
    if (timer) Panel(tx("Temporizador", "Timer"), { timer = false }) {
        val rest = st.settings.rest
        Btn(tx("Iniciar descanso (${clock(rest)})", "Start rest (${clock(rest)})"), Modifier.fillMaxWidth(), primary = true) {
            Repo.setActive(w.copy(restEndsAt = System.currentTimeMillis() + rest * 1000, restPaused = null, restFor = rest.toString())); timer = false
        }
        Stopwatch(tx("Isométrico", "Isometric"), countdown = true)
        Stopwatch(tx("Cronómetro", "Stopwatch"))
    }
    if (menu) Panel(tx("Sesión", "Session"), { menu = false }) {
        MenuItem(tx("Nombre y resumen", "Name and summary")) { menu = false; details = true }
        MenuItem(tx("Rutinas", "Routines")) { menu = false; Nav.tab("entrenar/rutinas") }
        MenuItem(tx("Herramientas y temporizadores", "Tools and timers")) { menu = false; Nav.tab("entrenar/herramientas") }
        MenuItem(tx("Cancelar entrenamiento", "Cancel workout"), danger = true) { menu = false; Confirm.ask(tx("¿Cancelar este entrenamiento? Se perderán sus series.", "Cancel this workout? Its sets will be lost.")) { Repo.discardActive() } }
    }
    if (details) Panel(tx("Resumen", "Summary"), { details = false }) {
        Input(w.name, { Repo.setActive(w.copy(name = it)) }, label = tx("Nombre", "Name"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(tx("Duración", "Duration"), clock(s.duration), Modifier.weight(1f))
            Stat(tx("Volumen", "Volume"), wt(s.volume, 0), Modifier.weight(1f))
            Stat(tx("Series", "Sets"), "${s.sets}", Modifier.weight(1f))
        }
        Txt(tx("${date(w.start)} · se guarda solo · ${num(s.reps, 0)} reps", "${date(w.start)} · saved automatically · ${num(s.reps, 0)} reps"), dim = true, size = 12)
    }
}
