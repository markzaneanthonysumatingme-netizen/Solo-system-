package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.CountdownEntity
import com.example.data.model.CustomThemeEntity
import com.example.data.model.DomainCalculators
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PersonalGoalEntity
import com.example.data.model.PlannerEventEntity
import com.example.data.model.SavingsContributionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SleepRecordEntity
import com.example.data.model.SleepScheduleEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.WalletCategoryEntity
import com.example.data.model.WalletEntity
import com.example.data.model.WalletTransactionEntity
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Unified clean repository for THE SYSTEM 4.0 — strictly zero RPG mechanics.
 */
class System4Repository(val db: SoloSystemDatabase) {

    val profileFlow: Flow<UserProfileEntity?> = db.userProfileDao().observeProfile()
    val customThemesFlow: Flow<List<CustomThemeEntity>> = db.customThemeDao().observeAll()
    val habitsFlow: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val habitLogsFlow: Flow<List<HabitLogEntity>> = db.habitLogDao().observeAll()
    val tasksFlow: Flow<List<TaskEntity>> = db.taskDao().observeAll()
    val plannerEventsFlow: Flow<List<PlannerEventEntity>> = db.plannerEventDao().observeAll()
    val focusSessionsFlow: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeAll()
    val trainingRoutinesFlow: Flow<List<TrainingRoutineEntity>> = db.trainingRoutineDao().observeAll()
    val trainingLogsFlow: Flow<List<TrainingLogEntity>> = db.trainingLogDao().observeAll()
    val alarmsFlow: Flow<List<AlarmEntity>> = db.alarmDao().observeAll()
    val notificationsFlow: Flow<List<NotificationLogEntity>> = db.notificationLogDao().observeAll()
    val sleepSchedulesFlow: Flow<List<SleepScheduleEntity>> = db.sleepScheduleDao().observeAll()
    val sleepRecordsFlow: Flow<List<SleepRecordEntity>> = db.sleepRecordDao().observeAll()
    val activeSleepFlow: Flow<SleepRecordEntity?> = db.sleepRecordDao().observeActive()
    val countdownsFlow: Flow<List<CountdownEntity>> = db.countdownDao().observeAll()
    val personalGoalsFlow: Flow<List<PersonalGoalEntity>> = db.personalGoalDao().observeAll()
    val goalMilestonesFlow: Flow<List<GoalMilestoneEntity>> = db.goalMilestoneDao().observeAll()
    val savingsGoalsFlow: Flow<List<SavingsGoalEntity>> = db.savingsGoalDao().observeAll()
    val savingsContributionsFlow: Flow<List<SavingsContributionEntity>> = db.savingsContributionDao().observeAll()
    val walletsFlow: Flow<List<WalletEntity>> = db.walletDao().observeAll()
    val walletTransactionsFlow: Flow<List<WalletTransactionEntity>> = db.walletTransactionDao().observeAll()
    val walletCategoriesFlow: Flow<List<WalletCategoryEntity>> = db.walletCategoryDao().observeAll()
    val exchangeRatesFlow: Flow<List<ExchangeRateEntryEntity>> = db.exchangeRateDao().observeAll()

