package com.example.data.repository

import androidx.annotation.RawRes
import com.example.R
import java.util.Locale

enum class SoundCategory(val id: String, val label: String, val subtitle: String) {
    UI_CLICK("UI_CLICK", "UI Click Sounds", "Crisp, soft taps for everyday controls"),
    NAVIGATION("NAVIGATION", "Navigation Sounds", "Airy, minimal transitions between views"),
    CONFIRMATION("CONFIRMATION", "Confirmation Sounds", "Warm cues for saves, tasks, and alerts"),
    ERROR("ERROR", "Error Sounds", "Subtle, calm rejection and warning cues"),
    ALARM("ALARM", "Alarm Sounds", "Clear, musical wake-up tones built for looping")
}

enum class SoundInteractionType(
    val id: String,
    val label: String,
    val description: String,
    val preferredCategory: SoundCategory,
    val defaultSoundId: String
) {
    BUTTON("BUTTON", "Button clicks", "Primary and secondary action buttons", SoundCategory.UI_CLICK, "ui_soft_click"),
    NAVIGATION("NAVIGATION", "Navigation taps", "Bottom bar, sidebar, and back actions", SoundCategory.NAVIGATION, "nav_soft_transition"),
    TOGGLE("TOGGLE", "Toggle switches", "On/off switches across settings and alarms", SoundCategory.UI_CLICK, "ui_soft_switch"),
    CHECKBOX("CHECKBOX", "Checkboxes", "Checklists and binary selectors", SoundCategory.UI_CLICK, "ui_minimal_click"),
    DROPDOWN("DROPDOWN", "Dropdown selections", "Opening and picking dropdown items", SoundCategory.UI_CLICK, "ui_digital_tap"),
    MENU_OPEN("MENU_OPEN", "Opening menus", "Expandable menus and sheets", SoundCategory.NAVIGATION, "nav_airy_switch"),
    MENU_CLOSE("MENU_CLOSE", "Closing menus", "Dismissing menus and sheets", SoundCategory.NAVIGATION, "nav_minimal_navigation"),
    DIALOG_OPEN("DIALOG_OPEN", "Opening dialogs", "Pop-up editors and pickers", SoundCategory.NAVIGATION, "nav_gentle_slide"),
    DIALOG_CLOSE("DIALOG_CLOSE", "Closing dialogs", "Cancel and dismiss actions", SoundCategory.NAVIGATION, "nav_minimal_navigation"),
    SAVE("SAVE", "Saving changes", "Saving forms, edits, and preferences", SoundCategory.CONFIRMATION, "conf_soft_success"),
    ADD("ADD", "Adding items", "Creating tasks, habits, events, or goals", SoundCategory.UI_CLICK, "ui_glass_tap"),
    DELETE("DELETE", "Deleting items", "Removing entries after confirmation", SoundCategory.UI_CLICK, "ui_smooth_touch"),
    COMPLETE_TASK("COMPLETE_TASK", "Completing tasks", "Checking off a task", SoundCategory.CONFIRMATION, "conf_smooth_completion"),
    COMPLETE_HABIT("COMPLETE_HABIT", "Completing habits", "Logging a daily habit", SoundCategory.CONFIRMATION, "conf_crystal_confirmation"),
    TIMER_START("TIMER_START", "Starting timers", "Starting focus or workout timers", SoundCategory.UI_CLICK, "ui_futuristic_tap"),
    TIMER_STOP("TIMER_STOP", "Stopping timers", "Pausing, resetting, or ending timers", SoundCategory.UI_CLICK, "ui_smooth_touch"),
    SELECT_OPTION("SELECT_OPTION", "Selecting options", "Chips, tabs, and filter pills", SoundCategory.UI_CLICK, "ui_crystal_touch"),
    SUCCESS("SUCCESS", "Successful actions", "Completed saves, imports, and alerts", SoundCategory.CONFIRMATION, "conf_gentle_chime"),
    ERROR("ERROR", "Error feedback", "Validation issues and failed actions", SoundCategory.ERROR, "err_soft_error"),
    CALENDAR_DATE("CALENDAR_DATE", "Calendar date selection", "Choosing a date cell", SoundCategory.UI_CLICK, "ui_glass_tap"),
    CLOCK_TIME("CLOCK_TIME", "Clock time selection", "Picking hours, minutes, or AM/PM", SoundCategory.UI_CLICK, "ui_minimal_click");

    companion object {
        fun fromId(id: String?): SoundInteractionType? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
    }
}

