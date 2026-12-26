package com.rubbertriangle.gymos.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import kotlin.math.roundToInt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val RANGES get() = listOf(7 to "7 d", 30 to "30 d", 90 to "90 d", 182 to "6 m", 365 to tx("1 año", "1 yr"), 0 to tx("Todo", "All"))
private fun inRange(t: Double, days: Int) = days == 0 || localDate(t) > LocalDate.now().minusDays(days.toLong())

private val SECTIONS get() = listOf(
    Triple("general", tx("Estadísticas generales", "General statistics"), tx("Semana, racha y totales", "Week, streak and totals")),
    Triple("ejercicio", tx("Progreso por ejercicio", "Progress by exercise"), tx("Gráfica, historial y tabla de RM", "Chart, history and RM table")),
    Triple("musculo", tx("Progreso por músculo", "Progress by muscle"), tx("Mapa muscular y series", "Muscle map and sets")),
    Triple("records", tx("Récords personales", "Personal records"), tx("Mejor peso y 1RM", "Best weight and 1RM")),
    Triple("fuerza", tx("Evolución de fuerza", "Strength trend"), tx("1RM estimado y objetivos", "Estimated 1RM and goals")),
    Triple("volumen", tx("Volumen de entrenamiento", "Training volume"), tx("Por semana, mes o año", "By week, month or year")),
    Triple("historial", tx("Historial", "History"), tx("Calendario y sesiones", "Calendar and sessions")),
    Triple("cuerpo", tx("Peso corporal", "Body weight"), tx("Registro y evolución", "Log and trend")),
    Triple("medidas", tx("Medidas corporales", "Body measurements"), tx("Perímetros, grasa y fotos", "Measurements, fat and photos")),
    Triple("asistente", tx("Asistente", "Assistant"), tx("Preguntas sobre tus datos", "Questions about your data")),
)

@Composable
private fun Header(tab: String) = TopBar(SECTIONS.firstOrNull { it.first == tab }?.second ?: "", onBack = { if (Nav.stack.getOrNull(Nav.stack.lastIndex - 1) == "progreso") Nav.back() else Nav.tab("progreso") })

@Composable
fun ProgressScreen(tab: String) {
    when (tab) {
        "historial" -> History()
        "records" -> Records()
        "cuerpo" -> Screen { Header(tab); BodyView(weightOnly = true) }
        "medidas" -> Screen { Header(tab); BodyView(weightOnly = false); PhotosSection() }
        "asistente" -> Screen { Header(tab); Assistant() }
        "general" -> Screen { Header(tab); Overview(); Trend("freq") }
        "volumen" -> Screen { Header(tab); Trend("volume") }
        "musculo" -> Screen { Header(tab); Muscles() }
        "ejercicio" -> ByExercise()
        "fuerza" -> Strength()
        else -> ProgressHub()
    }
}

@Composable
private fun ProgressHub() {
    Screen {
        ProgressCards()
        SECTIONS.forEach { (id, title, detail) -> NavRow(title, detail) { Nav.go("progreso/$id") } }
    }
}

@Composable
private fun Overview() {
    val st = Repo.state
    val today = LocalDate.now()
    val week = st.workouts.filter { !localDate(it.start).isBefore(weekStart(today)) }
    val sums = week.map { summary(it, st.map) }
    val days = st.workouts.map { localDate(it.start) }.filter { !it.isBefore(today.withDayOfMonth(1)) }.toSet().size
    val gl = goals(st)
    val pct = if (gl.isEmpty()) 0 else (gl.sumOf { minOf(1.0, it.value / it.max) } / gl.size * 100).roundToInt()
    Grid(listOf(
        tx("Entrenos semana", "Workouts this week") to "${week.size}", tx("Tiempo semana", "Time this week") to dur(sums.sumOf { it.duration }), tx("Volumen semana", "Volume this week") to wt(sums.sumOf { it.volume }, 0),
        tx("Series", "Sets") to "${sums.sumOf { it.sets }}", tx("Repeticiones", "Repetitions") to num(sums.sumOf { it.reps }, 0), tx("Racha", "Streak") to tx("${streak(st.workouts)} sem.", "${streak(st.workouts)} wk"),
        tx("Días este mes", "Days this month") to "$days", tx("Objetivos", "Goals") to "$pct %", tx("Total sesiones", "Total sessions") to "${st.workouts.size}",
    ), 3) { (l, v), m -> Stat(l, v, m) }
}

