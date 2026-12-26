package com.rubbertriangle.gymos.domain

object Lang { var en = false }

/** Texto en el idioma activo. */
fun tx(es: String, en: String) = if (Lang.en) en else es

// Músculos, equipo, patrones, niveles y objetivos se guardan en español; aquí solo se traducen al mostrarlos.
private val VALUES: Map<String, String> = """
Pecho=Chest;Espalda=Back;Dorsales=Lats;Trapecio=Traps;Deltoides anterior=Front delts;Deltoides lateral=Side delts;Deltoides posterior=Rear delts;Bíceps=Biceps;Tríceps=Triceps;Antebrazos=Forearms;Abdomen=Abs;Oblicuos=Obliques;Cuádriceps=Quads;Isquiotibiales=Hamstrings;Glúteos=Glutes;Gemelos=Calves;Aductores=Adductors;Abductores=Abductors;Lumbar=Lower back;Cuello=Neck
Barra olímpica=Barbell;Mancuernas=Dumbbells;Máquina=Machine;Poleas=Cables;Multipower=Smith machine;Kettlebell=Kettlebell;Bandas elásticas=Resistance bands;Peso corporal=Bodyweight;Anillas=Rings;Disco=Plate;Barra especial=Specialty bar;Fitball=Swiss ball;Balón medicinal=Medicine ball;Accesorio de agarre=Grip tool;Trineo=Sled;Tobilleras lastradas=Ankle weights;Rueda abdominal=Ab wheel;Comba=Jump rope;Otros=Other
Empuje horizontal=Horizontal push;Empuje vertical=Vertical push;Tracción horizontal=Horizontal pull;Tracción vertical=Vertical pull;Sentadilla=Squat;Bisagra de cadera=Hip hinge;Zancada=Lunge;Aislamiento=Isolation;Transporte=Carry
Principiante=Beginner;Intermedio=Intermediate;Avanzado=Advanced
Hipertrofia=Hypertrophy;Fuerza=Strength;Pérdida de grasa=Fat loss;Resistencia=Endurance;Recomposición corporal=Body recomposition;Mantenimiento=Maintenance;Fuerza e hipertrofia=Strength and hypertrophy
Torso / Pierna=Upper body / Legs;Torso=Upper body;Pierna=Legs;Fuerza 3×5=Strength 3×5;Resistencia muscular=Muscular endurance;Pecho y espalda=Chest and back;Hombro y brazos=Shoulders and arms;Circuito=Circuit;Upper fuerza=Upper strength;Lower fuerza=Lower strength;Upper volumen=Upper volume;Lower volumen=Lower volume;Piernas=Legs;Hombro=Shoulders;Brazos=Arms
""".trim().split("\n").flatMap { it.split(";") }.associate { val (es, en) = it.split("="); es to en }

fun tv(value: String) = if (Lang.en) VALUES[value] ?: value else value
