package com.rubbertriangle.gymos.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlin.math.max
import kotlin.math.roundToLong

typealias ExMap = Map<String, Exercise>

fun e1rm(w: Double, r: Double, formula: String): Double = when {
    w <= 0 || r < 1 || r > 20 -> 0.0
    r == 1.0 -> w
    formula == "epley" -> w * (1 + r / 30)
    else -> w * 36 / (37 - r)
}
fun nrm(one: Double, n: Int, formula: String): Double = if (n == 1) one else if (formula == "epley") one / (1 + n / 30.0) else one * (37 - n) / 36
fun working(s: SetEntry) = s.done && s.type != "warmup"
/** Carga real en kg de una serie. */
fun load(ex: Exercise, s: SetEntry, bw: Double?): Double {
    val w = s.weight ?: 0.0
    return when (ex.mode) {
        "bodyweight" -> (bw ?: 0.0) + w
        "assisted" -> if (bw != null && bw > 0) max(0.0, bw - w) else 0.0
        else -> w
    }
}
fun totalReps(ex: Exercise, s: SetEntry) = if (ex.measure == "reps") (s.reps ?: 0.0) * (if (ex.unilateral) 2 else 1) else 0.0
fun setVolume(ex: Exercise, s: SetEntry, bw: Double?) =
    if (ex.measure != "reps") 0.0 else load(ex, s, bw) * totalReps(ex, s) * (if (ex.mode == "perHand" && !ex.unilateral) 2 else 1)

data class Summary(val volume: Double, val sets: Int, val reps: Double, val seconds: Double, val duration: Double)
fun summary(w: Workout, map: ExMap, now: Long = System.currentTimeMillis()): Summary {
    var volume = 0.0; var sets = 0; var reps = 0.0; var seconds = 0.0
    for (we in w.exercises) {
        val ex = map[we.exId] ?: continue
        for (s in we.sets.filter(::working)) { sets++; volume += setVolume(ex, s, w.bodyweight); reps += totalReps(ex, s); seconds += s.seconds ?: 0.0 }
    }
    return Summary(volume, sets, reps, seconds, max(0.0, ((w.end ?: now.toDouble()) - w.start) / 1000))
}

data class Session(val workout: Workout, val date: Double, val sets: List<SetEntry>, val volume: Double, val reps: Double, val e1rm: Double, val maxLoad: Double, val avgLoad: Double, val seconds: Double)
fun sessions(history: List<Workout>, ex: Exercise, formula: String): List<Session> = history.sortedBy { it.start }.mapNotNull { w ->
    val sets = w.exercises.filter { it.exId == ex.id }.flatMap { it.sets }.filter(::working)
    if (sets.isEmpty()) return@mapNotNull null
    val bw = w.bodyweight
    Session(w, w.start, sets,
        volume = sets.sumOf { setVolume(ex, it, bw) }, reps = sets.sumOf { totalReps(ex, it) },
        e1rm = if (ex.measure == "reps") sets.maxOf { e1rm(load(ex, it, bw), it.reps ?: 0.0, formula) } else 0.0,
        maxLoad = sets.maxOf { if ((it.reps ?: 1.0) > 0) load(ex, it, bw) else 0.0 },
        avgLoad = sets.sumOf { load(ex, it, bw) } / sets.size, seconds = sets.sumOf { it.seconds ?: 0.0 })
}

