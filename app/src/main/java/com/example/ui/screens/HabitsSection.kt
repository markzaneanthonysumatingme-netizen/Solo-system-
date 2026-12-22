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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttributeType
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.ProgressionCalculator
import com.example.ui.theme.SoloColors

@Composable
fun HabitsSection(
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    openCreateDialog: Boolean = false,
    onCreateDialogConsumed: () -> Unit = {},
    onSaveHabit: (HabitEntity) -> Unit,
    onCompleteHabit: (HabitEntity) -> Unit,
    onTogglePause: (HabitEntity) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    if (openCreateDialog && !showDialog) {
        editingHabit = null
        showDialog = true
        onCreateDialogConsumed()
    }

    val logsByHabit = remember(habitLogs) {
        habitLogs.groupBy { it.habitId }.mapValues { (_, list) -> list.map { it.epochDay }.toSet() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Personal Habits", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Create your own daily or weekly habits", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Button(
                    onClick = { editingHabit = null; showDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("create_habit_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (habits.isEmpty()) {
            item {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No habits yet", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            "SYSTEM never adds personal habits automatically. Tap New to build your own routine and track streaks, weekly consistency, and EXP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            items(habits, key = { it.id }) { habit ->
                val doneDays = logsByHabit[habit.id].orEmpty()
                val doneToday = doneDays.contains(today)
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, if (doneToday) palette.success.copy(alpha = 0.4f) else palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (!doneToday && !habit.isPaused) onCompleteHabit(habit) },
                                enabled = !doneToday && !habit.isPaused,
                                modifier = Modifier.testTag("complete_habit_${habit.id}")
                            ) {
                                Icon(
                                    imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (doneToday) "Completed" else "Complete habit",
                                    tint = if (doneToday) palette.success else if (habit.isPaused) palette.textMuted else palette.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.name + if (habit.isPaused) " (Paused)" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (habit.isPaused) palette.textMuted else palette.textPrimary
                                )
                                Text(
                                    text = "${habit.schedule} · ${habit.attributeCode} · +${habit.expReward} EXP · +${habit.goldReward}G",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Text(
                                text = "${habit.currentStreak}d",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Last 7 days dots + actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                for (offset in 6 downTo 0) {
                                    val day = today - offset
                                    val hit = doneDays.contains(day)
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (hit) palette.primary else palette.borderSubtle)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Best ${habit.longestStreak}d · Total ${habit.totalCompletions}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            Row {
                                IconButton(onClick = { onTogglePause(habit) }) {
                                    Icon(
                                        imageVector = if (habit.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = if (habit.isPaused) "Resume" else "Pause",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { editingHabit = habit; showDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteHabit(habit) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        HabitEditorDialog(
            initial = editingHabit,
            onDismiss = { showDialog = false },
            onSave = {
                onSaveHabit(it)
                showDialog = false
            }
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (HabitEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var schedule by remember { mutableStateOf(initial?.schedule ?: "DAILY") }
    var attr by remember { mutableStateOf(initial?.attributeCode ?: "DISC") }
    var difficulty by remember { mutableStateOf(initial?.difficulty ?: "NORMAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SoloColors.surface,
        title = { Text(if (initial == null) "Create Habit" else "Edit Habit", color = SoloColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("habit_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DAILY", "WEEKLY", "CUSTOM").forEach { s ->
                        FilterChip(selected = schedule == s, onClick = { schedule = s }, label = { Text(s.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("EASY", "NORMAL", "HARD").forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AttributeType.entries.take(3).forEach { a ->
                        FilterChip(selected = attr == a.code, onClick = { attr = a.code }, label = { Text(a.code) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AttributeType.entries.drop(3).forEach { a ->
                        FilterChip(selected = attr == a.code, onClick = { attr = a.code }, label = { Text(a.code) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val exp = when (difficulty) { "EASY" -> 30; "HARD" -> 70; else -> 45 }
                    val gold = when (difficulty) { "EASY" -> 10; "HARD" -> 25; else -> 15 }
                    onSave(
                        (initial ?: HabitEntity(name = name.trim())).copy(
                            name = name.trim(),
                            description = description.trim(),
                            schedule = schedule,
                            difficulty = difficulty,
                            attributeCode = attr,
                            expReward = exp,
                            goldReward = gold
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_habit_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