/** Ejercicios ya registrados, del más reciente al más antiguo. */
private fun logged(): List<Exercise> = Repo.state.workouts.sortedByDescending { it.start }.flatMap { w -> w.exercises.map { it.exId } }.distinct().mapNotNull { Repo.state.map[it] }

@Composable
private fun ByExercise() {
    var open by remember { mutableStateOf<String?>(null) }
    var pick by remember { mutableStateOf(false) }
    val rows = logged()
    LazyScreen {
        item { Header("ejercicio") }
        item { Btn(tx("Buscar ejercicio", "Search exercise"), Modifier.fillMaxWidth()) { pick = true } }
        if (rows.isEmpty()) item { Empty(tx("Registra entrenamientos para ver tu progreso.", "Log workouts to see your progress.")) }
        items(rows, key = { it.id }) { ex ->
            Box2(onClick = { open = ex.id }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Thumb(ex.id, ex.name)
                    Column(Modifier.weight(1f)) { Txt(ex.name, bold = true); Txt(tv(ex.primary), dim = true, size = 12) }
                }
            }
        }
    }
    if (pick) ExercisePicker(onClose = { pick = false }) { pick = false; open = it.id }
    open?.let { id -> Repo.state.map[id]?.let { ex -> Sheet(ex.name, { open = null }) { ExerciseStats(ex) { open = null } } } }
}

@Composable
private fun Strength() {
    val st = Repo.state
    var open by remember { mutableStateOf<String?>(null) }
    val rows = remember(st.workouts, st.map, st.settings.formula) {
        logged().filter { it.measure == "reps" }.mapNotNull { ex ->
            val all = sessions(st.workouts, ex, st.settings.formula).filter { it.e1rm > 0 }
            if (all.isEmpty()) null else ex to all
        }
    }
    LazyScreen {
        item { Header("fuerza") }
        val gl = goals(st).filter { it.label.startsWith("1RM") }
        if (gl.isNotEmpty()) item { Section(tx("Objetivos de fuerza", "Strength goals")) { gl.forEach { BarRow(it.label, it.value, it.max, it.right) } } }
        if (rows.isEmpty()) item { Empty(tx("Registra series con peso para ver tu fuerza.", "Log weighted sets to see your strength.")) }
        items(rows, key = { it.first.id }) { (ex, all) ->
            val first = all.first().e1rm
            val last = all.last().e1rm
            Box2(onClick = { open = ex.id }) {
                Row {
                    Txt(ex.name, Modifier.weight(1f), bold = true)
                    Txt("≈ ${wt(last)}", bold = true)
                }
                if (all.size > 1) Txt("${if (last >= first) "+" else ""}${wt(last - first)} ${tx("desde", "since")} ${date(all.first().date)}", dim = true, size = 12)
                Chart(all.takeLast(12).map { Point(date(it.date), toDisp(it.e1rm)) }) { "${num(it)} ${st.settings.unit}" }
            }
        }
    }
    open?.let { id -> st.map[id]?.let { ex -> Sheet(ex.name, { open = null }) { ExerciseStats(ex) { open = null } } } }
}

