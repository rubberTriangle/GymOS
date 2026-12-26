package com.rubbertriangle.gymos.data

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.rubbertriangle.gymos.domain.*
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

fun writePdf(state: AppState, out: OutputStream) {
    val lines = mutableListOf(tx("GYM OS - Historial de entrenamientos", "GYM OS - Workout history"), "")
    for (w in state.workouts) {
        val s = summary(w, state.map)
        lines.add("${localDate(w.start).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}  ${w.name}  (${(s.duration / 60).roundToInt()} min, ${s.sets} ${tx("series", "sets")}, ${s.volume.roundToInt()} kg)")
        for (e in w.exercises) {
            val sets = e.sets.joinToString(", ") { x -> x.reps?.let { "${x.weight ?: 0.0}x$it" } ?: x.seconds?.let { "${it}s" } ?: "${x.meters}m" }
            lines.addAll("   ${state.map[e.exId]?.name ?: e.exId}: $sets".chunked(100))
        }
        lines.add("")
    }
    val doc = PdfDocument()
    val paint = Paint().apply { textSize = 10f; isAntiAlias = true }
    lines.chunked(50).forEachIndexed { n, page ->
        val p = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, n + 1).create())
        page.forEachIndexed { i, line -> p.canvas.drawText(line, 40f, 50f + i * 15f, paint) }
        doc.finishPage(p)
    }
    doc.writeTo(out)
    doc.close()
}
