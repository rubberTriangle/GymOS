package com.rubbertriangle.gymos.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rubbertriangle.gymos.domain.*
import com.rubbertriangle.gymos.rest.RestAlarm
import java.util.concurrent.Executors

data class AppState(
    val loaded: Boolean = false,
    val workouts: List<Workout> = emptyList(),
    val active: Workout? = null,
    val routines: List<Routine> = emptyList(),
    val body: List<Body> = emptyList(),
    val settings: Settings = Settings(),
    val exercises: List<Exercise> = EXERCISES,
    val map: ExMap = EXERCISES.associateBy { it.id },
    val error: String? = null,
)

object Repo {
    var state by mutableStateOf(AppState())
        private set

    private val records = LinkedHashMap<String, Rec>()
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var db: Db
    private lateinit var app: Context
    private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        db = Db(app)
        io.execute {
            val result = runCatching { db.all() }
            main.post {
                result.getOrNull()?.forEach { records[it.id] = it }
                rebuild(if (result.isFailure) tx("No se pudo leer la base de datos.", "The database could not be read.") else null)
            }
        }
    }

    private fun rebuild(error: String? = state.error) {
        val live = records.values.filter { !it.del }
        val custom = live.mapNotNull { it.data as? Exercise }
        val ids = custom.map { it.id }.toSet()
        val settings = live.firstOrNull { it.kind == "settings" }?.data as Settings? ?: Settings()
        Lang.en = settings.lang == "en"
        // Los avisos pueden llegar con la app cerrada: el idioma se guarda también aquí.
        app.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("lang", settings.lang).apply()
        val all = EXERCISES.filter { it.id !in ids }.map(::localized) + custom
        state = AppState(
            loaded = true,
            workouts = live.filter { it.kind == "workout" }.map { it.data as Workout }.sortedByDescending { it.start },
            active = live.firstOrNull { it.kind == "active" }?.data as Workout?,
            routines = live.mapNotNull { it.data as? Routine },
            body = live.mapNotNull { it.data as? Body }.sortedBy { it.date },
            settings = settings,
            exercises = all,
            map = all.associateBy { it.id },
            error = error,
        )
    }

    private fun persist(list: List<Rec>) = io.execute {
        runCatching { db.save(list) }.onFailure {
            main.post { state = state.copy(error = tx("No se pudo guardar. Exporta una copia desde Perfil.", "Could not save. Export a backup from Profile.")) }
        }
    }

    private fun put(kind: String, id: String, data: Any?, del: Boolean = false) {
        if (!state.loaded) return
        val key = if (kind == "active" || kind == "settings") kind else id
        val r = Rec(key, kind, maxOf(System.currentTimeMillis(), (records[key]?.u ?: 0) + 1), del, if (del) null else data)
        records[key] = r
        persist(listOf(r))
        rebuild()
        if (kind == "active") RestAlarm.sync(app, state.active, state.settings)
    }

    fun setActive(w: Workout) = put("active", "active", w)
    fun discardActive() = put("active", "active", null, true)
    fun saveWorkout(w: Workout) = put("workout", w.id, w)
    fun saveExercise(e: Exercise) = put("exercise", e.id, e)
    fun saveRoutine(r: Routine) = put("routine", r.id, r)
    fun saveBody(b: Body) = put("body", b.id, b)
    fun saveSettings(change: (Settings) -> Settings) = put("settings", "settings", change(state.settings))
    fun delete(kind: String, id: String) = put(kind, id, null, true)

    fun backup() = writeBackup(records.values)

    /** Combina una copia: gana el cambio más reciente. Devuelve cuántos registros entraron. */
    fun import(text: String): Int {
        val changed = readBackup(text).filter { (records[it.id]?.u ?: -1) < it.u }
        changed.forEach { records[it.id] = it }
        if (changed.isNotEmpty()) persist(changed)
        rebuild()
        return changed.size
    }
}
