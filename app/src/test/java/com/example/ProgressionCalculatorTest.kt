package com.example

import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.Rank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionCalculatorTest {

    @Test
    fun `rank thresholds match E through National progression`() {
        assertEquals(Rank.E, Rank.forLevel(1))
        assertEquals(Rank.D, Rank.forLevel(5))
        assertEquals(Rank.C, Rank.forLevel(12))
        assertEquals(Rank.B, Rank.forLevel(22))
        assertEquals(Rank.A, Rank.forLevel(35))
        assertEquals(Rank.S, Rank.forLevel(50))
        assertEquals(Rank.NATIONAL, Rank.forLevel(75))
    }

    @Test
    fun `single and multi level up calculates EXP and stat points accurately`() {
        val neededLv1 = ProgressionCalculator.expRequiredForLevel(1)
        val noLvl = ProgressionCalculator.applyExp(
            currentLevel = 1,
            currentExp = 0,
            totalExp = 0L,
            availableStatPoints = 5,
            gainedExp = neededLv1 - 10
        )
        assertFalse(noLvl.didLevelUp)
        assertEquals(1, noLvl.updatedLevel)

        val multi = ProgressionCalculator.applyExp(
            currentLevel = 1,
            currentExp = 0,
            totalExp = 0L,
            availableStatPoints = 0,
            gainedExp = 1500
        )
        assertTrue(multi.didLevelUp)
        assertTrue(multi.updatedLevel >= 5)
        assertEquals(Rank.D, multi.newRank)
        assertTrue(multi.didRankUp)
        assertTrue(multi.statPointsGained > 0)
        assertEquals(1500L, multi.updatedTotalExp)
    }

    @Test
    fun `streak increments on consecutive days and resets after gap`() {
        assertEquals(1, ProgressionCalculator.calculateNextStreak(0, 0, 100))
        assertEquals(5, ProgressionCalculator.calculateNextStreak(5, 100, 100))
        assertEquals(6, ProgressionCalculator.calculateNextStreak(5, 100, 101))
        assertEquals(1, ProgressionCalculator.calculateNextStreak(5, 100, 103))
    }

    @Test
    fun `focus and quest EXP scale with difficulty and duration`() {
        assertTrue(
            ProgressionCalculator.calculateQuestExp(QuestDifficulty.EXTREME, QuestCategory.MAIN) >
                ProgressionCalculator.calculateQuestExp(QuestDifficulty.EASY, QuestCategory.DAILY)
        )
        assertTrue(
            ProgressionCalculator.calculateFocusExp(50) >
                ProgressionCalculator.calculateFocusExp(25)
        )
        assertEquals(0, ProgressionCalculator.calculateFocusExp(0))
        assertEquals(0.5f, ProgressionCalculator.calculateCompletionRate(2, 4), 0.001f)
    }
}
