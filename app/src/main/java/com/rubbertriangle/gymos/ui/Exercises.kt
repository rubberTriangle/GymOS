package com.rubbertriangle.gymos.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*

@Composable
fun ExerciseBrowser(modifier: Modifier = Modifier, onPick: (Exercise) -> Unit) {
    val st = Repo.state
    var q by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("") }
    var equipment by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var pattern by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    var overview by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf("") }
    var filters by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val recent = remember(st.workouts) { st.workouts.sortedByDescending { it.start }.flatMap { w -> w.exercises.map { it.exId } }.distinct().take(20) }
    val ids = if (list == "★") st.settings.favorites else if (list == RECENT) recent else st.settings.lists.firstOrNull { it.name == list }?.ids.orEmpty()
    val matches = st.exercises.filter { e ->
        plain(q) in plain(e.name + " " + (e.alt ?: "")) && (muscle.isEmpty() || e.primary == muscle || muscle in e.secondary) &&
            (equipment.isEmpty() || e.equipment == equipment) && (level.isEmpty() || e.level == level) &&
            (pattern.isEmpty() || e.pattern == pattern || e.movement == pattern) && (group.isEmpty() || e.group == group) && (list.isEmpty() || e.id in ids)
    }
    // Los recientes van por orden de uso; el resto, alfabético.
    val found = if (list == RECENT) matches.sortedBy { recent.indexOf(it.id) } else matches.sortedBy { plain(it.name) }
    fun any(label: String, values: List<String>) = listOf("" to label) + opts(values)
    val active = listOf(equipment, level, pattern, group).count { it.isNotEmpty() } + (if (list.isNotEmpty() && list != RECENT && list != "★") 1 else 0)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Input(q, { q = it }, Modifier.weight(1f), placeholder = tx("Buscar ejercicio", "Search exercise"))
            Btn(tx("+ Crear", "+ New"), primary = true) { creating = true }
        }
        Chips(listOf("" to tx("Todos", "All"), RECENT to tx("Recientes", "Recent"), "★" to tx("★ Favoritos", "★ Favorites")), list) { list = it }
        Chips(listOf("" to tx("Todo el cuerpo", "Whole body")) + opts(MUSCLES), muscle) { muscle = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(tx("${found.size} ejercicios", "${found.size} exercises"), Modifier.weight(1f), dim = true, size = 12)
            Btn(tx("Filtros", "Filters") + if (active > 0) " ($active)" else "") { filters = true }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(found, key = { it.id }) { e ->
                val fav = e.id in st.settings.favorites
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.weight(1f).clickable { onPick(e) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Thumb(e.id, e.name)
                        Column(Modifier.weight(1f)) {
                            Txt(e.name, bold = true)
                            Txt("${tv(e.primary)} · ${tv(e.equipment)}${if (e.custom) tx(" · propio", " · custom") else ""}", dim = true, size = 12)
                        }
                    }
                    IconBtn(if (fav) "★" else "☆") { Repo.saveSettings { it.copy(favorites = if (fav) it.favorites - e.id else it.favorites + e.id) } }
                }
            }
        }
    }
    val groups = remember(st.exercises) { st.exercises.mapNotNull { it.group }.distinct().sorted() }
    val movements = remember(st.exercises) { (PATTERNS + st.exercises.mapNotNull { it.movement }).distinct() }
    if (filters) Panel(tx("Filtros", "Filters"), { filters = false }) {
        Drop(group, any(tx("Cualquier grupo", "Any group"), groups), label = tx("Grupo muscular (catálogo)", "Muscle group (catalogue)")) { group = it }
        Drop(equipment, any(tx("Cualquier equipo", "Any equipment"), EQUIPMENT), label = tx("Equipo", "Equipment")) { equipment = it }
        Drop(level, any(tx("Cualquier dificultad", "Any difficulty"), LEVELS), label = tx("Dificultad", "Difficulty")) { level = it }
        Drop(pattern, any(tx("Cualquier patrón", "Any pattern"), movements), label = tx("Patrón", "Pattern")) { pattern = it }
        Drop(list, listOf("" to tx("Todas las listas", "All lists"), "★" to tx("★ Favoritos", "★ Favorites")) + st.settings.lists.map { it.name to it.name }, label = tx("Lista", "List")) { list = it }
        Btn(tx("Quitar filtros", "Clear filters"), Modifier.fillMaxWidth()) { equipment = ""; level = ""; pattern = ""; list = ""; muscle = ""; group = "" }
        Btn(tx("Ver resultados", "Show results"), Modifier.fillMaxWidth(), primary = true) { filters = false }
        MenuItem(tx("Resumen de la biblioteca", "Library overview")) { filters = false; overview = true }
    }
    if (overview) Panel(tx("Resumen de la biblioteca", "Library overview"), { overview = false }) {
        val total = st.exercises.size
        Txt(tx("$total ejercicios", "$total exercises"), bold = true, size = 20)
        listOf<Pair<String, (Exercise) -> String>>(
            tx("Por grupo muscular", "By muscle group") to { it.group ?: it.primary },
            tx("Por nivel", "By level") to { it.level },
            tx("Por equipamiento", "By equipment") to { it.equipment },
        ).forEach { (title, key) ->
            Txt(title, bold = true)
            val counts = st.exercises.groupingBy(key).eachCount().entries.sortedByDescending { it.value }
            counts.forEach { BarRow(tv(it.key), it.value.toDouble(), counts.first().value.toDouble(), "${it.value} · ${num(it.value * 100.0 / total, 1)} %") }
        }
    }
    if (creating) ExerciseForm(null, q, onClose = { creating = false }, onSaved = onPick)
}

