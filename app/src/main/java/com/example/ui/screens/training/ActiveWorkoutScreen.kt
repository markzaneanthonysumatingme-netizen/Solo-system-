package com.example.ui.screens.training

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ActiveWorkoutSession
import com.example.data.model.CustomSet
import com.example.data.model.TrackingType
import com.example.data.model.WorkoutSessionRecord
import com.example.ui.components.AppProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MovementIllustration
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils
import kotlinx.coroutines.delay

/**
 * Full-screen Active Workout Session with live timers, set/rep tracker, rest timer,
 * left/right side tracking, breathing guidance, auto-save recovery, and completion summary.
 */
@Composable
fun ActiveWorkoutScreen(
    initialSession: ActiveWorkoutSession,
    onAutoSave: (ActiveWorkoutSession) -> Unit,
    onFinish: (WorkoutSessionRecord) -> Unit,
    onDiscard: () -> Unit
) {
    var session by remember(initialSession.sessionId) { mutableStateOf(initialSession) }
    var isPaused by remember { mutableStateOf(false) }
    var isResting by remember { mutableStateOf(false) }
    var restRemaining by remember { mutableIntStateOf(0) }
    var showEndConfirm by remember { mutableStateOf(false) }
    var summaryRecord by remember { mutableStateOf<WorkoutSessionRecord?>(null) }

    val exIdx = session.currentExerciseIndex.coerceIn(0, (session.exercises.size - 1).coerceAtLeast(0))
    val currentEx = session.exercises.getOrNull(exIdx)
    val currentState = session.states.getOrNull(exIdx)
    val currentSetTarget = currentEx?.sets?.getOrNull(currentState?.currentSetIndex ?: 0) ?: CustomSet()
    val isTimedMode = currentEx?.trackingType?.isTimed == true || currentEx?.trackingType == TrackingType.CARDIO_DISTANCE

    var holdRemaining by remember(exIdx, currentState?.side, currentEx?.id) {
        mutableIntStateOf(currentSetTarget.durationSec.coerceAtLeast(5))
    }

    // Track session elapsed + countdown timers accurately
    LaunchedEffect(isPaused, isResting, exIdx, currentState?.side, summaryRecord == null) {
        if (summaryRecord != null) return@LaunchedEffect
        while (!isPaused) {
            delay(1000L)
            session = session.copy(elapsedSeconds = session.elapsedSeconds + 1)
            if (isResting) {
                restRemaining = (restRemaining - 1).coerceAtLeast(0)
                if (restRemaining == 0) isResting = false
            } else if (isTimedMode && holdRemaining > 0) {
                holdRemaining -= 1
            }
            if (session.elapsedSeconds % 5 == 0) {
                onAutoSave(session)
            }
        }
    }

    fun buildSummary(status: String): WorkoutSessionRecord {
        val doneCount = session.states.count { it.isCompleted }
        val totalSets = session.states.sumOf { it.completedSets }
        val totalReps = session.states.sumOf { it.completedReps }
        val totalDist = session.exercises.indices.sumOf { i ->
            val st = session.states.getOrNull(i)
            val ex = session.exercises[i]
            if (st?.isCompleted == true && ex.trackingType == TrackingType.CARDIO_DISTANCE)
                (ex.sets.firstOrNull()?.distanceKm ?: 0f).toDouble()
            else 0.0
        }.toFloat()
        val now = System.currentTimeMillis()
        val summaries = session.exercises.mapIndexed { i, ex ->
            val st = session.states.getOrNull(i)
            val mark = if (st?.isCompleted == true) "Done:" else "Pending:"
            val detail = when {
                ex.trackingType.isStrength -> "${st?.completedSets ?: 0}/${ex.sets.size} sets · ${st?.completedReps ?: 0} reps"
                ex.trackingType == TrackingType.CARDIO_DISTANCE -> "${(ex.sets.firstOrNull()?.durationSec ?: 60) / 60}m · ${ex.sets.firstOrNull()?.distanceKm ?: 0f} km"
                else -> "${ex.sets.firstOrNull()?.durationSec ?: 45}s hold${if (ex.isLeftRight) " (L/R)" else ""}"
            }
            "$mark ${ex.name} — $detail"
        }
        return WorkoutSessionRecord(
            sessionId = session.sessionId,
            completedAt = now,
            epochDay = DateTimeUtils.localEpochDay(now),
            routineId = session.routineId,
            routineName = session.routineName,
            category = session.category,
            durationMinutes = (session.elapsedSeconds / 60).coerceAtLeast(1),
            durationSeconds = session.elapsedSeconds,
            exercisesCompleted = doneCount,
            totalExercises = session.exercises.size,
            totalSetsCompleted = totalSets,
            totalRepsCompleted = totalReps,
            totalVolumeKg = 0f,
            totalDistanceKm = totalDist,
            status = status,
            notes = session.notes,
            exerciseSummaries = summaries
        )
    }

    fun updateCurrentState(transform: (com.example.data.model.ActiveExerciseState) -> com.example.data.model.ActiveExerciseState) {
        val nextStates = session.states.toMutableList()
        if (exIdx in nextStates.indices) {
            nextStates[exIdx] = transform(nextStates[exIdx])
        }
        session = session.copy(states = nextStates)
        onAutoSave(session)
    }

    fun advanceOrFinish() {
        isResting = false
        if (exIdx < session.exercises.lastIndex) {
            session = session.copy(currentExerciseIndex = exIdx + 1)
            onAutoSave(session)
        } else {
            summaryRecord = buildSummary("Completed")
        }
    }

    BackHandler { showEndConfirm = true }

    summaryRecord?.let { rec ->
        WorkoutCompletionSummaryScreen(
            record = rec,
            onSaveToHistory = { notes ->
                onFinish(rec.copy(notes = notes.trim()))
            },
            onDiscard = onDiscard
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("active_workout_screen")
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { showEndConfirm = true }) {
                Icon(Icons.Rounded.Close, contentDescription = "End workout", tint = AppColors.textPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(session.routineName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary, maxLines = 1)
                val em = session.elapsedSeconds / 60
                val es = session.elapsedSeconds % 60
                Text(
                    "${session.category} · ${em.toString().padStart(2, '0')}:${es.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.primary
                )
            }
            TextButton(onClick = { isPaused = !isPaused }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(
                    if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPaused) "Resume" else "Pause",
                    tint = AppColors.primary
                )
            }
        }

        val overallProgress = ((exIdx + (if (currentState?.isCompleted == true) 1 else 0)).toFloat() / session.exercises.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Exercise ${exIdx + 1} of ${session.exercises.size}", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
            Text("${(overallProgress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
        }
        Spacer(Modifier.height(4.dp))
        AppProgressBar(overallProgress)
        Spacer(Modifier.height(14.dp))

        // Main scrollable focus card
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentEx != null && currentState != null) {
                MovementIllustration(currentEx.illustrationKey, size = 110.dp, tint = AppColors.primary)

                Text(
                    currentEx.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillBadge(currentEx.muscleGroup, AppColors.primary.copy(alpha = 0.14f), AppColors.primary)
                    GlassPillBadge(currentEx.trackingType.label, AppColors.secondaryBg.copy(alpha = 0.7f), AppColors.textSecondary)
                }

                // Rest timer banner OR active tracking area
                if (isResting) {
                    GlassSurfaceCard(accentBorderTint = AppColors.inkMint) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("REST TIMER", style = MaterialTheme.typography.labelMedium, color = AppColors.inkMint)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${(restRemaining / 60).toString().padStart(2, '0')}:${(restRemaining % 60).toString().padStart(2, '0')}",
                                fontSize = 48.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.textPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { isResting = false }, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Skip Rest")
                            }
                        }
                    }
                } else if (isTimedMode) {
                    GlassSurfaceCard {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (currentEx.isLeftRight) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MinimalChip(
                                        if (currentState.leftDone) "Left Done" else "Left Side",
                                        currentState.side == "LEFT" || currentState.side == "BOTH",
                                        { updateCurrentState { it.copy(side = "LEFT") } },
                                        Modifier.weight(1f)
                                    )
                                    MinimalChip(
                                        if (currentState.rightDone) "Right Done" else "Right Side",
                                        currentState.side == "RIGHT",
                                        { updateCurrentState { it.copy(side = "RIGHT") } },
                                        Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            Text(
                                "${(holdRemaining / 60).toString().padStart(2, '0')}:${(holdRemaining % 60).toString().padStart(2, '0')}",
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.textPrimary
                            )
                            Text(
                                if (isPaused) "Paused" else if (holdRemaining == 0) "Target reached!" else "Hold smoothly",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (holdRemaining == 0) AppColors.inkMint else AppColors.textMuted
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { isPaused = !isPaused },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPaused) "Resume" else "Pause")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (currentEx.isLeftRight && !currentState.rightDone && currentState.side != "RIGHT") {
                                            updateCurrentState { it.copy(leftDone = true, side = "RIGHT", completedDurationSec = it.completedDurationSec + currentSetTarget.durationSec) }
                                        } else {
                                            updateCurrentState {
                                                it.copy(
                                                    leftDone = true, rightDone = true,
                                                    completedSets = 1,
                                                    completedDurationSec = it.completedDurationSec + currentSetTarget.durationSec,
                                                    isCompleted = true
                                                )
                                            }
                                            advanceOrFinish()
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (currentEx.isLeftRight && currentState.side != "RIGHT" && !currentState.rightDone) "Switch Side" else "Done")
                                }
                            }
                        }
                    }
                } else {
                    // Strength / Calisthenics set tracker
                    GlassSurfaceCard {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "SET ${(currentState.currentSetIndex + 1).coerceAtMost(currentEx.sets.size)} OF ${currentEx.sets.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppColors.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${currentSetTarget.reps} reps",
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.textPrimary
                            )
                            Text(
                                "Rest ${currentEx.restSeconds}s between sets",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textMuted
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val nextSet = currentState.currentSetIndex + 1
                                    val doneSets = currentState.completedSets + 1
                                    val doneReps = currentState.completedReps + currentSetTarget.reps
                                    if (nextSet < currentEx.sets.size) {
                                        updateCurrentState {
                                            it.copy(currentSetIndex = nextSet, completedSets = doneSets, completedReps = doneReps)
                                        }
                                        if (currentEx.restSeconds > 0) {
                                            restRemaining = currentEx.restSeconds
                                            isResting = true
                                        }
                                    } else {
                                        updateCurrentState {
                                            it.copy(completedSets = doneSets, completedReps = doneReps, isCompleted = true)
                                        }
                                        advanceOrFinish()
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (currentState.currentSetIndex + 1 < currentEx.sets.size) "Complete Set"
                                    else "Complete Exercise"
                                )
                            }
                        }
                    }
                }

                // Instructions & breathing cues
                if (currentEx.instructions.isNotBlank() || currentEx.breathingCue.isNotBlank()) {
                    GlassSurfaceCard(padding = PaddingValues(14.dp)) {
                        if (currentEx.instructions.isNotBlank()) {
                            Text("Instructions", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                            Spacer(Modifier.height(2.dp))
                            Text(currentEx.instructions, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                        }
                        if (currentEx.breathingCue.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Breathing: ${currentEx.breathingCue}", style = MaterialTheme.typography.bodySmall, color = AppColors.primary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        // Bottom nav controls: Prev / Complete / Next
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    isResting = false
                    if (exIdx > 0) session = session.copy(currentExerciseIndex = exIdx - 1)
                },
                enabled = exIdx > 0,
                shape = RoundedCornerShape(50),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous", modifier = Modifier.size(18.dp))
            }
            OutlinedButton(
                onClick = {
                    updateCurrentState { it.copy(isCompleted = true, completedSets = it.completedSets.coerceAtLeast(1)) }
                    advanceOrFinish()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (exIdx == session.exercises.lastIndex) "Finish" else "Next")
            }
            OutlinedButton(
                onClick = { summaryRecord = buildSummary("Completed") },
                shape = RoundedCornerShape(50),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("End")
            }
        }
    }

    if (showEndConfirm) {
        ConfirmDeleteDialog(
            title = "End Workout?",
            message = "Save your completed progress to history, or discard this session?",
            confirmLabel = "Finish & Review",
            onConfirm = {
                showEndConfirm = false
                summaryRecord = buildSummary(if (session.states.any { it.isCompleted }) "Partial" else "Ended Early")
            },
            onDismiss = { showEndConfirm = false }
        )
    }
}

