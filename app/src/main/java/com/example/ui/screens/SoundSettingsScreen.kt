package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlarmEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.AlarmMeta
import com.example.data.repository.ImportedSound
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundCategory
import com.example.data.repository.SoundInteractionType
import com.example.data.repository.SoundPreferences
import com.example.ui.components.ApplySoundTargetDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.PastelBadgePill
import com.example.ui.components.SoundPickerDialog
import com.example.ui.components.SoundPreviewSelectRow
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils
import com.example.util.SoundImporter

private enum class SoundTab(val label: String) {
    GENERAL("General"),
    LIBRARY("Library"),
    INTERACTIONS("Interactions"),
    ALARMS("Alarms"),
    IMPORTED("Imported")
}

@Composable
fun SoundSettingsScreen(
    profile: UserProfileEntity,
    soundPrefs: SoundPreferences,
    previewingSoundId: String?,
    importError: String?,
    alarms: List<AlarmEntity>,
    alarmMeta: Map<Long, AlarmMeta>,
    onSetMasterUiEnabled: (Boolean) -> Unit,
    onSetUiVolume: (Float) -> Unit,
    onSetPreviewVolume: (Float) -> Unit,
    onSetAlarmVolume: (Float) -> Unit,
    onSetDefaultAlarmSound: (String) -> Unit,
    onSetDefaultAlarmVibration: (Boolean) -> Unit,
    onSetSingleUiSoundMode: (Boolean) -> Unit = {},
    onSetSingleUiSound: (String) -> Unit = {},
    onSetInteractionEnabled: (SoundInteractionType, Boolean) -> Unit,
    onSetInteractionSound: (SoundInteractionType, String) -> Unit,
    onSetInteractionVolume: (SoundInteractionType, Float) -> Unit,
    onResetInteraction: (SoundInteractionType) -> Unit,
    onRestoreDefaults: () -> Unit,
    onUpdateAmbientAudio: (Boolean, Boolean, Float, Float, Float, Boolean, String) -> Unit,
    onPreviewSound: (String, Float?) -> Unit,
    onStopPreview: () -> Unit,
    onImportSound: (Uri, String?) -> Unit,
    onRemoveImportedSound: (ImportedSound) -> Unit,
    onClearImportError: () -> Unit,
    onUpdateAlarmSound: (AlarmEntity, String, Float?) -> Unit,
    onBack: () -> Unit
) {
    // Automatically stop any active sound preview when leaving Settings → Sounds
    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    var activeTab by remember { mutableStateOf(SoundTab.GENERAL) }
    var libraryCategory by remember { mutableStateOf<SoundCategory?>(null) }
    var pickingInteraction by remember { mutableStateOf<SoundInteractionType?>(null) }
    var pickingSingleUiSound by remember { mutableStateOf(false) }
    var pickingDefaultAlarm by remember { mutableStateOf(false) }
    var pickingForAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var applyTargetSound by remember { mutableStateOf<Pair<String, String>?>(null) } // (soundId, label)
    var applyTargetIsAlarm by remember { mutableStateOf(false) }
    var replacingSoundId by remember { mutableStateOf<String?>(null) }
    var deletingImported by remember { mutableStateOf<ImportedSound?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val replaceTarget = replacingSoundId
        replacingSoundId = null
        if (uri != null) {
            onImportSound(uri, replaceTarget)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sound_settings_screen")
    ) {
        MinimalTopBar(
            title = "Sounds",
            onBack = {
                onStopPreview()
                onBack()
            },
            trailing = {
                if (previewingSoundId != null) {
                    IconButton(onClick = onStopPreview, modifier = Modifier.testTag("sounds_stop_preview_topbar")) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop preview", tint = AppColors.danger)
                    }
                }
            }
        )

        // Clean horizontal section switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SoundTab.entries.forEach { tab ->
                MinimalChip(
                    label = tab.label,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    testTag = "sounds_tab_${tab.name.lowercase()}"
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                SoundTab.GENERAL -> {
                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(20.dp))
                                    Text("UI Interaction Sounds", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                }
                                Text(
                                    "Subtle clicks, transitions, and confirmations. Turning these off never disables alarms.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                SoundSwitchRow(
                                    label = "Master UI sounds",
                                    checked = soundPrefs.masterUiSoundsEnabled,
                                    onCheckedChange = onSetMasterUiEnabled,
                                    testTag = "master_ui_sounds_switch"
                                )
                                VolumeSliderRow(
                                    label = "UI sound volume",
                                    value = soundPrefs.uiVolume,
                                    enabled = soundPrefs.masterUiSoundsEnabled,
                                    onValueChange = onSetUiVolume,
                                    testTag = "ui_volume_slider"
                                )
                                VolumeSliderRow(
                                    label = "Sound preview volume",
                                    value = soundPrefs.previewVolume,
                                    enabled = true,
                                    valueRange = 0.1f..1f,
                                    onValueChange = onSetPreviewVolume,
                                    testTag = "preview_volume_slider"
                                )
                                SoundSwitchRow(
                                    label = "Use one sound for all buttons & taps",
                                    checked = soundPrefs.singleUiSoundMode,
                                    onCheckedChange = onSetSingleUiSoundMode,
                                    testTag = "single_ui_sound_switch"
                                )
                                if (soundPrefs.singleUiSoundMode) {
                                    val singleLabel = SoundCatalog.resolveLabel(soundPrefs.singleUiSoundId, soundPrefs.importedSounds)
                                    val isPlayingSingle = previewingSoundId == soundPrefs.singleUiSoundId
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Selected click sound", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                            Text(singleLabel, style = MaterialTheme.typography.titleSmall, color = AppColors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (isPlayingSingle) onStopPreview()
                                                else onPreviewSound(soundPrefs.singleUiSoundId, soundPrefs.previewVolume)
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(if (isPlayingSingle) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isPlayingSingle) "Stop" else "Test")
                                        }
                                        Button(
                                            onClick = { pickingSingleUiSound = true },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("choose_single_ui_sound_button")
                                        ) {
                                            Text("Choose")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(20.dp))
                                    Text("Independent Alarm Audio", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                }
                                Text(
                                    "Always audible even if UI sounds are turned off or muted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                VolumeSliderRow(
                                    label = "Alarm volume",
                                    value = soundPrefs.alarmVolume,
                                    enabled = true,
                                    valueRange = 0.1f..1f,
                                    onValueChange = onSetAlarmVolume,
                                    testTag = "alarm_volume_slider"
                                )
                                SoundSwitchRow(
                                    label = "Default alarm vibration",
                                    checked = soundPrefs.alarmVibrationDefault,
                                    onCheckedChange = onSetDefaultAlarmVibration
                                )
                            }
                        }
                    }

                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Quick Access", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { activeTab = SoundTab.LIBRARY },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Library")
                                    }
                                    OutlinedButton(
                                        onClick = { activeTab = SoundTab.IMPORTED },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Import")
                                    }
                                }
                                TextButton(
                                    onClick = { showRestoreConfirm = true },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("restore_sound_defaults_button")
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = AppColors.textSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Restore Default Sound Settings", color = AppColors.textSecondary)
                                }
                            }
                        }
                    }

                    // Preserve existing Ambient Focus Audio controls
                    item {
                        MinimalCard {
                            var musicOn by remember(profile.musicEnabled) { mutableStateOf(profile.musicEnabled) }
                            var musicVol by remember(profile.musicVolume) { mutableStateOf(profile.musicVolume) }
                            var mood by remember(profile.musicMood) { mutableStateOf(profile.musicMood) }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ambient Focus Audio", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                SoundSwitchRow(
                                    label = "Enable ambient pad",
                                    checked = musicOn,
                                    onCheckedChange = {
                                        musicOn = it
                                        onUpdateAmbientAudio(profile.soundEnabled, it, profile.masterVolume, profile.sfxVolume, musicVol, profile.isMuted, mood)
                                    }
                                )
                                VolumeSliderRow(
                                    label = "Ambient volume",
                                    value = musicVol,
                                    enabled = musicOn,
                                    onValueChange = {
                                        musicVol = it
                                        onUpdateAmbientAudio(profile.soundEnabled, musicOn, profile.masterVolume, profile.sfxVolume, it, profile.isMuted, mood)
                                    }
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("CALM" to "Calm", "FOCUS" to "Focus", "SOFT" to "Soft").forEach { (id, label) ->
                                        MinimalChip(
                                            label = label,
                                            selected = mood == id,
                                            onClick = {
                                                mood = id
                                                onUpdateAmbientAudio(profile.soundEnabled, musicOn, profile.masterVolume, profile.sfxVolume, musicVol, profile.isMuted, id)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SoundTab.LIBRARY -> {
                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Premium Sound Library", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Text(
                                    "Preview and compare all 31 original offline sounds. Previewing never selects a sound automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MinimalChip("All (31)", libraryCategory == null, { libraryCategory = null })
                                    SoundCategory.entries.forEach { cat ->
                                        MinimalChip(
                                            label = cat.label.removeSuffix(" Sounds"),
                                            selected = libraryCategory == cat,
                                            onClick = { libraryCategory = cat }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val categories = if (libraryCategory == null) SoundCategory.entries else listOf(libraryCategory!!)
                    categories.forEach { cat ->
                        val itemsInCat = SoundCatalog.byCategory(cat)
                        item(key = "cat_hdr_${cat.id}") {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Text(cat.label, style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Text(cat.subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                            }
                        }
                        items(itemsInCat, key = { it.id }) { sound ->
                            val isUsedByDefaultAlarm = soundPrefs.defaultAlarmSoundId == sound.id
                            val isUsedGlobally = soundPrefs.singleUiSoundMode && soundPrefs.singleUiSoundId == sound.id
                            val usedByInteractions = if (soundPrefs.singleUiSoundMode) 0 else SoundInteractionType.entries.count { soundPrefs.soundIdFor(it) == sound.id }
                            val badge = when {
                                isUsedGlobally -> "All Buttons"
                                isUsedByDefaultAlarm -> "Default Alarm"
                                usedByInteractions > 0 -> "Used ($usedByInteractions)"
                                else -> null
                            }
                            SoundPreviewSelectRow(
                                name = sound.name,
                                subtitle = sound.description,
                                durationText = SoundCatalog.formatDuration(sound.durationMs),
                                isPlaying = previewingSoundId == sound.id,
                                isSelected = isUsedGlobally || isUsedByDefaultAlarm || usedByInteractions > 0,
                                badgeText = badge,
                                selectLabel = "Apply…",
                                onPlayPreview = {
                                    onPreviewSound(sound.id, if (sound.isAlarm) soundPrefs.alarmVolume else soundPrefs.previewVolume)
                                },
                                onStopPreview = onStopPreview,
                                onSelect = {
                                    applyTargetIsAlarm = sound.isAlarm
                                    applyTargetSound = sound.id to sound.name
                                },
                                testTagPrefix = "lib_${sound.id}"
                            )
                        }
                    }
                }

                SoundTab.INTERACTIONS -> {
                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("Click & Interaction Sounds", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                        Text(
                                            if (soundPrefs.singleUiSoundMode) "Single-sound mode is active: every button and tap plays one chosen sound."
                                            else "Each action can have its own sound, or turn on single-sound mode below to use one sound everywhere.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppColors.textSecondary
                                        )
                                    }
                                }
                                SoundSwitchRow(
                                    label = "Use one sound for all buttons & taps",
                                    checked = soundPrefs.singleUiSoundMode,
                                    onCheckedChange = onSetSingleUiSoundMode
                                )
                                if (soundPrefs.singleUiSoundMode) {
                                    val singleLabel = SoundCatalog.resolveLabel(soundPrefs.singleUiSoundId, soundPrefs.importedSounds)
                                    val isPlayingSingle = previewingSoundId == soundPrefs.singleUiSoundId
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = singleLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = AppColors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                if (isPlayingSingle) onStopPreview()
                                                else onPreviewSound(soundPrefs.singleUiSoundId, soundPrefs.previewVolume)
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(if (isPlayingSingle) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isPlayingSingle) "Stop" else "Test")
                                        }
                                        Button(
                                            onClick = { pickingSingleUiSound = true },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Choose")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!soundPrefs.singleUiSoundMode) items(SoundInteractionType.entries, key = { it.id }) { type ->
                        val enabled = soundPrefs.isInteractionEnabled(type)
                        val activeId = soundPrefs.soundIdFor(type)
                        val activeLabel = SoundCatalog.resolveLabel(activeId, soundPrefs.importedSounds)
                        val isCustom = soundPrefs.isCustomSelection(type)
                        val vol = soundPrefs.volumeFor(type)
                        val isPlaying = previewingSoundId == activeId

                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(type.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                            PastelBadgePill(
                                                text = if (isCustom) "Custom" else "Default",
                                                bgColor = if (isCustom) AppColors.primary.copy(alpha = 0.16f) else AppColors.secondaryBg,
                                                textColor = if (isCustom) AppColors.primary else AppColors.textMuted
                                            )
                                        }
                                        Text(activeLabel, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { onSetInteractionEnabled(type, it) }
                                    )
                                }
                                if (enabled) {
                                    VolumeSliderRow(
                                        label = "Relative level",
                                        value = vol,
                                        enabled = soundPrefs.masterUiSoundsEnabled,
                                        onValueChange = { onSetInteractionVolume(type, it) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { if (isPlaying) onStopPreview() else onPreviewSound(activeId, soundPrefs.previewVolume) },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isPlaying) "Stop" else "Test")
                                    }
                                    Button(
                                        onClick = { pickingInteraction = type },
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("Change")
                                    }
                                    if (isCustom || !enabled || vol < 0.99f) {
                                        IconButton(onClick = { onResetInteraction(type) }) {
                                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset ${type.label}", tint = AppColors.textMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SoundTab.ALARMS -> {
                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Alarm Audio Controls", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Text(
                                    "Independent from UI sounds. Even with UI sounds off, alarms ring at this volume.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                VolumeSliderRow(
                                    label = "Global alarm volume",
                                    value = soundPrefs.alarmVolume,
                                    enabled = true,
                                    valueRange = 0.1f..1f,
                                    onValueChange = onSetAlarmVolume
                                )
                                val defaultLabel = SoundCatalog.resolveLabel(soundPrefs.defaultAlarmSoundId, soundPrefs.importedSounds)
                                val playingDefault = previewingSoundId == soundPrefs.defaultAlarmSoundId
                                SoundPreviewSelectRow(
                                    name = "Default: $defaultLabel",
                                    subtitle = "Used for newly created alarms",
                                    durationText = "Alarm",
                                    isPlaying = playingDefault,
                                    isSelected = true,
                                    selectLabel = "Change",
                                    onPlayPreview = { onPreviewSound(soundPrefs.defaultAlarmSoundId, soundPrefs.alarmVolume) },
                                    onStopPreview = onStopPreview,
                                    onSelect = { pickingDefaultAlarm = true }
                                )
                                SoundSwitchRow(
                                    label = "Vibrate by default",
                                    checked = soundPrefs.alarmVibrationDefault,
                                    onCheckedChange = onSetDefaultAlarmVibration
                                )
                            }
                        }
                    }
                    item {
                        Text("Your Alarms", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    }
                    if (alarms.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.Alarm,
                                title = "No alarms yet",
                                message = "Create alarms in Reminders & Alarms to assign individual tones and volumes."
                            )
                        }
                    } else {
                        items(alarms, key = { it.id }) { alarm ->
                            val meta = alarmMeta[alarm.id] ?: AlarmMeta()
                            val activeSoundId = meta.soundId.ifBlank { SoundCatalog.mapLegacyAlarmToneId(alarm.soundType) }
                            val label = if (meta.customSoundTitle.isNotBlank()) meta.customSoundTitle
                            else SoundCatalog.resolveLabel(activeSoundId, soundPrefs.importedSounds)
                            val alarmVol = if (meta.volume > 0f) meta.volume else soundPrefs.alarmVolume
                            val isPlaying = previewingSoundId == activeSoundId

                            SoundPreviewSelectRow(
                                name = "${alarm.label} · ${DateTimeUtils.formatTime(alarm.hour, alarm.minute)}",
                                subtitle = label,
                                durationText = "${(alarmVol * 100).toInt()}% vol",
                                isPlaying = isPlaying,
                                isSelected = false,
                                selectLabel = "Sound…",
                                onPlayPreview = { onPreviewSound(activeSoundId, alarmVol) },
                                onStopPreview = onStopPreview,
                                onSelect = { pickingForAlarm = alarm }
                            )
                        }
                    }
                }

                SoundTab.IMPORTED -> {
                    item {
                        MinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Import Your Own Sounds", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Text(
                                    "Import MP3, WAV, or OGG files (max 25 MB). Copies are saved privately inside the app so they keep working offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                Button(
                                    onClick = {
                                        replacingSoundId = null
                                        onClearImportError()
                                        importLauncher.launch(SoundImporter.SUPPORTED_MIME_TYPES)
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("import_sound_button")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Import Sound (MP3 / WAV / OGG)")
                                }
                            }
                        }
                    }

                    if (!importError.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AppColors.danger.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, AppColors.danger.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth().testTag("import_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AppColors.danger)
                                    Text(importError, style = MaterialTheme.typography.bodySmall, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                                    IconButton(onClick = onClearImportError) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = AppColors.textMuted)
                                    }
                                }
                            }
                        }
                    }

                    if (soundPrefs.importedSounds.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.AudioFile,
                                title = "No imported sounds yet",
                                message = "Tap Import Sound above to bring in your own MP3, WAV, or OGG files for UI feedback or alarms."
                            )
                        }
                    } else {
                        items(soundPrefs.importedSounds, key = { it.id }) { imp ->
                            val isPlaying = previewingSoundId == imp.soundRefId
                            MinimalCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = AppColors.primary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(imp.displayName, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${imp.extension.uppercase()} · ${SoundCatalog.formatFileSize(imp.fileSizeBytes)}" +
                                                    if (imp.durationMs > 0) " · ${SoundCatalog.formatDuration(imp.durationMs)}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppColors.textSecondary
                                            )
                                        }
                                        IconButton(onClick = { deletingImported = imp }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove sound", tint = AppColors.danger)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { if (isPlaying) onStopPreview() else onPreviewSound(imp.soundRefId, soundPrefs.previewVolume) },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isPlaying) "Stop" else "Play")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                replacingSoundId = imp.id
                                                importLauncher.launch(SoundImporter.SUPPORTED_MIME_TYPES)
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Replace")
                                        }
                                        Button(
                                            onClick = {
                                                applyTargetIsAlarm = false
                                                applyTargetSound = imp.soundRefId to imp.displayName
                                            },
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Text("Apply")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    pickingInteraction?.let { interaction ->
        SoundPickerDialog(
            title = interaction.label,
            subtitle = "Preview and compare sounds before selecting",
            selectedSoundId = soundPrefs.soundIdFor(interaction),
            previewingSoundId = previewingSoundId,
            importedSounds = soundPrefs.importedSounds,
            alarmMode = false,
            initialCategory = interaction.preferredCategory,
            onPreview = { onPreviewSound(it, soundPrefs.previewVolume) },
            onStopPreview = onStopPreview,
            onSelect = {
                onSetInteractionSound(interaction, it)
                pickingInteraction = null
            },
            onDismiss = { pickingInteraction = null }
        )
    }

    if (pickingDefaultAlarm) {
        SoundPickerDialog(
            title = "Default Alarm Sound",
            subtitle = "Used for newly created alarms",
            selectedSoundId = soundPrefs.defaultAlarmSoundId,
            previewingSoundId = previewingSoundId,
            importedSounds = soundPrefs.importedSounds,
            alarmMode = true,
            onPreview = { onPreviewSound(it, soundPrefs.alarmVolume) },
            onStopPreview = onStopPreview,
            onSelect = {
                onSetDefaultAlarmSound(it)
                pickingDefaultAlarm = false
            },
            onDismiss = { pickingDefaultAlarm = false }
        )
    }

    pickingForAlarm?.let { alarm ->
        val meta = alarmMeta[alarm.id] ?: AlarmMeta()
        val currentId = meta.soundId.ifBlank { SoundCatalog.mapLegacyAlarmToneId(alarm.soundType) }
        val vol = if (meta.volume > 0f) meta.volume else soundPrefs.alarmVolume
        SoundPickerDialog(
            title = "${alarm.label} Sound",
            subtitle = "Saved independently for this alarm",
            selectedSoundId = currentId,
            previewingSoundId = previewingSoundId,
            importedSounds = soundPrefs.importedSounds,
            alarmMode = true,
            onPreview = { onPreviewSound(it, vol) },
            onStopPreview = onStopPreview,
            onSelect = {
                onUpdateAlarmSound(alarm, it, meta.volume)
                pickingForAlarm = null
            },
            onDismiss = { pickingForAlarm = null }
        )
    }

    if (pickingSingleUiSound) {
        SoundPickerDialog(
            title = "All Buttons & Taps Sound",
            subtitle = "Plays this one sound for every button and tap in System",
            selectedSoundId = soundPrefs.singleUiSoundId,
            previewingSoundId = previewingSoundId,
            importedSounds = soundPrefs.importedSounds,
            alarmMode = false,
            initialCategory = SoundCategory.UI_CLICK,
            onPreview = { onPreviewSound(it, soundPrefs.previewVolume) },
            onStopPreview = onStopPreview,
            onSelect = {
                onSetSingleUiSound(it)
                pickingSingleUiSound = false
            },
            onDismiss = { pickingSingleUiSound = false }
        )
    }

    applyTargetSound?.let { (soundId, soundName) ->
        ApplySoundTargetDialog(
            soundName = soundName,
            soundId = soundId,
            isAlarmSound = applyTargetIsAlarm,
            prefs = soundPrefs,
            onApplyToDefaultAlarm = { onSetDefaultAlarmSound(soundId) },
            onApplyToAllUi = { onSetSingleUiSound(soundId) },
            onApplyToInteraction = { interaction -> onSetInteractionSound(interaction, soundId) },
            onDismiss = { applyTargetSound = null }
        )
    }

    deletingImported?.let { target ->
        ConfirmDeleteDialog(
            title = "Remove Imported Sound",
            message = "Delete \"${target.displayName}\"? Any interaction using it will revert to default.",
            onConfirm = {
                onRemoveImportedSound(target)
                deletingImported = null
            },
            onDismiss = { deletingImported = null }
        )
    }

    if (showRestoreConfirm) {
        ConfirmDeleteDialog(
            title = "Restore Default Sound Settings",
            message = "Reset all UI interaction sounds, toggles, volumes, and default alarm tone back to defaults? Imported audio files will be kept.",
            confirmLabel = "Restore",
            onConfirm = {
                onRestoreDefaults()
                showRestoreConfirm = false
            },
            onDismiss = { showRestoreConfirm = false }
        )
    }
}

@Composable
private fun SoundSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    testTag: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) AppColors.textSecondary else AppColors.textMuted
            )
            Text(
                "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) AppColors.primary else AppColors.textMuted
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = valueRange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
