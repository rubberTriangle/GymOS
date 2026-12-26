package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.AppState
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

data class Goal(val label: String, val value: Double, val max: Double, val right: String)

fun goals(st: AppState): List<Goal> {
    val g = st.settings
    val week = st.workouts.filter { !localDate(it.start).isBefore(weekStart(LocalDate.now())) }
    val out = mutableListOf<Goal>()
    if (g.weeklyWorkouts > 0) out.add(Goal(tx("Entrenamientos por semana", "Workouts per week"), week.size.toDouble(), g.weeklyWorkouts, "${week.size} / ${num(g.weeklyWorkouts)}"))
    if (g.weeklyVolume > 0) week.sumOf { summary(it, st.map).volume }.let { out.add(Goal(tx("Volumen semanal", "Weekly volume"), it, g.weeklyVolume, "${wt(it, 0)} / ${wt(g.weeklyVolume, 0)}")) }
    if (g.weeklySets > 0) {
        val ms = muscleStats(week, st.map)
        val main = listOf("Pecho", "Dorsales", "Cuádriceps", "Isquiotibiales", "Deltoides lateral", "Bíceps", "Tríceps")
        val n = main.count { (ms[it]?.sets ?: 0.0) >= g.weeklySets }
        out.add(Goal(tx("Músculos principales con ≥${num(g.weeklySets)} series", "Main muscles with ≥${num(g.weeklySets)} sets"), n.toDouble(), main.size.toDouble(), "$n / ${main.size}"))
    }
    for (t in g.strengthGoals) {
        val ex = st.map[t.exId] ?: continue
        val best = sessions(st.workouts, ex, g.formula).maxOfOrNull { it.e1rm } ?: 0.0
        out.add(Goal("1RM ${ex.name}", best, t.e1rm, "${wt(best)} / ${wt(t.e1rm)}"))
    }
    val weights = st.body.mapNotNull { it.weight }
    val target = g.bodyweightGoal
    if (target != null && weights.isNotEmpty()) {
        val first = weights.first(); val cur = weights.last(); val span = target - first
        val done = if (abs(cur - target) < 0.3 || span == 0.0) 1.0 else ((cur - first) / span).coerceIn(0.0, 1.0)
        out.add(Goal(tx("Peso corporal objetivo", "Body weight goal"), done, 1.0, "${wt(cur)} → ${wt(target)}"))
    }
    return out
}

