package com.example.data.repository

import android.content.Context
import android.text.format.DateFormat
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.Calendar

enum class TimeFormatMode(val id: String, val label: String) {
    TWELVE_HOUR("TWELVE_HOUR", "12-Hour"),
    TWENTY_FOUR_HOUR("TWENTY_FOUR_HOUR", "24-Hour"),
    SYSTEM("SYSTEM", "Regional");

    companion object {
        fun fromId(raw: String?): TimeFormatMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: TWELVE_HOUR
    }
}

data class ClockSettings(
    val timeFormatMode: TimeFormatMode = TimeFormatMode.TWELVE_HOUR,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0,
    val focusReminderHour: Int = 14,
    val focusReminderMinute: Int = 0
)

data class AlarmMeta(
    val snoozeMinutes: Int = 10,
    val customSoundUri: String = "",
    val customSoundTitle: String = "",
    val soundId: String = "",
    val volume: Float = -1f // -1f = follow independent global alarm volume
)

/**
 * Lightweight offline store for time format, quiet hours, focus schedule time,
 * and per-alarm extended options (snooze duration & custom ringtone URI).
 * Keeps Room schema version 10 untouched so all existing user data & alarms are preserved.
 */
class ClockPreferencesStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings(appContext))
    val settings: StateFlow<ClockSettings> = _settings.asStateFlow()

    private val _alarmMeta = MutableStateFlow(loadAllAlarmMeta(appContext))
    val alarmMeta: StateFlow<Map<Long, AlarmMeta>> = _alarmMeta.asStateFlow()

    init {
        syncGlobalFormat(_settings.value.timeFormatMode)
    }

    fun updateTimeFormatMode(mode: TimeFormatMode) {
        prefs.edit().putString(KEY_TIME_FORMAT_MODE, mode.id).apply()
        val updated = _settings.value.copy(timeFormatMode = mode)
        _settings.value = updated
        syncGlobalFormat(mode)
    }

    fun updateQuietHours(
        enabled: Boolean,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        val sh = startHour.coerceIn(0, 23)
        val sm = startMinute.coerceIn(0, 59)
        val eh = endHour.coerceIn(0, 23)
        val em = endMinute.coerceIn(0, 59)
        prefs.edit()
            .putBoolean(KEY_QUIET_ENABLED, enabled)
            .putInt(KEY_QUIET_START_H, sh)
            .putInt(KEY_QUIET_START_M, sm)
            .putInt(KEY_QUIET_END_H, eh)
            .putInt(KEY_QUIET_END_M, em)
            .apply()
        _settings.value = _settings.value.copy(
            quietHoursEnabled = enabled,
            quietStartHour = sh,
            quietStartMinute = sm,
            quietEndHour = eh,
            quietEndMinute = em
        )
    }

    fun updateFocusReminderTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        prefs.edit()
            .putInt(KEY_FOCUS_H, h)
            .putInt(KEY_FOCUS_M, m)
            .apply()
        _settings.value = _settings.value.copy(
            focusReminderHour = h,
            focusReminderMinute = m
        )
    }

    fun saveAlarmMeta(alarmId: Long, meta: AlarmMeta) {
        if (alarmId <= 0L) return
        val safeMeta = meta.copy(snoozeMinutes = meta.snoozeMinutes.coerceIn(1, 60))
        val map = _alarmMeta.value.toMutableMap()
        map[alarmId] = safeMeta
        persistAlarmMeta(map)
        _alarmMeta.value = map
    }

    fun removeAlarmMeta(alarmId: Long) {
        if (alarmId <= 0L) return
        val map = _alarmMeta.value.toMutableMap()
        if (map.remove(alarmId) != null) {
            persistAlarmMeta(map)
            _alarmMeta.value = map
        }
    }

    fun getAlarmMeta(alarmId: Long): AlarmMeta =
        _alarmMeta.value[alarmId] ?: AlarmMeta()

    fun resolveUse24Hour(mode: TimeFormatMode = _settings.value.timeFormatMode): Boolean =
        resolveUse24Hour(appContext, mode)

    fun exportPortableJson(): JSONObject {
        val s = _settings.value
        val metaObj = JSONObject()
        _alarmMeta.value.forEach { (id, meta) ->
            metaObj.put(
                id.toString(),
                JSONObject().apply {
                    put("snooze", meta.snoozeMinutes)
                    put("soundId", meta.soundId.takeUnless { it.startsWith("imported:") }.orEmpty())
                    put("volume", meta.volume.toDouble())
                }
            )
        }
        return JSONObject().apply {
            put("timeFormatMode", s.timeFormatMode.id)
            put("quietHoursEnabled", s.quietHoursEnabled)
            put("quietStartHour", s.quietStartHour)
            put("quietStartMinute", s.quietStartMinute)
            put("quietEndHour", s.quietEndHour)
            put("quietEndMinute", s.quietEndMinute)
            put("focusReminderHour", s.focusReminderHour)
            put("focusReminderMinute", s.focusReminderMinute)
            put("alarmMeta", metaObj)
        }
    }

    fun applyPortableJson(obj: JSONObject) {
        val mode = TimeFormatMode.fromId(obj.optString("timeFormatMode", _settings.value.timeFormatMode.id))
        val qEnabled = obj.optBoolean("quietHoursEnabled", _settings.value.quietHoursEnabled)
        val qsh = obj.optInt("quietStartHour", _settings.value.quietStartHour).coerceIn(0, 23)
        val qsm = obj.optInt("quietStartMinute", _settings.value.quietStartMinute).coerceIn(0, 59)
        val qeh = obj.optInt("quietEndHour", _settings.value.quietEndHour).coerceIn(0, 23)
        val qem = obj.optInt("quietEndMinute", _settings.value.quietEndMinute).coerceIn(0, 59)
        val fh = obj.optInt("focusReminderHour", _settings.value.focusReminderHour).coerceIn(0, 23)
        val fm = obj.optInt("focusReminderMinute", _settings.value.focusReminderMinute).coerceIn(0, 59)
        prefs.edit()
            .putString(KEY_TIME_FORMAT_MODE, mode.id)
            .putBoolean(KEY_QUIET_ENABLED, qEnabled)
            .putInt(KEY_QUIET_START_H, qsh)
            .putInt(KEY_QUIET_START_M, qsm)
            .putInt(KEY_QUIET_END_H, qeh)
            .putInt(KEY_QUIET_END_M, qem)
            .putInt(KEY_FOCUS_H, fh)
            .putInt(KEY_FOCUS_M, fm)
            .apply()
        _settings.value = ClockSettings(
            timeFormatMode = mode,
            quietHoursEnabled = qEnabled,
            quietStartHour = qsh,
            quietStartMinute = qsm,
            quietEndHour = qeh,
            quietEndMinute = qem,
            focusReminderHour = fh,
            focusReminderMinute = fm
        )
        syncGlobalFormat(mode)

        obj.optJSONObject("alarmMeta")?.let { metaRoot ->
            val currentMap = _alarmMeta.value
            val nextMap = mutableMapOf<Long, AlarmMeta>()
            val keys = metaRoot.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toLongOrNull() ?: continue
                val o = metaRoot.optJSONObject(key) ?: continue
                val existingLocal = currentMap[id]
                val syncedSoundId = o.optString("soundId", "")
                nextMap[id] = AlarmMeta(
                    snoozeMinutes = o.optInt("snooze", 10).coerceIn(1, 60),
                    customSoundUri = existingLocal?.customSoundUri.orEmpty(),
                    customSoundTitle = existingLocal?.customSoundTitle.orEmpty(),
                    soundId = syncedSoundId.ifBlank { existingLocal?.soundId.orEmpty() },
                    volume = o.optDouble("volume", -1.0).toFloat()
                )
            }
            persistAlarmMeta(nextMap)
            _alarmMeta.value = nextMap
        }
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        val defaults = ClockSettings()
        _settings.value = defaults
        _alarmMeta.value = emptyMap()
        syncGlobalFormat(defaults.timeFormatMode)
    }

    private fun syncGlobalFormat(mode: TimeFormatMode) {
        DateTimeUtils.globalUse24Hour = resolveUse24Hour(appContext, mode)
    }

    private fun persistAlarmMeta(map: Map<Long, AlarmMeta>) {
        val root = JSONObject()
        map.forEach { (id, meta) ->
            val obj = JSONObject().apply {
                put("snooze", meta.snoozeMinutes)
                put("uri", meta.customSoundUri)
                put("title", meta.customSoundTitle)
                put("soundId", meta.soundId)
                put("volume", meta.volume.toDouble())
            }
            root.put(id.toString(), obj)
        }
        prefs.edit().putString(KEY_ALARM_META_JSON, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "system_clock_alarm_prefs"
        private const val KEY_TIME_FORMAT_MODE = "time_format_mode"
        private const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_START_H = "quiet_start_h"
        private const val KEY_QUIET_START_M = "quiet_start_m"
        private const val KEY_QUIET_END_H = "quiet_end_h"
        private const val KEY_QUIET_END_M = "quiet_end_m"
        private const val KEY_FOCUS_H = "focus_reminder_h"
        private const val KEY_FOCUS_M = "focus_reminder_m"
        private const val KEY_ALARM_META_JSON = "alarm_meta_json"

        fun loadSettings(context: Context): ClockSettings {
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return ClockSettings(
                timeFormatMode = TimeFormatMode.fromId(p.getString(KEY_TIME_FORMAT_MODE, TimeFormatMode.TWELVE_HOUR.id)),
                quietHoursEnabled = p.getBoolean(KEY_QUIET_ENABLED, false),
                quietStartHour = p.getInt(KEY_QUIET_START_H, 22).coerceIn(0, 23),
                quietStartMinute = p.getInt(KEY_QUIET_START_M, 0).coerceIn(0, 59),
                quietEndHour = p.getInt(KEY_QUIET_END_H, 7).coerceIn(0, 23),
                quietEndMinute = p.getInt(KEY_QUIET_END_M, 0).coerceIn(0, 59),
                focusReminderHour = p.getInt(KEY_FOCUS_H, 14).coerceIn(0, 23),
                focusReminderMinute = p.getInt(KEY_FOCUS_M, 0).coerceIn(0, 59)
            )
        }

        fun resolveUse24Hour(context: Context, mode: TimeFormatMode): Boolean = when (mode) {
            TimeFormatMode.TWELVE_HOUR -> false
            TimeFormatMode.TWENTY_FOUR_HOUR -> true
            TimeFormatMode.SYSTEM -> DateFormat.is24HourFormat(context)
        }

        fun isInQuietHoursNow(
            context: Context,
            nowCal: Calendar = Calendar.getInstance()
        ): Boolean {
            val s = loadSettings(context)
            if (!s.quietHoursEnabled) return false
            return DateTimeUtils.isTimeInWindow(
                nowHour = nowCal.get(Calendar.HOUR_OF_DAY),
                nowMinute = nowCal.get(Calendar.MINUTE),
                startHour = s.quietStartHour,
                startMinute = s.quietStartMinute,
                endHour = s.quietEndHour,
                endMinute = s.quietEndMinute
            )
        }

        fun loadAlarmMeta(context: Context, alarmId: Long): AlarmMeta {
            return loadAllAlarmMeta(context)[alarmId] ?: AlarmMeta()
        }

        private fun loadAllAlarmMeta(context: Context): Map<Long, AlarmMeta> {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ALARM_META_JSON, null)
                ?: return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = mutableMapOf<Long, AlarmMeta>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val id = k.toLongOrNull() ?: continue
                    val obj = root.optJSONObject(k) ?: continue
                    out[id] = AlarmMeta(
                        snoozeMinutes = obj.optInt("snooze", 10).coerceIn(1, 60),
                        customSoundUri = obj.optString("uri", ""),
                        customSoundTitle = obj.optString("title", ""),
                        soundId = obj.optString("soundId", ""),
                        volume = obj.optDouble("volume", -1.0).toFloat()
                    )
                }
                out
            }.getOrDefault(emptyMap())
        }
    }
}
