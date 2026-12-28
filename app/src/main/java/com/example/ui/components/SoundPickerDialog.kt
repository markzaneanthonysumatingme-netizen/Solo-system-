package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.ImportedSound
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundCategory
import com.example.data.repository.SoundInteractionType
import com.example.data.repository.SoundPreferences
import com.example.ui.theme.AppColors

data class PickableSoundOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val badge: String,
    val durationText: String
)

/**
 * Reusable sound testing & selection row used across the Sound Library,
 * Sound Picker dialogs, and Alarm editor.
 *
 * Previewing NEVER automatically selects a sound; selection happens only when
 * the user explicitly taps Select.
 */
@Composable
fun SoundPreviewSelectRow(
    name: String,
    subtitle: String,
    durationText: String,
    isPlaying: Boolean,
    isSelected: Boolean,
    onPlayPreview: () -> Unit,
    onStopPreview: () -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    selectLabel: String = if (isSelected) "Selected" else "Select",
    badgeText: String? = null,
    testTagPrefix: String = "sound_row"
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) AppColors.primary.copy(alpha = if (AppColors.isDark) 0.16f else 0.10f)
        else glassFillColor(baseColor = AppColors.secondaryBg),
        border = BorderStroke(
            width = if (isSelected) 1.2.dp else 0.8.dp,
            color = if (isSelected) AppColors.primary.copy(alpha = 0.65f) else AppColors.borderSubtle
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (isPlaying || isSelected) AppColors.primary else AppColors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = AppColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isSelected) {
                            PastelBadgePill(
                                text = "Selected",
                                bgColor = AppColors.primary.copy(alpha = 0.18f),
                                textColor = AppColors.primary
                            )
                        } else if (!badgeText.isNullOrBlank()) {
                            PastelBadgePill(
                                text = badgeText,
                                bgColor = AppColors.secondaryBg,
                                textColor = AppColors.textMuted
                            )
                        }
                    }
                    Text(
                        text = "$subtitle · $durationText",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPlaying) {
                    OutlinedButton(
                        onClick = onStopPreview,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, AppColors.danger.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_stop")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = AppColors.danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop", color = AppColors.danger, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onPlayPreview,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_play")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AppColors.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview", color = AppColors.textPrimary, maxLines = 1)
                    }
                }
                Button(
                    onClick = onSelect,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSelected) AppColors.primary.copy(alpha = 0.22f) else AppColors.buttonColor,
                        contentColor = if (isSelected) AppColors.primary else AppColors.onButton
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_select")
                ) {
                    if (isSelected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(selectLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Dialog for previewing, stopping, comparing, and explicitly selecting a sound
 * for a single UI interaction slot OR as an alarm sound.
 */
@Composable
fun SoundPickerDialog(
    title: String,
    subtitle: String,
    selectedSoundId: String,
    previewingSoundId: String?,
    importedSounds: List<ImportedSound>,
    alarmMode: Boolean,
    initialCategory: SoundCategory? = null,
    onPreview: (String) -> Unit,
    onStopPreview: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    var filterCategory by remember(initialCategory, alarmMode) {
        mutableStateOf(if (alarmMode) SoundCategory.ALARM else initialCategory)
    }

    val options = remember(filterCategory, importedSounds, alarmMode) {
        buildList {
            if (alarmMode) {
                SoundCatalog.alarmSounds.forEach { s ->
                    add(PickableSoundOption(s.id, s.name, s.description, "Built-in", SoundCatalog.formatDuration(s.durationMs)))
                }
                add(
                    PickableSoundOption(
                        SoundPreferences.DEVICE_ALARM_SOUND_ID,
                        "Phone Default Alarm",
                        "Uses your device's system alarm sound",
                        "Device",
                        "System"
                    )
                )
            } else {
                val list = if (filterCategory == null) SoundCatalog.uiSounds
                else SoundCatalog.byCategory(filterCategory!!)
                list.forEach { s ->
                    add(PickableSoundOption(s.id, s.name, s.description, s.category.label.removeSuffix(" Sounds"), SoundCatalog.formatDuration(s.durationMs)))
                }
            }
            importedSounds.forEach { imp ->
                add(
                    PickableSoundOption(
                        imp.soundRefId,
                        imp.displayName,
                        "Imported ${imp.extension.uppercase()} · ${SoundCatalog.formatFileSize(imp.fileSizeBytes)}",
                        "Imported",
                        if (imp.durationMs > 0) SoundCatalog.formatDuration(imp.durationMs) else "Local"
                    )
                )
            }
        }
    }

    Dialog(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .testTag("sound_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    }
                    if (previewingSoundId != null) {
                        IconButton(onClick = onStopPreview) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop preview", tint = AppColors.danger)
                        }
                    }
                }

                if (!alarmMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MinimalChip("All UI", filterCategory == null, { filterCategory = null })
                        listOf(
                            SoundCategory.UI_CLICK to "Clicks",
                            SoundCategory.NAVIGATION to "Navigation",
                            SoundCategory.CONFIRMATION to "Confirm",
                            SoundCategory.ERROR to "Error"
                        ).forEach { (cat, shortLabel) ->
                            MinimalChip(shortLabel, filterCategory == cat, { filterCategory = cat })
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(options, key = { it.id }) { opt ->
                        val isPlaying = previewingSoundId == opt.id
                        val isSelected = selectedSoundId == opt.id
                        SoundPreviewSelectRow(
                            name = opt.name,
                            subtitle = opt.subtitle,
                            durationText = opt.durationText,
                            isPlaying = isPlaying,
                            isSelected = isSelected,
                            badgeText = opt.badge,
                            onPlayPreview = { onPreview(opt.id) },
                            onStopPreview = onStopPreview,
                            onSelect = {
                                onStopPreview()
                                onSelect(opt.id)
                            },
                            testTagPrefix = "picker_${opt.id}"
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            onStopPreview()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close", color = AppColors.textSecondary)
                    }
                }
            }
        }
    }
}

/**
 * Dialog opened when user clicks Select on a sound inside the Sound Library or Imported Sounds,
 * letting them choose exactly which UI interaction(s) or Default Alarm should use that sound.
 */
@Composable
fun ApplySoundTargetDialog(
    soundName: String,
    soundId: String,
    isAlarmSound: Boolean,
    prefs: SoundPreferences,
    onApplyToDefaultAlarm: () -> Unit,
    onApplyToAllUi: (() -> Unit)? = null,
    onApplyToInteraction: (SoundInteractionType) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface(modifier = Modifier.testTag("apply_sound_target_dialog")) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Apply \"$soundName\"", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text(
                    "Choose where to use this sound. Previewing never changes your selection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onApplyToAllUi != null && (!isAlarmSound || ImportedSound.isImportedRef(soundId))) {
                        item {
                            val active = prefs.singleUiSoundMode && prefs.singleUiSoundId == soundId
                            Surface(
                                onClick = { onApplyToAllUi(); onDismiss() },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) AppColors.primary.copy(alpha = 0.16f) else glassFillColor(baseColor = AppColors.secondaryBg),
                                border = BorderStroke(0.9.dp, if (active) AppColors.primary else AppColors.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("apply_sound_all_ui")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("All Buttons & Taps", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                        Text("Play this one sound for every button and tap", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                    }
                                    if (active) Icon(Icons.Rounded.Check, contentDescription = "Active", tint = AppColors.primary)
                                }
                            }
                        }
                    }
                    item {
                        val active = prefs.defaultAlarmSoundId == soundId
                        Surface(
                            onClick = { onApplyToDefaultAlarm(); onDismiss() },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) AppColors.primary.copy(alpha = 0.16f) else glassFillColor(baseColor = AppColors.secondaryBg),
                            border = BorderStroke(0.9.dp, if (active) AppColors.primary else AppColors.borderSubtle),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Default Alarm Sound", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                    Text("Used for newly created alarms", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                }
                                if (active) Icon(Icons.Rounded.Check, contentDescription = "Active", tint = AppColors.primary)
                            }
                        }
                    }
                    if (!isAlarmSound || ImportedSound.isImportedRef(soundId)) {
                        items(SoundInteractionType.entries, key = { it.id }) { interaction ->
                            val active = !prefs.singleUiSoundMode && prefs.soundIdFor(interaction) == soundId
                            Surface(
                                onClick = { onApplyToInteraction(interaction); onDismiss() },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) AppColors.primary.copy(alpha = 0.16f) else glassFillColor(baseColor = AppColors.secondaryBg),
                                border = BorderStroke(0.9.dp, if (active) AppColors.primary else AppColors.borderSubtle),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(interaction.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                        Text(interaction.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                                    }
                                    if (active) Icon(Icons.Rounded.Check, contentDescription = "Active", tint = AppColors.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close", color = AppColors.textSecondary)
                    }
                }
            }
        }
    }
}
