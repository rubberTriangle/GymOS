package com.rubbertriangle.gymos.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.data.writePdf
import com.rubbertriangle.gymos.domain.*
import com.rubbertriangle.gymos.rest.RestAlarm
import java.io.OutputStream

@Composable
fun ProfileScreen() {
    val st = Repo.state
    val s = st.settings
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var listName by remember { mutableStateOf("") }
    var pickFor by remember { mutableStateOf<String?>(null) } // "" = objetivo de fuerza
    fun set(change: (Settings) -> Settings) = Repo.saveSettings(change)

    fun write(uri: Uri?, block: (OutputStream) -> Unit) {
        if (uri == null) return
        message = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use(block) }
            .fold({ tx("Archivo guardado.", "File saved.") }, { tx("No se pudo guardar el archivo.", "The file could not be saved.") })
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> write(uri) { it.write(Repo.backup().toByteArray()) } }
    val csvFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> write(uri) { it.write(csv(st.workouts, st.map).toByteArray()) } }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> write(uri) { writePdf(Repo.state, it) } }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) message = runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            tx("Importados ${Repo.import(text)} registros.", "Imported ${Repo.import(text)} records.")
        }.getOrElse { it.message ?: tx("No se pudo importar.", "Import failed.") }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) message = tx("Sin permiso de notificaciones: el aviso solo sonará con la app abierta.", "Without notification permission, the alert only sounds while the app is open.")
    }

    Screen {
        TopBar(tx("Perfil y ajustes", "Profile and settings"))
        Txt(tx("Tus datos se guardan en este teléfono.", "Your data is stored on this phone."), dim = true, size = 13)
        Fold(tx("Datos", "About you")) {
            Input(s.name, { v -> set { it.copy(name = v) } }, label = tx("Nombre", "Name"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(s.age, { v -> set { it.copy(age = v) } }, Modifier.weight(1f), label = tx("Edad", "Age"), min = 1.0, max = 120.0)
                NumField(s.height, { v -> set { it.copy(height = v) } }, Modifier.weight(1f), label = tx("Altura (cm)", "Height (cm)"), max = 260.0)
            }
            Input(s.experience, { v -> set { it.copy(experience = v) } }, label = tx("Experiencia entrenando", "Training experience"))
            Drop(s.goal, opts(listOf("Hipertrofia", "Fuerza", "Pérdida de grasa", "Resistencia", "Recomposición corporal", "Mantenimiento")), label = tx("Objetivo principal", "Main goal")) { v -> set { it.copy(goal = v) } }
            Btn(tx("Registrar peso corporal", "Log body weight"), Modifier.fillMaxWidth()) { Nav.tab("progreso/cuerpo") }
        }
        Fold(tx("Preferencias", "Preferences")) {
            Drop(s.lang, listOf("es" to "Español", "en" to "English"), label = tx("Idioma", "Language")) { v -> set { it.copy(lang = v) } }
            Drop(s.unit, opts(listOf("kg", "lb")), label = tx("Unidades", "Units")) { v -> set { it.copy(unit = v) } }
            Drop(s.theme, listOf("dark" to tx("Oscuro", "Dark"), "light" to tx("Claro", "Light")), label = tx("Tema", "Theme")) { v -> set { it.copy(theme = v) } }
            Drop(s.formula, listOf("epley" to "Epley", "brzycki" to "Brzycki"), label = tx("Fórmula 1RM", "1RM formula")) { v -> set { it.copy(formula = v) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(s.rest, { v -> if (v != null) set { it.copy(rest = v) } }, Modifier.weight(1f), label = tx("Descanso (s)", "Rest (s)"))
                NumField(s.warmupRest, { v -> if (v != null) set { it.copy(warmupRest = v) } }, Modifier.weight(1f), label = tx("Calentamiento (s)", "Warm-up (s)"))
            }
            Toggle(tx("Sonido al acabar el descanso", "Sound when rest ends"), s.sound) { v -> set { it.copy(sound = v) } }
            Toggle(tx("Vibración", "Vibration"), s.vibrate) { v -> set { it.copy(vibrate = v) } }
            Toggle(tx("Notificación del sistema", "System notification"), s.notify) { v ->
                set { it.copy(notify = v) }
                if (v && Build.VERSION.SDK_INT >= 33 && !RestAlarm.allowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        RemindersSection()
        Fold(tx("Objetivos", "Goals")) {
            NumField(s.weeklyWorkouts, { v -> set { it.copy(weeklyWorkouts = v ?: 0.0) } }, label = tx("Entrenos por semana", "Workouts per week"), max = 14.0)
            NumField(s.weeklySets, { v -> set { it.copy(weeklySets = v ?: 0.0) } }, label = tx("Series por músculo y semana", "Sets per muscle per week"), max = 60.0)
            NumField(if (s.weeklyVolume > 0) toDisp(s.weeklyVolume) else null, { v -> set { it.copy(weeklyVolume = v?.let { x -> toKg(x) } ?: 0.0) } }, label = tx("Volumen semanal (${s.unit})", "Weekly volume (${s.unit})"), max = 1e7)
            NumField(s.bodyweightGoal?.let { toDisp(it) }, { v -> set { it.copy(bodyweightGoal = v?.let { x -> toKg(x) }) } }, label = tx("Peso corporal (${s.unit})", "Body weight (${s.unit})"), max = 1000.0)
            s.strengthGoals.forEach { g ->
                key(g.exId) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(toDisp(g.e1rm), { v -> if (v != null && v > 0) set { it.copy(strengthGoals = it.strengthGoals.map { x -> if (x.exId == g.exId) x.copy(e1rm = toKg(v)) else x }) } }, Modifier.weight(1f), label = "1RM ${st.map[g.exId]?.name} (${s.unit})", max = 2000.0)
                        Btn("✕") { set { it.copy(strengthGoals = it.strengthGoals.filter { x -> x.exId != g.exId }) } }
                    }
                }
            }
            Btn(tx("+ Objetivo de fuerza", "+ Strength goal"), Modifier.fillMaxWidth()) { pickFor = "" }
        }
        Fold(tx("Listas de ejercicios", "Exercise lists")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Input(listName, { listName = it }, Modifier.weight(1f), placeholder = tx("Nombre de la lista", "List name"))
                Btn(tx("Crear", "Create"), enabled = listName.isNotBlank() && s.lists.none { it.name == listName.trim() }) {
                    val name = listName.trim()
                    set { it.copy(lists = it.lists + ExerciseList(name)) }
                    listName = ""
                }
            }
            s.lists.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(l.name, Modifier.weight(1f), bold = true)
                    Btn(tx("+ Añadir", "+ Add")) { pickFor = l.name }
                    Btn("✕") { Confirm.ask(tx("¿Eliminar la lista ${l.name}?", "Delete the list ${l.name}?")) { set { it.copy(lists = it.lists.filter { x -> x.name != l.name }) } } }
                }
                l.ids.forEach { id ->
                    Btn("${st.map[id]?.name}  ✕", Modifier.fillMaxWidth()) { set { it.copy(lists = it.lists.map { x -> if (x.name == l.name) x.copy(ids = x.ids - id) else x }) } }
                }
            }
        }
        Fold(tx("Logros", "Achievements")) {
            val volume = st.workouts.sumOf { summary(it, st.map).volume }
            val weeks = streak(st.workouts)
            Txt(tx("Racha: $weeks sem. · ${wt(volume, 0)} en total", "Streak: $weeks wk · ${wt(volume, 0)} in total"), size = 14)
            val n = st.workouts.size
            listOf(tx("Primer entreno", "First workout") to (n >= 1), tx("10 sesiones", "10 sessions") to (n >= 10), tx("50 sesiones", "50 sessions") to (n >= 50), tx("100 sesiones", "100 sessions") to (n >= 100),
                tx("4 semanas seguidas", "4 weeks in a row") to (weeks >= 4), tx("12 semanas seguidas", "12 weeks in a row") to (weeks >= 12), tx("100 t movidas", "100 t lifted") to (volume >= 1e5), tx("1000 t movidas", "1000 t lifted") to (volume >= 1e6))
                .forEach { (name, done) -> Txt("${if (done) "🏅" else "🔒"} $name", dim = !done, size = 14) }
        }
        Fold(tx("Copias de seguridad", "Backups")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("JSON", Modifier.weight(1f)) { json.launch("gymos-copia.json") }
                Btn("CSV", Modifier.weight(1f)) { csvFile.launch("gymos-series.csv") }
                Btn("PDF", Modifier.weight(1f)) { pdf.launch("gymos-historial.pdf") }
            }
            Btn(tx("Importar copia JSON", "Import JSON backup"), Modifier.fillMaxWidth()) { import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
            Txt(tx("Las copias de la versión web también se pueden importar aquí.", "Backups from the web version can also be imported here."), dim = true, size = 12)
            if (message.isNotEmpty()) Txt(message, size = 14)
        }
    }
    pickFor?.let { target ->
        ExercisePicker(onClose = { pickFor = null }) { ex ->
            pickFor = null
            if (target.isNotEmpty()) set { it.copy(lists = it.lists.map { l -> if (l.name == target && ex.id !in l.ids) l.copy(ids = l.ids + ex.id) else l }) }
            else if (s.strengthGoals.none { it.exId == ex.id }) set { it.copy(strengthGoals = it.strengthGoals + StrengthGoal(ex.id, 100.0)) }
        }
    }
}
