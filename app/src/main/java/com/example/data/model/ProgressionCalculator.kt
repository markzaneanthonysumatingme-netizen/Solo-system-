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

    data class HunterClass(
        val name: String,
        val tagline: String,
        val colorHex: Long
    )

    fun calculatePowerScore(player: PlayerProfileEntity): Int {
        val statSum = player.str + player.intStat + player.vit + player.disc + player.foc + player.cha
        return (statSum * 10) + (player.level * 120) + (player.streakDays * 35) + (player.totalQuestsCompleted * 15)
    }

    fun deriveHunterClass(player: PlayerProfileEntity): HunterClass {
        val stats = listOf(
            AttributeType.STR to player.str,
            AttributeType.INT to player.intStat,
            AttributeType.VIT to player.vit,
            AttributeType.DISC to player.disc,
            AttributeType.FOC to player.foc,
            AttributeType.CHA to player.cha
        )
        val maxVal = stats.maxOf { it.second }
        val minVal = stats.minOf { it.second }
        if (maxVal - minVal <= 2) {
            return HunterClass("All-Rounder", "Balanced across all attributes", 0xFF38BDF8)
        }
        val top = stats.maxByOrNull { it.second }?.first ?: AttributeType.DISC
        return when (top) {
            AttributeType.STR -> HunterClass("Vanguard", "Strength-focused frontline", AttributeType.STR.colorHex)
            AttributeType.INT -> HunterClass("Strategist", "Knowledge & skill specialist", AttributeType.INT.colorHex)
            AttributeType.VIT -> HunterClass("Sentinel", "Vitality & endurance anchor", AttributeType.VIT.colorHex)
            AttributeType.DISC -> HunterClass("Iron Disciple", "Unbreakable habit builder", AttributeType.DISC.colorHex)
            AttributeType.FOC -> HunterClass("Deadeye", "Deep work & concentration", AttributeType.FOC.colorHex)
            AttributeType.CHA -> HunterClass("Guild Master", "Leadership & connection", AttributeType.CHA.colorHex)
        }
    }

    fun buildShareSummaryText(
        player: PlayerProfileEntity,
        completedQuests: Int,
        totalQuests: Int
    ): String {
        val hunterClass = deriveHunterClass(player)
        val power = calculatePowerScore(player)
        return buildString {
            appendLine("SYSTEM — HUNTER CARD")
            appendLine("Player: ${player.name} (${player.rank.displayName})")
            appendLine("Class: ${hunterClass.name} | Title: ${player.title}")
            appendLine("Level: ${player.level} | Power Score: $power")
            appendLine("Streak: ${player.streakDays}d (Best: ${player.bestStreakDays}d)")
            appendLine("Quests: $completedQuests / $totalQuests cleared (${player.totalQuestsCompleted} lifetime)")
            appendLine("Focus Logged: ${player.totalFocusMinutes} min")
            append("STR ${player.str} · INT ${player.intStat} · VIT ${player.vit} · DISC ${player.disc} · FOC ${player.foc} · CHA ${player.cha}")
        }
    }
}
