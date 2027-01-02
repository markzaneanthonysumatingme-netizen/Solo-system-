package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AccountProfileSeparationStore
import com.example.data.auth.AccountWorkspaceStore
import com.example.data.auth.AuthScreenStep
import com.example.data.auth.AuthTransitionCoordinator
import com.example.data.auth.EmailAuthManager
import com.example.data.auth.EmailAuthResult
import com.example.data.auth.EmailAuthUiState
import com.example.data.auth.ProfileIdentitySnapshot
import com.example.data.auth.GoogleAccountInfo
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.GoogleAuthManager.toGoogleAccountInfo
import com.example.data.auth.GoogleAuthResult
import com.example.data.auth.GoogleAuthUiState
import com.example.data.backup.CloudBackupRepository
import com.example.data.backup.CloudBackupResult
import com.example.data.local.SoloSystemDatabase
import com.example.data.sync.AccountSyncManager
import com.example.data.sync.ResumeSyncResult
import com.example.data.sync.SyncUiState
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject
import java.io.File
import com.example.data.model.AlarmEntity
import com.example.data.model.AlarmTone
import com.example.data.model.CountdownEntity
import com.example.data.model.CustomThemeEntity
import com.example.data.model.DomainCalculators
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.PlannerEventEntity
import com.example.data.model.SavingsContributionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SleepRecordEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.model.TaskEntity
import com.example.data.model.ActiveWorkoutSession
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.WalletCategoryEntity
import com.example.data.model.WalletEntity
import com.example.data.model.WalletTransactionEntity
import com.example.data.model.WorkoutScheduleItem
import com.example.data.model.WorkoutSessionRecord
import com.example.data.repository.AlarmMeta
import com.example.data.repository.ClockPreferencesStore
import com.example.data.repository.ClockSettings
import com.example.data.repository.ImportedSound
import com.example.data.repository.SoundCatalog
import com.example.data.repository.SoundInteractionType
import com.example.data.repository.SoundPreferences
import com.example.data.repository.SoundPreferencesStore
import com.example.data.repository.System4Repository
import com.example.data.repository.TimeFormatMode
import com.example.data.repository.ListOrderStore
import com.example.data.repository.TrainingStore
import com.example.notifications.NotificationHelper
import com.example.notifications.AlarmForegroundService
import com.example.notifications.SystemAlarmScheduler
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.BackgroundPreset
import com.example.ui.theme.BuiltInThemePreset
import com.example.ui.theme.CardBorderStyle
import com.example.ui.theme.CustomThemeTokens
import com.example.ui.theme.GlassAppearanceConfig
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.LightBackgroundPreset
import com.example.util.AvatarStorage
import com.example.util.BackupManager
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils
import com.example.util.SecurityUtils
import com.example.util.SleepDndHelper
import com.example.util.SoundEffect
import com.example.util.SoundImportResult
import com.example.util.SoundImporter
import com.example.util.SoundManager
import com.example.widget.SystemWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Exact 5 primary tabs required by THE SYSTEM 4.0 Part 1. */
enum class AppTab(val label: String, val navLabel: String) {
    HOME("Home", "Home"),
    HABITS("Habits", "Habits"),
    TASKS("Tasks", "Tasks"),
    CALENDAR("Calendar", "Calendar"),
    PROFILE("Profile", "Profile")
}

/** Secondary full screens accessible from Home or Profile without crowding bottom nav. */
enum class SecondaryScreen(val title: String) {
    PLANNER("Daily & Weekly Planner"),
    COUNTDOWNS("Countdowns"),
    GOALS("Personal Goals"),
    SAVINGS("Savings Goals"),
    WALLET("Wallet Tracker"),
    SLEEP("Sleep Tracking"),
    TRAINING("Training & Focus"),
    ALARMS("Reminders & Alarms"),
    STATISTICS("Productivity Statistics"),
    APPEARANCE("Appearance & Theme"),
    AUDIO("Sounds"),
    NOTIFICATIONS("Notifications"),
    ACCOUNT_SECURITY("Account & Security"),
    GENERAL_SETTINGS("General Settings")
}

data class FocusTimerState(
    val label: String = "Deep Focus",
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isBreakPhase: Boolean = false,
    val sessionStartedAt: Long = 0L
)

data class PendingCloudRestore(
    val ownerUid: String,
    val jsonData: String,
    val preview: BackupManager.BackupPreviewInfo,
    val cloudUpdatedAtMs: Long,
    val cloudVersion: Int
)

data class CloudBackupUiState(
    val isFetchingStatus: Boolean = false,
    val isUploading: Boolean = false,
    val isFetchingRestore: Boolean = false,
    val isRestoring: Boolean = false,
    val isDeleting: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val loadedForUid: String? = null,
    val hasCloudBackup: Boolean = false,
    val lastBackupAtMs: Long = 0L,
    val backupVersion: Int = 0,
    val backupCharLength: Int = 0,
    val backupUtf8Bytes: Int = 0,
    val pendingRestore: PendingCloudRestore? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
) {
    val isBusy: Boolean
        get() = isFetchingStatus || isUploading || isFetchingRestore || isRestoring || isDeleting
}

