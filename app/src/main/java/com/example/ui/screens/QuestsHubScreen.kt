package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.QuestTemplate
import com.example.data.model.AttributeType
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.QuestEntity
import com.example.data.model.TaskEntity
import com.example.ui.components.MinimalSegmentedTabs

@Composable
fun QuestsHubScreen(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    tasks: List<TaskEntity>,
    initialSubTab: Int = 0, // 0=Quests, 1=Habits, 2=Tasks
    triggerCreateHabit: Boolean = false,
    triggerCreateTask: Boolean = false,
    onConsumeQuickTriggers: () -> Unit = {},
    onCompleteQuest: (QuestEntity) -> Unit,
    onIncrementQuest: (QuestEntity, Int) -> Unit,
    onDeleteQuest: (QuestEntity) -> Unit,
    onCreateQuest: (String, String, QuestCategory, QuestDifficulty, AttributeType, Int) -> Unit,
    onEditQuest: (QuestEntity, String, String, QuestCategory, QuestDifficulty, AttributeType, Int) -> Unit,
    onAddTemplate: (QuestTemplate) -> Unit,
    onTriggerPenaltyRecovery: () -> Unit,
    onSaveHabit: (HabitEntity) -> Unit,
    onCompleteHabit: (HabitEntity) -> Unit,
    onToggleHabitPause: (HabitEntity) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    onCompleteTask: (TaskEntity) -> Unit,
    onArchiveTask: (TaskEntity, Boolean) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    var selectedSub by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalSegmentedTabs(
            tabs = listOf("Quests", "Habits", "Tasks"),
            selectedIndex = selectedSub,
            onSelect = { selectedSub = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        when (selectedSub) {
            0 -> QuestsScreen(
                player = player,
                quests = quests,
                onCompleteQuest = onCompleteQuest,
                onIncrementQuest = onIncrementQuest,
                onDeleteQuest = onDeleteQuest,
                onCreateQuest = onCreateQuest,
                onEditQuest = onEditQuest,
                onAddTemplate = onAddTemplate,
                onTriggerPenaltyRecovery = onTriggerPenaltyRecovery
            )
            1 -> HabitsSection(
                habits = habits,
                habitLogs = habitLogs,
                openCreateDialog = triggerCreateHabit,
                onCreateDialogConsumed = onConsumeQuickTriggers,
                onSaveHabit = onSaveHabit,
                onCompleteHabit = onCompleteHabit,
                onTogglePause = onToggleHabitPause,
                onDeleteHabit = onDeleteHabit
            )
            2 -> TasksSection(
                tasks = tasks,
                openCreateDialog = triggerCreateTask,
                onCreateDialogConsumed = onConsumeQuickTriggers,
                onSaveTask = onSaveTask,
                onCompleteTask = onCompleteTask,
                onArchiveTask = onArchiveTask,
                onDeleteTask = onDeleteTask
            )
        }
    }
}
