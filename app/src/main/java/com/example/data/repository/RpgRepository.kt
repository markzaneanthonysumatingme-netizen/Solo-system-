package com.example.data.repository

import com.example.data.local.ItemCategory
import com.example.data.local.ItemDefinition
import com.example.data.local.RpgCatalogs
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.AttributeType
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.InventoryItemEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.ShadowUnlockEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import kotlinx.coroutines.flow.Flow

data class VictoryEvent(
    val title: String,
    val subtitle: String,
    val expReward: Int,
    val goldReward: Int,
    val dropItemName: String? = null,
    val shadowUnlockedName: String? = null
)

class RpgRepository(private val db: SoloSystemDatabase) {

    private val playerDao = db.playerDao()
    private val habitDao = db.habitDao()
    private val habitLogDao = db.habitLogDao()
    private val taskDao = db.taskDao()
    private val routineDao = db.trainingRoutineDao()
    private val trainingLogDao = db.trainingLogDao()
    private val skillDao = db.skillUnlockDao()
    private val dungeonDao = db.dungeonProgressDao()
    private val bossDao = db.bossProgressDao()
    private val inventoryDao = db.inventoryDao()
    private val shadowDao = db.shadowUnlockDao()
    private val alarmDao = db.alarmDao()
    private val notifDao = db.notificationLogDao()
    private val expHistoryDao = db.expHistoryDao()

    val habitsFlow: Flow<List<HabitEntity>> = habitDao.observeAll()
    val habitLogsFlow: Flow<List<HabitLogEntity>> = habitLogDao.observeAll()
    val tasksFlow: Flow<List<TaskEntity>> = taskDao.observeAll()
    val trainingRoutinesFlow: Flow<List<TrainingRoutineEntity>> = routineDao.observeAll()
    val trainingLogsFlow: Flow<List<TrainingLogEntity>> = trainingLogDao.observeAll()
    val skillsFlow: Flow<List<SkillUnlockEntity>> = skillDao.observeAll()
    val dungeonsFlow: Flow<List<DungeonProgressEntity>> = dungeonDao.observeAll()
    val bossesFlow: Flow<List<BossProgressEntity>> = bossDao.observeAll()
    val inventoryFlow: Flow<List<InventoryItemEntity>> = inventoryDao.observeAll()
    val shadowsFlow: Flow<List<ShadowUnlockEntity>> = shadowDao.observeAll()
    val alarmsFlow: Flow<List<AlarmEntity>> = alarmDao.observeAll()
    val notificationsFlow: Flow<List<NotificationLogEntity>> = notifDao.observeAll()

    suspend fun logNotification(title: String, message: String, type: String = "INFO") {
        notifDao.insert(NotificationLogEntity(title = title, message = message, type = type))
    }

    suspend fun markAllNotificationsRead() = notifDao.markAllRead()
    suspend fun clearNotifications() = notifDao.clearAll()

    // ---- Habits (strictly user-created) ----

