package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RpgCatalogs
import com.example.data.model.AchievementEntity
import com.example.data.model.HabitEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestEntity
import com.example.data.model.TrainingLogEntity
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HoloPanel
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.RankBadge
import com.example.ui.theme.SoloColors

@Composable
fun HomeScreen(
    player: PlayerProfileEntity,
    habits: List<HabitEntity>,
    quests: List<QuestEntity>,
    trainingLogs: List<TrainingLogEntity>,
    achievements: List<AchievementEntity>,
    equippedAuraId: String?,
    onQuickCreateHabit: () -> Unit,
    onQuickCreateTask: () -> Unit,
    onQuickCreateQuest: () -> Unit,
    onQuickStartTraining: () -> Unit,
    onCompleteHabit: (HabitEntity) -> Unit,
    onCompleteQuest: (QuestEntity) -> Unit,
    onOpenQuestsTab: () -> Unit,
    onOpenProfileTab: () -> Unit,
    onOpenAvatarPicker: () -> Unit
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    val expNeed = ProgressionCalculator.expRequiredForLevel(player.level)
    val expProgress = (player.currentExp.toFloat() / expNeed.toFloat()).coerceIn(0f, 1f)
    val evoStage = RpgCatalogs.evolutionStages.firstOrNull { it.stage == player.evolutionStage }
        ?: RpgCatalogs.evolutionStages.first()

    val activeHabits = habits.filter { !it.isPaused }
    val activeQuests = quests.filter { !it.isCompleted && !it.isRecoveryQuest }
    val recoveryCount = quests.count { it.isRecoveryQuest && !it.isCompleted }
    val todayTrainingMins = trainingLogs.filter { it.epochDay == today }.sumOf { it.durationMinutes }
    val recentAchievement = achievements.filter { it.isUnlocked }.maxByOrNull { it.unlockedAt ?: 0L }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimalist Player Command Header
        item {
            HoloPanel(accentColor = palette.primary, contentPadding = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatar(
                            player = player,
                            size = 54.dp,
                            showEditBadge = false,
                            ringColor = palette.primary,
                            onClick = onOpenAvatarPicker,
                            modifier = Modifier.testTag("home_avatar_button")
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${evoStage.name} · ${player.gold}G",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            RankBadge(rank = player.rank, onDarkSurface = true)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "LV ${player.level}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "EXP ${player.currentExp} / $expNeed",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${(expProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    GlowingProgressBar(
                        progress = expProgress,
                        startColor = palette.primary,
                        endColor = palette.secondary,
                        height = 8.dp
                    )
                }
            }
        }

        // Quick Actions (Create Habit, Task, Quest, Start Training)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile("Habit", Icons.Rounded.Add, palette.primary, onQuickCreateHabit, Modifier.weight(1f).testTag("quick_add_habit"))
                QuickActionTile("Task", Icons.Rounded.TaskAlt, palette.primary, onQuickCreateTask, Modifier.weight(1f).testTag("quick_add_task"))
                QuickActionTile("Quest", Icons.Rounded.Add, palette.secondary, onQuickCreateQuest, Modifier.weight(1f).testTag("quick_add_quest"))
                QuickActionTile("Train", Icons.Rounded.FitnessCenter, palette.secondary, onQuickStartTraining, Modifier.weight(1f).testTag("quick_start_training"))
            }
        }

        // Compact Metrics Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeMetricTile(
                    label = "Streak",
                    value = "${player.streakDays}d",
                    icon = Icons.Rounded.LocalFireDepartment,
                    accent = palette.primary,
                    modifier = Modifier.weight(1f)
                )
                HomeMetricTile(
                    label = "Training Today",
                    value = "${todayTrainingMins}m",
                    icon = Icons.Rounded.FitnessCenter,
                    accent = palette.secondary,
                    modifier = Modifier.weight(1f)
                )
                HomeMetricTile(
                    label = "Active Quests",
                    value = "${activeQuests.size}",
                    icon = Icons.Rounded.TaskAlt,
                    accent = palette.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recovery banner if active
        if (player.penaltyActive && recoveryCount > 0) {
            item {
                Surface(
                    onClick = onOpenQuestsTab,
                    color = palette.danger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = palette.danger)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Recovery Mode Active", style = MaterialTheme.typography.titleMedium, color = palette.danger)
                            Text("$recoveryCount recovery step(s) waiting in Quests", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // Today's Habits Snapshot
        item {
            SectionTitleRow(
                title = "Today's Habits",
                actionLabel = if (activeHabits.isEmpty()) "Create" else "View All",
                onAction = if (activeHabits.isEmpty()) onQuickCreateHabit else onOpenQuestsTab
            )
        }
        if (activeHabits.isEmpty()) {
            item {
                EmptyHintCard(
                    text = "No personal habits yet. Create habits that fit your routine — SYSTEM never adds them automatically.",
                    onClick = onQuickCreateHabit
                )
            }
        } else {
            items(activeHabits.take(3), key = { "h_${it.id}" }) { habit ->
                val doneToday = habit.lastCompletedEpochDay == today
                Surface(
                    onClick = { if (!doneToday) onCompleteHabit(habit) },
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (doneToday) "Completed" else "Mark complete",
                            tint = if (doneToday) palette.success else palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.name, style = MaterialTheme.typography.titleMedium, color = if (doneToday) palette.textSecondary else palette.textPrimary)
                            Text("${habit.currentStreak}d streak · +${habit.expReward} EXP · ${habit.attributeCode}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // Active Quests Snapshot
        item {
            SectionTitleRow(
                title = "Active Quests",
                actionLabel = "View All",
                onAction = onOpenQuestsTab
            )
        }
        if (activeQuests.isEmpty()) {
            item {
                EmptyHintCard(
                    text = "All caught up! Create a custom quest whenever you're ready.",
                    onClick = onQuickCreateQuest
                )
            }
        } else {
            items(activeQuests.take(3), key = { "q_${it.id}" }) { quest ->
                Surface(
                    onClick = { onCompleteQuest(quest) },
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = "Complete quest", tint = palette.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(quest.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("${quest.categoryEnum.displayName} · +${quest.expReward} EXP · ${quest.primaryAttribute}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Text("Clear", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                }
            }
        }

        // Recent Achievement
        if (recentAchievement != null) {
            item {
                Surface(
                    onClick = onOpenProfileTab,
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Latest Achievement", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                            Text(recentAchievement.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Surface(
        onClick = onClick,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(64.dp)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun HomeMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun SectionTitleRow(title: String, actionLabel: String, onAction: () -> Unit) {
    val palette = SoloColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
        TextButton(onClick = onAction, modifier = Modifier.height(48.dp)) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = palette.primary)
        }
    }
}

@Composable
private fun EmptyHintCard(text: String, onClick: () -> Unit) {
    val palette = SoloColors
    Surface(
        onClick = onClick,
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.padding(14.dp)
        )
    }
}
