package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Deterministic local calendar & date/time helpers (API 24+ safe, zero java.time desugaring issues).
 */
object DateTimeUtils {

    private const val DAY_MS = 86_400_000L

    fun localEpochDay(epochMs: Long = System.currentTimeMillis()): Long {
        val tz = TimeZone.getDefault()
        return (epochMs + tz.getOffset(epochMs)) / DAY_MS
    }

    fun epochDayToLocalStartMs(epochDay: Long): Long {
        val tz = TimeZone.getDefault()
        val approxUtc = epochDay * DAY_MS
        val offset = tz.getOffset(approxUtc)
        val cal = Calendar.getInstance().apply {
            timeInMillis = approxUtc - offset + DAY_MS / 2
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun epochDayToLocalNoonMs(epochDay: Long): Long {
        val start = epochDayToLocalStartMs(epochDay)
        return start + DAY_MS / 2
    }

    fun dayOfWeekForEpochDay(epochDay: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochDayToLocalNoonMs(epochDay) }
        return cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
    }

    fun epochDayFromYmd(year: Int, monthZeroIndexed: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localEpochDay(cal.timeInMillis)
    }

    fun ymdForEpochDay(epochDay: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = epochDayToLocalNoonMs(epochDay) }
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
    }

    fun formatDate(epochDay: Long, pattern: String = "EEE, MMM d"): String {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        return sdf.format(Date(epochDayToLocalNoonMs(epochDay)))
    }

    fun formatDateFromMs(epochMs: Long, pattern: String = "MMM d, yyyy"): String {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        return sdf.format(Date(epochMs))
    }

    @Volatile
    var globalUse24Hour: Boolean = false

    fun formatTime(hour: Int, minute: Int, use24Hour: Boolean = globalUse24Hour): String {
        val safeH = hour.coerceIn(0, 23)
        val safeM = minute.coerceIn(0, 59)
        if (use24Hour) {
            return "${safeH.toString().padStart(2, '0')}:${safeM.toString().padStart(2, '0')}"
        }
        val amPm = if (safeH < 12) "AM" else "PM"
        val displayH = when {
            safeH == 0 -> 12
            safeH > 12 -> safeH - 12
            else -> safeH
        }
        return "$displayH:${safeM.toString().padStart(2, '0')} $amPm"
    }

    fun formatTimeFromMs(epochMs: Long, use24Hour: Boolean = globalUse24Hour): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return formatTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), use24Hour)
    }

    fun formatMonthYear(year: Int, monthZeroIndexed: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 15)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }

    fun formatRelativeDay(epochDay: Long, todayEpochDay: Long = localEpochDay()): String {
        val diff = epochDay - todayEpochDay
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Tomorrow"
            diff == -1L -> "Yesterday"
            diff in 2L..6L -> formatDate(epochDay, "EEEE")
            else -> formatDate(epochDay, "MMM d")
        }
    }

    fun greetingForHour(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        in 18..21 -> "Good evening"
        else -> "Welcome back"
    }

    fun startOfWeekEpochDay(epochDay: Long, startOnMonday: Boolean = true): Long {
        val dow = dayOfWeekForEpochDay(epochDay) // 1=Sun..7=Sat
        val offset = if (startOnMonday) (dow + 5) % 7 else dow - 1
        return epochDay - offset
    }

    fun daysInMonth(year: Int, monthZeroIndexed: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekInMonth(year: Int, monthZeroIndexed: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) // 1=Sun..7=Sat
    }

    fun combineDayAndTimeMs(epochDay: Long, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochDayToLocalStartMs(epochDay)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /** Exact countdown breakdown clamped cleanly at zero (never negative). */
    data class CountdownParts(
        val days: Long,
        val hours: Long,
        val minutes: Long,
        val seconds: Long,
        val isCompleted: Boolean
    )

    fun calculateCountdownParts(targetEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): CountdownParts {
        val remaining = targetEpochMs - nowEpochMs
        if (remaining <= 0L) {
            return CountdownParts(0L, 0L, 0L, 0L, isCompleted = true)
        }
        val totalSeconds = remaining / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return CountdownParts(days, hours, minutes, seconds, isCompleted = false)
    }

    fun parseCsvDays(csv: String): Set<Int> {
        if (csv.isBlank()) return emptySet()
        return csv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
    }

    fun isScheduledOnDay(repeatDaysCsv: String, dayOfWeek: Int): Boolean {
        val days = parseCsvDays(repeatDaysCsv)
        return days.isEmpty() || days.contains(dayOfWeek)
    }

    fun isWithinScheduleWindow(actualTimestampMs: Long, targetHour: Int, targetMinute: Int, toleranceMinutes: Int = 45): Boolean {
        if (actualTimestampMs <= 0L) return false
        val cal = Calendar.getInstance().apply { timeInMillis = actualTimestampMs }
        val actualMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val targetMins = targetHour.coerceIn(0, 23) * 60 + targetMinute.coerceIn(0, 59)
        var diff = abs(actualMins - targetMins)
        if (diff > 720) diff = 1440 - diff
        return diff <= toleranceMinutes
    }

    /** Exact Jan 1, 2027 00:00:00 PHT (UTC+8) epoch millis for seamless migration. */
    const val JAN_1_2027_PHT_MS = 1798732800000L

    /** Evaluates whether a clock hour:min falls inside an optional light-mode schedule window. */
    fun isTimeInWindow(
        nowHour: Int,
        nowMinute: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ): Boolean {
        val nowM = nowHour * 60 + nowMinute
        val startM = startHour * 60 + startMinute
        val endM = endHour * 60 + endMinute
        if (startM == endM) return false
        return if (startM < endM) {
            nowM in startM until endM
        } else {
            nowM >= startM || nowM < endM
        }
    }
}
