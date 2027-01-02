package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfileEntity
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.AppToastBanner
import com.example.ui.components.AvatarPickerDialog
import com.example.ui.components.FluidFloatingBottomBar
import com.example.ui.components.LaunchSplashScreen
import com.example.ui.components.LiquidGlassFab
import com.example.ui.components.LocalUse24HourFormat
import com.example.ui.components.PasscodeLockScreen
import com.example.ui.components.QuickAddGlassSheet
import com.example.ui.components.UserAvatar
import com.example.ui.components.glassBorderStroke
import com.example.ui.components.glassFillColor
import com.example.ui.components.glassSpecularSheen
import com.example.ui.screens.AccountSecurityScreen
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CountdownsScreen
import com.example.ui.screens.GeneralSettingsScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.PersonalGoalsScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SleepModeOverlay
import com.example.ui.screens.SleepScreen
import com.example.ui.screens.SoundSettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TrainingFocusScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.BackgroundPreset
import com.example.ui.theme.BuiltInThemePreset
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.LightBackgroundPreset
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.SystemTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.SecondaryScreen
import com.example.util.DateTimeUtils
import kotlinx.coroutines.delay
import java.util.Calendar

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        handleIncomingIntent(intent)

        setContent {
            val context = LocalContext.current
            val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
            val isAuthChecked by viewModel.isAuthChecked.collectAsStateWithLifecycle()
            val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
            val authScreenStep by viewModel.authScreenStep.collectAsStateWithLifecycle()
            val emailAuthState by viewModel.emailAuthState.collectAsStateWithLifecycle()
            val isGuestSession by viewModel.isGuestSession.collectAsStateWithLifecycle()
            val isSwitchingAccount by viewModel.isSwitchingAccount.collectAsStateWithLifecycle()
            val profile by viewModel.profile.collectAsStateWithLifecycle()
            val customThemes by viewModel.customThemes.collectAsStateWithLifecycle()
            val glassConfig by viewModel.glassConfig.collectAsStateWithLifecycle()
            val activeProfile = profile ?: UserProfileEntity()

            // Live minute check for optional scheduled light/dark theme switching
            var clockMinuteTick by remember { mutableStateOf(Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) to it.get(Calendar.MINUTE) }) }
            LaunchedEffect(activeProfile.autoSwitchEnabled) {
                while (activeProfile.autoSwitchEnabled) {
                    val cal = Calendar.getInstance()
                    clockMinuteTick = cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
                    delay(30_000L)
                }
            }
            val scheduledLightActive = activeProfile.autoSwitchEnabled && DateTimeUtils.isTimeInWindow(
                nowHour = clockMinuteTick.first,
                nowMinute = clockMinuteTick.second,
                startHour = activeProfile.lightStartHour,
                startMinute = activeProfile.lightStartMinute,
                endHour = activeProfile.lightEndHour,
                endMinute = activeProfile.lightEndMinute
            )

            val activeCustomTokens = remember(activeProfile.activeCustomThemeId, activeProfile.activeThemePreset, customThemes) {
                when {
                    activeProfile.activeCustomThemeId > 0L -> customThemes.firstOrNull { it.id == activeProfile.activeCustomThemeId }?.toTokens()
                    activeProfile.activeThemePreset.isNotBlank() -> BuiltInThemePreset.fromName(activeProfile.activeThemePreset)?.tokens
                    else -> null
                }
            }

            // Runtime notification permission request on Android 13+
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val clockSettings by viewModel.clockSettings.collectAsStateWithLifecycle()
            val resolvedUse24Hour = remember(clockSettings.timeFormatMode, context) {
                com.example.data.repository.ClockPreferencesStore.resolveUse24Hour(context, clockSettings.timeFormatMode)
            }
            LaunchedEffect(resolvedUse24Hour) {
                DateTimeUtils.globalUse24Hour = resolvedUse24Hour
            }

            SystemTheme(
                mode = AppearanceMode.fromName(activeProfile.appearanceMode),
                accentPreset = AccentPreset.fromName(activeProfile.accentPreset),
                customAccentArgb = activeProfile.customAccentArgb,
                backgroundPreset = BackgroundPreset.fromName(activeProfile.backgroundPreset),
                lightBackgroundPreset = LightBackgroundPreset.fromName(activeProfile.lightBackgroundPreset),
                glassStyle = GlassSurfaceStyle.fromName(activeProfile.glassStyle),
                glassConfig = glassConfig,
                scheduledLightActive = scheduledLightActive,
                customTokens = activeCustomTokens,
                onEffectiveDarkModeChange = { isDark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                        navigationBarStyle = if (isDark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    )
                }
            ) {
                CompositionLocalProvider(LocalUse24HourFormat provides resolvedUse24Hour) {
                    when {
                        !isInitialized || !isAuthChecked || isSwitchingAccount || profile == null -> LaunchSplashScreen()
                        authUiState.account == null && !isGuestSession -> {
                            AuthScreen(
                                authState = authUiState,
                                step = authScreenStep,
                                emailState = emailAuthState,
                                onContinueWithGoogle = viewModel::signInWithGoogle,
                                onOpenEmailAuth = viewModel::openEmailAuth,
                                onBackToChoice = viewModel::backToAuthChoice,
                                onEmailChange = viewModel::updateEmailInput,
                                onPasswordChange = viewModel::updatePasswordInput,
                                onToggleEmailMode = viewModel::toggleEmailAuthMode,
                                onSubmitEmailAuth = viewModel::submitEmailAuth,
                                onResetEmailPassword = viewModel::sendEmailPasswordReset,
                                onDismissEmailMessage = viewModel::clearEmailAuthMessages,
                                onContinueWithoutAccount = viewModel::continueWithoutAccount,
                                onDismissMessage = viewModel::clearAuthMessages
                            )
                        }
                        activeProfile.passcodeEnabled && activeProfile.isSessionLocked -> {
                            PasscodeLockScreen(
                                displayName = activeProfile.name,
                                onUnlock = { input, cb -> viewModel.unlockSession(input, cb) }
                            )
                        }
                        else -> SystemAppShell(viewModel = viewModel, profile = activeProfile)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(AppViewModel.EXTRA_OPEN_SLEEP_MODE, false) == true) {
            val scheduleId = intent.getLongExtra(AppViewModel.EXTRA_SCHEDULE_ID, 0L)
            viewModel.triggerSleepModeFromNotification(scheduleId)
        }
    }
}

