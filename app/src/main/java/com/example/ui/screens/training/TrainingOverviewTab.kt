package com.example.ui.screens.training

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ActiveWorkoutSession
import com.example.data.model.DayScheduleHelper
import com.example.data.model.RoutineTemplate
import com.example.data.model.TrainingCategory
import com.example.data.model.TrainingJsonCodec
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.data.model.WorkoutScheduleItem
import com.example.data.repository.TrainingCatalog
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MovementIllustration
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrainingMiniBarChart
import com.example.ui.components.TrainingStatCard
import com.example.ui.components.trainingCategoryIcon
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

@Composable
fun TrainingOverviewTab(
    routines: List<TrainingRoutineEntity>,
    trainingLogs: List<TrainingLogEntity>,
    favoriteRoutineIds: Set<String>,
    schedules: List<WorkoutScheduleItem>,
    recoverableSession: ActiveWorkoutSession?,
    onResumeSession: () -> Unit,
    onDiscardSession: () -> Unit,
    onQuickStartRoutine: (TrainingRoutineEntity) -> Unit,
    onStartTemplate: (RoutineTemplate) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenWorkouts: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenFocusTimer: () -> Unit,
    onSelectCategory: (TrainingCategory) -> Unit
) {
    val today = remember { DateTimeUtils.localEpochDay() }
    val weekStart = remember(today) { today - 6L }
    val weekLogs = remember(trainingLogs, weekStart, today) {
        trainingLogs.filter { it.epochDay in weekStart..today }
    }
    val todayLogs = remember(trainingLogs, today) {
        trainingLogs.filter { it.epochDay == today }
    }
    val weekSessions = weekLogs.size
    val weekMinutes = weekLogs.sumOf { it.durationMinutes }
    val todayMinutes = todayLogs.sumOf { it.durationMinutes }

    val weekDays = remember(today) { (6 downTo 0).map { today - it } }
    val weekLabels = remember(weekDays) { weekDays.map { DateTimeUtils.formatDate(it, "EEE").take(1) } }
    val weekValues = remember(weekDays, trainingLogs) {
        weekDays.map { d -> trainingLogs.filter { it.epochDay == d }.sumOf { it.durationMinutes }.toFloat() }
    }

    val favoriteRoutines = remember(routines, favoriteRoutineIds) {
        routines.filter { favoriteRoutineIds.contains(it.id.toString()) }
    }
    val todaySchedules = remember(schedules) {
        schedules.filter { it.isActive && DayScheduleHelper.isScheduledToday(it.weekdaysCsv) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Unfinished session recovery banner
        if (recoverableSession != null) {
            item {
                GlassSurfaceCard(accentBorderTint = AppColors.primary) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconBadge(Icons.Rounded.Restore, tint = AppColors.primary, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unfinished Session", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                            Text(
                                "${recoverableSession.routineName} · Exercise ${recoverableSession.currentExerciseIndex + 1}/${recoverableSession.exercises.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onResumeSession,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Resume") }
                        OutlinedButton(
                            onClick = onDiscardSession,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Discard") }
                    }
                }
            }
        }

        // Top quick-start card
        item {
            GlassSurfaceCard(accentBorderTint = AppColors.primary.copy(alpha = 0.7f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        GlassPillBadge(
                            text = if (todayLogs.isEmpty()) "Ready to move" else "${todayLogs.size} done today",
                            bgColor = AppColors.primary.copy(alpha = 0.16f),
                            textColor = AppColors.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (todayLogs.isEmpty()) "Start today's session" else "Great consistency today",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.textPrimary
                        )
                        Text(
                            text = if (todayMinutes > 0) "${todayMinutes} min logged today" else "Pick a routine or quick guided flow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textSecondary
                        )
                    }
                    MovementIllustration("full_body", size = 76.dp, tint = AppColors.primary)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val fav = favoriteRoutines.firstOrNull() ?: routines.firstOrNull()
                            if (fav != null) onQuickStartRoutine(fav)
                            else onStartTemplate(TrainingCatalog.starterTemplates.first { it.id == "tpl_strength_full" })
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("quick_start_workout_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Quick Start")
                    }
                    OutlinedButton(
                        onClick = onOpenFocusTimer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("open_focus_timer_button")
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Focus")
                    }
                }
            }
        }

        // Core stat row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrainingStatCard(
                    label = "This Week",
                    value = "$weekSessions",
                    subtitle = if (weekSessions == 1) "session" else "sessions",
                    icon = Icons.Rounded.TrendingUp,
                    tint = AppColors.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHistory
                )
                TrainingStatCard(
                    label = "Duration",
                    value = "${weekMinutes}m",
                    subtitle = "last 7 days",
                    icon = Icons.Rounded.Schedule,
                    tint = AppColors.inkMint,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHistory
                )
            }
        }

        // Shortcuts row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShortcutTile("Library", Icons.Rounded.LibraryBooks, AppColors.primary, Modifier.weight(1f), onOpenLibrary)
                ShortcutTile("Schedule", Icons.Rounded.CalendarMonth, AppColors.inkMint, Modifier.weight(1f), onOpenSchedule)
                ShortcutTile("History", Icons.Rounded.History, AppColors.inkPink, Modifier.weight(1f), onOpenHistory)
            }
        }

        // Weekly Activity Chart
        item {
            GlassSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Weekly Activity", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Text("${weekMinutes} min total", style = MaterialTheme.typography.labelMedium, color = AppColors.primary)
                }
                Spacer(Modifier.height(10.dp))
                TrainingMiniBarChart(labels = weekLabels, values = weekValues, unitSuffix = "m")
            }
        }

        // Scheduled for Today
        if (todaySchedules.isNotEmpty()) {
            item { SectionHeader(title = "Scheduled Today") }
            items(todaySchedules, key = { "sched_${it.id}" }) { sched ->
                val linked = routines.firstOrNull { it.id == sched.routineId }
                GlassSurfaceCard(padding = PaddingValues(14.dp), onClick = { if (linked != null) onQuickStartRoutine(linked) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconBadge(
                            icon = trainingCategoryIcon(TrainingCategory.fromLabel(sched.category)),
                            tint = AppColors.primary,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sched.routineName, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                            Text(
                                "${DayScheduleHelper.formatReadable(sched.weekdaysCsv)}${if (sched.reminderEnabled) " · ${DayScheduleHelper.formatTime(sched.reminderHour, sched.reminderMinute)}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textMuted
                            )
                        }
                        if (linked != null) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Start", tint = AppColors.primary)
                        }
                    }
                }
            }
        }

        // Favorite Routines
        if (favoriteRoutines.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Favorite Routines", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                    TextButton(onClick = onOpenWorkouts, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("See all", color = AppColors.primary)
                    }
                }
            }
            items(favoriteRoutines.take(3), key = { "fav_rt_${it.id}" }) { r ->
                val exCount = TrainingJsonCodec.decodeExercises(r.exercisesJson, r).size
                GlassSurfaceCard(padding = PaddingValues(14.dp), onClick = { onQuickStartRoutine(r) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconBadge(Icons.Rounded.Favorite, tint = AppColors.inkPink, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                            Text("${r.category} · $exCount exercises · ${r.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Start routine", tint = AppColors.primary)
                    }
                }
            }
        }

        // Category Quick Grid
        item { SectionHeader(title = "Categories") }
        item {
            val topCats = listOf(
                TrainingCategory.STRENGTH,
                TrainingCategory.CALISTHENICS,
                TrainingCategory.STRETCHING,
                TrainingCategory.YOGA,
                TrainingCategory.MOBILITY,
                TrainingCategory.CARDIO
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                topCats.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { cat ->
                            GlassSurfaceCard(
                                onClick = { onSelectCategory(cat) },
                                padding = PaddingValues(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassIconBadge(icon = trainingCategoryIcon(cat), tint = AppColors.primary, size = 34.dp, iconSize = 18.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(cat.description, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Workouts
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent Workouts", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                if (trainingLogs.isNotEmpty()) {
                    TextButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("History", color = AppColors.primary)
                    }
                }
            }
        }
        if (trainingLogs.isEmpty()) {
            item {
                GlassSurfaceCard(padding = PaddingValues(16.dp)) {
                    Text("No sessions logged yet", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Tap Quick Start or explore Workouts, Stretching, Yoga, or Mobility.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                }
            }
        } else {
            items(trainingLogs.take(4), key = { "rec_${it.id}" }) { log ->
                GlassSurfaceCard(padding = PaddingValues(12.dp), onClick = onOpenHistory) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.routineName, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${log.category} · ${DateTimeUtils.formatDate(log.epochDay)}", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                        GlassPillBadge(
                            text = "${log.durationMinutes} min",
                            bgColor = AppColors.primary.copy(alpha = 0.14f),
                            textColor = AppColors.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassSurfaceCard(
        onClick = onClick,
        padding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassIconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 18.dp, cornerRadius = 11.dp)
            Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.textPrimary, maxLines = 1)
        }
    }
}
