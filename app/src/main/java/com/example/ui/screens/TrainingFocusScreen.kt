package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ActiveExerciseState
import com.example.data.model.ActiveWorkoutSession
import com.example.data.model.CustomExercise
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.FocusSessionEntity
import com.example.data.model.RoutineTemplate
import com.example.data.model.TrainingCategory
import com.example.data.model.TrainingJsonCodec
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.data.model.TrainingTab
import com.example.data.model.WorkoutScheduleItem
import com.example.data.model.WorkoutSessionRecord
import com.example.data.repository.TrainingCatalog
import com.example.ui.components.AppProgressBar
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.TimeSelectorField
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.screens.training.ActiveWorkoutScreen
import com.example.ui.screens.training.ExerciseLibraryDialog
import com.example.ui.screens.training.RoutineScheduleDialog
import com.example.ui.screens.training.TrainingHistoryTab
import com.example.ui.screens.training.TrainingMovementTab
import com.example.ui.screens.training.TrainingOverviewTab
import com.example.ui.screens.training.TrainingWorkoutsTab
import com.example.ui.screens.training.WorkoutCreatorDialog
import com.example.ui.theme.AppColors
import com.example.ui.viewmodel.FocusTimerState
import com.example.util.DateTimeUtils

/**
 * Complete Training & Focus coordinator hosting the 6 requested main navigation tabs:
 * 1. Overview   2. Workouts   3. Stretching   4. Yoga   5. Mobility   6. History
 * Plus instant access to the existing Focus Timer, Exercise Library, Routine Creator/Editor,
 * Routine Scheduling (with circular clock time picker), Active Workout Screen,
 * and Completion Summary with crash-recovery auto-save and duplicate prevention.
 */