data class ResumeSyncDialogUiState(
    val ownerUid: String = "",
    val isVisible: Boolean = false,
    val isCheckingRemote: Boolean = false,
    val isUploading: Boolean = false,
    val cloudBackupExists: Boolean = false,
    val cloudUpdatedAtMs: Long = 0L,
    val cloudRevision: Long = 0L,
    val localKnownRevision: Long = 0L,
    val hasNewerRemoteConflict: Boolean = false,
    val errorMessage: String? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val repository = System4Repository(SoloSystemDatabase.getInstance(application))

    val profile: StateFlow<UserProfileEntity?> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customThemes: StateFlow<List<CustomThemeEntity>> = repository.customThemesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listOrderStore = ListOrderStore(application)

    val habits: StateFlow<List<HabitEntity>> = combine(
        repository.habitsFlow,
        listOrderStore.habitsOrder
    ) { items, order ->
        ListOrderStore.applyOrder(items, order) { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habitLogs: StateFlow<List<HabitLogEntity>> = repository.habitLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskEntity>> = combine(
        repository.tasksFlow,
        listOrderStore.tasksOrder
    ) { items, order ->
        ListOrderStore.applyOrder(items, order) { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plannerEvents: StateFlow<List<PlannerEventEntity>> = repository.plannerEventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repository.focusSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trainingRoutines: StateFlow<List<TrainingRoutineEntity>> = repository.trainingRoutinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trainingLogs: StateFlow<List<TrainingLogEntity>> = repository.trainingLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trainingStore = TrainingStore(application)
    val customExercises: StateFlow<List<ExerciseLibraryItem>> = trainingStore.customExercises
    val favoriteExerciseIds: StateFlow<Set<String>> = trainingStore.favoriteExerciseIds
    val favoriteRoutineIds: StateFlow<Set<String>> = trainingStore.favoriteRoutineIds
    val workoutSchedules: StateFlow<List<WorkoutScheduleItem>> = trainingStore.schedules
    val activeWorkoutSession: StateFlow<ActiveWorkoutSession?> = trainingStore.activeSession
    val workoutSessionRecords: StateFlow<List<WorkoutSessionRecord>> = trainingStore.sessionRecords

    val clockStore = ClockPreferencesStore(application)
    val clockSettings: StateFlow<ClockSettings> = clockStore.settings
    val alarmMeta: StateFlow<Map<Long, AlarmMeta>> = clockStore.alarmMeta

    val soundStore = SoundPreferencesStore(application)
    val soundPreferences: StateFlow<SoundPreferences> = soundStore.preferences
    val previewingSoundId: StateFlow<String?> = SoundManager.previewingSoundId
    private val _soundImportError = MutableStateFlow<String?>(null)
    val soundImportError: StateFlow<String?> = _soundImportError.asStateFlow()

    val alarms: StateFlow<List<AlarmEntity>> = repository.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationLogEntity>> = repository.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sleepSchedules: StateFlow<List<SleepScheduleEntity>> = repository.sleepSchedulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sleepRecords: StateFlow<List<SleepRecordEntity>> = repository.sleepRecordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSleepRecord: StateFlow<SleepRecordEntity?> = repository.activeSleepFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val countdowns: StateFlow<List<CountdownEntity>> = repository.countdownsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalGoals: StateFlow<List<PersonalGoalEntity>> = repository.personalGoalsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goalMilestones: StateFlow<List<GoalMilestoneEntity>> = repository.goalMilestonesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsGoals: StateFlow<List<SavingsGoalEntity>> = repository.savingsGoalsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsContributions: StateFlow<List<SavingsContributionEntity>> = repository.savingsContributionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wallets: StateFlow<List<WalletEntity>> = repository.walletsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walletTransactions: StateFlow<List<WalletTransactionEntity>> = repository.walletTransactionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walletCategories: StateFlow<List<WalletCategoryEntity>> = repository.walletCategoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exchangeRates: StateFlow<List<ExchangeRateEntryEntity>> = repository.exchangeRatesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _secondaryScreen = MutableStateFlow<SecondaryScreen?>(null)
    val secondaryScreen: StateFlow<SecondaryScreen?> = _secondaryScreen.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private var timerJob: Job? = null
    private var toastJob: Job? = null

    private val glassPrefs = getApplication<Application>().getSharedPreferences("system_glass_prefs", android.content.Context.MODE_PRIVATE)
    private val _glassConfig = MutableStateFlow(
        GlassAppearanceConfig(
            glassOpacity = glassPrefs.getFloat("glass_opacity", 0.62f).coerceIn(0.28f, 0.92f),
            blurIntensity = glassPrefs.getFloat("blur_intensity", 0.72f).coerceIn(0.15f, 1.0f),
            ambientLightingEnabled = glassPrefs.getBoolean("ambient_lighting", true),
            cardBorderStyle = CardBorderStyle.fromName(glassPrefs.getString("card_border_style", CardBorderStyle.SPECULAR.name).orEmpty())
        )
    )
    val glassConfig: StateFlow<GlassAppearanceConfig> = _glassConfig.asStateFlow()

    private val _authUiState = MutableStateFlow(GoogleAuthUiState())
    val authUiState: StateFlow<GoogleAuthUiState> = _authUiState.asStateFlow()

    private val _authScreenStep = MutableStateFlow(AuthScreenStep.CHOICE)
    val authScreenStep: StateFlow<AuthScreenStep> = _authScreenStep.asStateFlow()

    private val _emailAuthState = MutableStateFlow(EmailAuthUiState())
    val emailAuthState: StateFlow<EmailAuthUiState> = _emailAuthState.asStateFlow()

    private val _isAuthChecked = MutableStateFlow(false)
    val isAuthChecked: StateFlow<Boolean> = _isAuthChecked.asStateFlow()

    /** Session-only safety bypass for testing; intentionally not persisted so cold starts show AuthScreen again if signed out. */
    private val _isGuestSession = MutableStateFlow(false)
    val isGuestSession: StateFlow<Boolean> = _isGuestSession.asStateFlow()

    /** True while swapping local Room database and preference stores between accounts or Guest Mode. */
    private val _isSwitchingAccount = MutableStateFlow(false)
    val isSwitchingAccount: StateFlow<Boolean> = _isSwitchingAccount.asStateFlow()

    private val _cloudBackupState = MutableStateFlow(CloudBackupUiState())
    val cloudBackupState: StateFlow<CloudBackupUiState> = _cloudBackupState.asStateFlow()

    private val _resumeSyncDialogState = MutableStateFlow(ResumeSyncDialogUiState())
    val resumeSyncDialogState: StateFlow<ResumeSyncDialogUiState> = _resumeSyncDialogState.asStateFlow()

    private val syncManager = AccountSyncManager(
        context = getApplication(),
        db = repository.db,
        repository = repository,
        clockStore = clockStore,
        soundStore = soundStore,
        trainingStore = trainingStore,
        listOrderStore = listOrderStore,
        scope = viewModelScope,
        onExportGlassSettings = ::exportGlassSettingsJson,
        onApplyGlassSettings = ::applyGlassSettingsJson,
        onResetGlassSettings = ::resetGlassSettingsToDefaults,
        onRemoteDataApplied = {
            viewModelScope.launch {
                val prof = repository.getProfileOnce()
                if (prof != null) {
                    SoundManager.applySettings(prof)
                    SystemAlarmScheduler.scheduleAll(getApplication(), prof)
                }
                SoundManager.applySoundPreferences(soundStore.preferences.value)
                refreshWidget()
                refreshCloudBackupStatus(force = true)
            }
        }
    )
    val syncUiState: StateFlow<SyncUiState> = syncManager.syncState

    private var syncObserverJob: Job? = null

    private val profileSeparationStore = AccountProfileSeparationStore(application)
    private val workspaceStore = AccountWorkspaceStore(application)
    private val authTransitionMutex = Mutex()
    private val authCoordinator = AuthTransitionCoordinator(authTransitionMutex)

    private var lastObservedAuthUid: String? = null
    private var firebaseAuth: FirebaseAuth? = null
    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val account = auth.currentUser.toGoogleAccountInfo()
        if (account != null) {
            _isAuthChecked.value = true
            // Do NOT publish the incoming account or clear Guest Mode here.
            // Identity, workspace, Room DB, and sync are published atomically only after switch succeeds.
            if (_isInitialized.value) {
                activateSignedInAccount(account)
            }
        } else {
            _isAuthChecked.value = true
            syncManager.stop()
            // Avoid overwriting UI identity mid-transition (signOutGoogle / continueWithoutAccount manage it atomically).
            if (!authCoordinator.isTransitionLocked()) {
                lastObservedAuthUid = null
                authCoordinator.recordSignedOutOrGuest(guestSession = _isGuestSession.value)
                _cloudBackupState.value = CloudBackupUiState()
                _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                _authUiState.update { current ->
                    current.copy(account = null)
                }
            }
        }
    }

    init {
        firebaseAuth = GoogleAuthManager.getFirebaseAuthOrNull(getApplication())
        val initialAccount = firebaseAuth?.currentUser.toGoogleAccountInfo()
        firebaseAuth?.addAuthStateListener(authStateListener)
        _isAuthChecked.value = true

        viewModelScope.launch {
            NotificationHelper.createChannels(getApplication())
            var prof = repository.ensureInitialized()
            val prefs = getApplication<Application>().getSharedPreferences("system_ui_prefs", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("applied_glassmorphism_v1", false)) {
                prof = repository.updateProfile {
                    it.copy(
                        appearanceMode = AppearanceMode.DARK.name,
                        backgroundPreset = BackgroundPreset.DEEP_CHARCOAL.name,
                        lightBackgroundPreset = LightBackgroundPreset.SOFT_WHITE.name,
                        accentPreset = AccentPreset.ELECTRIC_BLUE.name,
                        customAccentArgb = 0xFF60A5FAL,
                        glassStyle = GlassSurfaceStyle.FROSTED.name,
                        activeThemePreset = "",
                        activeCustomThemeId = 0L
                    )
                }
                prefs.edit().putBoolean("applied_glassmorphism_v1", true).apply()
            }
            SoundManager.initialize(getApplication())
            workspaceStore.inferAndPersistInitialScopeIfNeeded(
                signedInUid = initialAccount?.uid,
                syncLocalOwnerUid = syncManager.getCurrentLocalOwnerUid()
            )
            // Ensure the live local workspace matches the current auth state before publishing identity or starting sync.
            var initialSwitchSucceeded = false
            authCoordinator.runExclusive {
                initialSwitchSucceeded = switchWorkspaceTo(
                    targetUid = initialAccount?.uid,
                    incomingAccount = initialAccount
                )
                if (initialSwitchSucceeded) {
                    lastObservedAuthUid = initialAccount?.uid
                    authCoordinator.seedInitialState(account = initialAccount, guestSession = false)
                    _authUiState.update { it.copy(account = initialAccount) }
                } else {
                    authCoordinator.seedInitialState(account = null, guestSession = false)
                }
            }
            val activeProf = repository.getProfileOnce() ?: prof
            SoundManager.applySoundPreferences(soundStore.preferences.value)
            SoundManager.applySettings(activeProf)
            SystemAlarmScheduler.scheduleAll(getApplication(), activeProf)
            _isInitialized.value = true
            refreshWidget()
            if (initialSwitchSucceeded && initialAccount != null) {
                syncManager.startForAccount(initialAccount)
            } else {
                syncManager.stop()
            }
            startSyncChangeObserver()
        }
    }

    override fun onCleared() {
        syncObserverJob?.cancel()
        syncManager.stop()
        firebaseAuth?.removeAuthStateListener(authStateListener)
        super.onCleared()
    }

    fun syncNow() {
        syncManager.syncNow(reason = "manual")
    }

    private fun startSyncChangeObserver() {
        if (syncObserverJob != null) return
        syncObserverJob = viewModelScope.launch {
            val core1 = combine(
                repository.profileFlow,
                repository.customThemesFlow,
                repository.habitsFlow,
                repository.habitLogsFlow,
                repository.tasksFlow
            ) { p, ct, h, hl, t -> listOf(p, ct, h, hl, t).hashCode() }
            val core2 = combine(
                repository.plannerEventsFlow,
                repository.focusSessionsFlow,
                repository.trainingRoutinesFlow,
                repository.trainingLogsFlow,
                repository.alarmsFlow
            ) { pe, fs, tr, tl, a -> listOf(pe, fs, tr, tl, a).hashCode() }
            val core3 = combine(
                repository.sleepSchedulesFlow,
                repository.sleepRecordsFlow,
                repository.countdownsFlow,
                repository.personalGoalsFlow,
                repository.goalMilestonesFlow
            ) { ss, sr, cd, pg, gm -> listOf(ss, sr, cd, pg, gm).hashCode() }
            val core4 = combine(
                repository.savingsGoalsFlow,
                repository.savingsContributionsFlow,
                repository.walletsFlow,
                repository.walletTransactionsFlow,
                repository.walletCategoriesFlow
            ) { sg, sc, w, wt, wc -> listOf(sg, sc, w, wt, wc).hashCode() }
            val settings1 = combine(
                _glassConfig,
                clockStore.settings,
                clockStore.alarmMeta,
                soundStore.preferences,
                trainingStore.customExercises
            ) { g, cs, am, sp, ce ->
                // Exclude device-local importedSounds metadata so adding a local audio file won't trigger a cloud push.
                listOf(g, cs, am, sp.copy(importedSounds = emptyList()), ce).hashCode()
            }
            val settings2 = combine(
                trainingStore.favoriteExerciseIds,
                trainingStore.favoriteRoutineIds,
                trainingStore.schedules,
                trainingStore.sessionRecords,
                combine(listOrderStore.habitsOrder, listOrderStore.tasksOrder) { ho, to -> ho to to }
            ) { fe, fr, ws, wr, lo -> listOf(fe, fr, ws, wr, lo).hashCode() }

            combine(
                combine(core1, core2) { a, b -> a * 31 + b },
                combine(core3, core4) { a, b -> a * 31 + b },
                combine(settings1, settings2) { a, b -> a * 31 + b }
            ) { g1, g2, g3 -> (g1 * 31 + g2) * 31 + g3 }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    syncManager.onLocalDataChanged()
                }
        }
    }

    private fun exportGlassSettingsJson(): JSONObject {
        val g = _glassConfig.value
        return JSONObject().apply {
            put("glassOpacity", g.glassOpacity.toDouble())
            put("blurIntensity", g.blurIntensity.toDouble())
            put("ambientLightingEnabled", g.ambientLightingEnabled)
            put("cardBorderStyle", g.cardBorderStyle.name)
        }
    }

    private fun applyGlassSettingsJson(obj: JSONObject) {
        val opacity = obj.optDouble("glassOpacity", _glassConfig.value.glassOpacity.toDouble()).toFloat().coerceIn(0.28f, 0.92f)
        val blur = obj.optDouble("blurIntensity", _glassConfig.value.blurIntensity.toDouble()).toFloat().coerceIn(0.15f, 1.0f)
        val ambient = obj.optBoolean("ambientLightingEnabled", _glassConfig.value.ambientLightingEnabled)
        val border = CardBorderStyle.fromName(obj.optString("cardBorderStyle", _glassConfig.value.cardBorderStyle.name))
        _glassConfig.value = GlassAppearanceConfig(
            glassOpacity = opacity,
            blurIntensity = blur,
            ambientLightingEnabled = ambient,
            cardBorderStyle = border
        )
        glassPrefs.edit()
            .putFloat("glass_opacity", opacity)
            .putFloat("blur_intensity", blur)
            .putBoolean("ambient_lighting", ambient)
            .putString("card_border_style", border.name)
            .apply()
    }

    private fun resetGlassSettingsToDefaults() {
        val defaultGlass = GlassAppearanceConfig()
        _glassConfig.value = defaultGlass
        glassPrefs.edit()
            .putFloat("glass_opacity", defaultGlass.glassOpacity)
            .putFloat("blur_intensity", defaultGlass.blurIntensity)
            .putBoolean("ambient_lighting", defaultGlass.ambientLightingEnabled)
            .putString("card_border_style", defaultGlass.cardBorderStyle.name)
            .apply()
    }

    private fun exportPortableWorkspaceSettings(): JSONObject = JSONObject().apply {
        put("glass", exportGlassSettingsJson())
        put("clock", clockStore.exportPortableJson())
        put("sound", soundStore.exportPortableJson())
        put("training", trainingStore.exportPortableJson())
    }

    private fun applyPortableWorkspaceSettings(obj: JSONObject) {
        obj.optJSONObject("glass")?.let { applyGlassSettingsJson(it) }
        obj.optJSONObject("clock")?.let { clockStore.applyPortableJson(it) }
        obj.optJSONObject("sound")?.let { soundStore.applyPortableJson(it) }
        obj.optJSONObject("training")?.let { trainingStore.applyPortableJson(it) }
    }

    private fun resetPortableWorkspaceSettings() {
        resetGlassSettingsToDefaults()
        clockStore.resetToDefaults()
        soundStore.restoreDefaults(keepImportedFiles = true)
        trainingStore.resetToDefaults()
    }

    /**
     * Atomically saves the outgoing account's (or Guest's) full local workspace and loads the
     * target account's (or Guest's) isolated workspace while cloud sync is paused.
     * Returns `true` if switching succeeded (or was already on the target scope), or `false` if
     * persisting the outgoing workspace failed so callers can abort without data loss or leaks.
     * Caller must hold [authTransitionMutex].
     */
    private suspend fun switchWorkspaceTo(
        targetUid: String?,
        incomingAccount: GoogleAccountInfo?
    ): Boolean {
        var didSwitch = false
        var previousScope: String? = null
        var switchError: String? = null
        syncManager.runWithSyncPaused {
            val result = workspaceStore.switchWorkspace(
                db = repository.db,
                repository = repository,
                targetUid = targetUid,
                exportPortableSettings = ::exportPortableWorkspaceSettings,
                applyPortableSettings = ::applyPortableWorkspaceSettings,
                resetPortableSettings = ::resetPortableWorkspaceSettings
            )
            if (result.errorMessage != null) {
                switchError = result.errorMessage
                return@runWithSyncPaused
            }
            didSwitch = result.switched
            previousScope = result.previousScope

            if (result.switched) {
                val loadedProfile = repository.getProfileOnce() ?: repository.ensureInitialized()
                if (!result.restoredExistingSnapshot) {
                    if (targetUid == null) {
                        val guestIdentity = profileSeparationStore.loadGuestIdentity()
                        repository.updateProfile { guestIdentity.applyTo(it) }
                    } else {
                        val savedIdentity = profileSeparationStore.loadAccountIdentity(targetUid)
                        val fallbackIdentity = savedIdentity ?: ProfileIdentitySnapshot(
                            name = incomingAccount?.displayName?.ifBlank { ProfileIdentitySnapshot.DEFAULT_NAME }
                                ?: ProfileIdentitySnapshot.DEFAULT_NAME,
                            username = "",
                            email = incomingAccount?.email.orEmpty(),
                            avatarIndex = 0,
                            customAvatarPath = ""
                        )
                        repository.updateProfile { fallbackIdentity.applyTo(it) }
                    }
                } else if (incomingAccount != null) {
                    val shouldFillName = (loadedProfile.name.isBlank() || loadedProfile.name == ProfileIdentitySnapshot.DEFAULT_NAME) &&
                        incomingAccount.displayName.isNotBlank()
                    val shouldFillEmail = loadedProfile.email.isBlank() && incomingAccount.email.isNotBlank()
                    if (shouldFillName || shouldFillEmail) {
                        repository.updateProfile {
                            it.copy(
                                name = if (shouldFillName) incomingAccount.displayName else it.name,
                                email = if (shouldFillEmail) incomingAccount.email else it.email
                            )
                        }
                    }
                }
            }

            profileSeparationStore.setGuestModeActive(targetUid == null)
            listOrderStore.activateScopeForAccount(targetUid)
            syncManager.setActiveWorkspaceOwner(targetUid)
        }

        val err = switchError
        if (err != null) {
            _authUiState.update { it.copy(isBusy = false, errorMessage = err, statusMessage = null) }
            showToast(err)
            SoundManager.playInteraction(SoundInteractionType.ERROR)
            return false
        }

        if (didSwitch) {
            previousScope?.let { outgoingScope ->
                SystemAlarmScheduler.cancelActiveOsSnoozeIntentsForScope(getApplication(), outgoingScope)
            }
            val updatedProf = repository.getProfileOnce()
            if (updatedProf != null) {
                SoundManager.applySettings(updatedProf)
                SystemAlarmScheduler.scheduleAll(getApplication(), updatedProf)
            }
            SystemAlarmScheduler.restorePendingSnoozes(getApplication(), repository.db)
            SoundManager.applySoundPreferences(soundStore.preferences.value)
            refreshWidget()
        }
        return true
    }

    private fun activateSignedInAccount(
        account: GoogleAccountInfo,
        onPublished: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            val outcome = authCoordinator.activateAccount(
                incoming = account,
                needsWorkspaceSwitch = workspaceStore::needsSwitch,
                switchWorkspace = { targetUid, incoming ->
                    switchWorkspaceTo(targetUid = targetUid, incomingAccount = incoming)
                },
                onTransitionStarted = {
                    _isSwitchingAccount.value = true
                },
                onPublishAccount = { published, uidChanged ->
                    if (uidChanged || lastObservedAuthUid != published.uid) {
                        lastObservedAuthUid = published.uid
                        _cloudBackupState.value = CloudBackupUiState()
                        _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                    }
                    _isGuestSession.value = false
                    _authUiState.update { current ->
                        current.copy(
                            account = published,
                            isBusy = false,
                            errorMessage = null,
                            statusMessage = null
                        )
                    }
                },
                onStartSync = { published ->
                    syncManager.startForAccount(published)
                },
                onSwitchFailed = { previous, preservedGuest ->
                    _isGuestSession.value = preservedGuest
                    _authUiState.update { current ->
                        current.copy(
                            account = previous,
                            isBusy = false
                        )
                    }
                },
                onTransitionFinished = {
                    _isSwitchingAccount.value = false
                }
            )
            if (outcome.succeeded) {
                onPublished?.invoke()
            }
        }
    }

    fun reorderHabits(visibleOrderedIds: List<Long>) {
        val allIds = habits.value.map { it.id }
        listOrderStore.commitVisibleHabitsOrder(allIds, visibleOrderedIds)
    }

    fun reorderTasks(visibleOrderedIds: List<Long>) {
        val allIds = tasks.value.map { it.id }
        listOrderStore.commitVisibleTasksOrder(allIds, visibleOrderedIds)
    }

    fun continueWithoutAccount() {
        if (_authUiState.value.isBusy) return
        viewModelScope.launch {
            _isSwitchingAccount.value = true
            try {
                authTransitionMutex.withLock {
                    val activeAccount = _authUiState.value.account ?: firebaseAuth?.currentUser.toGoogleAccountInfo()
                    val outgoingOwnerUid = activeAccount?.uid?.takeIf { it.isNotBlank() }
                        ?: syncManager.getCurrentLocalOwnerUid()

                    if (activeAccount != null) {
                        val beforeSignOutProfile = repository.getProfileOnce()
                        if (beforeSignOutProfile != null && !profileSeparationStore.isGuestModeActive()) {
                            profileSeparationStore.saveAccountIdentity(
                                activeAccount.uid,
                                ProfileIdentitySnapshot.fromProfile(beforeSignOutProfile)
                            )
                        }
                        syncManager.flushBeforeSignOut()
                        syncManager.stop()
                        val switched = switchWorkspaceTo(targetUid = null, incomingAccount = null)
                        if (!switched) {
                            syncManager.startForAccount(activeAccount)
                            return@withLock
                        }
                        GoogleAuthManager.signOut(getApplication())
                        lastObservedAuthUid = null
                        _cloudBackupState.value = CloudBackupUiState()
                        _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                        _authScreenStep.value = AuthScreenStep.CHOICE
                        _emailAuthState.value = EmailAuthUiState()
                    } else {
                        if (outgoingOwnerUid.isNotBlank() && !profileSeparationStore.isGuestModeActive()) {
                            repository.getProfileOnce()?.let { prof ->
                                profileSeparationStore.saveAccountIdentity(
                                    outgoingOwnerUid,
                                    ProfileIdentitySnapshot.fromProfile(prof)
                                )
                            }
                        }
                        syncManager.stop()
                        val switched = switchWorkspaceTo(targetUid = null, incomingAccount = null)
                        if (!switched) {
                            return@withLock
                        }
                    }

                    _authUiState.update {
                        it.copy(
                            account = null,
                            isBusy = false,
                            errorMessage = null,
                            statusMessage = null
                        )
                    }
                    authCoordinator.recordSignedOutOrGuest(guestSession = true)
                    _isGuestSession.value = true
                    SoundManager.playInteraction(SoundInteractionType.BUTTON)
                }
            } finally {
                _isSwitchingAccount.value = false
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_authUiState.value.isBusy) return
        viewModelScope.launch {
            _authUiState.update {
                it.copy(isBusy = true, errorMessage = null, statusMessage = null)
            }
            try {
                when (val result = GoogleAuthManager.signInWithGoogle(activityContext)) {
                    is GoogleAuthResult.Success -> {
                        val label = result.account.displayName.ifBlank {
                            result.account.email.ifBlank { "Google Account" }
                        }
                        // Defer publishing account identity until workspace switch succeeds.
                        activateSignedInAccount(result.account) {
                            showToast("Signed in as $label")
                            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                        }
                    }
                    is GoogleAuthResult.Cancelled -> {
                        _authUiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = null,
                                statusMessage = result.note
                            )
                        }
                    }
                    is GoogleAuthResult.Error -> {
                        _authUiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = result.message,
                                statusMessage = null
                            )
                        }
                        showToast(result.message)
                    }
                }
            } finally {
                _authUiState.update { current ->
                    if (current.isBusy) current.copy(isBusy = false) else current
                }
            }
        }
    }

    fun signOutGoogle(context: Context) {
        if (_authUiState.value.isBusy) return
        viewModelScope.launch {
            _isSwitchingAccount.value = true
            _authUiState.update {
                it.copy(isBusy = true, errorMessage = null, statusMessage = null)
            }
            try {
                val warning = authTransitionMutex.withLock {
                    val signingOutAccount = _authUiState.value.account ?: firebaseAuth?.currentUser.toGoogleAccountInfo()
                    val signingOutUid = signingOutAccount?.uid?.takeIf { it.isNotBlank() }
                        ?: syncManager.getCurrentLocalOwnerUid()
                    // Flush any pending local changes to Firestore before detaching auth session.
                    syncManager.flushBeforeSignOut()
                    syncManager.stop()
                    val currentProfile = repository.getProfileOnce()
                    if (currentProfile != null && signingOutUid.isNotBlank() && !profileSeparationStore.isGuestModeActive()) {
                        profileSeparationStore.saveAccountIdentity(
                            signingOutUid,
                            ProfileIdentitySnapshot.fromProfile(currentProfile)
                        )
                    }
                    // Save outgoing account workspace and isolate live storage to Guest before clearing auth.
                    val switched = switchWorkspaceTo(targetUid = null, incomingAccount = null)
                    if (!switched) {
                        if (signingOutAccount != null) {
                            syncManager.startForAccount(signingOutAccount)
                        }
                        return@withLock null
                    }
                    val signOutWarning = GoogleAuthManager.signOut(context)
                    lastObservedAuthUid = null
                    _isGuestSession.value = false
                    _authScreenStep.value = AuthScreenStep.CHOICE
                    _emailAuthState.value = EmailAuthUiState()
                    _cloudBackupState.value = CloudBackupUiState()
                    _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                    _authUiState.update {
                        it.copy(
                            account = null,
                            isBusy = false,
                            errorMessage = null,
                            statusMessage = signOutWarning
                        )
                    }
                    authCoordinator.recordSignedOutOrGuest(guestSession = false)
                    signOutWarning
                }
                if (_authUiState.value.errorMessage == null) {
                    showToast(warning ?: "Signed out")
                    SoundManager.playInteraction(SoundInteractionType.BUTTON)
                }
            } finally {
                _authUiState.update { if (it.isBusy) it.copy(isBusy = false) else it }
                _isSwitchingAccount.value = false
            }
        }
    }

    fun clearAuthMessages() {
        _authUiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    // ---- Email/Password Auth ----

    fun openEmailAuth() {
        clearAuthMessages()
        _emailAuthState.value = EmailAuthUiState()
        _authScreenStep.value = AuthScreenStep.EMAIL
    }

    fun backToAuthChoice() {
        _emailAuthState.update { it.copy(errorMessage = null, statusMessage = null, isBusy = false) }
        _authScreenStep.value = AuthScreenStep.CHOICE
    }

    fun updateEmailInput(value: String) {
        _emailAuthState.update { it.copy(email = value, errorMessage = null, statusMessage = null) }
    }

    fun updatePasswordInput(value: String) {
        _emailAuthState.update { it.copy(password = value, errorMessage = null, statusMessage = null) }
    }

    fun toggleEmailAuthMode() {
        _emailAuthState.update { it.copy(isCreateMode = !it.isCreateMode, errorMessage = null, statusMessage = null) }
    }

    fun clearEmailAuthMessages() {
        _emailAuthState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun submitEmailAuth(context: Context) {
        val current = _emailAuthState.value
        if (current.isBusy) return
        val validationError = EmailAuthManager.validateCredentials(current.email, current.password, current.isCreateMode)
        if (validationError != null) {
            _emailAuthState.update { it.copy(errorMessage = validationError, statusMessage = null) }
            return
        }
        viewModelScope.launch {
            _emailAuthState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            try {
                val result = if (current.isCreateMode) {
                    EmailAuthManager.createAccount(context, current.email, current.password)
                } else {
                    EmailAuthManager.signIn(context, current.email, current.password)
                }
                when (result) {
                    is EmailAuthResult.Success -> {
                        _emailAuthState.value = EmailAuthUiState()
                        _authScreenStep.value = AuthScreenStep.CHOICE
                        // Defer publishing account identity until workspace switch succeeds.
                        activateSignedInAccount(result.account) {
                            showToast(if (current.isCreateMode) "Account created" else "Signed in")
                            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                        }
                    }
                    is EmailAuthResult.Error -> {
                        _emailAuthState.update { it.copy(isBusy = false, errorMessage = result.message) }
                        SoundManager.playInteraction(SoundInteractionType.ERROR)
                    }
                }
            } finally {
                _emailAuthState.update { if (it.isBusy) it.copy(isBusy = false) else it }
            }
        }
    }

    fun sendEmailPasswordReset(context: Context) {
        val current = _emailAuthState.value
        if (current.isBusy) return
        val validationError = EmailAuthManager.validateEmailOnly(current.email)
        if (validationError != null) {
            _emailAuthState.update { it.copy(errorMessage = validationError, statusMessage = null) }
            return
        }
        viewModelScope.launch {
            _emailAuthState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            try {
                when (val result = EmailAuthManager.sendPasswordReset(context, current.email)) {
                    is EmailAuthResult.Success -> _emailAuthState.update {
                        it.copy(isBusy = false, statusMessage = "Password reset link sent to ${current.email.trim()}.")
                    }
                    is EmailAuthResult.Error -> _emailAuthState.update {
                        it.copy(isBusy = false, errorMessage = result.message)
                    }
                }
            } finally {
                _emailAuthState.update { if (it.isBusy) it.copy(isBusy = false) else it }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (_secondaryScreen.value != null) _secondaryScreen.value = null
        if (_selectedTab.value != tab) {
            _selectedTab.value = tab
            SoundManager.playInteraction(SoundInteractionType.NAVIGATION)
        }
    }

    fun openSecondary(screen: SecondaryScreen) {
        _secondaryScreen.value = screen
        SoundManager.playInteraction(SoundInteractionType.NAVIGATION)
    }

    fun closeSecondary() {
        SoundManager.stopPreview()
        _secondaryScreen.value = null
        SoundManager.playInteraction(SoundInteractionType.NAVIGATION)
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _toastMessage.value = message
        toastJob = viewModelScope.launch {
            delay(2600L)
            _toastMessage.value = null
        }
    }

    // ---- Profile, Avatar & Local Security ----

    fun updateProfileInfo(name: String, username: String, email: String) {
        val cleanName = name.trim().ifBlank { "User" }
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(name = cleanName, username = username.trim(), email = email.trim())
            }
            refreshWidget()
            showToast("Profile updated")
        }
    }

    fun saveCustomAvatar(uri: Uri) {
        viewModelScope.launch {
            val oldPath = profile.value?.customAvatarPath.orEmpty()
            val path = withContext(Dispatchers.IO) { AvatarStorage.saveAvatarFromUri(getApplication(), uri, oldPath) }
            if (path != null) {
                repository.updateProfile { it.copy(customAvatarPath = path) }
                showToast("Avatar updated")
            } else {
                showToast("Could not load selected image")
            }
        }
    }

    fun selectAvatarPreset(index: Int) {
        viewModelScope.launch {
            val oldPath = profile.value?.customAvatarPath.orEmpty()
            withContext(Dispatchers.IO) { AvatarStorage.deleteAvatarFile(oldPath) }
            repository.updateProfile { it.copy(avatarIndex = index.coerceIn(0, 7), customAvatarPath = "") }
        }
    }

    fun resetAvatar() {
        viewModelScope.launch {
            val oldPath = profile.value?.customAvatarPath.orEmpty()
            withContext(Dispatchers.IO) { AvatarStorage.deleteAvatarFile(oldPath) }
            repository.updateProfile { it.copy(customAvatarPath = "") }
            showToast("Avatar reset")
        }
    }

    fun setOrChangePasscode(currentPasscode: String, newPasscode: String): Boolean {
        val p = profile.value ?: return false
        if (newPasscode.trim().length < 4) {
            showToast("Passcode must be at least 4 characters")
            return false
        }
        if (p.passcodeEnabled && !SecurityUtils.verifyPassword(currentPasscode, p.passcodeSalt, p.passcodeHash)) {
            showToast("Current passcode is incorrect")
            return false
        }
        viewModelScope.launch(Dispatchers.Default) {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPassword(newPasscode.trim(), salt)
            repository.updateProfile {
                it.copy(passcodeHash = hash, passcodeSalt = salt, passcodeEnabled = true, isSessionLocked = false)
            }
            withContext(Dispatchers.Main) { showToast("Passcode saved") }
        }
        return true
    }

    fun disablePasscode(currentPasscode: String): Boolean {
        val p = profile.value ?: return false
        if (p.passcodeEnabled && !SecurityUtils.verifyPassword(currentPasscode, p.passcodeSalt, p.passcodeHash)) {
            showToast("Current passcode is incorrect")
            return false
        }
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(passcodeHash = "", passcodeSalt = "", passcodeEnabled = false, isSessionLocked = false)
            }
            showToast("App lock disabled")
        }
        return true
    }

    fun unlockSession(inputPasscode: String, onResult: (Boolean) -> Unit) {
        val p = profile.value ?: run { onResult(true); return }
        if (!p.passcodeEnabled) {
            onResult(true)
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val ok = SecurityUtils.verifyPassword(inputPasscode.trim(), p.passcodeSalt, p.passcodeHash)
            if (ok) {
                repository.updateProfile { it.copy(isSessionLocked = false) }
            }
            withContext(Dispatchers.Main) {
                if (!ok) SoundManager.playInteraction(SoundInteractionType.ERROR)
                onResult(ok)
            }
        }
    }

    fun lockSession() {
        viewModelScope.launch {
            val p = profile.value ?: return@launch
            if (p.passcodeEnabled) {
                repository.updateProfile { it.copy(isSessionLocked = true) }
                _secondaryScreen.value = null
                _selectedTab.value = AppTab.HOME
                showToast("Session locked")
            } else {
                showToast("Set a passcode in Account & Security to lock your session")
            }
        }
    }

    // ---- Appearance & Custom Themes ----

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(
                    appearanceMode = mode.name,
                    activeThemePreset = if (mode == AppearanceMode.CUSTOM) it.activeThemePreset else ""
                )
            }
        }
    }

    fun updateDarkBackground(bg: BackgroundPreset) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(backgroundPreset = bg.name, activeThemePreset = "", activeCustomThemeId = 0L)
            }
        }
    }

    fun updateLightBackground(bg: LightBackgroundPreset) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(lightBackgroundPreset = bg.name, activeThemePreset = "", activeCustomThemeId = 0L)
            }
        }
    }

    fun updateAccent(preset: AccentPreset, customArgb: Long) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(accentPreset = preset.name, customAccentArgb = customArgb or 0xFF000000L, activeThemePreset = "", activeCustomThemeId = 0L)
            }
        }
    }

    fun updateGlassStyle(style: GlassSurfaceStyle) {
        viewModelScope.launch { repository.updateProfile { it.copy(glassStyle = style.name) } }
    }

    fun updateGlassOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.28f, 0.92f)
        _glassConfig.value = _glassConfig.value.copy(glassOpacity = clamped)
        glassPrefs.edit().putFloat("glass_opacity", clamped).apply()
    }

    fun updateGlassBlurIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0.15f, 1.0f)
        _glassConfig.value = _glassConfig.value.copy(blurIntensity = clamped)
        glassPrefs.edit().putFloat("blur_intensity", clamped).apply()
    }

    fun updateGlassBorderStyle(style: CardBorderStyle) {
        _glassConfig.value = _glassConfig.value.copy(cardBorderStyle = style)
        glassPrefs.edit().putString("card_border_style", style.name).apply()
    }

    fun updateAmbientLighting(enabled: Boolean) {
        _glassConfig.value = _glassConfig.value.copy(ambientLightingEnabled = enabled)
        glassPrefs.edit().putBoolean("ambient_lighting", enabled).apply()
    }

    fun updateScheduleSwitch(enabled: Boolean, startH: Int, startM: Int, endH: Int, endM: Int) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(
                    autoSwitchEnabled = enabled,
                    lightStartHour = startH.coerceIn(0, 23),
                    lightStartMinute = startM.coerceIn(0, 59),
                    lightEndHour = endH.coerceIn(0, 23),
                    lightEndMinute = endM.coerceIn(0, 59)
                )
            }
        }
    }

    fun applyBuiltInPreset(preset: BuiltInThemePreset) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(
                    appearanceMode = preset.mode.name,
                    backgroundPreset = preset.darkBg.name,
                    lightBackgroundPreset = preset.lightBg.name,
                    accentPreset = preset.accentPreset.name,
                    customAccentArgb = preset.customAccentArgb,
                    activeThemePreset = preset.name,
                    activeCustomThemeId = 0L
                )
            }
            showToast("${preset.displayName} theme applied")
        }
    }

    fun saveAndApplyCustomTheme(id: Long, name: String, tokens: CustomThemeTokens) {
        viewModelScope.launch {
            val savedId = repository.saveCustomTheme(CustomThemeEntity.fromTokens(id, name, tokens))
            repository.updateProfile {
                it.copy(
                    appearanceMode = AppearanceMode.CUSTOM.name,
                    activeCustomThemeId = savedId,
                    activeThemePreset = ""
                )
            }
            showToast("Saved \"$name\"")
        }
    }

    fun applyCustomTheme(theme: CustomThemeEntity) {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(
                    appearanceMode = AppearanceMode.CUSTOM.name,
                    activeCustomThemeId = theme.id,
                    activeThemePreset = ""
                )
            }
            showToast("${theme.name} applied")
        }
    }

    fun deleteCustomTheme(theme: CustomThemeEntity) {
        viewModelScope.launch {
            repository.deleteCustomTheme(theme)
            showToast("Deleted \"${theme.name}\"")
        }
    }

    fun resetAppearance() {
        viewModelScope.launch {
            repository.updateProfile {
                it.copy(
                    appearanceMode = AppearanceMode.DARK.name,
                    autoSwitchEnabled = false,
                    accentPreset = AccentPreset.ELECTRIC_BLUE.name,
                    customAccentArgb = AccentPreset.ELECTRIC_BLUE.colorArgb,
                    backgroundPreset = BackgroundPreset.DEEP_CHARCOAL.name,
                    lightBackgroundPreset = LightBackgroundPreset.SOFT_WHITE.name,
                    glassStyle = GlassSurfaceStyle.FROSTED.name,
                    activeThemePreset = "",
                    activeCustomThemeId = 0L
                )
            }
            val defaultGlass = GlassAppearanceConfig()
            _glassConfig.value = defaultGlass
            glassPrefs.edit()
                .putFloat("glass_opacity", defaultGlass.glassOpacity)
                .putFloat("blur_intensity", defaultGlass.blurIntensity)
                .putBoolean("ambient_lighting", defaultGlass.ambientLightingEnabled)
                .putString("card_border_style", defaultGlass.cardBorderStyle.name)
                .apply()
            showToast("Appearance reset to default")
        }
    }

    // ---- General Settings & Dashboard Visibility ----

    fun updatePreferredCurrency(code: String) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(preferredCurrencyCode = code.uppercase()) }
            showToast("Default currency set to ${code.uppercase()}")
        }
    }

    fun updateDailyFocusTarget(minutes: Int) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(dailyFocusTargetMinutes = minutes.coerceIn(10, 480)) }
        }
    }

    fun updateDashboardVisibility(transform: (UserProfileEntity) -> UserProfileEntity) {
        viewModelScope.launch { repository.updateProfile(transform) }
    }

    fun updateTimeFormatMode(mode: TimeFormatMode) {
        clockStore.updateTimeFormatMode(mode)
        showToast("Time format: ${mode.label}")
    }

    fun updateQuietHours(
        enabled: Boolean,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        clockStore.updateQuietHours(enabled, startHour, startMinute, endHour, endMinute)
        showToast(
            if (enabled) "Quiet hours ${DateTimeUtils.formatTime(startHour, startMinute)} – ${DateTimeUtils.formatTime(endHour, endMinute)}"
            else "Quiet hours disabled"
        )
    }

    fun updateFocusReminderTime(hour: Int, minute: Int) {
        clockStore.updateFocusReminderTime(hour, minute)
        profile.value?.let { p ->
            SystemAlarmScheduler.scheduleAll(getApplication(), p)
        }
        showToast("Focus reminder set for ${DateTimeUtils.formatTime(hour, minute)}")
    }

    fun updateNotificationPrefs(
        daily: Boolean, focus: Boolean, deadline: Boolean, reset: Boolean, streak: Boolean, hour: Int, minute: Int
    ) {
        viewModelScope.launch {
            val updated = repository.updateProfile {
                it.copy(
                    notifDailyEnabled = daily, notifFocusEnabled = focus, notifDeadlineEnabled = deadline,
                    notifResetEnabled = reset, notifStreakEnabled = streak,
                    reminderHour = hour.coerceIn(0, 23), reminderMinute = minute.coerceIn(0, 59)
                )
            }
            SystemAlarmScheduler.scheduleAll(getApplication(), updated)
            showToast("Reminder settings updated")
        }
    }

    fun updateAudio(
        soundEnabled: Boolean, musicEnabled: Boolean, master: Float, sfx: Float, music: Float, muted: Boolean, mood: String
    ) {
        viewModelScope.launch {
            val updated = repository.updateProfile {
                it.copy(
                    soundEnabled = soundEnabled, musicEnabled = musicEnabled,
                    masterVolume = master.coerceIn(0f, 1f), sfxVolume = sfx.coerceIn(0f, 1f),
                    musicVolume = music.coerceIn(0f, 1f), isMuted = muted, musicMood = mood
                )
            }
            SoundManager.applySettings(updated)
        }
    }

    // ---- Premium Sound Library & Per-Interaction Customization ----

    private fun syncSoundPrefs() {
        SoundManager.applySoundPreferences(soundStore.preferences.value)
    }

    fun setMasterUiSoundsEnabled(enabled: Boolean) {
        soundStore.updateMasterUiSoundsEnabled(enabled)
        syncSoundPrefs()
        if (enabled) SoundManager.playInteraction(SoundInteractionType.TOGGLE)
    }

    fun setUiSoundVolume(volume: Float) {
        soundStore.updateUiVolume(volume)
        syncSoundPrefs()
    }

    fun setPreviewVolume(volume: Float) {
        soundStore.updatePreviewVolume(volume)
        syncSoundPrefs()
    }

    fun setGlobalAlarmVolume(volume: Float) {
        soundStore.updateAlarmVolume(volume)
        syncSoundPrefs()
    }

    fun setDefaultAlarmSound(soundId: String) {
        soundStore.updateDefaultAlarmSound(soundId)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.SELECT_OPTION)
        val label = SoundCatalog.resolveLabel(soundId, soundStore.preferences.value.importedSounds)
        showToast("Default alarm sound: $label")
    }

    fun setDefaultAlarmVibration(enabled: Boolean) {
        soundStore.updateAlarmVibrationDefault(enabled)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.TOGGLE)
    }

    fun setSingleUiSoundMode(enabled: Boolean) {
        soundStore.updateSingleUiSoundMode(enabled)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.TOGGLE)
        showToast(if (enabled) "One sound enabled for all buttons & taps" else "Per-interaction sounds enabled")
    }

    fun setSingleUiSound(soundId: String) {
        soundStore.setSingleUiSound(soundId, enableSingleMode = true)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.BUTTON)
        val label = SoundCatalog.resolveLabel(soundId, soundStore.preferences.value.importedSounds)
        showToast("All buttons & taps: $label")
    }

    fun setInteractionSoundEnabled(type: SoundInteractionType, enabled: Boolean) {
        soundStore.setInteractionEnabled(type, enabled)
        syncSoundPrefs()
        if (enabled) SoundManager.playInteraction(type)
    }

    fun setInteractionSoundSelection(type: SoundInteractionType, soundId: String) {
        soundStore.setInteractionSound(type, soundId)
        syncSoundPrefs()
        SoundManager.playInteraction(type)
        val label = SoundCatalog.resolveLabel(soundId, soundStore.preferences.value.importedSounds)
        showToast("${type.label}: $label")
    }

    fun setInteractionVolume(type: SoundInteractionType, volume: Float) {
        soundStore.setInteractionVolume(type, volume)
        syncSoundPrefs()
    }

    fun resetInteractionSound(type: SoundInteractionType) {
        soundStore.resetInteractionToDefault(type)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.SELECT_OPTION)
        showToast("${type.label} reset to default")
    }

    fun restoreAllSoundDefaults() {
        SoundManager.stopPreview()
        soundStore.restoreDefaults(keepImportedFiles = true)
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.SUCCESS)
        showToast("Sound settings restored to defaults")
    }

    fun previewSoundById(soundId: String, volumeOverride: Float? = null, customUri: String = "") {
        SoundManager.playPreview(getApplication(), soundId, volumeOverride, customUri)
    }

    fun stopSoundPreview() {
        SoundManager.stopPreview()
    }

    fun clearSoundImportError() {
        _soundImportError.value = null
    }

    fun importCustomSound(uri: Uri, replaceId: String? = null) {
        _soundImportError.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SoundImporter.importFromUri(getApplication(), uri, replaceId = replaceId)
            }
            when (result) {
                is SoundImportResult.Success -> {
                    if (replaceId != null) {
                        val old = soundStore.preferences.value.importedSounds.firstOrNull { it.id == replaceId }
                        old?.let { SoundManager.evictImportedSample(it.filePath) }
                        soundStore.replaceImportedSound(replaceId, result.sound)
                        showToast("Replaced sound: ${result.sound.displayName}")
                    } else {
                        soundStore.addImportedSound(result.sound)
                        showToast("Imported: ${result.sound.displayName}")
                    }
                    syncSoundPrefs()
                    SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                }
                is SoundImportResult.Failure -> {
                    _soundImportError.value = result.message
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                }
            }
        }
    }

    fun removeImportedSound(sound: ImportedSound) {
        SoundManager.stopPreview()
        SoundManager.evictImportedSample(sound.filePath)
        val removed = soundStore.removeImportedSound(sound.id)
        if (removed != null) {
            viewModelScope.launch(Dispatchers.IO) {
                SoundImporter.deleteFile(removed)
            }
        }
        syncSoundPrefs()
        SoundManager.playInteraction(SoundInteractionType.DELETE)
        showToast("Removed ${sound.displayName}")
    }

    fun updateAlarmSoundChoice(alarm: AlarmEntity, soundId: String, volume: Float? = null) {
        viewModelScope.launch {
            val prevMeta = clockStore.getAlarmMeta(alarm.id)
            val updatedMeta = prevMeta.copy(
                soundId = soundId,
                customSoundUri = "",
                customSoundTitle = "",
                volume = volume ?: prevMeta.volume
            )
            clockStore.saveAlarmMeta(alarm.id, updatedMeta)
            SoundManager.playInteraction(SoundInteractionType.SELECT_OPTION)
            val label = SoundCatalog.resolveLabel(soundId, soundStore.preferences.value.importedSounds)
            showToast("${alarm.label}: $label")
        }
    }

    // ---- Habits ----

    fun saveHabit(habit: HabitEntity) {
        if (habit.name.isBlank()) return
        viewModelScope.launch {
            val id = repository.saveHabit(habit.copy(name = habit.name.trim()))
            val saved = habit.copy(id = id, name = habit.name.trim())
            syncEntityAlarm(
                sourceType = "HABIT", sourceId = id, enabled = saved.reminderEnabled && !saved.isPaused,
                label = "Habit · ${saved.name}", category = "Habit",
                hour = saved.reminderHour, minute = saved.reminderMinute,
                repeatCsv = saved.repeatDaysCsv, soundType = saved.alarmSoundType,
                oneTimeEpochMs = 0L
            )
            refreshWidget()
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Habit saved")
        }
    }

    fun toggleHabitToday(habit: HabitEntity, epochDay: Long = DateTimeUtils.localEpochDay()) {
        viewModelScope.launch {
            val done = repository.toggleHabitCompletion(habit, epochDay)
            SoundManager.playInteraction(
                if (done) SoundInteractionType.COMPLETE_HABIT else SoundInteractionType.CHECKBOX
            )
            refreshWidget()
        }
    }

    fun incrementHabitProgress(habit: HabitEntity, delta: Int) {
        viewModelScope.launch {
            val completed = repository.incrementHabitProgress(habit, delta)
            if (completed) {
                SoundManager.playInteraction(SoundInteractionType.COMPLETE_HABIT)
                showToast("Habit goal reached")
            } else SoundManager.playInteraction(SoundInteractionType.BUTTON)
            refreshWidget()
        }
    }

    fun toggleHabitPause(habit: HabitEntity) {
        viewModelScope.launch {
            val next = habit.copy(isPaused = !habit.isPaused)
            repository.saveHabit(next)
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            syncEntityAlarm(
                "HABIT", habit.id, next.reminderEnabled && !next.isPaused,
                "Habit · ${next.name}", "Habit", next.reminderHour, next.reminderMinute,
                next.repeatDaysCsv, next.alarmSoundType, 0L
            )
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.getAlarmBySource("HABIT", habit.id)?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
            }
            repository.deleteHabit(habit)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            refreshWidget()
            showToast("Habit deleted")
        }
    }

    // ---- Tasks ----

    fun saveTask(task: TaskEntity) {
        if (task.title.isBlank()) return
        viewModelScope.launch {
            val id = repository.saveTask(task.copy(title = task.title.trim()))
            val triggerMs = if (task.reminderEnabled && task.dueEpochDay > 0L && !task.isCompleted && !task.isArchived) {
                DateTimeUtils.combineDayAndTimeMs(task.dueEpochDay, task.reminderHour, task.reminderMinute)
            } else 0L
            val repeatCsv = if (task.isRepeating) "1,2,3,4,5,6,7" else ""
            syncEntityAlarm(
                sourceType = "TASK", sourceId = id,
                enabled = task.reminderEnabled && !task.isCompleted && !task.isArchived,
                label = "Task · ${task.title.trim()}", category = "Task",
                hour = task.reminderHour, minute = task.reminderMinute,
                repeatCsv = repeatCsv, soundType = AlarmTone.SOFT_BELL.id,
                oneTimeEpochMs = if (repeatCsv.isEmpty()) triggerMs else 0L
            )
            refreshWidget()
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Task saved")
        }
    }

    fun toggleTaskComplete(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskComplete(task)
            if (!task.isCompleted) {
                SoundManager.playInteraction(SoundInteractionType.COMPLETE_TASK)
                repository.getAlarmBySource("TASK", task.id)?.let {
                    SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                    SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
                }
            } else SoundManager.playInteraction(SoundInteractionType.CHECKBOX)
            refreshWidget()
        }
    }

    fun archiveTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.saveTask(task.copy(isArchived = !task.isArchived))
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            showToast(if (!task.isArchived) "Task archived" else "Task restored")
            refreshWidget()
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.getAlarmBySource("TASK", task.id)?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
            }
            repository.deleteTask(task)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            refreshWidget()
            showToast("Task deleted")
        }
    }

    // ---- Planner & Calendar Events ----

    fun savePlannerEvent(event: PlannerEventEntity) {
        if (event.title.isBlank()) return
        viewModelScope.launch {
            val id = repository.savePlannerEvent(event.copy(title = event.title.trim()))
            val startMs = DateTimeUtils.combineDayAndTimeMs(event.epochDay, event.startHour, event.startMinute)
            val triggerMs = (startMs - event.reminderMinutesBefore * 60_000L).coerceAtLeast(0L)
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = triggerMs }
            syncEntityAlarm(
                sourceType = "EVENT", sourceId = id,
                enabled = event.reminderEnabled && !event.isAllDay && triggerMs > System.currentTimeMillis(),
                label = event.title.trim(), category = event.category,
                hour = cal.get(java.util.Calendar.HOUR_OF_DAY), minute = cal.get(java.util.Calendar.MINUTE),
                repeatCsv = "", soundType = AlarmTone.SOFT_BELL.id,
                oneTimeEpochMs = triggerMs
            )
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Event saved")
        }
    }

    fun togglePlannerEventDone(event: PlannerEventEntity) {
        viewModelScope.launch {
            repository.savePlannerEvent(event.copy(isCompleted = !event.isCompleted))
            SoundManager.playInteraction(
                if (!event.isCompleted) SoundInteractionType.COMPLETE_TASK else SoundInteractionType.CHECKBOX
            )
        }
    }

    fun movePlannerEventToDay(event: PlannerEventEntity, targetEpochDay: Long) {
        viewModelScope.launch {
            repository.savePlannerEvent(event.copy(epochDay = targetEpochDay))
            SoundManager.playInteraction(SoundInteractionType.CALENDAR_DATE)
            showToast("Rescheduled to ${DateTimeUtils.formatRelativeDay(targetEpochDay)}")
        }
    }

    fun deletePlannerEvent(event: PlannerEventEntity) {
        viewModelScope.launch {
            repository.getAlarmBySource("EVENT", event.id)?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
            }
            repository.deletePlannerEvent(event)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Event deleted")
        }
    }

    // ---- Focus Timer & Training ----

    fun setFocusLabel(label: String) {
        _timerState.value = _timerState.value.copy(label = label)
    }

    fun setFocusMinutes(minutes: Int) {
        val m = minutes.coerceIn(5, 180)
        _timerState.value = _timerState.value.copy(plannedMinutes = m, remainingSeconds = m * 60, isRunning = false, isBreakPhase = false)
    }

    fun toggleFocusTimer() {
        val cur = _timerState.value
        if (cur.isRunning) {
            timerJob?.cancel()
            _timerState.value = cur.copy(isRunning = false)
            SoundManager.playInteraction(SoundInteractionType.TIMER_STOP)
        } else {
            val start = if (cur.sessionStartedAt == 0L) System.currentTimeMillis() else cur.sessionStartedAt
            _timerState.value = cur.copy(isRunning = true, sessionStartedAt = start)
            SoundManager.playInteraction(SoundInteractionType.TIMER_START)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_timerState.value.isRunning && _timerState.value.remainingSeconds > 0) {
                    delay(1000L)
                    _timerState.value = _timerState.value.copy(remainingSeconds = (_timerState.value.remainingSeconds - 1).coerceAtLeast(0))
                }
                if (_timerState.value.remainingSeconds == 0 && _timerState.value.isRunning) {
                    completeFocusSession()
                }
            }
        }
    }

    fun resetFocusTimer() {
        timerJob?.cancel()
        val m = _timerState.value.plannedMinutes
        _timerState.value = _timerState.value.copy(remainingSeconds = m * 60, isRunning = false, isBreakPhase = false, sessionStartedAt = 0L)
        SoundManager.playInteraction(SoundInteractionType.TIMER_STOP)
    }

    fun finishFocusEarly() {
        val cur = _timerState.value
        val elapsedMins = ((cur.plannedMinutes * 60 - cur.remainingSeconds) / 60).coerceAtLeast(1)
        timerJob?.cancel()
        viewModelScope.launch {
            repository.logFocusSession(cur.label, "FOCUS", cur.plannedMinutes, elapsedMins, if (cur.sessionStartedAt > 0L) cur.sessionStartedAt else System.currentTimeMillis())
            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
            showToast("Logged ${elapsedMins}m focus session")
        }
        _timerState.value = cur.copy(remainingSeconds = cur.plannedMinutes * 60, isRunning = false, sessionStartedAt = 0L)
    }

    private fun completeFocusSession() {
        val cur = _timerState.value
        _timerState.value = cur.copy(isRunning = false, sessionStartedAt = 0L)
        if (!cur.isBreakPhase) {
            viewModelScope.launch {
                repository.logFocusSession(cur.label, "FOCUS", cur.plannedMinutes, cur.plannedMinutes, if (cur.sessionStartedAt > 0L) cur.sessionStartedAt else System.currentTimeMillis())
                SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                NotificationHelper.sendByType(getApplication(), NotificationHelper.TYPE_FOCUS_COMPLETE)
                showToast("Focus session completed (${cur.plannedMinutes}m)")
            }
        }
    }

    fun saveTrainingRoutine(routine: TrainingRoutineEntity) {
        if (routine.name.isBlank()) return
        viewModelScope.launch {
            val id = repository.saveTrainingRoutine(routine.copy(name = routine.name.trim()))
            syncEntityAlarm(
                "TRAINING", id, routine.reminderEnabled,
                "Training · ${routine.name.trim()}", "Training",
                routine.reminderHour, routine.reminderMinute, routine.scheduleDaysCsv, routine.alarmSoundType, 0L
            )
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Routine saved")
        }
    }

    fun deleteTrainingRoutine(routine: TrainingRoutineEntity) {
        viewModelScope.launch {
            repository.getAlarmBySource("TRAINING", routine.id)?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
            }
            repository.deleteTrainingRoutine(routine)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Routine deleted")
        }
    }

    fun logTrainingSession(routine: TrainingRoutineEntity, minutes: Int, sets: Int, volume: Float, summary: String) {
        viewModelScope.launch {
            repository.logTrainingSession(routine, minutes, sets, volume, summary)
            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
            showToast("Workout logged (${minutes}m)")
        }
    }

    fun duplicateTrainingRoutine(routine: TrainingRoutineEntity) {
        viewModelScope.launch {
            repository.saveTrainingRoutine(
                routine.copy(id = 0L, name = "${routine.name} (Copy)", createdAt = System.currentTimeMillis())
            )
            SoundManager.playInteraction(SoundInteractionType.ADD)
            showToast("Routine duplicated")
        }
    }

    fun toggleFavoriteRoutine(routineId: Long) {
        trainingStore.toggleFavoriteRoutine(routineId)
        SoundManager.playInteraction(SoundInteractionType.TOGGLE)
    }

    fun saveCustomExercise(item: ExerciseLibraryItem) {
        trainingStore.saveCustomExercise(item)
        SoundManager.playInteraction(SoundInteractionType.SAVE)
        showToast("Exercise saved")
    }

    fun deleteCustomExercise(id: String) {
        trainingStore.deleteCustomExercise(id)
        SoundManager.playInteraction(SoundInteractionType.DELETE)
        showToast("Custom exercise removed")
    }

    fun toggleFavoriteExercise(id: String) {
        trainingStore.toggleFavoriteExercise(id)
        SoundManager.playInteraction(SoundInteractionType.TOGGLE)
    }

    fun saveWorkoutSchedule(schedule: WorkoutScheduleItem) {
        trainingStore.saveSchedule(schedule)
        viewModelScope.launch {
            syncEntityAlarm(
                "TRAINING",
                schedule.routineId,
                schedule.isActive && schedule.reminderEnabled,
                "Training · ${schedule.routineName}",
                "Training",
                schedule.reminderHour,
                schedule.reminderMinute,
                schedule.weekdaysCsv,
                "SYSTEM_CHIME",
                0L
            )
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Schedule saved")
        }
    }

    fun deleteWorkoutSchedule(schedule: WorkoutScheduleItem) {
        trainingStore.deleteSchedule(schedule.id)
        viewModelScope.launch {
            repository.getAlarmBySource("TRAINING", schedule.routineId)?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
            }
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Schedule deleted")
        }
    }

    fun autoSaveWorkoutSession(session: ActiveWorkoutSession) {
        trainingStore.saveActiveSession(session)
    }

    fun discardActiveWorkoutSession() {
        trainingStore.clearActiveSession()
        SoundManager.playInteraction(SoundInteractionType.DELETE)
        showToast("Session discarded")
    }

    fun completeActiveWorkout(record: WorkoutSessionRecord) {
        val inserted = trainingStore.saveSessionRecord(record)
        trainingStore.clearActiveSession()
        if (!inserted) {
            showToast("Session already saved")
            return
        }
        viewModelScope.launch {
            val stubRoutine = TrainingRoutineEntity(
                id = record.routineId,
                name = record.routineName,
                category = record.category
            )
            val summary = record.exerciseSummaries.joinToString("\n")
            repository.logTrainingSession(
                stubRoutine,
                record.durationMinutes,
                record.totalSetsCompleted,
                record.totalVolumeKg,
                if (record.notes.isNotBlank()) "$summary\nNotes: ${record.notes}" else summary
            )
            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
            showToast("Saved ${record.routineName} (${record.durationMinutes}m)")
        }
    }

    // ---- Alarms & Notifications ----

    fun saveAlarm(
        alarm: AlarmEntity,
        meta: AlarmMeta? = null
    ) {
        viewModelScope.launch {
            val cleanLabel = alarm.label.trim().ifBlank { "Alarm" }
            val id = repository.saveAlarm(alarm.copy(label = cleanLabel))
            val saved = alarm.copy(id = id, label = cleanLabel)
            if (meta != null) {
                clockStore.saveAlarmMeta(id, meta)
            }
            SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), id, AlarmForegroundService.KIND_CUSTOM)
            if (saved.isEnabled) SystemAlarmScheduler.scheduleCustomAlarm(getApplication(), saved)
            else SystemAlarmScheduler.cancelCustomAlarm(getApplication(), id)
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast(if (saved.isEnabled) "Alarm scheduled for ${DateTimeUtils.formatTime(saved.hour, saved.minute)}" else "Alarm saved (off)")
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val next = alarm.copy(isEnabled = !alarm.isEnabled)
            repository.saveAlarm(next)
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            if (next.isEnabled) {
                SystemAlarmScheduler.scheduleCustomAlarm(getApplication(), next)
                showToast("Alarm enabled for ${DateTimeUtils.formatTime(next.hour, next.minute)}")
            } else {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), next.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), next.id, AlarmForegroundService.KIND_CUSTOM)
                showToast("Alarm paused")
            }
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            SystemAlarmScheduler.cancelCustomAlarm(getApplication(), alarm.id)
            SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), alarm.id, AlarmForegroundService.KIND_CUSTOM)
            clockStore.removeAlarmMeta(alarm.id)
            repository.deleteAlarm(alarm)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Alarm deleted")
        }
    }

    fun previewTone(tone: AlarmTone) = SoundManager.playAlarmPreview(getApplication(), tone)

    fun testAlarm(alarm: AlarmEntity) {
        val meta = clockStore.getAlarmMeta(alarm.id)
        val effectiveId = meta.soundId.ifBlank { SoundCatalog.mapLegacyAlarmToneId(alarm.soundType) }
        val effectiveVol = if (meta.volume > 0f) meta.volume else soundStore.preferences.value.alarmVolume
        SoundManager.playPreview(getApplication(), effectiveId, volumeOverride = effectiveVol, customUriString = meta.customSoundUri)
        showToast("Previewing ${alarm.label}")
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { repository.clearNotifications() }
    }

    private suspend fun syncEntityAlarm(
        sourceType: String, sourceId: Long, enabled: Boolean, label: String,
        category: String, hour: Int, minute: Int, repeatCsv: String, soundType: String, oneTimeEpochMs: Long
    ) {
        val existing = repository.getAlarmBySource(sourceType, sourceId)
        if (!enabled) {
            existing?.let {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), it.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), it.id, AlarmForegroundService.KIND_CUSTOM)
                repository.deleteAlarm(it)
            }
            return
        }
        val toSave = (existing ?: AlarmEntity(label = label, sourceType = sourceType, sourceId = sourceId)).copy(
            label = label, category = category, hour = hour, minute = minute,
            repeatDaysCsv = repeatCsv, soundType = soundType, isEnabled = true,
            oneTimeEpochMs = oneTimeEpochMs
        )
        val alarmId = repository.saveAlarm(toSave)
        SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), alarmId, AlarmForegroundService.KIND_CUSTOM)
        SystemAlarmScheduler.scheduleCustomAlarm(getApplication(), toSave.copy(id = alarmId))
    }

    // ---- Sleep ----

    fun saveSleepSchedule(schedule: SleepScheduleEntity) {
        viewModelScope.launch {
            val id = repository.saveSleepSchedule(schedule)
            SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), id, AlarmForegroundService.KIND_SLEEP_WAKE)
            SystemAlarmScheduler.scheduleSleepSchedule(getApplication(), schedule.copy(id = id))
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Sleep schedule saved")
        }
    }

    fun toggleSleepSchedule(schedule: SleepScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            val next = schedule.copy(isEnabled = enabled)
            repository.saveSleepSchedule(next)
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            if (enabled) {
                SystemAlarmScheduler.scheduleSleepSchedule(getApplication(), next)
            } else {
                SystemAlarmScheduler.cancelSleepSchedule(getApplication(), next.id)
                SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), next.id, AlarmForegroundService.KIND_SLEEP_WAKE)
            }
        }
    }

    fun deleteSleepSchedule(schedule: SleepScheduleEntity) {
        viewModelScope.launch {
            SystemAlarmScheduler.cancelSleepSchedule(getApplication(), schedule.id)
            SystemAlarmScheduler.cancelSnoozeAlarm(getApplication(), schedule.id, AlarmForegroundService.KIND_SLEEP_WAKE)
            repository.deleteSleepSchedule(schedule)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Schedule deleted")
        }
    }

    fun startSleepMode(schedule: SleepScheduleEntity?) {
        viewModelScope.launch {
            repository.startSleepMode(schedule)
            if (schedule?.autoDndInSleepMode == true) {
                SleepDndHelper.enableSleepDnd(getApplication())
            }
            SoundManager.playInteraction(SoundInteractionType.TIMER_START)
            showToast("Sleep Mode active")
        }
    }

    fun triggerSleepModeFromNotification(scheduleId: Long) {
        val schedule = sleepSchedules.value.firstOrNull { it.id == scheduleId } ?: sleepSchedules.value.firstOrNull()
        startSleepMode(schedule)
    }

    fun completeSleepMode() {
        viewModelScope.launch {
            val rec = repository.completeSleepMode()
            SleepDndHelper.restorePreviousDnd(getApplication())
            SoundManager.playInteraction(SoundInteractionType.SUCCESS)
            if (rec != null) showToast("Logged ${DomainCalculators.formatDurationMinutes(rec.estimatedDurationMinutes)} sleep")
        }
    }

    fun cancelSleepMode() {
        viewModelScope.launch {
            repository.cancelSleepMode()
            SleepDndHelper.restorePreviousDnd(getApplication())
            SoundManager.playInteraction(SoundInteractionType.TIMER_STOP)
            showToast("Sleep Mode ended")
        }
    }

    fun saveManualSleepRecord(day: Long, startMs: Long, endMs: Long, goalMins: Int, notes: String, editId: Long = 0L) {
        viewModelScope.launch {
            repository.saveManualSleepRecord(day, startMs, endMs, goalMins, notes, editId)
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Sleep record saved")
        }
    }

    fun deleteSleepRecord(record: SleepRecordEntity) {
        viewModelScope.launch {
            repository.deleteSleepRecord(record)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Sleep record deleted")
        }
    }

    // ---- Countdowns ----

    fun saveCountdown(item: CountdownEntity) {
        if (item.title.isBlank()) return
        viewModelScope.launch {
            repository.saveCountdown(item.copy(title = item.title.trim()))
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Countdown saved")
        }
    }

    fun pinCountdown(item: CountdownEntity) {
        viewModelScope.launch {
            repository.pinCountdown(item.id, !item.isPinned)
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            showToast(if (!item.isPinned) "Pinned to dashboard" else "Unpinned")
        }
    }

    fun archiveCountdown(item: CountdownEntity) {
        viewModelScope.launch {
            repository.saveCountdown(item.copy(isArchived = !item.isArchived, isPinned = if (!item.isArchived) false else item.isPinned))
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            showToast(if (!item.isArchived) "Countdown archived" else "Countdown restored")
        }
    }

    fun deleteCountdown(item: CountdownEntity) {
        viewModelScope.launch {
            repository.deleteCountdown(item)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Countdown deleted")
        }
    }

    // ---- Personal Goals ----

    fun savePersonalGoal(goal: PersonalGoalEntity) {
        if (goal.title.isBlank()) return
        viewModelScope.launch {
            val done = goal.isCompleted || (goal.targetValue > 0f && goal.currentValue >= goal.targetValue && goal.progressType != "MILESTONES")
            repository.savePersonalGoal(
                goal.copy(
                    title = goal.title.trim(),
                    isCompleted = done,
                    completedAt = if (done) (goal.completedAt ?: System.currentTimeMillis()) else null
                )
            )
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Goal saved")
        }
    }

    fun deletePersonalGoal(goal: PersonalGoalEntity) {
        viewModelScope.launch {
            repository.deletePersonalGoal(goal)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Goal deleted")
        }
    }

    fun addGoalMilestone(goalId: Long, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val order = goalMilestones.value.count { it.goalId == goalId }
            repository.saveMilestone(GoalMilestoneEntity(goalId = goalId, title = title.trim(), sortOrder = order))
            SoundManager.playInteraction(SoundInteractionType.ADD)
        }
    }

    fun toggleMilestone(m: GoalMilestoneEntity) {
        viewModelScope.launch {
            val nextDone = !m.isCompleted
            repository.saveMilestone(m.copy(isCompleted = nextDone, completedAt = if (nextDone) System.currentTimeMillis() else null))
            val siblings = goalMilestones.value.filter { it.goalId == m.goalId }.map { if (it.id == m.id) it.copy(isCompleted = nextDone) else it }
            val allDone = siblings.isNotEmpty() && siblings.all { it.isCompleted }
            val goal = personalGoals.value.firstOrNull { it.id == m.goalId }
            if (goal != null && goal.progressType == "MILESTONES") {
                repository.savePersonalGoal(goal.copy(isCompleted = allDone, completedAt = if (allDone) System.currentTimeMillis() else null))
            }
            SoundManager.playInteraction(
                if (nextDone) SoundInteractionType.COMPLETE_TASK else SoundInteractionType.CHECKBOX
            )
        }
    }

    fun deleteMilestone(m: GoalMilestoneEntity) {
        viewModelScope.launch {
            repository.deleteMilestone(m)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
        }
    }

    // ---- Savings Goals ----

    fun saveSavingsGoal(goal: SavingsGoalEntity) {
        if (goal.name.isBlank() || goal.targetAmountMinor <= 0L) return
        viewModelScope.launch {
            repository.saveSavingsGoal(goal.copy(name = goal.name.trim()))
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Savings goal saved")
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Savings goal deleted")
        }
    }

    fun recordSavingsEntry(
        goalId: Long, type: String, amountMinor: Long, dateEpochMs: Long,
        description: String, explicitWalletId: Long = 0L
    ) {
        viewModelScope.launch {
            val ok = repository.recordSavingsEntry(goalId, type, amountMinor, dateEpochMs, description, explicitWalletId = explicitWalletId)
            if (ok) {
                SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                showToast(
                    when (type) {
                        "CONTRIBUTION" -> "Contribution recorded"
                        "WITHDRAWAL" -> "Withdrawal recorded"
                        else -> "Correction saved"
                    }
                )
            } else {
                SoundManager.playInteraction(SoundInteractionType.ERROR)
                showToast("Enter a valid non-zero amount")
            }
        }
    }

    fun updateSavingsEntry(entry: SavingsContributionEntity) {
        viewModelScope.launch {
            repository.updateSavingsEntry(entry)
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Entry updated & balance recalculated")
        }
    }

    fun deleteSavingsEntry(entry: SavingsContributionEntity) {
        viewModelScope.launch {
            repository.deleteSavingsEntry(entry)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Entry removed & balance recalculated")
        }
    }

    // ---- Wallets & Transfers ----

    fun saveWallet(wallet: WalletEntity) {
        if (wallet.name.isBlank()) return
        viewModelScope.launch {
            repository.saveWallet(wallet.copy(name = wallet.name.trim(), currencyCode = wallet.currencyCode.uppercase()))
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Wallet saved")
        }
    }

    fun archiveWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            repository.saveWallet(wallet.copy(isArchived = !wallet.isArchived))
            SoundManager.playInteraction(SoundInteractionType.TOGGLE)
            showToast(if (!wallet.isArchived) "Wallet archived" else "Wallet restored")
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            repository.deleteWallet(wallet)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast("Wallet deleted")
        }
    }

    fun addWalletCategory(name: String, type: String) {
        viewModelScope.launch {
            repository.addWalletCategory(name, type)
            SoundManager.playInteraction(SoundInteractionType.ADD)
            showToast("Category added")
        }
    }

    fun recordWalletTransaction(tx: WalletTransactionEntity) {
        if (tx.amountMinor <= 0L) {
            SoundManager.playInteraction(SoundInteractionType.ERROR)
            showToast("Enter a valid positive amount")
            return
        }
        viewModelScope.launch {
            val ok = repository.recordWalletTransaction(tx)
            if (ok) {
                SoundManager.playInteraction(SoundInteractionType.SAVE)
                showToast(if (tx.id == 0L) "Transaction recorded" else "Transaction updated")
            } else {
                SoundManager.playInteraction(SoundInteractionType.ERROR)
            }
        }
    }

    fun deleteWalletTransaction(tx: WalletTransactionEntity) {
        viewModelScope.launch {
            repository.deleteWalletTransaction(tx)
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast(if (tx.transferGroupId.isNotBlank()) "Transfer removed from both wallets" else "Transaction deleted")
        }
    }

    fun recordWalletTransfer(
        fromWallet: WalletEntity,
        toWallet: WalletEntity,
        sourceAmountMinor: Long,
        exchangeRateText: String,
        dateEpochMs: Long,
        description: String
    ) {
        if (fromWallet.id == toWallet.id) {
            SoundManager.playInteraction(SoundInteractionType.ERROR)
            showToast("Choose two different wallets")
            return
        }
        val sameCurrency = fromWallet.currencyCode.equals(toWallet.currencyCode, ignoreCase = true)
        val destMinor = if (sameCurrency) {
            sourceAmountMinor
        } else {
            CurrencyUtils.convertMinorUnits(sourceAmountMinor, fromWallet.currencyCode, toWallet.currencyCode, exchangeRateText)
                ?: run {
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast("Enter a valid positive exchange rate")
                    return
                }
        }
        viewModelScope.launch {
            val ok = repository.recordWalletTransfer(
                fromWalletId = fromWallet.id,
                toWalletId = toWallet.id,
                sourceAmountMinor = sourceAmountMinor,
                destinationAmountMinor = destMinor,
                dateEpochMs = dateEpochMs,
                description = description,
                exchangeRateText = if (sameCurrency) "" else exchangeRateText.trim()
            )
            if (ok) {
                SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                showToast("Transfer completed")
            } else {
                SoundManager.playInteraction(SoundInteractionType.ERROR)
                showToast("Transfer failed — check amount and wallets")
            }
        }
    }

    fun saveManualExchangeRate(fromCode: String, toCode: String, rateText: String) {
        viewModelScope.launch {
            repository.saveExchangeRate(fromCode, toCode, rateText, isManual = true)
            SoundManager.playInteraction(SoundInteractionType.SAVE)
            showToast("Exchange rate saved")
        }
    }

    // ---- Backup / Restore & Reset ----

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                val json = BackupManager.exportToJson(repository.db)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }.isSuccess
            SoundManager.playInteraction(if (ok) SoundInteractionType.SUCCESS else SoundInteractionType.ERROR)
            showToast(if (ok) "Backup exported successfully" else "Export failed")
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Cannot read backup file")
                BackupManager.importFromJson(repository.db, json)
            }.getOrDefault(false)
            if (ok) {
                val prof = repository.getProfileOnce()
                if (prof != null) {
                    SoundManager.applySettings(prof)
                    SystemAlarmScheduler.scheduleAll(getApplication(), prof)
                }
                refreshWidget()
                SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                showToast("Backup restored successfully")
            } else {
                SoundManager.playInteraction(SoundInteractionType.ERROR)
                showToast("Invalid backup file")
            }
        }
    }

    // ---- Cloud Backup v1 (Firestore: users/{uid}/backups/latest) ----

    fun refreshCloudBackupStatus(force: Boolean = false) {
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank()) {
            _cloudBackupState.value = CloudBackupUiState()
            return
        }
        val current = _cloudBackupState.value
        if (current.isBusy) return
        if (!force && current.hasLoadedOnce && current.loadedForUid == uid) return

        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(
                    isFetchingStatus = true,
                    errorMessage = null,
                    successMessage = if (force) null else it.successMessage
                )
            }
            val result = CloudBackupRepository.fetchMetadata(getApplication())
            if (_authUiState.value.account?.uid != uid) {
                _cloudBackupState.value = CloudBackupUiState()
                return@launch
            }
            when (result) {
                is CloudBackupResult.Success -> {
                    val meta = result.value
                    _cloudBackupState.update {
                        it.copy(
                            isFetchingStatus = false,
                            hasLoadedOnce = true,
                            loadedForUid = uid,
                            hasCloudBackup = meta.exists,
                            lastBackupAtMs = meta.updatedAtMs,
                            backupVersion = meta.version,
                            backupCharLength = meta.charLength,
                            backupUtf8Bytes = meta.utf8Bytes,
                            errorMessage = null
                        )
                    }
                }
                is CloudBackupResult.Error -> {
                    _cloudBackupState.update {
                        it.copy(
                            isFetchingStatus = false,
                            hasLoadedOnce = true,
                            loadedForUid = uid,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun uploadCloudBackup() {
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank()) {
            _cloudBackupState.update {
                it.copy(errorMessage = "Sign in with Google first to back up your data.")
            }
            return
        }
        if (syncManager.isPausedForCurrentAccount()) {
            _cloudBackupState.update {
                it.copy(
                    errorMessage = "Cloud sync is paused after local reset. Use 'Restore from Cloud' or 'Resume Sync (Replace Cloud Backup)' above to choose how to proceed."
                )
            }
            return
        }
        if (_cloudBackupState.value.isBusy) return

        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isUploading = true, errorMessage = null, successMessage = null)
            }
            var uploadedRevision = 0L
            val compactJson = try {
                withContext(Dispatchers.IO) {
                    val base = BackupManager.exportToJson(repository.db, pretty = false)
                    val enriched = syncManager.enrichBackupForManualUpload(uid, base)
                    if (enriched != null) {
                        uploadedRevision = enriched.second
                        enriched.first
                    } else {
                        base
                    }
                }
            } catch (_: Exception) {
                _cloudBackupState.update {
                    it.copy(isUploading = false, errorMessage = "Failed to prepare backup data locally.")
                }
                SoundManager.playInteraction(SoundInteractionType.ERROR)
                return@launch
            }

            if (_authUiState.value.account?.uid != uid) {
                _cloudBackupState.value = CloudBackupUiState()
                return@launch
            }

            val result = CloudBackupRepository.uploadBackup(
                context = getApplication(),
                jsonData = compactJson,
                version = BackupManager.BACKUP_VERSION
            )
            if (_authUiState.value.account?.uid != uid) {
                _cloudBackupState.value = CloudBackupUiState()
                return@launch
            }
            when (result) {
                is CloudBackupResult.Success -> {
                    val meta = result.value
                    if (uploadedRevision > 0L) {
                        syncManager.recordManualUpload(uid, uploadedRevision, meta.updatedAtMs)
                    }
                    _cloudBackupState.update {
                        it.copy(
                            isUploading = false,
                            hasLoadedOnce = true,
                            loadedForUid = uid,
                            hasCloudBackup = meta.exists,
                            lastBackupAtMs = meta.updatedAtMs,
                            backupVersion = meta.version,
                            backupCharLength = meta.charLength,
                            backupUtf8Bytes = meta.utf8Bytes,
                            successMessage = "Cloud backup saved successfully.",
                            errorMessage = null
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                    showToast("Cloud backup saved")
                }
                is CloudBackupResult.Error -> {
                    _cloudBackupState.update {
                        it.copy(
                            isUploading = false,
                            errorMessage = result.message,
                            successMessage = null
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast(result.message)
                }
            }
        }
    }

    fun prepareCloudRestore() {
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank()) {
            _cloudBackupState.update {
                it.copy(errorMessage = "Sign in with Google first to restore from cloud backup.")
            }
            return
        }
        if (_cloudBackupState.value.isBusy) return

        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(
                    isFetchingRestore = true,
                    pendingRestore = null,
                    errorMessage = null,
                    successMessage = null
                )
            }
            val result = CloudBackupRepository.downloadBackup(getApplication())
            if (_authUiState.value.account?.uid != uid) {
                _cloudBackupState.value = CloudBackupUiState()
                return@launch
            }
            when (result) {
                is CloudBackupResult.Success -> {
                    val snapshot = result.value
                    if (snapshot.uid != uid) {
                        _cloudBackupState.update {
                            it.copy(
                                isFetchingRestore = false,
                                pendingRestore = null,
                                errorMessage = "Account changed during download. Please try again."
                            )
                        }
                        return@launch
                    }
                    val availableIds = currentAvailableImportedSoundIds()
                    when (val validation = BackupManager.readBackupInfo(snapshot.data, availableIds)) {
                        is BackupManager.BackupValidationResult.Invalid -> {
                            _cloudBackupState.update {
                                it.copy(
                                    isFetchingRestore = false,
                                    pendingRestore = null,
                                    errorMessage = validation.reason
                                )
                            }
                            SoundManager.playInteraction(SoundInteractionType.ERROR)
                        }
                        is BackupManager.BackupValidationResult.Valid -> {
                            _cloudBackupState.update {
                                it.copy(
                                    isFetchingRestore = false,
                                    hasLoadedOnce = true,
                                    loadedForUid = uid,
                                    hasCloudBackup = true,
                                    lastBackupAtMs = snapshot.updatedAtMs,
                                    backupVersion = snapshot.version,
                                    backupCharLength = validation.info.charLength,
                                    backupUtf8Bytes = validation.info.utf8Bytes,
                                    pendingRestore = PendingCloudRestore(
                                        ownerUid = uid,
                                        jsonData = snapshot.data,
                                        preview = validation.info,
                                        cloudUpdatedAtMs = snapshot.updatedAtMs,
                                        cloudVersion = snapshot.version
                                    ),
                                    errorMessage = null
                                )
                            }
                        }
                    }
                }
                is CloudBackupResult.Error -> {
                    _cloudBackupState.update {
                        it.copy(
                            isFetchingRestore = false,
                            pendingRestore = null,
                            errorMessage = result.message
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast(result.message)
                }
            }
        }
    }

    fun confirmCloudRestore() {
        val pending = _cloudBackupState.value.pendingRestore ?: return
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank() || pending.ownerUid != uid) {
            _cloudBackupState.update {
                it.copy(
                    pendingRestore = null,
                    errorMessage = "Signed-in Google account changed. Restore cancelled for safety."
                )
            }
            return
        }
        if (_cloudBackupState.value.isRestoring) return

        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isRestoring = true, errorMessage = null, successMessage = null)
            }
            val availableIds = currentAvailableImportedSoundIds()
            val restoreResult = syncManager.applyManualCloudRestore(
                uid = uid,
                jsonText = pending.jsonData,
                availableImportedSoundIds = availableIds,
                remoteUpdatedAtMs = pending.cloudUpdatedAtMs
            )
            if (restoreResult.success) {
                val prof = repository.getProfileOnce()
                if (prof != null) {
                    SoundManager.applySettings(prof)
                    SystemAlarmScheduler.scheduleAll(getApplication(), prof)
                }
                SoundManager.applySoundPreferences(soundStore.preferences.value)
                refreshWidget()
                val message = if (restoreResult.fallbackSoundCount > 0) {
                    "Cloud backup restored. ${restoreResult.fallbackSoundCount} missing imported sound reference(s) switched to default tones."
                } else {
                    "Cloud backup restored successfully."
                }
                _cloudBackupState.update {
                    it.copy(
                        isRestoring = false,
                        pendingRestore = null,
                        successMessage = message,
                        errorMessage = null
                    )
                }
                SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                showToast("Cloud backup restored")
                refreshCloudBackupStatus(force = true)
            } else {
                _cloudBackupState.update {
                    it.copy(
                        isRestoring = false,
                        pendingRestore = null,
                        errorMessage = restoreResult.errorMessage ?: "Cloud restore failed. Local data was kept unchanged."
                    )
                }
                SoundManager.playInteraction(SoundInteractionType.ERROR)
                showToast("Cloud restore failed")
            }
        }
    }

    fun cancelCloudRestore() {
        _cloudBackupState.update { it.copy(pendingRestore = null) }
    }

    fun deleteCloudBackup() {
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank()) {
            _cloudBackupState.update {
                it.copy(errorMessage = "Sign in with Google first to delete your cloud backup.")
            }
            return
        }
        if (_cloudBackupState.value.isBusy) return

        viewModelScope.launch {
            _cloudBackupState.update {
                it.copy(isDeleting = true, errorMessage = null, successMessage = null)
            }
            val result = CloudBackupRepository.deleteBackup(getApplication())
            if (_authUiState.value.account?.uid != uid) {
                _cloudBackupState.value = CloudBackupUiState()
                return@launch
            }
            when (result) {
                is CloudBackupResult.Success -> {
                    _cloudBackupState.update {
                        it.copy(
                            isDeleting = false,
                            hasLoadedOnce = true,
                            loadedForUid = uid,
                            hasCloudBackup = false,
                            lastBackupAtMs = 0L,
                            backupVersion = 0,
                            backupCharLength = 0,
                            backupUtf8Bytes = 0,
                            pendingRestore = null,
                            successMessage = "Cloud backup deleted. All local data on this device was kept.",
                            errorMessage = null
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.DELETE)
                    showToast("Cloud backup deleted")
                }
                is CloudBackupResult.Error -> {
                    _cloudBackupState.update {
                        it.copy(
                            isDeleting = false,
                            errorMessage = result.message,
                            successMessage = null
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast(result.message)
                }
            }
        }
    }

    fun clearCloudBackupMessages() {
        _cloudBackupState.update { it.copy(successMessage = null, errorMessage = null) }
    }

    fun prepareResumeSyncConfirm() {
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank()) return
        val knownLocalRev = syncUiState.value.lastRevision
        _resumeSyncDialogState.value = ResumeSyncDialogUiState(
            ownerUid = uid,
            isVisible = true,
            isCheckingRemote = true,
            localKnownRevision = knownLocalRev
        )
        viewModelScope.launch {
            val result = syncManager.inspectRemoteRevision(uid)
            if (_authUiState.value.account?.uid != uid) {
                _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                return@launch
            }
            result.fold(
                onSuccess = { info ->
                    val conflict = info.exists && info.revision > knownLocalRev
                    _resumeSyncDialogState.value = ResumeSyncDialogUiState(
                        ownerUid = uid,
                        isVisible = true,
                        isCheckingRemote = false,
                        cloudBackupExists = info.exists,
                        cloudUpdatedAtMs = info.updatedAtMs,
                        cloudRevision = info.revision,
                        localKnownRevision = knownLocalRev,
                        hasNewerRemoteConflict = conflict,
                        errorMessage = if (conflict) {
                            "A newer cloud backup (revision ${info.revision}) exists compared to this device's last synced revision ($knownLocalRev). To prevent data loss, restore from cloud instead of overwriting."
                        } else {
                            null
                        }
                    )
                },
                onFailure = { err ->
                    _resumeSyncDialogState.value = ResumeSyncDialogUiState(
                        ownerUid = uid,
                        isVisible = true,
                        isCheckingRemote = false,
                        localKnownRevision = knownLocalRev,
                        errorMessage = err.message ?: "Could not verify cloud backup revision. Sync remains paused."
                    )
                }
            )
        }
    }

    fun confirmResumeSyncReplaceCloudBackup() {
        val dialog = _resumeSyncDialogState.value
        val uid = _authUiState.value.account?.uid
        if (uid.isNullOrBlank() || dialog.ownerUid != uid || !dialog.isVisible || dialog.isCheckingRemote || dialog.isUploading) {
            return
        }
        if (dialog.hasNewerRemoteConflict) {
            return
        }
        viewModelScope.launch {
            _resumeSyncDialogState.update { it.copy(isUploading = true, errorMessage = null) }
            val result = syncManager.resumeSyncReplacingCloudBackup(
                uid = uid,
                expectedKnownRevision = dialog.localKnownRevision
            )
            if (_authUiState.value.account?.uid != uid) {
                _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                return@launch
            }
            when (result) {
                is ResumeSyncResult.Success -> {
                    _resumeSyncDialogState.value = ResumeSyncDialogUiState()
                    SoundManager.playInteraction(SoundInteractionType.SUCCESS)
                    showToast("Cloud backup replaced and sync resumed")
                    refreshCloudBackupStatus(force = true)
                }
                is ResumeSyncResult.Conflict -> {
                    _resumeSyncDialogState.update {
                        it.copy(
                            isUploading = false,
                            cloudBackupExists = true,
                            cloudRevision = result.remoteRevision,
                            cloudUpdatedAtMs = result.remoteUpdatedAtMs,
                            hasNewerRemoteConflict = true,
                            errorMessage = result.message
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast("Newer cloud backup detected · Sync stays paused")
                }
                is ResumeSyncResult.Failure -> {
                    _resumeSyncDialogState.update {
                        it.copy(
                            isUploading = false,
                            errorMessage = result.message
                        )
                    }
                    SoundManager.playInteraction(SoundInteractionType.ERROR)
                    showToast(result.message)
                }
            }
        }
    }

    fun cancelResumeSyncConfirm() {
        if (_resumeSyncDialogState.value.isUploading) return
        _resumeSyncDialogState.value = ResumeSyncDialogUiState()
    }

    private fun currentAvailableImportedSoundIds(): Set<String> {
        return soundStore.preferences.value.importedSounds
            .filter { File(it.filePath).exists() }
            .map { it.id }
            .toSet()
    }

    fun resetAllData() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            var pausedSignedInAccount = false
            authTransitionMutex.withLock {
                syncManager.runWithSyncPaused {
                    val existingAlarms = repository.db.alarmDao().getAllOnce()
                    val existingSleepSchedules = repository.db.sleepScheduleDao().getAllOnce()
                    SystemAlarmScheduler.cancelAllAlarmsAndReminders(app, existingAlarms, existingSleepSchedules)
                    SoundManager.stopPreview()
                    SoundManager.stopLoopingAlarm()
                    androidx.core.app.NotificationManagerCompat.from(app).cancelAll()
                    if (SleepDndHelper.isDndAppliedBySystem(app)) {
                        SleepDndHelper.restorePreviousDnd(app)
                    }
                    resetFocusTimer()

                    repository.resetAllPersonalData()
                    listOrderStore.clearActiveScope()
                    resetPortableWorkspaceSettings()

                    val activeUid = _authUiState.value.account?.uid?.takeIf { it.isNotBlank() }
                    val isGuest = activeUid == null || profileSeparationStore.isGuestModeActive()
                    if (isGuest) {
                        profileSeparationStore.saveGuestIdentity(ProfileIdentitySnapshot())
                    } else {
                        profileSeparationStore.clearAccountIdentity(activeUid)
                    }

                    val activeScope = workspaceStore.getActiveScopeOrNull()
                        ?: AccountWorkspaceStore.scopeForUid(activeUid)
                    workspaceStore.saveCurrentWorkspace(
                        scope = activeScope,
                        db = repository.db,
                        exportPortableSettings = ::exportPortableWorkspaceSettings
                    )

                    if (!isGuest && activeUid != null) {
                        syncManager.pauseAfterLocalReset(activeUid)
                        pausedSignedInAccount = true
                    }

                    repository.getProfileOnce()?.let { defaultProf ->
                        SoundManager.applySettings(defaultProf)
                    }
                    SoundManager.applySoundPreferences(soundStore.preferences.value)
                }
            }
            _resumeSyncDialogState.value = ResumeSyncDialogUiState()
            refreshWidget()
            SoundManager.playInteraction(SoundInteractionType.DELETE)
            showToast(
                if (pausedSignedInAccount) {
                    "Local data reset. Cloud sync paused — existing cloud backup preserved."
                } else {
                    "All local data reset for this workspace"
                }
            )
        }
    }

    private fun refreshWidget() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val snapshot = SystemWidgetUpdater.computeSnapshot(
                    repository = repository,
                    todayEpochDay = DateTimeUtils.localEpochDay()
                ) ?: return@launch
                SystemWidgetUpdater.saveAndRefresh(
                    context = getApplication(),
                    displayName = snapshot.displayName,
                    tasksSummary = snapshot.tasksSummary,
                    habitsSummary = snapshot.habitsSummary,
                    completionPercent = snapshot.completionPercent,
                    streakDays = snapshot.streakDays
                )
            } catch (_: Throwable) {
                // Keep previously persisted widget snapshot intact if a background read fails.
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SLEEP_MODE = "extra_open_sleep_mode"
        const val EXTRA_SCHEDULE_ID = "extra_sleep_schedule_id"
    }
}
