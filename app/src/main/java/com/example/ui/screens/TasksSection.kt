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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttributeType
import com.example.data.model.ProgressionCalculator
import com.example.data.model.TaskEntity
import com.example.ui.theme.SoloColors

@Composable
fun TasksSection(
    tasks: List<TaskEntity>,
    openCreateDialog: Boolean = false,
    onCreateDialogConsumed: () -> Unit = {},
    onSaveTask: (TaskEntity) -> Unit,
    onCompleteTask: (TaskEntity) -> Unit,
    onArchiveTask: (TaskEntity, Boolean) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val palette = SoloColors
    var filter by remember { mutableStateOf("ACTIVE") } // ACTIVE, DONE, ARCHIVED
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    if (openCreateDialog && !showDialog) {
        editingTask = null
        showDialog = true
        onCreateDialogConsumed()
    }

    val visible = remember(tasks, filter) {
        when (filter) {
            "DONE" -> tasks.filter { it.isCompleted && !it.isArchived }
            "ARCHIVED" -> tasks.filter { it.isArchived }
            else -> tasks.filter { !it.isCompleted && !it.isArchived }
        }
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
                    Text("Personal Tasks", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("One-time & repeating to-dos", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                Button(
                    onClick = { editingTask = null; showDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("create_task_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ACTIVE" to "Active", "DONE" to "Done", "ARCHIVED" to "Archived").forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (filter == "ACTIVE") "No active tasks. Add your own tasks using New." else "No tasks in this view.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(visible, key = { it.id }) { task ->
                val priorityColor = when (task.priority) {
                    "HIGH" -> palette.danger
                    "LOW" -> palette.textSecondary
                    else -> palette.primary
                }
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (!task.isCompleted) onCompleteTask(task) },
                            enabled = !task.isCompleted
                        ) {
                            Icon(
                                imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Complete task",
                                tint = if (task.isCompleted) palette.success else priorityColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                                if (task.isRepeating) {
                                    Icon(Icons.Rounded.Repeat, contentDescription = "Repeating", tint = palette.secondary, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                "${task.priority} · ${task.category} · +${task.expReward} EXP · +${task.goldReward}G",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        IconButton(onClick = { onArchiveTask(task, !task.isArchived) }) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Archive", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { editingTask = task; showDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteTask(task) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        TaskEditorDialog(
            initial = editingTask,
            onDismiss = { showDialog = false },
            onSave = {
                onSaveTask(it)
                showDialog = false
            }
        )
    }
}

@Composable
private fun TaskEditorDialog(
    initial: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Personal") }
    var priority by remember { mutableStateOf(initial?.priority ?: "NORMAL") }
    var isRepeating by remember { mutableStateOf(initial?.isRepeating ?: false) }
    var attr by remember { mutableStateOf(initial?.attributeCode ?: "DISC") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SoloColors.surface,
        title = { Text(if (initial == null) "Create Task" else "Edit Task", color = SoloColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LOW", "NORMAL", "HIGH").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRepeating, onCheckedChange = { isRepeating = it })
                    Text("Repeating daily task", color = SoloColors.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AttributeType.entries.take(3).forEach { a ->
                        FilterChip(selected = attr == a.code, onClick = { attr = a.code }, label = { Text(a.code) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val exp = when (priority) { "HIGH" -> 60; "LOW" -> 25; else -> 40 }
                    val gold = when (priority) { "HIGH" -> 25; "LOW" -> 10; else -> 15 }
                    onSave(
                        (initial ?: TaskEntity(title = title.trim(), dueEpochDay = ProgressionCalculator.localEpochDay())).copy(
                            title = title.trim(),
                            description = description.trim(),
                            category = category.ifBlank { "Personal" },
                            priority = priority,
                            isRepeating = isRepeating,
                            attributeCode = attr,
                            expReward = exp,
                            goldReward = gold
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
