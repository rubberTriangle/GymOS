package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import kotlin.math.roundToInt

private val WD get() = dayLetters()

@Composable
fun TrainScreen(tab: String) {
    val st = Repo.state
    val active = st.active
    if (tab == "empezar" && active != null) { LiveWorkout(active); return }
    var editing by remember { mutableStateOf<Pair<Routine, Int>?>(null) }
    Screen {
        Chips(listOf("empezar" to tx("Empezar", "Start"), "rutinas" to tx("Rutinas", "Routines"), "herramientas" to tx("Herramientas", "Tools")), tab) { Nav.tab(if (it == "empezar") "entrenar" else "entrenar/$it") }
        if (tab == "herramientas") { Tools(); return@Screen }
        if (tab == "empezar") {
            Btn(tx("+ Entrenamiento libre", "+ Empty workout"), Modifier.fillMaxWidth().height(64.dp), primary = true) { startEmpty() }
            Stopwatch(tx("Isométrico", "Isometric"), countdown = true)
            Stopwatch(tx("Cronómetro", "Stopwatch"))
        }
        if (st.routines.isEmpty()) Empty(tx("No tienes rutinas. Crea una o parte de una plantilla.", "No routines yet. Create one or start from a template."))
        st.routines.forEach { r -> RoutineCard(r, manage = tab == "rutinas", onOpen = { editing = r to it }) }
        if (tab == "rutinas") Section(tx("Plantillas", "Templates")) {
            Grid(TEMPLATES, 2) { t, m ->
                Btn(tv(t.name), m) {
                    val r = t.routine()
                    Repo.saveRoutine(r)
                    if (st.settings.activeRoutine == null) Repo.saveSettings { it.copy(activeRoutine = r.id) }
                }
            }
            Btn(tx("Crear desde cero", "Create from scratch"), Modifier.fillMaxWidth(), primary = true) {
                editing = Routine(uid(), tx("Mi rutina", "My routine"), st.settings.goal, listOf(RoutineDay(tx("Día 1", "Day 1"))), listOf(0, 2, 4), 5, true, System.currentTimeMillis().toDouble()) to 0
            }
        }
    }
    editing?.let { (routine, day) -> PlanEditor(routine, day) { editing = null } }
}

@Composable
private fun RoutineCard(r: Routine, manage: Boolean, onOpen: (Int) -> Unit) {
    val st = Repo.state
    val isActive = st.settings.activeRoutine == r.id
    Box2(highlight = isActive) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(r.name, bold = true, size = 18)
                val week = mesoWeek(r)?.takeIf { isActive }?.let { tx(" · semana $it de ${r.mesoWeeks}", " · week $it of ${r.mesoWeeks}") } ?: ""
                Txt("${tv(r.goal)} · ${r.weekdays.sorted().mapNotNull { WD.getOrNull(it) }.joinToString(" ")}$week${if (isDeload(r)) tx(" · DESCARGA", " · DELOAD") else ""}", dim = true, size = 12)
            }
            if (isActive) Txt(tx("ACTIVA", "ACTIVE"), bold = true, size = 12, color = pal().accentInk)
            else Btn(tx("Activar", "Activate")) {
                Repo.saveSettings { it.copy(activeRoutine = r.id) }
                Repo.saveRoutine(r.copy(startedAt = System.currentTimeMillis().toDouble()))
            }
        }
        r.days.forEachIndexed { i, d ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).clickable { onOpen(i) }.padding(vertical = 4.dp)) {
                    Txt("${d.name} ›", bold = true)
                    Txt(tx("${d.items.size} ejercicios · ${d.items.sumOf { it.sets }} series · ~${estimatedMinutes(d.items, st.settings.rest)} min", "${d.items.size} exercises · ${d.items.sumOf { it.sets }} sets · ~${estimatedMinutes(d.items, st.settings.rest)} min"), dim = true, size = 12)
                }
                Btn(tx("▶ Empezar", "▶ Start"), primary = isActive, enabled = d.items.isNotEmpty()) { startRoutine(r, i) }
            }
        }
        if (manage) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Btn(tx("Editar", "Edit"), Modifier.weight(1f)) { onOpen(0) }
            Btn(tx("Duplicar", "Duplicate"), Modifier.weight(1f)) { Repo.saveRoutine(r.copy(id = uid(), name = r.name + tx(" (copia)", " (copy)"))) }
            Btn(tx("Eliminar", "Delete"), Modifier.weight(1f), danger = true) { Confirm.ask(tx("¿Eliminar la rutina ${r.name}?", "Delete the routine ${r.name}?")) { Repo.delete("routine", r.id) } }
        }
    }
}

