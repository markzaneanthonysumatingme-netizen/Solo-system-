package com.example.data.repository

import com.example.data.local.SoloSystemDatabase
import com.example.data.local.SystemSeedData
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
import com.example.data.model.Rank
import com.example.data.model.SystemRewardEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull

class SystemRepository(private val db: SoloSystemDatabase) {

    private val playerDao = db.playerDao()
    private val questDao = db.questDao()
    private val focusDao = db.focusSessionDao()
    private val expHistoryDao = db.expHistoryDao()
    private val achievementDao = db.achievementDao()
    private val rewardDao = db.systemRewardDao()
    val rpg = RpgRepository(db)

    val playerFlow: Flow<PlayerProfileEntity> = playerDao.observePlayer().filterNotNull()
    val questsFlow: Flow<List<QuestEntity>> = questDao.observeAllQuests()
    val focusSessionsFlow: Flow<List<FocusSessionEntity>> = focusDao.observeAllSessions()
    val expHistoryFlow: Flow<List<ExpHistoryEntity>> = expHistoryDao.observeAllHistory()
    val achievementsFlow: Flow<List<AchievementEntity>> = achievementDao.observeAllAchievements()
    val rewardsFlow: Flow<List<SystemRewardEntity>> = rewardDao.observeAllRewards()

    suspend fun ensureInitialized(): PlayerProfileEntity {
        val today = ProgressionCalculator.localEpochDay()
        val existing = playerDao.getPlayerOnce()
        val player = if (existing == null) {
            val seeded = SystemSeedData.defaultPlayer(today)
            playerDao.upsertPlayer(seeded)
            questDao.insertQuests(SystemSeedData.initialQuests(today))
            achievementDao.insertAll(SystemSeedData.initialAchievements())
            rewardDao.insertAll(SystemSeedData.initialRewards())
            seeded
        } else {
            // Ensure achievements and rewards catalogs are always populated
            if (achievementDao.getAllAchievementsOnce().isEmpty()) {
                achievementDao.insertAll(SystemSeedData.initialAchievements())
            }
            if (rewardDao.getAllRewardsOnce().isEmpty()) {
                rewardDao.insertAll(SystemSeedData.initialRewards())
            }
            checkAndRunDailyReset(existing, today)
        }
        return player
    }

    /**
     * Checks if a new calendar day has begun since the player's last reset.
     * Missed daily quests trigger healthy Penalty Zone recovery challenges rather than harmful punishments.
     */
    suspend fun checkAndRunDailyReset(
        current: PlayerProfileEntity,
        todayEpochDay: Long
    ): PlayerProfileEntity {
        if (current.lastDailyResetEpochDay >= todayEpochDay) return current

        val allQuests = questDao.getAllQuestsOnce()
        val missedDaily = allQuests.filter {
            it.categoryEnum == QuestCategory.DAILY && !it.isCompleted && !it.isRecoveryQuest
        }

        // Reset daily quests for the fresh day
        allQuests.filter { it.categoryEnum == QuestCategory.DAILY && !it.isRecoveryQuest }.forEach { quest ->
            questDao.updateQuest(
                quest.copy(
                    currentCount = 0,
                    isCompleted = false,
                    isFailed = false,
                    completedAt = null,
                    dueEpochDay = todayEpochDay
                )
            )
        }

        // Trigger Penalty Zone with reasonable recovery quests if yesterday's dailies were missed
        val shouldTriggerPenalty = missedDaily.isNotEmpty() && current.lastDailyResetEpochDay > 0L
        var updated = current.copy(lastDailyResetEpochDay = todayEpochDay)

        if (shouldTriggerPenalty) {
            questDao.clearRecoveryQuests()
            questDao.insertQuests(SystemSeedData.recoveryQuests(todayEpochDay))
            val reason = "${missedDaily.size} daily quest(s) missed yesterday. Complete recovery steps to restore momentum."
            updated = updated.copy(penaltyActive = true, penaltyReason = reason)
        }

        // Reset streak if more than 1 full day passed with no activity
        if (current.lastActiveEpochDay > 0L && todayEpochDay - current.lastActiveEpochDay > 1L) {
            updated = updated.copy(streakDays = 0)
        }

        playerDao.upsertPlayer(updated)
        return updated
    }

