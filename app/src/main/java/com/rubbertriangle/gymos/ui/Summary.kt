package com.rubbertriangle.gymos.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Resumen de un entrenamiento guardado. */
@Composable
fun WorkoutDetail(id: String) {
    val st = Repo.state
    val context = LocalContext.current
    val w = st.workouts.firstOrNull { it.id == id }
    var editing by remember(id) { mutableStateOf(false) }
    var other by remember(id) { mutableStateOf("") }
    var menu by remember(id) { mutableStateOf(false) }
    var comparing by remember(id) { mutableStateOf(false) }
    var showRecords by remember(id) { mutableStateOf(false) }
    var detailed by remember(id) { mutableStateOf(setOf<String>()) }
    Screen {
        Row {
            Spacer(Modifier.weight(1f))
            Txt(tx("Cerrar", "Close"), Modifier.clickable { Nav.back() }.padding(8.dp), bold = true, color = pal().accentInk)
        }
        if (w == null) { Empty(tx("Entrenamiento no encontrado.", "Workout not found.")); return@Screen }
        val s = summary(w, st.map)
        val start = Instant.ofEpochMilli(w.start.toLong()).atZone(ZoneId.systemDefault())
        val hour = DateTimeFormatter.ofPattern("HH:mm")
        val prs = w.exercises.mapNotNull { st.map[it.exId] }.distinct().flatMap { ex ->
            records(st.workouts, ex, st.settings.formula).filter { it.workoutId == w.id && it.prev != null }.map { "${ex.name}: ${PR_NAMES[it.kind]}" }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt(w.name, Modifier.weight(1f), bold = true, size = 28)
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(pal().card).clickable { menu = true }.padding(horizontal = 14.dp, vertical = 8.dp)) { Txt("•••", bold = true, color = pal().accentInk) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("${date(w.start)}, ${start.format(hour)} · ${dur(s.duration)}", dim = true, size = 14)
                Txt(tx("${wt(s.volume, 0)} · ${s.sets} series · ${num(s.reps, 0)} reps", "${wt(s.volume, 0)} · ${s.sets} sets · ${num(s.reps, 0)} reps"), dim = true, size = 13)
                if (prs.isNotEmpty()) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(pal().record).clickable { showRecords = true }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Txt(tx("★ ${prs.size} récords", "★ ${prs.size} records"), bold = true, color = Color(0xFF111318))
                }
            }
            val worked = muscleStats(listOf(w), st.map)
            val top = worked.values.maxOfOrNull { it.sets } ?: 1.0
            BodyFigures(worked.mapValues { (_, v) -> (v.sets / top).toFloat() }, Modifier.width(104.dp))
        }
        val save: (Workout) -> Unit = { Repo.saveWorkout(it) }
        if (!editing) {
            Box2 {
                w.exercises.forEach { e ->
                    val ex = st.map[e.exId]
                    val sets = e.sets.filter { it.done }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(contentAlignment = Alignment.BottomCenter) {
                            Thumb(e.exId, ex?.name ?: "?")
                            if (sets.isNotEmpty()) Txt("✓", bold = true, size = 24, color = pal().done)
                        }
                        Column(Modifier.weight(1f)) {
                            Txt(ex?.name ?: "—", bold = true)
                            val reps = sets.mapNotNull { it.reps }.distinct()
                            Txt("${ex?.let { tv(it.equipment) } ?: ""} · ${sets.size}${if (reps.size == 1) "×${num(reps[0])} reps" else " " + tx("series", "sets")}", dim = true, size = 13)
                        }
                    }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal().field).clickable { detailed = if (e.id in detailed) detailed - e.id else detailed + e.id }.padding(8.dp)) {
                        Row { listOf("#", st.settings.unit.uppercase(), when (ex?.measure) { "time" -> tx("SEG", "SEC"); "distance" -> tx("M", "M"); else -> "REPS" }, "RIR", "10RM").forEach { Txt(it, Modifier.weight(1f), dim = true, size = 11, align = TextAlign.Center) } }
                        sets.forEachIndexed { n, x ->
                            val value = x.reps ?: x.seconds ?: x.meters
                            val reps = x.reps
                            val one = if (ex != null && reps != null) e1rm(load(ex, x, w.bodyweight), reps, st.settings.formula) else 0.0
                            Row {
                                listOf(if (x.type == "warmup") "C" else "${n + 1}", x.weight?.let { num(toDisp(it)) } ?: "–", value?.let { num(it) } ?: "–", x.rir?.let { num(it) } ?: "–", if (one > 0) num(toDisp(nrm(one, 10, st.settings.formula))) else "–")
                                    .forEach { Txt(it, Modifier.weight(1f), size = 13, align = TextAlign.Center) }
                            }
                            if (e.id in detailed) {
                                val extra = listOfNotNull(if (x.type == "normal") null else SET_TYPES[x.type], x.rpe?.let { "RPE ${num(it)}" }, x.rest?.let { "⏱ ${num(it)} s" }, x.tempo?.takeIf { it.isNotBlank() }?.let { "Tempo $it" }).joinToString(" · ")
                                if (extra.isNotEmpty()) Txt(extra, Modifier.fillMaxWidth(), dim = true, size = 11, align = TextAlign.Center)
                            }
                        }
                    }
                    e.notes?.takeIf { it.isNotBlank() }?.let { Txt("✎ $it", dim = true, size = 13) }
                }
            }
        } else {
            Input(w.name, { save(w.copy(name = it)) }, label = tx("Nombre", "Name"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateButton(tx("Fecha", "Date"), start.toLocalDate(), Modifier.weight(1f)) { d ->
                    val t = d.atTime(start.toLocalTime()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli().toDouble()
                    save(w.copy(start = t, end = t + s.duration * 1000))
                }
                Btn(tx("Hora: ${start.format(hour)}", "Time: ${start.format(hour)}"), Modifier.weight(1f)) {
                    TimePickerDialog(context, { _, h, m ->
                        val t = start.withHour(h).withMinute(m).toInstant().toEpochMilli().toDouble()
                        save(w.copy(start = t, end = t + s.duration * 1000))
                    }, start.hour, start.minute, true).show()
                }
            }
            NumField(kotlin.math.round(s.duration / 60), { if (it != null) save(w.copy(end = w.start + it * 60000)) }, label = tx("Duración (min)", "Duration (min)"), max = 1000.0)
            Txt(tx("Marca ✓ las series que añadas: solo las marcadas cuentan.", "Check ✓ the sets you add: only checked sets count."), dim = true, size = 13)
            Editor(w, live = false, onChange = save)
            Btn(tx("Terminar edición", "Finish editing"), Modifier.fillMaxWidth(), primary = true) { editing = false }
        }
        Feelings(w, save)
    }
    if (w == null) return
    if (menu) Panel(w.name, { menu = false }) {
        MenuItem(if (editing) tx("Terminar edición", "Finish editing") else tx("Editar", "Edit")) { menu = false; editing = !editing }
        MenuItem(tx("Repetir hoy", "Repeat today")) { menu = false; repeatWorkout(w) }
        MenuItem(tx("Duplicar", "Duplicate")) {
            menu = false
            val copy = w.copy(id = uid(), name = w.name + tx(" (copia)", " (copy)"), exercises = w.exercises.map { it.copy(id = uid()) })
            Repo.saveWorkout(copy); Nav.replace("workout/${copy.id}")
        }
        MenuItem(tx("Comparar con otro", "Compare with another")) { menu = false; comparing = true }
        MenuItem(tx("Eliminar", "Delete"), danger = true) { menu = false; Confirm.ask(tx("¿Eliminar este entrenamiento? Sus récords se recalcularán.", "Delete this workout? Records will be recalculated.")) { Repo.delete("workout", w.id); Nav.back() } }
    }
    if (showRecords) Panel(tx("Récords conseguidos", "Records achieved"), { showRecords = false }) {
        w.exercises.mapNotNull { st.map[it.exId] }.distinct().forEach { ex ->
            records(st.workouts, ex, st.settings.formula).filter { it.workoutId == w.id && it.prev != null }.forEach { Txt("🏆 ${ex.name}: ${PR_NAMES[it.kind]}", size = 14) }
        }
    }
    if (comparing) Panel(tx("Comparar con otro", "Compare with another"), { comparing = false }) {
        val s = summary(w, st.map)
        Drop(other, listOf("" to tx("Elige un entrenamiento", "Pick a workout")) + st.workouts.filter { it.id != w.id }.take(100).map { it.id to "${date(it.start)} · ${it.name}" }) { other = it }
        val o = st.workouts.firstOrNull { it.id == other }
        if (o != null) {
            val os = summary(o, st.map)
            TableRow(tx("Métrica", "Metric"), tx("Este", "This"), tx("Otro", "Other"), header = true)
            TableRow(tx("Duración", "Duration"), dur(s.duration), dur(os.duration))
            TableRow(tx("Volumen", "Volume"), wt(s.volume, 0), wt(os.volume, 0))
            TableRow(tx("Series", "Sets"), "${s.sets}", "${os.sets}")
            TableRow("Reps", num(s.reps, 0), num(os.reps, 0))
            (w.exercises + o.exercises).map { it.exId }.distinct().mapNotNull { st.map[it] }.forEach { ex ->
                val a = sessions(listOf(w), ex, st.settings.formula).firstOrNull()
                val b = sessions(listOf(o), ex, st.settings.formula).firstOrNull()
                TableRow(tx("${ex.name} (volumen)", "${ex.name} (volume)"), a?.let { wt(it.volume, 0) } ?: "—", b?.let { wt(it.volume, 0) } ?: "—")
            }
        }
    }
}
