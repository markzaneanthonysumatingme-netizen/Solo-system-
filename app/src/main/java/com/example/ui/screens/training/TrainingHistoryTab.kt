package com.example.ui.screens.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.TrainingCategory
import com.example.data.model.TrainingLogEntity
import com.example.data.model.WorkoutSessionRecord
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrainingMiniBarChart
import com.example.ui.components.TrainingStatCard
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

/**
 * Combined Workout History & Progress Tracker tab:
 * Calendar view, weekly/monthly activity charts, personal records, routine completion counts,
 * search + category filters, and detailed session inspection modal.
 * Strictly wellness-focused: zero calorie/weight-loss/appearance metrics.
 */
@Composable
fun TrainingHistoryTab(
    trainingLogs: List<TrainingLogEntity>,
    sessionRecords: List<WorkoutSessionRecord>
) {
    val today = remember { DateTimeUtils.localEpochDay() }
    val (initY, initM, _) = remember(today) { DateTimeUtils.ymdForEpochDay(today) }
    var viewYear by remember { mutableIntStateOf(initY) }
    var viewMonth by remember { mutableIntStateOf(initM) }
    var selectedDay by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All") }
    var inspectingLog by remember { mutableStateOf<TrainingLogEntity?>(null) }

    val activeDays = remember(trainingLogs) { trainingLogs.map { it.epochDay }.toSet() }
    val totalSessions = trainingLogs.size
    val totalDurationMin = trainingLogs.sumOf { it.durationMinutes }
    val weekMinutes = remember(trainingLogs, today) {
        trainingLogs.filter { it.epochDay in (today - 6)..today }.sumOf { it.durationMinutes }
    }
    val monthMinutes = remember(trainingLogs, today) {
        trainingLogs.filter { it.epochDay in (today - 29)..today }.sumOf { it.durationMinutes }
    }
    val longestSession = trainingLogs.maxOfOrNull { it.durationMinutes } ?: 0
    val mostFrequentRoutine = remember(trainingLogs) {
        trainingLogs.groupingBy { it.routineName }.eachCount().maxByOrNull { it.value }
    }

    val weekDays = remember(today) { (6 downTo 0).map { today - it } }
    val weekLabels = remember(weekDays) { weekDays.map { DateTimeUtils.formatDate(it, "EEE").take(1) } }
    val weekValues = remember(weekDays, trainingLogs) {
        weekDays.map { d -> trainingLogs.filter { it.epochDay == d }.sumOf { it.durationMinutes }.toFloat() }
    }

    val filteredLogs = remember(trainingLogs, search, categoryFilter, selectedDay) {
        trainingLogs.filter { l ->
            val matchDay = selectedDay == null || l.epochDay == selectedDay
            val matchCat = categoryFilter == "All" || l.category.equals(categoryFilter, true)
            val q = search.trim()
            val matchQ = q.isEmpty() || l.routineName.contains(q, true) || l.category.contains(q, true)
            matchDay && matchCat && matchQ
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Stats
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingStatCard("Sessions", "$totalSessions", "all time", Icons.Rounded.History, AppColors.primary, Modifier.weight(1f))
                TrainingStatCard("Total Time", "${totalDurationMin}m", "week ${weekMinutes}m · mo ${monthMinutes}m", Icons.Rounded.Schedule, AppColors.inkMint, Modifier.weight(1f))
            }
        }

        // Weekly Progress Chart + Personal Records
        item {
            GlassSurfaceCard {
                Text("Weekly Training Activity", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                Spacer(Modifier.height(10.dp))
                TrainingMiniBarChart(labels = weekLabels, values = weekValues, unitSuffix = "m")
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Longest Session", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                        Text("${longestSession} min", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Top Routine", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                        Text(
                            mostFrequentRoutine?.let { "${it.key} (${it.value}×)" } ?: "—",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Interactive Monthly Calendar
        item {
            GlassSurfaceCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = {
                        if (viewMonth == 0) { viewMonth = 11; viewYear -= 1 } else viewMonth -= 1
                    }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = AppColors.textPrimary) }
                    Text(DateTimeUtils.formatMonthYear(viewYear, viewMonth), style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    IconButton(onClick = {
                        if (viewMonth == 11) { viewMonth = 0; viewYear += 1 } else viewMonth += 1
                    }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = AppColors.textPrimary) }
                }
                val daysInMonth = DateTimeUtils.daysInMonth(viewYear, viewMonth)
                val firstEpoch = DateTimeUtils.epochDayFromYmd(viewYear, viewMonth, 1)
                val startOffset = (DateTimeUtils.dayOfWeekForEpochDay(firstEpoch) + 5) % 7 // Mon=0
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Text(d, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val cells = List(startOffset) { null } + (1..daysInMonth).toList()
                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        for (i in 0 until 7) {
                            val dayNum = week.getOrNull(i)
                            if (dayNum == null) {
                                Spacer(Modifier.size(36.dp))
                            } else {
                                val ep = DateTimeUtils.epochDayFromYmd(viewYear, viewMonth, dayNum)
                                val isActive = activeDays.contains(ep)
                                val isSelected = selectedDay == ep
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> AppColors.primary
                                                isActive -> AppColors.primary.copy(alpha = 0.22f)
                                                else -> androidx.compose.ui.graphics.Color.Transparent
                                            }
                                        )
                                        .clickable { selectedDay = if (selectedDay == ep) null else ep },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$dayNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) AppColors.onButton else if (isActive) AppColors.primary else AppColors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedDay != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { selectedDay = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Clear date filter", color = AppColors.primary)
                        }
                    }
                }
            }
        }

        // Search & category filter
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search workout history...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = glassOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MinimalChip("All", categoryFilter == "All", { categoryFilter = "All" })
                TrainingCategory.entries.forEach { cat ->
                    MinimalChip(cat.label, categoryFilter == cat.label, { categoryFilter = cat.label })
                }
            }
        }

        // Completed Records List
        item { SectionHeader(title = "Completed Workouts (${filteredLogs.size})") }
        if (filteredLogs.isEmpty()) {
            item {
                EmptyState(Icons.Rounded.CalendarMonth, "No records found", "Complete a workout session to build your history.")
            }
        } else {
            items(filteredLogs, key = { "hist_${it.id}" }) { log ->
                GlassSurfaceCard(padding = PaddingValues(14.dp), onClick = { inspectingLog = log }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.routineName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                            Text("${log.category} · ${DateTimeUtils.formatDate(log.epochDay)}", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                            if (log.totalSetsCompleted > 0) {
                                Text("${log.totalSetsCompleted} sets logged", style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                            }
                        }
                        GlassPillBadge("${log.durationMinutes} min", AppColors.primary.copy(alpha = 0.14f), AppColors.primary)
                    }
                }
            }
        }
    }

    inspectingLog?.let { log ->
        val detailed = sessionRecords.firstOrNull {
            it.routineName == log.routineName && kotlin.math.abs(it.completedAt - log.completedAt) < 5_000L
        }
        Dialog(onDismissRequest = { inspectingLog = null }) {
            GlassDialogSurface {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(log.routineName, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                    Text("${log.category} · ${DateTimeUtils.formatDate(log.epochDay)}", style = MaterialTheme.typography.bodySmall, color = AppColors.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassPillBadge("${log.durationMinutes} min", AppColors.primary.copy(alpha = 0.14f), AppColors.primary)
                        if (log.totalSetsCompleted > 0) {
                            GlassPillBadge("${log.totalSetsCompleted} sets", AppColors.inkMint.copy(alpha = 0.16f), AppColors.inkMint)
                        }
                        if (detailed != null) {
                            GlassPillBadge(detailed.status, AppColors.secondaryBg.copy(alpha = 0.7f), AppColors.textSecondary)
                        }
                    }
                    if (detailed != null && detailed.exerciseSummaries.isNotEmpty()) {
                        Text("Exercises", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        detailed.exerciseSummaries.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall, color = AppColors.textPrimary)
                        }
                    } else if (log.summaryText.isNotBlank()) {
                        Text("Details", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text(log.summaryText, style = MaterialTheme.typography.bodySmall, color = AppColors.textPrimary)
                    }
                    if (detailed != null && detailed.notes.isNotBlank()) {
                        Text("Notes", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text(detailed.notes, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { inspectingLog = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Close", color = AppColors.primary)
                        }
                    }
                }
            }
        }
    }
}
