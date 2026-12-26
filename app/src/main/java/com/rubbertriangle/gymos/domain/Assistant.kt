package com.rubbertriangle.gymos.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

val QUESTIONS get() = if (Lang.en) listOf("How much have I progressed on bench press?", "How many chest sets have I done this week?", "Which muscle have I trained least?", "What is my best 10RM in squat?", "How much volume have I moved this month?", "What weight should I use in my next bench press session?", "What are my best records?", "Am I progressing on back?", "Which exercises have I not trained for longest?") else listOf("¿Cuánto he progresado en press banca?", "¿Cuántas series de pecho he hecho esta semana?", "¿Qué músculo he entrenado menos?", "¿Cuál es mi mejor 10RM en sentadilla?", "¿Cuánto volumen he movido este mes?", "¿Qué peso uso en mi próxima sesión de press banca?", "¿Cuáles son mis mejores marcas?", "¿Estoy progresando en espalda?", "¿Qué ejercicios llevo más tiempo sin entrenar?")

/** Asistente local por reglas; se puede sustituir por una API de IA con la misma firma. */
fun answer(q: String, h: List<Workout>, map: ExMap, formula: String, wt: (Double) -> String): String {
    if (h.isEmpty()) return tx("Todavía no hay entrenamientos registrados.", "No workouts logged yet.")
    val t = plain(q)
    val ex = map.values.filter { plain(it.name) in t }.maxByOrNull { it.name.length }
    val muscle = MUSCLES.firstOrNull { plain(it) in t || (Lang.en && plain(tv(it)) in t) }
    val used = h.flatMap { w -> w.exercises.map { it.exId } }.distinct().mapNotNull { map[it] }
    val today = LocalDate.now()
    fun pct(a: Double, b: Double) = String.format("%.1f", if (a > 0) (b / a - 1) * 100 else 0.0)
    if ("sin entrenar" in t || "mas tiempo" in t || "longest" in t || "not trained" in t)
        return used.mapNotNull { e -> sessions(h, e, formula).lastOrNull()?.let { e to it.date } }.sortedBy { it.second }.take(5)
            .joinToString("\n") { tx("${it.first.name}: hace ${ChronoUnit.DAYS.between(localDate(it.second), today)} días", "${it.first.name}: ${ChronoUnit.DAYS.between(localDate(it.second), today)} days ago") }
    if ("menos" in t || "least" in t) {
        val s = muscleStats(h.filter { localDate(it.start) > today.minusDays(30) }, map)
        return tx("Menos series en los últimos 30 días (registrado):\n", "Fewest sets in the last 30 days (logged):\n") + MUSCLES.map { it to (s[it]?.sets ?: 0.0) }.sortedBy { it.second }.take(5).joinToString("\n") { "${tv(it.first)}: ${it.second}" }
    }
    val rm = Regex("(\\d+)\\s*rm").find(t)?.groupValues?.get(1)?.toIntOrNull()
    if (ex != null) {
        val ss = sessions(h, ex, formula)
        if (ss.isEmpty()) return tx("No hay series registradas de ${ex.name}.", "No sets logged for ${ex.name}.")
        if (rm != null && rm in 1..20) {
            val real = ss.flatMap { s -> s.sets.filter { (it.reps ?: 0.0) >= rm }.map { load(ex, it, s.workout.bodyweight) } }.maxOrNull() ?: 0.0
            val one = ss.maxOf { it.e1rm }
            return tx("${ex.name}\nReal (registrado, ≥$rm reps): ${if (real > 0) wt(real) else "sin series suficientes"}\nEstimado ($formula): ${if (one > 0) wt(nrm(one, rm, formula)) else "—"}", "${ex.name}\nActual (logged, ≥$rm reps): ${if (real > 0) wt(real) else "not enough sets"}\nEstimated ($formula): ${if (one > 0) wt(nrm(one, rm, formula)) else "—"}")
        }
        if (("peso" in t && ("proxim" in t || "usar" in t || "uso" in t)) || ("weight" in t && ("next" in t || "use" in t)))
            return tx("Última sesión (registrado): ", "Last session (logged): ") + ss.last().sets.joinToString(", ") { "${wt(it.weight ?: 0.0)}×${it.reps ?: it.seconds ?: it.meters}" } + tx(".\nAbre el entreno desde una rutina para ver la sugerencia según tu objetivo.", ".\nStart the workout from a routine to see the suggestion for your goal.")
        return tx("${ex.name}: ${ss.size} sesiones\nMejor peso registrado: ${wt(ss.maxOf { it.maxLoad })}\n1RM estimado: ${wt(ss.first().e1rm)} → ${wt(ss.last().e1rm)} (${pct(ss.first().e1rm, ss.last().e1rm)} %)", "${ex.name}: ${ss.size} sessions\nBest logged weight: ${wt(ss.maxOf { it.maxLoad })}\nEstimated 1RM: ${wt(ss.first().e1rm)} → ${wt(ss.last().e1rm)} (${pct(ss.first().e1rm, ss.last().e1rm)} %)")
    }
    if (muscle != null) {
        val names = if (muscle == "Espalda") listOf("Espalda", "Dorsales") else listOf(muscle)
        if ("progres" in t) return used.filter { it.primary in names }.joinToString("\n") { e ->
            val s = sessions(h, e, formula)
            if (s.size < 2 || s.first().e1rm <= 0) tx("${e.name}: faltan datos", "${e.name}: not enough data") else tx("${e.name}: ${pct(s.first().e1rm, s.last().e1rm)} % (1RM estimado)", "${e.name}: ${pct(s.first().e1rm, s.last().e1rm)} % (estimated 1RM)")
        }.ifEmpty { tx("No has entrenado $muscle.", "You haven't trained ${tv(muscle)}.") }
        val s = muscleStats(h.filter { !localDate(it.start).isBefore(weekStart(today)) }, map)
        return tx("Esta semana: ${names.sumOf { s[it]?.sets ?: 0.0 }} series de ${muscle.lowercase()} (secundarias cuentan 0,5).", "This week: ${names.sumOf { s[it]?.sets ?: 0.0 }} sets for ${tv(muscle).lowercase()} (secondary counts 0.5).")
    }
    if ("volumen" in t || "volume" in t) return tx("Este mes (registrado): ", "This month (logged): ") + "${wt(h.filter { !localDate(it.start).isBefore(today.withDayOfMonth(1)) }.sumOf { summary(it, map).volume })}."
    if ("marca" in t || "record" in t || "best" in t) return used.mapNotNull { e ->
        val s = sessions(h, e, formula); val l = s.maxOfOrNull { it.maxLoad } ?: 0.0
        if (l > 0) Triple(e, l, s.maxOf { it.e1rm }) else null
    }.sortedByDescending { it.second }.take(10).joinToString("\n") { "${it.first.name}: ${wt(it.second)} ${tx("real", "actual")} · 1RM est. ${wt(it.third)}" }.ifEmpty { tx("Aún no hay marcas con peso.", "No weighted marks yet.") }
    return tx("No entiendo esa pregunta. Prueba con una de las sugeridas e incluye el nombre exacto del ejercicio.", "I don't understand that question. Try a suggested one and include the exact exercise name.")
}