@Composable
fun DateButton(label: String, value: LocalDate?, modifier: Modifier = Modifier, onChange: (LocalDate) -> Unit) {
    val context = LocalContext.current
    Btn("$label: ${value?.format(DateTimeFormatter.ofPattern("d MMM yy", ES)) ?: "—"}", modifier) {
        val d = value ?: LocalDate.now()
        DatePickerDialog(context, { _, y, m, day -> onChange(LocalDate.of(y, m + 1, day)) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
}

@Composable
private fun History() {
    val st = Repo.state
    var month by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var from by remember { mutableStateOf<LocalDate?>(null) }
    var to by remember { mutableStateOf<LocalDate?>(null) }
    var exercise by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("") }
    val perDay = remember(st.workouts) { st.workouts.groupBy { localDate(it.start) }.mapValues { (_, l) -> l.sumOf { maxOf(1, summary(it, st.map).sets) } } }
    val max = perDay.values.maxOrNull() ?: 1
    val list = st.workouts.filter { w ->
        val d = localDate(w.start)
        (day == null || d == day) && (from == null || !d.isBefore(from)) && (to == null || !d.isAfter(to)) &&
            (exercise.isEmpty() || w.exercises.any { it.exId == exercise }) && (muscle.isEmpty() || w.exercises.any { st.map[it.exId]?.primary == muscle })
    }
    val used = st.workouts.flatMap { w -> w.exercises.map { it.exId } }.distinct().map { it to (st.map[it]?.name ?: it) }
    fun preset(d: LocalDate?) { day = null; from = d; to = null }

    LazyScreen {
        item { Header("historial") }
        item {
            Section(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", ES)), action = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Btn("‹") { month = month.minusMonths(1) }; Btn("›") { month = month.plusMonths(1) } }
            }) {
                Row { dayLetters().forEach { Txt(it, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.Center) } }
                val cells: List<LocalDate?> = List(month.dayOfWeek.value - 1) { null } + (1..month.lengthOfMonth()).map { month.withDayOfMonth(it) }
                cells.chunked(7).forEach { week ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { d ->
                            if (d == null) Spacer(Modifier.weight(1f)) else {
                                val v = perDay[d]
                                val color = if (v == null) pal().field else lerp(pal().field, pal().chart, 0.3f + 0.7f * v / max)
                                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(if (d == day) pal().ink else color).clickable { day = if (day == d) null else d }, contentAlignment = Alignment.Center) {
                                    Txt("${d.dayOfMonth}", size = 13, color = if (d == day) pal().bg else if (v != null) Color.White else pal().ink)
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Txt(tx("Calendario de calor: más intenso = más series.", "Heat calendar: darker = more sets."), dim = true, size = 11)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val today = LocalDate.now()
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Btn(tx("Semana", "Week"), Modifier.weight(1f)) { preset(weekStart(today)) }
                    Btn(tx("Mes", "Month"), Modifier.weight(1f)) { preset(today.withDayOfMonth(1)) }
                    Btn(tx("Año", "Year"), Modifier.weight(1f)) { preset(today.withDayOfYear(1)) }
                    Btn(tx("Todo", "All"), Modifier.weight(1f)) { preset(null) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateButton(tx("Desde", "From"), from, Modifier.weight(1f)) { from = it }
                    DateButton(tx("Hasta", "To"), to, Modifier.weight(1f)) { to = it }
                }
                Drop(exercise, listOf("" to tx("Cualquier ejercicio", "Any exercise")) + used) { exercise = it }
                Drop(muscle, listOf("" to tx("Cualquier músculo", "Any muscle")) + opts(MUSCLES)) { muscle = it }
            }
        }
        if (list.isEmpty()) item { Empty(tx("No hay entrenamientos con esos filtros.", "No workouts match those filters.")) }
        items(list, key = { it.id }) { w ->
            val s = summary(w, st.map)
            Box2(onClick = { Nav.go("workout/${w.id}") }) {
                Txt(w.name, bold = true)
                Txt(tx("${date(w.start)} · ${dur(s.duration)} · ${s.sets} series · ${num(s.reps, 0)} reps · ${wt(s.volume, 0)}", "${date(w.start)} · ${dur(s.duration)} · ${s.sets} sets · ${num(s.reps, 0)} reps · ${wt(s.volume, 0)}"), dim = true, size = 13)
            }
        }
    }
}

@Composable
fun TableRow(a: String, b: String, c: String, header: Boolean = false) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Txt(a, Modifier.weight(1.3f), dim = header, size = 13)
        Txt(b, Modifier.weight(1f), dim = header, size = 13, align = TextAlign.End)
        Txt(c, Modifier.weight(1f), dim = header, size = 13, align = TextAlign.End)
    }
}

@Composable
private fun Trend(initial: String) {
    val st = Repo.state
    var range by remember { mutableIntStateOf(90) }
    var metric by remember { mutableStateOf(initial) }
    var group by remember { mutableStateOf("week") }
    val list = st.workouts.filter { inRange(it.start, range) }
    fun bucket(t: Double): LocalDate = when (group) { "week" -> weekStart(t); "month" -> localDate(t).withDayOfMonth(1); else -> localDate(t).withDayOfYear(1) }
    val buckets = sortedMapOf<LocalDate, MutableList<Double>>()
    for (w in list) {
        val s = summary(w, st.map)
        val rirs = w.exercises.flatMap { it.sets }.filter(::working).mapNotNull { x -> x.rir ?: x.rpe?.let { 10 - it } }
        val v: Double? = when (metric) {
            "volume" -> toDisp(s.volume); "sets" -> s.sets.toDouble(); "reps" -> s.reps; "time" -> s.duration / 60; "freq" -> 1.0
            "rir" -> if (rirs.isEmpty()) null else rirs.average()
            else -> w.feelings?.get(metric)
        }
        if (v != null) buckets.getOrPut(bucket(w.start)) { mutableListOf() }.add(v)
    }
    val average = metric in listOf("rir", "effort", "sleep", "energy", "fatigue", "quality")
    val format = DateTimeFormatter.ofPattern(if (group == "year") "yyyy" else if (group == "month") "MMM yy" else "d MMM", ES)
    val data = buckets.map { (k, v) -> Point(k.format(format), if (average) v.average() else v.sum()) }
    Chips(RANGES, range) { range = it }
    Section(tx("Evolución", "Trend")) {
        Drop(metric, listOf("volume" to tx("Volumen (${st.settings.unit})", "Volume (${st.settings.unit})"), "sets" to tx("Series", "Sets"), "reps" to tx("Repeticiones", "Repetitions"), "time" to tx("Minutos", "Minutes"), "freq" to tx("Frecuencia", "Frequency"), "rir" to tx("RIR medio (intensidad)", "Average RIR (intensity)")) + FEELINGS.filter { it.first in listOf("effort", "sleep", "energy", "fatigue", "quality") }) { metric = it }
        Drop(group, listOf("week" to tx("Por semana", "By week"), "month" to tx("Por mes", "By month"), "year" to tx("Por año", "By year"))) { group = it }
        Chart(data, bars = !average)
    }
}

@Composable
private fun Muscles() {
    val st = Repo.state
    var range by remember { mutableIntStateOf(90) }
    val list = st.workouts.filter { inRange(it.start, range) }
    Chips(RANGES, range) { range = it }
    val ms = muscleStats(list, st.map)
    val first = list.minOfOrNull { localDate(it.start) } ?: LocalDate.now()
    val since = if (range == 0) first else maxOf(first, LocalDate.now().minusDays(range.toLong()))
    val weeks = maxOf(1.0, ChronoUnit.DAYS.between(since, LocalDate.now()) / 7.0)
    val total = ms.values.sumOf { it.sets }
    MuscleMap()
    Section(tx("Series por músculo (media semanal)", "Sets per muscle (weekly average)")) {
        if (total <= 0) Empty(tx("Sin series en este periodo.", "No sets in this period.")) else {
            val rows = ms.entries.sortedByDescending { it.value.sets }
            rows.forEach { (m, v) -> BarRow(tv(m), v.sets, rows.first().value.sets, tx("${num(v.sets / weeks)} ser. · ${num(v.days.size / weeks)}×/sem · ${num(v.sets / total * 100, 0)} % · ${wt(v.volume, 0)}", "${num(v.sets / weeks)} sets · ${num(v.days.size / weeks)}×/wk · ${num(v.sets / total * 100, 0)} % · ${wt(v.volume, 0)}")) }
            Txt("${tx("Sin entrenar", "Not trained")}: ${MUSCLES.filter { it !in ms }.joinToString(", ") { tv(it) }.ifEmpty { tx("ninguno", "none") }}. ${tx("Secundarios cuentan 0,5; sin calentamiento.", "Secondary counts 0.5; warm-ups excluded.")}", dim = true, size = 12)
        }
    }
}

@Composable
fun ExerciseStats(ex: Exercise, part: String = "all", onNavigate: () -> Unit) {
    val st = Repo.state
    var range by remember { mutableIntStateOf(0) }
    var metric by remember { mutableStateOf(if (ex.measure == "reps") "e1rm" else "total") }
    val f = st.settings.formula
    val all = remember(st.workouts, ex, f) { sessions(st.workouts, ex, f) }
    if (all.isEmpty()) { Empty(tx("Aún no has registrado este ejercicio.", "You haven't logged this exercise yet.")); return }
    fun value(s: Session) = when (metric) {
        "e1rm" -> toDisp(s.e1rm); "weight" -> toDisp(s.maxLoad); "volume" -> toDisp(s.volume); "reps" -> s.reps; "avg" -> toDisp(s.avgLoad)
        else -> if (ex.measure == "distance") s.sets.sumOf { it.meters ?: 0.0 } else s.seconds
    }
    val one = all.maxOf { it.e1rm }
    val trend = part != "records"
    val marks = part != "historial"
    if (trend) {
    Chips(RANGES, range) { range = it }
    Drop(metric, if (ex.measure == "reps") listOf("e1rm" to tx("1RM estimado", "Estimated 1RM"), "weight" to tx("Peso máximo", "Max weight"), "reps" to tx("Repeticiones", "Repetitions"), "volume" to tx("Volumen", "Volume"), "avg" to tx("Peso medio", "Average weight")) else listOf("total" to if (ex.measure == "time") tx("Tiempo total", "Total time") else tx("Distancia total", "Total distance"))) { metric = it }
    Chart(all.filter { inRange(it.date, range) }.map { Point(date(it.date), value(it)) })
    val last = all.last(); val prev = all.getOrNull(all.size - 2)
    if (all.size >= 4 && all[all.size - 4].e1rm > 0 && all.takeLast(3).maxOf { it.e1rm } <= all[all.size - 4].e1rm)
        Box2 { Txt(tx("⚠️ Posible estancamiento: tres sesiones sin superar el 1RM estimado. Revisa descanso y sueño, o haz una descarga.", "⚠️ Possible plateau: three sessions without beating your estimated 1RM. Check rest and sleep, or deload."), size = 13) }
    if (ex.measure == "reps" && prev != null) Txt("${tx("Frente a la sesión anterior: volumen", "Versus previous session: volume")} ${if (last.volume >= prev.volume) "+" else ""}${wt(last.volume - prev.volume)}, ${tx("1RM est.", "est. 1RM")} ${if (last.e1rm >= prev.e1rm) "+" else ""}${wt(last.e1rm - prev.e1rm)}.", size = 13)
    // Tendencia lineal del 1RM estimado en las últimas 12 sesiones.
    val pts = all.takeLast(12).filter { it.e1rm > 0 }.map { it.date / 864e5 to it.e1rm }
    if (pts.size >= 4) {
        val mx = pts.sumOf { it.first } / pts.size; val my = pts.sumOf { it.second } / pts.size
        val den = pts.sumOf { (it.first - mx) * (it.first - mx) }
        val slope = if (den > 0) pts.sumOf { (it.first - mx) * (it.second - my) } / den else 0.0
        if (slope > 0.01) {
            val goal = st.settings.strengthGoals.firstOrNull { it.exId == ex.id }
            val eta = if (goal != null && goal.e1rm > one) tx(" A este ritmo llegarías a ${wt(goal.e1rm)} hacia el ${date(System.currentTimeMillis() + (goal.e1rm - one) / slope * 864e5)} (proyección, no garantía).", " At this pace you would reach ${wt(goal.e1rm)} around ${date(System.currentTimeMillis() + (goal.e1rm - one) / slope * 864e5)} (a projection, not a guarantee).") else ""
            Txt(tx("Tendencia: +${wt(slope * 30)} de 1RM estimado al mes.$eta", "Trend: +${wt(slope * 30)} estimated 1RM per month.$eta"), size = 13)
        }
    }
    }
    if (marks && one > 0) Section(tx("Tabla de RM", "RM table")) {
        st.body.lastOrNull { it.weight != null }?.weight?.let { Txt(tx("Fuerza relativa: ${num(one / it, 2)}× tu peso corporal.", "Relative strength: ${num(one / it, 2)}× your body weight."), size = 13) }
        TableRow("RM", tx("Real", "Actual"), tx("Estimado ($f)", "Estimated ($f)"), header = true)
        listOf(1, 2, 3, 5, 8, 10, 12, 15, 20).forEach { n ->
            val real = all.flatMap { s -> s.sets.filter { (it.reps ?: 0.0) >= n }.map { load(ex, it, s.workout.bodyweight) } }.maxOrNull() ?: 0.0
            TableRow("${n}RM", if (real > 0) wt(real) else "—", "≈ ${wt(nrm(one, n, f))}")
        }
    }
    fun fmt(kind: String, v: Double) = when (kind) {
        "weight", "e1rm", "setVolume", "sessionVolume" -> wt(v)
        "time" -> "${num(v)} s"
        "distance" -> "${num(v)} m"
        else -> num(v)
    }
    if (marks) Section(tx("Historial de récords", "Record history")) {
        records(st.workouts, ex, f).sortedByDescending { it.date }.take(40).forEach { p ->
            Txt("${PR_NAMES[p.kind]}: ${fmt(p.kind, p.value)}", bold = true, size = 14)
            val detail = if (p.weight != null && p.reps != null) " · ${wt(p.weight)} × ${num(p.reps)}" else ""
            val formula = p.formula?.let { tx(" · estimado ($it)", " · estimated ($it)") } ?: ""
            val before = p.prev?.let { tx("antes ${fmt(p.kind, it)} (+${fmt(p.kind, p.value - it)})", "before ${fmt(p.kind, it)} (+${fmt(p.kind, p.value - it)})") } ?: tx("primera marca", "first mark")
            Txt("${date(p.date)}$detail$formula · $before", dim = true, size = 12)
        }
    }
    if (trend) Section(tx("Sesiones", "Sessions")) {
        all.reversed().take(15).forEach { s ->
            val text = s.sets.joinToString(", ") { x -> x.reps?.let { "${num(toDisp(x.weight ?: 0.0))}×${num(it)}" } ?: x.seconds?.let { "${num(it)} s" } ?: "${num(x.meters ?: 0.0)} m" }
            Btn("${date(s.date)} · $text", Modifier.fillMaxWidth()) { onNavigate(); Nav.go("workout/${s.workout.id}") }
        }
    }
}

@Composable
private fun Records() {
    val st = Repo.state
    var category by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var pick by remember { mutableStateOf(false) }
    val rows = remember(st.workouts, st.map, st.settings.formula, category) {
        st.workouts.flatMap { w -> w.exercises.map { it.exId } }.distinct().mapNotNull { st.map[it] }
            .filter { category.isEmpty() || it.pattern == category }
            .map { ex -> val s = sessions(st.workouts, ex, st.settings.formula); Triple(ex, s.maxOfOrNull { it.maxLoad } ?: 0.0, s.maxOfOrNull { it.e1rm } ?: 0.0) }
            .sortedByDescending { it.third }
    }
    LazyScreen {
        item { Header("records") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Drop(category, listOf("" to tx("Todas las categorías", "All categories")) + opts(PATTERNS)) { category = it }
                Btn(tx("Buscar ejercicio", "Search exercise"), Modifier.fillMaxWidth()) { pick = true }
            }
        }
        if (rows.isEmpty()) item { Empty(tx("Registra entrenamientos para ver tus marcas.", "Log workouts to see your marks.")) }
        items(rows, key = { it.first.id }) { (ex, maxLoad, one) ->
            Box2(onClick = { open = ex.id }) {
                Txt(ex.name, bold = true)
                Txt("${if (maxLoad > 0) wt(maxLoad) else "—"} · 1RM ≈ ${if (one > 0) wt(one) else "—"}", dim = true, size = 13)
            }
        }
    }
    if (pick) ExercisePicker(onClose = { pick = false }) { pick = false; open = it.id }
    open?.let { id -> st.map[id]?.let { ex -> Sheet(ex.name, { open = null }) { ExerciseStats(ex) { open = null } } } }
}

private data class Measure(val key: String, val label: String, val mass: Boolean, val get: (Body) -> Double?, val set: (Body, Double?) -> Body)
private val MEASURES get() = listOf(
    Measure("weight", tx("Peso", "Weight"), true, { it.weight }, { b, v -> b.copy(weight = v) }),
    Measure("height", tx("Altura (cm)", "Height (cm)"), false, { it.height }, { b, v -> b.copy(height = v) }),
    Measure("fat", tx("Grasa (%)", "Body fat (%)"), false, { it.fat }, { b, v -> b.copy(fat = v) }),
    Measure("muscle", tx("Masa muscular", "Muscle mass"), true, { it.muscle }, { b, v -> b.copy(muscle = v) }),
    Measure("waist", tx("Cintura (cm)", "Waist (cm)"), false, { it.waist }, { b, v -> b.copy(waist = v) }),
    Measure("chest", tx("Pecho (cm)", "Chest (cm)"), false, { it.chest }, { b, v -> b.copy(chest = v) }),
    Measure("arm", tx("Brazo (cm)", "Arm (cm)"), false, { it.arm }, { b, v -> b.copy(arm = v) }),
    Measure("forearm", tx("Antebrazo (cm)", "Forearm (cm)"), false, { it.forearm }, { b, v -> b.copy(forearm = v) }),
    Measure("thigh", tx("Muslo (cm)", "Thigh (cm)"), false, { it.thigh }, { b, v -> b.copy(thigh = v) }),
    Measure("calf", tx("Gemelo (cm)", "Calf (cm)"), false, { it.calf }, { b, v -> b.copy(calf = v) }),
    Measure("hip", tx("Cadera (cm)", "Hips (cm)"), false, { it.hip }, { b, v -> b.copy(hip = v) }),
)

@Composable
private fun BodyView(weightOnly: Boolean) {
    val st = Repo.state
    var day by remember { mutableStateOf(LocalDate.now()) }
    var draft by remember { mutableStateOf(Body("", 0.0)) }
    var saved by remember { mutableIntStateOf(0) }
    val shown = MEASURES.filter { (it.key == "weight") == weightOnly }
    var metric by remember { mutableStateOf(if (weightOnly) "weight" else "waist") }
    fun label(m: Measure) = if (m.mass) "${m.label} (${st.settings.unit})" else m.label
    Section(tx("Nueva medición", "New measurement")) {
        DateButton(tx("Fecha", "Date"), day, Modifier.fillMaxWidth()) { day = minOf(it, LocalDate.now()) }
        key(saved) {
            Grid(shown, if (weightOnly) 1 else 2) { m, mod ->
                NumField(m.get(draft)?.let { if (m.mass) toDisp(it) else it }, { v -> draft = m.set(draft, v?.let { if (m.mass) toKg(it) else it }) }, mod, label = label(m), max = 1000.0)
            }
        }
        Btn(tx("Guardar medición", "Save measurement"), Modifier.fillMaxWidth(), primary = true, enabled = shown.any { it.get(draft) != null }) {
            Repo.saveBody(draft.copy(id = uid(), date = millis(day) + 43_200_000))
            draft = Body("", 0.0); saved++
        }
    }
    val m = MEASURES.first { it.key == metric }
    Section(tx("Evolución", "Trend")) {
        if (!weightOnly) Drop(metric, shown.map { it.key to label(it) }) { metric = it }
        Chart(st.body.mapNotNull { b -> m.get(b)?.let { Point(date(b.date), if (m.mass) toDisp(it) else it) } })
    }
    val entries = st.body.filter { b -> shown.any { it.get(b) != null } }
    if (entries.isNotEmpty()) Section(tx("Registros", "Entries")) {
        entries.reversed().take(30).forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val text = MEASURES.mapNotNull { x -> x.get(b)?.let { "${x.label.substringBefore(' ')} ${num(if (x.mass) toDisp(it) else it)}" } }.joinToString(", ")
                Txt("${date(b.date)} · $text", Modifier.weight(1f), size = 13)
                Btn("✕") { Confirm.ask(tx("¿Eliminar esta medición?", "Delete this measurement?")) { Repo.delete("body", b.id) } }
            }
        }
    }
}

@Composable
private fun Assistant() {
    val st = Repo.state
    var q by remember { mutableStateOf("") }
    var log by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    fun ask(text: String) {
        if (text.isBlank()) return
        log = listOf(text to answer(text, st.workouts, st.map, st.settings.formula) { wt(it) }) + log
        q = ""
    }
    Txt(tx("Responde solo con tus datos, mediante reglas (no usa ningún modelo de IA).", "Answers only from your data, using rules (no AI model)."), dim = true, size = 13)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Input(q, { q = it }, Modifier.weight(1f), placeholder = tx("Pregunta sobre tus entrenos", "Ask about your training"))
        Btn(tx("Enviar", "Send"), primary = true) { ask(q) }
    }
    log.forEach { (question, reply) -> Section(question) { Txt(reply, size = 14) } }
    QUESTIONS.forEach { Btn(it, Modifier.fillMaxWidth()) { ask(it) } }
}