    suspend fun triggerSimulatedDailyReset(): String {
        val today = ProgressionCalculator.localEpochDay()
        val player = playerDao.getPlayerOnce() ?: return "Player not initialized"
        val forcedYesterday = player.copy(lastDailyResetEpochDay = today - 1L)
        val after = checkAndRunDailyReset(forcedYesterday, today)
        return if (after.penaltyActive) {
            "Daily reset complete. Penalty Zone activated with recovery quests."
        } else {
            "Daily reset complete. All quests refreshed for the new cycle!"
        }
    }

    suspend fun activatePenaltyZoneManually(reason: String = "Manual discipline recalibration requested.") {
        val today = ProgressionCalculator.localEpochDay()
        val player = playerDao.getPlayerOnce() ?: return
        questDao.clearRecoveryQuests()
        questDao.insertQuests(SystemSeedData.recoveryQuests(today))
        playerDao.upsertPlayer(player.copy(penaltyActive = true, penaltyReason = reason))
    }

    suspend fun markAwakeningSeen() {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(hasSeenAwakening = true))
    }

    suspend fun updatePlayerName(name: String) {
        val clean = name.trim().ifEmpty { "Awakened Player" }.take(28)
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(name = clean))
    }

    suspend fun updateAvatarIndex(index: Int) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(avatarIndex = index.coerceIn(0, 3), customAvatarPath = ""))
    }

    suspend fun updateCustomAvatarPath(path: String) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(customAvatarPath = path))
    }

    suspend fun updateThemeStyle(styleName: String) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(themeStyle = styleName))
    }

    suspend fun updateGlassStyle(styleName: String) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(glassStyle = styleName))
    }

    suspend fun updateDailyFocusTarget(minutes: Int) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(player.copy(dailyFocusTargetMinutes = minutes.coerceIn(15, 300)))
    }

    suspend fun updateNotificationSettings(
        daily: Boolean,
        focus: Boolean,
        deadline: Boolean,
        reset: Boolean,
        streak: Boolean,
        hour: Int,
        minute: Int
    ) {
        val player = playerDao.getPlayerOnce() ?: return
        playerDao.upsertPlayer(
            player.copy(
                notifDailyEnabled = daily,
                notifFocusEnabled = focus,
                notifDeadlineEnabled = deadline,
                notifResetEnabled = reset,
                notifStreakEnabled = streak,
                reminderHour = hour.coerceIn(0, 23),
                reminderMinute = minute.coerceIn(0, 59)
            )
        )
    }

    suspend fun equipReward(reward: SystemRewardEntity) {
        if (!reward.isUnlocked) return
        rewardDao.equipReward(reward.id, reward.rewardType)
        if (reward.rewardType == "TITLE") {
            val player = playerDao.getPlayerOnce() ?: return
            playerDao.upsertPlayer(player.copy(title = reward.name))
        }
    }

    suspend fun allocateStatPoint(type: AttributeType): Boolean {
        val player = playerDao.getPlayerOnce() ?: return false
        if (player.availableStatPoints <= 0) return false
        val updated = player
            .incrementStat(type, 1)
            .copy(availableStatPoints = player.availableStatPoints - 1)
        playerDao.upsertPlayer(updated)
        return true
    }

    suspend fun addCustomQuest(
        title: String,
        description: String,
        category: QuestCategory,
        difficulty: QuestDifficulty,
        attribute: AttributeType,
        targetCount: Int = 1,
        isAiGenerated: Boolean = false
    ): Long {
        val today = ProgressionCalculator.localEpochDay()
        val exp = ProgressionCalculator.calculateQuestExp(difficulty, category)
        val quest = QuestEntity(
            title = title.trim(),
            description = description.trim(),
            category = category.name,
            difficulty = difficulty.name,
            primaryAttribute = attribute.code,
            expReward = exp,
            statPointsReward = difficulty.statBonus,
            targetCount = targetCount.coerceAtLeast(1),
            dueEpochDay = when (category) {
                QuestCategory.WEEKLY -> today + 6
                QuestCategory.MAIN -> today + 14
                QuestCategory.SIDE -> today + 3
                else -> today
            },
            isAiGenerated = isAiGenerated
        )
        return questDao.insertQuest(quest)
    }

    suspend fun updateQuestDetails(
        quest: QuestEntity,
        title: String,
        description: String,
        category: QuestCategory,
        difficulty: QuestDifficulty,
        attribute: AttributeType,
        targetCount: Int
    ) {
        val safeTarget = targetCount.coerceAtLeast(1)
        val exp = ProgressionCalculator.calculateQuestExp(difficulty, category)
        questDao.updateQuest(
            quest.copy(
                title = title.trim(),
                description = description.trim(),
                category = category.name,
                difficulty = difficulty.name,
                primaryAttribute = attribute.code,
                expReward = exp,
                statPointsReward = difficulty.statBonus,
                targetCount = safeTarget,
                currentCount = quest.currentCount.coerceAtMost(safeTarget)
            )
        )
    }

    suspend fun resetAllProgress() {
        val today = ProgressionCalculator.localEpochDay()
        val prev = playerDao.getPlayerOnce()
        questDao.deleteAllQuests()
        focusDao.deleteAllSessions()
        expHistoryDao.deleteAllHistory()
        achievementDao.deleteAllAchievements()
        rewardDao.deleteAllRewards()
        db.habitDao().deleteAll()
        db.habitLogDao().deleteAll()
        db.taskDao().deleteAll()
        db.trainingRoutineDao().deleteAll()
        db.trainingLogDao().deleteAll()
        db.skillUnlockDao().deleteAll()
        db.dungeonProgressDao().deleteAll()
        db.bossProgressDao().deleteAll()
        db.inventoryDao().deleteAll()
        db.shadowUnlockDao().deleteAll()
        db.alarmDao().deleteAll()
        db.notificationLogDao().clearAll()
        val fresh = SystemSeedData.defaultPlayer(today).copy(
            name = prev?.name ?: "Awakened Player",
            avatarIndex = prev?.avatarIndex ?: 0,
            customAvatarPath = prev?.customAvatarPath ?: "",
            themeStyle = prev?.themeStyle ?: "MIDNIGHT_GLASS",
            glassStyle = prev?.glassStyle ?: "FROSTED",
            hasSeenAwakening = true
        )
        playerDao.upsertPlayer(fresh)
        questDao.insertQuests(SystemSeedData.initialQuests(today))
        achievementDao.insertAll(SystemSeedData.initialAchievements())
        rewardDao.insertAll(SystemSeedData.initialRewards())
    }

    suspend fun deleteQuest(quest: QuestEntity) {
        questDao.deleteQuest(quest)
    }

    suspend fun incrementQuestProgress(quest: QuestEntity, delta: Int = 1): LevelUpEvent? {
        if (quest.isCompleted) return null
        val newCount = (quest.currentCount + delta).coerceIn(0, quest.targetCount)
        return if (newCount >= quest.targetCount) {
            completeQuest(quest.copy(currentCount = newCount))
        } else {
            questDao.updateQuest(quest.copy(currentCount = newCount))
            null
        }
    }

    suspend fun completeQuest(quest: QuestEntity): LevelUpEvent? {
        if (quest.isCompleted) return null
        val now = System.currentTimeMillis()
        val today = ProgressionCalculator.localEpochDay()
        val completedQuest = quest.copy(
            currentCount = quest.targetCount,
            isCompleted = true,
            isFailed = false,
            completedAt = now
        )
        questDao.updateQuest(completedQuest)

        val player = playerDao.getPlayerOnce() ?: return null
        val sourceType = if (quest.isRecoveryQuest) "RECOVERY" else "QUEST"

        expHistoryDao.insertEntry(
            ExpHistoryEntity(
                amount = quest.expReward,
                sourceTitle = quest.title,
                sourceType = sourceType,
                attributeCode = quest.primaryAttribute,
                timestamp = now,
                epochDay = today
            )
        )

        val nextStreak = ProgressionCalculator.calculateNextStreak(
            currentStreak = player.streakDays,
            lastActiveEpochDay = player.lastActiveEpochDay,
            todayEpochDay = today
        )

        // Check if completing a recovery quest clears the Penalty Zone
        val remainingRecovery = if (quest.isRecoveryQuest) {
            questDao.getAllQuestsOnce().count { it.isRecoveryQuest && !it.isCompleted }
        } else -1

        val baseUpdated = player.copy(
            totalQuestsCompleted = player.totalQuestsCompleted + 1,
            streakDays = nextStreak,
            bestStreakDays = maxOf(player.bestStreakDays, nextStreak),
            lastActiveEpochDay = today,
            availableStatPoints = player.availableStatPoints + quest.statPointsReward,
            penaltyActive = if (remainingRecovery == 0) false else player.penaltyActive,
            penaltyReason = if (remainingRecovery == 0) "" else player.penaltyReason
        )

        // Check if clearing this quest completes all daily quests for the day (+100 EXP Daily Sweep Bonus)
        var dailySweepBonus = 0
        if (quest.categoryEnum == QuestCategory.DAILY && !quest.isRecoveryQuest) {
            val dailies = questDao.getAllQuestsOnce().filter {
                it.categoryEnum == QuestCategory.DAILY && !it.isRecoveryQuest
            }
            if (dailies.isNotEmpty() && dailies.all { it.isCompleted }) {
                val bonusTitle = "Daily Sweep Bonus"
                if (expHistoryDao.countHistoryByTitleForDay(bonusTitle, today) == 0) {
                    dailySweepBonus = 100
                    expHistoryDao.insertEntry(
                        ExpHistoryEntity(
                            amount = dailySweepBonus,
                            sourceTitle = bonusTitle,
                            sourceType = "QUEST",
                            attributeCode = AttributeType.DISC.code,
                            timestamp = now,
                            epochDay = today
                        )
                    )
                }
            }
        }

        val questGold = (quest.expReward / 3).coerceAtLeast(15)
        val resultEvent = applyExpAndEvaluateMilestones(
            player = baseUpdated.copy(gold = baseUpdated.gold + questGold),
            gainedExp = quest.expReward + dailySweepBonus,
            sourceTitle = quest.title,
            logHistory = false
        )
        rpg.logNotification("Quest Cleared", "${quest.title} (+${quest.expReward + dailySweepBonus} EXP, +${questGold}G)", "QUEST")
        if (quest.difficultyEnum == QuestDifficulty.HARD || quest.difficultyEnum == QuestDifficulty.EXTREME) {
            rpg.addItem("mat_mana_crystal", 1)
        } else {
            rpg.addItem("mat_essence_shard", 1)
        }
        rpg.advanceChallenges(triggerType = "ANY")
        return resultEvent
    }

    suspend fun logFocusSession(
        label: String,
        mode: FocusMode,
        plannedMinutes: Int,
        completedMinutes: Int,
        attribute: AttributeType,
        startedAt: Long
    ): LevelUpEvent? {
        if (completedMinutes <= 0) return null
        val now = System.currentTimeMillis()
        val today = ProgressionCalculator.localEpochDay()
        val expEarned = ProgressionCalculator.calculateFocusExp(completedMinutes)

        focusDao.insertSession(
            FocusSessionEntity(
                label = label.ifBlank { "${mode.label} Session" },
                modeName = mode.label,
                plannedMinutes = plannedMinutes,
                completedMinutes = completedMinutes,
                targetAttribute = attribute.code,
                expEarned = expEarned,
                startedAt = startedAt,
                completedAt = now,
                epochDay = today,
                isCompleted = true
            )
        )

        expHistoryDao.insertEntry(
            ExpHistoryEntity(
                amount = expEarned,
                sourceTitle = "Lock-In: $completedMinutes min",
                sourceType = "FOCUS",
                attributeCode = attribute.code,
                timestamp = now,
                epochDay = today
            )
        )

        val player = playerDao.getPlayerOnce() ?: return null
        val nextStreak = ProgressionCalculator.calculateNextStreak(
            currentStreak = player.streakDays,
            lastActiveEpochDay = player.lastActiveEpochDay,
            todayEpochDay = today
        )

        val updated = player
            .incrementStat(attribute, if (completedMinutes >= 25) 1 else 0)
            .copy(
                totalFocusMinutes = player.totalFocusMinutes + completedMinutes,
                streakDays = nextStreak,
                bestStreakDays = maxOf(player.bestStreakDays, nextStreak),
                lastActiveEpochDay = today
            )

        val focusGold = (completedMinutes).coerceAtLeast(5)
        val event = applyExpAndEvaluateMilestones(
            player = updated.copy(gold = updated.gold + focusGold),
            gainedExp = expEarned,
            sourceTitle = "Focus Session",
            logHistory = false
        )
        rpg.logNotification("Focus Logged", "${completedMinutes}m deep work (+$expEarned EXP, +${focusGold}G)", "EXP")
        rpg.advanceChallenges(triggerType = "FOCUS")
        return event
    }

    private suspend fun applyExpAndEvaluateMilestones(
        player: PlayerProfileEntity,
        gainedExp: Int,
        sourceTitle: String,
        logHistory: Boolean
    ): LevelUpEvent? {
        val today = ProgressionCalculator.localEpochDay()
        if (logHistory) {
            expHistoryDao.insertEntry(
                ExpHistoryEntity(
                    amount = gainedExp,
                    sourceTitle = sourceTitle,
                    sourceType = "ACHIEVEMENT",
                    attributeCode = AttributeType.DISC.code,
                    epochDay = today
                )
            )
        }

        val result = ProgressionCalculator.applyExp(
            currentLevel = player.level,
            currentExp = player.currentExp,
            totalExp = player.totalExp,
            availableStatPoints = player.availableStatPoints,
            gainedExp = gainedExp
        )

        var updatedPlayer = player.copy(
            level = result.updatedLevel,
            currentExp = result.updatedCurrentExp,
            totalExp = result.updatedTotalExp,
            availableStatPoints = result.updatedAvailableStatPoints
        )

        // Unlock Rewards based on level
        val newlyUnlockedRewards = mutableListOf<String>()
        rewardDao.getAllRewardsOnce().forEach { reward ->
            if (!reward.isUnlocked && updatedPlayer.level >= reward.requiredLevel) {
                rewardDao.updateReward(reward.copy(isUnlocked = true))
                newlyUnlockedRewards.add(reward.name)
            }
        }

        // Update & unlock Achievements
        val newlyUnlockedAchievements = mutableListOf<String>()
        var achievementBonusExp = 0
        achievementDao.getAllAchievementsOnce().forEach { ach ->
            val progress = when (ach.category) {
                "QUESTS" -> updatedPlayer.totalQuestsCompleted
                "STREAK" -> maxOf(updatedPlayer.streakDays, updatedPlayer.bestStreakDays)
                "FOCUS" -> updatedPlayer.totalFocusMinutes
                "LEVEL" -> updatedPlayer.level
                else -> ach.currentProgress
            }
            if (!ach.isUnlocked && progress >= ach.requiredValue) {
                achievementDao.updateAchievement(
                    ach.copy(
                        currentProgress = progress,
                        isUnlocked = true,
                        unlockedAt = System.currentTimeMillis()
                    )
                )
                newlyUnlockedAchievements.add(ach.title)
                achievementBonusExp += ach.expReward
            } else if (progress != ach.currentProgress) {
                achievementDao.updateAchievement(ach.copy(currentProgress = progress))
            }
        }

        // Apply bonus achievement EXP once without infinite recursion
        var finalResult = result
        if (achievementBonusExp > 0) {
            expHistoryDao.insertEntry(
                ExpHistoryEntity(
                    amount = achievementBonusExp,
                    sourceTitle = "Achievement Bonus",
                    sourceType = "ACHIEVEMENT",
                    attributeCode = AttributeType.DISC.code,
                    epochDay = today
                )
            )
            finalResult = ProgressionCalculator.applyExp(
                currentLevel = updatedPlayer.level,
                currentExp = updatedPlayer.currentExp,
                totalExp = updatedPlayer.totalExp,
                availableStatPoints = updatedPlayer.availableStatPoints,
                gainedExp = achievementBonusExp
            )
            updatedPlayer = updatedPlayer.copy(
                level = finalResult.updatedLevel,
                currentExp = finalResult.updatedCurrentExp,
                totalExp = finalResult.updatedTotalExp,
                availableStatPoints = finalResult.updatedAvailableStatPoints
            )
            // Re-check level-gated rewards if bonus achievement EXP pushed player across a threshold
            rewardDao.getAllRewardsOnce().forEach { reward ->
                if (!reward.isUnlocked && updatedPlayer.level >= reward.requiredLevel) {
                    rewardDao.updateReward(reward.copy(isUnlocked = true))
                    newlyUnlockedRewards.add(reward.name)
                }
            }
        }

        // Update title automatically only if player is still using the default rank title
        val oldRank = Rank.forLevel(player.level)
        val newRank = Rank.forLevel(updatedPlayer.level)
        if (newRank != oldRank && updatedPlayer.title == oldRank.titlePrefix) {
            updatedPlayer = updatedPlayer.copy(title = newRank.titlePrefix)
        }

        playerDao.upsertPlayer(updatedPlayer)

        val totalLevelsGained = updatedPlayer.level > player.level
        return if (totalLevelsGained || newlyUnlockedAchievements.isNotEmpty() || newlyUnlockedRewards.isNotEmpty()) {
            LevelUpEvent(
                previousLevel = player.level,
                newLevel = updatedPlayer.level,
                previousRank = Rank.forLevel(player.level),
                newRank = newRank,
                statPointsGained = updatedPlayer.availableStatPoints - player.availableStatPoints,
                newlyUnlockedRewards = newlyUnlockedRewards,
                newlyUnlockedAchievements = newlyUnlockedAchievements
            )
        } else null
    }
}