private fun tabIconsFor(tab: AppTab): Pair<ImageVector, ImageVector> = when (tab) {
    AppTab.HOME -> Icons.Rounded.Home to Icons.Outlined.Home
    AppTab.HABITS -> Icons.Rounded.Repeat to Icons.Outlined.Repeat
    AppTab.TASKS -> Icons.Rounded.CheckCircle to Icons.Outlined.CheckCircle
    AppTab.CALENDAR -> Icons.Rounded.CalendarMonth to Icons.Outlined.CalendarMonth
    AppTab.PROFILE -> Icons.Rounded.Person to Icons.Outlined.Person
}

@Composable
private fun SystemAppShell(
    viewModel: AppViewModel,
    profile: UserProfileEntity
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val secondaryScreen by viewModel.secondaryScreen.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
    val syncUiState by viewModel.syncUiState.collectAsStateWithLifecycle()
    val cloudBackupState by viewModel.cloudBackupState.collectAsStateWithLifecycle()
    val resumeSyncDialogState by viewModel.resumeSyncDialogState.collectAsStateWithLifecycle()
    val customThemes by viewModel.customThemes.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val habitLogs by viewModel.habitLogs.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val plannerEvents by viewModel.plannerEvents.collectAsStateWithLifecycle()
    val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
    val trainingRoutines by viewModel.trainingRoutines.collectAsStateWithLifecycle()
    val trainingLogs by viewModel.trainingLogs.collectAsStateWithLifecycle()
    val customExercises by viewModel.customExercises.collectAsStateWithLifecycle()
    val favoriteExerciseIds by viewModel.favoriteExerciseIds.collectAsStateWithLifecycle()
    val favoriteRoutineIds by viewModel.favoriteRoutineIds.collectAsStateWithLifecycle()
    val workoutSchedules by viewModel.workoutSchedules.collectAsStateWithLifecycle()
    val activeWorkoutSession by viewModel.activeWorkoutSession.collectAsStateWithLifecycle()
    val workoutSessionRecords by viewModel.workoutSessionRecords.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val alarmMeta by viewModel.alarmMeta.collectAsStateWithLifecycle()
    val clockSettings by viewModel.clockSettings.collectAsStateWithLifecycle()
    val soundPreferences by viewModel.soundPreferences.collectAsStateWithLifecycle()
    val previewingSoundId by viewModel.previewingSoundId.collectAsStateWithLifecycle()
    val soundImportError by viewModel.soundImportError.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val sleepSchedules by viewModel.sleepSchedules.collectAsStateWithLifecycle()
    val sleepRecords by viewModel.sleepRecords.collectAsStateWithLifecycle()
    val activeSleep by viewModel.activeSleepRecord.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val personalGoals by viewModel.personalGoals.collectAsStateWithLifecycle()
    val goalMilestones by viewModel.goalMilestones.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val savingsContributions by viewModel.savingsContributions.collectAsStateWithLifecycle()
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val walletTransactions by viewModel.walletTransactions.collectAsStateWithLifecycle()
    val walletCategories by viewModel.walletCategories.collectAsStateWithLifecycle()
    val exchangeRates by viewModel.exchangeRates.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()

    var showAvatarPicker by remember { mutableStateOf(false) }
    var showQuickActions by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { viewModel.saveCustomAvatar(it) } }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackup(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importBackup(it) } }

    val reducedMotion = LocalReducedMotion.current

    val glassConfig by viewModel.glassConfig.collectAsStateWithLifecycle()

    // Back handler when on a secondary screen
    BackHandler(enabled = secondaryScreen != null) {
        viewModel.closeSecondary()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time ambient gradient lighting backdrop visible through all frosted-glass panels
        AmbientGlassBackdrop()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
        if (activeSleep != null && secondaryScreen != SecondaryScreen.SLEEP) {
            SleepModeOverlay(
                activeRecord = activeSleep!!,
                onWakeUp = { viewModel.completeSleepMode() },
                onExitWithoutLogging = { viewModel.cancelSleepMode() }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp
                val tabs = remember { AppTab.entries }

                if (secondaryScreen != null) {
                    AnimatedContent(
                        targetState = secondaryScreen!!,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 8 }) togetherWith
                                (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 12 })
                        },
                        label = "secondary_screen"
                    ) { screen ->
                        when (screen) {
                            SecondaryScreen.PLANNER -> PlannerScreen(
                                events = plannerEvents,
                                onSaveEvent = viewModel::savePlannerEvent,
                                onToggleDone = viewModel::togglePlannerEventDone,
                                onMoveToDay = viewModel::movePlannerEventToDay,
                                onDeleteEvent = viewModel::deletePlannerEvent,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.COUNTDOWNS -> CountdownsScreen(
                                countdowns = countdowns,
                                onSave = viewModel::saveCountdown,
                                onPin = viewModel::pinCountdown,
                                onArchive = viewModel::archiveCountdown,
                                onDelete = viewModel::deleteCountdown,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.GOALS -> PersonalGoalsScreen(
                                goals = personalGoals,
                                milestones = goalMilestones,
                                onSaveGoal = viewModel::savePersonalGoal,
                                onDeleteGoal = viewModel::deletePersonalGoal,
                                onAddMilestone = viewModel::addGoalMilestone,
                                onToggleMilestone = viewModel::toggleMilestone,
                                onDeleteMilestone = viewModel::deleteMilestone,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.SAVINGS -> SavingsGoalsScreen(
                                savingsGoals = savingsGoals,
                                contributions = savingsContributions,
                                wallets = wallets,
                                defaultCurrencyCode = profile.preferredCurrencyCode,
                                onSaveGoal = viewModel::saveSavingsGoal,
                                onDeleteGoal = viewModel::deleteSavingsGoal,
                                onRecordEntry = viewModel::recordSavingsEntry,
                                onDeleteEntry = viewModel::deleteSavingsEntry,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.WALLET -> WalletScreen(
                                wallets = wallets,
                                transactions = walletTransactions,
                                categories = walletCategories,
                                exchangeRates = exchangeRates,
                                defaultCurrencyCode = profile.preferredCurrencyCode,
                                onSaveWallet = viewModel::saveWallet,
                                onArchiveWallet = viewModel::archiveWallet,
                                onDeleteWallet = viewModel::deleteWallet,
                                onAddCategory = viewModel::addWalletCategory,
                                onSaveTransaction = viewModel::recordWalletTransaction,
                                onDeleteTransaction = viewModel::deleteWalletTransaction,
                                onRecordTransfer = viewModel::recordWalletTransfer,
                                onSaveManualRate = viewModel::saveManualExchangeRate,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.SLEEP -> SleepScreen(
                                schedules = sleepSchedules,
                                records = sleepRecords,
                                activeSleep = activeSleep,
                                onSaveSchedule = viewModel::saveSleepSchedule,
                                onToggleSchedule = viewModel::toggleSleepSchedule,
                                onDeleteSchedule = viewModel::deleteSleepSchedule,
                                onStartSleepMode = viewModel::startSleepMode,
                                onCompleteSleepMode = viewModel::completeSleepMode,
                                onCancelSleepMode = viewModel::cancelSleepMode,
                                onSaveManualLog = viewModel::saveManualSleepRecord,
                                onDeleteRecord = viewModel::deleteSleepRecord,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.TRAINING -> TrainingFocusScreen(
                                timerState = timerState,
                                focusSessions = focusSessions,
                                routines = trainingRoutines,
                                trainingLogs = trainingLogs,
                                customExercises = customExercises,
                                favoriteExerciseIds = favoriteExerciseIds,
                                favoriteRoutineIds = favoriteRoutineIds,
                                schedules = workoutSchedules,
                                recoverableSession = activeWorkoutSession,
                                sessionRecords = workoutSessionRecords,
                                onSetFocusMinutes = viewModel::setFocusMinutes,
                                onSetFocusLabel = viewModel::setFocusLabel,
                                onToggleTimer = viewModel::toggleFocusTimer,
                                onResetTimer = viewModel::resetFocusTimer,
                                onFinishFocusEarly = viewModel::finishFocusEarly,
                                onSaveRoutine = viewModel::saveTrainingRoutine,
                                onDuplicateRoutine = viewModel::duplicateTrainingRoutine,
                                onDeleteRoutine = viewModel::deleteTrainingRoutine,
                                onToggleFavoriteRoutine = viewModel::toggleFavoriteRoutine,
                                onSaveCustomExercise = viewModel::saveCustomExercise,
                                onDeleteCustomExercise = viewModel::deleteCustomExercise,
                                onToggleFavoriteExercise = viewModel::toggleFavoriteExercise,
                                onSaveSchedule = viewModel::saveWorkoutSchedule,
                                onDeleteSchedule = viewModel::deleteWorkoutSchedule,
                                onAutoSaveSession = viewModel::autoSaveWorkoutSession,
                                onDiscardActiveSession = viewModel::discardActiveWorkoutSession,
                                onCompleteWorkoutSession = viewModel::completeActiveWorkout,
                                focusReminderEnabled = profile.notifFocusEnabled,
                                focusReminderHour = clockSettings.focusReminderHour,
                                focusReminderMinute = clockSettings.focusReminderMinute,
                                onUpdateFocusReminder = { enabled, hour, minute ->
                                    viewModel.updateNotificationPrefs(
                                        daily = profile.notifDailyEnabled,
                                        focus = enabled,
                                        deadline = profile.notifDeadlineEnabled,
                                        reset = profile.notifResetEnabled,
                                        streak = profile.notifStreakEnabled,
                                        hour = profile.reminderHour,
                                        minute = profile.reminderMinute
                                    )
                                    viewModel.updateFocusReminderTime(hour, minute)
                                },
                                onLogWorkout = viewModel::logTrainingSession,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.ALARMS -> AlarmsScreen(
                                alarms = alarms,
                                alarmMeta = alarmMeta,
                                soundPrefs = soundPreferences,
                                previewingSoundId = previewingSoundId,
                                onSaveAlarm = viewModel::saveAlarm,
                                onToggleAlarm = viewModel::toggleAlarm,
                                onDeleteAlarm = viewModel::deleteAlarm,
                                onPreviewAlarm = viewModel::testAlarm,
                                onPreviewSound = { id, vol -> viewModel.previewSoundById(id, vol) },
                                onStopPreview = viewModel::stopSoundPreview,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.STATISTICS -> StatisticsScreen(
                                habits = habits,
                                habitLogs = habitLogs,
                                tasks = tasks,
                                focusSessions = focusSessions,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.APPEARANCE -> AppearanceSettingsScreen(
                                profile = profile,
                                customThemes = customThemes,
                                glassConfig = glassConfig,
                                timeFormatMode = clockSettings.timeFormatMode,
                                onSetTimeFormatMode = viewModel::updateTimeFormatMode,
                                onSetMode = viewModel::setAppearanceMode,
                                onSetDarkBg = viewModel::updateDarkBackground,
                                onSetLightBg = viewModel::updateLightBackground,
                                onSetAccent = viewModel::updateAccent,
                                onSetGlassStyle = viewModel::updateGlassStyle,
                                onSetGlassOpacity = viewModel::updateGlassOpacity,
                                onSetGlassBlur = viewModel::updateGlassBlurIntensity,
                                onSetCardBorderStyle = viewModel::updateGlassBorderStyle,
                                onSetAmbientLighting = viewModel::updateAmbientLighting,
                                onUpdateSchedule = viewModel::updateScheduleSwitch,
                                onApplyBuiltInPreset = viewModel::applyBuiltInPreset,
                                onSaveCustomTheme = viewModel::saveAndApplyCustomTheme,
                                onApplyCustomTheme = viewModel::applyCustomTheme,
                                onDeleteCustomTheme = viewModel::deleteCustomTheme,
                                onResetAppearance = viewModel::resetAppearance,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.AUDIO -> SoundSettingsScreen(
                                profile = profile,
                                soundPrefs = soundPreferences,
                                previewingSoundId = previewingSoundId,
                                importError = soundImportError,
                                alarms = alarms,
                                alarmMeta = alarmMeta,
                                onSetMasterUiEnabled = viewModel::setMasterUiSoundsEnabled,
                                onSetUiVolume = viewModel::setUiSoundVolume,
                                onSetPreviewVolume = viewModel::setPreviewVolume,
                                onSetAlarmVolume = viewModel::setGlobalAlarmVolume,
                                onSetDefaultAlarmSound = viewModel::setDefaultAlarmSound,
                                onSetDefaultAlarmVibration = viewModel::setDefaultAlarmVibration,
                                onSetSingleUiSoundMode = viewModel::setSingleUiSoundMode,
                                onSetSingleUiSound = viewModel::setSingleUiSound,
                                onSetInteractionEnabled = viewModel::setInteractionSoundEnabled,
                                onSetInteractionSound = viewModel::setInteractionSoundSelection,
                                onSetInteractionVolume = viewModel::setInteractionVolume,
                                onResetInteraction = viewModel::resetInteractionSound,
                                onRestoreDefaults = viewModel::restoreAllSoundDefaults,
                                onUpdateAmbientAudio = viewModel::updateAudio,
                                onPreviewSound = { id, vol -> viewModel.previewSoundById(id, vol) },
                                onStopPreview = viewModel::stopSoundPreview,
                                onImportSound = viewModel::importCustomSound,
                                onRemoveImportedSound = viewModel::removeImportedSound,
                                onClearImportError = viewModel::clearSoundImportError,
                                onUpdateAlarmSound = viewModel::updateAlarmSoundChoice,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.NOTIFICATIONS -> NotificationCenterScreen(
                                profile = profile,
                                notifications = notifications,
                                clockSettings = clockSettings,
                                onUpdatePrefs = viewModel::updateNotificationPrefs,
                                onUpdateQuietHours = viewModel::updateQuietHours,
                                onUpdateFocusReminderTime = viewModel::updateFocusReminderTime,
                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                onClearAll = viewModel::clearNotifications,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.ACCOUNT_SECURITY -> AccountSecurityScreen(
                                profile = profile,
                                onSetPasscode = viewModel::setOrChangePasscode,
                                onDisablePasscode = viewModel::disablePasscode,
                                onLockNow = viewModel::lockSession,
                                onBack = viewModel::closeSecondary
                            )
                            SecondaryScreen.GENERAL_SETTINGS -> GeneralSettingsScreen(
                                profile = profile,
                                onSetCurrency = viewModel::updatePreferredCurrency,
                                onUpdateDashboard = viewModel::updateDashboardVisibility,
                                onResetAllData = viewModel::resetAllData,
                                onBack = viewModel::closeSecondary
                            )
                        }
                    }
                } else {
                    val bottomPad = if (useRail) 24.dp else 92.dp
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            FloatingPastelSidebar(
                                profile = profile,
                                tabs = tabs,
                                selectedTab = selectedTab,
                                onSelectTab = viewModel::selectTab
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                val showPausedStrip = (syncUiState.isPausedAfterLocalReset || syncUiState.phase == com.example.data.sync.SyncPhase.PAUSED_LOCAL_RESET) &&
                                    selectedTab != AppTab.PROFILE &&
                                    authUiState.account != null
                                if (showPausedStrip) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = AppColors.pastelAmber.copy(alpha = if (AppColors.isDark) 0.22f else 0.72f),
                                        border = BorderStroke(1.dp, AppColors.inkAmber.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .heightIn(min = 48.dp)
                                            .clickable { viewModel.selectTab(AppTab.PROFILE) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CloudOff,
                                                contentDescription = "Cloud sync paused",
                                                tint = AppColors.inkAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Cloud sync paused · Existing backup preserved. Tap Profile to restore or resume.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppColors.textPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                AnimatedContent(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    targetState = selectedTab,
                                    transitionSpec = {
                                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                        else (fadeIn(tween(170)) + scaleIn(tween(170), initialScale = 0.985f)) togetherWith
                                            fadeOut(tween(120))
                                    },
                                    label = "main_tab"
                                ) { tab ->
                                when (tab) {
                                    AppTab.HOME -> HomeScreen(
                                        profile = profile,
                                        habits = habits,
                                        habitLogs = habitLogs,
                                        tasks = tasks,
                                        plannerEvents = plannerEvents,
                                        countdowns = countdowns,
                                        personalGoals = personalGoals,
                                        goalMilestones = goalMilestones,
                                        savingsGoals = savingsGoals,
                                        sleepRecords = sleepRecords,
                                        activeSleep = activeSleep,
                                        focusSessions = focusSessions,
                                        unreadNotifications = notifications.count { !it.isRead },
                                        onToggleHabit = { viewModel.toggleHabitToday(it) },
                                        onToggleTask = viewModel::toggleTaskComplete,
                                        onNavigateTab = viewModel::selectTab,
                                        onOpenSecondary = viewModel::openSecondary,
                                        contentPadding = PaddingValues(bottom = bottomPad)
                                    )
                                    AppTab.HABITS -> HabitsScreen(
                                        habits = habits,
                                        habitLogs = habitLogs,
                                        onToggleHabit = viewModel::toggleHabitToday,
                                        onIncrementHabit = viewModel::incrementHabitProgress,
                                        onTogglePause = viewModel::toggleHabitPause,
                                        onSaveHabit = viewModel::saveHabit,
                                        onDeleteHabit = viewModel::deleteHabit,
                                        onReorderHabits = viewModel::reorderHabits,
                                        contentPadding = PaddingValues(bottom = bottomPad)
                                    )
                                    AppTab.TASKS -> {
                                        val savedTaskOrder by viewModel.listOrderStore.tasksOrder.collectAsStateWithLifecycle()
                                        TasksScreen(
                                            tasks = tasks,
                                            savedTaskOrder = savedTaskOrder,
                                            onToggleTask = viewModel::toggleTaskComplete,
                                            onSaveTask = viewModel::saveTask,
                                            onArchiveTask = viewModel::archiveTask,
                                            onDeleteTask = viewModel::deleteTask,
                                            onReorderTasks = viewModel::reorderTasks,
                                            contentPadding = PaddingValues(bottom = bottomPad)
                                        )
                                    }
                                    AppTab.CALENDAR -> CalendarScreen(
                                        events = plannerEvents,
                                        tasks = tasks,
                                        habits = habits,
                                        onSaveEvent = viewModel::savePlannerEvent,
                                        onToggleEventDone = viewModel::togglePlannerEventDone,
                                        onDeleteEvent = viewModel::deletePlannerEvent,
                                        onOpenPlanner = { viewModel.openSecondary(SecondaryScreen.PLANNER) },
                                        contentPadding = PaddingValues(bottom = bottomPad)
                                    )
                                    AppTab.PROFILE -> ProfileScreen(
                                        profile = profile,
                                        authState = authUiState,
                                        syncState = syncUiState,
                                        cloudBackupState = cloudBackupState,
                                        resumeSyncDialogState = resumeSyncDialogState,
                                        unreadNotifications = notifications.count { !it.isRead },
                                        onEditProfile = viewModel::updateProfileInfo,
                                        onChangeAvatar = { showAvatarPicker = true },
                                        onGoogleSignIn = viewModel::signInWithGoogle,
                                        onGoogleSignOut = viewModel::signOutGoogle,
                                        onSyncNow = viewModel::syncNow,
                                        onClearAuthMessages = viewModel::clearAuthMessages,
                                        onLoadCloudStatusIfNeeded = { viewModel.refreshCloudBackupStatus(force = false) },
                                        onRefreshCloudBackup = { viewModel.refreshCloudBackupStatus(force = true) },
                                        onUploadCloudBackup = viewModel::uploadCloudBackup,
                                        onPrepareCloudRestore = viewModel::prepareCloudRestore,
                                        onConfirmCloudRestore = viewModel::confirmCloudRestore,
                                        onCancelCloudRestore = viewModel::cancelCloudRestore,
                                        onPrepareResumeSync = viewModel::prepareResumeSyncConfirm,
                                        onConfirmResumeSync = viewModel::confirmResumeSyncReplaceCloudBackup,
                                        onCancelResumeSync = viewModel::cancelResumeSyncConfirm,
                                        onDeleteCloudBackup = viewModel::deleteCloudBackup,
                                        onClearCloudMessages = viewModel::clearCloudBackupMessages,
                                        onOpenSecondary = viewModel::openSecondary,
                                        onExportBackup = { exportLauncher.launch("the_system_4_backup.json") },
                                        onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                        contentPadding = PaddingValues(bottom = bottomPad)
                                    )
                                }
                            }
                            }

                            if (selectedTab == AppTab.HOME) {
                                LiquidGlassFab(
                                    onClick = { showQuickActions = true },
                                    contentDescription = "Quick actions",
                                    testTag = "home_quick_actions_fab",
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 18.dp, bottom = if (useRail) 24.dp else 92.dp)
                                )
                            }

                            if (!useRail) {
                                FluidFloatingBottomBar(
                                    tabs = tabs,
                                    selectedTab = selectedTab,
                                    tabIcons = ::tabIconsFor,
                                    onSelectTab = viewModel::selectTab,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }
        }

        AppToastBanner(
            message = toastMessage,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        }
    }

    if (showQuickActions) {
        QuickAddGlassSheet(
            onDismiss = { showQuickActions = false },
            onNavigateTab = viewModel::selectTab,
            onOpenSecondary = viewModel::openSecondary
        )
    }

    if (showAvatarPicker) {
        AvatarPickerDialog(
            profile = profile,
            onDismiss = { showAvatarPicker = false },
            onPickFromGallery = {
                showAvatarPicker = false
                avatarPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelectPreset = { viewModel.selectAvatarPreset(it) },
            onRemoveCustomPhoto = { viewModel.resetAvatar() }
        )
    }
}

/**
 * Signature floating rounded periwinkle-lavender sidebar for tablets & wide screens (>= 840.dp).
 */
@Composable
private fun FloatingPastelSidebar(
    profile: UserProfileEntity,
    tabs: List<AppTab>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    val palette = AppColors
    val shape = RoundedCornerShape(28.dp)
    val fill = glassFillColor(baseColor = palette.dockBg, isDock = true)
    val border = glassBorderStroke()
    Surface(
        color = fill,
        shape = shape,
        border = border,
        modifier = Modifier
            .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp)
            .width(210.dp)
            .fillMaxHeight()
            .shadow(
                elevation = if (palette.isDark) 10.dp else 9.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.36f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.36f else 0.08f)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .glassSpecularSheen(palette.isDark, strength = 0.9f)
                .padding(horizontal = 14.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(
                profile = profile,
                size = 58.dp,
                onClick = { onSelectTab(AppTab.PROFILE) }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Hi, ${profile.name}!",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val (activeIcon, inactiveIcon) = tabIconsFor(tab)
                    val itemShape = RoundedCornerShape(16.dp)
                    Surface(
                        onClick = { onSelectTab(tab) },
                        shape = itemShape,
                        color = if (isSelected) palette.primary.copy(alpha = if (palette.isDark) 0.24f else 0.14f) else Color.Transparent,
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(
                            0.85.dp,
                            palette.primary.copy(alpha = if (palette.isDark) 0.42f else 0.30f)
                        ) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sidebar_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) activeIcon else inactiveIcon,
                                contentDescription = null,
                                tint = if (isSelected) palette.primary else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) palette.primary else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

