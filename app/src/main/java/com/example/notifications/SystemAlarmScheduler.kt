package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.model.PlayerProfileEntity
import java.util.Calendar

object SystemAlarmScheduler {

    private const val REQ_DAILY = 2001
    private const val REQ_FOCUS = 2002
    private const val REQ_DEADLINE = 2003
    private const val REQ_RESET = 2004
    private const val REQ_STREAK = 2005

    fun scheduleAll(context: Context, player: PlayerProfileEntity) {
        if (player.notifDailyEnabled) {
            scheduleDailyAlarm(
                context, REQ_DAILY, NotificationHelper.TYPE_DAILY_REMINDER,
                player.reminderHour, player.reminderMinute
            )
        } else {
            cancelAlarm(context, REQ_DAILY)
        }

        if (player.notifFocusEnabled) {
            scheduleDailyAlarm(
                context, REQ_FOCUS, NotificationHelper.TYPE_FOCUS_REMINDER,
                14, 0
            )
        } else {
            cancelAlarm(context, REQ_FOCUS)
        }

        if (player.notifDeadlineEnabled) {
            scheduleDailyAlarm(
                context, REQ_DEADLINE, NotificationHelper.TYPE_DEADLINE,
                20, 30
            )
        } else {
            cancelAlarm(context, REQ_DEADLINE)
        }

        if (player.notifResetEnabled) {
            scheduleDailyAlarm(
                context, REQ_RESET, NotificationHelper.TYPE_DAILY_RESET,
                0, 5
            )
        } else {
            cancelAlarm(context, REQ_RESET)
        }

        if (player.notifStreakEnabled) {
            scheduleDailyAlarm(
                context, REQ_STREAK, NotificationHelper.TYPE_STREAK,
                19, 0
            )
        } else {
            cancelAlarm(context, REQ_STREAK)
        }
    }

    private fun scheduleDailyAlarm(
        context: Context,
        requestCode: Int,
        type: String,
        hour: Int,
        minute: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SystemNotificationReceiver::class.java).apply {
            putExtra(SystemNotificationReceiver.EXTRA_TYPE, type)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Inexact repeating avoids SCHEDULE_EXACT_ALARM special permission while remaining battery-friendly.
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    private fun cancelAlarm(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SystemNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleCustomAlarm(context: Context, alarmId: Long, label: String, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = 6000 + alarmId.toInt().coerceAtLeast(0)
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_FIRE
            putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmActionReceiver.EXTRA_ALARM_LABEL, label)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    fun cancelCustomAlarm(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = 6000 + alarmId.toInt().coerceAtLeast(0)
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_FIRE
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
    }
}