val PR_NAMES get() = mapOf("weight" to tx("Mayor peso", "Heaviest weight"), "reps" to tx("Más reps con este peso", "Most reps at this weight"), "e1rm" to tx("Mayor 1RM estimado", "Best estimated 1RM"), "setVolume" to tx("Mayor volumen en una serie", "Best set volume"), "sessionVolume" to tx("Mayor volumen en sesión", "Best session volume"), "sessionSets" to tx("Más series en sesión", "Most sets in a session"), "time" to tx("Mayor tiempo", "Longest time"), "distance" to tx("Mayor distancia", "Longest distance"))
data class PR(val kind: String, val exId: String, val workoutId: String, val date: Double, val value: Double, val prev: Double?, val weight: Double? = null, val reps: Double? = null, val formula: String? = null)
/** Los récords no se guardan: se reconstruyen desde el historial de series. */
fun records(history: List<Workout>, ex: Exercise, formula: String): List<PR> {
    val out = mutableListOf<PR>()
    val best = HashMap<String, Double>()
    for (se in sessions(history, ex, formula)) {
        val cand = LinkedHashMap<String, PR>()
        val bw = se.workout.bodyweight
        fun put(key: String, kind: String, value: Double, s: SetEntry? = null) {
            if (value <= 0 || value <= (cand[key]?.value ?: best[key] ?: 0.0) + 1e-9) return
            cand[key] = PR(kind, ex.id, se.workout.id, se.date, value, best[key], s?.let { load(ex, it, bw) }, s?.reps, if (kind == "e1rm") formula else null)
        }
        for (s in se.sets) {
            val l = load(ex, s, bw); val r = s.reps ?: 0.0
            when (ex.measure) {
                "reps" -> {
                    if (r > 0) { put("weight", "weight", l, s); put("reps@$l", "reps", r, s) }
                    put("e1rm", "e1rm", e1rm(l, r, formula), s); put("setVolume", "setVolume", setVolume(ex, s, bw), s)
                }
                "time" -> put("time", "time", s.seconds ?: 0.0, s)
                else -> put("distance", "distance", s.meters ?: 0.0, s)
            }
        }
        put("sessionVolume", "sessionVolume", se.volume); put("sessionSets", "sessionSets", se.sets.size.toDouble())
        for ((k, pr) in cand) { out.add(pr); best[k] = pr.value }
    }
    return out
}