@Composable
fun TrainingFocusScreen(
    timerState: FocusTimerState,
    focusSessions: List<FocusSessionEntity>,
    routines: List<TrainingRoutineEntity>,
    trainingLogs: List<TrainingLogEntity>,
    customExercises: List<ExerciseLibraryItem> = emptyList(),
    favoriteExerciseIds: Set<String> = emptySet(),
    favoriteRoutineIds: Set<String> = emptySet(),
    schedules: List<WorkoutScheduleItem> = emptyList(),
    recoverableSession: ActiveWorkoutSession? = null,
    sessionRecords: List<WorkoutSessionRecord> = emptyList(),
    focusReminderEnabled: Boolean = false,
    focusReminderHour: Int = 14,
    focusReminderMinute: Int = 0,
    onUpdateFocusReminder: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onSetFocusMinutes: (Int) -> Unit,
    onSetFocusLabel: (String) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onFinishFocusEarly: () -> Unit,
    onSaveRoutine: (TrainingRoutineEntity) -> Unit,
    onDuplicateRoutine: (TrainingRoutineEntity) -> Unit = {},
    onDeleteRoutine: (TrainingRoutineEntity) -> Unit,
    onToggleFavoriteRoutine: (Long) -> Unit = {},
    onSaveCustomExercise: (ExerciseLibraryItem) -> Unit = {},
    onDeleteCustomExercise: (String) -> Unit = {},
    onToggleFavoriteExercise: (String) -> Unit = {},
    onSaveSchedule: (WorkoutScheduleItem) -> Unit = {},
    onDeleteSchedule: (WorkoutScheduleItem) -> Unit = {},
    onAutoSaveSession: (ActiveWorkoutSession) -> Unit = {},
    onDiscardActiveSession: () -> Unit = {},
    onCompleteWorkoutSession: (WorkoutSessionRecord) -> Unit = {},
    onLogWorkout: (TrainingRoutineEntity, Int, Int, Float, String) -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(TrainingTab.OVERVIEW) }
    var workoutCategoryFilter by remember { mutableStateOf("All") }
    var activeWorkout by remember { mutableStateOf<ActiveWorkoutSession?>(null) }

    var showFocusDialog by remember { mutableStateOf(false) }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var schedulingRoutine by remember { mutableStateOf<TrainingRoutineEntity?>(null) }

    var showCreatorDialog by remember { mutableStateOf(false) }
    var creatorDefaultCategory by remember { mutableStateOf("Strength") }
    var editingRoutine by remember { mutableStateOf<TrainingRoutineEntity?>(null) }
    var deletingRoutine by remember { mutableStateOf<TrainingRoutineEntity?>(null) }

    fun launchSession(routineId: Long, name: String, category: String, exercises: List<CustomExercise>) {
        if (exercises.isEmpty()) return
        val session = ActiveWorkoutSession(
            routineId = routineId,
            routineName = name,
            category = category,
            exercises = exercises,
            states = exercises.indices.map { idx ->
                ActiveExerciseState(
                    exerciseIndex = idx,
                    side = if (exercises[idx].isLeftRight) "LEFT" else "BOTH"
                )
            }
        )
        activeWorkout = session
        onAutoSaveSession(session)
    }

    fun startRoutine(r: TrainingRoutineEntity) {
        val decoded = TrainingJsonCodec.decodeExercises(r.exercisesJson, r)
        if (decoded.isNotEmpty()) {
            launchSession(r.id, r.name, r.category, decoded)
        } else {
            val fallback = CustomExercise(
                name = r.name,
                category = r.category,
                muscleGroup = r.category,
                illustrationKey = TrainingCategory.fromLabel(r.category).illustrationKey
            )
            launchSession(r.id, r.name, r.category, listOf(fallback))
        }
    }

    fun startTemplate(tpl: RoutineTemplate) {
        val exs = tpl.exerciseIds.mapNotNull { id -> TrainingCatalog.findExercise(id, customExercises)?.toCustomExercise() }
        launchSession(0L, tpl.name, tpl.category, exs)
    }

    fun saveTemplateAsRoutine(tpl: RoutineTemplate) {
        val exs = tpl.exerciseIds.mapNotNull { id -> TrainingCatalog.findExercise(id, customExercises)?.toCustomExercise() }
        onSaveRoutine(
            TrainingRoutineEntity(
                name = tpl.name,
                category = tpl.category,
                exercisesText = exs.joinToString(", ") { it.name },
                exercisesJson = TrainingJsonCodec.encodeExercises(exs),
                sets = exs.sumOf { it.sets.size }.coerceAtLeast(1),
                durationMinutes = tpl.durationMinutes,
                notes = tpl.description
            )
        )
    }

    // Active workout takes over full screen for distraction-free guidance
    activeWorkout?.let { session ->
        ActiveWorkoutScreen(
            initialSession = session,
            onAutoSave = { updated ->
                activeWorkout = updated
                onAutoSaveSession(updated)
            },
            onFinish = { record ->
                onCompleteWorkoutSession(record)
                activeWorkout = null
                selectedTab = TrainingTab.HISTORY
            },
            onDiscard = {
                onDiscardActiveSession()
                activeWorkout = null
            }
        )
        return
    }

    BackHandler {
        if (selectedTab != TrainingTab.OVERVIEW) selectedTab = TrainingTab.OVERVIEW
        else onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("training_screen")
    ) {
        MinimalTopBar(
            title = "Training & Focus",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { schedulingRoutine = null; showScheduleDialog = true }) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "Workout schedules", tint = AppColors.textPrimary)
                }
                IconButton(onClick = { showFocusDialog = true }, modifier = Modifier.testTag("focus_timer_topbar_button")) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "Focus timer",
                        tint = if (timerState.isRunning) AppColors.primary else AppColors.textPrimary
                    )
                }
            }
        )

        // Six Main Navigation Tabs: Overview, Workouts, Stretching, Yoga, Mobility, History
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrainingTab.entries.forEach { tab ->
                MinimalChip(
                    label = tab.label,
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                TrainingTab.OVERVIEW -> TrainingOverviewTab(
                    routines = routines,
                    trainingLogs = trainingLogs,
                    favoriteRoutineIds = favoriteRoutineIds,
                    schedules = schedules,
                    recoverableSession = recoverableSession,
                    onResumeSession = { recoverableSession?.let { activeWorkout = it } },
                    onDiscardSession = onDiscardActiveSession,
                    onQuickStartRoutine = ::startRoutine,
                    onStartTemplate = ::startTemplate,
                    onOpenLibrary = { showLibraryDialog = true },
                    onOpenHistory = { selectedTab = TrainingTab.HISTORY },
                    onOpenWorkouts = { selectedTab = TrainingTab.WORKOUTS },
                    onOpenSchedule = { schedulingRoutine = null; showScheduleDialog = true },
                    onOpenFocusTimer = { showFocusDialog = true },
                    onSelectCategory = { cat ->
                        when (cat) {
                            TrainingCategory.STRETCHING -> selectedTab = TrainingTab.STRETCHING
                            TrainingCategory.YOGA -> selectedTab = TrainingTab.YOGA
                            TrainingCategory.MOBILITY -> selectedTab = TrainingTab.MOBILITY
                            else -> {
                                workoutCategoryFilter = cat.label
                                selectedTab = TrainingTab.WORKOUTS
                            }
                        }
                    }
                )
                TrainingTab.WORKOUTS -> TrainingWorkoutsTab(
                    routines = routines,
                    favoriteRoutineIds = favoriteRoutineIds,
                    selectedCategoryFilter = workoutCategoryFilter,
                    onSelectCategoryFilter = { workoutCategoryFilter = it },
                    onCreateRoutine = { editingRoutine = null; creatorDefaultCategory = if (workoutCategoryFilter == "All") "Strength" else workoutCategoryFilter; showCreatorDialog = true },
                    onOpenLibrary = { showLibraryDialog = true },
                    onStartRoutine = ::startRoutine,
                    onStartTemplate = ::startTemplate,
                    onSaveTemplateAsRoutine = ::saveTemplateAsRoutine,
                    onEditRoutine = { editingRoutine = it; showCreatorDialog = true },
                    onDuplicateRoutine = onDuplicateRoutine,
                    onDeleteRoutine = { deletingRoutine = it },
                    onToggleFavoriteRoutine = onToggleFavoriteRoutine,
                    onScheduleRoutine = { schedulingRoutine = it; showScheduleDialog = true }
                )
                TrainingTab.STRETCHING -> TrainingMovementTab(
                    domainCategory = "Stretching",
                    subCategories = TrainingCatalog.stretchingCategories,
                    illustrationKey = "stretch",
                    customExercises = customExercises,
                    customRoutines = routines,
                    favoriteExerciseIds = favoriteExerciseIds,
                    onToggleFavoriteExercise = onToggleFavoriteExercise,
                    onStartExerciseSequence = { title, cat, items ->
                        launchSession(0L, title, cat, items.map { it.toCustomExercise() })
                    },
                    onStartTemplate = ::startTemplate,
                    onStartRoutine = ::startRoutine,
                    onCreateCustomRoutine = { cat ->
                        editingRoutine = null; creatorDefaultCategory = cat; showCreatorDialog = true
                    }
                )
                TrainingTab.YOGA -> TrainingMovementTab(
                    domainCategory = "Yoga",
                    subCategories = TrainingCatalog.yogaCategories,
                    illustrationKey = "yoga",
                    customExercises = customExercises,
                    customRoutines = routines,
                    favoriteExerciseIds = favoriteExerciseIds,
                    onToggleFavoriteExercise = onToggleFavoriteExercise,
                    onStartExerciseSequence = { title, cat, items ->
                        launchSession(0L, title, cat, items.map { it.toCustomExercise() })
                    },
                    onStartTemplate = ::startTemplate,
                    onStartRoutine = ::startRoutine,
                    onCreateCustomRoutine = { cat ->
                        editingRoutine = null; creatorDefaultCategory = cat; showCreatorDialog = true
                    }
                )
                TrainingTab.MOBILITY -> TrainingMovementTab(
                    domainCategory = "Mobility",
                    subCategories = TrainingCatalog.mobilityCategories,
                    illustrationKey = "mobility",
                    customExercises = customExercises,
                    customRoutines = routines,
                    favoriteExerciseIds = favoriteExerciseIds,
                    onToggleFavoriteExercise = onToggleFavoriteExercise,
                    onStartExerciseSequence = { title, cat, items ->
                        launchSession(0L, title, cat, items.map { it.toCustomExercise() })
                    },
                    onStartTemplate = ::startTemplate,
                    onStartRoutine = ::startRoutine,
                    onCreateCustomRoutine = { cat ->
                        editingRoutine = null; creatorDefaultCategory = cat; showCreatorDialog = true
                    }
                )
                TrainingTab.HISTORY -> TrainingHistoryTab(
                    trainingLogs = trainingLogs,
                    sessionRecords = sessionRecords
                )
            }
        }
    }

    // Focus Timer Dialog (preserves existing Focus Timer completely!)
    if (showFocusDialog) {
        FocusTimerDialog(
            timerState = timerState,
            focusSessions = focusSessions,
            focusReminderEnabled = focusReminderEnabled,
            focusReminderHour = focusReminderHour,
            focusReminderMinute = focusReminderMinute,
            onUpdateFocusReminder = onUpdateFocusReminder,
            onSetFocusMinutes = onSetFocusMinutes,
            onSetFocusLabel = onSetFocusLabel,
            onToggleTimer = onToggleTimer,
            onResetTimer = onResetTimer,
            onFinishFocusEarly = onFinishFocusEarly,
            onDismiss = { showFocusDialog = false }
        )
    }

    // Searchable Exercise Library Dialog
    if (showLibraryDialog) {
        ExerciseLibraryDialog(
            customExercises = customExercises,
            favoriteIds = favoriteExerciseIds,
            onToggleFavorite = onToggleFavoriteExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onDeleteCustomExercise = onDeleteCustomExercise,
            onDismiss = { showLibraryDialog = false }
        )
    }

    // Routine Creator / Editor Dialog
    if (showCreatorDialog) {
        WorkoutCreatorDialog(
            initialRoutine = editingRoutine,
            defaultCategory = creatorDefaultCategory,
            customExercises = customExercises,
            favoriteExerciseIds = favoriteExerciseIds,
            onToggleFavoriteExercise = onToggleFavoriteExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onDeleteCustomExercise = onDeleteCustomExercise,
            onSave = {
                onSaveRoutine(it)
                showCreatorDialog = false
                editingRoutine = null
            },
            onDismiss = {
                showCreatorDialog = false
                editingRoutine = null
            }
        )
    }

    // Routine Scheduling Dialog (with circular Android-style clock picker)
    if (showScheduleDialog) {
        RoutineScheduleDialog(
            routines = routines,
            schedules = schedules,
            initialRoutine = schedulingRoutine,
            onSaveSchedule = onSaveSchedule,
            onDeleteSchedule = onDeleteSchedule,
            onDismiss = { showScheduleDialog = false; schedulingRoutine = null }
        )
    }

    // Delete Routine Confirmation
    deletingRoutine?.let { r ->
        ConfirmDeleteDialog(
            title = "Delete Routine",
            message = "Permanently delete \"${r.name}\"? Your completed workout history will be kept.",
            onConfirm = { onDeleteRoutine(r); deletingRoutine = null },
            onDismiss = { deletingRoutine = null }
        )
    }
}

