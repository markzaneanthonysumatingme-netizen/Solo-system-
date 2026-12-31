package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DomainCalculators
import com.example.data.model.TaskEntity
import com.example.data.repository.ListOrderStore
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.LiquidGlassFab
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.PastelBadgePill
import com.example.ui.components.ReorderableItemContainer
import com.example.ui.components.TimeSelectorField
import com.example.ui.components.bentoOutlinedFieldColors
import com.example.ui.components.rememberReorderableLazyListState
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

private enum class TaskFilter(val label: String) {
    TODAY("Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    COMPLETED("Completed"),
    ALL("All")
}

@Composable
fun TasksScreen(
    tasks: List<TaskEntity>,
    savedTaskOrder: List<Long> = emptyList(),
    onToggleTask: (TaskEntity) -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    onArchiveTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onReorderTasks: (List<Long>) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    var filter by remember { mutableStateOf(TaskFilter.TODAY) }
    var quickTitle by remember { mutableStateOf("") }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingTask by remember { mutableStateOf<TaskEntity?>(null) }
    val today = DateTimeUtils.localEpochDay()
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState)

    val filtered = remember(tasks, savedTaskOrder, filter, today) {
        when (filter) {
            TaskFilter.TODAY -> tasks.filter { DomainCalculators.isTaskToday(it, today) }
            TaskFilter.UPCOMING -> ListOrderStore.applyOrder(
                tasks.filter { DomainCalculators.isTaskUpcoming(it, today) }.sortedBy { it.dueEpochDay },
                savedTaskOrder
            ) { it.id }
            TaskFilter.OVERDUE -> ListOrderStore.applyOrder(
                tasks.filter { DomainCalculators.isTaskOverdue(it, today) }.sortedBy { it.dueEpochDay },
                savedTaskOrder
            ) { it.id }
            TaskFilter.COMPLETED -> ListOrderStore.applyOrder(
                tasks.filter { it.isCompleted && !it.isArchived }.sortedByDescending { it.completedAt ?: 0L },
                savedTaskOrder
            ) { it.id }
            TaskFilter.ALL -> tasks.filter { !it.isArchived }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Tasks", style = MaterialTheme.typography.headlineMedium, color = AppColors.textPrimary)
                    val openCount = tasks.count { !it.isCompleted && !it.isArchived }
                    Text("$openCount open", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                }
            }

        // Quick Add Row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = quickTitle,
                onValueChange = { quickTitle = it },
                placeholder = { Text("Quick add task for today…") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = bentoOutlinedFieldColors(),
                modifier = Modifier.weight(1f).testTag("quick_add_task_input")
            )
            Button(
                onClick = {
                    if (quickTitle.isNotBlank()) {
                        onSaveTask(TaskEntity(title = quickTitle.trim(), dueEpochDay = today))
                        quickTitle = ""
                    }
                },
                enabled = quickTitle.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                modifier = Modifier.height(52.dp).testTag("quick_add_task_submit")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add task")
            }
        }
        Spacer(Modifier.height(12.dp))

        // Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TaskFilter.entries.forEach { f ->
                MinimalChip(
                    label = f.label,
                    selected = filter == f,
                    onClick = { filter = f },
                    testTag = "task_filter_${f.name.lowercase()}"
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            userScrollEnabled = !reorderState.isDragging,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 86.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.TaskAlt,
                        title = "No ${filter.label.lowercase()} tasks",
                        message = "Use quick add above or create a detailed task with a deadline and reminder."
                    )
                }
            } else {
                val visibleTaskIds = filtered.map { it.id }
                items(filtered, key = { it.id }) { task ->
                    val isOverdue = DomainCalculators.isTaskOverdue(task, today)
                    ReorderableItemContainer(
                        itemKey = task.id,
                        orderedKeys = visibleTaskIds,
                        state = reorderState,
                        onCommitOrder = onReorderTasks,
                        enabled = filtered.size > 1,
                        modifier = Modifier.animateItem()
                    ) { isDragging ->
                        MinimalCard(
                            onClick = if (isDragging || reorderState.isDragging) null else ({ editingTask = task }),
                            padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (!reorderState.isDragging) onToggleTask(task) },
                                    enabled = !isDragging && !reorderState.isDragging,
                                    modifier = Modifier.testTag("task_toggle_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (task.isCompleted) "Completed" else "Complete task",
                                        tint = if (task.isCompleted) AppColors.success else if (isOverdue) AppColors.danger else AppColors.textMuted,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (task.isCompleted) AppColors.textMuted else AppColors.textPrimary,
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildString {
                                        append(task.category)
                                        if (task.dueEpochDay > 0L) append(" · ${DateTimeUtils.formatRelativeDay(task.dueEpochDay, today)}")
                                        if (task.reminderEnabled) append(" · ${DateTimeUtils.formatTime(task.reminderHour, task.reminderMinute)}")
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val pBg = when (task.priority) {
                                            "HIGH" -> AppColors.pastelPink
                                            "LOW" -> AppColors.pastelMint
                                            else -> AppColors.pastelLavender
                                        }
                                        val pInk = when (task.priority) {
                                            "HIGH" -> AppColors.inkPink
                                            "LOW" -> AppColors.inkMint
                                            else -> AppColors.inkLavender
                                        }
                                        PastelBadgePill(
                                            text = task.priority.lowercase().replaceFirstChar { it.uppercase() },
                                            bgColor = pBg,
                                            textColor = pInk
                                        )
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isOverdue) AppColors.danger else AppColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { if (!reorderState.isDragging) onArchiveTask(task) },
                                    enabled = !isDragging && !reorderState.isDragging
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = "Archive task", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { if (!reorderState.isDragging) deletingTask = task },
                                    enabled = !isDragging && !reorderState.isDragging
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (task.description.isNotBlank()) {
                                Text(
                                    task.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 48.dp, end = 8.dp, bottom = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        LiquidGlassFab(
            onClick = { showCreate = true },
            contentDescription = "New task",
            testTag = "add_task_button",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = contentPadding.calculateBottomPadding())
        )
    }

    if (showCreate || editingTask != null) {
        TaskEditorDialog(
            initial = editingTask,
            today = today,
            onSave = {
                onSaveTask(it)
                showCreate = false
                editingTask = null
            },
            onDismiss = {
                showCreate = false
                editingTask = null
            }
        )
    }

    deletingTask?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Task",
            message = "Delete \"${target.title}\"?",
            onConfirm = { onDeleteTask(target); deletingTask = null },
            onDismiss = { deletingTask = null }
        )
    }
}

@Composable
private fun TaskEditorDialog(
    initial: TaskEntity?,
    today: Long,
    onSave: (TaskEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Personal") }
    var priority by remember { mutableStateOf(initial?.priority ?: "NORMAL") }
    var dueDay by remember { mutableLongStateOf(initial?.dueEpochDay?.takeIf { it > 0L } ?: today) }
    var hasDue by remember { mutableStateOf(initial == null || initial.dueEpochDay > 0L) }
    var reminderEnabled by remember { mutableStateOf(initial?.reminderEnabled ?: false) }
    var reminderHour by remember { mutableIntStateOf(initial?.reminderHour ?: 9) }
    var reminderMinute by remember { mutableIntStateOf(initial?.reminderMinute ?: 0) }
    var isRepeating by remember { mutableStateOf(initial?.isRepeating ?: false) }
    var showClockPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Task" else "Edit Task", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = bentoOutlinedFieldColors(), modifier = Modifier.fillMaxWidth().testTag("task_title_input"))
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes (optional)") }, shape = RoundedCornerShape(16.dp), colors = bentoOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = bentoOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Text("Priority", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("LOW" to "Low", "NORMAL" to "Normal", "HIGH" to "High").forEach { (k, label) ->
                        MinimalChip(label, priority == k, { priority = k }, Modifier.weight(1f))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Set Due Date", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = hasDue, onCheckedChange = { hasDue = it })
                }
                if (hasDue) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { dueDay -= 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−1d") }
                        Text(DateTimeUtils.formatDate(dueDay), style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { dueDay += 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+1d") }
                        OutlinedButton(onClick = { dueDay = today }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Today") }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Repeat Daily", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = isRepeating, onCheckedChange = { isRepeating = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Reminder Notification", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (reminderEnabled) {
                    TimeSelectorField(
                        label = "Reminder Time",
                        hour = reminderHour,
                        minute = reminderMinute,
                        onClick = { showClockPicker = true },
                        testTag = "task_reminder_time_selector"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                (initial ?: TaskEntity(title = title)).copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    category = category.trim().ifBlank { "Personal" },
                                    priority = priority,
                                    dueEpochDay = if (hasDue) dueDay else 0L,
                                    reminderEnabled = reminderEnabled,
                                    reminderHour = reminderHour,
                                    reminderMinute = reminderMinute,
                                    isRepeating = isRepeating
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("task_save_button")
                    ) { Text("Save") }
                }
            }
        }
    }

    if (showClockPicker) {
        CircularClockTimePickerDialog(
            title = "Task Reminder Time",
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onConfirm = { h, m -> reminderHour = h; reminderMinute = m; showClockPicker = false },
            onDismiss = { showClockPicker = false }
        )
    }
}