private const val RECENT = "\u0000recientes"

@Composable
fun ExercisePicker(onClose: () -> Unit, onPick: (Exercise) -> Unit) {
    Sheet(tx("Elegir ejercicio", "Choose exercise"), onClose, scroll = false) { ExerciseBrowser(Modifier.fillMaxSize(), onPick) }
}

@Composable
fun ExerciseForm(exercise: Exercise?, initialName: String = "", onClose: () -> Unit, onSaved: (Exercise) -> Unit = {}) {
    var e by remember { mutableStateOf(exercise ?: Exercise("c-" + uid(), initialName, primary = "Pecho", equipment = "Mancuernas", increment = 2.5, custom = true)) }
    val st = Repo.state
    val duplicated = st.exercises.any { it.id != e.id && plain(it.name) == plain(e.name.trim()) }
    Sheet(if (exercise == null) tx("Nuevo ejercicio", "New exercise") else tx("Editar ejercicio", "Edit exercise"), onClose) {
        Input(e.name, { e = e.copy(name = it) }, label = tx("Nombre *", "Name *"))
        if (duplicated) Txt(tx("Ya existe un ejercicio con ese nombre.", "An exercise with that name already exists."), dim = true)
        Input(e.alt ?: "", { e = e.copy(alt = it) }, label = tx("Nombre alternativo", "Alternative name"))
        Drop(e.primary, opts(MUSCLES), label = tx("Músculo principal", "Primary muscle")) { e = e.copy(primary = it) }
        Drop(e.equipment, opts(EQUIPMENT), label = tx("Equipo", "Equipment")) { e = e.copy(equipment = it) }
        Drop(e.pattern, opts(PATTERNS), label = tx("Patrón", "Pattern")) { e = e.copy(pattern = it) }
        Drop(e.level, opts(LEVELS), label = tx("Dificultad", "Difficulty")) { e = e.copy(level = it) }
        Drop(e.mode, listOf("total" to tx("Peso total", "Total weight"), "perHand" to tx("Peso por mancuerna", "Weight per dumbbell"), "bodyweight" to tx("Corporal + lastre", "Bodyweight + added"), "assisted" to tx("Asistido", "Assisted")), label = tx("Cómo se carga", "How it is loaded")) { e = e.copy(mode = it) }
        Drop(e.measure, listOf("reps" to tx("Repeticiones", "Repetitions"), "time" to tx("Tiempo", "Time"), "distance" to tx("Distancia", "Distance")), label = tx("Se mide en", "Measured in")) { e = e.copy(measure = it) }
        NumField(e.increment?.let { toDisp(it) }, { v -> e = e.copy(increment = v?.let { toKg(it) }) }, label = tx("Incremento de peso", "Weight increment"))
        NumField(e.rest, { e = e.copy(rest = it) }, label = tx("Descanso (s)", "Rest (s)"))
        Toggle(tx("Unilateral (reps por lado)", "Unilateral (reps per side)"), e.unilateral) { e = e.copy(unilateral = it) }
        Txt(tx("Músculos secundarios", "Secondary muscles"), dim = true, size = 11)
        Grid(MUSCLES, 2) { m, mod -> Btn(tv(m), mod, primary = m in e.secondary) { e = e.copy(secondary = if (m in e.secondary) e.secondary - m else e.secondary + m) } }
        Input(e.description ?: "", { e = e.copy(description = it) }, label = tx("Descripción", "Description"), singleLine = false)
        Input(e.instructions ?: "", { e = e.copy(instructions = it) }, label = tx("Ejecución", "How to do it"), singleLine = false)
        Input(e.mistakes ?: "", { e = e.copy(mistakes = it) }, label = tx("Errores habituales", "Common mistakes"), singleLine = false)
        Input(e.tips ?: "", { e = e.copy(tips = it) }, label = tx("Consejos", "Tips"), singleLine = false)
        Input(e.variants ?: "", { e = e.copy(variants = it) }, label = tx("Variantes", "Variations"), singleLine = false)
        Input(e.video ?: "", { e = e.copy(video = it) }, label = tx("Enlace a vídeo (https://)", "Video link (https://)"))
        Btn(tx("Guardar", "Save"), Modifier.fillMaxWidth(), primary = true, enabled = e.name.isNotBlank() && !duplicated) {
            val saved = e.copy(name = e.name.trim(), custom = true)
            Repo.saveExercise(saved); onClose(); onSaved(saved)
        }
        if (exercise != null && exercise.id.startsWith("c-")) {
            val used = st.workouts.any { w -> w.exercises.any { it.exId == exercise.id } }
            Btn(tx("Eliminar (solo sin historial)", "Delete (only without history)"), Modifier.fillMaxWidth(), danger = true, enabled = !used) {
                Confirm.ask(tx("¿Eliminar este ejercicio?", "Delete this exercise?")) { Repo.delete("exercise", exercise.id); onClose() }
            }
        }
    }
}