@Composable
fun HomeScreen() {
    val st = Repo.state
    val today = LocalDate.now()
    val ws = weekStart(today)
    val week = st.workouts.filter { !localDate(it.start).isBefore(ws) }
    val sums = week.map { summary(it, st.map) }
    val next = nextDay(st.routines, st.settings.activeRoutine, st.workouts)
    val gl = goals(st)
    val ids = st.workouts.take(10).flatMap { w -> w.exercises.map { it.exId } }.distinct()
    val prs = ids.mapNotNull { st.map[it] }.flatMap { ex ->
        records(st.workouts, ex, st.settings.formula).filter { it.prev != null && (it.kind == "e1rm" || it.kind == "weight" || (it.kind == "reps" && ex.mode == "bodyweight")) }.map { ex to it }
    }.sortedByDescending { it.second.date }.take(3)
    val main = ids.mapNotNull { st.map[it] }.firstOrNull { e -> e.measure == "reps" && sessions(st.workouts, e, st.settings.formula).any { it.e1rm > 0 } }

    Screen {
        Txt(today.format(DateTimeFormatter.ofPattern(tx("EEEE d 'de' MMMM", "EEEE, MMMM d"), ES)), dim = true, size = 13)
        Txt(if (st.settings.name.isBlank()) "GYM OS" else tx("Hola, ${st.settings.name}", "Hi, ${st.settings.name}"), bold = true, size = 28)

        // Lo que toca entrenar.
        val active = st.active
        Box2(highlight = true) {
            if (active != null) {
                Txt(tx("EN CURSO", "IN PROGRESS"), bold = true, size = 12, color = pal().accentInk)
                Txt(active.name, bold = true, size = 20)
                Txt("${active.exercises.sumOf { e -> e.sets.count { it.done } }}/${active.exercises.sumOf { it.sets.size }} ${tx("series", "sets")}", dim = true, size = 13)
                Btn(tx("▶ Continuar entrenamiento", "▶ Resume workout"), Modifier.fillMaxWidth().height(56.dp), primary = true) { Nav.tab("entrenar") }
            } else if (next != null) {
                val routine = next.first
                val day = routine.days[next.second]
                val meso = mesoWeek(routine)?.let { tx(" · semana $it de ${routine.mesoWeeks}", " · week $it of ${routine.mesoWeeks}") } ?: ""
                Txt("${routine.name}$meso".uppercase(), bold = true, size = 12, color = pal().accentInk)
                Txt(day.name, bold = true, size = 22)
                Txt(tx("${day.items.size} ejercicios · ~${estimatedMinutes(day.items, st.settings.rest)} min", "${day.items.size} exercises · ~${estimatedMinutes(day.items, st.settings.rest)} min"), dim = true, size = 13)
                day.items.take(4).forEach { x -> Txt("${x.sets} × ${st.map[x.exId]?.name ?: "—"}", size = 14) }
                if (day.items.size > 4) Txt("+${day.items.size - 4}", dim = true, size = 13)
                Btn(tx("▶ Empezar entrenamiento", "▶ Start workout"), Modifier.fillMaxWidth().height(56.dp), primary = true, enabled = day.items.isNotEmpty()) { startRoutine(routine, next.second) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(tx("Entreno libre", "Empty workout"), Modifier.weight(1f)) { startEmpty() }
                    Btn(tx("Otro día", "Another day"), Modifier.weight(1f)) { Nav.tab("entrenar/rutinas") }
                }
            } else {
                Txt(tx("Elige una rutina o empieza un entreno libre.", "Pick a routine or start an empty workout."))
                Btn(tx("▶ Empezar entrenamiento", "▶ Start workout"), Modifier.fillMaxWidth().height(56.dp), primary = true) { startEmpty() }
                Btn(tx("Ver rutinas", "See routines"), Modifier.fillMaxWidth()) { Nav.tab("entrenar/rutinas") }
            }
        }

        // Semana: días entrenados y planificados.
        val planned = next?.first?.weekdays.orEmpty()
        val trained = week.map { localDate(it.start) }.toSet()
        Box2(onClick = { Nav.tab("progreso/general") }) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayLetters().forEachIndexed { n, letter ->
                    val d = ws.plusDays(n.toLong())
                    val did = d in trained
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt(letter, dim = d != today, bold = d == today, size = 11)
                        Box(
                            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(if (did) pal().done else pal().field)
                                .border(1.dp, if (n in planned && !did) pal().accent else Color.Transparent, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Txt(if (did) "✓" else "${d.dayOfMonth}", size = 13, color = if (did) Color.White else null) }
                    }
                }
            }
            Txt(tx("${week.size} entrenos · ${dur(sums.sumOf { it.duration })} · ${wt(sums.sumOf { it.volume }, 0)} · racha ${streak(st.workouts)} sem.", "${week.size} workouts · ${dur(sums.sumOf { it.duration })} · ${wt(sums.sumOf { it.volume }, 0)} · ${streak(st.workouts)} wk streak"), dim = true, size = 12)
        }

        if (st.workouts.isEmpty()) Section(tx("Primeros pasos", "Getting started")) {
            Txt(tx("Elige una rutina, anota tu peso corporal y entrena: las estadísticas salen solo de lo que registres.", "Pick a routine, log your body weight and train: stats come only from what you record."), size = 14)
            Btn(tx("Anotar peso corporal", "Log body weight"), Modifier.fillMaxWidth()) { Nav.tab("progreso/cuerpo") }
        }
        val last = st.workouts.firstOrNull()
        if (last != null) {
            val s = summary(last, st.map)
            Box2(onClick = { Nav.go("workout/${last.id}") }) {
                Txt(tx("Último entrenamiento ›", "Last workout ›"), dim = true, size = 12)
                Txt(last.name, bold = true, size = 16)
                Txt(tx("${date(last.start)} · ${dur(s.duration)} · ${s.sets} series · ${wt(s.volume, 0)}", "${date(last.start)} · ${dur(s.duration)} · ${s.sets} sets · ${wt(s.volume, 0)}"), dim = true, size = 13)
            }
        }
        if (prs.isNotEmpty()) Box2(onClick = { Nav.tab("progreso/records") }) {
            Txt(tx("Récords recientes ›", "Recent records ›"), dim = true, size = 12)
            prs.forEach { (ex, p) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(pal().record))
                    Txt("${ex.name} · ${if (p.kind == "reps") num(p.value) + " reps" else wt(p.value)}", size = 14)
                }
            }
        }
        if (main != null) Section(tx("Fuerza · ${main.name} (1RM est.)", "Strength · ${main.name} (est. 1RM)")) {
            Chart(sessions(st.workouts, main, st.settings.formula).takeLast(20).map { Point(date(it.date), toDisp(it.e1rm)) }) { "${num(it)} ${st.settings.unit}" }
        }
        if (gl.isNotEmpty()) Section(tx("Objetivos", "Goals")) { gl.forEach { BarRow(it.label, it.value, it.max, it.right) } }
    }
}
