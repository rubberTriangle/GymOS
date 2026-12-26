package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import java.time.LocalDate

/** Zona en un lienzo de 200 × 200: de 0 a 100 la vista frontal, de 100 a 200 la posterior. */
private class Zone(val muscle: String, val x: Float, val y: Float, val w: Float, val h: Float)

private fun pair(muscle: String, x: Float, y: Float, w: Float, h: Float, offset: Float = 0f) =
    listOf(Zone(muscle, offset + x, y, w, h), Zone(muscle, offset + 100f - x - w, y, w, h))

private val ZONES: List<Zone> = buildList {
    // Frente
    add(Zone("Cuello", 44f, 22f, 12f, 9f))
    addAll(pair("Deltoides lateral", 19f, 33f, 7f, 18f))
    addAll(pair("Deltoides anterior", 27f, 33f, 9f, 14f))
    addAll(pair("Pecho", 37f, 34f, 12.5f, 19f))
    addAll(pair("Bíceps", 20f, 53f, 11f, 23f))
    addAll(pair("Antebrazos", 15f, 79f, 11f, 29f))
    add(Zone("Abdomen", 42f, 55f, 16f, 37f))
    addAll(pair("Oblicuos", 34f, 57f, 7f, 31f))
    addAll(pair("Abductores", 29f, 96f, 6f, 24f))
    addAll(pair("Cuádriceps", 36f, 96f, 9f, 48f))
    addAll(pair("Aductores", 46f, 100f, 3.5f, 30f))
    // Espalda
    add(Zone("Trapecio", 138f, 25f, 24f, 20f))
    addAll(pair("Deltoides posterior", 24f, 34f, 12f, 16f, 100f))
    add(Zone("Espalda", 140f, 47f, 20f, 16f))
    addAll(pair("Dorsales", 35f, 55f, 9f, 27f, 100f))
    addAll(pair("Tríceps", 20f, 52f, 11f, 25f, 100f))
    addAll(pair("Antebrazos", 15f, 79f, 11f, 29f, 100f))
    add(Zone("Lumbar", 145f, 65f, 10f, 27f))
    addAll(pair("Glúteos", 35f, 95f, 14f, 21f, 100f))
    addAll(pair("Isquiotibiales", 36f, 119f, 12f, 33f, 100f))
    addAll(pair("Gemelos", 37f, 156f, 10f, 31f, 100f))
}

/** Siluetas de frente y espalda con los músculos trabajados resaltados (0 a 1 cada uno). */
@Composable
fun BodyFigures(load: Map<String, Float>, modifier: Modifier = Modifier) {
    val p = pal()
    Canvas(modifier.aspectRatio(1f)) {
        val k = size.width / 200f
        for (o in listOf(0f, 100f)) {
            drawCircle(p.dim.copy(alpha = 0.45f), 9f * k, Offset((o + 50f) * k, 12f * k))
            drawRoundRect(p.dim.copy(alpha = 0.45f), Offset((o + 38f) * k, 152f * k), Size(9f * k, 44f * k), CornerRadius(4f * k))
            drawRoundRect(p.dim.copy(alpha = 0.45f), Offset((o + 53f) * k, 152f * k), Size(9f * k, 44f * k), CornerRadius(4f * k))
        }
        for (z in ZONES) {
            val part = load[z.muscle] ?: 0f
            val color = if (part <= 0f) p.dim.copy(alpha = 0.45f) else lerp(p.dim, p.ink, 0.4f + 0.6f * part.coerceAtMost(1f))
            drawRoundRect(color, Offset(z.x * k, z.y * k), Size(z.w * k, z.h * k), CornerRadius(4f * k))
        }
    }
}

@Composable
fun MuscleMap() {
    val st = Repo.state
    var selected by remember { mutableStateOf("") }
    val monday = weekStart(LocalDate.now())
    val stats = muscleStats(st.workouts.filter { !localDate(it.start).isBefore(monday) }, st.map)
    val goal = if (st.settings.weeklySets > 0) st.settings.weeklySets else 10.0
    val p = pal()

    Section(tx("Mapa muscular (esta semana)", "Muscle map (this week)")) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(Unit) {
                detectTapGestures { tap ->
                    val x = tap.x * 200f / size.width
                    val y = tap.y * 200f / size.width
                    selected = ZONES.firstOrNull { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h }?.muscle ?: ""
                }
            },
        ) {
            val k = size.width / 200f
            for (o in listOf(0f, 100f)) {
                drawCircle(p.field, 9f * k, Offset((o + 50f) * k, 12f * k))
                drawRoundRect(p.field, Offset((o + 38f) * k, 152f * k), Size(9f * k, 44f * k), CornerRadius(4f * k))
                drawRoundRect(p.field, Offset((o + 53f) * k, 152f * k), Size(9f * k, 44f * k), CornerRadius(4f * k))
            }
            for (z in ZONES) {
                val part = ((stats[z.muscle]?.sets ?: 0.0) / goal).coerceIn(0.0, 1.0).toFloat()
                val color = if (z.muscle == selected) p.ink else if (part == 0f) p.line else lerp(p.line, p.chart, 0.25f + 0.75f * part)
                drawRoundRect(color, Offset(z.x * k, z.y * k), Size(z.w * k, z.h * k), CornerRadius(4f * k))
            }
        }
        if (selected.isEmpty()) Txt(tx("Toca un músculo. Color completo = ${num(goal, 0)} series o más.", "Tap a muscle. Full color = ${num(goal, 0)} sets or more."), dim = true, size = 12)
        else Txt(tx("$selected: ${num(stats[selected]?.sets ?: 0.0)} de ${num(goal, 0)} series", "${tv(selected)}: ${num(stats[selected]?.sets ?: 0.0)} of ${num(goal, 0)} sets"), bold = true)
    }
}
