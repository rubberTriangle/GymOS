package com.rubbertriangle.gymos.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

private fun carry(s: SetEntry) = SetEntry(type = s.type, weight = s.weight, reps = s.reps, seconds = s.seconds, meters = s.meters)

/** history debe venir ordenado del más reciente al más antiguo. */
fun lastSets(history: List<Workout>, exId: String): List<SetEntry> =
    history.firstOrNull { w -> w.exercises.any { e -> e.exId == exId && e.sets.any { it.done } } }
        ?.exercises?.filter { it.exId == exId }?.flatMap { it.sets }?.filter { it.done }.orEmpty()

fun newExercise(history: List<Workout>, ex: Exercise, formula: String, target: Target? = null, group: String? = null, deload: Boolean = false): WorkoutExercise {
    val prev = lastSets(history, ex.id)
    val sets = if (target != null) {
        val adv = if (sessions(history, ex, formula).isNotEmpty()) advise(history, ex, formula, target) else null
        var weight = adv?.weight ?: target.weight
        val inc = ex.increment?.takeIf { it > 0 } ?: 2.5
        if (deload && weight != null) weight = (weight * 0.9 / inc).roundToLong() * inc
        val count = if (deload) max(1, ceil(target.sets * 0.6).toInt()) else target.sets
        prev.filter { it.type == "warmup" }.map(::carry) + List(count) {
            SetEntry(weight = weight, reps = if (ex.measure == "reps") adv?.reps ?: target.min else null, seconds = if (ex.measure == "time") target.min else null)
        }
    } else if (prev.isNotEmpty()) prev.map(::carry) else listOf(SetEntry())
    return WorkoutExercise(exId = ex.id, sets = sets, target = target, group = group)
}

fun isDeload(r: Routine, now: Long = System.currentTimeMillis()) =
    r.deload && r.startedAt != null && r.mesoWeeks > 0 && ((now - r.startedAt.toLong()) / 604_800_000L) % r.mesoWeeks == (r.mesoWeeks - 1).toLong()

fun fromRoutine(r: Routine, di: Int, history: List<Workout>, map: ExMap, formula: String, bodyweight: Double?): Workout {
    val d = r.days[di]; val deload = isDeload(r)
    return Workout(uid(), "${r.name} · ${d.name}${if (deload) tx(" (descarga)", " (deload)") else ""}", System.currentTimeMillis().toDouble(),
        routineId = r.id, dayIndex = di, bodyweight = bodyweight,
        exercises = d.items.mapNotNull { i -> map[i.exId]?.let { newExercise(history, it, formula, i.target(), i.group, deload) } })
}
fun repeatOf(w: Workout, bodyweight: Double?) = Workout(uid(), w.name, System.currentTimeMillis().toDouble(), bodyweight = bodyweight,
    exercises = w.exercises.map { e -> e.copy(id = uid(), sets = e.sets.map(::carry)) })

fun nextDay(routines: List<Routine>, activeId: String?, history: List<Workout>): Pair<Routine, Int>? {
    val r = routines.firstOrNull { it.id == activeId } ?: return null
    if (r.days.isEmpty()) return null
    val last = history.firstOrNull { it.routineId == r.id }?.dayIndex
    return r to (if (last != null) (last + 1) % r.days.size else 0)
}

/** Une el ejercicio i con el siguiente (superserie/circuito) o los separa. */
fun toggleLink(list: List<WorkoutExercise>, i: Int): List<WorkoutExercise> {
    val cur = list[i]; val next = list[i + 1]
    if (cur.group != null && cur.group == next.group) {
        val g = uid()
        return list.mapIndexed { k, e -> if (k > i && e.group == cur.group) e.copy(group = g) else e }
    }
    val g = cur.group ?: uid()
    return list.mapIndexed { k, e -> if (k == i || k == i + 1 || (next.group != null && e.group == next.group)) e.copy(group = g) else e }
}

fun csv(history: List<Workout>, map: ExMap): String {
    fun q(v: Any?): String {
        var s = v?.toString() ?: ""
        if (s.isNotEmpty() && s[0] in "=+-@") s = "'$s"
        return "\"" + s.replace("\"", "\"\"") + "\""
    }
    val out = StringBuilder(tx("\uFEFFfecha,entrenamiento,ejercicio,serie,tipo,peso_kg,reps,segundos,metros,rpe,rir,descanso_s,volumen_kg,notas\n", "\uFEFFdate,workout,exercise,set,type,weight_kg,reps,seconds,meters,rpe,rir,rest_s,volume_kg,notes\n"))
    for (w in history.sortedBy { it.start }) for (e in w.exercises) {
        val ex = map[e.exId]
        e.sets.forEachIndexed { i, s ->
            out.appendLine(listOf(java.time.Instant.ofEpochMilli(w.start.toLong()), w.name, ex?.name ?: e.exId, i + 1, s.type, s.weight, s.reps, s.seconds, s.meters, s.rpe, s.rir, s.rest, ex?.let { setVolume(it, s, w.bodyweight) } ?: 0, e.notes).joinToString(",") { q(it) })
        }
    }
    return out.toString()
}
