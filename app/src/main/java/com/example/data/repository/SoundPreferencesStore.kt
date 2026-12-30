package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline persistent store for all UI interaction sound settings, preview/alarm volumes,
 * custom selections, and locally imported audio files.
 *
 * UI sound toggles and UI volume are kept completely independent from alarm audio.
 */
class SoundPreferencesStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadPreferences(appContext))
    val preferences: StateFlow<SoundPreferences> = _preferences.asStateFlow()

    fun updateMasterUiSoundsEnabled(enabled: Boolean) {
        updateAndSave { it.copy(masterUiSoundsEnabled = enabled) }
    }

    fun updateUiVolume(volume: Float) {
        updateAndSave { it.copy(uiVolume = volume.coerceIn(0f, 1f)) }
    }

    fun updatePreviewVolume(volume: Float) {
        updateAndSave { it.copy(previewVolume = volume.coerceIn(0.1f, 1f)) }
    }

    fun updateAlarmVolume(volume: Float) {
        updateAndSave { it.copy(alarmVolume = volume.coerceIn(0.1f, 1f)) }
    }

    fun updateDefaultAlarmSound(soundId: String) {
        updateAndSave { it.copy(defaultAlarmSoundId = soundId.ifBlank { SoundPreferences.DEFAULT_ALARM_SOUND_ID }) }
    }

    fun updateAlarmVibrationDefault(enabled: Boolean) {
        updateAndSave { it.copy(alarmVibrationDefault = enabled) }
    }

    fun updateSingleUiSoundMode(enabled: Boolean) {
        updateAndSave { it.copy(singleUiSoundMode = enabled) }
    }

    fun setSingleUiSound(soundId: String, enableSingleMode: Boolean = true) {
        val clean = soundId.ifBlank { SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID }
        updateAndSave { it.copy(singleUiSoundId = clean, singleUiSoundMode = enableSingleMode) }
    }

    fun setInteractionEnabled(type: SoundInteractionType, enabled: Boolean) {
        updateAndSave { current ->
            val updated = current.interactionEnabled.toMutableMap().apply { put(type.id, enabled) }
            current.copy(interactionEnabled = updated)
        }
    }

    fun setInteractionSound(type: SoundInteractionType, soundId: String) {
        updateAndSave { current ->
            val updated = current.interactionSoundId.toMutableMap().apply {
                if (soundId.isBlank() || soundId == type.defaultSoundId) remove(type.id)
                else put(type.id, soundId)
            }
            current.copy(interactionSoundId = updated)
        }
    }

    fun setInteractionVolume(type: SoundInteractionType, volume: Float) {
        updateAndSave { current ->
            val clamped = volume.coerceIn(0f, 1f)
            val updated = current.interactionVolume.toMutableMap().apply { put(type.id, clamped) }
            current.copy(interactionVolume = updated)
        }
    }

    fun resetInteractionToDefault(type: SoundInteractionType) {
        updateAndSave { current ->
            current.copy(
                interactionEnabled = current.interactionEnabled - type.id,
                interactionSoundId = current.interactionSoundId - type.id,
                interactionVolume = current.interactionVolume - type.id
            )
        }
    }

    fun addImportedSound(sound: ImportedSound) {
        updateAndSave { current ->
            val filtered = current.importedSounds.filterNot { it.id == sound.id }
            current.copy(importedSounds = listOf(sound) + filtered)
        }
    }

    fun replaceImportedSound(oldId: String, newSound: ImportedSound) {
        updateAndSave { current ->
            val oldRef = "${ImportedSound.IMPORTED_PREFIX}$oldId"
            val updatedList = current.importedSounds.map { if (it.id == oldId) newSound.copy(id = oldId) else it }
            val updatedRef = if (updatedList.none { it.id == oldId }) {
                listOf(newSound) + current.importedSounds
            } else updatedList
            current.copy(
                importedSounds = updatedRef,
                defaultAlarmSoundId = if (current.defaultAlarmSoundId == oldRef) oldRef else current.defaultAlarmSoundId
            )
        }
    }

    fun removeImportedSound(id: String): ImportedSound? {
        val removed = _preferences.value.importedSounds.firstOrNull { it.id == id } ?: return null
        val ref = "${ImportedSound.IMPORTED_PREFIX}$id"
        updateAndSave { current ->
            val cleanedInteractions = current.interactionSoundId.filterValues { it != ref }
            val nextDefaultAlarm = if (current.defaultAlarmSoundId == ref) {
                SoundPreferences.DEFAULT_ALARM_SOUND_ID
            } else current.defaultAlarmSoundId
            val nextSingleUi = if (current.singleUiSoundId == ref) {
                SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID
            } else current.singleUiSoundId
            current.copy(
                importedSounds = current.importedSounds.filterNot { it.id == id },
                interactionSoundId = cleanedInteractions,
                defaultAlarmSoundId = nextDefaultAlarm,
                singleUiSoundId = nextSingleUi
            )
        }
        return removed
    }

    fun restoreDefaults(keepImportedFiles: Boolean = true) {
        updateAndSave { current ->
            SoundPreferences(
                importedSounds = if (keepImportedFiles) current.importedSounds else emptyList()
            )
        }
    }

    fun exportPortableJson(): JSONObject {
        val data = _preferences.value
        val safeDefaultAlarm = data.defaultAlarmSoundId.takeUnless { it.startsWith("imported:") }
            ?: SoundPreferences.DEFAULT_ALARM_SOUND_ID
        val safeSingleUi = data.singleUiSoundId.takeUnless { it.startsWith("imported:") }
            ?: SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID
        val safeInteractionSounds = data.interactionSoundId.filterValues { !it.startsWith("imported:") }
        return JSONObject().apply {
            put("masterUiSoundsEnabled", data.masterUiSoundsEnabled)
            put("uiVolume", data.uiVolume.toDouble())
            put("previewVolume", data.previewVolume.toDouble())
            put("alarmVolume", data.alarmVolume.toDouble())
            put("defaultAlarmSoundId", safeDefaultAlarm)
            put("alarmVibrationDefault", data.alarmVibrationDefault)
            put("singleUiSoundMode", data.singleUiSoundMode)
            put("singleUiSoundId", safeSingleUi)
            put("interactionEnabled", JSONObject(writeBoolMap(data.interactionEnabled)))
            put("interactionSoundId", JSONObject(writeStringMap(safeInteractionSounds)))
            put("interactionVolume", JSONObject(writeFloatMap(data.interactionVolume)))
        }
    }

    fun applyPortableJson(obj: JSONObject) {
        val current = _preferences.value
        val availableImportedIds = current.importedSounds.map { it.id }.toSet()
        fun isAvailableSoundRef(soundId: String): Boolean {
            if (!soundId.startsWith("imported:")) return true
            val rawId = soundId.removePrefix("imported:")
            return rawId.isNotBlank() && rawId in availableImportedIds
        }
        fun keepIfAvailable(soundId: String, fallback: String): String =
            if (soundId.isBlank() || !isAvailableSoundRef(soundId)) fallback else soundId

        val importedEnabled = obj.optJSONObject("interactionEnabled")?.let { readBoolMap(it.toString()) }
            ?: current.interactionEnabled
        val importedSoundsMap = obj.optJSONObject("interactionSoundId")?.let { raw ->
            readStringMap(raw.toString()).filterValues { isAvailableSoundRef(it) }
        } ?: current.interactionSoundId
        val importedVolumes = obj.optJSONObject("interactionVolume")?.let { readFloatMap(it.toString()) }
            ?: current.interactionVolume

        val next = current.copy(
            masterUiSoundsEnabled = obj.optBoolean("masterUiSoundsEnabled", current.masterUiSoundsEnabled),
            uiVolume = obj.optDouble("uiVolume", current.uiVolume.toDouble()).toFloat().coerceIn(0f, 1f),
            previewVolume = obj.optDouble("previewVolume", current.previewVolume.toDouble()).toFloat().coerceIn(0.1f, 1f),
            alarmVolume = obj.optDouble("alarmVolume", current.alarmVolume.toDouble()).toFloat().coerceIn(0.1f, 1f),
            defaultAlarmSoundId = keepIfAvailable(
                obj.optString("defaultAlarmSoundId", current.defaultAlarmSoundId),
                SoundPreferences.DEFAULT_ALARM_SOUND_ID
            ),
            alarmVibrationDefault = obj.optBoolean("alarmVibrationDefault", current.alarmVibrationDefault),
            singleUiSoundMode = obj.optBoolean("singleUiSoundMode", current.singleUiSoundMode),
            singleUiSoundId = keepIfAvailable(
                obj.optString("singleUiSoundId", current.singleUiSoundId),
                SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID
            ),
            interactionEnabled = importedEnabled,
            interactionSoundId = importedSoundsMap,
            interactionVolume = importedVolumes
        )
        _preferences.value = next
        savePreferences(prefs, next)
    }

    private fun updateAndSave(transform: (SoundPreferences) -> SoundPreferences) {
        val next = transform(_preferences.value)
        _preferences.value = next
        savePreferences(prefs, next)
    }

    companion object {
        const val PREFS_NAME = "system_sound_preferences_v2"
        private const val KEY_MASTER_UI_ENABLED = "master_ui_enabled"
        private const val KEY_UI_VOLUME = "ui_volume"
        private const val KEY_PREVIEW_VOLUME = "preview_volume"
        private const val KEY_ALARM_VOLUME = "alarm_volume"
        private const val KEY_DEFAULT_ALARM_SOUND = "default_alarm_sound_id"
        private const val KEY_ALARM_VIBRATE_DEFAULT = "alarm_vibrate_default"
        private const val KEY_SINGLE_UI_SOUND_MODE = "single_ui_sound_mode"
        private const val KEY_SINGLE_UI_SOUND_ID = "single_ui_sound_id"
        private const val KEY_INTERACTION_ENABLED = "interaction_enabled_json"
        private const val KEY_INTERACTION_SOUNDS = "interaction_sounds_json"
        private const val KEY_INTERACTION_VOLUMES = "interaction_volumes_json"
        private const val KEY_IMPORTED_SOUNDS = "imported_sounds_json"

        fun loadPreferences(context: Context): SoundPreferences {
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return SoundPreferences(
                masterUiSoundsEnabled = p.getBoolean(KEY_MASTER_UI_ENABLED, true),
                uiVolume = p.getFloat(KEY_UI_VOLUME, 0.78f).coerceIn(0f, 1f),
                previewVolume = p.getFloat(KEY_PREVIEW_VOLUME, 0.85f).coerceIn(0.1f, 1f),
                alarmVolume = p.getFloat(KEY_ALARM_VOLUME, 0.90f).coerceIn(0.1f, 1f),
                defaultAlarmSoundId = p.getString(KEY_DEFAULT_ALARM_SOUND, SoundPreferences.DEFAULT_ALARM_SOUND_ID)
                    ?.takeIf { it.isNotBlank() } ?: SoundPreferences.DEFAULT_ALARM_SOUND_ID,
                alarmVibrationDefault = p.getBoolean(KEY_ALARM_VIBRATE_DEFAULT, true),
                singleUiSoundMode = p.getBoolean(KEY_SINGLE_UI_SOUND_MODE, false),
                singleUiSoundId = p.getString(KEY_SINGLE_UI_SOUND_ID, SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID)
                    ?.takeIf { it.isNotBlank() } ?: SoundPreferences.DEFAULT_SINGLE_UI_SOUND_ID,
                interactionEnabled = readBoolMap(p.getString(KEY_INTERACTION_ENABLED, null)),
                interactionSoundId = readStringMap(p.getString(KEY_INTERACTION_SOUNDS, null)),
                interactionVolume = readFloatMap(p.getString(KEY_INTERACTION_VOLUMES, null)),
                importedSounds = readImportedSounds(p.getString(KEY_IMPORTED_SOUNDS, null))
            )
        }

        private fun savePreferences(prefs: android.content.SharedPreferences, data: SoundPreferences) {
            prefs.edit()
                .putBoolean(KEY_MASTER_UI_ENABLED, data.masterUiSoundsEnabled)
                .putFloat(KEY_UI_VOLUME, data.uiVolume.coerceIn(0f, 1f))
                .putFloat(KEY_PREVIEW_VOLUME, data.previewVolume.coerceIn(0.1f, 1f))
                .putFloat(KEY_ALARM_VOLUME, data.alarmVolume.coerceIn(0.1f, 1f))
                .putString(KEY_DEFAULT_ALARM_SOUND, data.defaultAlarmSoundId)
                .putBoolean(KEY_ALARM_VIBRATE_DEFAULT, data.alarmVibrationDefault)
                .putBoolean(KEY_SINGLE_UI_SOUND_MODE, data.singleUiSoundMode)
                .putString(KEY_SINGLE_UI_SOUND_ID, data.singleUiSoundId)
                .putString(KEY_INTERACTION_ENABLED, writeBoolMap(data.interactionEnabled))
                .putString(KEY_INTERACTION_SOUNDS, writeStringMap(data.interactionSoundId))
                .putString(KEY_INTERACTION_VOLUMES, writeFloatMap(data.interactionVolume))
                .putString(KEY_IMPORTED_SOUNDS, writeImportedSounds(data.importedSounds))
                .apply()
        }

        private fun writeBoolMap(map: Map<String, Boolean>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            return obj.toString()
        }

        private fun readBoolMap(raw: String?): Map<String, Boolean> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = mutableMapOf<String, Boolean>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = obj.optBoolean(k, true)
                }
                out
            }.getOrDefault(emptyMap())
        }

        private fun writeStringMap(map: Map<String, String>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            return obj.toString()
        }

        private fun readStringMap(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "")
                    if (v.isNotBlank()) out[k] = v
                }
                out
            }.getOrDefault(emptyMap())
        }

        private fun writeFloatMap(map: Map<String, Float>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k, v.toDouble()) }
            return obj.toString()
        }

        private fun readFloatMap(raw: String?): Map<String, Float> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = mutableMapOf<String, Float>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = obj.optDouble(k, 1.0).toFloat().coerceIn(0f, 1f)
                }
                out
            }.getOrDefault(emptyMap())
        }

        private fun writeImportedSounds(list: List<ImportedSound>): String {
            val arr = JSONArray()
            list.forEach { s ->
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("displayName", s.displayName)
                    put("filePath", s.filePath)
                    put("extension", s.extension)
                    put("fileSizeBytes", s.fileSizeBytes)
                    put("durationMs", s.durationMs)
                    put("addedAtMs", s.addedAtMs)
                })
            }
            return arr.toString()
        }

        private fun readImportedSounds(raw: String?): List<ImportedSound> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "")
                        val path = o.optString("filePath", "")
                        if (id.isBlank() || path.isBlank()) continue
                        add(
                            ImportedSound(
                                id = id,
                                displayName = o.optString("displayName", "Imported Sound"),
                                filePath = path,
                                extension = o.optString("extension", "wav"),
                                fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                                durationMs = o.optInt("durationMs", 0),
                                addedAtMs = o.optLong("addedAtMs", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
