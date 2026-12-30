package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DayScheduleHelper
import com.example.data.model.DomainCalculators
import com.example.data.model.SleepRecordEntity
import com.example.data.model.SleepScheduleEntity
import com.example.ui.components.AppProgressBar
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.TimeRangeSelectorRow
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils
import com.example.util.SleepDndHelper
import kotlinx.coroutines.delay

@Composable
fun SleepScreen(
    schedules: List<SleepScheduleEntity>,
    records: List<SleepRecordEntity>,
    activeSleep: SleepRecordEntity?,
    onSaveSchedule: (SleepScheduleEntity) -> Unit,
    onToggleSchedule: (SleepScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (SleepScheduleEntity) -> Unit,
    onStartSleepMode: (SleepScheduleEntity?) -> Unit,
    onCompleteSleepMode: () -> Unit,
    onCancelSleepMode: () -> Unit,
    onSaveManualLog: (Long, Long, Long, Int, String, Long) -> Unit,
    onDeleteRecord: (SleepRecordEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<SleepScheduleEntity?>(null) }
    var deletingSchedule by remember { mutableStateOf<SleepScheduleEntity?>(null) }
    var showManualLog by remember { mutableStateOf(false) }
    var deletingRecord by remember { mutableStateOf<SleepRecordEntity?>(null) }

    val primarySchedule = schedules.firstOrNull { it.isEnabled } ?: schedules.firstOrNull()
    val (bedPct, wakePct) = remember(records, primarySchedule) {
        DomainCalculators.computeWeeklySleepConsistencyPct(records, primarySchedule)
    }
    val sleepStreak = remember(records) { DomainCalculators.computeSleepStreak(records) }
    val completedRecords = remember(records) { records.filter { it.status == "COMPLETED" && it.estimatedDurationMinutes > 0 } }
    val avgDuration = remember(completedRecords) {
        if (completedRecords.isEmpty()) 0 else completedRecords.take(7).map { it.estimatedDurationMinutes }.average().toInt()
    }
    val hasDnd = remember(context) { SleepDndHelper.hasDndPermission(context) }

    val statusText = when {
        activeSleep != null -> "Sleep Mode Active"
        completedRecords.any { it.epochDay == DateTimeUtils.localEpochDay() } -> "Sleep Completed"
        primarySchedule != null && DateTimeUtils.isWithinScheduleWindow(System.currentTimeMillis(), primarySchedule.bedtimeHour, primarySchedule.bedtimeMinute, primarySchedule.advanceReminderMinutes) -> "Bedtime Approaching"
        else -> "Awake"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sleep_screen")
    ) {
        MinimalTopBar(
            title = "Sleep Tracking",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { editingSchedule = null; showScheduleDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Schedule")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MinimalCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Status", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text(statusText, style = MaterialTheme.typography.headlineSmall, color = AppColors.textPrimary)
                            Text("Estimated from manual logs & Sleep Mode — no automatic sensor detection.", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                        Icon(
                            if (activeSleep != null) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = AppColors.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (activeSleep != null) onCompleteSleepMode() else onStartSleepMode(primarySchedule) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (activeSleep != null) "End & Log Sleep" else "Start Sleep Mode")
                        }
                        OutlinedButton(
                            onClick = { showManualLog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Log Manual") }
                    }
                }
            }

            if (!hasDnd) {
                item {
                    MinimalCard(onClick = { SleepDndHelper.openDndSettings(context) }) {
                        Text("Optional: Enable Do Not Disturb Access", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                        Text("Allows Sleep Mode to silence interruptions automatically and restore afterward.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    }
                }
            }

            // Consistency Summary
            item {
                MinimalCard {
                    Text("Weekly Summary", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Avg Duration", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text(DomainCalculators.formatDurationMinutes(avgDuration), style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Goal Streak", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text("${sleepStreak}d", style = MaterialTheme.typography.titleLarge, color = AppColors.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Bed / Wake", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text("$bedPct% / $wakePct%", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AppProgressBar(progress = (bedPct + wakePct) / 200f)
                }
            }

            // Schedules
            item { Text("Schedules", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary) }
            if (schedules.isEmpty()) {
                item {
                    EmptyState(Icons.Rounded.Bedtime, "No sleep schedule", "Add a bedtime and wake-up alarm schedule.")
                }
            } else {
                items(schedules, key = { "sch_${it.id}" }) { sch ->
                    MinimalCard(onClick = { editingSchedule = sch; showScheduleDialog = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sch.label, style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Text(
                                    "${DateTimeUtils.formatTime(sch.bedtimeHour, sch.bedtimeMinute)} → ${DateTimeUtils.formatTime(sch.wakeHour, sch.wakeMinute)} · ${DayScheduleHelper.formatReadable(sch.repeatDaysCsv)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                            }
                            Switch(checked = sch.isEnabled, onCheckedChange = { onToggleSchedule(sch, it) })
                            IconButton(onClick = { deletingSchedule = sch }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // History
            if (completedRecords.isNotEmpty()) {
                item { Text("History", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary) }
                items(completedRecords.take(20), key = { "rec_${it.id}" }) { rec ->
                    MinimalCard(padding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(DateTimeUtils.formatDate(rec.epochDay, "EEE, MMM d"), style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                Text(
                                    "${DomainCalculators.formatDurationMinutes(rec.estimatedDurationMinutes)} · ${if (rec.isManualEdit) "Manual log" else "Sleep Mode estimate"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                                if (rec.notes.isNotBlank()) Text(rec.notes, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            }
                            IconButton(onClick = { deletingRecord = rec }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete record", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScheduleDialog) {
        SleepScheduleEditorDialog(
            initial = editingSchedule,
            onSave = { onSaveSchedule(it); showScheduleDialog = false },
            onDismiss = { showScheduleDialog = false }
        )
    }

    if (showManualLog) {
        ManualSleepLogDialog(
            defaultGoalMins = primarySchedule?.sleepGoalMinutes ?: 480,
            onSave = { day, start, end, goal, notes ->
                onSaveManualLog(day, start, end, goal, notes, 0L)
                showManualLog = false
            },
            onDismiss = { showManualLog = false }
        )
    }

    deletingSchedule?.let { s ->
        ConfirmDeleteDialog("Delete Schedule", "Delete \"${s.label}\"?", onConfirm = { onDeleteSchedule(s); deletingSchedule = null }, onDismiss = { deletingSchedule = null })
    }
    deletingRecord?.let { r ->
        ConfirmDeleteDialog("Delete Sleep Record", "Remove this sleep record?", onConfirm = { onDeleteRecord(r); deletingRecord = null }, onDismiss = { deletingRecord = null })
    }
}

@Composable
private fun SleepScheduleEditorDialog(
    initial: SleepScheduleEntity?,
    onSave: (SleepScheduleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf(initial?.label ?: "Night Sleep Schedule") }
    var bedH by remember { mutableIntStateOf(initial?.bedtimeHour ?: 22) }
    var bedM by remember { mutableIntStateOf(initial?.bedtimeMinute ?: 0) }
    var wakeH by remember { mutableIntStateOf(initial?.wakeHour ?: 6) }
    var wakeM by remember { mutableIntStateOf(initial?.wakeMinute ?: 0) }
    var autoDnd by remember { mutableStateOf(initial?.autoDndInSleepMode ?: true) }
    var advance by remember { mutableIntStateOf(initial?.advanceReminderMinutes ?: 30) }
    var activePicker by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (initial == null) "New Sleep Schedule" else "Edit Schedule", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                TimeRangeSelectorRow(
                    startLabel = "Bedtime",
                    startHour = bedH,
                    startMinute = bedM,
                    onPickStart = { activePicker = "BED" },
                    endLabel = "Wake-up",
                    endHour = wakeH,
                    endMinute = wakeM,
                    onPickEnd = { activePicker = "WAKE" },
                    startTestTag = "sleep_bedtime_selector",
                    endTestTag = "sleep_wake_selector"
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto DND in Sleep Mode", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                    Switch(checked = autoDnd, onCheckedChange = { autoDnd = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Button(
                        onClick = {
                            onSave(
                                (initial ?: SleepScheduleEntity()).copy(
                                    label = label.trim().ifBlank { "Night Sleep Schedule" },
                                    bedtimeHour = bedH, bedtimeMinute = bedM,
                                    wakeHour = wakeH, wakeMinute = wakeM,
                                    advanceReminderMinutes = advance,
                                    autoDndInSleepMode = autoDnd,
                                    sleepGoalMinutes = DomainCalculators.calculateSleepWindowMinutes(bedH, bedM, wakeH, wakeM)
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }

    when (activePicker) {
        "BED" -> CircularClockTimePickerDialog(
            title = "Bedtime",
            initialHour = bedH,
            initialMinute = bedM,
            onConfirm = { h, m -> bedH = h; bedM = m; activePicker = null },
            onDismiss = { activePicker = null }
        )
        "WAKE" -> CircularClockTimePickerDialog(
            title = "Wake-up Time",
            initialHour = wakeH,
            initialMinute = wakeM,
            onConfirm = { h, m -> wakeH = h; wakeM = m; activePicker = null },
            onDismiss = { activePicker = null }
        )
    }
}

@Composable
private fun ManualSleepLogDialog(
    defaultGoalMins: Int,
    onSave: (Long, Long, Long, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val today = DateTimeUtils.localEpochDay()
    var durationHours by remember { mutableIntStateOf(7) }
    var durationMins by remember { mutableIntStateOf(30) }
    var notes by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Log Sleep Manually", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text("Saved as a manual/estimated entry for today.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { durationHours = (durationHours - 1).coerceAtLeast(1) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−1h") }
                    Text("${durationHours}h ${durationMins}m", style = MaterialTheme.typography.headlineSmall, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { durationHours = (durationHours + 1).coerceAtMost(14) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+1h") }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Button(
                        onClick = {
                            val endMs = System.currentTimeMillis()
                            val startMs = endMs - ((durationHours * 60 + durationMins) * 60_000L)
                            onSave(today, startMs, endMs, defaultGoalMins, notes.trim())
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun SleepModeOverlay(
    activeRecord: SleepRecordEntity,
    onWakeUp: () -> Unit,
    onExitWithoutLogging: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { nowMs = System.currentTimeMillis(); delay(15_000L) }
    }
    val elapsedMins = ((nowMs - activeRecord.sleepModeActivatedAt) / 60_000L).toInt().coerceAtLeast(0)

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF04060A)).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Color(0xFF5EEAD4).copy(alpha = 0.85f), modifier = Modifier.size(44.dp))
            Text("Sleep Mode", style = MaterialTheme.typography.headlineMedium, color = Color(0xFFE6EDF3))
            Text(
                DateTimeUtils.formatTimeFromMs(nowMs),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Light,
                color = Color(0xFFF4F7FA)
            )
            Text(
                "Elapsed ${DomainCalculators.formatDurationMinutes(elapsedMins)} · estimated",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF8A95A5)
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onWakeUp,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE6EDF3), contentColor = Color(0xFF06090F)),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Wake Up & Log Sleep", fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = onExitWithoutLogging, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Exit without logging", color = Color(0xFF8A95A5))
            }
        }
    }
}
