package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmTone
import com.example.data.model.DayScheduleHelper
import com.example.data.model.NotificationLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives custom/habit/training alarm triggers and delegates playback to AlarmForegroundService
 * so looping sound, vibration, wake lock, and full-screen alarm UI survive background kills.
 */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L)
        val label = intent.getStringExtra(EXTRA_ALARM_LABEL) ?: "SYSTEM Alarm"
        val soundType = intent.getStringExtra(EXTRA_SOUND_TYPE) ?: AlarmTone.SYSTEM_CHIME.id
        val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
        val repeatCsv = intent.getStringExtra(EXTRA_REPEAT_CSV).orEmpty()
        val intentCustomSoundUri = intent.getStringExtra(EXTRA_CUSTOM_SOUND_URI).orEmpty()
        val intentSoundId = intent.getStringExtra(EXTRA_SOUND_ID).orEmpty()
        val notifId = 4000 + alarmId.toInt().coerceAtLeast(0)

        when (intent.action) {
            ACTION_DISMISS -> {
                NotificationManagerCompat.from(context).cancel(notifId)
                AlarmForegroundService.sendAction(context, AlarmForegroundService.ACTION_STOP, alarmId = alarmId)
            }
            ACTION_SNOOZE -> {
                val meta = if (alarmId > 0L) {
                    com.example.data.repository.ClockPreferencesStore.loadAlarmMeta(context, alarmId)
                } else com.example.data.repository.AlarmMeta()
                val soundPrefs = com.example.data.repository.SoundPreferencesStore.loadPreferences(context)
                val resolvedVolume = if (meta.volume > 0f) meta.volume else soundPrefs.alarmVolume
                val mins = intent.getIntExtra(EXTRA_SNOOZE_MINS, meta.snoozeMinutes).coerceIn(1, 60)
                NotificationManagerCompat.from(context).cancel(notifId)
                AlarmForegroundService.sendAction(
                    context = context,
                    action = AlarmForegroundService.ACTION_SNOOZE,
                    alarmId = alarmId,
                    label = label,
                    soundType = soundType,
                    vibrate = vibrate,
                    volume = resolvedVolume,
                    snoozeMins = mins,
                    kind = AlarmForegroundService.KIND_CUSTOM,
                    customSoundUri = meta.customSoundUri.ifBlank { intentCustomSoundUri },
                    soundId = meta.soundId.ifBlank { intentSoundId }
                )
            }
            else -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = SoloSystemDatabase.getInstance(context)
                        val entity = if (alarmId > 0L) db.alarmDao().getById(alarmId) else null
                        val finalLabel = entity?.label ?: label
                        val finalSound = entity?.soundType ?: soundType
                        val finalVibrate = entity?.vibrate ?: vibrate
                        val finalRepeat = entity?.repeatDaysCsv ?: repeatCsv

                        // Reschedule next occurrence (or turn off one-time alarm)
                        if (entity != null) {
                            if (DayScheduleHelper.parseDays(finalRepeat).isEmpty()) {
                                db.alarmDao().update(entity.copy(isEnabled = false, lastTriggeredAt = System.currentTimeMillis()))
                            } else {
                                db.alarmDao().update(entity.copy(lastTriggeredAt = System.currentTimeMillis()))
                                SystemAlarmScheduler.scheduleCustomAlarm(context, entity)
                            }
                        }

                        db.notificationLogDao().insert(
                            NotificationLogEntity(
                                title = "Alarm: $finalLabel",
                                message = "Triggered at ${
                                    DayScheduleHelper.formatTime(
                                        java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                                        java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)
                                    )
                                }",
                                type = "ALARM"
                            )
                        )

                        val meta = if (alarmId > 0L) {
                            com.example.data.repository.ClockPreferencesStore.loadAlarmMeta(context, alarmId)
                        } else com.example.data.repository.AlarmMeta()
                        val soundPrefs = com.example.data.repository.SoundPreferencesStore.loadPreferences(context)
                        val resolvedVolume = if (meta.volume > 0f) meta.volume else soundPrefs.alarmVolume

                        AlarmForegroundService.startRinging(
                            context = context,
                            alarmId = alarmId,
                            label = finalLabel,
                            soundType = finalSound,
                            vibrate = finalVibrate,
                            volume = resolvedVolume,
                            snoozeMins = meta.snoozeMinutes,
                            kind = AlarmForegroundService.KIND_CUSTOM,
                            customSoundUri = meta.customSoundUri.ifBlank { intentCustomSoundUri },
                            soundId = meta.soundId.ifBlank { intentSoundId }
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ALARMS_V2 = "system_custom_alarms_v2"
        const val ACTION_FIRE = "com.example.ALARM_FIRE"
        const val ACTION_SNOOZE = "com.example.ALARM_SNOOZE"
        const val ACTION_DISMISS = "com.example.ALARM_DISMISS"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_SOUND_TYPE = "extra_alarm_sound_type"
        const val EXTRA_VIBRATE = "extra_alarm_vibrate"
        const val EXTRA_REPEAT_CSV = "extra_alarm_repeat_csv"
        const val EXTRA_SNOOZE_MINS = "extra_snooze_mins"
        const val EXTRA_CUSTOM_SOUND_URI = "extra_alarm_custom_sound_uri"
        const val EXTRA_SOUND_ID = "extra_alarm_sound_id"
    }
}
