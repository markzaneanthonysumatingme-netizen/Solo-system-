package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.DayScheduleHelper
import com.example.data.model.NotificationLogEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.model.UserProfileEntity
import java.util.Calendar

object SystemAlarmScheduler {

    private const val REQ_DAILY = 2001
    private const val REQ_FOCUS = 2002
    private const val REQ_DEADLINE = 2003
    private const val REQ_RESET = 2004
    private const val REQ_STREAK = 2005

    const val BASE_CUSTOM_ALARM = 6000
    const val BASE_BEDTIME_REMINDER = 7000
    const val BASE_BEDTIME_ADVANCE = 7500
    const val BASE_SLEEP_WAKE = 8000
    const val BASE_SNOOZE = 9000

    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_SNOOZE_OWNER_SCOPE = "extra_snooze_owner_scope"

    private const val BASE_MISSED_CUSTOM_NOTIF = 14000
    private const val BASE_MISSED_SLEEP_NOTIF = 18000

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else true
    }

    fun scheduleAll(context: Context, profile: UserProfileEntity) {
        if (profile.notifDailyEnabled) {
            scheduleDailyAlarm(context, REQ_DAILY, NotificationHelper.TYPE_DAILY_REMINDER, profile.reminderHour, profile.reminderMinute)
        } else cancelSystemNotification(context, REQ_DAILY)

        if (profile.notifFocusEnabled) {
            val clockSettings = com.example.data.repository.ClockPreferencesStore.loadSettings(context)
            scheduleDailyAlarm(
                context,
                REQ_FOCUS,
                NotificationHelper.TYPE_FOCUS_REMINDER,
                clockSettings.focusReminderHour,
                clockSettings.focusReminderMinute
            )
        } else cancelSystemNotification(context, REQ_FOCUS)

        if (profile.notifDeadlineEnabled) {
            scheduleDailyAlarm(context, REQ_DEADLINE, NotificationHelper.TYPE_DEADLINE, 20, 30)
        } else cancelSystemNotification(context, REQ_DEADLINE)

        if (profile.notifResetEnabled) {
            scheduleDailyAlarm(context, REQ_RESET, NotificationHelper.TYPE_DAILY_RESET, 0, 5)
        } else cancelSystemNotification(context, REQ_RESET)

        if (profile.notifStreakEnabled) {
            scheduleDailyAlarm(context, REQ_STREAK, NotificationHelper.TYPE_STREAK, 19, 0)
        } else cancelSystemNotification(context, REQ_STREAK)
    }

    private fun scheduleDailyAlarm(context: Context, requestCode: Int, type: String, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SystemNotificationReceiver::class.java).apply {
            putExtra(SystemNotificationReceiver.EXTRA_TYPE, type)
        }
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun cancelSystemNotification(context: Context, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SystemNotificationReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysCsv: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        val days = DayScheduleHelper.parseDays(repeatDaysCsv)

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (days.isEmpty()) {
            if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }
        for (offset in 0..7) {
            val candidate = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            if (days.contains(candidate.get(Calendar.DAY_OF_WEEK)) && candidate.timeInMillis > nowMillis) {
                return candidate.timeInMillis
            }
        }
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun scheduleCustomAlarm(context: Context, alarm: AlarmEntity): Long {
        if (!alarm.isEnabled) {
            cancelCustomAlarm(context, alarm.id)
            return 0L
        }
        val triggerAtMs = if (alarm.oneTimeEpochMs > System.currentTimeMillis()) {
            alarm.oneTimeEpochMs
        } else if (alarm.oneTimeEpochMs > 0L && DayScheduleHelper.parseDays(alarm.repeatDaysCsv).isEmpty()) {
            return 0L
        } else {
            computeNextTriggerMillis(alarm.hour, alarm.minute, alarm.repeatDaysCsv)
        }
        scheduleExactAt(context, alarm.id, alarm.label, alarm.soundType, alarm.vibrate, alarm.repeatDaysCsv, triggerAtMs)
        return triggerAtMs
    }

    fun scheduleExactAt(
        context: Context,
        alarmId: Long,
        label: String,
        soundType: String,
        vibrate: Boolean,
        repeatDaysCsv: String,
        triggerAtMs: Long
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = BASE_CUSTOM_ALARM + (alarmId.toInt().coerceAtLeast(0) % 900)
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_FIRE
            putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmActionReceiver.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmActionReceiver.EXTRA_SOUND_TYPE, soundType)
            putExtra(AlarmActionReceiver.EXTRA_VIBRATE, vibrate)
            putExtra(AlarmActionReceiver.EXTRA_REPEAT_CSV, repeatDaysCsv)
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockOrFallback(context, am, reqCode, triggerAtMs, pi)
    }

    fun cancelCustomAlarm(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = BASE_CUSTOM_ALARM + (alarmId.toInt().coerceAtLeast(0) % 900)
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_FIRE
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    fun scheduleSleepSchedule(context: Context, schedule: SleepScheduleEntity) {
        cancelSleepSchedule(context, schedule.id)
        if (!schedule.isEnabled) return
        val now = System.currentTimeMillis()
        val nextBedMs = computeNextTriggerMillis(schedule.bedtimeHour, schedule.bedtimeMinute, schedule.repeatDaysCsv, now)
        scheduleBedtimeReminder(context, schedule.id, schedule.label, schedule.bedtimeSoundType, schedule.vibrate, nextBedMs, false)
        if (schedule.advanceReminderMinutes > 0) {
            val adv = nextBedMs - schedule.advanceReminderMinutes * 60_000L
            if (adv > now + 10_000L) {
                scheduleBedtimeReminder(context, schedule.id, schedule.label, schedule.bedtimeSoundType, schedule.vibrate, adv, true)
            }
        }
        val nextWakeMs = computeNextTriggerMillis(schedule.wakeHour, schedule.wakeMinute, schedule.repeatDaysCsv, now)
        scheduleSleepWakeAlarm(
            context, schedule.id, "Wake Up · ${schedule.label}",
            schedule.wakeSoundType, schedule.wakeVolume, schedule.vibrate, schedule.snoozeDurationMinutes, nextWakeMs
        )
    }

    fun scheduleBedtimeReminder(
        context: Context, scheduleId: Long, label: String, bedtimeSound: String,
        vibrate: Boolean, triggerAtMs: Long, isAdvance: Boolean
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val base = if (isAdvance) BASE_BEDTIME_ADVANCE else BASE_BEDTIME_REMINDER
        val reqCode = base + (scheduleId.toInt().coerceAtLeast(0) % 450)
        val intent = Intent(context, SleepActionReceiver::class.java).apply {
            action = if (isAdvance) SleepActionReceiver.ACTION_BEDTIME_ADVANCE else SleepActionReceiver.ACTION_BEDTIME_FIRE
            putExtra(SleepActionReceiver.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(SleepActionReceiver.EXTRA_LABEL, label)
            putExtra(SleepActionReceiver.EXTRA_BEDTIME_SOUND, bedtimeSound)
            putExtra(SleepActionReceiver.EXTRA_VIBRATE, vibrate)
            putExtra(SleepActionReceiver.EXTRA_IS_ADVANCE, isAdvance)
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(am, triggerAtMs, pi)
    }

    fun scheduleOneTimeBedtimePostpone(
        context: Context, scheduleId: Long, label: String, bedtimeSound: String, vibrate: Boolean, delayMinutes: Int = 15
    ) {
        scheduleBedtimeReminder(
            context, scheduleId, label, bedtimeSound, vibrate, System.currentTimeMillis() + delayMinutes * 60_000L, false
        )
    }

    fun scheduleSleepWakeAlarm(
        context: Context, scheduleId: Long, label: String, wakeSound: String,
        volume: Float, vibrate: Boolean, snoozeMins: Int, triggerAtMs: Long
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = BASE_SLEEP_WAKE + (scheduleId.toInt().coerceAtLeast(0) % 900)
        val intent = Intent(context, SleepActionReceiver::class.java).apply {
            action = SleepActionReceiver.ACTION_WAKE_FIRE
            putExtra(SleepActionReceiver.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(SleepActionReceiver.EXTRA_LABEL, label)
            putExtra(SleepActionReceiver.EXTRA_WAKE_SOUND, wakeSound)
            putExtra(SleepActionReceiver.EXTRA_VOLUME, volume)
            putExtra(SleepActionReceiver.EXTRA_VIBRATE, vibrate)
            putExtra(SleepActionReceiver.EXTRA_SNOOZE_MINS, snoozeMins)
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockOrFallback(context, am, reqCode, triggerAtMs, pi)
    }

    fun scheduleSnoozeAlarm(
        context: Context,
        alarmId: Long,
        label: String,
        soundType: String,
        vibrate: Boolean,
        volume: Float,
        snoozeMins: Int,
        kind: String,
        customSoundUri: String = "",
        soundId: String = "",
        triggerAtMs: Long = System.currentTimeMillis() + snoozeMins.coerceIn(1, 60) * 60_000L,
        ownerScope: String = PendingSnoozeStore.resolveActiveScope(context)
    ) {
        val safeSnoozeMins = snoozeMins.coerceIn(1, 60)
        val entry = PendingSnooze(
            ownerScope = ownerScope,
            alarmId = alarmId,
            kind = kind,
            triggerAtMs = triggerAtMs,
            label = label,
            soundType = soundType,
            vibrate = vibrate,
            volume = volume,
            snoozeMins = safeSnoozeMins,
            customSoundUri = customSoundUri,
            soundId = soundId
        )
        PendingSnoozeStore.save(context, entry)
        scheduleSnoozePendingIntent(context, entry)
    }

    fun rescheduleSnoozeAlarm(context: Context, entry: PendingSnooze) {
        scheduleSnoozePendingIntent(context, entry)
    }

    private fun scheduleSnoozePendingIntent(context: Context, entry: PendingSnooze) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = BASE_SNOOZE + (entry.alarmId.toInt().coerceAtLeast(0) % 500)
        val intent = if (entry.kind == AlarmForegroundService.KIND_SLEEP_WAKE) {
            Intent(context, SleepActionReceiver::class.java).apply {
                action = SleepActionReceiver.ACTION_WAKE_FIRE
                putExtra(SleepActionReceiver.EXTRA_SCHEDULE_ID, entry.alarmId)
                putExtra(SleepActionReceiver.EXTRA_LABEL, entry.label)
                putExtra(SleepActionReceiver.EXTRA_WAKE_SOUND, entry.soundType)
                putExtra(SleepActionReceiver.EXTRA_VOLUME, entry.volume)
                putExtra(SleepActionReceiver.EXTRA_VIBRATE, entry.vibrate)
                putExtra(SleepActionReceiver.EXTRA_SNOOZE_MINS, entry.snoozeMins)
                putExtra(SleepActionReceiver.EXTRA_CUSTOM_SOUND_URI, entry.customSoundUri)
                putExtra(SleepActionReceiver.EXTRA_SOUND_ID, entry.soundId)
                putExtra(EXTRA_IS_SNOOZE, true)
                putExtra(EXTRA_SNOOZE_OWNER_SCOPE, entry.ownerScope)
            }
        } else {
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_FIRE
                putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, entry.alarmId)
                putExtra(AlarmActionReceiver.EXTRA_ALARM_LABEL, entry.label)
                putExtra(AlarmActionReceiver.EXTRA_SOUND_TYPE, entry.soundType)
                putExtra(AlarmActionReceiver.EXTRA_VIBRATE, entry.vibrate)
                putExtra(AlarmActionReceiver.EXTRA_CUSTOM_SOUND_URI, entry.customSoundUri)
                putExtra(AlarmActionReceiver.EXTRA_SOUND_ID, entry.soundId)
                putExtra(EXTRA_IS_SNOOZE, true)
                putExtra(EXTRA_SNOOZE_OWNER_SCOPE, entry.ownerScope)
            }
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockOrFallback(context, am, reqCode, entry.triggerAtMs, pi)
    }

    fun cancelSnoozeAlarm(
        context: Context,
        alarmId: Long,
        kind: String = AlarmForegroundService.KIND_CUSTOM,
        ownerScope: String = PendingSnoozeStore.resolveActiveScope(context)
    ) {
        PendingSnoozeStore.remove(context, ownerScope, alarmId, kind)
        if (ownerScope == PendingSnoozeStore.resolveActiveScope(context)) {
            cancelSnoozePendingIntent(context, alarmId, kind)
        }
    }

    /**
     * Cancels active AlarmManager snooze PendingIntents for [ownerScope] without deleting its
     * persisted records, so switching accounts or signing out never lets another account's
     * snooze ring while preserving it until that account returns.
     */
    fun cancelActiveOsSnoozeIntentsForScope(context: Context, ownerScope: String) {
        PendingSnoozeStore.getAllForScope(context, ownerScope).forEach { entry ->
            cancelSnoozePendingIntent(context, entry.alarmId, entry.kind)
        }
    }

    private fun cancelSnoozePendingIntent(context: Context, alarmId: Long, kind: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = BASE_SNOOZE + (alarmId.toInt().coerceAtLeast(0) % 500)
        val intent = if (kind == AlarmForegroundService.KIND_SLEEP_WAKE) {
            Intent(context, SleepActionReceiver::class.java).apply {
                action = SleepActionReceiver.ACTION_WAKE_FIRE
            }
        } else {
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_FIRE
            }
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    /**
     * Restores persisted snoozes belonging strictly to the currently active workspace scope.
     * - Future snoozes are rescheduled at their exact saved trigger time.
     * - Passed snoozes are atomically consumed, logged, and surfaced as one high-priority
     *   missed-alarm notification (ignoring Quiet Hours).
     * - One-time alarms keep their snooze even though firing set `isEnabled = false`.
     * - Deleted alarms (or disabled repeating alarms / sleep schedules) have their snooze cleared.
     */
    suspend fun restorePendingSnoozes(
        context: Context,
        db: SoloSystemDatabase,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val activeScope = PendingSnoozeStore.resolveActiveScope(context)
        val entries = PendingSnoozeStore.getAllForScope(context, activeScope)
        for (entry in entries) {
            try {
                val stillValid = when (entry.kind) {
                    AlarmForegroundService.KIND_SLEEP_WAKE -> {
                        if (entry.alarmId <= 0L) true
                        else db.sleepScheduleDao().getById(entry.alarmId)?.isEnabled == true
                    }
                    else -> {
                        if (entry.alarmId <= 0L) {
                            true
                        } else {
                            val entity = db.alarmDao().getById(entry.alarmId)
                            when {
                                entity == null -> false
                                DayScheduleHelper.parseDays(entity.repeatDaysCsv).isEmpty() -> true
                                else -> entity.isEnabled
                            }
                        }
                    }
                }

                if (!stillValid) {
                    cancelSnoozeAlarm(context, entry.alarmId, entry.kind, activeScope)
                    continue
                }

                if (entry.triggerAtMs > nowMs) {
                    rescheduleSnoozeAlarm(context, entry)
                } else {
                    val consumed = PendingSnoozeStore.consume(context, activeScope, entry.alarmId, entry.kind)
                        ?: continue
                    cancelSnoozePendingIntent(context, consumed.alarmId, consumed.kind)
                    val missedCal = Calendar.getInstance().apply { timeInMillis = consumed.triggerAtMs }
                    val formattedTime = DayScheduleHelper.formatTime(
                        missedCal.get(Calendar.HOUR_OF_DAY),
                        missedCal.get(Calendar.MINUTE)
                    )
                    val title = "Missed Alarm: ${consumed.label}"
                    val body = "Snoozed alarm set for $formattedTime passed while the app or device was inactive."
                    val notifId = if (consumed.kind == AlarmForegroundService.KIND_SLEEP_WAKE) {
                        BASE_MISSED_SLEEP_NOTIF + (consumed.alarmId.toInt().coerceAtLeast(0) % 1000)
                    } else {
                        BASE_MISSED_CUSTOM_NOTIF + (consumed.alarmId.toInt().coerceAtLeast(0) % 1000)
                    }
                    NotificationHelper.sendMissedAlarmNotification(context, notifId, title, body)
                    db.notificationLogDao().insert(
                        NotificationLogEntity(
                            title = title,
                            message = body,
                            type = "ALARM"
                        )
                    )
                }
            } catch (_: Throwable) {
                // Isolate per-entry failures so other snoozes still restore cleanly.
            }
        }
    }

    fun cancelAllAlarmsAndReminders(
        context: Context,
        customAlarms: List<AlarmEntity>,
        sleepSchedules: List<SleepScheduleEntity>
    ) {
        val activeScope = PendingSnoozeStore.resolveActiveScope(context)
        listOf(REQ_DAILY, REQ_FOCUS, REQ_DEADLINE, REQ_RESET, REQ_STREAK).forEach { reqCode ->
            cancelSystemNotification(context, reqCode)
        }
        customAlarms.forEach { alarm ->
            cancelCustomAlarm(context, alarm.id)
            cancelSnoozeAlarm(context, alarm.id, AlarmForegroundService.KIND_CUSTOM, activeScope)
        }
        sleepSchedules.forEach { schedule ->
            cancelSleepSchedule(context, schedule.id)
            cancelSnoozeAlarm(context, schedule.id, AlarmForegroundService.KIND_SLEEP_WAKE, activeScope)
        }
        // Clear any remaining persisted/fallback snoozes for this workspace scope.
        PendingSnoozeStore.getAllForScope(context, activeScope).forEach { entry ->
            cancelSnoozePendingIntent(context, entry.alarmId, entry.kind)
        }
        PendingSnoozeStore.clearScope(context, activeScope)
        cancelSnoozeAlarm(context, 0L, AlarmForegroundService.KIND_CUSTOM, activeScope)
        cancelSnoozeAlarm(context, 0L, AlarmForegroundService.KIND_SLEEP_WAKE, activeScope)
    }

    fun cancelSleepSchedule(context: Context, scheduleId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val offset = scheduleId.toInt().coerceAtLeast(0)
        listOf(
            Triple(BASE_BEDTIME_REMINDER + (offset % 450), SleepActionReceiver.ACTION_BEDTIME_FIRE, SleepActionReceiver::class.java),
            Triple(BASE_BEDTIME_ADVANCE + (offset % 450), SleepActionReceiver.ACTION_BEDTIME_ADVANCE, SleepActionReceiver::class.java),
            Triple(BASE_SLEEP_WAKE + (offset % 900), SleepActionReceiver.ACTION_WAKE_FIRE, SleepActionReceiver::class.java)
        ).forEach { (reqCode, act, cls) ->
            val intent = Intent(context, cls).apply { action = act }
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun scheduleAlarmClockOrFallback(
        context: Context, am: AlarmManager, reqCode: Int, triggerAtMs: Long, pi: PendingIntent
    ) {
        val showIntent = PendingIntent.getActivity(
            context, reqCode, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExactAlarms(context)) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showIntent), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    private fun scheduleExactOrFallback(am: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }
}
