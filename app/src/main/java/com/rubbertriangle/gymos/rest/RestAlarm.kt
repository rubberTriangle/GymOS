package com.rubbertriangle.gymos.rest

import com.rubbertriangle.gymos.domain.Lang
import com.rubbertriangle.gymos.domain.tx
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.rubbertriangle.gymos.MainActivity
import com.rubbertriangle.gymos.R
import com.rubbertriangle.gymos.domain.Settings
import com.rubbertriangle.gymos.domain.Workout

/** Avisa del fin del descanso aunque la app esté cerrada o la pantalla apagada. */
object RestAlarm {
    private const val RUNNING = 1
    private const val DONE = 2
    private var scheduled = 0L

    private fun pending(c: Context, s: Settings?): PendingIntent {
        val i = Intent(c, RestReceiver::class.java)
        if (s != null) i.putExtra("sound", s.sound).putExtra("vibrate", s.vibrate).putExtra("notify", s.notify)
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun open(c: Context): PendingIntent =
        PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)

    fun allowed(c: Context) = Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun sync(c: Context, w: Workout?, s: Settings) {
        val end = if (w?.restPaused == null) w?.restEndsAt?.toLong() ?: 0L else 0L
        val now = System.currentTimeMillis()
        if (end == scheduled) return
        scheduled = end
        val alarms = c.getSystemService(AlarmManager::class.java)
        val notes = c.getSystemService(NotificationManager::class.java)
        alarms.cancel(pending(c, null))
        notes.cancel(RUNNING)
        if (end <= now) return
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending(c, s))
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pending(c, s))
        notes.cancel(DONE)
        if (s.notify && allowed(c)) {
            notes.createNotificationChannel(NotificationChannel("running", tx("Descanso en curso", "Rest in progress"), NotificationManager.IMPORTANCE_LOW))
            val n = Notification.Builder(c, "running")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(tx("Descanso", "Rest"))
                .setWhen(end).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
                .setOngoing(true).setTimeoutAfter(end - now)
                .setContentIntent(open(c))
                .build()
            notes.notify(RUNNING, n)
        }
    }

    /** Aviso inmediato (descanso o temporizador terminado). */
    fun alert(c: Context, sound: Boolean, vibrate: Boolean, notify: Boolean) {
        val notes = c.getSystemService(NotificationManager::class.java)
        notes.cancel(RUNNING)
        if (notify && allowed(c)) {
            // Los canales no se pueden modificar: uno por combinación de sonido y vibración.
            val id = "done_${sound}_$vibrate"
            val channel = NotificationChannel(id, tx("Fin del descanso", "Rest finished"), NotificationManager.IMPORTANCE_HIGH)
            if (sound) channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
            else channel.setSound(null, null)
            channel.enableVibration(vibrate)
            if (vibrate) channel.vibrationPattern = longArrayOf(0, 250, 150, 250)
            notes.createNotificationChannel(channel)
            notes.notify(DONE, Notification.Builder(c, id).setSmallIcon(R.drawable.ic_stat).setContentTitle(tx("Descanso terminado", "Rest is over")).setContentText(tx("Siguiente serie", "Next set")).setAutoCancel(true).setTimeoutAfter(60_000).setContentIntent(open(c)).build())
        } else {
            if (vibrate) {
                val vibrator = c.getSystemService(Vibrator::class.java)
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1))
            }
            if (sound) ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90).startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700)
        }
    }
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Lang.en = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", "es") == "en"
        RestAlarm.alert(context, intent.getBooleanExtra("sound", true), intent.getBooleanExtra("vibrate", true), intent.getBooleanExtra("notify", true))
    }
}