@Composable
private fun FocusTimerDialog(
    timerState: FocusTimerState,
    focusSessions: List<FocusSessionEntity>,
    focusReminderEnabled: Boolean,
    focusReminderHour: Int,
    focusReminderMinute: Int,
    onUpdateFocusReminder: (Boolean, Int, Int) -> Unit,
    onSetFocusMinutes: (Int) -> Unit,
    onSetFocusLabel: (String) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onFinishFocusEarly: () -> Unit,
    onDismiss: () -> Unit
) {
    val mins = timerState.remainingSeconds / 60
    val secs = timerState.remainingSeconds % 60
    val totalSecs = (timerState.plannedMinutes * 60).coerceAtLeast(1)
    val progress = 1f - (timerState.remainingSeconds.toFloat() / totalSecs.toFloat())
    var showFocusClockPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Focus Timer", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close", color = AppColors.primary)
                    }
                }
                Text(
                    "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.textPrimary
                )
                AppProgressBar(progress = progress)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { m ->
                        MinimalChip("${m}m", timerState.plannedMinutes == m, { onSetFocusMinutes(m) }, Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = timerState.label,
                    onValueChange = onSetFocusLabel,
                    label = { Text("Session focus") },
                    singleLine = true,
                    colors = glassOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggleTimer,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(if (timerState.isRunning) "Pause" else "Start") }
                    OutlinedButton(onClick = onResetTimer, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 48.dp)) { Text("Reset") }
                    if (timerState.remainingSeconds < totalSecs) {
                        OutlinedButton(onClick = onFinishFocusEarly, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 48.dp)) { Text("Log") }
                    }
                }
                GlassSurfaceCard(padding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Daily Focus Reminder", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                Text("Scheduled notification time", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                            }
                            Switch(
                                checked = focusReminderEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateFocusReminder(enabled, focusReminderHour, focusReminderMinute)
                                },
                                modifier = Modifier.testTag("focus_reminder_switch")
                            )
                        }
                        if (focusReminderEnabled) {
                            TimeSelectorField(
                                label = "Reminder time",
                                hour = focusReminderHour,
                                minute = focusReminderMinute,
                                onClick = { showFocusClockPicker = true },
                                testTag = "focus_reminder_time_selector"
                            )
                        }
                    }
                }
                if (focusSessions.isNotEmpty()) {
                    Text("Recent Focus Sessions", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary, modifier = Modifier.fillMaxWidth())
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(120.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(focusSessions.take(8), key = { "fs_${it.id}" }) { fs ->
                            GlassSurfaceCard(padding = PaddingValues(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(fs.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                        Text(DateTimeUtils.formatDate(fs.epochDay), style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                    }
                                    Text("${fs.completedMinutes} min", style = MaterialTheme.typography.titleSmall, color = AppColors.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFocusClockPicker) {
        CircularClockTimePickerDialog(
            title = "Focus Reminder",
            initialHour = focusReminderHour,
            initialMinute = focusReminderMinute,
            onConfirm = { h, m ->
                onUpdateFocusReminder(true, h, m)
                showFocusClockPicker = false
            },
            onDismiss = { showFocusClockPicker = false }
        )
    }
}
