package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProgressionCalculator
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.ui.theme.SoloColors
import kotlinx.coroutines.delay

@Composable
fun TrainingRoutinesSection(
    routines: List<TrainingRoutineEntity>,
    logs: List<TrainingLogEntity>,
    onSaveRoutine: (TrainingRoutineEntity) -> Unit,
    onDeleteRoutine: (TrainingRoutineEntity) -> Unit,
    onLogSession: (TrainingRoutineEntity, Int) -> Unit
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    val weekMins = logs.filter { it.epochDay >= today - 6 }.sumOf { it.durationMinutes }
    val weekSessions = logs.count { it.epochDay >= today - 6 }

    var editingRoutine by remember { mutableStateOf<TrainingRoutineEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var activeRestSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeRestSeconds) {
        if (activeRestSeconds > 0) {
            delay(1000L)
            activeRestSeconds -= 1
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("This Week", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text("$weekSessions sessions · ${weekMins}m", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    }
                    Button(
                        onClick = { editingRoutine = null; showEditor = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("create_routine_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Routine")
                    }
                }
            }
        }

        if (activeRestSeconds > 0) {
            item {
                Surface(
                    color = palette.secondary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = palette.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Rest Timer: ${activeRestSeconds}s", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                        TextButton(onClick = { activeRestSeconds = 0 }) { Text("Stop") }
                    }
                }
            }
        }

        if (routines.isEmpty()) {
            item {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.FitnessCenter, contentDescription = null, tint = palette.primary)
                        Text("Build your own training plan", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            "SYSTEM never forces workouts or auto-creates schedules. Add Strength, Mobility, Fitness, or Skill routines and take rest days anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            items(routines, key = { it.id }) { routine ->
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(routine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                Text(
                                    "${routine.category} · ${routine.sets}×${routine.reps} · ${routine.durationMinutes}m · Rest ${routine.restSeconds}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                if (routine.scheduleDays.isNotBlank()) {
                                    Text("Schedule: ${routine.scheduleDays}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                                }
                            }
                            IconButton(onClick = { editingRoutine = routine; showEditor = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteRoutine(routine) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (routine.exercisesText.isNotBlank()) {
                            Text(routine.exercisesText, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onLogSession(routine, routine.durationMinutes) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Log (+${routine.expReward} EXP)")
                            }
                            OutlinedButton(
                                onClick = { activeRestSeconds = routine.restSeconds.coerceIn(15, 300) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Rest ${routine.restSeconds}s")
                            }
                        }
                    }
                }
            }
        }

        if (logs.isNotEmpty()) {
            item {
                Text("Recent Sessions", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            items(logs.take(5), key = { it.id }) { log ->
                Surface(
                    color = palette.surfaceAlt,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(log.routineName, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Text("${log.category} · ${log.durationMinutes}m", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Text("+${log.expEarned} EXP · +${log.goldEarned}G", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                }
            }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            initial = editingRoutine,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveRoutine(it)
                showEditor = false
            }
        )
    }
}

@Composable
private fun RoutineEditorDialog(
    initial: TrainingRoutineEntity?,
    onDismiss: () -> Unit,
    onSave: (TrainingRoutineEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "STRENGTH") }
    var exercises by remember { mutableStateOf(initial?.exercisesText ?: "") }
    var setsText by remember { mutableStateOf((initial?.sets ?: 3).toString()) }
    var repsText by remember { mutableStateOf((initial?.reps ?: 12).toString()) }
    var durText by remember { mutableStateOf((initial?.durationMinutes ?: 20).toString()) }
    var restText by remember { mutableStateOf((initial?.restSeconds ?: 60).toString()) }
    var days by remember { mutableStateOf(initial?.scheduleDays ?: "Mon, Wed, Fri") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SoloColors.surface,
        title = { Text(if (initial == null) "Create Training Routine" else "Edit Routine", color = SoloColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Routine name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("STRENGTH", "MOBILITY", "FITNESS", "SKILL").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.take(3)) })
                    }
                }
                OutlinedTextField(value = exercises, onValueChange = { exercises = it }, label = { Text("Exercises (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = setsText, onValueChange = { setsText = it.filter(Char::isDigit) }, label = { Text("Sets") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = repsText, onValueChange = { repsText = it.filter(Char::isDigit) }, label = { Text("Reps") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = durText, onValueChange = { durText = it.filter(Char::isDigit) }, label = { Text("Mins") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = restText, onValueChange = { restText = it.filter(Char::isDigit) }, label = { Text("Rest (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = days, onValueChange = { days = it }, label = { Text("Schedule days") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = (durText.toIntOrNull() ?: 20).coerceIn(5, 180)
                    val attr = when (category) { "MOBILITY", "FITNESS" -> "VIT"; "SKILL" -> "INT"; else -> "STR" }
                    onSave(
                        (initial ?: TrainingRoutineEntity(name = name.trim())).copy(
                            name = name.trim(),
                            category = category,
                            exercisesText = exercises.trim(),
                            sets = (setsText.toIntOrNull() ?: 3).coerceIn(1, 20),
                            reps = (repsText.toIntOrNull() ?: 12).coerceIn(1, 200),
                            durationMinutes = dur,
                            restSeconds = (restText.toIntOrNull() ?: 60).coerceIn(15, 300),
                            scheduleDays = days.trim(),
                            attributeCode = attr,
                            expReward = (dur * 4).coerceIn(30, 300),
                            goldReward = (dur * 1.5f).toInt().coerceIn(15, 120)
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