    suspend fun saveHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) habitDao.insert(habit)
        else {
            habitDao.update(habit)
            habit.id
        }
    }

    suspend fun deleteHabit(habit: HabitEntity) = habitDao.delete(habit)

    suspend fun toggleHabitPause(habit: HabitEntity) {
        habitDao.update(habit.copy(isPaused = !habit.isPaused))
    }

    suspend fun completeHabit(habit: HabitEntity): VictoryEvent? {
        if (habit.isPaused) return null
        val today = ProgressionCalculator.localEpochDay()
        // Prevent duplicate EXP farming on the same calendar day
        if (habitLogDao.countForDay(habit.id, today) > 0) return null

        val nextStreak = if (habit.lastCompletedEpochDay == today - 1L) habit.currentStreak + 1 else 1
        habitDao.update(
            habit.copy(
                currentStreak = nextStreak,
                longestStreak = maxOf(habit.longestStreak, nextStreak),
                totalCompletions = habit.totalCompletions + 1,
                lastCompletedEpochDay = today
            )
        )
        habitLogDao.insert(HabitLogEntity(habitId = habit.id, epochDay = today))

        grantReward(
            exp = habit.expReward,
            gold = habit.goldReward,
            sourceTitle = "Habit: ${habit.name}",
            sourceType = "HABIT",
            attributeCode = habit.attributeCode,
            incrementStat = nextStreak % 5 == 0
        )
        logNotification("Habit Completed", "${habit.name} (+${habit.expReward} EXP, +${habit.goldReward}G)", "EXP")
        return advanceChallenges(triggerType = "HABIT")
    }

    // ---- Tasks (strictly user-created) ----

    suspend fun saveTask(task: TaskEntity): Long {
        return if (task.id == 0L) taskDao.insert(task)
        else {
            taskDao.update(task)
            task.id
        }
    }

    suspend fun deleteTask(task: TaskEntity) = taskDao.delete(task)

    suspend fun archiveTask(task: TaskEntity, archived: Boolean = true) {
        taskDao.update(task.copy(isArchived = archived))
    }

    suspend fun completeTask(task: TaskEntity): VictoryEvent? {
        if (task.isCompleted) return null
        val today = ProgressionCalculator.localEpochDay()
        val now = System.currentTimeMillis()
        if (task.isRepeating) {
            taskDao.update(task.copy(dueEpochDay = today + 1, completedAt = now))
        } else {
            taskDao.update(task.copy(isCompleted = true, completedAt = now))
        }
        grantReward(
            exp = task.expReward,
            gold = task.goldReward,
            sourceTitle = "Task: ${task.title}",
            sourceType = "TASK",
            attributeCode = task.attributeCode,
            incrementStat = false
        )
        logNotification("Task Completed", "${task.title} (+${task.expReward} EXP, +${task.goldReward}G)", "EXP")
        return advanceChallenges(triggerType = "TASK")
    }

    // ---- Training Routines (strictly user-created) ----

    suspend fun saveRoutine(routine: TrainingRoutineEntity): Long {
        return if (routine.id == 0L) routineDao.insert(routine)
        else {
            routineDao.update(routine)
            routine.id
        }
    }

    suspend fun deleteRoutine(routine: TrainingRoutineEntity) = routineDao.delete(routine)

    suspend fun logTrainingSession(routine: TrainingRoutineEntity, durationMinutes: Int): VictoryEvent? {
        val today = ProgressionCalculator.localEpochDay()
        val safeMins = durationMinutes.coerceAtLeast(1)
        trainingLogDao.insert(
            TrainingLogEntity(
                routineId = routine.id,
                routineName = routine.name,
                category = routine.category,
                durationMinutes = safeMins,
                expEarned = routine.expReward,
                goldEarned = routine.goldReward,
                epochDay = today
            )
        )
        grantReward(
            exp = routine.expReward,
            gold = routine.goldReward,
            sourceTitle = "Training: ${routine.name}",
            sourceType = "TRAINING",
            attributeCode = routine.attributeCode,
            incrementStat = safeMins >= 15
        )
        logNotification("Training Logged", "${routine.name} (${safeMins}m · +${routine.expReward} EXP)", "EXP")
        return advanceChallenges(triggerType = "TRAINING")
    }

    // ---- Skill Tree ----

    suspend fun unlockOrUpgradeSkill(skillId: String): Boolean {
        val def = RpgCatalogs.skills.firstOrNull { it.id == skillId } ?: return false
        val player = playerDao.getPlayerOnce() ?: return false
        val current = skillDao.getById(skillId)
        val curLevel = current?.level ?: 0
        if (curLevel >= def.maxLevel) return false
        if (player.level < def.requiredLevel) return false
        if (player.availableStatPoints < def.pointCost) return false

        skillDao.upsert(SkillUnlockEntity(skillId = skillId, level = curLevel + 1))
        playerDao.upsertPlayer(player.copy(availableStatPoints = player.availableStatPoints - def.pointCost))
        logNotification("Skill Upgraded", "${def.name} reached Lv.${curLevel + 1}", "LEVEL")
        return true
    }

    // ---- Inventory, Equipment, Crafting, Shop ----

    suspend fun addItem(itemId: String, quantity: Int = 1) {
        if (quantity <= 0) return
        val existing = inventoryDao.getById(itemId)
        if (existing != null) {
            inventoryDao.upsert(existing.copy(quantity = existing.quantity + quantity))
        } else {
            inventoryDao.upsert(InventoryItemEntity(itemId = itemId, quantity = quantity))
        }
    }

    suspend fun equipItem(itemDef: ItemDefinition): Boolean {
        val entry = inventoryDao.getById(itemDef.id) ?: return false
        if (entry.quantity <= 0) return false
        val player = playerDao.getPlayerOnce() ?: return false
        val updated = when (itemDef.category) {
            ItemCategory.WEAPON -> player.copy(equippedWeaponId = if (player.equippedWeaponId == itemDef.id) "" else itemDef.id)
            ItemCategory.ARMOR -> player.copy(equippedArmorId = if (player.equippedArmorId == itemDef.id) "" else itemDef.id)
            ItemCategory.ACCESSORY -> player.copy(equippedAccessoryId = if (player.equippedAccessoryId == itemDef.id) "" else itemDef.id)
            else -> return false
        }
        playerDao.upsertPlayer(updated)
        return true
    }

    suspend fun useConsumable(itemId: String): String? {
        val entry = inventoryDao.getById(itemId) ?: return null
        if (entry.quantity <= 0) return null
        val def = RpgCatalogs.itemById[itemId] ?: return null
        if (def.category != ItemCategory.CONSUMABLE && def.category != ItemCategory.SPECIAL) return null

        inventoryDao.upsert(entry.copy(quantity = entry.quantity - 1))
        val player = playerDao.getPlayerOnce() ?: return null
        return when (itemId) {
            "con_exp_elixir" -> {
                grantReward(150, 0, "Focus Elixir", "ITEM", AttributeType.FOC.code, false)
                "Used Focus Elixir · +150 EXP"
            }
            "con_stat_scroll" -> {
                playerDao.upsertPlayer(player.copy(availableStatPoints = player.availableStatPoints + 1))
                "Used Insight Scroll · +1 Stat Point"
            }
            else -> "Used ${def.name}"
        }
    }

    suspend fun buyShopItem(itemDef: ItemDefinition): Boolean {
        if (itemDef.shopPrice <= 0) return false
        val player = playerDao.getPlayerOnce() ?: return false
        if (player.gold < itemDef.shopPrice) return false
        playerDao.upsertPlayer(player.copy(gold = player.gold - itemDef.shopPrice))
        addItem(itemDef.id, 1)
        logNotification("Item Acquired", "Purchased ${itemDef.name} for ${itemDef.shopPrice}G", "ITEM")
        return true
    }

    suspend fun craftRecipe(recipeId: String): Boolean {
        val recipe = RpgCatalogs.recipes.firstOrNull { it.id == recipeId } ?: return false
        val player = playerDao.getPlayerOnce() ?: return false
        if (player.gold < recipe.goldCost) return false
        for ((matId, needed) in recipe.ingredients) {
            val have = inventoryDao.getById(matId)?.quantity ?: 0
            if (have < needed) return false
        }
        // Deduct gold and materials
        playerDao.upsertPlayer(player.copy(gold = player.gold - recipe.goldCost))
        for ((matId, needed) in recipe.ingredients) {
            val existing = inventoryDao.getById(matId)!!
            inventoryDao.upsert(existing.copy(quantity = (existing.quantity - needed).coerceAtLeast(0)))
        }
        addItem(recipe.resultItemId, 1)
        val craftedName = RpgCatalogs.itemById[recipe.resultItemId]?.name ?: recipe.resultItemId
        logNotification("Item Crafted", "Forged $craftedName!", "ITEM")
        return true
    }

    fun calculateEquipmentBonuses(player: PlayerProfileEntity): Map<AttributeType, Int> {
        val result = mutableMapOf<AttributeType, Int>()
        listOf(player.equippedWeaponId, player.equippedArmorId, player.equippedAccessoryId)
            .filter { it.isNotBlank() }
            .forEach { id ->
                RpgCatalogs.itemById[id]?.statBonuses?.forEach { (attr, bonus) ->
                    result[attr] = (result[attr] ?: 0) + bonus
                }
            }
        return result
    }

    // ---- Dungeons, Bosses & Shadows ----

    suspend fun advanceChallenges(triggerType: String = "ANY"): VictoryEvent? {
        var victory: VictoryEvent? = null

        // Advance matching Dungeons
        RpgCatalogs.dungeons.filter { it.triggerType == "ANY" || it.triggerType == triggerType }.forEach { dng ->
            val current = dungeonDao.getById(dng.id) ?: DungeonProgressEntity(dng.id)
            val nextStage = current.currentStage + 1
            if (nextStage >= dng.stages.size) {
                dungeonDao.upsert(
                    current.copy(
                        currentStage = 0,
                        completedCount = current.completedCount + 1,
                        lastClearedAt = System.currentTimeMillis()
                    )
                )
                addItem(dng.dropItemId, 1)
                grantReward(dng.expReward, dng.goldReward, "Dungeon: ${dng.name}", "DUNGEON", AttributeType.DISC.code, false)
                val dropName = RpgCatalogs.itemById[dng.dropItemId]?.name
                logNotification("Dungeon Cleared!", "${dng.name} · +${dng.expReward} EXP, +${dng.goldReward}G", "DUNGEON")
                if (victory == null) {
                    victory = VictoryEvent(
                        title = "DUNGEON CLEARED",
                        subtitle = dng.name,
                        expReward = dng.expReward,
                        goldReward = dng.goldReward,
                        dropItemName = dropName
                    )
                }
            } else {
                dungeonDao.upsert(current.copy(currentStage = nextStage))
            }
        }

        // Advance Bosses
        RpgCatalogs.bosses.forEach { boss ->
            val current = bossDao.getById(boss.id) ?: BossProgressEntity(boss.id)
            val nextProg = current.currentProgress + 1
            if (nextProg >= boss.requiredObjectives) {
                bossDao.upsert(
                    current.copy(
                        currentProgress = 0,
                        defeatedCount = current.defeatedCount + 1,
                        lastDefeatedAt = System.currentTimeMillis()
                    )
                )
                addItem(boss.dropItemId, 1)
                grantReward(boss.expReward, boss.goldReward, "Boss: ${boss.name}", "BOSS", AttributeType.STR.code, true)
                var shadowName: String? = null
                boss.shadowUnlockId?.let { shdId ->
                    shadowDao.upsert(ShadowUnlockEntity(shdId, isUnlocked = true, unlockedAt = System.currentTimeMillis()))
                    shadowName = RpgCatalogs.shadows.firstOrNull { it.id == shdId }?.name
                }
                val dropName = RpgCatalogs.itemById[boss.dropItemId]?.name
                logNotification("Boss Defeated!", "${boss.name} conquered! +${boss.expReward} EXP", "DUNGEON")
                victory = VictoryEvent(
                    title = "BOSS DEFEATED",
                    subtitle = boss.name,
                    expReward = boss.expReward,
                    goldReward = boss.goldReward,
                    dropItemName = dropName,
                    shadowUnlockedName = shadowName
                )
            } else {
                bossDao.upsert(current.copy(currentProgress = nextProg))
            }
        }

        evaluateShadowAndEvolutionUnlocks()
        return victory
    }

    suspend fun evaluateShadowAndEvolutionUnlocks() {
        val player = playerDao.getPlayerOnce() ?: return
        val clearedDungeons = dungeonDao.getAllOnce().sumOf { it.completedCount }
        val defeatedBossIds = bossDao.getAllOnce().filter { it.defeatedCount > 0 }.map { it.bossId }.toSet()

        RpgCatalogs.shadows.forEach { shd ->
            val meetsLevel = player.level >= shd.requiredLevel
            val meetsDungeon = clearedDungeons >= shd.requiredDungeons
            val meetsBoss = shd.requiredBossId == null || defeatedBossIds.contains(shd.requiredBossId)
            if (meetsLevel && meetsDungeon && meetsBoss) {
                val existing = shadowDao.getAllOnce().firstOrNull { it.shadowId == shd.id }
                if (existing?.isUnlocked != true) {
                    shadowDao.upsert(ShadowUnlockEntity(shd.id, isUnlocked = true, unlockedAt = System.currentTimeMillis()))
                    logNotification("Shadow Unlocked", "${shd.name} joined your collection!", "ACHIEVEMENT")
                }
            }
        }

        val evo = RpgCatalogs.evolutionFor(player.level, player.totalQuestsCompleted, clearedDungeons)
        if (evo.stage > player.evolutionStage) {
            playerDao.upsertPlayer(player.copy(evolutionStage = evo.stage))
            logNotification("Evolution Reached", "You evolved to ${evo.name}!", "EVOLUTION")
        }
    }

    // ---- Alarms ----

    suspend fun saveAlarm(alarm: AlarmEntity): Long {
        return if (alarm.id == 0L) alarmDao.insert(alarm)
        else {
            alarmDao.update(alarm)
            alarm.id
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) = alarmDao.delete(alarm)

    // ---- Audio settings ----

    suspend fun updateAudioSettings(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        masterVolume: Float,
        sfxVolume: Float,
        musicVolume: Float,
        isMuted: Boolean,
        musicMood: String
    ) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(
            player.copy(
                soundEnabled = soundEnabled,
                musicEnabled = musicEnabled,
                masterVolume = masterVolume.coerceIn(0f, 1f),
                sfxVolume = sfxVolume.coerceIn(0f, 1f),
                musicVolume = musicVolume.coerceIn(0f, 1f),
                isMuted = isMuted,
                musicMood = musicMood
            )
        )
    }

    // ---- Shared reward helper ----

    private suspend fun grantReward(
        exp: Int,
        gold: Int,
        sourceTitle: String,
        sourceType: String,
        attributeCode: String,
        incrementStat: Boolean
    ) {
        val today = ProgressionCalculator.localEpochDay()
        val player = playerDao.getPlayerOnce() ?: return
        if (exp > 0) {
            expHistoryDao.insertEntry(
                ExpHistoryEntity(
                    amount = exp,
                    sourceTitle = sourceTitle,
                    sourceType = sourceType,
                    attributeCode = attributeCode,
                    epochDay = today
                )
            )
        }
        val res = ProgressionCalculator.applyExp(
            currentLevel = player.level,
            currentExp = player.currentExp,
            totalExp = player.totalExp,
            availableStatPoints = player.availableStatPoints,
            gainedExp = exp
        )
        val nextStreak = ProgressionCalculator.calculateNextStreak(
            currentStreak = player.streakDays,
            lastActiveEpochDay = player.lastActiveEpochDay,
            todayEpochDay = today
        )
        var updated = player.copy(
            level = res.updatedLevel,
            currentExp = res.updatedCurrentExp,
            totalExp = res.updatedTotalExp,
            availableStatPoints = res.updatedAvailableStatPoints,
            gold = (player.gold + gold).coerceAtLeast(0),
            streakDays = nextStreak,
            bestStreakDays = maxOf(player.bestStreakDays, nextStreak),
            lastActiveEpochDay = today
        )
        if (incrementStat) {
            updated = updated.incrementStat(AttributeType.fromCode(attributeCode), 1)
        }
        playerDao.upsertPlayer(updated)
    }
}
