package com.example.data.local

import com.example.data.model.AchievementEntity
import com.example.data.model.AttributeType
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.QuestEntity
import com.example.data.model.SystemRewardEntity

object SystemSeedData {

    fun defaultPlayer(todayEpochDay: Long): PlayerProfileEntity = PlayerProfileEntity(
        id = 1,
        name = "Awakened Player",
        title = "Unawakened Novice",
        level = 1,
        currentExp = 0,
        totalExp = 0L,
        availableStatPoints = 5,
        str = 10,
        intStat = 10,
        vit = 10,
        disc = 10,
        foc = 10,
        cha = 10,
        streakDays = 0,
        bestStreakDays = 0,
        totalQuestsCompleted = 0,
        totalFocusMinutes = 0,
        dailyFocusTargetMinutes = 60,
        lastDailyResetEpochDay = todayEpochDay,
        lastActiveEpochDay = 0L,
        hasSeenAwakening = false
    )

    fun initialQuests(todayEpochDay: Long): List<QuestEntity> = listOf(
        // Daily Quests (classic Solo Leveling inspired, healthy & realistic)
        QuestEntity(
            title = "Strength Conditioning",
            description = "Complete 25 push-ups or 15 minutes of bodyweight training.",
            category = QuestCategory.DAILY.name,
            difficulty = QuestDifficulty.NORMAL.name,
            primaryAttribute = AttributeType.STR.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.NORMAL, QuestCategory.DAILY),
            statPointsReward = 1,
            targetCount = 25,
            dueEpochDay = todayEpochDay
        ),
        QuestEntity(
            title = "Core Knowledge Study",
            description = "Read 20 pages of a book or study a core skill for 30 minutes.",
            category = QuestCategory.DAILY.name,
            difficulty = QuestDifficulty.NORMAL.name,
            primaryAttribute = AttributeType.INT.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.NORMAL, QuestCategory.DAILY),
            statPointsReward = 1,
            targetCount = 20,
            dueEpochDay = todayEpochDay
        ),
        QuestEntity(
            title = "Hydration & Vitality Protocol",
            description = "Drink 4 full glasses of water and take a 10-minute walk outdoors.",
            category = QuestCategory.DAILY.name,
            difficulty = QuestDifficulty.EASY.name,
            primaryAttribute = AttributeType.VIT.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.EASY, QuestCategory.DAILY),
            statPointsReward = 0,
            targetCount = 4,
            dueEpochDay = todayEpochDay
        ),
        QuestEntity(
            title = "Deep Lock-In Block",
            description = "Complete one distraction-free focus session of at least 25 minutes.",
            category = QuestCategory.DAILY.name,
            difficulty = QuestDifficulty.NORMAL.name,
            primaryAttribute = AttributeType.FOC.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.NORMAL, QuestCategory.DAILY),
            statPointsReward = 1,
            targetCount = 1,
            dueEpochDay = todayEpochDay
        ),
        // Weekly Quests
        QuestEntity(
            title = "Endurance Circuit",
            description = "Log 4 physical workout or brisk cardio sessions this week.",
            category = QuestCategory.WEEKLY.name,
            difficulty = QuestDifficulty.HARD.name,
            primaryAttribute = AttributeType.STR.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.HARD, QuestCategory.WEEKLY),
            statPointsReward = 2,
            targetCount = 4,
            dueEpochDay = todayEpochDay + 6
        ),
        QuestEntity(
            title = "Monarch's Deep Focus Week",
            description = "Accumulate 180 minutes in Lock-In Mode across the week.",
            category = QuestCategory.WEEKLY.name,
            difficulty = QuestDifficulty.HARD.name,
            primaryAttribute = AttributeType.FOC.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.HARD, QuestCategory.WEEKLY),
            statPointsReward = 2,
            targetCount = 180,
            dueEpochDay = todayEpochDay + 6
        ),
        // Main Quest
        QuestEntity(
            title = "Class Awakening Trial",
            description = "Complete 10 total quests and establish a 3-day consistency streak.",
            category = QuestCategory.MAIN.name,
            difficulty = QuestDifficulty.EXTREME.name,
            primaryAttribute = AttributeType.DISC.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.EXTREME, QuestCategory.MAIN),
            statPointsReward = 3,
            targetCount = 10,
            dueEpochDay = todayEpochDay + 14
        ),
        // Side Quest
        QuestEntity(
            title = "Social Resonance",
            description = "Send a thoughtful check-in message or have a meaningful conversation.",
            category = QuestCategory.SIDE.name,
            difficulty = QuestDifficulty.EASY.name,
            primaryAttribute = AttributeType.CHA.code,
            expReward = ProgressionCalculator.calculateQuestExp(QuestDifficulty.EASY, QuestCategory.SIDE),
            statPointsReward = 0,
            targetCount = 1,
            dueEpochDay = todayEpochDay + 2
        )
    )

    fun recoveryQuests(todayEpochDay: Long): List<QuestEntity> = listOf(
        QuestEntity(
            title = "Recovery Reset: Hydrate & Stretch",
            description = "Drink a tall glass of water and stretch gently for 5 minutes to reboot your rhythm.",
            category = QuestCategory.PENALTY.name,
            difficulty = QuestDifficulty.EASY.name,
            primaryAttribute = AttributeType.VIT.code,
            expReward = 65,
            statPointsReward = 1,
            targetCount = 1,
            isRecoveryQuest = true,
            dueEpochDay = todayEpochDay
        ),
        QuestEntity(
            title = "Recovery Sprint: 15-Min Focus",
            description = "Complete a short, low-friction 15-minute Lock-In session on your single top priority.",
            category = QuestCategory.PENALTY.name,
            difficulty = QuestDifficulty.NORMAL.name,
            primaryAttribute = AttributeType.DISC.code,
            expReward = 120,
            statPointsReward = 1,
            targetCount = 1,
            isRecoveryQuest = true,
            dueEpochDay = todayEpochDay
        )
    )

    fun initialAchievements(): List<AchievementEntity> = listOf(
        AchievementEntity(
            id = "first_quest",
            title = "First Blood",
            description = "Complete your very first quest in the System.",
            category = "QUESTS",
            requiredValue = 1,
            expReward = 100,
            titleReward = "Awakened Beginner"
        ),
        AchievementEntity(
            id = "quest_hunter_10",
            title = "Gate Clearer",
            description = "Complete 10 total quests.",
            category = "QUESTS",
            requiredValue = 10,
            expReward = 250,
            titleReward = "Gate Clearer"
        ),
        AchievementEntity(
            id = "quest_hunter_50",
            title = "Dungeon Veteran",
            description = "Complete 50 total quests.",
            category = "QUESTS",
            requiredValue = 50,
            expReward = 600,
            titleReward = "Dungeon Veteran"
        ),
        AchievementEntity(
            id = "streak_3",
            title = "Spark of Discipline",
            description = "Maintain a 3-day active streak.",
            category = "STREAK",
            requiredValue = 3,
            expReward = 200,
            titleReward = "Consistent Hunter"
        ),
        AchievementEntity(
            id = "streak_7",
            title = "Iron Will",
            description = "Maintain a 7-day active streak.",
            category = "STREAK",
            requiredValue = 7,
            expReward = 450,
            titleReward = "Iron-Willed"
        ),
        AchievementEntity(
            id = "focus_60",
            title = "Tunnel Vision",
            description = "Log 60 total minutes in Lock-In Mode.",
            category = "FOCUS",
            requiredValue = 60,
            expReward = 180,
            titleReward = "Deep Focus Initiate"
        ),
        AchievementEntity(
            id = "focus_300",
            title = "Time Architect",
            description = "Log 300 total minutes in Lock-In Mode.",
            category = "FOCUS",
            requiredValue = 300,
            expReward = 500,
            titleReward = "Time Architect"
        ),
        AchievementEntity(
            id = "level_5",
            title = "D-Rank Breakthrough",
            description = "Reach Player Level 5.",
            category = "LEVEL",
            requiredValue = 5,
            expReward = 300,
            titleReward = "Rising Hunter"
        ),
        AchievementEntity(
            id = "level_12",
            title = "C-Rank Ascension",
            description = "Reach Player Level 12.",
            category = "LEVEL",
            requiredValue = 12,
            expReward = 550,
            titleReward = "Focused Vanguard"
        ),
        AchievementEntity(
            id = "level_22",
            title = "B-Rank Dominance",
            description = "Reach Player Level 22.",
            category = "LEVEL",
            requiredValue = 22,
            expReward = 900,
            titleReward = "Steel Disciplinarian"
        )
    )

    fun initialRewards(): List<SystemRewardEntity> = listOf(
        SystemRewardEntity(
            id = "title_novice",
            name = "Unawakened Novice",
            description = "Starting title assigned upon System detection.",
            rewardType = "TITLE",
            requiredLevel = 1,
            isUnlocked = true,
            isEquipped = true
        ),
        SystemRewardEntity(
            id = "title_survivor",
            name = "One Who Overcomes Adversity",
            description = "Title awarded for proving resilience early on.",
            rewardType = "TITLE",
            requiredLevel = 3,
            isUnlocked = false
        ),
        SystemRewardEntity(
            id = "title_wolf_slayer",
            name = "Procrastination Slayer",
            description = "Bonus bragging rights for relentless daily execution.",
            rewardType = "TITLE",
            requiredLevel = 7,
            isUnlocked = false
        ),
        SystemRewardEntity(
            id = "title_vanguard",
            name = "Electric Vanguard",
            description = "Unlocked at C-Rank progression milestone.",
            rewardType = "TITLE",
            requiredLevel = 12,
            isUnlocked = false
        ),
        SystemRewardEntity(
            id = "title_monarch",
            name = "Monarch of Discipline",
            description = "Prestigious title reserved for elite S-Rank players.",
            rewardType = "TITLE",
            requiredLevel = 50,
            isUnlocked = false
        ),
        SystemRewardEntity(
            id = "aura_cyan",
            name = "System Cyan Frame",
            description = "Signature holographic electric-blue interface glow.",
            rewardType = "AURA",
            requiredLevel = 1,
            isUnlocked = true,
            isEquipped = true
        ),
        SystemRewardEntity(
            id = "aura_violet",
            name = "Shadow Violet Surge",
            description = "Unlocked at Level 5. Amplifies dark violet accents.",
            rewardType = "AURA",
            requiredLevel = 5,
            isUnlocked = false
        ),
        SystemRewardEntity(
            id = "aura_gold",
            name = "National Monarch Gold",
            description = "Unlocked at Level 20. Solar gold prestige crest.",
            rewardType = "AURA",
            requiredLevel = 20,
            isUnlocked = false
        )
    )
}
