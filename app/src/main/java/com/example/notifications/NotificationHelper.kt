package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_DAILY = "system_daily_reminders"
    const val CHANNEL_FOCUS = "system_focus_timer"
    const val CHANNEL_DEADLINE = "system_deadlines"
    const val CHANNEL_STREAK = "system_habit_streaks"
    const val CHANNEL_MISSED_ALARMS = "system_missed_alarms_v1"

    const val TYPE_DAILY_REMINDER = "daily_reminder"
    const val TYPE_FOCUS_REMINDER = "focus_reminder"
    const val TYPE_DEADLINE = "task_deadline"
    const val TYPE_DAILY_RESET = "daily_summary"
    const val TYPE_STREAK = "habit_checkin"
    const val TYPE_FOCUS_COMPLETE = "focus_complete"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_DAILY,
                context.getString(R.string.notif_channel_daily),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Daily habit and task check-in reminders" },
            NotificationChannel(
                CHANNEL_FOCUS,
                context.getString(R.string.notif_channel_focus),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Focus timer alerts and session completions" },
            NotificationChannel(
                CHANNEL_DEADLINE,
                context.getString(R.string.notif_channel_deadline),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Upcoming task deadlines and daily summaries" },
            NotificationChannel(
                CHANNEL_STREAK,
                context.getString(R.string.notif_channel_streak),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Habit consistency and streak reminders" },
            NotificationChannel(
                CHANNEL_MISSED_ALARMS,
                "Missed Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for snoozed alarms whose time passed while the device was off"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )
        mgr.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun sendNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        if (channelId != CHANNEL_FOCUS && com.example.data.repository.ClockPreferencesStore.isInQuietHoursNow(context)) {
            return
        }
        createChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_system)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_FOCUS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {}
    }

    /**
     * Posts a high-priority missed-alarm notification while intentionally bypassing Quiet Hours
     * so missed snoozed alarms after a restart are never silently suppressed.
     */
    fun sendMissedAlarmNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED_ALARMS)
            .setSmallIcon(R.drawable.ic_notif_system)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {}
    }

    fun sendByType(context: Context, type: String) {
        when (type) {
            TYPE_DAILY_REMINDER -> sendNotification(
                context, 1001, CHANNEL_DAILY,
                "Daily Check-In",
                "Review today's tasks, habits, and schedule."
            )
            TYPE_FOCUS_REMINDER -> sendNotification(
                context, 1002, CHANNEL_FOCUS,
                "Focus Session Reminder",
                "Set aside a quiet block to finish your top priority."
            )
            TYPE_DEADLINE -> sendNotification(
                context, 1003, CHANNEL_DEADLINE,
                "Upcoming Deadlines",
                "Check any remaining tasks scheduled for today."
            )
            TYPE_DAILY_RESET -> sendNotification(
                context, 1004, CHANNEL_DEADLINE,
                "New Day Ready",
                "Today's habits and schedule are ready."
            )
            TYPE_STREAK -> sendNotification(
                context, 1005, CHANNEL_STREAK,
                "Habit Consistency",
                "Log today's habits to keep your streaks moving."
            )
            TYPE_FOCUS_COMPLETE -> sendNotification(
                context, 1006, CHANNEL_FOCUS,
                "Focus Session Complete",
                "Your timed focus session has ended."
            )
        }
    }
}
