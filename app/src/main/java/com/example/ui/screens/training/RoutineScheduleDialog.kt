package com.example.ui.screens.training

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DayScheduleHelper
import com.example.data.model.TrainingRoutineEntity
import com.example.data.model.WorkoutScheduleItem
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

/**
 * Routine Scheduling dialog featuring routine picker, weekday selectors, start/optional end dates,
 * and the Android-style Circular Clock Time Picker (hours, minutes, AM/PM).
 */
@Composable
fun RoutineScheduleDialog(
    routines: List<TrainingRoutineEntity>,
    schedules: List<WorkoutScheduleItem>,
    initialRoutine: TrainingRoutineEntity? = null,
    onSaveSchedule: (WorkoutScheduleItem) -> Unit,
    onDeleteSchedule: (WorkoutScheduleItem) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { DateTimeUtils.localEpochDay() }
    var selectedRoutineId by remember {
        mutableLongStateOf(initialRoutine?.id ?: routines.firstOrNull()?.id ?: 0L)
    }
    var selectedDays by remember { mutableStateOf(setOf(2, 4, 6)) } // Mon, Wed, Fri
    var startDay by remember { mutableLongStateOf(today) }
    var hasEndDate by remember { mutableStateOf(false) }
    var endDay by remember { mutableLongStateOf(today + 30L) }
    var reminderEnabled by remember { mutableStateOf(true) }
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(30) }
    var showClockPicker by remember { mutableStateOf(false) }

    val selectedRoutine = routines.firstOrNull { it.id == selectedRoutineId }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Schedule Routine", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)

                if (routines.isEmpty()) {
                    Text("Create a workout routine first, then schedule reminders for it here.", style = MaterialTheme.typography.bodyMedium, color = AppColors.textSecondary)
                } else {
                    Text("Routine", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        routines.forEach { r ->
                            MinimalChip(r.name, selectedRoutineId == r.id, { selectedRoutineId = r.id })
                        }
                    }

                    Text("Days of Week", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DayScheduleHelper.shortLetters.forEach { (dow, letter) ->
                            val sel = selectedDays.contains(dow)
                            MinimalChip(
                                label = letter,
                                selected = sel,
                                onClick = {
                                    selectedDays = if (sel && selectedDays.size > 1) selectedDays - dow else selectedDays + dow
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Start & Optional End Dates
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Start: ${DateTimeUtils.formatDate(startDay)}", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { startDay -= 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−") }
                        OutlinedButton(onClick = { startDay += 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+") }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Optional End Date", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                        Switch(checked = hasEndDate, onCheckedChange = { hasEndDate = it })
                    }
                    if (hasEndDate) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("End: ${DateTimeUtils.formatDate(endDay)}", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { endDay = (endDay - 7).coerceAtLeast(startDay) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−7d") }
                            OutlinedButton(onClick = { endDay += 7 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+7d") }
                        }
                    }

                    // Reminder time using the circular Android-style clock picker!
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Enable Reminder", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                        Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    }
                    if (reminderEnabled) {
                        OutlinedButton(
                            onClick = { showClockPicker = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reminder Time · ${DayScheduleHelper.formatTime(hour, minute)}")
                        }
                    }

                    Button(
                        onClick = {
                            if (selectedRoutine != null) {
                                onSaveSchedule(
                                    WorkoutScheduleItem(
                                        routineId = selectedRoutine.id,
                                        routineName = selectedRoutine.name,
                                        category = selectedRoutine.category,
                                        weekdaysCsv = DayScheduleHelper.toCsv(selectedDays),
                                        startEpochDay = startDay,
                                        endEpochDay = if (hasEndDate) endDay else 0L,
                                        reminderEnabled = reminderEnabled,
                                        reminderHour = hour,
                                        reminderMinute = minute,
                                        isActive = true
                                    )
                                )
                            }
                        },
                        enabled = selectedRoutine != null && selectedDays.isNotEmpty(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Schedule") }
                }

                // Existing Schedules
                if (schedules.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Active Schedules", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                    schedules.forEach { s ->
                        GlassSurfaceCard(padding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.routineName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                                    Text(
                                        "${DayScheduleHelper.formatReadable(s.weekdaysCsv)}${if (s.reminderEnabled) " · ${DayScheduleHelper.formatTime(s.reminderHour, s.reminderMinute)}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppColors.textSecondary
                                    )
                                }
                                IconButton(onClick = { onDeleteSchedule(s) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close", color = AppColors.primary)
                    }
                }
            }
        }
    }

    if (showClockPicker) {
        CircularClockTimePickerDialog(
            title = "Workout Reminder",
            initialHour = hour,
            initialMinute = minute,
            onConfirm = { h, m ->
                hour = h
                minute = m
                showClockPicker = false
            },
            onDismiss = { showClockPicker = false }
        )
    }
}