@Composable
private fun WorkoutCompletionSummaryScreen(
    record: WorkoutSessionRecord,
    onSaveToHistory: (notes: String) -> Unit,
    onDiscard: () -> Unit
) {
    var notes by remember { mutableStateOf(record.notes) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppColors.inkMint, modifier = Modifier.size(56.dp))
        Text("Session Complete", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = AppColors.textPrimary)
        Text("${record.routineName} · ${DateTimeUtils.formatDate(record.epochDay)}", style = MaterialTheme.typography.bodyMedium, color = AppColors.textSecondary)

        GlassSurfaceCard {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                SummaryStat("Duration", "${record.durationMinutes} min")
                SummaryStat("Exercises", "${record.exercisesCompleted}/${record.totalExercises}")
                if (record.totalSetsCompleted > 0) {
                    SummaryStat("Sets", "${record.totalSetsCompleted}")
                }
            }
            if (record.totalRepsCompleted > 0 || record.totalDistanceKm > 0f) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    if (record.totalRepsCompleted > 0) SummaryStat("Reps", "${record.totalRepsCompleted}")
                    if (record.totalDistanceKm > 0f) SummaryStat("Distance", "${record.totalDistanceKm} km")
                    SummaryStat("Status", record.status)
                }
            }
        }

        GlassSurfaceCard {
            Text("Exercises", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
            Spacer(Modifier.height(6.dp))
            record.exerciseSummaries.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, modifier = Modifier.padding(vertical = 2.dp))
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Personal notes (how did it feel?)") },
            colors = glassOutlinedFieldColors(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onSaveToHistory(notes) },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_workout_summary_button")
        ) {
            Text("Save to History")
        }
        TextButton(onClick = onDiscard, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Discard Session", color = AppColors.textMuted)
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AppColors.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
    }
}