    suspend fun ensureInitialized(): UserProfileEntity {
        val existing = db.userProfileDao().getProfileOnce()
        val profile = existing ?: UserProfileEntity().also { db.userProfileDao().upsert(it) }

        if (db.walletCategoryDao().getAllOnce().isEmpty()) {
            val defaults = listOf(
                WalletCategoryEntity(name = "Allowance", type = "INCOME", isDefault = true),
                WalletCategoryEntity(name = "Gifts", type = "INCOME", isDefault = true),
                WalletCategoryEntity(name = "Money received", type = "INCOME", isDefault = true),
                WalletCategoryEntity(name = "Salary", type = "INCOME", isDefault = true),
                WalletCategoryEntity(name = "Other", type = "INCOME", isDefault = true),
                WalletCategoryEntity(name = "Food", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "Transportation", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "School", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "Shopping", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "Personal", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "Bills", type = "EXPENSE", isDefault = true),
                WalletCategoryEntity(name = "Other", type = "EXPENSE", isDefault = true)
            )
            defaults.forEach { db.walletCategoryDao().insert(it) }
        }

        if (db.walletsFlowOnceEmpty()) {
            db.walletDao().insert(
                WalletEntity(
                    name = "Cash",
                    currencyCode = profile.preferredCurrencyCode.ifBlank { "PHP" },
                    startingBalanceMinor = 0L,
                    description = "Default cash wallet"
                )
            )
        }

        if (db.countdownDao().getAllOnce().isEmpty()) {
            db.countdownDao().insert(
                CountdownEntity(
                    title = "2027 Start Date",
                    description = "Personal development start — January 1, 2027 (PHT)",
                    category = "Important Dates",
                    targetEpochMs = DateTimeUtils.JAN_1_2027_PHT_MS,
                    hasTargetTime = true,
                    iconKey = "event",
                    isPinned = true
                )
            )
        }

        if (db.sleepScheduleDao().getAllOnce().isEmpty()) {
            db.sleepScheduleDao().insert(SleepScheduleEntity())
        }

        return profile
    }

    private suspend fun SoloSystemDatabase.walletsFlowOnceEmpty(): Boolean = walletDao().getAllOnce().isEmpty()

    suspend fun getProfileOnce(): UserProfileEntity? = db.userProfileDao().getProfileOnce()

    suspend fun updateProfile(transform: (UserProfileEntity) -> UserProfileEntity): UserProfileEntity {
        val current = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
        val updated = transform(current)
        db.userProfileDao().upsert(updated)
        return updated
    }

    // ---- Custom Themes ----

    suspend fun saveCustomTheme(theme: CustomThemeEntity): Long {
        return if (theme.id == 0L) db.customThemeDao().insert(theme.copy(updatedAt = System.currentTimeMillis()))
        else {
            val updated = theme.copy(updatedAt = System.currentTimeMillis())
            db.customThemeDao().update(updated)
            updated.id
        }
    }

    suspend fun deleteCustomTheme(theme: CustomThemeEntity) {
        db.customThemeDao().delete(theme)
        updateProfile { p ->
            if (p.activeCustomThemeId == theme.id) p.copy(activeCustomThemeId = 0L, appearanceMode = "DARK")
            else p
        }
    }

    // ---- Habits ----

