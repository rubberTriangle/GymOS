package com.rubbertriangle.gymos.ui

import com.rubbertriangle.gymos.domain.tx
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.rubbertriangle.gymos.data.Repo

data class Palette(
    val bg: Color, val card: Color, val line: Color, val ink: Color, val dim: Color, val field: Color,
    val chart: Color, val accent: Color, val accentInk: Color, val done: Color, val record: Color, val danger: Color,
)
// Azul para acciones y progreso, verde para series hechas, ámbar para récords y rojo para borrar.
private val DARK = Palette(Color(0xFF0E1013), Color(0xFF181B20), Color(0xFF262B33), Color(0xFFEEF0F3), Color(0xFF959CA8), Color(0xFF23272F), Color(0xFF5B8DEF), Color(0xFF4A7DE0), Color(0xFF8AB0F5), Color(0xFF2FA66F), Color(0xFFE0B254), Color(0xFFE5635F))
private val LIGHT = Palette(Color(0xFFF3F4F6), Color(0xFFFFFFFF), Color(0xFFE1E4E9), Color(0xFF14171C), Color(0xFF5F6673), Color(0xFFEBEDF1), Color(0xFF2F68CC), Color(0xFF2F68CC), Color(0xFF2558B0), Color(0xFF1F8A57), Color(0xFFF0C668), Color(0xFFC43D39))

@Composable
fun pal(): Palette = if (Repo.state.settings.theme == "light") LIGHT else DARK

/** Navegación por rutas de texto: "inicio", "progreso/historial", "workout/<id>"... */
object Nav {
    var stack by mutableStateOf(listOf("inicio"))
    val route get() = stack.last()
    fun go(r: String) { if (r != route) stack = (stack + r).takeLast(20) }
    fun tab(r: String) { stack = if (r == "inicio") listOf(r) else listOf("inicio", r) }
    fun replace(r: String) { stack = stack.dropLast(1) + r }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
}

private val TABS get() = listOf(
    Triple("inicio", tx("Inicio", "Home"), "M3 11l9-8 9 8v9a1 1 0 01-1 1h-5v-6H9v6H4a1 1 0 01-1-1z"),
    Triple("entrenar", tx("Entreno", "Workout"), "M4 8v8M7 5v14M17 5v14M20 8v8M7 12h10"),
    Triple("progreso", tx("Progreso", "Progress"), "M4 20V10M10 20V4M16 20v-7M22 20H2"),
    Triple("ejercicios", tx("Ejercicios", "Exercises"), "M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01"),
    Triple("perfil", tx("Perfil", "Profile"), "M12 12a4 4 0 100-8 4 4 0 000 8zM4 21c1-5 15-5 16 0"),
)

private fun icon(path: String): ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    .addPath(pathData = addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round)
    .build()

@Composable
fun GymApp() {
    val st = Repo.state
    val p = pal()
    val light = st.settings.theme == "light"
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = light
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = light
    }
    // La pantalla no se apaga mientras hay un entrenamiento en curso.
    view.keepScreenOn = st.active != null

    val scheme = if (light) lightColorScheme(primary = p.accent, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink)
    else darkColorScheme(primary = p.accent, onPrimary = Color.White, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink)

    key(st.settings.lang) {
    MaterialTheme(colorScheme = scheme) {
        BackHandler(enabled = Nav.stack.size > 1) { Nav.back() }
        val route = Nav.route
        val section = when {
            route.startsWith("progreso") || route.startsWith("workout/") -> "progreso"
            route.startsWith("entrenar") -> "entrenar"
            else -> route
        }
        Scaffold(
            containerColor = p.bg,
            bottomBar = {
                Column {
                    st.active?.let { RestBar(it) }
                    NavigationBar(containerColor = p.card) {
                        TABS.forEach { (id, label, path) ->
                            NavigationBarItem(
                                selected = section == id,
                                onClick = { Nav.tab(id) },
                                icon = { Icon(icon(path), contentDescription = null) },
                                label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding().background(p.bg)) {
                if (!st.loaded) Txt(tx("Cargando tus datos…", "Loading your data…"), Modifier.align(Alignment.Center), dim = true)
                else when {
                    route.startsWith("workout/") -> WorkoutDetail(route.substringAfter('/'))
                    section == "entrenar" -> TrainScreen(route.substringAfter('/', "empezar"))
                    section == "ejercicios" -> ExercisesScreen()
                    section == "progreso" -> ProgressScreen(route.substringAfter('/', "stats"))
                    section == "perfil" -> ProfileScreen()
                    else -> HomeScreen()
                }
                st.error?.let { Txt(it, Modifier.align(Alignment.TopCenter).background(p.card).padding(8.dp), color = Color(0xFFEF4444)) }
            }
        }
        ConfirmHost()
    }
    }
}
