package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.QuestTemplate
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AchievementEntity
import com.example.data.model.AttributeType
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusMode
import com.example.data.model.FocusSessionEntity
import com.example.data.model.LevelUpEvent
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.QuestEntity
import com.example.data.model.SystemRewardEntity
import com.example.data.repository.SystemRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.SystemAlarmScheduler
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloThemeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("Home"),
    QUESTS("Quests"),
    TRAINING("Training"),
    INVENTORY("Inventory"),
    PROFILE("Profile")
}

data class FocusTimerState(
    val mode: FocusMode = FocusMode.POMODORO,
    val label: String = "Deep Work Session",
    val targetAttribute: AttributeType = AttributeType.FOC,
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isBreakPhase: Boolean = false,
    val sessionStartedAt: Long = 0L
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository = SystemRepository(SoloSystemDatabase.getInstance(application))

    val player: StateFlow<PlayerProfileEntity?> = repository.playerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val quests: StateFlow<List<QuestEntity>> = repository.questsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repository.focusSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expHistory: StateFlow<List<ExpHistoryEntity>> = repository.expHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = repository.achievementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rewards: StateFlow<List<SystemRewardEntity>> = repository.rewardsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _levelUpEvent = MutableStateFlow<LevelUpEvent?>(null)
    val levelUpEvent: StateFlow<LevelUpEvent?> = _levelUpEvent.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private var timerJob: Job? = null
    private var toastJob: Job? = null

    init {
        viewModelScope.launch {
            NotificationHelper.createChannels(getApplication())
            val initialized = repository.ensureInitialized()
            com.example.util.SoundManager.applySettings(initialized)
            SystemAlarmScheduler.scheduleAll(getApplication(), initialized)
        }
        viewModelScope.launch {
            player.collect { p ->
                if (p != null) {
                    com.example.util.SoundManager.applySettings(p)
                    val expNeed = ProgressionCalculator.expRequiredForLevel(p.level)
                    val pct = ((p.currentExp.toFloat() / expNeed.toFloat()) * 100f).toInt()
                    val activeQ = quests.value.count { !it.isCompleted }
                    com.example.widget.SystemWidgetUpdater.saveAndRefresh(
                        context = getApplication(),
                        playerName = p.name,
                        level = p.level,
                        rankText = p.rank.displayName,
                        expText = "${p.currentExp} / $expNeed EXP",
                        expPercent = pct,
                        streakDays = p.streakDays,
                        questsText = "$activeQ active quests",
                        habitsText = "${p.gold}G balance"
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun dismissLevelUp() {
        _levelUpEvent.value = null
    }

    fun showToast(message: String) {
        viewModelScope.launch(Dispatchers.Main.immediate) {
            toastJob?.cancel()
            toastJob = viewModelScope.launch {
                _toastMessage.value = message
                delay(2800)
                _toastMessage.value = null
            }
        }
    }

    fun markAwakeningSeen() {
        viewModelScope.launch { repository.markAwakeningSeen() }
    }

    fun allocateStatPoint(type: AttributeType) {
        viewModelScope.launch {
            if (repository.allocateStatPoint(type)) {
                showToast("${type.code} +1 upgraded")
            }
        }
    }

    fun completeQuest(quest: QuestEntity) {
        viewModelScope.launch {
            val event = repository.completeQuest(quest)
            if (event != null) {
                com.example.util.SoundManager.playSfx(com.example.util.SoundEffect.LEVEL_UP)
                _levelUpEvent.value = event
            } else {
                com.example.util.SoundManager.playSfx(com.example.util.SoundEffect.COMPLETE)
                showToast("Quest cleared · +${quest.expReward} EXP")
            }
        }
    }

    fun incrementQuest(quest: QuestEntity, delta: Int = 1) {
        viewModelScope.launch {
            val event = repository.incrementQuestProgress(quest, delta)
            if (event != null) {
                _levelUpEvent.value = event
            } else if (quest.currentCount + delta >= quest.targetCount) {
                showToast("Quest cleared · +${quest.expReward} EXP")
            }
        }
    }

    fun createQuest(
        title: String,
        description: String,
        category: QuestCategory,
        difficulty: QuestDifficulty,
        attribute: AttributeType,
        targetCount: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addCustomQuest(title, description, category, difficulty, attribute, targetCount)
            showToast("Quest added: ${title.trim()}")
        }
    }

    fun editQuest(
        quest: QuestEntity,
        title: String,
        description: String,
        category: QuestCategory,
        difficulty: QuestDifficulty,
        attribute: AttributeType,
        targetCount: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.updateQuestDetails(quest, title, description, category, difficulty, attribute, targetCount)
            showToast("Quest updated.")
        }
    }

    fun addQuestFromTemplate(template: QuestTemplate) {
        viewModelScope.launch {
            repository.addCustomQuest(
                title = template.title,
                description = template.description,
                category = template.category,
                difficulty = template.difficulty,
                attribute = template.attribute,
                targetCount = template.targetCount
            )
            showToast("Added: ${template.title}")
        }
    }

    fun deleteQuest(quest: QuestEntity) {
        viewModelScope.launch {
            repository.deleteQuest(quest)
            showToast("Quest removed.")
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            resetTimer()
            repository.resetAllProgress()
            showToast("Progress reset to Level 1.")
        }
    }

    fun updatePlayerName(name: String) {
        viewModelScope.launch {
            repository.updatePlayerName(name)
            showToast("Player identity updated.")
        }
    }

    fun saveCustomAvatar(uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val oldPath = player.value?.customAvatarPath.orEmpty()
            val savedPath = com.example.util.AvatarStorage.saveAvatarFromUri(
                context = getApplication(),
                uri = uri,
                oldPath = oldPath
            )
            if (savedPath != null) {
                repository.updateCustomAvatarPath(savedPath)
                showToast("Profile picture updated.")
            } else {
                showToast("Could not load that image.")
            }
        }
    }

    fun selectAvatarPreset(index: Int) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val oldPath = player.value?.customAvatarPath.orEmpty()
            com.example.util.AvatarStorage.deleteAvatarFile(oldPath)
            repository.updateAvatarIndex(index)
            showToast("Avatar preset updated.")
        }
    }

    fun resetAvatar() {
        selectAvatarPreset(0)
    }

    fun updateThemeStyle(style: SoloThemeStyle) {
        viewModelScope.launch {
            repository.updateThemeStyle(style.name)
            showToast("Theme: ${style.displayName}")
        }
    }

    fun updateGlassStyle(style: GlassSurfaceStyle) {
        viewModelScope.launch {
            repository.updateGlassStyle(style.name)
            showToast("Glass style: ${style.displayName}")
        }
    }

    fun updateDailyFocusTarget(minutes: Int) {
        viewModelScope.launch {
            repository.updateDailyFocusTarget(minutes)
            showToast("Daily focus target set to ${minutes}m.")
        }
    }

    fun equipReward(reward: SystemRewardEntity) {
        viewModelScope.launch {
            repository.equipReward(reward)
            showToast("Equipped: ${reward.name}")
        }
    }

    fun updateNotificationPrefs(
        daily: Boolean,
        focus: Boolean,
        deadline: Boolean,
        reset: Boolean,
        streak: Boolean,
        hour: Int,
        minute: Int
    ) {
        viewModelScope.launch {
            repository.updateNotificationSettings(daily, focus, deadline, reset, streak, hour, minute)
            player.value?.let {
                SystemAlarmScheduler.scheduleAll(
                    getApplication(),
                    it.copy(
                        notifDailyEnabled = daily,
                        notifFocusEnabled = focus,
                        notifDeadlineEnabled = deadline,
                        notifResetEnabled = reset,
                        notifStreakEnabled = streak,
                        reminderHour = hour,
                        reminderMinute = minute
                    )
                )
            }
            showToast("Notification schedule saved.")
        }
    }

    fun sendTestNotification() {
        NotificationHelper.sendByType(getApplication(), NotificationHelper.TYPE_DAILY_REMINDER)
        showToast("System test alert dispatched.")
    }

    fun triggerDailyResetDemo() {
        viewModelScope.launch {
            val result = repository.triggerSimulatedDailyReset()
            showToast(result)
        }
    }

    fun enterPenaltyRecoveryDemo() {
        viewModelScope.launch {
            repository.activatePenaltyZoneManually("Missed target recovery check-in. Complete gentle steps to restore flow.")
            showToast("Recovery quests assigned.")
        }
    }

    // ---- Lock-In Focus Timer ----

    fun selectFocusMode(mode: FocusMode) {
        if (_timerState.value.isRunning) return
        val mins = if (mode == FocusMode.CUSTOM) _timerState.value.plannedMinutes else mode.defaultMinutes
        _timerState.value = _timerState.value.copy(
            mode = mode,
            plannedMinutes = mins,
            remainingSeconds = mins * 60,
            isBreakPhase = false
        )
    }

    fun setCustomMinutes(minutes: Int) {
        if (_timerState.value.isRunning) return
        val clamped = minutes.coerceIn(5, 120)
        _timerState.value = _timerState.value.copy(
            mode = FocusMode.CUSTOM,
            plannedMinutes = clamped,
            remainingSeconds = clamped * 60,
            isBreakPhase = false
        )
    }

    fun setFocusLabel(label: String) {
        _timerState.value = _timerState.value.copy(label = label)
    }

    fun setFocusAttribute(attribute: AttributeType) {
        _timerState.value = _timerState.value.copy(targetAttribute = attribute)
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    private fun startTimer() {
        val current = _timerState.value
        val startAt = if (current.sessionStartedAt == 0L) System.currentTimeMillis() else current.sessionStartedAt
        val endTimeMs = System.currentTimeMillis() + current.remainingSeconds * 1000L
        _timerState.value = current.copy(isRunning = true, sessionStartedAt = startAt)

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            // Wall-clock anchored loop prevents timer drift when backgrounded or sleeping
            while (_timerState.value.isRunning) {
                val left = ((endTimeMs - System.currentTimeMillis() + 500L) / 1000L).toInt().coerceAtLeast(0)
                if (_timerState.value.remainingSeconds != left) {
                    _timerState.value = _timerState.value.copy(remainingSeconds = left)
                }
                if (left <= 0) break
                delay(250L)
            }
            if (_timerState.value.isRunning && _timerState.value.remainingSeconds <= 0) {
                onTimerFinished()
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        _timerState.value = _timerState.value.copy(isRunning = false)
    }

    fun resetTimer() {
        timerJob?.cancel()
        val s = _timerState.value
        _timerState.value = s.copy(
            remainingSeconds = s.plannedMinutes * 60,
            isRunning = false,
            isBreakPhase = false,
            sessionStartedAt = 0L
        )
    }

    fun startBreakTimer() {
        val current = _timerState.value
        val breakMins = current.mode.breakMinutes.coerceAtLeast(3)
        timerJob?.cancel()
        _timerState.value = current.copy(
            remainingSeconds = breakMins * 60,
            isRunning = false,
            isBreakPhase = true,
            sessionStartedAt = 0L
        )
        startTimer()
        showToast("Break started · ${breakMins}m recharge")
    }

    fun finishSessionEarly() {
        val s = _timerState.value
        val elapsedSec = (s.plannedMinutes * 60 - s.remainingSeconds).coerceAtLeast(0)
        if (elapsedSec <= 0) return

        // Reset state immediately to prevent double-logging on rapid taps
        resetTimer()

        val completedMins = (elapsedSec / 60).coerceAtLeast(if (elapsedSec >= 30) 1 else 0)
        if (completedMins <= 0) {
            showToast("Session reset (under 30s elapsed).")
            return
        }
        viewModelScope.launch {
            val exp = ProgressionCalculator.calculateFocusExp(completedMins)
            val event = repository.logFocusSession(
                label = s.label,
                mode = s.mode,
                plannedMinutes = s.plannedMinutes,
                completedMinutes = completedMins,
                attribute = s.targetAttribute,
                startedAt = if (s.sessionStartedAt > 0L) s.sessionStartedAt else System.currentTimeMillis()
            )
            if (event != null) {
                _levelUpEvent.value = event
            } else {
                showToast("Logged ${completedMins}m · +$exp EXP")
            }
        }
    }

    private suspend fun onTimerFinished() {
        val s = _timerState.value
        if (s.isBreakPhase) {
            if (player.value?.notifFocusEnabled != false) {
                NotificationHelper.sendByType(getApplication(), NotificationHelper.TYPE_FOCUS_COMPLETE)
            }
            _timerState.value = s.copy(
                isRunning = false,
                isBreakPhase = false,
                remainingSeconds = s.plannedMinutes * 60,
                sessionStartedAt = 0L
            )
            showToast("Break complete · Ready to lock in!")
            return
        }
        val exp = ProgressionCalculator.calculateFocusExp(s.plannedMinutes)
        if (player.value?.notifFocusEnabled != false) {
            NotificationHelper.sendByType(getApplication(), NotificationHelper.TYPE_FOCUS_COMPLETE)
        }
        _timerState.value = s.copy(
            isRunning = false,
            isBreakPhase = false,
            remainingSeconds = s.plannedMinutes * 60,
            sessionStartedAt = 0L
        )
        val event = repository.logFocusSession(
            label = s.label,
            mode = s.mode,
            plannedMinutes = s.plannedMinutes,
            completedMinutes = s.plannedMinutes,
            attribute = s.targetAttribute,
            startedAt = if (s.sessionStartedAt > 0L) s.sessionStartedAt else System.currentTimeMillis()
        )
        if (event != null) {
            _levelUpEvent.value = event
        } else {
            val statNote = if (s.plannedMinutes >= 25) " · +1 ${s.targetAttribute.code}" else ""
            showToast("Focus complete · +$exp EXP$statNote")
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        toastJob?.cancel()
        super.onCleared()
    }
}
