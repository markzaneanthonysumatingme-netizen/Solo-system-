package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.PlannerEventEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

private enum class PlannerMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly")
}

@Composable
fun PlannerScreen(
    events: List<PlannerEventEntity>,
    onSaveEvent: (PlannerEventEntity) -> Unit,
    onToggleDone: (PlannerEventEntity) -> Unit,
    onMoveToDay: (PlannerEventEntity, Long) -> Unit,
    onDeleteEvent: (PlannerEventEntity) -> Unit,
    onBack: () -> Unit
) {
    val today = DateTimeUtils.localEpochDay()
    var mode by remember { mutableStateOf(PlannerMode.DAILY) }
    var selectedDay by remember { mutableLongStateOf(today) }
    var selectedCategory by remember { mutableStateOf("All") }
    var editing by remember { mutableStateOf<PlannerEventEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<PlannerEventEntity?>(null) }

    val categories = remember(events) {
        listOf("All") + events.map { it.category }.distinct().sorted()
    }
    val weekStart = remember(selectedDay) { DateTimeUtils.startOfWeekEpochDay(selectedDay) }
    val weekDays = remember(weekStart) { (0..6).map { weekStart + it } }

    val visibleEvents = remember(events, mode, selectedDay, weekStart, selectedCategory) {
        val base = when (mode) {
            PlannerMode.DAILY -> events.filter { it.epochDay == selectedDay }
            PlannerMode.WEEKLY -> events.filter { it.epochDay in weekStart..(weekStart + 6L) }
        }
        val filtered = if (selectedCategory == "All") base else base.filter { it.category == selectedCategory }
        filtered.sortedWith(compareBy({ it.epochDay }, { !it.isAllDay }, { it.startHour }, { it.startMinute }))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("planner_screen")
    ) {
        MinimalTopBar(
            title = "Planner",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlannerMode.entries.forEach { m ->
                MinimalChip(m.label, mode == m, { mode = m }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))

        // Day navigator
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { selectedDay -= if (mode == PlannerMode.DAILY) 1L else 7L },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Prev") }
            Text(
                text = if (mode == PlannerMode.DAILY) DateTimeUtils.formatDate(selectedDay, "EEE, MMM d")
                else "${DateTimeUtils.formatDate(weekStart, "MMM d")} – ${DateTimeUtils.formatDate(weekStart + 6L, "MMM d")}",
                style = MaterialTheme.typography.titleSmall,
                color = AppColors.textPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(
                onClick = { selectedDay += if (mode == PlannerMode.DAILY) 1L else 7L },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Next") }
        }

        if (categories.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    MinimalChip(cat, selectedCategory == cat, { selectedCategory = cat })
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visibleEvents.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.CalendarViewDay,
                        title = "No planned activities",
                        message = "Schedule blocks for ${if (mode == PlannerMode.DAILY) "this day" else "this week"} and move them anytime.",
                        actionLabel = "Add Activity",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(visibleEvents, key = { it.id }) { ev ->
                    MinimalCard(onClick = { editing = ev }, padding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onToggleDone(ev) }) {
                                Icon(
                                    imageVector = if (ev.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle activity",
                                    tint = if (ev.isCompleted) AppColors.success else AppColors.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ev.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (ev.isCompleted) AppColors.textMuted else AppColors.textPrimary,
                                    textDecoration = if (ev.isCompleted) TextDecoration.LineThrough else null,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${DateTimeUtils.formatRelativeDay(ev.epochDay, today)} · ${ev.category} · ${if (ev.isAllDay) "All day" else "${DateTimeUtils.formatTime(ev.startHour, ev.startMinute)}–${DateTimeUtils.formatTime(ev.endHour, ev.endMinute)}"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                            }
                            IconButton(onClick = { onMoveToDay(ev, ev.epochDay + 1L) }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move to next day", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleting = ev }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete activity", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (ev.description.isNotBlank()) {
                            Text(ev.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted, modifier = Modifier.padding(start = 48.dp, bottom = 4.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        PlannerEventDialog(
            initial = editing,
            defaultEpochDay = selectedDay,
            onSave = { onSaveEvent(it); showCreate = false; editing = null },
            onDismiss = { showCreate = false; editing = null }
        )
    }

    deleting?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Activity",
            message = "Delete \"${target.title}\"?",
            onConfirm = { onDeleteEvent(target); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}
