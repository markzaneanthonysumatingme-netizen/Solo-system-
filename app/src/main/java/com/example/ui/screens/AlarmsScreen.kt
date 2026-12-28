package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AlarmEntity
import com.example.data.model.AlarmTone
import com.example.data.model.DayScheduleHelper
import com.example.data.repository.AlarmMeta
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundPreferences
import com.example.notifications.SystemAlarmScheduler
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.LocalUse24HourFormat
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.SoundPickerDialog
import com.example.ui.components.TimeSelectorField
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils
import kotlin.math.roundToInt

@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    alarmMeta: Map<Long, AlarmMeta> = emptyMap(),
    soundPrefs: SoundPreferences = SoundPreferences(),
    previewingSoundId: String? = null,
    onSaveAlarm: (AlarmEntity, AlarmMeta?) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onPreviewAlarm: (AlarmEntity) -> Unit,
    onPreviewSound: (String, Float?) -> Unit = { _, _ -> },
    onStopPreview: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val use24Hour = LocalUse24HourFormat.current
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AlarmEntity?>(null) }
    var deleting by remember { mutableStateOf<AlarmEntity?>(null) }
    val canExact = remember(context, alarms) { SystemAlarmScheduler.canScheduleExactAlarms(context) }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    val nextAlarmText = remember(alarms, use24Hour) {
        val active = alarms.filter { it.isEnabled }
        if (active.isEmpty()) "No active alarms"
        else {
            val next = active.minByOrNull {
                SystemAlarmScheduler.computeNextTriggerMillis(it.hour, it.minute, it.repeatDaysCsv)
            }
            if (next != null) {
                val trigger = SystemAlarmScheduler.computeNextTriggerMillis(next.hour, next.minute, next.repeatDaysCsv)
                val diffMins = ((trigger - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L)
                val h = diffMins / 60L
                val m = diffMins % 60L
                val inText = when {
                    h == 0L && m <= 1L -> "in less than a minute"
                    h == 0L -> "in ${m}m"
                    m == 0L -> "in ${h}h"
                    else -> "in ${h}h ${m}m"
                }
                "Next: ${next.label} · ${DateTimeUtils.formatTime(next.hour, next.minute, use24Hour)} ($inText)"
            } else "No active alarms"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("alarms_screen")
    ) {
        MinimalTopBar(
            title = "Alarms",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { editing = null; showCreate = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(end = 8.dp)
                        .testTag("add_alarm_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Alarm")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Next Alarm Summary Card
            item {
                MinimalCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = AppColors.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nextAlarmText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppColors.textPrimary
                            )
                            Text(
                                text = "Runs offline and restores automatically after device restart.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textMuted
                            )
                        }
                    }
                }
            }

            if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    MinimalCard(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AppColors.danger)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Exact Alarms", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                Text("Tap to allow exact wake-up timing even in Doze mode.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                            }
                        }
                    }
                }
            }

            if (alarms.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Alarm,
                        title = "No alarms scheduled",
                        message = "Create custom alarms with repeat weekdays, sounds, vibration, and snooze controls.",
                        actionLabel = "Add Alarm",
                        onAction = { editing = null; showCreate = true }
                    )
                }
            } else {
                items(alarms, key = { it.id }) { alarm ->
                    val meta = alarmMeta[alarm.id] ?: AlarmMeta()
                    val effectiveSoundId = meta.soundId.ifBlank { SoundCatalog.mapLegacyAlarmToneId(alarm.soundType) }
                    val toneLabel = if (meta.customSoundTitle.isNotBlank()) meta.customSoundTitle
                    else SoundCatalog.resolveLabel(effectiveSoundId, soundPrefs.importedSounds)
                    val effectiveVol = if (meta.volume in 0f..1f) meta.volume else soundPrefs.alarmVolume
                    val isPreviewingThis = previewingSoundId == effectiveSoundId || (meta.customSoundUri.isNotBlank() && previewingSoundId == meta.customSoundUri)
                    val alpha = if (alarm.isEnabled) 1f else 0.58f

                    MinimalCard(
                        onClick = { editing = alarm; showCreate = true },
                        modifier = Modifier.testTag("alarm_card_${alarm.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateTimeUtils.formatTime(alarm.hour, alarm.minute, use24Hour),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppColors.textPrimary.copy(alpha = alpha)
                                )
                                Text(
                                    text = "${alarm.label} · ${DayScheduleHelper.formatReadable(alarm.repeatDaysCsv)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppColors.textSecondary.copy(alpha = alpha),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = toneLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppColors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(effectiveVol * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppColors.textMuted
                                    )
                                    Text(
                                        text = if (alarm.vibrate) "Vibrate" else "Silent vib.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppColors.textMuted
                                    )
                                    Text(
                                        text = "Snooze ${meta.snoozeMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppColors.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = alarm.isEnabled,
                                onCheckedChange = { onToggleAlarm(alarm) },
                                modifier = Modifier.testTag("alarm_toggle_${alarm.id}")
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    if (isPreviewingThis) onStopPreview() else onPreviewAlarm(alarm)
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    if (isPreviewingThis) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPreviewingThis) "Stop" else "Preview")
                            }
                            IconButton(onClick = { deleting = alarm }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alarm", tint = AppColors.danger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val currentMeta = editing?.let { alarmMeta[it.id] } ?: AlarmMeta()
        AlarmEditorDialog(
            initial = editing,
            initialMeta = currentMeta,
            soundPrefs = soundPrefs,
            previewingSoundId = previewingSoundId,
            onPreviewSound = onPreviewSound,
            onStopPreview = onStopPreview,
            onSave = { entity, meta ->
                onSaveAlarm(entity, meta)
                showCreate = false
                editing = null
            },
            onDismiss = {
                onStopPreview()
                showCreate = false
                editing = null
            }
        )
    }

    deleting?.let { a ->
        ConfirmDeleteDialog(
            title = "Delete Alarm",
            message = "Delete \"${a.label}\"?",
            onConfirm = { onDeleteAlarm(a); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: AlarmEntity?,
    initialMeta: AlarmMeta,
    soundPrefs: SoundPreferences,
    previewingSoundId: String?,
    onPreviewSound: (String, Float?) -> Unit,
    onStopPreview: () -> Unit,
    onSave: (AlarmEntity, AlarmMeta) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val use24Hour = LocalUse24HourFormat.current

    var label by remember(initial) { mutableStateOf(initial?.label ?: "Morning Alarm") }
    var hour by remember(initial) { mutableIntStateOf(initial?.hour ?: 7) }
    var minute by remember(initial) { mutableIntStateOf(initial?.minute ?: 0) }
    var repeatDays by remember(initial) {
        mutableStateOf(
            if (initial == null) setOf(2, 3, 4, 5, 6)
            else DayScheduleHelper.parseDays(initial.repeatDaysCsv)
        )
    }
    var soundType by remember(initial) { mutableStateOf(initial?.soundType ?: AlarmTone.SYSTEM_CHIME.id) }
    var soundId by remember(initial, initialMeta, soundPrefs.defaultAlarmSoundId) {
        mutableStateOf(
            when {
                initialMeta.soundId.isNotBlank() -> initialMeta.soundId
                initial != null -> SoundCatalog.mapLegacyAlarmToneId(initial.soundType)
                else -> soundPrefs.defaultAlarmSoundId
            }
        )
    }
    var alarmVolume by remember(initialMeta, soundPrefs.alarmVolume) {
        mutableFloatStateOf(
            if (initialMeta.volume in 0.1f..1f) initialMeta.volume else soundPrefs.alarmVolume.coerceIn(0.15f, 1f)
        )
    }
    var customSoundUri by remember(initialMeta) { mutableStateOf(initialMeta.customSoundUri) }
    var customSoundTitle by remember(initialMeta) { mutableStateOf(initialMeta.customSoundTitle) }
    var vibrate by remember(initial) { mutableStateOf(initial?.vibrate ?: soundPrefs.alarmVibrationDefault) }
    var snoozeMinutes by remember(initialMeta) { mutableIntStateOf(initialMeta.snoozeMinutes) }
    var isEnabled by remember(initial) { mutableStateOf(initial?.isEnabled ?: true) }
    var showClockPicker by remember { mutableStateOf(false) }
    var showSoundPicker by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                val r = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull()
                customSoundUri = uri.toString()
                customSoundTitle = r?.getTitle(context)?.takeIf { it.isNotBlank() } ?: "Custom Sound"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "New Alarm" else "Edit Alarm",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.textPrimary
                )

                // Single-time Circular Clock Picker selector
                TimeSelectorField(
                    label = "Alarm Time",
                    hour = hour,
                    minute = minute,
                    use24Hour = use24Hour,
                    onClick = { showClockPicker = true },
                    testTag = "alarm_time_selector"
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Alarm name") },
                    singleLine = true,
                    colors = glassOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_label_input")
                )

                // Repeat weekdays
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Repeat", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text(
                            DayScheduleHelper.formatReadable(DayScheduleHelper.toCsv(repeatDays)),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayScheduleHelper.shortLetters.forEach { (dow, letter) ->
                            val selected = repeatDays.contains(dow)
                            Surface(
                                onClick = {
                                    repeatDays = if (selected) repeatDays - dow else repeatDays + dow
                                },
                                shape = CircleShape,
                                color = if (selected) AppColors.buttonColor else AppColors.secondaryBg,
                                border = BorderStroke(0.8.dp, if (selected) AppColors.primary else AppColors.borderSubtle),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = letter,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) AppColors.onButton else AppColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Independent Alarm Sound Picker (Preview never auto-selects)
                val selectedSoundLabel = if (customSoundTitle.isNotBlank()) customSoundTitle
                    else SoundCatalog.resolveLabel(soundId, soundPrefs.importedSounds)
                val isPreviewingSelected = previewingSoundId == soundId
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(16.dp))
                            Text("Alarm Sound", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        }
                        Text(
                            text = "Independent of UI sounds",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.textMuted
                        )
                    }
                    Surface(
                        color = AppColors.secondaryBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.8.dp, AppColors.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedSoundLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = AppColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (customSoundTitle.isNotBlank()) "Device ringtone" else "System audio library",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.textMuted
                                )
                            }
                            if (customSoundUri.isBlank()) {
                                IconButton(
                                    onClick = {
                                        if (isPreviewingSelected) onStopPreview()
                                        else onPreviewSound(soundId, alarmVolume)
                                    },
                                    modifier = Modifier.testTag("alarm_editor_preview_button")
                                ) {
                                    Icon(
                                        if (isPreviewingSelected) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPreviewingSelected) "Stop preview" else "Preview alarm sound",
                                        tint = AppColors.primary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onStopPreview()
                                    showSoundPicker = true
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("alarm_choose_sound_button")
                            ) {
                                Text("Choose")
                            }
                        }
                    }

                    // Independent Alarm Volume
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Alarm Volume", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                            Text("${(alarmVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = AppColors.primary)
                        }
                        Slider(
                            value = alarmVolume,
                            onValueChange = { alarmVolume = it },
                            valueRange = 0.15f..1f,
                            modifier = Modifier.testTag("alarm_volume_slider")
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onStopPreview()
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                if (customSoundUri.isNotBlank()) {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(customSoundUri))
                                }
                            }
                            runCatching { ringtonePickerLauncher.launch(intent) }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (customSoundTitle.isNotBlank()) "Phone Ringtone: $customSoundTitle"
                            else "Choose Phone Ringtone…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Snooze duration selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(16.dp))
                        Text("Snooze Duration", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30).forEach { mins ->
                            MinimalChip(
                                label = "${mins}m",
                                selected = snoozeMinutes == mins,
                                onClick = { snoozeMinutes = mins },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Vibration & Enabled switches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Vibration, contentDescription = null, tint = AppColors.textSecondary, modifier = Modifier.size(18.dp))
                        Text("Vibrate", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    }
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val entity = (initial ?: AlarmEntity(label = label)).copy(
                                label = label.trim().ifBlank { "Alarm" },
                                hour = hour,
                                minute = minute,
                                repeatDaysCsv = DayScheduleHelper.toCsv(repeatDays),
                                soundType = soundType,
                                vibrate = vibrate,
                                isEnabled = isEnabled
                            )
                            val meta = AlarmMeta(
                                snoozeMinutes = snoozeMinutes,
                                customSoundUri = customSoundUri,
                                customSoundTitle = customSoundTitle,
                                soundId = soundId,
                                volume = alarmVolume
                            )
                            onStopPreview()
                            onSave(entity, meta)
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("alarm_save_button")
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    if (showClockPicker) {
        CircularClockTimePickerDialog(
            title = "Alarm Time",
            initialHour = hour,
            initialMinute = minute,
            use24Hour = use24Hour,
            onConfirm = { h, m ->
                hour = h
                minute = m
                showClockPicker = false
            },
            onDismiss = { showClockPicker = false }
        )
    }

    if (showSoundPicker) {
        SoundPickerDialog(
            title = "Select Alarm Sound",
            subtitle = "Preview any alarm tone without selecting it. Tap Select to apply.",
            selectedSoundId = if (customSoundUri.isBlank()) soundId else "",
            previewingSoundId = previewingSoundId,
            importedSounds = soundPrefs.importedSounds,
            alarmMode = true,
            onPreview = { id -> onPreviewSound(id, alarmVolume) },
            onStopPreview = onStopPreview,
            onSelect = { chosenId ->
                soundId = chosenId
                customSoundUri = ""
                customSoundTitle = ""
                onStopPreview()
                showSoundPicker = false
            },
            onDismiss = {
                onStopPreview()
                showSoundPicker = false
            }
        )
    }
}
