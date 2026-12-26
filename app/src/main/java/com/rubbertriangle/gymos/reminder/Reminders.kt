package com.rubbertriangle.gymos.reminder

import com.rubbertriangle.gymos.domain.Lang
import com.rubbertriangle.gymos.domain.tx
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rubbertriangle.gymos.MainActivity
import com.rubbertriangle.gymos.R
import com.rubbertriangle.gymos.domain.nextReminder
import com.rubbertriangle.gymos.rest.RestAlarm
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Recordatorios de entrenamiento. Son ajustes de este teléfono: no van en la copia JSON. */
data class ReminderConfig(val days: Set<Int> = emptySet(), val hour: Int = 18, val minute: Int = 0)

object Reminders {
    private fun prefs(c: Context) = c.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun load(c: Context): ReminderConfig {
        val p = prefs(c)
        val days = p.getString("days", "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }.toSet()
        return ReminderConfig(days, p.getInt("hour", 18), p.getInt("minute", 0))
    }

    fun save(c: Context, config: ReminderConfig) {
        prefs(c).edit().putString("days", config.days.joinToString(",")).putInt("hour", config.hour).putInt("minute", config.minute).apply()
        schedule(c)
    }

    /** Programa solo el siguiente aviso; al dispararse se programa el posterior. */
    fun schedule(c: Context) {
        val alarms = c.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(c, 1, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.cancel(pending)
        val config = load(c)
        val next = nextReminder(config.days, LocalTime.of(config.hour, config.minute), LocalDateTime.now()) ?: return
        // Alarma no exacta: un recordatorio puede llegar unos minutos tarde sin problema.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending)
    }

    fun show(c: Context) {
        if (!RestAlarm.allowed(c)) return
        val notes = c.getSystemService(NotificationManager::class.java)
        notes.createNotificationChannel(NotificationChannel("reminder", tx("Recordatorios de entreno", "Workout reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        notes.notify(3, Notification.Builder(c, "reminder").setSmallIcon(R.drawable.ic_stat).setContentTitle(tx("Hoy toca entrenar", "Time to train"))
            .setContentText(tx("Abre GYM OS para empezar la sesión.", "Open GYM OS to start your session.")).setAutoCancel(true).setContentIntent(open).build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Lang.en = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", "es") == "en"
        Reminders.show(context)
        Reminders.schedule(context)
    }
}

/** Las alarmas se pierden al reiniciar o actualizar, y la hora local puede cambiar. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val actions = listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED)
        if (intent.action in actions) Reminders.schedule(context)
    }
}
