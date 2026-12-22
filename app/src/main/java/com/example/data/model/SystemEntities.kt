package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "Player One",
    val title: String = "Awakened Beginner",
    val level: Int = 1,
    val currentExp: Int = 0,
    val totalExp: Long = 0L,
    val availableStatPoints: Int = 5,
    val str: Int = 10,
    val intStat: Int = 10,
    val vit: Int = 10,
    val disc: Int = 10,
    val foc: Int = 10,
    val cha: Int = 10,
    val streakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val totalQuestsCompleted: Int = 0,
    val totalFocusMinutes: Int = 0,
    val dailyFocusTargetMinutes: Int = 60,
    val avatarIndex: Int = 0,
    val customAvatarPath: String = "",
    val themeStyle: String = "MIDNIGHT_GLASS",
    val glassStyle: String = "FROSTED",
    val penaltyActive: Boolean = false,
    val penaltyReason: String = "",
    val lastDailyResetEpochDay: Long = 0L,
    val lastActiveEpochDay: Long = 0L,
    val hasSeenAwakening: Boolean = false,
    val notifDailyEnabled: Boolean = true,
    val notifFocusEnabled: Boolean = true,
    val notifDeadlineEnabled: Boolean = true,
    val notifResetEnabled: Boolean = true,
    val notifStreakEnabled: Boolean = true,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 30
) {
    val rank: Rank get() = Rank.forLevel(level)

    fun statValue(type: AttributeType): Int = when (type) {
        AttributeType.STR -> str
        AttributeType.INT -> intStat
        AttributeType.VIT -> vit
        AttributeType.DISC -> disc
        AttributeType.FOC -> foc
        AttributeType.CHA -> cha
    }

    fun incrementStat(type: AttributeType, delta: Int = 1): PlayerProfileEntity = when (type) {
        AttributeType.STR -> copy(str = str + delta)
        AttributeType.INT -> copy(intStat = intStat + delta)
        AttributeType.VIT -> copy(vit = vit + delta)
        AttributeType.DISC -> copy(disc = disc + delta)
        AttributeType.FOC -> copy(foc = foc + delta)
        AttributeType.CHA -> copy(cha = cha + delta)
    }
}

@Entity(tableName = "quests")
data class QuestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val category: String,
    val difficulty: String,
    val primaryAttribute: String,
    val expReward: Int,
    val statPointsReward: Int,
    val targetCount: Int = 1,
    val currentCount: Int = 0,
    val isCompleted: Boolean = false,
    val isFailed: Boolean = false,
    val isAiGenerated: Boolean = false,
    val isRecoveryQuest: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val dueEpochDay: Long = 0L,
    val completedAt: Long? = null
) {
    val categoryEnum: QuestCategory get() = QuestCategory.fromName(category)
    val difficultyEnum: QuestDifficulty get() = QuestDifficulty.fromName(difficulty)
    val attributeEnum: AttributeType get() = AttributeType.fromCode(primaryAttribute)
}

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val modeName: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val targetAttribute: String,
    val expEarned: Int,
    val startedAt: Long,
    val completedAt: Long,
    val epochDay: Long,
    val isCompleted: Boolean = true
)

@Entity(tableName = "exp_history")
data class ExpHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Int,
    val sourceTitle: String,
    val sourceType: String, // "QUEST", "FOCUS", "ACHIEVEMENT", "RECOVERY"
    val attributeCode: String,
    val timestamp: Long = System.currentTimeMillis(),
    val epochDay: Long
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val requiredValue: Int,
    val currentProgress: Int = 0,
    val expReward: Int = 150,
    val titleReward: String = "",
    val isUnlocked: Boolean = false,
    val unlockedAt: Long? = null
)

@Entity(tableName = "system_rewards")
data class SystemRewardEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val rewardType: String, // "TITLE", "AURA", "PERK"
    val requiredLevel: Int,
    val isUnlocked: Boolean = false,
    val isEquipped: Boolean = false
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user" or "model"
    val content: String,
    val suggestedQuestsJson: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class SuggestedQuest(
    val title: String,
    val description: String,
    val category: QuestCategory,
    val difficulty: QuestDifficulty,
    val attribute: AttributeType,
    val expReward: Int,
    val statPointsReward: Int
)

data class LevelUpEvent(
    val previousLevel: Int,
    val newLevel: Int,
    val previousRank: Rank,
    val newRank: Rank,
    val statPointsGained: Int,
    val newlyUnlockedRewards: List<String> = emptyList(),
    val newlyUnlockedAchievements: List<String> = emptyList()
)
