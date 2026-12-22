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

    const val CHANNEL_DAILY = "solo_daily_quests"
    const val CHANNEL_FOCUS = "solo_focus_timer"
    const val CHANNEL_DEADLINE = "solo_deadline_reset"
    const val CHANNEL_STREAK = "solo_streak_updates"

    const val TYPE_DAILY_REMINDER = "daily_reminder"
    const val TYPE_FOCUS_REMINDER = "focus_reminder"
    const val TYPE_DEADLINE = "quest_deadline"
    const val TYPE_DAILY_RESET = "daily_reset"
    const val TYPE_STREAK = "streak_update"
    const val TYPE_FOCUS_COMPLETE = "focus_complete"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_DAILY,
                context.getString(R.string.notif_channel_daily),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Daily System quest reminders" },
            NotificationChannel(
                CHANNEL_FOCUS,
                context.getString(R.string.notif_channel_focus),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Lock-In focus session alerts and completions" },
            NotificationChannel(
                CHANNEL_DEADLINE,
                context.getString(R.string.notif_channel_deadline),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Quest deadlines and midnight daily reset alerts" },
            NotificationChannel(
                CHANNEL_STREAK,
                context.getString(R.string.notif_channel_streak),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Streak milestones and rank promotion alerts" }
        )
        mgr.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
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
            .setSmallIcon(R.drawable.ic_notif_solo)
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
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; safely ignore
        }
    }

    fun sendByType(context: Context, type: String) {
        when (type) {
            TYPE_DAILY_REMINDER -> sendNotification(
                context, 1001, CHANNEL_DAILY,
                "Daily Quests Ready",
                "Your daily training protocol awaits. Complete quests to earn EXP and protect your streak."
            )
            TYPE_FOCUS_REMINDER -> sendNotification(
                context, 1002, CHANNEL_FOCUS,
                "Lock-In Reminder",
                "Time to enter deep focus. One 25-minute Pomodoro block grants +130 EXP."
            )
            TYPE_DEADLINE -> sendNotification(
                context, 1003, CHANNEL_DEADLINE,
                "Quest Deadline Soon",
                "Daily quests reset tonight. Finish remaining objectives to keep your streak strong."
            )
            TYPE_DAILY_RESET -> sendNotification(
                context, 1004, CHANNEL_DEADLINE,
                "Daily Cycle Refreshed",
                "A new cycle has begun. Your daily quests are ready."
            )
            TYPE_STREAK -> sendNotification(
                context, 1005, CHANNEL_STREAK,
                "Streak Check-In",
                "Keep your momentum going—complete one quest or focus block today."
            )
            TYPE_FOCUS_COMPLETE -> sendNotification(
                context, 1006, CHANNEL_FOCUS,
                "Lock-In Complete",
                "Focus cycle cleared! EXP and attribute progress have been added to your status."
            )
        }
    }
}