@Composable
fun ExercisesScreen() {
    var selected by remember { mutableStateOf<String?>(null) }
    val st = Repo.state
    ExerciseBrowser(Modifier.fillMaxSize().padding(12.dp)) { selected = it.id }
    val ex = selected?.let { st.map[it] } ?: return
    key(ex.id) { ExerciseDetail(ex, "info", onClose = { selected = null }, onAlternative = { selected = it.id }) }
}

/** Ficha del ejercicio, por pestañas. Se usa en la biblioteca y durante el entrenamiento. */
@Composable
fun ExerciseDetail(
    ex: Exercise, start: String, onClose: () -> Unit, onAlternative: (Exercise) -> Unit,
    sessionNotes: String? = null, onSessionNotes: (String) -> Unit = {},
) {
    var tab by remember { mutableStateOf(start) }
    var editing by remember { mutableStateOf(false) }
    val st = Repo.state
    val context = LocalContext.current
    Sheet(ex.name, onClose) {
        Chips(listOf("info" to tx("Técnica", "Technique"), "historial" to tx("Historial", "History"), "records" to tx("Récords y RM", "Records and RM"), "notas" to tx("Notas", "Notes"), "alternativas" to tx("Alternativas", "Alternatives")), tab) { tab = it }
        when (tab) {
            "info" -> {
                ExerciseImages(ex.id, ex.name)
                Box2 {
                    Txt("${tx("Principal", "Primary")}: ${tv(ex.primary)}", bold = true)
                    if (ex.secondary.isNotEmpty()) Txt("${tx("Secundarios", "Secondary")}: ${ex.secondary.joinToString(", ") { tv(it) }}", size = 14)
                    Txt("${tx("Equipo", "Equipment")}: ${tv(ex.equipment)} · ${tv(ex.pattern)} · ${tv(ex.level)}", dim = true, size = 13)
                    ex.alt?.takeIf { it.isNotBlank() }?.let { Txt(it, dim = true, size = 13) }
                    ex.group?.let { Txt("${tx("Grupo", "Group")}: ${tv(it)} · ${tx("Movimiento", "Movement")}: ${ex.movement ?: ""}", size = 13) }
                    ex.detail?.let { Txt("${tx("Músculos secundarios en detalle", "Secondary muscles in detail")}: $it", size = 13) }
                    ex.number?.let { Txt(tx("Nº $it del catálogo", "No. $it in the catalogue"), dim = true, size = 12) }
                }
                ex.description?.takeIf { it.isNotBlank() }?.let { Txt(it) }
                if (!ex.custom) Txt(tx("Guía general del patrón «${ex.pattern}».", "General guide for the “${tv(ex.pattern)}” pattern."), dim = true, size = 12)
                listOf(tx("Ejecución", "How to do it") to ex.instructions, tx("Errores habituales", "Common mistakes") to ex.mistakes, tx("Consejos", "Tips") to ex.tips, tx("Variantes", "Variations") to ex.variants).forEach { (title, text) ->
                    if (!text.isNullOrBlank()) { Txt(title, bold = true); Txt(text) }
                }
                val video = ex.video
                if (video != null && video.startsWith("https://")) Btn(tx("Ver vídeo", "Watch video"), Modifier.fillMaxWidth()) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video))) }
                }
                Btn(tx("Editar ejercicio", "Edit exercise"), Modifier.fillMaxWidth()) { editing = true }
            }
            "historial" -> ExerciseStats(ex, "historial") { onClose() }
            "records" -> ExerciseStats(ex, "records") { onClose() }
            "notas" -> {
                if (sessionNotes != null) Input(sessionNotes, onSessionNotes, label = tx("Notas de hoy", "Today's notes"), singleLine = false)
                Input(st.settings.exNotes[ex.id] ?: "", { v -> Repo.saveSettings { it.copy(exNotes = it.exNotes + (ex.id to v)) } }, label = tx("Tu nota fija (se ve al entrenar)", "Your pinned note (shown while training)"), singleLine = false)
            }
            else -> st.exercises.filter { it.id != ex.id && it.primary == ex.primary }.sortedByDescending { (if (it.movement != null && it.movement == ex.movement) 2 else 0) + (if (it.pattern == ex.pattern) 1 else 0) }.take(8).forEach { alt ->
                Box2(onClick = { onAlternative(alt) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Thumb(alt.id, alt.name)
                        Column(Modifier.weight(1f)) { Txt(alt.name, bold = true); Txt(tv(alt.equipment), dim = true, size = 12) }
                    }
                }
            }
        }
    }
    if (editing) ExerciseForm(ex, onClose = { editing = false })
}
