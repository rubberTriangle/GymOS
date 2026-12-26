package com.rubbertriangle.gymos.domain

/* Catálogo de 1.000 ejercicios (resources/catalog.tsv), generado desde la hoja de cálculo del usuario.
   Columnas: número, nombre, grupo, secundarios, equipamiento, patrón, nivel, id del ejercicio previo equivalente. */

private class Row(val number: Int, val name: String, val group: String, val secondary: String, val equipment: String, val movement: String, val level: String, val alias: String)

private fun rows(): List<Row> = Row::class.java.getResourceAsStream("/catalog.tsv")!!.bufferedReader(Charsets.UTF_8).readLines()
    .filter { it.isNotBlank() }.map { it.split("\t") }.map { Row(it[0].toInt(), it[1], it[2], it[3], it[4], it[5], it[6], it.getOrElse(7) { "" }) }

private fun has(text: String, vararg words: String) = words.any { it in text }

private fun equipmentOf(value: String, name: String) = when (value) {
    "Barra" -> "Barra olímpica"
    "Polea" -> "Poleas"
    "Máquina Smith" -> "Multipower"
    "Anillas / TRX" -> if ("anilla" in name) "Anillas" else "TRX"
    else -> value
}

/** Músculo de la app que corresponde a un músculo secundario escrito libremente; null si no hay equivalente. */
private fun muscleOf(text: String): String? {
    val t = plain(text.substringBefore("(")).trim()
    return when {
        has(t, "deltoides posterior", "manguito", "infraespinoso", "redondo menor") -> "Deltoides posterior"
        has(t, "deltoides lateral") -> "Deltoides lateral"
        has(t, "deltoides", "hombros") -> "Deltoides anterior"
        has(t, "trapecio") -> "Trapecio"
        has(t, "romboides", "espalda") -> "Espalda"
        has(t, "dorsal") -> "Dorsales"
        has(t, "lumbar") -> "Lumbar"
        has(t, "biceps femoral", "semitendinoso", "semimembranoso", "isquiotibiales") -> "Isquiotibiales"
        has(t, "biceps", "braquial") && !has(t, "braquiorradial") -> "Bíceps"
        has(t, "triceps", "anconeo") -> "Tríceps"
        has(t, "braquiorradial", "antebrazo", "dedos", "pronador", "supinador", "agarre", "carpo", "pulgar") -> "Antebrazos"
        has(t, "oblicuo") -> "Oblicuos"
        has(t, "core", "abdom", "transverso") -> "Abdomen"
        has(t, "cuadriceps", "recto femoral", "vasto") -> "Cuádriceps"
        has(t, "gluteo") -> "Glúteos"
        has(t, "gemelo", "soleo", "gastrocnemio") -> "Gemelos"
        has(t, "aductor") -> "Aductores"
        has(t, "pecho", "pectoral") -> "Pecho"
        else -> null
    }
}

private fun primaryOf(r: Row): String {
    val name = plain(r.name)
    val m = r.movement
    return when (r.group) {
        "Espalda" -> when {
            m == "Extensión lumbar" -> "Lumbar"
            m == "Elevación escapular" -> "Trapecio"
            m == "Tirón vertical" || m == "Extensión de hombro" -> "Dorsales"
            else -> "Espalda"
        }
        "Hombros" -> when (m) {
            "Abducción de hombro", "Tirón vertical" -> "Deltoides lateral"
            "Abducción horizontal", "Tirón horizontal", "Rotación externa" -> "Deltoides posterior"
            "Elevación escapular" -> "Trapecio"
            else -> "Deltoides anterior"
        }
        "Core y Abdomen" -> when {
            m == "Extensión lumbar" -> "Lumbar"
            m in listOf("Rotación", "Flexión lateral", "Anti-rotación", "Anti-flexión lateral") -> "Oblicuos"
            else -> "Abdomen"
        }
        "Glúteos" -> if ("abduccion" in name) "Abductores" else "Glúteos"
        "Cuádriceps" -> if ("aduccion de cadera" in name) "Aductores" else "Cuádriceps"
        else -> r.group
    }
}

