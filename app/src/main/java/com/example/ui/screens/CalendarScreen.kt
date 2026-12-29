package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.HabitEntity
import com.example.data.model.PlannerEventEntity
import com.example.data.model.TaskEntity
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.TimeRangeSelectorRow
import com.example.ui.components.glassOutlinedFieldColors
import com.example.data.repository.SoundInteractionType
import com.example.ui.theme.AppColors
import com.example.ui.viewmodel.SecondaryScreen
import com.example.util.DateTimeUtils
import com.example.util.SoundManager

private enum class CalendarMode(val label: String) {
    MONTH("Month"),
    WEEK("Week"),
    DAY("Day")
}

@Composable
fun CalendarScreen(
    events: List<PlannerEventEntity>,
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>,
    onSaveEvent: (PlannerEventEntity) -> Unit,
    onToggleEventDone: (PlannerEventEntity) -> Unit,
    onDeleteEvent: (PlannerEventEntity) -> Unit,
    onOpenPlanner: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val today = DateTimeUtils.localEpochDay()
    var selectedDay by remember { mutableLongStateOf(today) }
    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    val (initY, initM, _) = remember { DateTimeUtils.ymdForEpochDay(today) }
    var viewYear by remember { mutableIntStateOf(initY) }
    var viewMonth by remember { mutableIntStateOf(initM) }
    var editingEvent by remember { mutableStateOf<PlannerEventEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingEvent by remember { mutableStateOf<PlannerEventEntity?>(null) }

    val selectedDayEvents = remember(events, selectedDay) {
        events.filter { it.epochDay == selectedDay }.sortedWith(compareBy({ !it.isAllDay }, { it.startHour }, { it.startMinute }))
    }
    val selectedDayTasks = remember(tasks, selectedDay) {
        tasks.filter { !it.isArchived && it.dueEpochDay == selectedDay }
    }
    val selectedDayHabits = remember(habits, selectedDay) {
        val dow = DateTimeUtils.dayOfWeekForEpochDay(selectedDay)
        habits.filter { !it.isPaused && DateTimeUtils.isScheduledOnDay(it.repeatDaysCsv, dow) }
    }
    val eventDays = remember(events, tasks) {
        (events.map { it.epochDay } + tasks.filter { !it.isArchived && it.dueEpochDay > 0L }.map { it.dueEpochDay }).toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Calendar", style = MaterialTheme.typography.headlineMedium, color = AppColors.textPrimary)
                Text(DateTimeUtils.formatMonthYear(viewYear, viewMonth), style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        selectedDay = today
                        val (y, m, _) = DateTimeUtils.ymdForEpochDay(today)
                        viewYear = y; viewMonth = m
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Today", color = AppColors.primary) }
                Button(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("add_event_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add event", modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CalendarMode.entries.forEach { m ->
                MinimalChip(m.label, mode == m, { mode = m }, Modifier.weight(1f), testTag = "cal_mode_${m.name.lowercase()}")
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (mode == CalendarMode.MONTH) {
                item {
                    MinimalCard(padding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = {
                                if (viewMonth == 0) { viewMonth = 11; viewYear -= 1 } else viewMonth -= 1
                            }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month", tint = AppColors.textPrimary) }
                            Text(DateTimeUtils.formatMonthYear(viewYear, viewMonth), style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                            IconButton(onClick = {
                                if (viewMonth == 11) { viewMonth = 0; viewYear += 1 } else viewMonth += 1
                            }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month", tint = AppColors.textPrimary) }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    Text(d, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val daysInMonth = DateTimeUtils.daysInMonth(viewYear, viewMonth)
                        val startOffset = DateTimeUtils.firstDayOfWeekInMonth(viewYear, viewMonth) - 1
                        val cells = List(startOffset) { 0 } + (1..daysInMonth).toList()
                        cells.chunked(7).forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (i in 0..6) {
                                    val dayNum = week.getOrNull(i) ?: 0
                                    if (dayNum == 0) {
                                        Spacer(Modifier.weight(1f).height(44.dp))
                                    } else {
                                        val epoch = DateTimeUtils.epochDayFromYmd(viewYear, viewMonth, dayNum)
                                        val isSelected = epoch == selectedDay
                                        val isToday = epoch == today
                                        val hasItems = eventDays.contains(epoch)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) AppColors.buttonColor else if (isToday) AppColors.primarySoft else AppColors.surface.copy(alpha = 0f))
                                                .clickable {
                                                    selectedDay = epoch
                                                    SoundManager.playInteraction(SoundInteractionType.CALENDAR_DATE)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) AppColors.onButton else if (isToday) AppColors.primary else AppColors.textPrimary
                                                )
                                                if (hasItems) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) AppColors.onButton else AppColors.primary)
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
            } else if (mode == CalendarMode.WEEK) {
                val weekStart = DateTimeUtils.startOfWeekEpochDay(selectedDay)
                item {
                    MinimalCard(padding = PaddingValues(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            (0..6).forEach { off ->
                                val d = weekStart + off
                                val sel = d == selectedDay
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (sel) AppColors.buttonColor else if (d == today) AppColors.primarySoft else AppColors.secondaryBg)
                                        .clickable {
                                            selectedDay = d
                                            SoundManager.playInteraction(SoundInteractionType.CALENDAR_DATE)
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(DateTimeUtils.formatDate(d, "EEE"), style = MaterialTheme.typography.labelSmall, color = if (sel) AppColors.onButton else AppColors.textMuted)
                                    Text(DateTimeUtils.formatDate(d, "d"), style = MaterialTheme.typography.titleSmall, color = if (sel) AppColors.onButton else AppColors.textPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Header + Planner Shortcut
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(DateTimeUtils.formatDate(selectedDay, "EEEE, MMM d"), style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                    TextButton(onClick = onOpenPlanner, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Open Planner", color = AppColors.primary)
                    }
                }
            }

            if (selectedDayEvents.isEmpty() && selectedDayTasks.isEmpty() && selectedDayHabits.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Nothing scheduled",
                        message = "Tap + to add an event, deadline, or activity for this day."
                    )
                }
            }

            if (selectedDayEvents.isNotEmpty()) {
                items(selectedDayEvents, key = { "ev_${it.id}" }) { ev ->
                    MinimalCard(onClick = { editingEvent = ev }, padding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onToggleEventDone(ev) }) {
                                Icon(
                                    imageVector = if (ev.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle event",
                                    tint = if (ev.isCompleted) AppColors.success else AppColors.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${ev.category} · ${if (ev.isAllDay) "All day" else "${DateTimeUtils.formatTime(ev.startHour, ev.startMinute)} – ${DateTimeUtils.formatTime(ev.endHour, ev.endMinute)}"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                            }
                            IconButton(onClick = { deletingEvent = ev }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (selectedDayTasks.isNotEmpty()) {
                item {
                    MinimalCard {
                        Text("Task Deadlines", style = MaterialTheme.typography.titleSmall, color = AppColors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        selectedDayTasks.forEach { t ->
                            Text("• ${t.title} (${if (t.isCompleted) "Done" else t.priority})", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }

            if (selectedDayHabits.isNotEmpty()) {
                item {
                    MinimalCard {
                        Text("Scheduled Habits", style = MaterialTheme.typography.titleSmall, color = AppColors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        selectedDayHabits.forEach { h ->
                            Text("• ${h.name}", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editingEvent != null) {
        PlannerEventDialog(
            initial = editingEvent,
            defaultEpochDay = selectedDay,
            onSave = {
                onSaveEvent(it)
                showCreate = false
                editingEvent = null
            },
            onDismiss = {
                showCreate = false
                editingEvent = null
            }
        )
    }

    deletingEvent?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Event",
            message = "Remove \"${target.title}\" from your calendar?",
            onConfirm = { onDeleteEvent(target); deletingEvent = null },
            onDismiss = { deletingEvent = null }
        )
    }
}

@Composable
fun PlannerEventDialog(
    initial: PlannerEventEntity?,
    defaultEpochDay: Long,
    onSave: (PlannerEventEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Event") }
    var epochDay by remember { mutableLongStateOf(initial?.epochDay ?: defaultEpochDay) }
    var isAllDay by remember { mutableStateOf(initial?.isAllDay ?: false) }
    var startHour by remember { mutableIntStateOf(initial?.startHour ?: 9) }
    var startMinute by remember { mutableIntStateOf(initial?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initial?.endHour ?: 10) }
    var endMinute by remember { mutableIntStateOf(initial?.endMinute ?: 0) }
    var reminderEnabled by remember { mutableStateOf(initial?.reminderEnabled ?: false) }
    var activeTimePicker by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Event" else "Edit Event", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { epochDay -= 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−1d") }
                    Text(DateTimeUtils.formatDate(epochDay), style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { epochDay += 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+1d") }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("All Day", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = isAllDay, onCheckedChange = { isAllDay = it })
                }

                if (!isAllDay) {
                    TimeRangeSelectorRow(
                        startLabel = "Start",
                        startHour = startHour,
                        startMinute = startMinute,
                        onPickStart = { activeTimePicker = "START" },
                        endLabel = "End",
                        endHour = endHour,
                        endMinute = endMinute,
                        onPickEnd = { activeTimePicker = "END" },
                        startTestTag = "event_start_time_selector",
                        endTestTag = "event_end_time_selector"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Remind 15m Before", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                (initial ?: PlannerEventEntity(title = title, epochDay = epochDay)).copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    category = category.trim().ifBlank { "Event" },
                                    epochDay = epochDay,
                                    isAllDay = isAllDay,
                                    startHour = startHour,
                                    startMinute = startMinute,
                                    endHour = endHour,
                                    endMinute = endMinute,
                                    reminderEnabled = reminderEnabled
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }

    when (activeTimePicker) {
        "START" -> CircularClockTimePickerDialog(
            title = "Start Time",
            initialHour = startHour,
            initialMinute = startMinute,
            onConfirm = { h, m ->
                startHour = h
                startMinute = m
                val startTotal = h * 60 + m
                val endTotal = endHour * 60 + endMinute
                if (endTotal <= startTotal) {
                    val bumped = (startTotal + 60) % (24 * 60)
                    endHour = bumped / 60
                    endMinute = bumped % 60
                }
                activeTimePicker = null
            },
            onDismiss = { activeTimePicker = null }
        )
        "END" -> CircularClockTimePickerDialog(
            title = "End Time",
            initialHour = endHour,
            initialMinute = endMinute,
            onConfirm = { h, m ->
                endHour = h
                endMinute = m
                activeTimePicker = null
            },
            onDismiss = { activeTimePicker = null }
        )
    }
}
