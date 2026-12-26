package com.rubbertriangle.gymos.ui

import com.rubbertriangle.gymos.domain.tx
import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rubbertriangle.gymos.reminder.ReminderConfig
import com.rubbertriangle.gymos.reminder.Reminders
import com.rubbertriangle.gymos.rest.RestAlarm

@Composable
fun RemindersSection() {
    val context = LocalContext.current
    var config by remember { mutableStateOf(Reminders.load(context)) }
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> denied = !granted }
    fun set(next: ReminderConfig) {
        config = next
        Reminders.save(context, next)
        if (next.days.isNotEmpty() && Build.VERSION.SDK_INT >= 33 && !RestAlarm.allowed(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Fold(tx("Recordatorios", "Reminders")) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dayLetters().forEachIndexed { i, name ->
                val day = i + 1
                Btn(name, Modifier.weight(1f), primary = day in config.days) {
                    set(config.copy(days = if (day in config.days) config.days - day else config.days + day))
                }
            }
        }
        Btn(tx("Hora: %02d:%02d", "Time: %02d:%02d").format(config.hour, config.minute), Modifier.fillMaxWidth()) {
            TimePickerDialog(context, { _, h, m -> set(config.copy(hour = h, minute = m)) }, config.hour, config.minute, true).show()
        }
        Txt(if (config.days.isEmpty()) tx("Marca los días para activar el aviso.", "Pick days to turn the reminder on.") else tx("El aviso puede retrasarse unos minutos.", "The reminder may be a few minutes late."), dim = true, size = 12)
        if (denied) Txt(tx("Sin permiso de notificaciones no se mostrará ningún aviso.", "Without notification permission no reminder is shown."), size = 13)
    }
}
