package com.rubbertriangle.gymos.domain

import kotlin.math.roundToInt

/** Estimación: unos 40 s por serie más su descanso. */
fun estimatedMinutes(items: List<RoutineItem>, defaultRest: Double): Int =
    (items.sumOf { it.sets * (40.0 + (it.rest ?: defaultRest)) } / 60).roundToInt()

/** Semana del mesociclo en curso (desde 1) o null si la rutina no se ha activado. */
fun mesoWeek(r: Routine, now: Long = System.currentTimeMillis()): Int? {
    val start = r.startedAt ?: return null
    if (r.mesoWeeks <= 0) return null
    return (((now - start.toLong()) / 604_800_000L) % r.mesoWeeks).toInt() + 1
}

/** Mueve un elemento. Las superseries que dejan de ser contiguas se separan. */
fun <T> reorder(list: List<T>, from: Int, to: Int, group: (T) -> String?, withGroup: (T, String?) -> T): List<T> {
    if (from !in list.indices || to !in list.indices || from == to) return list
    val a = list.toMutableList()
    a.add(to, a.removeAt(from))
    return a.mapIndexed { i, item ->
        val g = group(item)
        val linked = g != null && ((i > 0 && group(a[i - 1]) == g) || (i < a.lastIndex && group(a[i + 1]) == g))
        if (g != null && !linked) withGroup(item, null) else item
    }
}
