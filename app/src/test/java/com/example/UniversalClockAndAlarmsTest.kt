package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountWorkspaceStore
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.repository.AlarmMeta
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.TimeFormatMode
import com.example.notifications.AlarmActionReceiver
import com.example.notifications.AlarmForegroundService
import com.example.notifications.NotificationHelper
import com.example.notifications.PendingSnooze
import com.example.notifications.PendingSnoozeStore
import com.example.notifications.SleepActionReceiver
import com.example.notifications.SystemAlarmScheduler
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ClockTimeMath
import com.example.ui.theme.SystemTheme
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversalClockAndAlarmsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("system_clock_alarm_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        PendingSnoozeStore.clearAll(context)
        context.getSharedPreferences("system_account_workspace_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        DateTimeUtils.globalUse24Hour = false
    }

    @Test
    fun clockTimeMath_12h24hConversions_handleMidnightAndNoon() {
        assertEquals(12, ClockTimeMath.to12HourDisplay(0))
        assertFalse(ClockTimeMath.isPm(0))
        assertEquals(0, ClockTimeMath.to24Hour(12, isPm = false))

        assertEquals(12, ClockTimeMath.to12HourDisplay(12))
        assertTrue(ClockTimeMath.isPm(12))
        assertEquals(12, ClockTimeMath.to24Hour(12, isPm = true))

        assertEquals(7, ClockTimeMath.to12HourDisplay(19))
        assertTrue(ClockTimeMath.isPm(19))
        assertEquals(19, ClockTimeMath.to24Hour(7, isPm = true))

        assertEquals(7, ClockTimeMath.to12HourDisplay(7))
        assertFalse(ClockTimeMath.isPm(7))
        assertEquals(7, ClockTimeMath.to24Hour(7, isPm = false))
    }

    @Test
    fun clockTimeMath_shortestAngleAndTouchMapping_areAccurate() {
        // Shortest path from 330° (11 o'clock) to 0° (12 o'clock) goes forward to 360°, not back -330°
        assertEquals(360f, ClockTimeMath.shortestAngleTarget(330f, 0f), 0.01f)
        // Shortest path from 10° to 350° goes backward to -10°
        assertEquals(-10f, ClockTimeMath.shortestAngleTarget(10f, 350f), 0.01f)

        // 12h outer dial touches
        assertEquals(12, ClockTimeMath.touchToHour24(0f, -100f, 100f, use24Hour = false, currentIsPm = true))
        assertEquals(0, ClockTimeMath.touchToHour24(0f, -100f, 100f, use24Hour = false, currentIsPm = false))
        assertEquals(15, ClockTimeMath.touchToHour24(100f, 0f, 100f, use24Hour = false, currentIsPm = true))
        assertEquals(6, ClockTimeMath.touchToHour24(0f, 100f, 100f, use24Hour = false, currentIsPm = false))

        // 24h outer ring (1..12) vs inner ring (00, 13..23)
        assertEquals(12, ClockTimeMath.touchToHour24(0f, -100f, 100f, use24Hour = true, currentIsPm = false))
        assertEquals(0, ClockTimeMath.touchToHour24(0f, -50f, 100f, use24Hour = true, currentIsPm = false))
        assertEquals(3, ClockTimeMath.touchToHour24(100f, 0f, 100f, use24Hour = true, currentIsPm = false))
        assertEquals(15, ClockTimeMath.touchToHour24(50f, 0f, 100f, use24Hour = true, currentIsPm = false))

        // Exact minute touches (00..59)
        assertEquals(0, ClockTimeMath.touchToMinute(0f, -100f))
        assertEquals(15, ClockTimeMath.touchToMinute(100f, 0f))
        assertEquals(30, ClockTimeMath.touchToMinute(0f, 100f))
        assertEquals(45, ClockTimeMath.touchToMinute(-100f, 0f))
    }

    @Test
    fun dateTimeUtils_formatTime_respects12hAnd24h() {
        assertEquals("12:05 AM", DateTimeUtils.formatTime(0, 5, use24Hour = false))
        assertEquals("00:05", DateTimeUtils.formatTime(0, 5, use24Hour = true))
        assertEquals("12:30 PM", DateTimeUtils.formatTime(12, 30, use24Hour = false))
        assertEquals("12:30", DateTimeUtils.formatTime(12, 30, use24Hour = true))
        assertEquals("9:45 PM", DateTimeUtils.formatTime(21, 45, use24Hour = false))
        assertEquals("21:45", DateTimeUtils.formatTime(21, 45, use24Hour = true))
    }

    @Test
    fun clockPreferencesStore_persistsSettingsQuietHoursAndAlarmMeta() {
        val store = ClockPreferencesStore(context)
        assertEquals(TimeFormatMode.TWELVE_HOUR, store.settings.value.timeFormatMode)

        store.updateTimeFormatMode(TimeFormatMode.TWENTY_FOUR_HOUR)
        assertTrue(store.resolveUse24Hour())
        assertTrue(DateTimeUtils.globalUse24Hour)

        store.updateQuietHours(enabled = true, startHour = 22, startMinute = 30, endHour = 6, endMinute = 30)
        val lateNight = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 15) }
        val earlyMorning = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 5); set(Calendar.MINUTE, 45) }
        val midday = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0) }
        assertTrue(ClockPreferencesStore.isInQuietHoursNow(context, lateNight))
        assertTrue(ClockPreferencesStore.isInQuietHoursNow(context, earlyMorning))
        assertFalse(ClockPreferencesStore.isInQuietHoursNow(context, midday))

        store.updateFocusReminderTime(16, 20)
        assertEquals(16, ClockPreferencesStore.loadSettings(context).focusReminderHour)
        assertEquals(20, ClockPreferencesStore.loadSettings(context).focusReminderMinute)

        store.saveAlarmMeta(7L, AlarmMeta(snoozeMinutes = 15, customSoundUri = "content://ringtone/42", customSoundTitle = "Sunrise"))
        val loaded = ClockPreferencesStore.loadAlarmMeta(context, 7L)
        assertEquals(15, loaded.snoozeMinutes)
        assertEquals("content://ringtone/42", loaded.customSoundUri)
        assertEquals("Sunrise", loaded.customSoundTitle)

        store.removeAlarmMeta(7L)
        val afterRemove = ClockPreferencesStore.loadAlarmMeta(context, 7L)
        assertEquals(10, afterRemove.snoozeMinutes)
        assertEquals("", afterRemove.customSoundUri)
    }

    @Test
    fun systemAlarmScheduler_computeNextTriggerMillis_handlesOneTimeAndRepeatDays() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 10, 0, 0) // Monday 10:00 AM
            set(Calendar.MILLISECOND, 0)
        }
        val sameDayTrigger = SystemAlarmScheduler.computeNextTriggerMillis(11, 30, "", base.timeInMillis)
        val sameDayCal = Calendar.getInstance().apply { timeInMillis = sameDayTrigger }
        assertEquals(Calendar.MONDAY, sameDayCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(11, sameDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, sameDayCal.get(Calendar.MINUTE))

        val pastTimeTrigger = SystemAlarmScheduler.computeNextTriggerMillis(8, 15, "", base.timeInMillis)
        val nextDayCal = Calendar.getInstance().apply { timeInMillis = pastTimeTrigger }
        assertEquals(Calendar.TUESDAY, nextDayCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, nextDayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, nextDayCal.get(Calendar.MINUTE))

        // Repeat on Wednesday (Calendar.WEDNESDAY = 4) and Friday (6)
        val repeatTrigger = SystemAlarmScheduler.computeNextTriggerMillis(7, 0, "4,6", base.timeInMillis)
        val repeatCal = Calendar.getInstance().apply { timeInMillis = repeatTrigger }
        assertEquals(Calendar.WEDNESDAY, repeatCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, repeatCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, repeatCal.get(Calendar.MINUTE))
    }

    @Test
    fun circularClockDialog_amPmToggleAndConfirm_emitsExactTime() {
        var confirmed: Pair<Int, Int>? = null
        var dismissed = false

        composeRule.setContent {
            SystemTheme {
                CircularClockTimePickerDialog(
                    title = "Alarm Time",
                    initialHour = 7,
                    initialMinute = 25,
                    use24Hour = false,
                    onConfirm = { h, m -> confirmed = h to m },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_hour_display").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_minute_display").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_pm_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_ok_button").performClick()
        composeRule.waitForIdle()

        assertEquals(19 to 25, confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun circularClockDialog_cancel_discardsChanges() {
        var confirmed: Pair<Int, Int>? = null
        var dismissed = false

        composeRule.setContent {
            SystemTheme {
                CircularClockTimePickerDialog(
                    title = "Reminder Time",
                    initialHour = 9,
                    initialMinute = 10,
                    use24Hour = false,
                    onConfirm = { h, m -> confirmed = h to m },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_pm_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_cancel_button").performClick()
        composeRule.waitForIdle()

        assertNull(confirmed)
        assertTrue(dismissed)
    }

    @Test
    fun circularClockDialog_manualKeyboardMode_validatesAndConfirms() {
        var confirmed: Pair<Int, Int>? = null

        composeRule.setContent {
            SystemTheme {
                CircularClockTimePickerDialog(
                    title = "Edit Time",
                    initialHour = 8,
                    initialMinute = 0,
                    use24Hour = false,
                    onConfirm = { h, m -> confirmed = h to m },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_mode_toggle").performClick()
        composeRule.waitForIdle()

        // Invalid hour in 12h mode shows error and blocks confirmation
        composeRule.onNodeWithTag("clock_hour_input").performTextReplacement("15")
        composeRule.onNodeWithTag("clock_ok_button").performClick()
        composeRule.waitForIdle()
        assertNull(confirmed)
        composeRule.onNodeWithText("Enter hour between 1 and 12").assertIsDisplayed()

        // Valid hour + minute + PM confirms exact 24h value
        composeRule.onNodeWithTag("clock_hour_input").performTextReplacement("10")
        composeRule.onNodeWithTag("clock_minute_input").performTextReplacement("42")
        composeRule.onNodeWithTag("clock_pm_button").performClick()
        composeRule.onNodeWithTag("clock_ok_button").performClick()
        composeRule.waitForIdle()

        assertEquals(22 to 42, confirmed)
    }

    @Test
    fun circularClockDialog_24HourMode_hidesAmPmAndConfirms() {
        var confirmed: Pair<Int, Int>? = null

        composeRule.setContent {
            SystemTheme {
                CircularClockTimePickerDialog(
                    title = "Quiet Hours Start",
                    initialHour = 21,
                    initialMinute = 15,
                    use24Hour = true,
                    onConfirm = { h, m -> confirmed = h to m },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clock_am_button").assertDoesNotExist()
        composeRule.onNodeWithTag("clock_pm_button").assertDoesNotExist()

        composeRule.onNodeWithTag("clock_mode_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clock_hour_input").performTextReplacement("23")
        composeRule.onNodeWithTag("clock_minute_input").performTextReplacement("59")
        composeRule.onNodeWithTag("clock_ok_button").performClick()
        composeRule.waitForIdle()

        assertEquals(23 to 59, confirmed)
    }

    // ---- Reboot-Safe Snooze Persistence Tests ----

    @Test
    fun pendingSnoozeStore_isolatesAccountsAndAlarmKinds_andHandlesCorruptEntries() {
        val now = System.currentTimeMillis()
        val scopeA = "uid_account_a"
        val scopeB = "uid_account_b"

        PendingSnoozeStore.save(
            context,
            PendingSnooze(
                ownerScope = scopeA,
                alarmId = 5L,
                kind = AlarmForegroundService.KIND_CUSTOM,
                triggerAtMs = now + 300_000L,
                label = "A Custom",
                soundType = "SYSTEM_CHIME",
                vibrate = true,
                volume = 0.7f,
                snoozeMins = 5,
                customSoundUri = "content://sound/a",
                soundId = "imported:a"
            )
        )
        PendingSnoozeStore.save(
            context,
            PendingSnooze(
                ownerScope = scopeA,
                alarmId = 5L,
                kind = AlarmForegroundService.KIND_SLEEP_WAKE,
                triggerAtMs = now + 600_000L,
                label = "A Sleep",
                soundType = "RISE_TONE",
                vibrate = false,
                volume = 0.9f,
                snoozeMins = 10
            )
        )
        PendingSnoozeStore.save(
            context,
            PendingSnooze(
                ownerScope = scopeB,
                alarmId = 5L,
                kind = AlarmForegroundService.KIND_CUSTOM,
                triggerAtMs = now + 900_000L,
                label = "B Custom",
                soundType = "SOFT_BELL",
                vibrate = true,
                volume = 0.5f,
                snoozeMins = 15
            )
        )

        // Inject corrupt entry into prefs
        context.getSharedPreferences(PendingSnoozeStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$scopeA|CUSTOM|999", "{not valid json")
            .commit()

        val allA = PendingSnoozeStore.getAllForScope(context, scopeA)
        assertEquals(2, allA.size)
        assertEquals("A Custom", PendingSnoozeStore.get(context, scopeA, 5L, AlarmForegroundService.KIND_CUSTOM)?.label)
        assertEquals("A Sleep", PendingSnoozeStore.get(context, scopeA, 5L, AlarmForegroundService.KIND_SLEEP_WAKE)?.label)
        assertEquals("B Custom", PendingSnoozeStore.get(context, scopeB, 5L, AlarmForegroundService.KIND_CUSTOM)?.label)
        // Corrupt entry should have been pruned
        assertNull(
            context.getSharedPreferences(PendingSnoozeStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$scopeA|CUSTOM|999", null)
        )

        // Atomic consume returns once then null
        val consumed = PendingSnoozeStore.consume(context, scopeA, 5L, AlarmForegroundService.KIND_CUSTOM)
        assertNotNull(consumed)
        assertEquals("A Custom", consumed?.label)
        assertNull(PendingSnoozeStore.consume(context, scopeA, 5L, AlarmForegroundService.KIND_CUSTOM))
        // Other entries untouched
        assertNotNull(PendingSnoozeStore.get(context, scopeA, 5L, AlarmForegroundService.KIND_SLEEP_WAKE))
        assertNotNull(PendingSnoozeStore.get(context, scopeB, 5L, AlarmForegroundService.KIND_CUSTOM))
    }

    @Test
    fun scheduleSnoozeAlarm_persistsMetadataMarksSnoozeIntent_andCancelClearsStore() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = Shadows.shadowOf(am)
        val workspaceStore = AccountWorkspaceStore(context)
        workspaceStore.setActiveScope("uid_alice")

        val exactTrigger = System.currentTimeMillis() + 7 * 60_000L
        SystemAlarmScheduler.scheduleSnoozeAlarm(
            context = context,
            alarmId = 42L,
            label = "Morning Sprint",
            soundType = "SYSTEM_CHIME",
            vibrate = true,
            volume = 0.65f,
            snoozeMins = 7,
            kind = AlarmForegroundService.KIND_CUSTOM,
            customSoundUri = "content://media/audio/42",
            soundId = "imported:42",
            triggerAtMs = exactTrigger
        )

        val saved = PendingSnoozeStore.get(context, "uid_alice", 42L, AlarmForegroundService.KIND_CUSTOM)
        assertNotNull(saved)
        assertEquals(exactTrigger, saved?.triggerAtMs)
        assertEquals("Morning Sprint", saved?.label)
        assertEquals("content://media/audio/42", saved?.customSoundUri)
        assertEquals("imported:42", saved?.soundId)
        assertEquals(7, saved?.snoozeMins)
        assertEquals(0.65f, saved?.volume ?: 0f, 0.001f)

        val scheduledIntent = Shadows.shadowOf(shadowAm.scheduledAlarms.last().operation).savedIntent
        assertTrue(scheduledIntent.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false))
        assertEquals("uid_alice", scheduledIntent.getStringExtra(SystemAlarmScheduler.EXTRA_SNOOZE_OWNER_SCOPE))

        // Cancel clears persisted store even if OS PendingIntent no longer exists (post-reboot simulation)
        shadowAm.scheduledAlarms.clear()
        val pi = android.app.PendingIntent.getBroadcast(
            context,
            SystemAlarmScheduler.BASE_SNOOZE + 42,
            Intent(context, AlarmActionReceiver::class.java).apply { action = AlarmActionReceiver.ACTION_FIRE },
            android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        pi?.cancel()

        SystemAlarmScheduler.cancelSnoozeAlarm(context, 42L, AlarmForegroundService.KIND_CUSTOM)
        assertNull(PendingSnoozeStore.get(context, "uid_alice", 42L, AlarmForegroundService.KIND_CUSTOM))
    }

    @Test
    fun restorePendingSnoozes_keepsOneTimeSnooze_restoresRepeating_andIgnoresOtherAccount() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val shadowAm = Shadows.shadowOf(am)
            val workspaceStore = AccountWorkspaceStore(context)
            workspaceStore.setActiveScope("uid_active")

            val now = System.currentTimeMillis()
            val oneTimeId = db.alarmDao().insert(
                AlarmEntity(label = "One Time Dentist", hour = 9, minute = 0, repeatDaysCsv = "", isEnabled = false)
            )
            val repeatingId = db.alarmDao().insert(
                AlarmEntity(label = "Daily Standup", hour = 10, minute = 0, repeatDaysCsv = "2,3,4,5,6", isEnabled = true)
            )
            val deletedAlarmId = 777L
            val sleepId = db.sleepScheduleDao().insert(
                SleepScheduleEntity(label = "Night Rest", bedtimeHour = 23, bedtimeMinute = 0, wakeHour = 7, wakeMinute = 0, isEnabled = true)
            )

            // Save snoozes
            PendingSnoozeStore.save(
                context,
                PendingSnooze("uid_active", oneTimeId, AlarmForegroundService.KIND_CUSTOM, now + 180_000L, "One Time Dentist", "SYSTEM_CHIME", true, 0.8f, 5)
            )
            PendingSnoozeStore.save(
                context,
                PendingSnooze("uid_active", repeatingId, AlarmForegroundService.KIND_CUSTOM, now + 240_000L, "Daily Standup", "SYSTEM_CHIME", true, 0.8f, 10)
            )
            PendingSnoozeStore.save(
                context,
                PendingSnooze("uid_active", deletedAlarmId, AlarmForegroundService.KIND_CUSTOM, now + 300_000L, "Ghost Alarm", "SYSTEM_CHIME", true, 0.8f, 5)
            )
            PendingSnoozeStore.save(
                context,
                PendingSnooze("uid_active", sleepId, AlarmForegroundService.KIND_SLEEP_WAKE, now + 360_000L, "Wake Up · Night Rest", "RISE_TONE", true, 0.9f, 10)
            )
            PendingSnoozeStore.save(
                context,
                PendingSnooze("uid_other", 88L, AlarmForegroundService.KIND_CUSTOM, now + 120_000L, "Other User", "SYSTEM_CHIME", true, 0.8f, 5)
            )

            // Simulate normal alarm restoration for repeating alarm + reboot snooze restoration
            db.alarmDao().getAllOnce().filter { it.isEnabled }.forEach { SystemAlarmScheduler.scheduleCustomAlarm(context, it) }
            SystemAlarmScheduler.restorePendingSnoozes(context, db, nowMs = now)

            val scheduledIntents = shadowAm.scheduledAlarms.map {
                it.triggerAtTime to Shadows.shadowOf(it.operation).savedIntent
            }

            // One-time disabled alarm's snooze WAS rescheduled
            assertTrue(
                scheduledIntents.any { (t, i) ->
                    t == now + 180_000L &&
                        i.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false) &&
                        i.getLongExtra(AlarmActionReceiver.EXTRA_ALARM_ID, -1L) == oneTimeId
                }
            )
            // Repeating alarm keeps BOTH its normal schedule and its snooze
            assertTrue(
                scheduledIntents.any { (_, i) ->
                    !i.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false) &&
                        i.getLongExtra(AlarmActionReceiver.EXTRA_ALARM_ID, -1L) == repeatingId
                }
            )
            assertTrue(
                scheduledIntents.any { (t, i) ->
                    t == now + 240_000L &&
                        i.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false) &&
                        i.getLongExtra(AlarmActionReceiver.EXTRA_ALARM_ID, -1L) == repeatingId
                }
            )
            // Sleep wake snooze WAS rescheduled
            assertTrue(
                scheduledIntents.any { (t, i) ->
                    t == now + 360_000L &&
                        i.getBooleanExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, false) &&
                        i.getLongExtra(SleepActionReceiver.EXTRA_SCHEDULE_ID, -1L) == sleepId
                }
            )
            // Deleted alarm snooze was pruned and NOT rescheduled
            assertNull(PendingSnoozeStore.get(context, "uid_active", deletedAlarmId, AlarmForegroundService.KIND_CUSTOM))
            assertFalse(scheduledIntents.any { (_, i) -> i.getLongExtra(AlarmActionReceiver.EXTRA_ALARM_ID, -1L) == deletedAlarmId })
            // Other account snooze was NOT rescheduled and stays preserved in store
            assertNotNull(PendingSnoozeStore.get(context, "uid_other", 88L, AlarmForegroundService.KIND_CUSTOM))
            assertFalse(scheduledIntents.any { (_, i) -> i.getStringExtra(SystemAlarmScheduler.EXTRA_SNOOZE_OWNER_SCOPE) == "uid_other" })
        } finally {
            db.close()
        }
    }

    @Test
    fun restorePendingSnoozes_pastDue_postsOneMissedNotificationIgnoringQuietHours_andLogsOnce() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, SoloSystemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val app = context as Application
            Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val shadowNm = Shadows.shadowOf(nm)

            // Enable full-day Quiet Hours to prove missed snooze notifications bypass Quiet Hours
            ClockPreferencesStore(context).updateQuietHours(
                enabled = true,
                startHour = 0,
                startMinute = 0,
                endHour = 23,
                endMinute = 59
            )
            assertTrue(ClockPreferencesStore.isInQuietHoursNow(context))

            val workspaceStore = AccountWorkspaceStore(context)
            workspaceStore.setActiveScope("uid_active")

            val now = System.currentTimeMillis()
            val alarmId = db.alarmDao().insert(
                AlarmEntity(label = "Take Medication", hour = 8, minute = 0, repeatDaysCsv = "", isEnabled = false)
            )
            PendingSnoozeStore.save(
                context,
                PendingSnooze(
                    ownerScope = "uid_active",
                    alarmId = alarmId,
                    kind = AlarmForegroundService.KIND_CUSTOM,
                    triggerAtMs = now - 60_000L,
                    label = "Take Medication",
                    soundType = "SYSTEM_CHIME",
                    vibrate = true,
                    volume = 0.8f,
                    snoozeMins = 5
                )
            )

            SystemAlarmScheduler.restorePendingSnoozes(context, db, nowMs = now)
            // Run again immediately — must NOT emit duplicate notification or DB log
            SystemAlarmScheduler.restorePendingSnoozes(context, db, nowMs = now)

            assertNull(PendingSnoozeStore.get(context, "uid_active", alarmId, AlarmForegroundService.KIND_CUSTOM))
            assertEquals(1, shadowNm.allNotifications.size)
            val notif = shadowNm.allNotifications.first()
            assertEquals(NotificationHelper.CHANNEL_MISSED_ALARMS, notif.channelId)
            assertEquals(NotificationCompat.CATEGORY_ALARM, notif.category)
            assertTrue(notif.extras.getString(NotificationCompat.EXTRA_TITLE, "").contains("Missed Alarm"))

            val logs = db.notificationLogDao().observeAll().first()
            assertEquals(1, logs.size)
            assertTrue(logs.first().title.contains("Take Medication"))
            assertEquals("ALARM", logs.first().type)
        } finally {
            db.close()
        }
    }

    @Test
    fun backupRules_andDataExtractionRules_excludePendingSnoozesPrefs() {
        fun readSharedPrefExcludes(xmlResId: Int, section: String): Set<String> {
            val parser = context.resources.getXml(xmlResId)
            val found = mutableSetOf<String>()
            var inSection = false
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == section) inSection = true
                        else if (inSection && parser.name == "exclude") {
                            val domain = parser.getAttributeValue(null, "domain")
                            val path = parser.getAttributeValue(null, "path")
                            if (domain == "sharedpref" && path != null) found += path
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == section) inSection = false
                    }
                }
                parser.next()
            }
            return found
        }

        val target = "${PendingSnoozeStore.PREFS_NAME}.xml"
        assertTrue(readSharedPrefExcludes(R.xml.backup_rules, "full-backup-content").contains(target))
        assertTrue(readSharedPrefExcludes(R.xml.data_extraction_rules, "cloud-backup").contains(target))
        assertTrue(readSharedPrefExcludes(R.xml.data_extraction_rules, "device-transfer").contains(target))
    }

    @Test
    fun alarmActionReceiver_snoozeFire_consumesOnceAndIgnoresWrongAccount() = runBlocking {
        val db = SoloSystemDatabase.getInstance(context)
        db.alarmDao().getAllOnce().forEach { db.alarmDao().delete(it) }
        db.notificationLogDao().clearAll()

        val workspaceStore = AccountWorkspaceStore(context)
        workspaceStore.setActiveScope("uid_active")

        val now = System.currentTimeMillis()
        val alarmId = db.alarmDao().insert(
            AlarmEntity(label = "Snoozed Check", hour = 7, minute = 30, repeatDaysCsv = "2,3,4,5,6", isEnabled = true)
        )
        PendingSnoozeStore.save(
            context,
            PendingSnooze(
                ownerScope = "uid_active",
                alarmId = alarmId,
                kind = AlarmForegroundService.KIND_CUSTOM,
                triggerAtMs = now + 60_000L,
                label = "Snoozed Check",
                soundType = "SYSTEM_CHIME",
                vibrate = true,
                volume = 0.8f,
                snoozeMins = 5
            )
        )

        val receiver = AlarmActionReceiver()

        // Wrong-account snooze broadcast must NOT consume or log
        receiver.onReceive(
            context,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_FIRE
                putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, true)
                putExtra(SystemAlarmScheduler.EXTRA_SNOOZE_OWNER_SCOPE, "uid_other")
            }
        )
        Thread.sleep(250)
        assertNotNull(PendingSnoozeStore.get(context, "uid_active", alarmId, AlarmForegroundService.KIND_CUSTOM))
        assertEquals(0, db.notificationLogDao().observeAll().first().size)

        // Matching-account snooze broadcast consumes once and logs once
        val validIntent = Intent(context, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_FIRE
            putExtra(AlarmActionReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(SystemAlarmScheduler.EXTRA_IS_SNOOZE, true)
            putExtra(SystemAlarmScheduler.EXTRA_SNOOZE_OWNER_SCOPE, "uid_active")
        }
        receiver.onReceive(context, validIntent)
        // Duplicate delivery must be ignored
        receiver.onReceive(context, validIntent)

        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline && db.notificationLogDao().observeAll().first().isEmpty()) {
            Thread.sleep(50)
        }
        Thread.sleep(150)

        assertNull(PendingSnoozeStore.get(context, "uid_active", alarmId, AlarmForegroundService.KIND_CUSTOM))
        val logs = db.notificationLogDao().observeAll().first()
        assertEquals(1, logs.size)
        assertTrue(logs.first().title.contains("Snoozed"))
        // Repeating alarm remains enabled
        assertTrue(db.alarmDao().getById(alarmId)?.isEnabled == true)
    }

    @Test
    fun cancelActiveOsSnoozeIntentsForScope_cancelsOsAlarmWithoutDeletingSavedRecord() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = Shadows.shadowOf(am)
        val workspaceStore = AccountWorkspaceStore(context)
        workspaceStore.setActiveScope("uid_alice")

        val exactTrigger = System.currentTimeMillis() + 10 * 60_000L
        SystemAlarmScheduler.scheduleSnoozeAlarm(
            context = context,
            alarmId = 33L,
            label = "Alice Snooze",
            soundType = "SYSTEM_CHIME",
            vibrate = true,
            volume = 0.8f,
            snoozeMins = 10,
            kind = AlarmForegroundService.KIND_CUSTOM,
            triggerAtMs = exactTrigger,
            ownerScope = "uid_alice"
        )
        assertEquals(1, shadowAm.scheduledAlarms.size)

        SystemAlarmScheduler.cancelActiveOsSnoozeIntentsForScope(context, "uid_alice")

        // OS PendingIntent is canceled so Alice's snooze won't ring while another account is active
        assertTrue(shadowAm.scheduledAlarms.isEmpty())
        // Saved entry stays preserved in PendingSnoozeStore for when Alice switches back
        val preserved = PendingSnoozeStore.get(context, "uid_alice", 33L, AlarmForegroundService.KIND_CUSTOM)
        assertNotNull(preserved)
        assertEquals(exactTrigger, preserved?.triggerAtMs)
    }
}