data class BuiltInSound(
    val id: String,
    val name: String,
    val category: SoundCategory,
    val description: String,
    @RawRes val rawResId: Int,
    val durationMs: Int
) {
    val isAlarm: Boolean get() = category == SoundCategory.ALARM
}

data class ImportedSound(
    val id: String,
    val displayName: String,
    val filePath: String,
    val extension: String,
    val fileSizeBytes: Long,
    val durationMs: Int,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    val soundRefId: String get() = "${IMPORTED_PREFIX}$id"

    companion object {
        const val IMPORTED_PREFIX = "imported:"
        fun isImportedRef(soundId: String?): Boolean = soundId?.startsWith(IMPORTED_PREFIX) == true
        fun extractImportedId(soundId: String): String = soundId.removePrefix(IMPORTED_PREFIX)
    }
}

data class SoundPreferences(
    val masterUiSoundsEnabled: Boolean = true,
    val uiVolume: Float = 0.78f,
    val previewVolume: Float = 0.85f,
    val alarmVolume: Float = 0.90f,
    val defaultAlarmSoundId: String = DEFAULT_ALARM_SOUND_ID,
    val alarmVibrationDefault: Boolean = true,
    val singleUiSoundMode: Boolean = false,
    val singleUiSoundId: String = DEFAULT_SINGLE_UI_SOUND_ID,
    val interactionEnabled: Map<String, Boolean> = emptyMap(),
    val interactionSoundId: Map<String, String> = emptyMap(),
    val interactionVolume: Map<String, Float> = emptyMap(),
    val importedSounds: List<ImportedSound> = emptyList()
) {
    fun isInteractionEnabled(type: SoundInteractionType): Boolean =
        interactionEnabled[type.id] ?: true

    fun soundIdFor(type: SoundInteractionType): String =
        interactionSoundId[type.id]?.takeIf { it.isNotBlank() } ?: type.defaultSoundId

    /** Returns the sound that will actually play for [type], respecting single-sound mode. */
    fun effectiveSoundIdFor(type: SoundInteractionType): String =
        if (singleUiSoundMode) singleUiSoundId.ifBlank { DEFAULT_SINGLE_UI_SOUND_ID }
        else soundIdFor(type)

    fun isCustomSelection(type: SoundInteractionType): Boolean =
        interactionSoundId[type.id]?.takeIf { it.isNotBlank() && it != type.defaultSoundId } != null

    fun volumeFor(type: SoundInteractionType): Float =
        (interactionVolume[type.id] ?: 1.0f).coerceIn(0f, 1f)

    fun findImported(soundRefId: String): ImportedSound? {
        if (!ImportedSound.isImportedRef(soundRefId)) return null
        val rawId = ImportedSound.extractImportedId(soundRefId)
        return importedSounds.firstOrNull { it.id == rawId }
    }

    companion object {
        const val DEFAULT_SINGLE_UI_SOUND_ID = "ui_soft_click"
        const val DEFAULT_ALARM_SOUND_ID = "alarm_gentle_morning"
        const val DEVICE_ALARM_SOUND_ID = "device_default_alarm"
    }
}

object SoundCatalog {

