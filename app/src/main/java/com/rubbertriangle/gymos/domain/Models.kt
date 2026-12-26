package com.rubbertriangle.gymos.domain

import kotlinx.serialization.Serializable

val MUSCLES = listOf("Pecho","Espalda","Dorsales","Trapecio","Deltoides anterior","Deltoides lateral","Deltoides posterior","Bíceps","Tríceps","Antebrazos","Abdomen","Oblicuos","Cuádriceps","Isquiotibiales","Glúteos","Gemelos","Aductores","Abductores","Lumbar","Cuello")
val EQUIPMENT = listOf("Barra olímpica","Mancuernas","Máquina","Poleas","Multipower","Kettlebell","Bandas elásticas","Peso corporal","Anillas","TRX","Landmine","Disco","Barra especial","Fitball","Balón medicinal","Accesorio de agarre","Trineo","Tobilleras lastradas","Rueda abdominal","Comba","Otros")
val PATTERNS = listOf("Empuje horizontal","Empuje vertical","Tracción horizontal","Tracción vertical","Sentadilla","Bisagra de cadera","Zancada","Aislamiento","Core","Transporte","Cardio")
val LEVELS = listOf("Principiante","Intermedio","Avanzado")
val SET_TYPES get() = if (Lang.en) linkedMapOf("normal" to "Working","warmup" to "Warm-up","failure" to "To failure","drop" to "Drop set","restpause" to "Rest-pause","myo" to "Myo-reps","descending" to "Descending") else linkedMapOf("normal" to "Efectiva","warmup" to "Calentamiento","failure" to "Al fallo","drop" to "Dropset","restpause" to "Rest-pause","myo" to "Myo-reps","descending" to "Descendente")
val METHODS get() = if (Lang.en) linkedMapOf("double" to "Double progression","linear" to "Linear","rir" to "By RIR","percent" to "% of 1RM","undulating" to "Undulating") else linkedMapOf("double" to "Doble progresión","linear" to "Lineal","rir" to "Por RIR","percent" to "% del 1RM","undulating" to "Ondulante")

fun uid(): String = System.currentTimeMillis().toString(36) + (100000..999999).random().toString(36)

/* Los nombres de los campos coinciden con la versión web: sus copias JSON se importan tal cual. */
@Serializable
data class Exercise(
    val id: String, val name: String, val alt: String? = null, val description: String? = null,
    val primary: String = "Pecho", val secondary: List<String> = emptyList(),
    val equipment: String = "Otros", val pattern: String = "Aislamiento", val level: String = "Principiante",
    val mode: String = "total", val measure: String = "reps", val unilateral: Boolean = false,
    val instructions: String? = null, val mistakes: String? = null, val tips: String? = null,
    val video: String? = null, val variants: String? = null,
    val increment: Double? = null, val rest: Double? = null, val custom: Boolean = false,
    // Datos del catálogo importado.
    val group: String? = null, val detail: String? = null, val movement: String? = null, val number: Int? = null,
)

@Serializable
data class SetEntry(
    val id: String = uid(), val type: String = "normal", val done: Boolean = false,
    val weight: Double? = null, val reps: Double? = null, val seconds: Double? = null, val meters: Double? = null,
    val rpe: Double? = null, val rir: Double? = null, val tempo: String? = null, val tut: Double? = null, val rest: Double? = null,
)

@Serializable
data class Target(val sets: Int = 3, val min: Double = 8.0, val max: Double = 12.0, val weight: Double? = null, val rir: Double? = null, val rest: Double? = null, val method: String = "double", val pct: Double? = null)

@Serializable
data class WorkoutExercise(val id: String = uid(), val exId: String, val sets: List<SetEntry> = emptyList(), val notes: String? = null, val group: String? = null, val target: Target? = null)

/** Fechas en milisegundos desde 1970. */
@Serializable
data class Workout(
    val id: String, val name: String = "", val start: Double, val end: Double? = null,
    val exercises: List<WorkoutExercise> = emptyList(), val notes: String? = null,
    val feelings: Map<String, Double?>? = null, val routineId: String? = null, val dayIndex: Int? = null,
    val bodyweight: Double? = null, val restEndsAt: Double? = null, val restPaused: Double? = null, val restFor: String? = null,
)

@Serializable
data class RoutineItem(val exId: String, val group: String? = null, val sets: Int = 3, val min: Double = 8.0, val max: Double = 12.0, val weight: Double? = null, val rir: Double? = null, val rest: Double? = null, val method: String = "double", val pct: Double? = null) {
    fun target() = Target(sets, min, max, weight, rir, rest, method, pct)
}

@Serializable
data class RoutineDay(val name: String, val items: List<RoutineItem> = emptyList())

@Serializable
data class Routine(val id: String, val name: String, val goal: String = "", val days: List<RoutineDay> = emptyList(), val weekdays: List<Int> = emptyList(), val mesoWeeks: Int = 5, val deload: Boolean = true, val startedAt: Double? = null)

@Serializable
data class Body(val id: String, val date: Double, val weight: Double? = null, val height: Double? = null, val fat: Double? = null, val muscle: Double? = null, val waist: Double? = null, val chest: Double? = null, val arm: Double? = null, val forearm: Double? = null, val thigh: Double? = null, val calf: Double? = null, val hip: Double? = null)

@Serializable
data class StrengthGoal(val exId: String, val e1rm: Double)
@Serializable
data class ExerciseList(val name: String, val ids: List<String> = emptyList())
@Serializable
data class Plate(val kg: Double, val pairs: Int)

@Serializable
data class Settings(
    val name: String = "", val age: Double? = null, val height: Double? = null, val experience: String = "", val goal: String = "Hipertrofia",
    val unit: String = "kg", val theme: String = "dark", val formula: String = "epley",
    val rest: Double = 120.0, val warmupRest: Double = 60.0, val sound: Boolean = true, val vibrate: Boolean = true, val notify: Boolean = true,
    val weeklyWorkouts: Double = 4.0, val weeklySets: Double = 10.0, val weeklyVolume: Double = 0.0, val bodyweightGoal: Double? = null,
    val strengthGoals: List<StrengthGoal> = emptyList(),
    val favorites: List<String> = emptyList(), val charts: List<String> = emptyList(), val lists: List<ExerciseList> = emptyList(),
    val exNotes: Map<String, String> = emptyMap(), val exRest: Map<String, Double> = emptyMap(),
    val bar: Double = 20.0,
    val plates: List<Plate> = listOf(25.0,20.0,15.0,10.0,5.0,2.5,1.25).map { Plate(it, if (it >= 20) 4 else 2) },
    val activeRoutine: String? = null,
    val lang: String = "es",
)
