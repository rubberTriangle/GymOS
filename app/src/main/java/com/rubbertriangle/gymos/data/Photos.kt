package com.rubbertriangle.gymos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.time.LocalDate

/** Foto de progreso guardada en el almacenamiento privado. Nombre: fecha_pose_marca.jpg */
data class Photo(val file: File, val date: LocalDate, val pose: String)

object Photos {
    private fun dir(c: Context) = File(c.filesDir, "photos").apply { mkdirs() }

    fun list(c: Context): List<Photo> = dir(c).listFiles().orEmpty().mapNotNull { f ->
        val parts = f.nameWithoutExtension.split("_")
        val date = runCatching { LocalDate.parse(parts[0]) }.getOrNull()
        if (date == null || parts.size < 3 || f.extension != "jpg") null else Photo(f, date, parts[1])
    }.sortedWith(compareBy<Photo> { it.date }.thenBy { it.file.name })

    fun add(c: Context, uri: Uri, date: LocalDate, pose: String): Boolean {
        val target = File(dir(c), "${date}_${pose}_${System.currentTimeMillis()}.jpg")
        val temp = File(target.path + ".tmp")
        return runCatching {
            c.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
            check(temp.renameTo(target))
        }.onFailure { temp.delete() }.isSuccess
    }

    /** Decodifica reducida (lado mayor ≈ [max] px) para no agotar la memoria. */
    fun load(file: File, max: Int = 900): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder respeta la orientación guardada por la cámara.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val side = maxOf(info.size.width, info.size.height)
                if (side > max) decoder.setTargetSampleSize(side / max)
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            val options = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / max) }
            BitmapFactory.decodeFile(file.path, options)
        }
    }.getOrNull()
}