    val builtInSounds: List<BuiltInSound> = listOf(
        // UI Click Sounds (8)
        BuiltInSound("ui_soft_click", "Soft Click", SoundCategory.UI_CLICK, "Warm damped micro-click", R.raw.ui_soft_click, 52),
        BuiltInSound("ui_glass_tap", "Glass Tap", SoundCategory.UI_CLICK, "Delicate crystal droplet tap", R.raw.ui_glass_tap, 130),
        BuiltInSound("ui_digital_tap", "Digital Tap", SoundCategory.UI_CLICK, "Crisp rounded electronic pulse", R.raw.ui_digital_tap, 62),
        BuiltInSound("ui_smooth_touch", "Smooth Touch", SoundCategory.UI_CLICK, "Velvety soft low-mid tap", R.raw.ui_smooth_touch, 68),
        BuiltInSound("ui_minimal_click", "Minimal Click", SoundCategory.UI_CLICK, "Precision OIS-style micro-tick", R.raw.ui_minimal_click, 48),
        BuiltInSound("ui_crystal_touch", "Crystal Touch", SoundCategory.UI_CLICK, "Bright airy glass overtone", R.raw.ui_crystal_touch, 157),
        BuiltInSound("ui_soft_switch", "Soft Switch", SoundCategory.UI_CLICK, "Tactile two-step toggle snap", R.raw.ui_soft_switch, 76),
        BuiltInSound("ui_futuristic_tap", "Futuristic Tap", SoundCategory.UI_CLICK, "Sleek modulated synth tap", R.raw.ui_futuristic_tap, 116),

        // Navigation Sounds (5)
        BuiltInSound("nav_soft_transition", "Soft Transition", SoundCategory.NAVIGATION, "Gentle airy sweep and fifth", R.raw.nav_soft_transition, 240),
        BuiltInSound("nav_airy_switch", "Airy Switch", SoundCategory.NAVIGATION, "Light upward shimmer glide", R.raw.nav_airy_switch, 200),
        BuiltInSound("nav_gentle_slide", "Gentle Slide", SoundCategory.NAVIGATION, "Subtle silky horizontal hush", R.raw.nav_gentle_slide, 165),
        BuiltInSound("nav_digital_transition", "Digital Transition", SoundCategory.NAVIGATION, "Clean dual-step harmonic cue", R.raw.nav_digital_transition, 186),
        BuiltInSound("nav_minimal_navigation", "Minimal Navigation", SoundCategory.NAVIGATION, "Feather-light return tick", R.raw.nav_minimal_navigation, 136),

        // Confirmation Sounds (5)
        BuiltInSound("conf_soft_success", "Soft Success", SoundCategory.CONFIRMATION, "Gentle rising major third", R.raw.conf_soft_success, 470),
        BuiltInSound("conf_gentle_chime", "Gentle Chime", SoundCategory.CONFIRMATION, "Warm layered triad chime", R.raw.conf_gentle_chime, 640),
        BuiltInSound("conf_crystal_confirmation", "Crystal Confirmation", SoundCategory.CONFIRMATION, "Sparkling glass arpeggio", R.raw.conf_crystal_confirmation, 570),
        BuiltInSound("conf_smooth_completion", "Smooth Completion", SoundCategory.CONFIRMATION, "Satisfying completion pluck", R.raw.conf_smooth_completion, 515),
        BuiltInSound("conf_subtle_notification", "Subtle Notification", SoundCategory.CONFIRMATION, "Quiet refined double chime", R.raw.conf_subtle_notification, 430),

        // Error Sounds (3)
        BuiltInSound("err_soft_error", "Soft Error", SoundCategory.ERROR, "Calm muted double drop", R.raw.err_soft_error, 235),
        BuiltInSound("err_digital_warning", "Digital Warning", SoundCategory.ERROR, "Restrained descending cue", R.raw.err_digital_warning, 255),
        BuiltInSound("err_gentle_rejection", "Gentle Rejection", SoundCategory.ERROR, "Low cushioned feedback tone", R.raw.err_gentle_rejection, 195),

        // Alarm Sounds (10)
        BuiltInSound("alarm_classic_digital", "Classic Digital Alarm", SoundCategory.ALARM, "Crisp pulsing watch cadence", R.raw.alarm_classic_digital, 2520),
        BuiltInSound("alarm_gentle_morning", "Gentle Morning", SoundCategory.ALARM, "Warm sunrise marimba chords", R.raw.alarm_gentle_morning, 3660),
        BuiltInSound("alarm_soft_piano", "Soft Piano", SoundCategory.ALARM, "Expressive major-9th arpeggio", R.raw.alarm_soft_piano, 3900),
        BuiltInSound("alarm_bell", "Bell", SoundCategory.ALARM, "Clear resonant harmonic bell", R.raw.alarm_bell, 3360),
        BuiltInSound("alarm_nature", "Nature", SoundCategory.ALARM, "Stylized morning birdsong & breeze", R.raw.alarm_nature, 3720),
        BuiltInSound("alarm_water", "Water", SoundCategory.ALARM, "Gentle stream & musical droplets", R.raw.alarm_water, 3600),
        BuiltInSound("alarm_ambient", "Ambient", SoundCategory.ALARM, "Spacious warm atmospheric swell", R.raw.alarm_ambient, 4020),
        BuiltInSound("alarm_minimal_electronic", "Minimal Electronic", SoundCategory.ALARM, "Modern rhythmic synth plucks", R.raw.alarm_minimal_electronic, 2960),
        BuiltInSound("alarm_gradual_wakeup", "Gradual Wake-Up", SoundCategory.ALARM, "Slowly rising calm harmonics", R.raw.alarm_gradual_wakeup, 4240),
        BuiltInSound("alarm_modern_digital", "Modern Digital Alarm", SoundCategory.ALARM, "Contemporary melodic alert", R.raw.alarm_modern_digital, 2990)
    )