data class Advice(val action: String, val weight: Double? = null, val reps: Double? = null, val why: String)
private fun roundTo(v: Double, step: Double) = (v / step).roundToLong() * step
private fun n(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
fun advise(history: List<Workout>, ex: Exercise, formula: String, t: Target): Advice {
    val ss = sessions(history, ex, formula)
    val last = ss.lastOrNull() ?: return Advice("inicio", t.weight, t.min, tx("Sin historial: elige un peso cómodo que te deje 2–3 RIR.", "No history: pick a comfortable weight that leaves 2–3 RIR."))
    val inc = ex.increment?.takeIf { it > 0 } ?: 2.5
    val top = last.sets.maxOf { it.weight ?: 0.0 }
    val main = last.sets.filter { (it.weight ?: 0.0) == top }
    val reps = main.map { it.reps ?: 0.0 }
    val assisted = ex.mode == "assisted"
    val up = if (assisted) max(0.0, top - inc) else top + inc
    val down = if (assisted) top + inc else max(0.0, top - inc)
    if (ex.measure != "reps") return Advice("mantener", top.takeIf { it > 0 }, why = tx("Intenta superar el tiempo o la distancia de la última sesión.", "Try to beat last session's time or distance."))
    val recent = ss.takeLast(4)
    if (recent.size == 4 && recent[0].e1rm > 0 && recent.drop(1).maxOf { it.e1rm } <= recent[0].e1rm)
        return Advice("descarga", roundTo(top * 0.9, inc), t.min, tx("Tres sesiones seguidas sin mejorar el 1RM estimado: descarga (~10 % menos) y vuelve a subir.", "Three sessions without improving estimated 1RM: deload (~10 % less) and build back up."))
    val rirs = main.mapNotNull { s -> s.rir ?: s.rpe?.let { 10 - it } }
    val rir = if (rirs.isEmpty()) null else rirs.average()
    if ((t.method == "percent" || t.method == "undulating") && last.e1rm > 0) {
        val (p, r) = if (t.method == "undulating") listOf(0.82 to 5.0, 0.72 to 9.0, 0.64 to 13.0)[ss.size % 3] else ((t.pct ?: 75.0) / 100 to t.min)
        return Advice("mantener", roundTo(last.e1rm * p, inc), r, tx("${(p * 100).roundToLong()} % de tu 1RM estimado.", "${(p * 100).roundToLong()} % of your estimated 1RM."))
    }
    if (t.method == "rir" && rir != null && t.rir != null) {
        if (rir >= t.rir + 1) return Advice("subir", up, t.min, tx("Te sobraron repeticiones (objetivo RIR ${n(t.rir)}).", "You had reps to spare (target RIR ${n(t.rir)})."))
        if (rir < t.rir - 1) return Advice("bajar", down, t.min, tx("Fuiste más al límite de lo previsto.", "You went closer to failure than planned."))
        return Advice("mantener", top, minOf(t.max, reps.min() + 1), tx("El esfuerzo está en el objetivo.", "Effort is on target."))
    }
    val enough = main.size >= t.sets
    val goal = if (t.method == "linear") t.min else t.max
    val list = reps.joinToString(", ") { n(it) }
    if (enough && reps.all { it >= goal } && (t.rir == null || rir == null || rir >= t.rir - 0.5)) return Advice("subir", up, t.min, tx("Completaste $list reps (objetivo ${t.sets}×${n(goal)}).", "You did $list reps (target ${t.sets}×${n(goal)})."))
    if (reps.all { it < t.min }) return Advice("bajar", down, t.min, tx("No llegaste al mínimo de ${n(t.min)} reps ($list).", "You missed the minimum of ${n(t.min)} reps ($list)."))
    if (!enough) return Advice("mantener", top, reps.max(), tx("Faltaron series: ${main.size} de ${t.sets} con ese peso.", "Sets missing: ${main.size} of ${t.sets} at that weight."))
    return Advice("reps", top, minOf(t.max, reps.min() + 1), tx("Mantén el peso y suma reps (última: $list).", "Keep the weight and add reps (last: $list)."))
}

data class Plates(val side: List<Double>, val total: Double, val exact: Boolean)
fun platesFor(target: Double, bar: Double, plates: List<Plate>): Plates {
    var rest = (target - bar) / 2
    val side = mutableListOf<Double>()
    if (rest < 0) return Plates(side, bar, false)
    for (p in plates.sortedByDescending { it.kg }) {
        var i = 0
        while (i < p.pairs && p.kg > 0 && rest >= p.kg - 1e-9) { side.add(p.kg); rest -= p.kg; i++ }
    }
    val total = bar + 2 * side.sum()
    return Plates(side, total, kotlin.math.abs(total - target) < 1e-6)
}

fun localDate(t: Double): LocalDate = Instant.ofEpochMilli(t.toLong()).atZone(ZoneId.systemDefault()).toLocalDate()
fun millis(d: LocalDate): Double = d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli().toDouble()
fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
fun weekStart(t: Double): LocalDate = weekStart(localDate(t))
/** Semanas seguidas con al menos un entrenamiento (la semana en curso no rompe la racha). */
fun streak(history: List<Workout>, today: LocalDate = LocalDate.now()): Int {
    val weeks = history.map { weekStart(it.start) }.toSet()
    var cur = weekStart(today); var n = 0
    if (cur !in weeks) cur = cur.minusWeeks(1)
    while (cur in weeks) { n++; cur = cur.minusWeeks(1) }
    return n
}

class MuscleStat { var sets = 0.0; var volume = 0.0; val days = mutableSetOf<LocalDate>() }
/** Series efectivas por músculo: principal = 1, secundario = 0,5. */
fun muscleStats(history: List<Workout>, map: ExMap): Map<String, MuscleStat> {
    val out = HashMap<String, MuscleStat>()
    for (w in history) for (we in w.exercises) {
        val ex = map[we.exId] ?: continue
        for (s in we.sets.filter(::working)) {
            val v = setVolume(ex, s, w.bodyweight); val d = localDate(w.start)
            for ((m, k) in listOf(ex.primary to 1.0) + ex.secondary.map { it to 0.5 }) {
                val o = out.getOrPut(m) { MuscleStat() }
                o.sets += k; o.volume += v * k; o.days.add(d)
            }
        }
    }
    return out
}
