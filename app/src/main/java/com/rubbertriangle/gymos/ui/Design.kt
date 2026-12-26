package com.rubbertriangle.gymos.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rubbertriangle.gymos.domain.tx
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Panel inferior para menús y ediciones rápidas. Se cierra tocando fuera. */
@Composable
fun Panel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().clickable(onClick = onClose), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 600.dp).clip(RoundedCornerShape(24.dp)).background(pal().card)
                    .border(1.dp, pal().line, RoundedCornerShape(24.dp)).clickable { }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(title, Modifier.weight(1f), bold = true, size = 18)
                    IconBtn("✕", onClick = onClose)
                }
                Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
fun MenuItem(text: String, detail: String? = null, danger: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
        Txt(text, bold = true, color = if (danger) pal().danger else null)
        if (detail != null) Txt(detail, dim = true, size = 12)
    }
}

/** Botón de un solo símbolo, con zona táctil amplia. */
@Composable
fun IconBtn(symbol: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Txt(symbol, bold = true, size = 18, dim = true)
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onBack != null) IconBtn("‹", onClick = onBack)
        Txt(title, Modifier.weight(1f), bold = true, size = 24)
        action?.invoke()
    }
}

/** Fila de navegación hacia una pantalla de detalle. */
@Composable
fun NavRow(title: String, detail: String, onClick: () -> Unit) {
    Box2(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Txt(title, bold = true, size = 16); Txt(detail, dim = true, size = 12) }
            Txt("›", dim = true, size = 22)
        }
    }
}

/** Sección plegable para ajustes. */
@Composable
fun Fold(title: String, content: @Composable ColumnScope.() -> Unit) {
    var open by remember(title) { mutableStateOf(false) }
    Box2 {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(title, Modifier.weight(1f), bold = true, size = 16)
            Txt(if (open) "▴" else "▾", dim = true)
        }
        if (open) content()
    }
}

/** Miniatura del ejercicio: su dibujo si lo hay y, si no, la inicial. */
@Composable
fun Thumb(exerciseId: String, name: String) {
    val context = LocalContext.current
    var frame by remember(exerciseId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(exerciseId) {
        frame = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("exercises/$exerciseId-1.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
    }
    val loaded = frame
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(if (loaded != null) Color.White else pal().field), contentAlignment = Alignment.Center) {
        if (loaded != null) Image(loaded.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit)
        else Txt(name.take(1).uppercase(), bold = true, size = 18, dim = true)
    }
}

/** Lista reordenable: se arrastra desde el asa ≡. Las filas tienen altura fija. */
@Composable
fun <T> DragList(items: List<T>, id: (T) -> String, onMove: (Int, Int) -> Unit, row: @Composable RowScope.(T) -> Unit) {
    val height = 64.dp
    val rowPx = with(LocalDensity.current) { height.toPx() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val current by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)
    Column {
        items.forEachIndexed { index, item ->
            val rowKey = id(item)
            key(rowKey) {
                val from = items.indexOfFirst { id(it) == dragging }
                val to = if (from < 0) -1 else (from + (offset / rowPx).roundToInt()).coerceIn(0, items.lastIndex)
                // Las demás filas se apartan para mostrar dónde caerá la que se arrastra.
                val shift = when {
                    dragging == rowKey -> offset
                    from in 0 until index && index <= to -> -rowPx
                    to in 0..index && index < from -> rowPx
                    else -> 0f
                }
                Row(
                    Modifier.fillMaxWidth().height(height).offset { androidx.compose.ui.unit.IntOffset(0, shift.roundToInt()) }
                        .clip(RoundedCornerShape(12.dp)).background(if (dragging == rowKey) pal().field else Color.Transparent),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row(item)
                    Box(
                        Modifier.size(48.dp).pointerInput(rowKey) {
                            detectDragGestures(
                                onDragStart = { dragging = rowKey; offset = 0f },
                                onDragCancel = { dragging = null; offset = 0f },
                                onDragEnd = {
                                    val start = current.indexOfFirst { id(it) == rowKey }
                                    val end = (start + (offset / rowPx).roundToInt()).coerceIn(0, current.lastIndex)
                                    dragging = null; offset = 0f
                                    if (start >= 0 && start != end) move(start, end)
                                },
                            ) { change, amount -> change.consume(); offset += amount.y }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Txt("≡", dim = true, size = 22, align = TextAlign.Center) }
                }
            }
        }
    }
    if (items.size > 1) Txt(tx("Arrastra ≡ para reordenar.", "Drag ≡ to reorder."), dim = true, size = 11)
}
