package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ItemDefinition
import com.example.data.local.RpgCatalogs
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.InventoryItemEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.ShadowUnlockEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.data.repository.RpgRepository
import com.example.data.repository.VictoryEvent
import com.example.notifications.SystemAlarmScheduler
import com.example.util.BackupManager
import com.example.util.SoundEffect
import com.example.util.SoundManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RpgViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SoloSystemDatabase.getInstance(application)
    val repo = RpgRepository(db)

    val habits: StateFlow<List<HabitEntity>> = repo.habitsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habitLogs: StateFlow<List<HabitLogEntity>> = repo.habitLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tasks: StateFlow<List<TaskEntity>> = repo.tasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val trainingRoutines: StateFlow<List<TrainingRoutineEntity>> = repo.trainingRoutinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val trainingLogs: StateFlow<List<TrainingLogEntity>> = repo.trainingLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val skills: StateFlow<List<SkillUnlockEntity>> = repo.skillsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val dungeons: StateFlow<List<DungeonProgressEntity>> = repo.dungeonsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bosses: StateFlow<List<BossProgressEntity>> = repo.bossesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val inventory: StateFlow<List<InventoryItemEntity>> = repo.inventoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shadows: StateFlow<List<ShadowUnlockEntity>> = repo.shadowsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val alarms: StateFlow<List<AlarmEntity>> = repo.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notifications: StateFlow<List<NotificationLogEntity>> = repo.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _victoryEvent = MutableStateFlow<VictoryEvent?>(null)
    val victoryEvent: StateFlow<VictoryEvent?> = _victoryEvent.asStateFlow()

    fun dismissVictory() {
        _victoryEvent.value = null
    }

    // ---- Habits ----
    fun saveHabit(habit: HabitEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.saveHabit(habit)
            SoundManager.playSfx(SoundEffect.TAP)
            onMessage(if (habit.id == 0L) "Habit created." else "Habit updated.")
        }
    }

    fun deleteHabit(habit: HabitEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.deleteHabit(habit)
            onMessage("Habit deleted.")
        }
    }

    fun toggleHabitPause(habit: HabitEntity) {
        viewModelScope.launch { repo.toggleHabitPause(habit) }
    }

    fun completeHabit(habit: HabitEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val prevCount = habit.totalCompletions
            val victory = repo.completeHabit(habit)
            if (victory != null) {
                SoundManager.playSfx(SoundEffect.BOSS_VICTORY)
                _victoryEvent.value = victory
            } else {
                val updated = db.habitDao().getById(habit.id)
                if (updated != null && updated.totalCompletions > prevCount) {
                    SoundManager.playSfx(SoundEffect.COMPLETE)
                    onMessage("Habit done · +${habit.expReward} EXP, +${habit.goldReward}G")
                } else {
                    onMessage("Already completed today.")
                }
            }
        }
    }

    // ---- Tasks ----
    fun saveTask(task: TaskEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.saveTask(task)
            SoundManager.playSfx(SoundEffect.TAP)
            onMessage(if (task.id == 0L) "Task added." else "Task updated.")
        }
    }

    fun deleteTask(task: TaskEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.deleteTask(task)
            onMessage("Task deleted.")
        }
    }

    fun archiveTask(task: TaskEntity, archived: Boolean = true) {
        viewModelScope.launch { repo.archiveTask(task, archived) }
    }

    fun completeTask(task: TaskEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val victory = repo.completeTask(task)
            if (victory != null) {
                SoundManager.playSfx(SoundEffect.BOSS_VICTORY)
                _victoryEvent.value = victory
            } else {
                SoundManager.playSfx(SoundEffect.COMPLETE)
                onMessage("Task done · +${task.expReward} EXP, +${task.goldReward}G")
            }
        }
    }

    // ---- Training ----
    fun saveRoutine(routine: TrainingRoutineEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.saveRoutine(routine)
            SoundManager.playSfx(SoundEffect.TAP)
            onMessage(if (routine.id == 0L) "Routine created." else "Routine updated.")
        }
    }

    fun deleteRoutine(routine: TrainingRoutineEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            repo.deleteRoutine(routine)
            onMessage("Routine deleted.")
        }
    }

    fun logTrainingSession(routine: TrainingRoutineEntity, durationMinutes: Int, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val victory = repo.logTrainingSession(routine, durationMinutes)
            if (victory != null) {
                SoundManager.playSfx(SoundEffect.BOSS_VICTORY)
                _victoryEvent.value = victory
            } else {
                SoundManager.playSfx(SoundEffect.COMPLETE)
                onMessage("Session logged · +${routine.expReward} EXP, +${routine.goldReward}G")
            }
        }
    }

    // ---- Skills ----
    fun upgradeSkill(skillId: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (repo.unlockOrUpgradeSkill(skillId)) {
                SoundManager.playSfx(SoundEffect.LEVEL_UP)
                onMessage("Skill upgraded!")
            } else {
                SoundManager.playSfx(SoundEffect.ERROR)
                onMessage("Need higher level or more stat points.")
            }
        }
    }

    // ---- Inventory / Craft / Shop ----
    fun equipItem(itemDef: ItemDefinition, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (repo.equipItem(itemDef)) {
                SoundManager.playSfx(SoundEffect.TAP)
                onMessage("Toggled ${itemDef.name}")
            }
        }
    }

    fun useConsumable(itemId: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val msg = repo.useConsumable(itemId)
            if (msg != null) {
                SoundManager.playSfx(SoundEffect.ACHIEVEMENT)
                onMessage(msg)
            }
        }
    }

    fun buyShopItem(itemDef: ItemDefinition, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (repo.buyShopItem(itemDef)) {
                SoundManager.playSfx(SoundEffect.ITEM_DROP, itemDef.rarity)
                onMessage("Purchased ${itemDef.name}")
            } else {
                SoundManager.playSfx(SoundEffect.ERROR)
                onMessage("Not enough Gold.")
            }
        }
    }

    fun craftRecipe(recipeId: String, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            if (repo.craftRecipe(recipeId)) {
                val r = RpgCatalogs.recipes.firstOrNull { it.id == recipeId }
                val rarity = r?.let { RpgCatalogs.itemById[it.resultItemId]?.rarity }
                SoundManager.playSfx(SoundEffect.ITEM_DROP, rarity)
                onMessage("Crafting complete!")
            } else {
                SoundManager.playSfx(SoundEffect.ERROR)
                onMessage("Missing materials or Gold.")
            }
        }
    }

    // ---- Alarms ----
    fun saveAlarm(alarm: AlarmEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val id = repo.saveAlarm(alarm)
            if (alarm.isEnabled) {
                SystemAlarmScheduler.scheduleCustomAlarm(getApplication(), id, alarm.label, alarm.hour, alarm.minute)
            } else {
                SystemAlarmScheduler.cancelCustomAlarm(getApplication(), id)
            }
            SoundManager.playSfx(SoundEffect.TAP)
            onMessage("Alarm saved.")
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        saveAlarm(alarm.copy(isEnabled = !alarm.isEnabled)) {}
    }

    fun deleteAlarm(alarm: AlarmEntity, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            SystemAlarmScheduler.cancelCustomAlarm(getApplication(), alarm.id)
            repo.deleteAlarm(alarm)
            onMessage("Alarm deleted.")
        }
    }

    // ---- Audio ----
    fun updateAudio(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        masterVolume: Float,
        sfxVolume: Float,
        musicVolume: Float,
        isMuted: Boolean,
        musicMood: String
    ) {
        viewModelScope.launch {
            repo.updateAudioSettings(soundEnabled, musicEnabled, masterVolume, sfxVolume, musicVolume, isMuted, musicMood)
        }
    }

    // ---- Notifications ----
    fun markAllNotificationsRead() {
        viewModelScope.launch { repo.markAllNotificationsRead() }
    }

    fun clearNotifications() {
        viewModelScope.launch { repo.clearNotifications() }
    }

    // ---- Backup & Restore (SAF zero-permission URIs) ----
    fun exportBackup(uri: Uri, onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = BackupManager.exportToJson(db)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onMessage("Backup exported successfully.")
            } catch (_: Exception) {
                onMessage("Failed to export backup.")
            }
        }
    }

    fun importBackup(uri: Uri, onMessage: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                } ?: run {
                    onMessage("Could not read file.")
                    return@launch
                }
                val ok = BackupManager.importFromJson(db, text)
                onMessage(if (ok) "Backup restored!" else "Invalid backup file.")
            } catch (_: Exception) {
                onMessage("Failed to restore backup.")
            }
        }
    }
}
