package com.rubbertriangle.gymos.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.domain.tx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Las dos posiciones del ejercicio, si hay dibujo para él. */
@Composable
fun ExerciseImages(exerciseId: String, name: String) {
    val context = LocalContext.current
    var frames by remember(exerciseId) { mutableStateOf<List<Bitmap>>(emptyList()) }
    LaunchedEffect(exerciseId) {
        frames = withContext(Dispatchers.IO) {
            listOf(1, 2).mapNotNull { n ->
                runCatching { context.assets.open("exercises/$exerciseId-$n.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        }
    }
    if (frames.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            frames.forEachIndexed { i, frame ->
                // Fondo blanco también en tema oscuro: los dibujos son líneas negras.
                Image(
                    frame.asImageBitmap(), contentDescription = "$name ${i + 1}",
                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(6.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Txt(tx("Dibujos: Greg Priday, Everkinetic · CC BY-SA 4.0 (reducidos)", "Drawings: Greg Priday, Everkinetic · CC BY-SA 4.0 (resized)"), dim = true, size = 11)
        Btn(tx("Ver licencia", "View license"), Modifier.fillMaxWidth()) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://creativecommons.org/licenses/by-sa/4.0/"))) }
        }
    }
}
