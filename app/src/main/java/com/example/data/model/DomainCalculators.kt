package com.example.data.model

import com.example.util.DateTimeUtils
import kotlin.math.abs

/**
 * Pure, deterministic productivity calculators — zero RPG, XP, gold, or rank logic.
 */
object DomainCalculators {

    fun calculateHabitStreak(completedDays: Set<Long>, todayEpochDay: Long = DateTimeUtils.localEpochDay()): Int {
        if (completedDays.isEmpty()) return 0
        var cursor = if (completedDays.contains(todayEpochDay)) todayEpochDay else todayEpochDay - 1L
        var streak = 0
        while (completedDays.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    fun calculateLongestHabitStreak(completedDays: Set<Long>): Int {
        if (completedDays.isEmpty()) return 0
        val sorted = completedDays.sorted()
        var best = 1
        var current = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1L) {
                current++
                if (current > best) best = current
            } else if (sorted[i] > sorted[i - 1] + 1L) {
                current = 1
            }
        }
        return best
    }

    fun habitCompletionRate(
        habits: List<HabitEntity>,
        logs: List<HabitLogEntity>,
        daysWindow: Int = 7,
        todayEpochDay: Long = DateTimeUtils.localEpochDay()
    ): Int {
        val active = habits.filter { !it.isPaused }
        if (active.isEmpty() || daysWindow <= 0) return 0
        val logPairs = logs.map { it.habitId to it.epochDay }.toSet()
        var scheduledSlots = 0
        var doneSlots = 0
        for (offset in 0 until daysWindow) {
            val day = todayEpochDay - offset
            val dow = DateTimeUtils.dayOfWeekForEpochDay(day)
            active.forEach { habit ->
                if (DateTimeUtils.isScheduledOnDay(habit.repeatDaysCsv, dow)) {
                    scheduledSlots++
                    if (logPairs.contains(habit.id to day)) doneSlots++
                }
            }
        }
        if (scheduledSlots == 0) return 0
        return ((doneSlots.toFloat() / scheduledSlots.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun savingsBalanceMinor(entries: List<SavingsContributionEntity>): Long {
        var total = 0L
        entries.forEach { e ->
            total = when (e.type) {
                "CONTRIBUTION" -> total + e.amountMinor.coerceAtLeast(0L)
                "WITHDRAWAL" -> total - e.amountMinor.coerceAtLeast(0L)
                "CORRECTION" -> total + e.amountMinor // signed adjustment
                else -> total
            }
        }
        return total.coerceAtLeast(0L)
    }

    fun savingsProgressFraction(currentMinor: Long, targetMinor: Long): Float {
        if (targetMinor <= 0L) return 0f
        return (currentMinor.toFloat() / targetMinor.toFloat()).coerceIn(0f, 1f)
    }

    data class WalletBalanceSummary(
        val walletId: Long,
        val currentBalanceMinor: Long,
        val totalIncomeMinor: Long,
        val totalExpensesMinor: Long,
        val totalTransferInMinor: Long,
        val totalTransferOutMinor: Long
    )

    /**
     * Exact formula per wallet:
     * Current Balance = Starting Balance + Income − Expenses + TransfersIn − TransfersOut
     * Transfers are strictly excluded from Income and Expense totals.
     */
    fun calculateWalletSummary(
        wallet: WalletEntity,
        transactions: List<WalletTransactionEntity>
    ): WalletBalanceSummary {
        var income = 0L
        var expense = 0L
        var transferIn = 0L
        var transferOut = 0L
        transactions.filter { it.walletId == wallet.id }.forEach { tx ->
            val amt = tx.amountMinor.coerceAtLeast(0L)
            when (tx.type) {
                "INCOME" -> income += amt
                "EXPENSE" -> expense += amt
                "TRANSFER_IN" -> transferIn += amt
                "TRANSFER_OUT" -> transferOut += amt
            }
        }
        val current = wallet.startingBalanceMinor + income - expense + transferIn - transferOut
        return WalletBalanceSummary(
            walletId = wallet.id,
            currentBalanceMinor = current,
            totalIncomeMinor = income,
            totalExpensesMinor = expense,
            totalTransferInMinor = transferIn,
            totalTransferOutMinor = transferOut
        )
    }

    fun calculateSleepWindowMinutes(bedHour: Int, bedMinute: Int, wakeHour: Int, wakeMinute: Int): Int {
        val bed = bedHour.coerceIn(0, 23) * 60 + bedMinute.coerceIn(0, 59)
        val wake = wakeHour.coerceIn(0, 23) * 60 + wakeMinute.coerceIn(0, 59)
        val diff = wake - bed
        return when {
            diff > 0 -> diff
            diff < 0 -> diff + 1440
            else -> 1440
        }
    }

    fun calculateSleepDurationMinutes(startMs: Long, endMs: Long): Int {
        if (startMs <= 0L || endMs <= startMs) return 0
        return ((endMs - startMs) / 60_000L).toInt().coerceIn(0, 960)
    }

    fun formatDurationMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h == 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    fun calculateGoalProgressPercent(goal: PersonalGoalEntity, milestones: List<GoalMilestoneEntity>): Int {
        if (goal.isCompleted) return 100
        return when (goal.progressType) {
            "MILESTONES" -> {
                if (milestones.isEmpty()) 0
                else ((milestones.count { it.isCompleted }.toFloat() / milestones.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
            }
            else -> {
                if (goal.targetValue <= 0f) 0
                else ((goal.currentValue / goal.targetValue) * 100f).toInt().coerceIn(0, 100)
            }
        }
    }

    fun computeWeeklySleepConsistencyPct(
        records: List<SleepRecordEntity>,
        schedule: SleepScheduleEntity?,
        todayEpochDay: Long = DateTimeUtils.localEpochDay()
    ): Pair<Int, Int> {
        if (schedule == null) return 0 to 0
        val week = records.filter {
            it.status == "COMPLETED" && it.estimatedDurationMinutes > 0 && it.epochDay in (todayEpochDay - 6)..todayEpochDay
        }
        if (week.isEmpty()) return 0 to 0
        val bedHits = week.count {
            val start = if (it.estimatedSleepStartAt > 0L) it.estimatedSleepStartAt else it.sleepModeActivatedAt
            DateTimeUtils.isWithinScheduleWindow(start, schedule.bedtimeHour, schedule.bedtimeMinute, 45)
        }
        val wakeHits = week.count {
            DateTimeUtils.isWithinScheduleWindow(it.wakeUpAt, schedule.wakeHour, schedule.wakeMinute, 45)
        }
        val bedPct = ((bedHits.toFloat() / week.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val wakePct = ((wakeHits.toFloat() / week.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
        return bedPct to wakePct
    }

    fun computeSleepStreak(records: List<SleepRecordEntity>, todayEpochDay: Long = DateTimeUtils.localEpochDay()): Int {
        val goalDays = records
            .filter { it.status == "COMPLETED" && it.estimatedDurationMinutes >= it.goalMinutes.coerceAtLeast(360) }
            .map { it.epochDay }
            .toSet()
        return calculateHabitStreak(goalDays, todayEpochDay)
    }

    fun isTaskOverdue(task: TaskEntity, todayEpochDay: Long = DateTimeUtils.localEpochDay()): Boolean =
        !task.isCompleted && !task.isArchived && task.dueEpochDay > 0L && task.dueEpochDay < todayEpochDay

    fun isTaskToday(task: TaskEntity, todayEpochDay: Long = DateTimeUtils.localEpochDay()): Boolean =
        !task.isCompleted && !task.isArchived && (task.dueEpochDay == todayEpochDay || task.dueEpochDay == 0L)

    fun isTaskUpcoming(task: TaskEntity, todayEpochDay: Long = DateTimeUtils.localEpochDay()): Boolean =
        !task.isCompleted && !task.isArchived && task.dueEpochDay > todayEpochDay

    fun clampMillisDiffPositive(a: Long, b: Long): Long = abs(a - b)
}