private fun patternOf(r: Row) = when (r.movement) {
    "Empuje horizontal", "Empuje vertical" -> r.movement
    "Tirón horizontal" -> "Tracción horizontal"
    "Tirón vertical" -> "Tracción vertical"
    "Dominante de rodilla" -> "Sentadilla"
    "Bisagra de cadera", "Extensión de cadera", "Tirón explosivo", "Compuesto de cuerpo completo" -> "Bisagra de cadera"
    "Unilateral de pierna" -> "Zancada"
    "Flexión espinal", "Anti-extensión", "Anti-rotación", "Anti-flexión lateral", "Flexión lateral", "Estabilidad de core", "Isométrico de core", "Potencia / Flexión", "Potencia / Rotación" -> "Core"
    "Rotación" -> if (r.group == "Core y Abdomen") "Core" else "Aislamiento"
    "Acarreo / Agarre", "Acarreo / Tirón", "Acarreo / Empuje" -> "Transporte"
    else -> "Aislamiento"
}

// El Excel no indica cómo se carga ni cómo se mide: se deduce del nombre y del equipamiento.
private fun measureOf(name: String, movement: String) = when {
    has(name, "plancha", "isometri", "dead hang", "cuelgue", "l-sit", "comba", "estatic", "hold", "sentadilla en la pared", "wall sit") && !has(name, "toques", "tocando", "elevacion", "pausa", "split", "alterno", "pull-through", "stir the pot", "thread", "body saw") -> "time"
    movement.startsWith("Acarreo") || has(name, "paseo", "trineo") -> "distance"
    else -> "reps"
}

private fun modeOf(name: String, equipment: String) = when {
    "asistid" in name -> "assisted"
    equipment in listOf("Peso corporal", "Anillas", "TRX", "Fitball", "Rueda abdominal") -> "bodyweight"
    equipment == "Mancuernas" && !has(name, "goblet", "una mancuerna", "con mancuerna", "unilateral", "a una mano") -> "perHand"
    else -> "total"
}

private fun convert(r: Row): Exercise {
    val name = plain(r.name)
    val equipment = equipmentOf(r.equipment, name)
    val primary = primaryOf(r)
    val pattern = patternOf(r)
    val guide = guideFor(pattern)
    return Exercise(
        id = "x-${r.number}", name = r.name, primary = primary,
        secondary = r.secondary.split(",").mapNotNull(::muscleOf).distinct() - primary,
        equipment = equipment, pattern = pattern, level = r.level,
        mode = modeOf(name, equipment), measure = measureOf(name, r.movement),
        unilateral = has(name, "unilateral", "a una mano", "a una pierna") || r.movement == "Unilateral de pierna",
        instructions = guide.first, mistakes = guide.second, tips = guide.third,
        increment = if (equipment == "Mancuernas") 2.0 else if (equipment == "Máquina" || equipment == "Poleas") 5.0 else 2.5,
        rest = if (pattern == "Aislamiento" || pattern == "Core") 75.0 else null,
        group = r.group, detail = r.secondary, movement = r.movement, number = r.number,
    )
}

/** Une el catálogo con los ejercicios que ya existían, sin duplicar ni cambiar sus ids. */
fun withCatalog(base: List<Exercise>): List<Exercise> {
    val all = rows()
    val matched = all.filter { it.alias.isNotEmpty() }.associateBy { it.alias }
    val merged = base.map { e ->
        val r = matched[e.id] ?: return@map e
        e.copy(
            alt = r.name, secondary = r.secondary.split(",").mapNotNull(::muscleOf).distinct() - e.primary, level = r.level,
            group = r.group, detail = r.secondary, movement = r.movement, number = r.number,
        )
    }
    val ids = base.map { it.id }.toSet()
    return merged + all.filter { it.alias !in ids }.map(::convert)
}
