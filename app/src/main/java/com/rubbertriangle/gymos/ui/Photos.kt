package com.rubbertriangle.gymos.ui

import com.rubbertriangle.gymos.domain.tx
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Photo
import com.rubbertriangle.gymos.data.Photos
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val POSES get() = listOf("frente" to tx("Frente", "Front"), "perfil" to tx("Perfil", "Side"), "espalda" to tx("Espalda", "Back"))
private val DAY get() = DateTimeFormatter.ofPattern("d MMM yy", ES)

@Composable
private fun PhotoImage(photo: Photo, modifier: Modifier) {
    var bitmap by remember(photo.file.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photo.file.path) { bitmap = withContext(Dispatchers.IO) { Photos.load(photo.file) } }
    val loaded = bitmap
    if (loaded == null) Txt(tx("Cargando…", "Loading…"), modifier, dim = true, size = 12)
    else Image(loaded.asImageBitmap(), contentDescription = tx("Foto del ${photo.date.format(DAY)}", "Photo from ${photo.date.format(DAY)}"), modifier = modifier.aspectRatio(0.75f), contentScale = ContentScale.Fit)
}

@Composable
fun PhotosSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var day by remember { mutableStateOf(LocalDate.now()) }
    var pose by remember { mutableStateOf("frente") }
    var version by remember { mutableIntStateOf(0) }
    var before by remember { mutableStateOf("") }
    var after by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val all = remember(version) { Photos.list(context) }
    val photos = all.filter { it.pose == pose }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { Photos.add(context, uri, day, pose) }
            error = if (ok) "" else tx("No se pudo guardar la foto.", "The photo could not be saved.")
            before = ""; after = ""; version++
        }
    }

    Section(tx("Fotos de progreso", "Progress photos")) {
        Chips(POSES, pose) { pose = it; before = ""; after = "" }
        DateButton(tx("Fecha", "Date"), day, Modifier.fillMaxWidth()) { day = minOf(it, LocalDate.now()) }
        Btn(tx("+ Añadir desde la galería", "+ Add from gallery"), Modifier.fillMaxWidth(), primary = true) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (error.isNotEmpty()) Txt(error, size = 13)
        if (photos.isEmpty()) Empty(tx("Sin fotos en esta postura.", "No photos for this pose."))
        else {
            val options = photos.map { it.file.name to it.date.format(DAY) }
            val first = photos.firstOrNull { it.file.name == before } ?: photos.first()
            val second = photos.firstOrNull { it.file.name == after } ?: photos.last()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(first to tx("Antes", "Before"), second to tx("Después", "After")).forEachIndexed { i, (photo, label) ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Drop(photo.file.name, options, label = label) { if (i == 0) before = it else after = it }
                        PhotoImage(photo, Modifier.fillMaxWidth())
                        Btn(tx("Eliminar", "Delete"), Modifier.fillMaxWidth(), danger = true) {
                            Confirm.ask(tx("¿Eliminar la foto del ${photo.date.format(DAY)}?", "Delete the photo from ${photo.date.format(DAY)}?")) { photo.file.delete(); version++ }
                        }
                    }
                }
            }
        }
        Txt(tx("Se guardan solo en este teléfono. No van en la copia JSON ni en la copia de Google: si desinstalas la app, se pierden.", "Kept only on this phone. They are not in the JSON or Google backup: uninstalling the app deletes them."), dim = true, size = 12)
    }
}
