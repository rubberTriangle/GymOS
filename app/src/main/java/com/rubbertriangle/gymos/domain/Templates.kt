package com.rubbertriangle.gymos.domain

private fun day(name: String, list: String, sets: Int = 3, min: Double = 8.0, max: Double = 12.0, rest: Double = 120.0, method: String = "double", group: String? = null) =
    RoutineDay(tv(name), list.split(";").map { n ->
        val ex = EXERCISES.first { it.name == n }
        RoutineItem(ex.id, group, sets, min, max, rir = 2.0, rest = ex.rest ?: rest, method = method)
    })

private const val PUSH = "Press banca;Press de hombro con mancuernas;Press inclinado con mancuernas;Elevaciones laterales;Extensión de tríceps en polea"
private const val PULL = "Dominadas;Remo con barra;Jalón al pecho;Face pull;Curl con barra;Curl martillo"
private const val LEGS = "Sentadilla;Peso muerto rumano;Prensa de piernas;Curl femoral tumbado;Elevación de gemelos de pie"
private const val UPPER = "Press banca;Remo con barra;Press militar;Jalón al pecho;Curl con mancuernas;Press francés"

data class Template(val name: String, val goal: String, val weekdays: List<Int>, val days: () -> List<RoutineDay>) {
    fun routine() = Routine(uid(), tv(name), goal, days(), weekdays, 5, true, System.currentTimeMillis().toDouble())
}

val TEMPLATES = listOf(
    Template("Full Body", "Hipertrofia", listOf(0, 2, 4)) { listOf(day("Full A", "Sentadilla;Press banca;Remo con barra;Elevaciones laterales;Plancha"), day("Full B", "Peso muerto rumano;Press militar;Jalón al pecho;Zancadas con mancuernas;Curl con barra"), day("Full C", "Prensa de piernas;Press inclinado con mancuernas;Remo en polea baja;Hip thrust;Extensión de tríceps en polea")) },
    Template("Torso / Pierna", "Hipertrofia", listOf(0, 1, 3, 4)) { listOf(day("Torso", UPPER), day("Pierna", LEGS)) },
    Template("Push / Pull / Legs", "Hipertrofia", listOf(0, 1, 2, 3, 4, 5)) { listOf(day("Push", PUSH), day("Pull", PULL), day("Legs", LEGS)) },
    Template("Upper / Lower", "Fuerza e hipertrofia", listOf(0, 1, 3, 4)) { listOf(day("Upper fuerza", UPPER, 4, 4.0, 6.0, 180.0), day("Lower fuerza", LEGS, 4, 4.0, 6.0, 180.0), day("Upper volumen", UPPER), day("Lower volumen", LEGS)) },
    Template("Arnold Split", "Hipertrofia", listOf(0, 1, 2, 3, 4, 5)) { listOf(day("Pecho y espalda", "Press banca;Dominadas;Press inclinado con mancuernas;Remo con barra;Cruce de poleas"), day("Hombro y brazos", "Press Arnold;Elevaciones laterales;Pájaros con mancuernas;Curl con barra;Press francés"), day("Piernas", LEGS)) },
    Template("Bro Split", "Hipertrofia", listOf(0, 1, 2, 3, 4)) { listOf(day("Pecho", "Press banca;Press inclinado con mancuernas;Cruce de poleas;Contractora (pec deck)"), day("Espalda", "Dominadas;Remo con barra;Jalón al pecho;Remo en polea baja"), day("Hombro", "Press militar;Elevaciones laterales;Contractora inversa;Encogimientos con mancuernas"), day("Brazos", "Curl con barra;Press francés;Curl martillo;Extensión de tríceps en polea"), day("Piernas", LEGS)) },
    Template("Fuerza 3×5", "Fuerza", listOf(0, 2, 4)) { listOf(day("A", "Sentadilla;Press banca;Remo con barra", 3, 5.0, 5.0, 210.0, "linear"), day("B", "Sentadilla;Press militar;Peso muerto", 3, 5.0, 5.0, 210.0, "linear")) },
    Template("Resistencia muscular", "Resistencia", listOf(0, 2, 4)) { listOf(day("Circuito", "Sentadilla goblet;Flexiones;Remo en TRX;Swing con kettlebell;Crunch", 3, 15.0, 20.0, 45.0, group = "A")) },
)
