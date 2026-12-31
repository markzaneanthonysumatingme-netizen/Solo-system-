package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DayScheduleHelper
import com.example.data.model.DomainCalculators
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.ui.components.AppProgressBar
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
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.components.rememberReorderableLazyListState
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

private enum class HabitViewMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    HISTORY("History")
}

@Composable
fun HabitsScreen(
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    onToggleHabit: (HabitEntity, Long) -> Unit,
    onIncrementHabit: (HabitEntity, Int) -> Unit,
    onTogglePause: (HabitEntity) -> Unit,
    onSaveHabit: (HabitEntity) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit,
    onReorderHabits: (List<Long>) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    var mode by remember { mutableStateOf(HabitViewMode.DAILY) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState)

    val today = DateTimeUtils.localEpochDay()
    val todayDow = DateTimeUtils.dayOfWeekForEpochDay(today)
    val logPairs = remember(habitLogs) { habitLogs.map { it.habitId to it.epochDay }.toSet() }
    val weeklyPct = remember(habits, habitLogs, today) { DomainCalculators.habitCompletionRate(habits, habitLogs, 7, today) }
    val monthlyPct = remember(habits, habitLogs, today) { DomainCalculators.habitCompletionRate(habits, habitLogs, 30, today) }
    val activeToday = remember(habits, todayDow) { habits.filter { !it.isPaused && DateTimeUtils.isScheduledOnDay(it.repeatDaysCsv, todayDow) } }
    val doneTodayCount = remember(activeToday, logPairs, today) { activeToday.count { logPairs.contains(it.id to today) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("habits_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Habits", style = MaterialTheme.typography.headlineMedium, color = AppColors.textPrimary)
                    Text("$doneTodayCount/${activeToday.size} done today", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                }
            }

        // Mode switcher
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HabitViewMode.entries.forEach { m ->
                MinimalChip(
                    label = m.label,
                    selected = mode == m,
                    onClick = { mode = m },
                    modifier = Modifier.weight(1f),
                    testTag = "habit_tab_${m.name.lowercase()}"
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            userScrollEnabled = !reorderState.isDragging,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 86.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary stats
            item {
                MinimalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("7-Day Rate", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text("$weeklyPct%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AppColors.inkLavender)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("30-Day Rate", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text("$monthlyPct%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMint)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Best Streak", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Text("${habits.maxOfOrNull { it.longestStreak } ?: 0}d", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AppColors.inkPink)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AppProgressBar(progress = weeklyPct / 100f, height = 7.dp)
                }
            }

            if (habits.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Repeat,
                        title = "No habits yet",
                        message = "Build daily or weekly routines and track your consistency cleanly.",
                        actionLabel = "Create Habit",
                        onAction = { showCreate = true }
                    )
                }
            } else when (mode) {
                HabitViewMode.DAILY -> {
                    val habitIds = habits.map { it.id }
                    items(habits, key = { it.id }) { habit ->
                        val isDone = logPairs.contains(habit.id to today)
                        val progressVal = if (habit.lastProgressEpochDay == today) habit.todayProgress else 0
                        ReorderableItemContainer(
                            itemKey = habit.id,
                            orderedKeys = habitIds,
                            state = reorderState,
                            onCommitOrder = onReorderHabits,
                            enabled = habits.size > 1,
                            modifier = Modifier.animateItem()
                        ) { isDragging ->
                            MinimalCard(
                                onClick = if (isDragging || reorderState.isDragging) null else ({ editingHabit = habit })
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (!reorderState.isDragging) onToggleHabit(habit, today) },
                                        enabled = !isDragging && !reorderState.isDragging,
                                        modifier = Modifier.testTag("habit_toggle_${habit.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle habit",
                                            tint = if (isDone) AppColors.success else if (habit.isPaused) AppColors.textMuted.copy(alpha = 0.4f) else AppColors.textMuted,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = habit.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isDone || habit.isPaused) AppColors.textMuted else AppColors.textPrimary,
                                            textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = buildString {
                                            append(DayScheduleHelper.formatReadable(habit.repeatDaysCsv))
                                            if (habit.isPaused) append(" · Paused")
                                            else if (habit.reminderEnabled) append(" · ${DateTimeUtils.formatTime(habit.reminderHour, habit.reminderMinute)}")
                                        }
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                    }
                                    IconButton(
                                        onClick = { if (!reorderState.isDragging) onTogglePause(habit) },
                                        enabled = !isDragging && !reorderState.isDragging
                                    ) {
                                        Icon(
                                            imageVector = if (habit.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = if (habit.isPaused) "Resume" else "Pause",
                                            tint = AppColors.textMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (habit.goalType != "CHECK" && habit.targetValue > 1 && !habit.isPaused) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppProgressBar(
                                            progress = progressVal.toFloat() / habit.targetValue.toFloat(),
                                            modifier = Modifier.weight(1f),
                                            color = if (isDone) AppColors.success else AppColors.primary
                                        )
                                        Text("$progressVal/${habit.targetValue} ${habit.unitLabel}", style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                                        Surface(
                                            onClick = { if (!reorderState.isDragging) onIncrementHabit(habit, 1) },
                                            enabled = !isDragging && !reorderState.isDragging,
                                            shape = RoundedCornerShape(8.dp),
                                            color = AppColors.primarySoft,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                                Text("+1", style = MaterialTheme.typography.labelLarge, color = AppColors.primary)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        PastelBadgePill(
                                            text = "${habit.currentStreak}d streak",
                                            bgColor = if (habit.currentStreak > 0) AppColors.pastelPink else AppColors.secondaryBg,
                                            textColor = if (habit.currentStreak > 0) AppColors.inkPink else AppColors.textMuted
                                        )
                                        PastelBadgePill(
                                            text = "Best ${habit.longestStreak}d",
                                            bgColor = AppColors.pastelLavender,
                                            textColor = AppColors.inkLavender
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = { if (!reorderState.isDragging) editingHabit = habit },
                                            enabled = !isDragging && !reorderState.isDragging
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit habit", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { if (!reorderState.isDragging) deletingHabit = habit },
                                            enabled = !isDragging && !reorderState.isDragging
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete habit", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HabitViewMode.WEEKLY -> {
                    val weekStart = DateTimeUtils.startOfWeekEpochDay(today)
                    val weekDays = (0..6).map { weekStart + it }
                    item {
                        MinimalCard {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.weight(1.4f))
                                weekDays.forEach { d ->
                                    val label = DateTimeUtils.formatDate(d, "EEEEE")
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (d == today) AppColors.primary else AppColors.textMuted,
                                        fontWeight = if (d == today) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(0.5f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            habits.forEach { h ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        h.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1.4f).padding(end = 6.dp)
                                    )
                                    weekDays.forEach { d ->
                                        val done = logPairs.contains(h.id to d)
                                        Box(
                                            modifier = Modifier.weight(0.5f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (done) AppColors.primary else AppColors.trackBg)
                                                    .clickable { onToggleHabit(h, d) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HabitViewMode.HISTORY -> {
                    item {
                        MinimalCard {
                            Text("Last 30 Days", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("Color intensity reflects total habits completed each day.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                            Spacer(Modifier.height(12.dp))
                            val days = (29 downTo 0).map { today - it }
                            val activeCount = habits.count { !it.isPaused }.coerceAtLeast(1)
                            days.chunked(6).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEach { d ->
                                        val doneCount = habitLogs.count { it.epochDay == d }
                                        val ratio = (doneCount.toFloat() / activeCount.toFloat()).coerceIn(0f, 1f)
                                        val cellColor = when {
                                            doneCount == 0 -> AppColors.trackBg
                                            ratio < 0.4f -> AppColors.primary.copy(alpha = 0.30f)
                                            ratio < 0.8f -> AppColors.primary.copy(alpha = 0.62f)
                                            else -> AppColors.primary
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(cellColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                DateTimeUtils.formatDate(d, "d"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (ratio >= 0.8f) AppColors.onPrimary else AppColors.textSecondary
                                            )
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

        LiquidGlassFab(
            onClick = { showCreate = true },
            contentDescription = "New habit",
            testTag = "add_habit_button",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = contentPadding.calculateBottomPadding())
        )
    }

    if (showCreate || editingHabit != null) {
        HabitEditorDialog(
            initial = editingHabit,
            onSave = {
                onSaveHabit(it)
                showCreate = false
                editingHabit = null
            },
            onDismiss = {
                showCreate = false
                editingHabit = null
            }
        )
    }

    deletingHabit?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Habit",
            message = "Delete \"${target.name}\" and its completion history?",
            onConfirm = { onDeleteHabit(target); deletingHabit = null },
            onDismiss = { deletingHabit = null }
        )
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitEntity?,
    onSave: (HabitEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var habitType by remember { mutableStateOf(initial?.habitType ?: "BUILD") }
    var goalType by remember { mutableStateOf(initial?.goalType ?: "CHECK") }
    var targetText by remember { mutableStateOf((initial?.targetValue ?: 1).toString()) }
    var unitLabel by remember { mutableStateOf(initial?.unitLabel ?: "times") }
    var repeatDays by remember { mutableStateOf(DayScheduleHelper.parseDays(initial?.repeatDaysCsv ?: "1,2,3,4,5,6,7")) }
    var reminderEnabled by remember { mutableStateOf(initial?.reminderEnabled ?: false) }
    var reminderHour by remember { mutableIntStateOf(initial?.reminderHour ?: 8) }
    var reminderMinute by remember { mutableIntStateOf(initial?.reminderMinute ?: 0) }
    var showReminderClockPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Habit" else "Edit Habit", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Habit name") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth().testTag("habit_name_input"))
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MinimalChip("Build", habitType == "BUILD", { habitType = "BUILD" }, Modifier.weight(1f))
                    MinimalChip("Quit", habitType == "QUIT", { habitType = "QUIT" }, Modifier.weight(1f))
                }

                Text("Goal Type", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MinimalChip("Check", goalType == "CHECK", { goalType = "CHECK" }, Modifier.weight(1f))
                    MinimalChip("Count", goalType == "COUNT", { goalType = "COUNT" }, Modifier.weight(1f))
                    MinimalChip("Timer", goalType == "TIMER", { goalType = "TIMER"; if (unitLabel == "times") unitLabel = "min" }, Modifier.weight(1f))
                }
                if (goalType != "CHECK") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { targetText = it.filter(Char::isDigit) },
                            label = { Text("Target") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitLabel,
                            onValueChange = { unitLabel = it },
                            label = { Text("Unit") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Schedule Days", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayScheduleHelper.shortLetters.forEach { (dow, letter) ->
                        val selected = repeatDays.contains(dow)
                        Surface(
                            onClick = {
                                repeatDays = if (selected && repeatDays.size > 1) repeatDays - dow else repeatDays + dow
                            },
                            shape = CircleShape,
                            color = if (selected) AppColors.buttonColor else AppColors.secondaryBg,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(letter, style = MaterialTheme.typography.labelLarge, color = if (selected) AppColors.onButton else AppColors.textSecondary)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Reminder", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
                if (reminderEnabled) {
                    TimeSelectorField(
                        label = "Reminder time",
                        hour = reminderHour,
                        minute = reminderMinute,
                        onClick = { showReminderClockPicker = true },
                        testTag = "habit_reminder_time_selector"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val target = if (goalType == "CHECK") 1 else (targetText.toIntOrNull() ?: 1).coerceAtLeast(1)
                            onSave(
                                (initial ?: HabitEntity(name = name)).copy(
                                    name = name.trim(),
                                    description = description.trim(),
                                    category = category.trim().ifBlank { "General" },
                                    habitType = habitType,
                                    goalType = goalType,
                                    targetValue = target,
                                    unitLabel = unitLabel.trim().ifBlank { "times" },
                                    repeatDaysCsv = DayScheduleHelper.toCsv(repeatDays),
                                    schedule = if (repeatDays.size == 7) "DAILY" else "WEEKLY",
                                    reminderEnabled = reminderEnabled,
                                    reminderHour = reminderHour,
                                    reminderMinute = reminderMinute
                                )
                            )
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("habit_save_button")
                    ) { Text("Save") }
                }
            }
        }
    }

    if (showReminderClockPicker) {
        CircularClockTimePickerDialog(
            title = "Habit Reminder",
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onConfirm = { h, m ->
                reminderHour = h
                reminderMinute = m
                showReminderClockPicker = false
            },
            onDismiss = { showReminderClockPicker = false }
        )
    }
}
