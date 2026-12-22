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
import com.example.data.model.AttributeType
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.FocusMode
import com.example.data.model.FocusSessionEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.ui.components.MinimalSegmentedTabs
import com.example.ui.viewmodel.FocusTimerState

@Composable
fun TrainingHubScreen(
    player: PlayerProfileEntity,
    routines: List<TrainingRoutineEntity>,
    trainingLogs: List<TrainingLogEntity>,
    dungeons: List<DungeonProgressEntity>,
    bosses: List<BossProgressEntity>,
    timerState: FocusTimerState,
    focusSessions: List<FocusSessionEntity>,
    onSaveRoutine: (TrainingRoutineEntity) -> Unit,
    onDeleteRoutine: (TrainingRoutineEntity) -> Unit,
    onLogTrainingSession: (TrainingRoutineEntity, Int) -> Unit,
    onSelectMode: (FocusMode) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onLabelChange: (String) -> Unit,
    onSelectAttribute: (AttributeType) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onStartBreak: () -> Unit,
    onFinishEarly: () -> Unit
) {
    var selectedSub by remember { mutableIntStateOf(0) } // 0=Routines, 1=Timer, 2=Dungeons, 3=Bosses

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalSegmentedTabs(
            tabs = listOf("Routines", "Focus", "Dungeons", "Bosses"),
            selectedIndex = selectedSub,
            onSelect = { selectedSub = it },
            scrollable = false,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        when (selectedSub) {
            0 -> TrainingRoutinesSection(
                routines = routines,
                logs = trainingLogs,
                onSaveRoutine = onSaveRoutine,
                onDeleteRoutine = onDeleteRoutine,
                onLogSession = onLogTrainingSession
            )
            1 -> LockInScreen(
                player = player,
                timerState = timerState,
                sessions = focusSessions,
                onSelectMode = onSelectMode,
                onCustomMinutesChange = onCustomMinutesChange,
                onLabelChange = onLabelChange,
                onSelectAttribute = onSelectAttribute,
                onToggleTimer = onToggleTimer,
                onResetTimer = onResetTimer,
                onStartBreak = onStartBreak,
                onFinishEarly = onFinishEarly
            )
            2 -> DungeonsSection(progressList = dungeons)
            3 -> BossesSection(progressList = bosses)
        }
    }
}
