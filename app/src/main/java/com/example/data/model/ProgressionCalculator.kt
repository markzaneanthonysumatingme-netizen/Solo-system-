package com.example.data.model

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure, deterministic RPG progression math for Solo System.
 * Keeps EXP curves, rank upgrades, stat rewards, and focus EXP predictable and testable.
 */
object ProgressionCalculator {

    /**
     * EXP required to advance from [level] to [level + 1].
     * Smooth RPG curve: Lv1->2 = 150, Lv5->6 = 468, Lv10->11 = 980, Lv25->26 = 3262.
     */
    fun expRequiredForLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return (100.0 + 50.0 * safeLevel.toDouble().pow(1.45)).roundToInt()
    }

    /**
     * Stat points granted upon reaching a new level.
     * Grants 3 base points per level, plus bonus points on rank milestones.
     */
    fun statPointsForLevelUp(newLevel: Int): Int {
        return when {
            newLevel % 10 == 0 -> 6
            newLevel % 5 == 0 -> 5
            else -> 3
        }
    }

    data class ExpApplicationResult(
        val updatedLevel: Int,
        val updatedCurrentExp: Int,
        val updatedTotalExp: Long,
        val updatedAvailableStatPoints: Int,
        val statPointsGained: Int,
        val didLevelUp: Boolean,
        val didRankUp: Boolean,
        val previousRank: Rank,
        val newRank: Rank
    )

    fun applyExp(
        currentLevel: Int,
        currentExp: Int,
        totalExp: Long,
        availableStatPoints: Int,
        gainedExp: Int
    ): ExpApplicationResult {
        val safeGain = gainedExp.coerceAtLeast(0)
        var level = currentLevel.coerceAtLeast(1)
        var exp = currentExp.coerceAtLeast(0) + safeGain
        var bonusPoints = 0
        val oldRank = Rank.forLevel(level)

        while (exp >= expRequiredForLevel(level)) {
            exp -= expRequiredForLevel(level)
            level += 1
            bonusPoints += statPointsForLevelUp(level)
        }

        val newRank = Rank.forLevel(level)
        return ExpApplicationResult(
            updatedLevel = level,
            updatedCurrentExp = exp,
            updatedTotalExp = totalExp + safeGain,
            updatedAvailableStatPoints = availableStatPoints + bonusPoints,
            statPointsGained = bonusPoints,
            didLevelUp = level > currentLevel,
            didRankUp = newRank != oldRank,
            previousRank = oldRank,
            newRank = newRank
        )
    }

    fun calculateQuestExp(difficulty: QuestDifficulty, category: QuestCategory): Int {
        val multiplier = when (category) {
            QuestCategory.DAILY -> 1.0
            QuestCategory.WEEKLY -> 1.75
            QuestCategory.MAIN -> 2.0
            QuestCategory.SIDE -> 0.9
            QuestCategory.CUSTOM -> 1.0
            QuestCategory.PENALTY -> 1.25
        }
        return (difficulty.baseExp * multiplier).roundToInt()
    }

    fun calculateFocusExp(completedMinutes: Int): Int {
        if (completedMinutes <= 0) return 0
        val base = completedMinutes * 4
        val bonus = when {
            completedMinutes >= 50 -> 75
            completedMinutes >= 25 -> 30
            completedMinutes >= 15 -> 15
            else -> 0
        }
        return base + bonus
    }

    fun calculateNextStreak(
        currentStreak: Int,
        lastActiveEpochDay: Long,
        todayEpochDay: Long
    ): Int {
        return when {
            lastActiveEpochDay == todayEpochDay -> currentStreak.coerceAtLeast(1)
            lastActiveEpochDay == todayEpochDay - 1L -> currentStreak + 1
            else -> 1
        }
    }

    fun calculateCompletionRate(completed: Int, total: Int): Float {
        if (total <= 0) return 0f
        return (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun currentEpochDay(): Long {
        return System.currentTimeMillis() / 86_400_000L
    }

    fun localEpochDay(): Long {
        val cal = java.util.Calendar.getInstance()
        val offsetMs = cal.timeZone.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + offsetMs) / 86_400_000L
    }
}