    private val byId = builtInSounds.associateBy { it.id }

    fun findById(id: String?): BuiltInSound? = if (id == null) null else byId[id]

    fun byCategory(category: SoundCategory): List<BuiltInSound> =
        builtInSounds.filter { it.category == category }

    val uiSounds: List<BuiltInSound> get() = builtInSounds.filter { !it.isAlarm }
    val alarmSounds: List<BuiltInSound> get() = builtInSounds.filter { it.isAlarm }

    fun mapLegacyAlarmToneId(legacyToneId: String?): String = when (legacyToneId?.uppercase()) {
        "SYSTEM_CHIME", "CHIME" -> "alarm_gentle_morning"
        "SOFT_BELL" -> "alarm_bell"
        "RISE_TONE" -> "alarm_gradual_wakeup"
        "DEVICE_ALARM", SoundPreferences.DEVICE_ALARM_SOUND_ID.uppercase() -> SoundPreferences.DEVICE_ALARM_SOUND_ID
        else -> {
            if (legacyToneId != null && (findById(legacyToneId)?.isAlarm == true || ImportedSound.isImportedRef(legacyToneId))) {
                legacyToneId
            } else {
                SoundPreferences.DEFAULT_ALARM_SOUND_ID
            }
        }
    }

    fun resolveLabel(soundId: String, importedSounds: List<ImportedSound>): String {
        if (soundId == SoundPreferences.DEVICE_ALARM_SOUND_ID) return "Phone Default Alarm"
        if (ImportedSound.isImportedRef(soundId)) {
            val id = ImportedSound.extractImportedId(soundId)
            return importedSounds.firstOrNull { it.id == id }?.displayName ?: "Missing Imported Sound"
        }
        return findById(soundId)?.name ?: "Soft Click"
    }

    fun formatDuration(ms: Int): String {
        return if (ms < 1000) "${ms} ms"
        else String.format(Locale.US, "%.1f s", ms / 1000.0)
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
