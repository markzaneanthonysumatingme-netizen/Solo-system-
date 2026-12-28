package com.example

import com.example.data.model.DomainCalculators
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.SavingsContributionEntity
import com.example.data.model.SleepRecordEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.model.TaskEntity
import com.example.data.model.WalletEntity
import com.example.data.model.WalletTransactionEntity
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.BuiltInThemePreset
import com.example.ui.theme.buildSystemPalette
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class System4CoreTest {

    @Test
    fun currencyParsingAndConversion_exactMinorUnits() {
        assertEquals(12345L, CurrencyUtils.parseToMinorUnits("123.45", "PHP"))
        assertEquals(1500L, CurrencyUtils.parseToMinorUnits("1500", "JPY"))
        assertEquals(1234L, CurrencyUtils.parseToMinorUnits("1.234", "KWD"))
        assertEquals("₱123.45", CurrencyUtils.format(12345L, "PHP"))
        assertEquals("¥1,500", CurrencyUtils.format(1500L, "JPY"))
        // Convert 10.00 USD to PHP at explicit 56.50 rate => 565.00 PHP (56500 minor units)
        assertEquals(56500L, CurrencyUtils.convertMinorUnits(1000L, "USD", "PHP", "56.50"))
        // Convert 10.00 USD to JPY at explicit 150 rate => 1500 JPY (0 fraction digits)
        assertEquals(1500L, CurrencyUtils.convertMinorUnits(1000L, "USD", "JPY", "150"))
    }

    @Test
    fun walletSummary_excludesTransfersFromIncomeAndExpenses() {
        val wallet = WalletEntity(id = 1L, name = "Cash", currencyCode = "PHP", startingBalanceMinor = 100000L)
        val txs = listOf(
            WalletTransactionEntity(walletId = 1L, type = "INCOME", amountMinor = 50000L, category = "Salary"),
            WalletTransactionEntity(walletId = 1L, type = "EXPENSE", amountMinor = 20000L, category = "Food"),
            WalletTransactionEntity(walletId = 1L, type = "TRANSFER_OUT", amountMinor = 10000L, category = "Transfer", transferGroupId = "g1"),
            WalletTransactionEntity(walletId = 1L, type = "TRANSFER_IN", amountMinor = 5000L, category = "Transfer", transferGroupId = "g2")
        )
        val summary = DomainCalculators.calculateWalletSummary(wallet, txs)
        assertEquals(50000L, summary.totalIncomeMinor)
        assertEquals(20000L, summary.totalExpensesMinor)
        assertEquals(10000L, summary.totalTransferOutMinor)
        assertEquals(5000L, summary.totalTransferInMinor)
        // 1000 + 500 - 200 + 50 - 100 = 1250 => 125000 minor units
        assertEquals(125000L, summary.currentBalanceMinor)
    }

    @Test
    fun savingsLedger_recalculatesAccurately() {
        val entries = listOf(
            SavingsContributionEntity(savingsGoalId = 1L, type = "CONTRIBUTION", amountMinor = 10000L),
            SavingsContributionEntity(savingsGoalId = 1L, type = "WITHDRAWAL", amountMinor = 2500L),
            SavingsContributionEntity(savingsGoalId = 1L, type = "CORRECTION", amountMinor = 500L),
            SavingsContributionEntity(savingsGoalId = 1L, type = "CORRECTION", amountMinor = -1000L)
        )
        assertEquals(7000L, DomainCalculators.savingsBalanceMinor(entries))
    }

    @Test
    fun habitStreaksAndCompletionRate() {
        val today = 20000L
        val days = setOf(today, today - 1, today - 2, today - 5, today - 6, today - 7, today - 8)
        assertEquals(3, DomainCalculators.calculateHabitStreak(days, today))
        assertEquals(4, DomainCalculators.calculateLongestHabitStreak(days))

        val habit = HabitEntity(id = 1L, name = "Read", repeatDaysCsv = "1,2,3,4,5,6,7")
        val logs = (0..6).filter { it % 2 == 0 }.map { HabitLogEntity(habitId = 1L, epochDay = today - it) } // 4 of 7
        val rate = DomainCalculators.habitCompletionRate(listOf(habit), logs, 7, today)
        assertEquals(57, rate)
    }

    @Test
    fun countdownParts_clampsAtZeroNeverNegative() {
        val past = DateTimeUtils.calculateCountdownParts(1000L, 5000L)
        assertTrue(past.isCompleted)
        assertEquals(0L, past.days)
        assertEquals(0L, past.hours)
        assertEquals(0L, past.minutes)
        assertEquals(0L, past.seconds)

        val future = DateTimeUtils.calculateCountdownParts(100_000L, 10_000L)
        assertFalse(future.isCompleted)
        assertEquals(1L, future.minutes)
        assertEquals(30L, future.seconds)
    }

    @Test
    fun scheduledThemeWindow_handlesNormalAndOvernightWindows() {
        assertTrue(DateTimeUtils.isTimeInWindow(10, 0, 7, 0, 19, 0))
        assertFalse(DateTimeUtils.isTimeInWindow(22, 0, 7, 0, 19, 0))
        assertTrue(DateTimeUtils.isTimeInWindow(23, 30, 22, 0, 6, 0))
        assertFalse(DateTimeUtils.isTimeInWindow(12, 0, 22, 0, 6, 0))
    }

    @Test
    fun passcodeHashing_saltedPbkdf2VerifiesAndRejectsWrong() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("2468", salt)
        assertTrue(SecurityUtils.verifyPassword("2468", salt, hash))
        assertFalse(SecurityUtils.verifyPassword("1357", salt, hash))
    }

    @Test
    fun builtInThemePresets_allTenResolveCleanly() {
        assertEquals(10, BuiltInThemePreset.entries.size)
        assertFalse(BuiltInThemePreset.PASTEL_LAVENDER.isDark)
        BuiltInThemePreset.entries.forEach { preset ->
            val palette = buildSystemPalette(
                mode = AppearanceMode.CUSTOM,
                customTokens = preset.tokens
            )
            assertNotNull(palette.primary)
            assertEquals(preset.isDark, palette.isDark)
        }
    }

    @Test
    fun taskPredicates_andGoalMilestones() {
        val today = 20500L
        assertTrue(DomainCalculators.isTaskOverdue(TaskEntity(title = "Past", dueEpochDay = today - 1), today))
        assertTrue(DomainCalculators.isTaskToday(TaskEntity(title = "Now", dueEpochDay = today), today))
        assertTrue(DomainCalculators.isTaskUpcoming(TaskEntity(title = "Later", dueEpochDay = today + 2), today))

        val goal = PersonalGoalEntity(id = 1L, title = "Launch", progressType = "MILESTONES")
        val ms = listOf(
            GoalMilestoneEntity(goalId = 1L, title = "Plan", isCompleted = true),
            GoalMilestoneEntity(goalId = 1L, title = "Build", isCompleted = true),
            GoalMilestoneEntity(goalId = 1L, title = "Ship", isCompleted = false)
        )
        assertEquals(66, DomainCalculators.calculateGoalProgressPercent(goal, ms))
    }

    @Test
    fun sleepWindowDuration_handlesOvernightWrap() {
        assertEquals(480, DomainCalculators.calculateSleepWindowMinutes(22, 0, 6, 0))
        val rec = SleepRecordEntity(epochDay = 20500L, estimatedDurationMinutes = 480, goalMinutes = 480, status = "COMPLETED")
        assertEquals(1, DomainCalculators.computeSleepStreak(listOf(rec), 20500L))
        assertNotNull(SleepScheduleEntity())
    }
}
