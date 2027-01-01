package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.model.AlarmEntity
import com.example.data.model.DayScheduleHelper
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
        soundId: String = ""
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMs = System.currentTimeMillis() + snoozeMins.coerceIn(1, 60) * 60_000L
        val reqCode = BASE_SNOOZE + (alarmId.toInt().coerceAtLeast(0) % 500)
        val intent = if (kind == AlarmForegroundService.KIND_SLEEP_WAKE) {
            Intent(context, SleepActionReceiver::class.java).apply {
                action = SleepActionReceiver.ACTION_WAKE_FIRE
                putExtra(SleepActionReceiver.EXTRA_SCHEDULE_ID, alarmId)
                putExtra(SleepActionReceiver.EXTRA_LABEL, label)
                putExtra(SleepActionReceiver.EXTRA_WAKE_SOUND, soundType)
                putExtra(SleepActionReceiver.EXTRA_VOLUME, volume)
                putExtra(SleepActionReceiver.EXTRA_VIBRATE, vibrate)
                putExtra(SleepActionReceiver.EXTRA_SNOOZE_MINS, snoozeMins)
                putExtra(SleepActionReceiver.EXTRA_CUSTOM_SOUND_URI, customSoundUri)
                putExtra(SleepActionReceiver.EXTRA_SOUND_ID, soundId)
            }
        } else {
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_FIRE
                putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmActionReceiver.EXTRA_ALARM_LABEL, label)
                putExtra(AlarmActionReceiver.EXTRA_SOUND_TYPE, soundType)
                putExtra(AlarmActionReceiver.EXTRA_VIBRATE, vibrate)
                putExtra(AlarmActionReceiver.EXTRA_CUSTOM_SOUND_URI, customSoundUri)
                putExtra(AlarmActionReceiver.EXTRA_SOUND_ID, soundId)
            }
        }
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockOrFallback(context, am, reqCode, triggerAtMs, pi)
    }

    fun cancelSnoozeAlarm(context: Context, alarmId: Long, kind: String = AlarmForegroundService.KIND_CUSTOM) {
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

    fun cancelAllAlarmsAndReminders(
        context: Context,
        customAlarms: List<AlarmEntity>,
        sleepSchedules: List<SleepScheduleEntity>
    ) {
        listOf(REQ_DAILY, REQ_FOCUS, REQ_DEADLINE, REQ_RESET, REQ_STREAK).forEach { reqCode ->
            cancelSystemNotification(context, reqCode)
        }
        customAlarms.forEach { alarm ->
            cancelCustomAlarm(context, alarm.id)
            cancelSnoozeAlarm(context, alarm.id, AlarmForegroundService.KIND_CUSTOM)
        }
        sleepSchedules.forEach { schedule ->
            cancelSleepSchedule(context, schedule.id)
            cancelSnoozeAlarm(context, schedule.id, AlarmForegroundService.KIND_SLEEP_WAKE)
        }
        // Also clear any fallback snooze booked with id 0.
        cancelSnoozeAlarm(context, 0L, AlarmForegroundService.KIND_CUSTOM)
        cancelSnoozeAlarm(context, 0L, AlarmForegroundService.KIND_SLEEP_WAKE)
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
