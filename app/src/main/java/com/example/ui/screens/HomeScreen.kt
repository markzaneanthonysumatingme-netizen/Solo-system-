package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CountdownEntity
import com.example.data.model.DomainCalculators
import com.example.data.model.FocusSessionEntity
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.PlannerEventEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SleepRecordEntity
import com.example.data.model.TaskEntity
import com.example.data.model.UserProfileEntity
import com.example.ui.components.AppProgressBar
import com.example.ui.components.BentoKpiCard
import com.example.ui.components.CategoryDonutCard
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalCard
import com.example.ui.components.PastelBadgePill
import com.example.ui.components.PastelHeroBanner
import com.example.ui.components.PastelSquircleIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.UserAvatar
import com.example.ui.components.WeeklyProgressBarChart
import com.example.ui.components.bentoOutlinedFieldColors
import com.example.ui.components.glassBorderStroke
import com.example.ui.components.glassFillColor
import com.example.ui.components.glassSpecularSheen
import com.example.ui.theme.AppColors
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.SecondaryScreen
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    profile: UserProfileEntity,
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    tasks: List<TaskEntity>,
    plannerEvents: List<PlannerEventEntity>,
    countdowns: List<CountdownEntity>,
    personalGoals: List<PersonalGoalEntity>,
    goalMilestones: List<GoalMilestoneEntity>,
    savingsGoals: List<SavingsGoalEntity>,
    sleepRecords: List<SleepRecordEntity>,
    activeSleep: SleepRecordEntity?,
    focusSessions: List<FocusSessionEntity> = emptyList(),
    unreadNotifications: Int = 0,
    onToggleHabit: (HabitEntity) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenSecondary: (SecondaryScreen) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val palette = AppColors
    val today = DateTimeUtils.localEpochDay()
    val todayDow = DateTimeUtils.dayOfWeekForEpochDay(today)
    var searchQuery by remember { mutableStateOf("") }

    val todayTasks = remember(tasks, today) {
        tasks.filter { !it.isArchived && (it.dueEpochDay == today || it.dueEpochDay == 0L) }
    }
    val completedTodayTasks = remember(todayTasks) { todayTasks.count { it.isCompleted } }
    val upcomingTasks = remember(tasks, today) {
        tasks.filter { DomainCalculators.isTaskUpcoming(it, today) }
            .sortedBy { it.dueEpochDay }
            .take(4)
    }
    val overdueCount = remember(tasks, today) { tasks.count { DomainCalculators.isTaskOverdue(it, today) } }

    val activeHabits = remember(habits, todayDow) {
        habits.filter { !it.isPaused && DateTimeUtils.isScheduledOnDay(it.repeatDaysCsv, todayDow) }
    }
    val completedHabitIdsToday = remember(habitLogs, today) {
        habitLogs.filter { it.epochDay == today }.map { it.habitId }.toSet()
    }
    val completedHabitsCount = remember(activeHabits, completedHabitIdsToday) {
        activeHabits.count { completedHabitIdsToday.contains(it.id) }
    }

    val totalItems = todayTasks.size + activeHabits.size
    val completedItems = completedTodayTasks + completedHabitsCount
    val todayProgressPct = if (totalItems > 0) ((completedItems.toFloat() / totalItems.toFloat()) * 100f).toInt() else 0
    val weeklyHabitPct = remember(habits, habitLogs, today) {
        DomainCalculators.habitCompletionRate(habits, habitLogs, 7, today)
    }
    val bestActiveStreak = remember(habits) { habits.maxOfOrNull { it.currentStreak } ?: 0 }
    val longestEverStreak = remember(habits) { habits.maxOfOrNull { it.longestStreak } ?: 0 }

    val focusTodayMinutes = remember(focusSessions, today) {
        focusSessions.filter { it.epochDay == today }.sumOf { it.completedMinutes }
    }
    val focusWeekMinutes = remember(focusSessions, today) {
        focusSessions.filter { it.epochDay >= today - 6 }.sumOf { it.completedMinutes }
    }

    // Last 7 days combined completions (habits + tasks) for the gradient bar chart
    val weeklyChartValues = remember(habitLogs, tasks, today) {
        (6 downTo 0).map { offset ->
            val day = today - offset
            val label = DateTimeUtils.formatDate(day, "EEEEE")
            val hCount = habitLogs.count { it.epochDay == day }
            val tCount = tasks.count { t ->
                val doneAt = t.completedAt
                t.isCompleted && !t.isArchived && doneAt != null &&
                    DateTimeUtils.localEpochDay(doneAt) == day
            }
            label to (hCount + tCount)
        }
    }

    val trimmedQuery = searchQuery.trim().lowercase()
    val filteredHabits = remember(activeHabits, trimmedQuery) {
        if (trimmedQuery.isEmpty()) activeHabits
        else activeHabits.filter { it.name.lowercase().contains(trimmedQuery) || it.category.lowercase().contains(trimmedQuery) }
    }
    val filteredTasks = remember(tasks, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else tasks.filter { !it.isArchived && (it.title.lowercase().contains(trimmedQuery) || it.category.lowercase().contains(trimmedQuery)) }.take(6)
    }

    val todayEvents = remember(plannerEvents, today) {
        plannerEvents.filter { it.epochDay == today }
            .sortedWith(compareBy({ !it.isAllDay }, { it.startHour }, { it.startMinute }))
    }
    val importantReminders = remember(tasks, plannerEvents, today) {
        val highDue = tasks.filter { !it.isCompleted && !it.isArchived && (it.priority == "HIGH" || DomainCalculators.isTaskOverdue(it, today)) }
            .take(2)
            .map { "${it.title} · ${if (it.dueEpochDay > 0) DateTimeUtils.formatRelativeDay(it.dueEpochDay, today) else "High priority"}" }
        val eventRem = plannerEvents.filter { it.epochDay == today && it.reminderEnabled && !it.isCompleted }
            .take(2)
            .map { "${it.title} · ${if (it.isAllDay) "All day" else DateTimeUtils.formatTime(it.startHour, it.startMinute)}" }
        (highDue + eventRem).take(4)
    }

    val pinnedCountdown = remember(countdowns) {
        countdowns.firstOrNull { it.isPinned && !it.isArchived }
    }
    val activeGoal = remember(personalGoals) {
        personalGoals.firstOrNull { !it.isCompleted && !it.isArchived }
    }
    val activeSavings = remember(savingsGoals) {
        savingsGoals.firstOrNull { !it.isCompleted && !it.isArchived }
    }
    val latestSleep = remember(sleepRecords) {
        sleepRecords.firstOrNull { it.status == "COMPLETED" && it.estimatedDurationMinutes > 0 }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 86.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Dashboard V20 Top Bar: Search pill + Notification bell + Avatar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search tasks, habits…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(20.dp)) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = bentoOutlinedFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_search_input")
                )

                Surface(
                    shape = CircleShape,
                    color = glassFillColor(),
                    border = glassBorderStroke(),
                    modifier = Modifier.shadow(
                        elevation = 5.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.32f else 0.06f),
                        spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.32f else 0.06f)
                    )
                ) {
                    IconButton(
                        onClick = { onOpenSecondary(SecondaryScreen.NOTIFICATIONS) },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                            if (unreadNotifications > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(palette.inkPink)
                                )
                            }
                        }
                    }
                }

                UserAvatar(
                    profile = profile,
                    size = 44.dp,
                    onClick = { onNavigateTab(AppTab.PROFILE) }
                )
            }
        }

        // Inline search results when user types in top bar
        if (trimmedQuery.isNotEmpty()) {
            item {
                MinimalCard {
                    Text(
                        "Search Results",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    if (filteredHabits.isEmpty() && filteredTasks.isEmpty()) {
                        Text("No matching habits or tasks found.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    } else {
                        filteredHabits.forEach { h ->
                            val isDone = completedHabitIdsToday.contains(h.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleHabit(h) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle habit",
                                    tint = if (isDone) palette.inkMint else palette.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(h.name, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                PastelBadgePill("Habit", palette.pastelLavender, palette.inkLavender)
                            }
                        }
                        filteredTasks.forEach { t ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(t) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (t.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle task",
                                    tint = if (t.isCompleted) palette.inkMint else palette.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(t.title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                PastelBadgePill("Task", palette.pastelPink, palette.inkPink)
                            }
                        }
                    }
                }
            }
        }

        // Signature Pastel Hero Greeting Banner
        item {
            val openTodayTasks = (todayTasks.size - completedTodayTasks).coerceAtLeast(0)
            val openTodayHabits = (activeHabits.size - completedHabitsCount).coerceAtLeast(0)
            val summary = when {
                totalItems == 0 -> "Enjoy a calm slate today, or plan your next task and habit."
                completedItems == totalItems -> "All scheduled tasks and habits for today are complete."
                else -> "You have $openTodayTasks task(s) and $openTodayHabits habit(s) left today."
            }
            PastelHeroBanner(
                greeting = "${DateTimeUtils.greetingForHour()}, ${profile.name}!",
                summaryText = summary,
                badgeText = DateTimeUtils.formatDate(today, "EEEE, MMM d"),
                ctaLabel = "New Task",
                onCtaClick = { onNavigateTab(AppTab.TASKS) }
            )
        }

        // 4 Pastel KPI Summary Cards (2x2 on phones, 4-across on wide screens)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 680.dp
                if (wide) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BentoKpiCard(
                            icon = Icons.Rounded.TaskAlt,
                            iconBg = palette.pastelLavender,
                            iconTint = palette.inkLavender,
                            label = "Tasks Done",
                            value = "$completedTodayTasks/${todayTasks.size}",
                            subtitle = if (overdueCount > 0) "$overdueCount overdue" else "On track today",
                            trendText = "$todayProgressPct%",
                            trendBg = if (overdueCount > 0) palette.pastelPink else palette.pastelLavender,
                            trendTint = if (overdueCount > 0) palette.inkPink else palette.inkLavender,
                            onClick = { onNavigateTab(AppTab.TASKS) },
                            modifier = Modifier.weight(1f)
                        )
                        BentoKpiCard(
                            icon = Icons.Rounded.LocalFireDepartment,
                            iconBg = palette.pastelPink,
                            iconTint = palette.inkPink,
                            label = "Habit Streak",
                            value = "${bestActiveStreak}d",
                            subtitle = "Best: ${longestEverStreak}d",
                            trendText = "$completedHabitsCount/${activeHabits.size}",
                            onClick = { onNavigateTab(AppTab.HABITS) },
                            modifier = Modifier.weight(1f)
                        )
                        BentoKpiCard(
                            icon = Icons.Rounded.Timer,
                            iconBg = palette.pastelAmber,
                            iconTint = palette.inkAmber,
                            label = "Focus Today",
                            value = "${focusTodayMinutes}m",
                            subtitle = "Week: ${focusWeekMinutes}m",
                            trendText = "Timer",
                            onClick = { onOpenSecondary(SecondaryScreen.TRAINING) },
                            modifier = Modifier.weight(1f)
                        )
                        BentoKpiCard(
                            icon = Icons.Rounded.TrendingUp,
                            iconBg = palette.pastelMint,
                            iconTint = palette.inkMint,
                            label = "Weekly Rate",
                            value = "$weeklyHabitPct%",
                            subtitle = "Last 7 days",
                            trendText = "Stats",
                            onClick = { onOpenSecondary(SecondaryScreen.STATISTICS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoKpiCard(
                                icon = Icons.Rounded.TaskAlt,
                                iconBg = palette.pastelLavender,
                                iconTint = palette.inkLavender,
                                label = "Tasks Done",
                                value = "$completedTodayTasks/${todayTasks.size}",
                                subtitle = if (overdueCount > 0) "$overdueCount overdue" else "On track today",
                                trendText = "$todayProgressPct%",
                                trendBg = if (overdueCount > 0) palette.pastelPink else palette.pastelLavender,
                                trendTint = if (overdueCount > 0) palette.inkPink else palette.inkLavender,
                                onClick = { onNavigateTab(AppTab.TASKS) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoKpiCard(
                                icon = Icons.Rounded.LocalFireDepartment,
                                iconBg = palette.pastelPink,
                                iconTint = palette.inkPink,
                                label = "Habit Streak",
                                value = "${bestActiveStreak}d",
                                subtitle = "Best: ${longestEverStreak}d",
                                trendText = "$completedHabitsCount/${activeHabits.size}",
                                onClick = { onNavigateTab(AppTab.HABITS) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoKpiCard(
                                icon = Icons.Rounded.Timer,
                                iconBg = palette.pastelAmber,
                                iconTint = palette.inkAmber,
                                label = "Focus Today",
                                value = "${focusTodayMinutes}m",
                                subtitle = "Week: ${focusWeekMinutes}m",
                                trendText = "Timer",
                                onClick = { onOpenSecondary(SecondaryScreen.TRAINING) },
                                modifier = Modifier.weight(1f)
                            )
                            BentoKpiCard(
                                icon = Icons.Rounded.TrendingUp,
                                iconBg = palette.pastelMint,
                                iconTint = palette.inkMint,
                                label = "Weekly Rate",
                                value = "$weeklyHabitPct%",
                                subtitle = "Last 7 days",
                                trendText = "Stats",
                                onClick = { onOpenSecondary(SecondaryScreen.STATISTICS) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Data Visualization Pair: Gradient Bar Chart + Donut Breakdown
        if (profile.showWeeklyProgress) {
            item {
                val pendingHabits = (activeHabits.size - completedHabitsCount).coerceAtLeast(0).toFloat()
                val pendingTasks = (todayTasks.size - completedTodayTasks).coerceAtLeast(0).toFloat()
                val donutSegments = listOf(
                    Triple("Completed", completedItems.toFloat(), palette.inkMint),
                    Triple("Habits Left", pendingHabits, palette.primary),
                    Triple("Tasks Left", pendingTasks, palette.inkAmber),
                    Triple("Overdue", overdueCount.toFloat(), palette.inkPink)
                )
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 680.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            WeeklyProgressBarChart(
                                title = "Weekly Activity",
                                subtitle = "Habits & tasks completed",
                                values = weeklyChartValues,
                                modifier = Modifier.weight(1.25f)
                            )
                            CategoryDonutCard(
                                title = "Today's Mix",
                                subtitle = "Progress breakdown",
                                segments = donutSegments,
                                centerValue = "$todayProgressPct%",
                                centerLabel = "Done",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            WeeklyProgressBarChart(
                                title = "Weekly Activity",
                                subtitle = "Habits & tasks completed over 7 days",
                                values = weeklyChartValues
                            )
                            CategoryDonutCard(
                                title = "Today's Mix",
                                subtitle = "Task & habit status breakdown",
                                segments = donutSegments,
                                centerValue = "$todayProgressPct%",
                                centerLabel = "Done"
                            )
                        }
                    }
                }
            }
        }

        // Pinned Countdown with soft lavender gradient bento styling
        if (profile.showPinnedCountdown && pinnedCountdown != null) {
            item {
                PinnedCountdownCard(
                    countdown = pinnedCountdown,
                    onClick = { onOpenSecondary(SecondaryScreen.COUNTDOWNS) }
                )
            }
        }

        // Today's Habits
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Today's Habits",
                    actionLabel = "See all",
                    onAction = { onNavigateTab(AppTab.HABITS) }
                )
                MinimalCard(padding = PaddingValues(vertical = 8.dp, horizontal = 14.dp)) {
                    if (activeHabits.isEmpty()) {
                        Text(
                            text = "No habits scheduled today. Tap See all to create one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                        )
                    } else {
                        activeHabits.take(5).forEachIndexed { idx, habit ->
                            val isDone = completedHabitIdsToday.contains(habit.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleHabit(habit) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isDone) "Completed" else "Mark complete",
                                    tint = if (isDone) palette.inkMint else palette.primary.copy(alpha = 0.65f),
                                    modifier = Modifier.size(23.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isDone) palette.textMuted else palette.textPrimary,
                                        textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (habit.goalType != "CHECK" && habit.targetValue > 1) {
                                        val progressVal = if (habit.lastProgressEpochDay == today) habit.todayProgress else 0
                                        Text(
                                            text = "$progressVal / ${habit.targetValue} ${habit.unitLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                                if (habit.currentStreak > 0) {
                                    PastelBadgePill(
                                        text = "${habit.currentStreak}d",
                                        bgColor = if (isDone) palette.pastelMint else palette.pastelAmber,
                                        textColor = if (isDone) palette.inkMint else palette.inkAmber
                                    )
                                }
                            }
                            if (idx < activeHabits.take(5).lastIndex) {
                                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.55f))
                            }
                        }
                    }
                }
            }
        }

        // Daily Schedule (from Planner)
        if (profile.showDailySchedule && todayEvents.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Daily Schedule",
                        actionLabel = "Planner",
                        onAction = { onOpenSecondary(SecondaryScreen.PLANNER) }
                    )
                    MinimalCard(padding = PaddingValues(14.dp)) {
                        todayEvents.take(4).forEachIndexed { idx, ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PastelSquircleIcon(
                                    icon = Icons.Rounded.Schedule,
                                    backgroundColor = palette.pastelSky,
                                    iconTint = palette.inkSky,
                                    size = 34.dp,
                                    iconSize = 17.dp,
                                    cornerRadius = 10.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (ev.isAllDay) "All day · ${ev.category}" else "${DateTimeUtils.formatTime(ev.startHour, ev.startMinute)} – ${DateTimeUtils.formatTime(ev.endHour, ev.endMinute)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (idx < todayEvents.take(4).lastIndex) {
                                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Tasks
        if (profile.showUpcomingTasks && upcomingTasks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Upcoming Tasks",
                        actionLabel = "Tasks",
                        onAction = { onNavigateTab(AppTab.TASKS) }
                    )
                    MinimalCard(padding = PaddingValues(vertical = 6.dp, horizontal = 12.dp)) {
                        upcomingTasks.forEachIndexed { idx, task ->
                            val priorityBg = when (task.priority) {
                                "HIGH" -> palette.pastelPink
                                "LOW" -> palette.pastelMint
                                else -> palette.pastelLavender
                            }
                            val priorityTint = when (task.priority) {
                                "HIGH" -> palette.inkPink
                                "LOW" -> palette.inkMint
                                else -> palette.inkLavender
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(task) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle task",
                                    tint = if (task.isCompleted) palette.inkMint else palette.textMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                PastelBadgePill(
                                    text = DateTimeUtils.formatRelativeDay(task.dueEpochDay, today),
                                    bgColor = priorityBg,
                                    textColor = priorityTint
                                )
                            }
                            if (idx < upcomingTasks.lastIndex) {
                                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Important Reminders
        if (profile.showImportantReminders && importantReminders.isNotEmpty()) {
            item {
                MinimalCard(onClick = { onOpenSecondary(SecondaryScreen.ALARMS) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PastelSquircleIcon(
                            icon = Icons.Rounded.NotificationsActive,
                            backgroundColor = palette.pastelAmber,
                            iconTint = palette.inkAmber,
                            size = 34.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Text("Important Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    importantReminders.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }

        // Active Goal & Savings Goal pastel cards
        if (profile.showActiveGoal && activeGoal != null) {
            val ms = goalMilestones.filter { it.goalId == activeGoal.id }
            val pct = DomainCalculators.calculateGoalProgressPercent(activeGoal, ms)
            item {
                MinimalCard(onClick = { onOpenSecondary(SecondaryScreen.GOALS) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PastelSquircleIcon(Icons.Rounded.Flag, palette.pastelLavender, palette.inkLavender, size = 36.dp, iconSize = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(activeGoal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        PastelBadgePill("$pct%", palette.pastelLavender, palette.inkLavender)
                    }
                    Spacer(Modifier.height(10.dp))
                    AppProgressBar(progress = pct / 100f, height = 7.dp)
                }
            }
        }

        if (profile.showActiveSavings && activeSavings != null) {
            val progress = DomainCalculators.savingsProgressFraction(activeSavings.currentAmountMinor, activeSavings.targetAmountMinor)
            item {
                MinimalCard(onClick = { onOpenSecondary(SecondaryScreen.SAVINGS) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PastelSquircleIcon(Icons.Rounded.Savings, palette.pastelMint, palette.inkMint, size = 36.dp, iconSize = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeSavings.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${CurrencyUtils.format(activeSavings.currentAmountMinor, activeSavings.currencyCode)} of ${CurrencyUtils.format(activeSavings.targetAmountMinor, activeSavings.currencyCode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        PastelBadgePill("${(progress * 100).toInt()}%", palette.pastelMint, palette.inkMint)
                    }
                    Spacer(Modifier.height(10.dp))
                    AppProgressBar(progress = progress, color = palette.inkMint, height = 7.dp)
                }
            }
        }

        // Sleep Summary
        if (profile.showSleepSummary) {
            item {
                MinimalCard(onClick = { onOpenSecondary(SecondaryScreen.SLEEP) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PastelSquircleIcon(Icons.Rounded.Bedtime, palette.pastelSky, palette.inkSky, size = 38.dp, iconSize = 19.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeSleep != null) "Sleep Mode Active" else "Sleep Tracking",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = when {
                                    activeSleep != null -> "Tap to manage or end Sleep Mode"
                                    latestSleep != null -> "Last logged: ${DomainCalculators.formatDurationMinutes(latestSleep.estimatedDurationMinutes)}"
                                    else -> "Set a schedule or log sleep manually"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textMuted)
                    }
                }
            }
        }

        // Pastel Quick Access Module Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                val items = listOf(
                    QuickModule(Icons.Rounded.CalendarViewDay, "Planner", SecondaryScreen.PLANNER, palette.pastelSky, palette.inkSky),
                    QuickModule(Icons.Rounded.HourglassTop, "Countdowns", SecondaryScreen.COUNTDOWNS, palette.pastelLavender, palette.inkLavender),
                    QuickModule(Icons.Rounded.Flag, "Goals", SecondaryScreen.GOALS, palette.pastelPink, palette.inkPink),
                    QuickModule(Icons.Rounded.Savings, "Savings", SecondaryScreen.SAVINGS, palette.pastelMint, palette.inkMint),
                    QuickModule(Icons.Rounded.AccountBalanceWallet, "Wallet", SecondaryScreen.WALLET, palette.pastelAmber, palette.inkAmber),
                    QuickModule(Icons.Rounded.Bedtime, "Sleep", SecondaryScreen.SLEEP, palette.pastelSky, palette.inkSky),
                    QuickModule(Icons.Rounded.FitnessCenter, "Training", SecondaryScreen.TRAINING, palette.pastelPink, palette.inkPink),
                    QuickModule(Icons.Rounded.Alarm, "Alarms", SecondaryScreen.ALARMS, palette.pastelAmber, palette.inkAmber),
                    QuickModule(Icons.Rounded.BarChart, "Statistics", SecondaryScreen.STATISTICS, palette.pastelMint, palette.inkMint),
                    QuickModule(Icons.Rounded.Palette, "Appearance", SecondaryScreen.APPEARANCE, palette.pastelLavender, palette.inkLavender)
                )
                items.chunked(2).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowItems.forEach { mod ->
                            QuickTile(
                                icon = mod.icon,
                                label = mod.label,
                                badgeBg = mod.bg,
                                badgeTint = mod.tint,
                                onClick = { onOpenSecondary(mod.screen) },
                                modifier = Modifier.weight(1f).testTag("quick_${mod.screen.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuickModule(
    val icon: ImageVector,
    val label: String,
    val screen: SecondaryScreen,
    val bg: Color,
    val tint: Color
)

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    badgeBg: Color,
    badgeTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurfaceCard(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        padding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PastelSquircleIcon(
                icon = icon,
                backgroundColor = badgeBg,
                iconTint = badgeTint,
                size = 34.dp,
                iconSize = 17.dp,
                cornerRadius = 11.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PinnedCountdownCard(
    countdown: CountdownEntity,
    onClick: () -> Unit
) {
    val palette = AppColors
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(countdown.targetEpochMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= countdown.targetEpochMs) break
            delay(1000L)
        }
    }
    val parts = remember(countdown.targetEpochMs, nowMs) {
        DateTimeUtils.calculateCountdownParts(countdown.targetEpochMs, nowMs)
    }

    GlassSurfaceCard(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(18.dp),
        accentBorderTint = palette.primary,
        sheenStrength = 1.2f
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(countdown.category.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = palette.primary)
                Text(countdown.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PastelSquircleIcon(
                icon = Icons.Rounded.HourglassTop,
                backgroundColor = palette.primary.copy(alpha = 0.14f),
                iconTint = palette.primary,
                size = 36.dp,
                iconSize = 18.dp
            )
        }
        Spacer(Modifier.height(14.dp))
        if (parts.isCompleted) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.inkMint, modifier = Modifier.size(18.dp))
                Text("Countdown Completed", style = MaterialTheme.typography.titleSmall, color = palette.inkMint)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountdownUnitBox(parts.days.toString().padStart(2, '0'), "DAYS", Modifier.weight(1f))
                CountdownUnitBox(parts.hours.toString().padStart(2, '0'), "HRS", Modifier.weight(1f))
                CountdownUnitBox(parts.minutes.toString().padStart(2, '0'), "MIN", Modifier.weight(1f))
                CountdownUnitBox(parts.seconds.toString().padStart(2, '0'), "SEC", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CountdownUnitBox(value: String, unit: String, modifier: Modifier = Modifier) {
    val palette = AppColors
    val unitShape = RoundedCornerShape(14.dp)
    Surface(
        shape = unitShape,
        color = if (palette.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.52f),
        border = glassBorderStroke(com.example.ui.theme.CardBorderStyle.HAIRLINE),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp)
        ) {
            AnimatedContent(
                targetState = value,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "cd_$unit"
            ) { target ->
                Text(
                    target,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}
