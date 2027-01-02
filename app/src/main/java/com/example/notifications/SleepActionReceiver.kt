package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmTone
import com.example.data.model.DayScheduleHelper
import com.example.data.model.NotificationLogEntity
import com.example.util.SoundManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles background Sleep Module broadcasts:
 * - Advance bedtime reminder (e.g., 30 min before bedtime)
 * - Bedtime reminder with Start Sleep Mode / Postpone 15m / Dismiss
 * - Sleep Wake-Up alarm routed to AlarmForegroundService
 */
class SleepActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, 0L)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "Night Sleep Schedule"
        val bedtimeSound = intent.getStringExtra(EXTRA_BEDTIME_SOUND) ?: AlarmTone.SOFT_BELL.id
        val wakeSound = intent.getStringExtra(EXTRA_WAKE_SOUND) ?: AlarmTone.RISE_TONE.id
        val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.85f)
        val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
        val snoozeMins = intent.getIntExtra(EXTRA_SNOOZE_MINS, 10)
        val isAdvance = intent.getBooleanExtra(EXTRA_IS_ADVANCE, false)
        val customSoundUri = intent.getStringExtra(EXTRA_CUSTOM_SOUND_URI).orEmpty()
        val soundId = intent.getStringExtra(EXTRA_SOUND_ID).orEmpty()
        val isSnooze = intent.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false)
        val snoozeOwnerScope = intent.getStringExtra(SystemAlarmScheduler.EXTRA_SNOOZE_OWNER_SCOPE).orEmpty()
        val notifId = if (isAdvance) 7500 + scheduleId.toInt() else 7000 + scheduleId.toInt()

        when (intent.action) {
            ACTION_BEDTIME_DISMISS -> {
                SoundManager.stopActiveAlarmSound()
                NotificationManagerCompat.from(context).cancel(notifId)
            }
            ACTION_BEDTIME_POSTPONE -> {
                SoundManager.stopActiveAlarmSound()
                NotificationManagerCompat.from(context).cancel(notifId)
                SystemAlarmScheduler.scheduleOneTimeBedtimePostpone(
                    context = context,
                    scheduleId = scheduleId,
                    label = label,
                    bedtimeSound = bedtimeSound,
                    vibrate = vibrate,
                    delayMinutes = 15
                )
            }
            ACTION_BEDTIME_FIRE, ACTION_BEDTIME_ADVANCE -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = SoloSystemDatabase.getInstance(context)
                        val entity = if (scheduleId > 0L) db.sleepScheduleDao().getById(scheduleId) else null
                        if (entity != null && entity.isEnabled) {
                            // Schedule next recurring bedtime & advance reminder
                            SystemAlarmScheduler.scheduleSleepSchedule(context, entity)
                        }

                        val title = if (isAdvance) "Bedtime Approaching" else "Time for Sleep Mode"
                        val body = if (isAdvance) {
                            "$label starts in ${entity?.advanceReminderMinutes ?: 30} min. Begin winding down away from bright screens."
                        } else {
                            "$label is scheduled now. Activate Sleep Mode to quiet distractions and protect your rest."
                        }

                        if (NotificationHelper.hasNotificationPermission(context)) {
                            ensureBedtimeChannel(context)
                            showBedtimeNotification(
                                context = context,
                                notifId = notifId,
                                scheduleId = scheduleId,
                                title = title,
                                body = body,
                                label = label,
                                bedtimeSound = bedtimeSound,
                                vibrate = vibrate,
                                isAdvance = isAdvance
                            )
                        }

                        if (vibrate) vibrateGently(context)
                        SoundManager.playAlarmPreview(context, AlarmTone.fromId(bedtimeSound))

                        db.notificationLogDao().insert(
                            NotificationLogEntity(
                                title = title,
                                message = body,
                                type = "SLEEP"
                            )
                        )
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_WAKE_FIRE -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val activeScope = PendingSnoozeStore.resolveActiveScope(context)
                        val consumedSnooze = if (isSnooze) {
                            if (snoozeOwnerScope.isNotBlank() && snoozeOwnerScope != activeScope) {
                                return@launch
                            }
                            val consumed = PendingSnoozeStore.consume(
                                context,
                                activeScope,
                                scheduleId,
                                AlarmForegroundService.KIND_SLEEP_WAKE
                            )
                            if (snoozeOwnerScope.isNotBlank() && consumed == null) {
                                return@launch
                            }
                            consumed
                        } else null

                        val db = SoloSystemDatabase.getInstance(context)
                        val entity = if (scheduleId > 0L) db.sleepScheduleDao().getById(scheduleId) else null
                        val finalLabel = entity?.let { "Wake Up · ${it.label}" } ?: consumedSnooze?.label ?: label
                        val finalSound = entity?.wakeSoundType ?: consumedSnooze?.soundType ?: wakeSound
                        val finalVol = entity?.wakeVolume ?: consumedSnooze?.volume ?: volume
                        val finalVibrate = entity?.vibrate ?: consumedSnooze?.vibrate ?: vibrate
                        val finalSnooze = consumedSnooze?.snoozeMins ?: entity?.snoozeDurationMinutes ?: snoozeMins
                        val resolvedCustomUri = consumedSnooze?.customSoundUri?.ifBlank { null } ?: customSoundUri
                        val resolvedSoundId = consumedSnooze?.soundId?.ifBlank { null } ?: soundId

                        if (!isSnooze && entity != null && entity.isEnabled) {
                            // Reschedule tomorrow's recurring wake-up alarm on normal fire only.
                            SystemAlarmScheduler.scheduleSleepSchedule(context, entity)
                        }

                        db.notificationLogDao().insert(
                            NotificationLogEntity(
                                title = if (isSnooze) "$finalLabel (Snoozed)" else finalLabel,
                                message = "Wake-up alarm triggered at ${
                                    DayScheduleHelper.formatTime(
                                        java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                                        java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)
                                    )
                                }",
                                type = "ALARM"
                            )
                        )

                        AlarmForegroundService.startRinging(
                            context = context,
                            scheduleId = scheduleId,
                            label = finalLabel,
                            soundType = finalSound,
                            vibrate = finalVibrate,
                            volume = finalVol,
                            snoozeMins = finalSnooze,
                            kind = AlarmForegroundService.KIND_SLEEP_WAKE,
                            customSoundUri = resolvedCustomUri,
                            soundId = resolvedSoundId
                        )
                    } finally {
                        pending?.finish()
                    }
                }
            }
        }
    }

    private fun showBedtimeNotification(
        context: Context,
        notifId: Int,
        scheduleId: Long,
        title: String,
        body: String,
        label: String,
        bedtimeSound: String,
        vibrate: Boolean,
        isAdvance: Boolean
    ) {
        val startSleepIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SLEEP_MODE, true)
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        val startSleepPi = PendingIntent.getActivity(
            context,
            notifId + 10,
            startSleepIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val postponePi = PendingIntent.getBroadcast(
            context,
            notifId + 20,
            Intent(context, SleepActionReceiver::class.java).apply {
                action = ACTION_BEDTIME_POSTPONE
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(EXTRA_LABEL, label)
                putExtra(EXTRA_BEDTIME_SOUND, bedtimeSound)
                putExtra(EXTRA_VIBRATE, vibrate)
                putExtra(EXTRA_IS_ADVANCE, isAdvance)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = PendingIntent.getBroadcast(
            context,
            notifId + 30,
            Intent(context, SleepActionReceiver::class.java).apply {
                action = ACTION_BEDTIME_DISMISS
                putExtra(EXTRA_SCHEDULE_ID, scheduleId)
                putExtra(EXTRA_IS_ADVANCE, isAdvance)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_BEDTIME)
            .setSmallIcon(R.drawable.ic_notif_system)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(startSleepPi)
            .addAction(0, "Start Sleep Mode", startSleepPi)
            .addAction(0, "Postpone 15m", postponePi)
            .addAction(0, "Dismiss", dismissPi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notif)
        } catch (_: SecurityException) {}
    }

    private fun vibrateGently(context: Context) {
        try {
            val pattern = longArrayOf(0, 180, 160, 180)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(pattern, -1)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun ensureBedtimeChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_BEDTIME,
            "Sleep & Bedtime Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled bedtime wind-down alerts and Sleep Mode triggers"
            setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    companion object {
        const val CHANNEL_BEDTIME = "system_sleep_bedtime_v1"

        const val ACTION_BEDTIME_ADVANCE = "com.example.SLEEP_BEDTIME_ADVANCE"
        const val ACTION_BEDTIME_FIRE = "com.example.SLEEP_BEDTIME_FIRE"
        const val ACTION_BEDTIME_POSTPONE = "com.example.SLEEP_BEDTIME_POSTPONE"
        const val ACTION_BEDTIME_DISMISS = "com.example.SLEEP_BEDTIME_DISMISS"
        const val ACTION_WAKE_FIRE = "com.example.SLEEP_WAKE_FIRE"

        const val EXTRA_SCHEDULE_ID = "extra_sleep_schedule_id"
        const val EXTRA_LABEL = "extra_sleep_label"
        const val EXTRA_BEDTIME_SOUND = "extra_sleep_bedtime_sound"
        const val EXTRA_WAKE_SOUND = "extra_sleep_wake_sound"
        const val EXTRA_VOLUME = "extra_sleep_volume"
        const val EXTRA_VIBRATE = "extra_sleep_vibrate"
        const val EXTRA_SNOOZE_MINS = "extra_sleep_snooze_mins"
        const val EXTRA_IS_ADVANCE = "extra_sleep_is_advance"
        const val EXTRA_OPEN_SLEEP_MODE = "extra_open_sleep_mode"
        const val EXTRA_CUSTOM_SOUND_URI = "extra_sleep_custom_sound_uri"
        const val EXTRA_SOUND_ID = "extra_sleep_sound_id"
    }
}
