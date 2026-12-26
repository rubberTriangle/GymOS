package com.rubbertriangle.gymos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.data.Repo
import com.rubbertriangle.gymos.domain.*
import kotlin.math.roundToInt

@Composable
fun Tools() {
    val s = Repo.state.settings
    var w by remember { mutableDoubleStateOf(80.0) }
    var reps by remember { mutableDoubleStateOf(8.0) }
    var sets by remember { mutableDoubleStateOf(3.0) }
    var kg by remember { mutableDoubleStateOf(100.0) }
    var lb by remember { mutableDoubleStateOf(100.0) }
    var pct by remember { mutableDoubleStateOf(2.5) }
    var perSession by remember { mutableDoubleStateOf(4.0) }
    var perWeek by remember { mutableDoubleStateOf(2.0) }
    var allPlates by remember { mutableStateOf(false) }
    val one = e1rm(w, reps, s.formula)

    Section(tx("Calculadora de discos", "Plate calculator")) {
        PlatesView(null)
        Btn(if (allPlates) tx("Ocultar discos disponibles", "Hide available plates") else tx("Discos de tu gimnasio", "Your gym's plates"), Modifier.fillMaxWidth()) { allPlates = !allPlates }
        if (allPlates) {
            Grid(listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 0.5), 4) { p, m ->
                NumField((s.plates.firstOrNull { it.kg == p }?.pairs ?: 0).toDouble(), { v ->
                    if (v != null) Repo.saveSettings { it.copy(plates = it.plates.filter { x -> x.kg != p } + Plate(p, v.roundToInt())) }
                }, m, label = tx("${num(p, 2)} kg (pares)", "${num(p, 2)} kg (pairs)"), max = 20.0)
            }
            NumField(s.bar, { v -> if (v != null) Repo.saveSettings { it.copy(bar = v) } }, label = tx("Barra por defecto (kg)", "Default bar (kg)"))
        }
    }
    Section(tx("RM, porcentajes y volumen", "RM, percentages and volume")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(toDisp(w), { if (it != null) w = toKg(it) }, Modifier.weight(1f), label = tx("Peso (${s.unit})", "Weight (${s.unit})"))
            NumField(reps, { if (it != null) reps = it }, Modifier.weight(1f), label = "Reps")
            NumField(sets, { if (it != null) sets = it }, Modifier.weight(1f), label = tx("Series", "Sets"))
        }
        Txt(tx("Volumen: ${wt(w * reps * sets)} · 1RM estimado: ${if (one > 0) wt(one) else "— (1 a 20 reps)"}", "Volume: ${wt(w * reps * sets)} · Estimated 1RM: ${if (one > 0) wt(one) else "— (1 to 20 reps)"}"))
        if (one > 0) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) { listOf(100, 95, 90, 85, 80, 75, 70, 65, 60, 50).forEach { Txt("$it %  ${wt(one * it / 100)}", size = 14) } }
            Column(Modifier.weight(1f)) { listOf(1, 2, 3, 5, 8, 10, 12, 15, 20).forEach { Txt("${it}RM  ${wt(nrm(one, it, s.formula))}", size = 14) } }
        }
    }
    Section(tx("Conversor", "Converter")) {
        NumField(kg, { if (it != null) kg = it }, label = "kg")
        Txt("= ${num(kg * LB, 2)} lb")
        NumField(lb, { if (it != null) lb = it }, label = "lb")
        Txt("= ${num(lb / LB, 2)} kg")
    }
    Section(tx("Incremento de carga", "Load increase")) {
        NumField(pct, { if (it != null) pct = it }, label = tx("Incremento % sobre ${wt(w)}", "% increase over ${wt(w)}"))
        Txt(tx("Siguiente carga: ${wt(w * (1 + pct / 100), 2)}", "Next load: ${wt(w * (1 + pct / 100), 2)}"))
    }
    Section(tx("Series semanales", "Weekly sets")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(perSession, { if (it != null) perSession = it }, Modifier.weight(1f), label = tx("Series por sesión", "Sets per session"))
            NumField(perWeek, { if (it != null) perWeek = it }, Modifier.weight(1f), label = tx("Sesiones por semana", "Sessions per week"))
        }
        Txt(tx("${num(perSession * perWeek)} series por semana. Referencia habitual en hipertrofia: 10–20 por músculo.", "${num(perSession * perWeek)} sets per week. A common hypertrophy reference is 10–20 per muscle."))
    }
    Section(tx("Cronómetros", "Timers")) {
        Stopwatch(tx("Cuenta atrás", "Countdown"), countdown = true)
        Stopwatch(tx("Cronómetro", "Stopwatch"))
    }
}