    suspend fun saveHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) db.habitDao().insert(habit)
        else {
            db.habitDao().update(habit)
            habit.id
        }
    }

    suspend fun toggleHabitCompletion(habit: HabitEntity, epochDay: Long = DateTimeUtils.localEpochDay()): Boolean {
        val count = db.habitLogDao().countForDay(habit.id, epochDay)
        val completedNow = if (count > 0) {
            db.habitLogDao().deleteForDay(habit.id, epochDay)
            false
        } else {
            db.habitLogDao().insert(HabitLogEntity(habitId = habit.id, epochDay = epochDay))
            true
        }
        recalculateHabitStats(habit.id, epochDay)
        return completedNow
    }

    suspend fun incrementHabitProgress(habit: HabitEntity, delta: Int, epochDay: Long = DateTimeUtils.localEpochDay()): Boolean {
        val base = if (habit.lastProgressEpochDay == epochDay) habit.todayProgress else 0
        val next = (base + delta).coerceIn(0, maxOf(habit.targetValue, 1))
        db.habitDao().update(habit.copy(todayProgress = next, lastProgressEpochDay = epochDay))
        val doneToday = db.habitLogDao().countForDay(habit.id, epochDay) > 0
        if (next >= habit.targetValue && !doneToday) {
            db.habitLogDao().insert(HabitLogEntity(habitId = habit.id, epochDay = epochDay))
            recalculateHabitStats(habit.id, epochDay)
            return true
        } else if (next < habit.targetValue && doneToday) {
            db.habitLogDao().deleteForDay(habit.id, epochDay)
            recalculateHabitStats(habit.id, epochDay)
        }
        return false
    }

    private suspend fun recalculateHabitStats(habitId: Long, todayEpochDay: Long) {
        val habit = db.habitDao().getById(habitId) ?: return
        val days = db.habitLogDao().getAllOnce()
            .filter { it.habitId == habitId }
            .map { it.epochDay }
            .toSet()
        val streak = DomainCalculators.calculateHabitStreak(days, todayEpochDay)
        val longest = maxOf(habit.longestStreak, DomainCalculators.calculateLongestHabitStreak(days))
        val lastDay = days.maxOrNull() ?: 0L
        db.habitDao().update(
            habit.copy(
                currentStreak = streak,
                longestStreak = longest,
                totalCompletions = days.size,
                lastCompletedEpochDay = lastDay,
                todayProgress = if (days.contains(todayEpochDay)) habit.targetValue else 0,
                lastProgressEpochDay = todayEpochDay
            )
        )
        // Update overall profile streak from any active habit day
        val allHabitDays = db.habitLogDao().getAllOnce().map { it.epochDay }.toSet()
        val overallStreak = DomainCalculators.calculateHabitStreak(allHabitDays, todayEpochDay)
        updateProfile { p ->
            p.copy(
                streakDays = overallStreak,
                bestStreakDays = maxOf(p.bestStreakDays, overallStreak),
                lastActiveEpochDay = maxOf(p.lastActiveEpochDay, lastDay)
            )
        }
    }

    suspend fun deleteHabit(habit: HabitEntity) {
        db.habitLogDao().deleteByHabit(habit.id)
        db.alarmDao().deleteBySource("HABIT", habit.id)
        db.habitDao().delete(habit)
    }

    // ---- Tasks ----

    suspend fun saveTask(task: TaskEntity): Long {
        return if (task.id == 0L) db.taskDao().insert(task)
        else {
            db.taskDao().update(task)
            task.id
        }
    }

    suspend fun toggleTaskComplete(task: TaskEntity) {
        val nextDone = !task.isCompleted
        db.taskDao().update(
            task.copy(
                isCompleted = nextDone,
                completedAt = if (nextDone) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun deleteTask(task: TaskEntity) {
        db.alarmDao().deleteBySource("TASK", task.id)
        db.taskDao().delete(task)
    }

    // ---- Planner & Calendar Events ----

    suspend fun savePlannerEvent(event: PlannerEventEntity): Long {
        return if (event.id == 0L) db.plannerEventDao().insert(event)
        else {
            db.plannerEventDao().update(event)
            event.id
        }
    }

    suspend fun deletePlannerEvent(event: PlannerEventEntity) {
        db.alarmDao().deleteBySource("EVENT", event.id)
        db.plannerEventDao().delete(event)
    }

    // ---- Focus & Training ----

    suspend fun logFocusSession(label: String, modeName: String, plannedMinutes: Int, completedMinutes: Int, startedAt: Long) {
        val now = System.currentTimeMillis()
        val safeMins = completedMinutes.coerceAtLeast(1)
        db.focusSessionDao().insert(
            FocusSessionEntity(
                label = label.ifBlank { "Focus Session" },
                modeName = modeName,
                plannedMinutes = plannedMinutes,
                completedMinutes = safeMins,
                startedAt = startedAt,
                completedAt = now,
                epochDay = DateTimeUtils.localEpochDay(now),
                isCompleted = true
            )
        )
        updateProfile { p -> p.copy(totalFocusMinutes = p.totalFocusMinutes + safeMins) }
    }

    suspend fun saveTrainingRoutine(routine: TrainingRoutineEntity): Long {
        return if (routine.id == 0L) db.trainingRoutineDao().insert(routine)
        else {
            db.trainingRoutineDao().update(routine)
            routine.id
        }
    }

    suspend fun deleteTrainingRoutine(routine: TrainingRoutineEntity) {
        db.alarmDao().deleteBySource("TRAINING", routine.id)
        db.trainingRoutineDao().delete(routine)
    }

    suspend fun logTrainingSession(routine: TrainingRoutineEntity, minutes: Int, sets: Int, volume: Float, summary: String) {
        val now = System.currentTimeMillis()
        db.trainingLogDao().insert(
            TrainingLogEntity(
                routineId = routine.id,
                routineName = routine.name,
                category = routine.category,
                durationMinutes = minutes.coerceAtLeast(1),
                totalSetsCompleted = sets,
                totalVolume = volume,
                summaryText = summary,
                completedAt = now,
                epochDay = DateTimeUtils.localEpochDay(now)
            )
        )
    }

    // ---- Alarms & Notification Log ----

    suspend fun saveAlarm(alarm: AlarmEntity): Long {
        return if (alarm.id == 0L) db.alarmDao().insert(alarm)
        else {
            db.alarmDao().update(alarm)
            alarm.id
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) = db.alarmDao().delete(alarm)

    suspend fun getAlarmBySource(sourceType: String, sourceId: Long): AlarmEntity? =
        db.alarmDao().getBySource(sourceType, sourceId)

    suspend fun logNotification(title: String, message: String, type: String = "INFO") {
        db.notificationLogDao().insert(NotificationLogEntity(title = title, message = message, type = type))
    }

    suspend fun markAllNotificationsRead() = db.notificationLogDao().markAllRead()
    suspend fun clearNotifications() = db.notificationLogDao().clearAll()

    // ---- Sleep ----

    suspend fun saveSleepSchedule(schedule: SleepScheduleEntity): Long {
        return if (schedule.id == 0L) db.sleepScheduleDao().insert(schedule)
        else {
            db.sleepScheduleDao().update(schedule)
            schedule.id
        }
    }

    suspend fun deleteSleepSchedule(schedule: SleepScheduleEntity) = db.sleepScheduleDao().delete(schedule)

    suspend fun startSleepMode(schedule: SleepScheduleEntity?): SleepRecordEntity {
        val existing = db.sleepRecordDao().getActiveOnce()
        if (existing != null) return existing
        val now = System.currentTimeMillis()
        val record = SleepRecordEntity(
            epochDay = DateTimeUtils.localEpochDay(now),
            scheduleId = schedule?.id ?: 0L,
            sleepModeActivatedAt = now,
            estimatedSleepStartAt = now,
            wakeUpAt = 0L,
            estimatedDurationMinutes = 0,
            goalMinutes = schedule?.sleepGoalMinutes ?: 480,
            isManualEdit = false,
            status = "ACTIVE"
        )
        val id = db.sleepRecordDao().insert(record)
        return record.copy(id = id)
    }

    suspend fun completeSleepMode(): SleepRecordEntity? {
        val active = db.sleepRecordDao().getActiveOnce() ?: return null
        val now = System.currentTimeMillis()
        val start = if (active.estimatedSleepStartAt > 0L) active.estimatedSleepStartAt else active.sleepModeActivatedAt
        val mins = DomainCalculators.calculateSleepDurationMinutes(start, now)
        val updated = active.copy(
            wakeUpAt = now,
            epochDay = DateTimeUtils.localEpochDay(now),
            estimatedDurationMinutes = mins,
            status = "COMPLETED"
        )
        db.sleepRecordDao().update(updated)
        return updated
    }

    suspend fun cancelSleepMode() {
        val active = db.sleepRecordDao().getActiveOnce() ?: return
        db.sleepRecordDao().delete(active)
    }

    suspend fun saveManualSleepRecord(
        epochDay: Long,
        startMs: Long,
        endMs: Long,
        goalMinutes: Int,
        notes: String,
        editId: Long = 0L
    ) {
        val duration = DomainCalculators.calculateSleepDurationMinutes(startMs, endMs)
        val record = SleepRecordEntity(
            id = editId,
            epochDay = epochDay,
            sleepModeActivatedAt = startMs,
            estimatedSleepStartAt = startMs,
            wakeUpAt = endMs,
            estimatedDurationMinutes = duration,
            goalMinutes = goalMinutes.coerceIn(240, 720),
            isManualEdit = true,
            notes = notes.trim(),
            status = "COMPLETED"
        )
        if (editId == 0L) db.sleepRecordDao().insert(record)
        else db.sleepRecordDao().update(record)
    }

    suspend fun deleteSleepRecord(record: SleepRecordEntity) = db.sleepRecordDao().delete(record)

    // ---- Countdowns ----

    suspend fun saveCountdown(item: CountdownEntity): Long {
        return db.withTransaction {
            val savedId = if (item.id == 0L) db.countdownDao().insert(item)
            else {
                db.countdownDao().update(item)
                item.id
            }
            if (item.isPinned) {
                db.countdownDao().pinExclusive(savedId)
            }
            savedId
        }
    }

    suspend fun pinCountdown(id: Long, pin: Boolean) {
        if (pin) db.countdownDao().pinExclusive(id) else db.countdownDao().unpin(id)
    }

    suspend fun deleteCountdown(item: CountdownEntity) = db.countdownDao().delete(item)

    // ---- Personal Goals & Milestones ----

    suspend fun savePersonalGoal(goal: PersonalGoalEntity): Long {
        return if (goal.id == 0L) db.personalGoalDao().insert(goal)
        else {
            db.personalGoalDao().update(goal)
            goal.id
        }
    }

    suspend fun deletePersonalGoal(goal: PersonalGoalEntity) {
        db.goalMilestoneDao().deleteForGoal(goal.id)
        db.personalGoalDao().delete(goal)
    }

    suspend fun saveMilestone(milestone: GoalMilestoneEntity) {
        if (milestone.id == 0L) db.goalMilestoneDao().insert(milestone)
        else db.goalMilestoneDao().update(milestone)
    }

    suspend fun deleteMilestone(milestone: GoalMilestoneEntity) = db.goalMilestoneDao().delete(milestone)

    // ---- Savings Goals & Ledger ----

    suspend fun saveSavingsGoal(goal: SavingsGoalEntity): Long {
        return if (goal.id == 0L) db.savingsGoalDao().insert(goal)
        else {
            db.savingsGoalDao().update(goal)
            goal.id
        }
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        db.savingsContributionDao().deleteForGoal(goal.id)
        db.savingsGoalDao().delete(goal)
    }

    /**
     * Records a savings contribution, withdrawal, or correction and recalculates balance authoritatively.
     * Only touches a wallet if the user explicitly passes `linkedWalletId > 0`.
     */
    suspend fun recordSavingsEntry(
        goalId: Long,
        type: String,
        amountMinor: Long,
        dateEpochMs: Long,
        description: String,
        requestToken: String = UUID.randomUUID().toString(),
        explicitWalletId: Long = 0L
    ): Boolean {
        if (type != "CORRECTION" && amountMinor <= 0L) return false
        if (type == "CORRECTION" && amountMinor == 0L) return false

        return db.withTransaction {
            if (requestToken.isNotBlank() && db.savingsContributionDao().countByToken(requestToken) > 0) {
                return@withTransaction false
            }
            val goal = db.savingsGoalDao().getById(goalId) ?: return@withTransaction false
            var walletTxId = 0L
            if (explicitWalletId > 0L && (type == "CONTRIBUTION" || type == "WITHDRAWAL")) {
                val wallet = db.walletDao().getById(explicitWalletId)
                if (wallet != null && wallet.currencyCode.equals(goal.currencyCode, ignoreCase = true)) {
                    walletTxId = db.walletTransactionDao().insert(
                        WalletTransactionEntity(
                            walletId = wallet.id,
                            type = if (type == "CONTRIBUTION") "EXPENSE" else "INCOME",
                            amountMinor = amountMinor,
                            category = "Savings",
                            dateEpochMs = dateEpochMs,
                            description = "${if (type == "CONTRIBUTION") "Saved to" else "Withdrew from"} ${goal.name}${if (description.isNotBlank()) " · $description" else ""}",
                            requestToken = "sav_${requestToken}"
                        )
                    )
                }
            }
            db.savingsContributionDao().insert(
                SavingsContributionEntity(
                    savingsGoalId = goalId,
                    type = type,
                    amountMinor = amountMinor,
                    dateEpochMs = dateEpochMs,
                    description = description.trim(),
                    linkedWalletId = if (walletTxId > 0L) explicitWalletId else 0L,
                    linkedWalletTxId = walletTxId,
                    requestToken = requestToken
                )
            )
            recalculateSavingsGoal(goalId)
            true
        }
    }

    suspend fun updateSavingsEntry(entry: SavingsContributionEntity) {
        db.withTransaction {
            db.savingsContributionDao().update(entry)
            recalculateSavingsGoal(entry.savingsGoalId)
        }
    }

    suspend fun deleteSavingsEntry(entry: SavingsContributionEntity) {
        db.withTransaction {
            db.savingsContributionDao().delete(entry)
            recalculateSavingsGoal(entry.savingsGoalId)
        }
    }

    private suspend fun recalculateSavingsGoal(goalId: Long) {
        val goal = db.savingsGoalDao().getById(goalId) ?: return
        val entries = db.savingsContributionDao().getForGoalOnce(goalId)
        val total = DomainCalculators.savingsBalanceMinor(entries)
        val reached = goal.targetAmountMinor > 0L && total >= goal.targetAmountMinor
        db.savingsGoalDao().update(
            goal.copy(
                currentAmountMinor = total,
                isCompleted = reached,
                completedAt = if (reached) (goal.completedAt ?: System.currentTimeMillis()) else null
            )
        )
    }

    // ---- Wallets & Atomic Transfers ----

    suspend fun saveWallet(wallet: WalletEntity): Long {
        return if (wallet.id == 0L) db.walletDao().insert(wallet)
        else {
            db.walletDao().update(wallet)
            wallet.id
        }
    }

    suspend fun deleteWallet(wallet: WalletEntity) {
        db.withTransaction {
            db.walletTransactionDao().deleteForWallet(wallet.id)
            db.walletDao().delete(wallet)
        }
    }

    suspend fun addWalletCategory(name: String, type: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val existing = db.walletCategoryDao().getAllOnce()
        if (existing.none { it.name.equals(clean, ignoreCase = true) && it.type == type }) {
            db.walletCategoryDao().insert(WalletCategoryEntity(name = clean, type = type, isDefault = false))
        }
    }

    suspend fun recordWalletTransaction(tx: WalletTransactionEntity): Boolean {
        if (tx.amountMinor <= 0L) return false
        return db.withTransaction {
            if (tx.requestToken.isNotBlank() && db.walletTransactionDao().countByToken(tx.requestToken) > 0) {
                return@withTransaction false
            }
            if (tx.id == 0L) db.walletTransactionDao().insert(tx.copy(updatedAt = System.currentTimeMillis()))
            else db.walletTransactionDao().update(tx.copy(updatedAt = System.currentTimeMillis()))
            true
        }
    }

    suspend fun deleteWalletTransaction(tx: WalletTransactionEntity) {
        db.withTransaction {
            if (tx.transferGroupId.isNotBlank()) {
                db.walletTransactionDao().deleteByTransferGroup(tx.transferGroupId)
            } else {
                db.walletTransactionDao().delete(tx)
            }
        }
    }

    /**
     * Records an atomic transfer between two own wallets.
     * Recorded strictly as TRANSFER_OUT / TRANSFER_IN (never as Income/Expense).
     */
    suspend fun recordWalletTransfer(
        fromWalletId: Long,
        toWalletId: Long,
        sourceAmountMinor: Long,
        destinationAmountMinor: Long,
        dateEpochMs: Long,
        description: String,
        exchangeRateText: String = "",
        requestToken: String = UUID.randomUUID().toString()
    ): Boolean {
        if (fromWalletId == toWalletId || sourceAmountMinor <= 0L || destinationAmountMinor <= 0L) return false
        return db.withTransaction {
            if (db.walletTransactionDao().countByToken("out_$requestToken") > 0) return@withTransaction false
            val src = db.walletDao().getById(fromWalletId) ?: return@withTransaction false
            val dst = db.walletDao().getById(toWalletId) ?: return@withTransaction false
            val groupId = UUID.randomUUID().toString()
            val note = description.trim().ifEmpty { "Transfer" }

            db.walletTransactionDao().insert(
                WalletTransactionEntity(
                    walletId = src.id,
                    type = "TRANSFER_OUT",
                    amountMinor = sourceAmountMinor,
                    category = "Transfer",
                    dateEpochMs = dateEpochMs,
                    description = "$note → ${dst.name}",
                    transferGroupId = groupId,
                    counterpartyWalletId = dst.id,
                    exchangeRateText = exchangeRateText,
                    requestToken = "out_$requestToken"
                )
            )
            db.walletTransactionDao().insert(
                WalletTransactionEntity(
                    walletId = dst.id,
                    type = "TRANSFER_IN",
                    amountMinor = destinationAmountMinor,
                    category = "Transfer",
                    dateEpochMs = dateEpochMs,
                    description = "$note ← ${src.name}",
                    transferGroupId = groupId,
                    counterpartyWalletId = src.id,
                    exchangeRateText = exchangeRateText,
                    requestToken = "in_$requestToken"
                )
            )
            if (exchangeRateText.isNotBlank() && !src.currencyCode.equals(dst.currencyCode, ignoreCase = true)) {
                saveExchangeRate(src.currencyCode, dst.currencyCode, exchangeRateText, isManual = true)
            }
            true
        }
    }

    suspend fun saveExchangeRate(fromCode: String, toCode: String, rateText: String, isManual: Boolean = true) {
        val f = fromCode.uppercase()
        val t = toCode.uppercase()
        db.exchangeRateDao().upsert(
            ExchangeRateEntryEntity(
                pairKey = "${f}_$t",
                fromCode = f,
                toCode = t,
                rateText = rateText.trim(),
                isManual = isManual,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetAllPersonalData() {
        db.withTransaction {
            db.habitLogDao().deleteAll()
            db.habitDao().deleteAll()
            db.taskDao().deleteAll()
            db.plannerEventDao().deleteAll()
            db.focusSessionDao().deleteAll()
            db.trainingLogDao().deleteAll()
            db.trainingRoutineDao().deleteAll()
            db.alarmDao().deleteAll()
            db.notificationLogDao().clearAll()
            db.sleepRecordDao().deleteAll()
            db.sleepScheduleDao().deleteAll()
            db.countdownDao().deleteAll()
            db.goalMilestoneDao().deleteAll()
            db.personalGoalDao().deleteAll()
            db.savingsContributionDao().deleteAll()
            db.savingsGoalDao().deleteAll()
            db.walletTransactionDao().deleteAll()
            db.walletCategoryDao().deleteAll()
            db.walletDao().deleteAll()
            db.customThemeDao().deleteAll()
            db.exchangeRateDao().deleteAll()
            db.userProfileDao().upsert(
                UserProfileEntity(
                    notifDailyEnabled = false,
                    notifFocusEnabled = false,
                    notifDeadlineEnabled = false,
                    notifResetEnabled = false,
                    notifStreakEnabled = false
                )
            )
            ensureInitialized()
        }
    }

    /**
     * Clears all local account-bound Room tables (including profile & wallet categories)
     * and re-seeds clean defaults when switching between different Google accounts on the same phone.
     * Never deletes cloud data in Firestore.
     */
    suspend fun resetForAccountSwitch() {
        db.withTransaction {
            db.habitLogDao().deleteAll()
            db.habitDao().deleteAll()
            db.taskDao().deleteAll()
            db.plannerEventDao().deleteAll()
            db.focusSessionDao().deleteAll()
            db.trainingLogDao().deleteAll()
            db.trainingRoutineDao().deleteAll()
            db.alarmDao().deleteAll()
            db.notificationLogDao().clearAll()
            db.sleepRecordDao().deleteAll()
            db.sleepScheduleDao().deleteAll()
            db.countdownDao().deleteAll()
            db.goalMilestoneDao().deleteAll()
            db.personalGoalDao().deleteAll()
            db.savingsContributionDao().deleteAll()
            db.savingsGoalDao().deleteAll()
            db.walletTransactionDao().deleteAll()
            db.walletCategoryDao().deleteAll()
            db.walletDao().deleteAll()
            db.customThemeDao().deleteAll()
            db.exchangeRateDao().deleteAll()
            db.userProfileDao().upsert(UserProfileEntity())
            ensureInitialized()
        }
    }
}
