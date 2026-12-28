package com.example.ui.screens.training

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CustomExercise
import com.example.data.model.CustomSet
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.TrackingType
import com.example.data.model.TrainingCategory
import com.example.data.model.TrainingJsonCodec
import com.example.data.model.TrainingRoutineEntity
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors

@Composable
fun WorkoutCreatorDialog(
    initialRoutine: TrainingRoutineEntity? = null,
    defaultCategory: String = "Strength",
    customExercises: List<ExerciseLibraryItem>,
    favoriteExerciseIds: Set<String>,
    onToggleFavoriteExercise: (String) -> Unit,
    onSaveCustomExercise: (ExerciseLibraryItem) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    onSave: (TrainingRoutineEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialRoutine?.name ?: "") }
    var category by remember { mutableStateOf(initialRoutine?.category ?: defaultCategory) }
    var notes by remember { mutableStateOf(initialRoutine?.notes ?: "") }
    var exercises by remember {
        mutableStateOf(
            if (initialRoutine != null) TrainingJsonCodec.decodeExercises(initialRoutine.exercisesJson, initialRoutine)
            else emptyList()
        )
    }
    var showPicker by remember { mutableStateOf(false) }

    val estDurationMin = remember(exercises) {
        if (exercises.isEmpty()) 15
        else {
            val totalSec = exercises.sumOf { ex ->
                val setWork = ex.sets.sumOf { s ->
                    when {
                        ex.trackingType == TrackingType.CARDIO_DISTANCE -> s.durationSec
                        ex.trackingType.isTimed -> s.durationSec * (if (ex.isLeftRight) 2 else 1)
                        else -> (s.reps * 4).coerceAtLeast(25)
                    }
                }
                val rest = (ex.sets.size * ex.restSeconds).coerceAtLeast(0)
                setWork + rest
            }
            (totalSec / 60).coerceIn(3, 180)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (initialRoutine == null) "Create Routine" else "Edit Routine",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.textPrimary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine name") },
                    singleLine = true,
                    colors = glassOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrainingCategory.entries.forEach { c ->
                        MinimalChip(c.label, category.equals(c.label, true), { category = c.label })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Routine notes (optional)") },
                    colors = glassOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Exercises (${exercises.size}) · ~$estDurationMin min",
                        style = MaterialTheme.typography.titleSmall,
                        color = AppColors.textPrimary
                    )
                    OutlinedButton(
                        onClick = { showPicker = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                if (exercises.isEmpty()) {
                    GlassSurfaceCard(padding = PaddingValues(14.dp)) {
                        Text(
                            "Tap Add to pick exercises, stretches, yoga poses, or mobility drills from the library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textMuted
                        )
                    }
                } else {
                    exercises.forEachIndexed { idx, ex ->
                        EditableExerciseCard(
                            exercise = ex,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < exercises.lastIndex,
                            onMoveUp = {
                                val m = exercises.toMutableList()
                                val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                exercises = m
                            },
                            onMoveDown = {
                                val m = exercises.toMutableList()
                                val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                exercises = m
                            },
                            onUpdate = { updated ->
                                val m = exercises.toMutableList()
                                m[idx] = updated
                                exercises = m
                            },
                            onRemove = {
                                exercises = exercises.filterIndexed { i, _ -> i != idx }
                            }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val totalSets = exercises.sumOf { it.sets.size }.coerceAtLeast(1)
                            val firstReps = exercises.firstOrNull()?.sets?.firstOrNull()?.reps ?: 10
                            val firstRest = exercises.firstOrNull()?.restSeconds ?: 60
                            val entity = (initialRoutine ?: TrainingRoutineEntity(name = name.trim())).copy(
                                name = name.trim(),
                                category = category,
                                exercisesText = exercises.joinToString(", ") { it.name },
                                exercisesJson = TrainingJsonCodec.encodeExercises(exercises),
                                sets = totalSets,
                                reps = firstReps,
                                durationMinutes = estDurationMin,
                                restSeconds = firstRest,
                                notes = notes.trim()
                            )
                            onSave(entity)
                        },
                        enabled = name.isNotBlank() && exercises.isNotEmpty(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Save Routine")
                    }
                }
            }
        }
    }

    if (showPicker) {
        ExerciseLibraryDialog(
            customExercises = customExercises,
            favoriteIds = favoriteExerciseIds,
            onToggleFavorite = onToggleFavoriteExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onDeleteCustomExercise = onDeleteCustomExercise,
            pickMode = true,
            onPickExercise = { picked ->
                exercises = exercises + picked.toCustomExercise()
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
private fun EditableExerciseCard(
    exercise: CustomExercise,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onUpdate: (CustomExercise) -> Unit,
    onRemove: () -> Unit
) {
    val firstSet = exercise.sets.firstOrNull() ?: CustomSet()
    GlassSurfaceCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                Text("${exercise.trackingType.label}${if (exercise.isLeftRight) " · L/R" else ""}", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
            }
            if (canMoveUp) {
                IconButton(onClick = onMoveUp) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                }
            }
            if (canMoveDown) {
                IconButton(onClick = onMoveDown) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove exercise", tint = AppColors.danger, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(6.dp))

        // Only display relevant tracking controls per format!
        when {
            exercise.trackingType.isStrength -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StepperField("Sets", exercise.sets.size, Modifier.weight(1f),
                        onDec = { if (exercise.sets.size > 1) onUpdate(exercise.copy(sets = exercise.sets.dropLast(1))) },
                        onInc = { if (exercise.sets.size < 10) onUpdate(exercise.copy(sets = exercise.sets + firstSet.copy(id = java.util.UUID.randomUUID().toString()))) }
                    )
                    StepperField("Reps", firstSet.reps, Modifier.weight(1f),
                        onDec = { val r = (firstSet.reps - 1).coerceAtLeast(1); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(reps = r) })) },
                        onInc = { val r = (firstSet.reps + 1).coerceAtMost(100); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(reps = r) })) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                StepperField("Rest (s)", exercise.restSeconds, Modifier.fillMaxWidth(),
                    onDec = { onUpdate(exercise.copy(restSeconds = (exercise.restSeconds - 15).coerceAtLeast(0))) },
                    onInc = { onUpdate(exercise.copy(restSeconds = (exercise.restSeconds + 15).coerceAtMost(300))) }
                )
            }
            exercise.trackingType == TrackingType.CARDIO_DISTANCE -> {
                val mins = (firstSet.durationSec / 60).coerceAtLeast(1)
                val km = firstSet.distanceKm
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepperField("Min", mins, Modifier.weight(1f),
                        onDec = { val sec = ((mins - 5).coerceAtLeast(5)) * 60; onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(durationSec = sec) })) },
                        onInc = { val sec = ((mins + 5).coerceAtMost(180)) * 60; onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(durationSec = sec) })) }
                    )
                    StepperField("km", km.toInt().coerceAtLeast(1), Modifier.weight(1f),
                        onDec = { val d = (km - 0.5f).coerceAtLeast(0.5f); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(distanceKm = d) })) },
                        onInc = { val d = (km + 0.5f).coerceAtMost(100f); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(distanceKm = d) })) }
                    )
                }
            }
            else -> {
                // Timed hold / Stretch / Yoga / Mobility
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepperField("Hold (s)", firstSet.durationSec, Modifier.weight(1f),
                        onDec = { val s = (firstSet.durationSec - 15).coerceAtLeast(15); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(durationSec = s) })) },
                        onInc = { val s = (firstSet.durationSec + 15).coerceAtMost(600); onUpdate(exercise.copy(sets = exercise.sets.map { it.copy(durationSec = s) })) }
                    )
                    StepperField("Rest (s)", exercise.restSeconds, Modifier.weight(1f),
                        onDec = { onUpdate(exercise.copy(restSeconds = (exercise.restSeconds - 5).coerceAtLeast(0))) },
                        onInc = { onUpdate(exercise.copy(restSeconds = (exercise.restSeconds + 5).coerceAtMost(180))) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("$label: $value", style = MaterialTheme.typography.bodySmall, color = AppColors.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(
                onClick = onDec,
                contentPadding = PaddingValues(horizontal = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("−") }
            OutlinedButton(
                onClick = onInc,
                contentPadding = PaddingValues(horizontal = 10.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("+") }
        }
    }
}
