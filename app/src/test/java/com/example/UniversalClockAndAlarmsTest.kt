package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.AlarmMeta
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.TimeFormatMode
import com.example.notifications.SystemAlarmScheduler
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ClockTimeMath
import com.example.ui.theme.SystemTheme
import com.example.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
}
