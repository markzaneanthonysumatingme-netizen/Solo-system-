package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.util.SoundEffect
import com.example.util.SoundManager

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val label = intent.getStringExtra(EXTRA_ALARM_LABEL) ?: "SYSTEM Alarm"
        val notifId = 4000 + alarmId.toInt().coerceAtLeast(0)

        when (intent.action) {
            ACTION_DISMISS -> {
                NotificationManagerCompat.from(context).cancel(notifId)
            }
            ACTION_SNOOZE -> {
                val mins = intent.getIntExtra(EXTRA_SNOOZE_MINS, 5)
                NotificationManagerCompat.from(context).cancel(notifId)
                val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val triggerIntent = Intent(context, AlarmActionReceiver::class.java).apply {
                    action = ACTION_FIRE
                    putExtra(EXTRA_ALARM_ID, alarmId)
                    putExtra(EXTRA_ALARM_LABEL, label)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    notifId + 1000,
                    triggerIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + mins * 60_000L,
                    pi
                )
            }
            else -> {
                if (!NotificationHelper.hasNotificationPermission(context)) return
                ensureAlarmChannel(context)
                SoundManager.playSfx(SoundEffect.ALARM)

                val openPending = PendingIntent.getActivity(
                    context,
                    notifId,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val dismissPending = PendingIntent.getBroadcast(
                    context,
                    notifId + 100,
                    Intent(context, AlarmActionReceiver::class.java).apply {
                        action = ACTION_DISMISS
                        putExtra(EXTRA_ALARM_ID, alarmId)
                        putExtra(EXTRA_ALARM_LABEL, label)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val snooze5 = PendingIntent.getBroadcast(
                    context,
                    notifId + 200,
                    Intent(context, AlarmActionReceiver::class.java).apply {
                        action = ACTION_SNOOZE
                        putExtra(EXTRA_ALARM_ID, alarmId)
                        putExtra(EXTRA_ALARM_LABEL, label)
                        putExtra(EXTRA_SNOOZE_MINS, 5)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val snooze10 = PendingIntent.getBroadcast(
                    context,
                    notifId + 300,
                    Intent(context, AlarmActionReceiver::class.java).apply {
                        action = ACTION_SNOOZE
                        putExtra(EXTRA_ALARM_ID, alarmId)
                        putExtra(EXTRA_ALARM_LABEL, label)
                        putExtra(EXTRA_SNOOZE_MINS, 10)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notif = NotificationCompat.Builder(context, CHANNEL_ALARMS)
                    .setSmallIcon(R.drawable.ic_notif_solo)
                    .setContentTitle(label)
                    .setContentText("SYSTEM reminder triggered. Tap to open or snooze.")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setAutoCancel(true)
                    .setContentIntent(openPending)
                    .addAction(0, "Snooze 5m", snooze5)
                    .addAction(0, "Snooze 10m", snooze10)
                    .addAction(0, "Dismiss", dismissPending)
                    .build()
                try {
                    NotificationManagerCompat.from(context).notify(notifId, notif)
                } catch (_: SecurityException) {}
            }
        }
    }

    private fun ensureAlarmChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ALARMS,
            "SYSTEM Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Custom scheduled alarms with snooze and dismiss"
            enableVibration(true)
        }
        mgr.createNotificationChannel(ch)
    }

    companion object {
        const val CHANNEL_ALARMS = "system_custom_alarms"
        const val ACTION_FIRE = "com.example.ALARM_FIRE"
        const val ACTION_SNOOZE = "com.example.ALARM_SNOOZE"
        const val ACTION_DISMISS = "com.example.ALARM_DISMISS"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_SNOOZE_MINS = "extra_snooze_mins"
    }
}
