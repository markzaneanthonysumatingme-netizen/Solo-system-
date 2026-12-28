package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AlarmEntity
import com.example.data.model.CountdownEntity
import com.example.data.model.CustomThemeEntity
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
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface CustomThemeDao {
    @Query("SELECT * FROM custom_themes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<CustomThemeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(theme: CustomThemeEntity): Long

    @Update
    suspend fun update(theme: CustomThemeEntity)

    @Delete
    suspend fun delete(theme: CustomThemeEntity)

    @Query("DELETE FROM custom_themes")
    suspend fun deleteAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY isPaused ASC, createdAt DESC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllOnce(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getById(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Delete
    suspend fun delete(habit: HabitEntity)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

@Dao
interface HabitLogDao {
    @Query("SELECT * FROM habit_logs ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY completedAt DESC")
    suspend fun getAllOnce(): List<HabitLogEntity>

    @Query("SELECT COUNT(*) FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun countForDay(habitId: Long, epochDay: Long): Int

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteForDay(habitId: Long, epochDay: Long)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteByHabit(habitId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: HabitLogEntity)

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isArchived ASC, isCompleted ASC, dueEpochDay ASC, createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface PlannerEventDao {
    @Query("SELECT * FROM planner_events ORDER BY epochDay ASC, isAllDay DESC, startHour ASC, startMinute ASC")
    fun observeAll(): Flow<List<PlannerEventEntity>>

    @Query("SELECT * FROM planner_events")
    suspend fun getAllOnce(): List<PlannerEventEntity>

    @Query("SELECT * FROM planner_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlannerEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PlannerEventEntity): Long

    @Update
    suspend fun update(event: PlannerEventEntity)

    @Delete
    suspend fun delete(event: PlannerEventEntity)

    @Query("DELETE FROM planner_events")
    suspend fun deleteAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface TrainingRoutineDao {
    @Query("SELECT * FROM training_routines ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TrainingRoutineEntity>>

    @Query("SELECT * FROM training_routines")
    suspend fun getAllOnce(): List<TrainingRoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(routine: TrainingRoutineEntity): Long

    @Update
    suspend fun update(routine: TrainingRoutineEntity)

    @Delete
    suspend fun delete(routine: TrainingRoutineEntity)

    @Query("DELETE FROM training_routines")
    suspend fun deleteAll()
}

@Dao
interface TrainingLogDao {
    @Query("SELECT * FROM training_logs ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<TrainingLogEntity>>

    @Query("SELECT * FROM training_logs")
    suspend fun getAllOnce(): List<TrainingLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: TrainingLogEntity)

    @Query("DELETE FROM training_logs")
    suspend fun deleteAll()
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAllOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id")
    suspend fun getById(id: Long): AlarmEntity?

    @Query("SELECT * FROM alarms WHERE sourceType = :sourceType AND sourceId = :sourceId LIMIT 1")
    suspend fun getBySource(sourceType: String, sourceId: Long): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Delete
    suspend fun delete(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE sourceType = :sourceType AND sourceId = :sourceId")
    suspend fun deleteBySource(sourceType: String, sourceId: Long)

    @Query("DELETE FROM alarms")
    suspend fun deleteAll()
}

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notification_logs ORDER BY timestamp DESC LIMIT 120")
    fun observeAll(): Flow<List<NotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: NotificationLogEntity)

    @Query("UPDATE notification_logs SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_logs")
    suspend fun clearAll()
}

@Dao
interface SleepScheduleDao {
    @Query("SELECT * FROM sleep_schedules ORDER BY isEnabled DESC, createdAt ASC")
    fun observeAll(): Flow<List<SleepScheduleEntity>>

    @Query("SELECT * FROM sleep_schedules")
    suspend fun getAllOnce(): List<SleepScheduleEntity>

    @Query("SELECT * FROM sleep_schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SleepScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: SleepScheduleEntity): Long

    @Update
    suspend fun update(schedule: SleepScheduleEntity)

    @Delete
    suspend fun delete(schedule: SleepScheduleEntity)

    @Query("DELETE FROM sleep_schedules")
    suspend fun deleteAll()
}

@Dao
interface SleepRecordDao {
    @Query("SELECT * FROM sleep_records ORDER BY epochDay DESC, sleepModeActivatedAt DESC")
    fun observeAll(): Flow<List<SleepRecordEntity>>

    @Query("SELECT * FROM sleep_records WHERE status = 'ACTIVE' ORDER BY sleepModeActivatedAt DESC LIMIT 1")
    fun observeActive(): Flow<SleepRecordEntity?>

    @Query("SELECT * FROM sleep_records WHERE status = 'ACTIVE' ORDER BY sleepModeActivatedAt DESC LIMIT 1")
    suspend fun getActiveOnce(): SleepRecordEntity?

    @Query("SELECT * FROM sleep_records")
    suspend fun getAllOnce(): List<SleepRecordEntity>

    @Query("SELECT * FROM sleep_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SleepRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SleepRecordEntity): Long

    @Update
    suspend fun update(record: SleepRecordEntity)

    @Delete
    suspend fun delete(record: SleepRecordEntity)

    @Query("DELETE FROM sleep_records")
    suspend fun deleteAll()
}

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdowns ORDER BY isArchived ASC, isPinned DESC, targetEpochMs ASC")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns")
    suspend fun getAllOnce(): List<CountdownEntity>

    @Query("UPDATE countdowns SET isPinned = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun pinExclusive(id: Long)

    @Query("UPDATE countdowns SET isPinned = 0 WHERE id = :id")
    suspend fun unpin(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CountdownEntity): Long

    @Update
    suspend fun update(item: CountdownEntity)

    @Delete
    suspend fun delete(item: CountdownEntity)

    @Query("DELETE FROM countdowns")
    suspend fun deleteAll()
}

@Dao
interface PersonalGoalDao {
    @Query("SELECT * FROM personal_goals ORDER BY isArchived ASC, isCompleted ASC, createdAt DESC")
    fun observeAll(): Flow<List<PersonalGoalEntity>>

    @Query("SELECT * FROM personal_goals")
    suspend fun getAllOnce(): List<PersonalGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: PersonalGoalEntity): Long

    @Update
    suspend fun update(goal: PersonalGoalEntity)

    @Delete
    suspend fun delete(goal: PersonalGoalEntity)

    @Query("DELETE FROM personal_goals")
    suspend fun deleteAll()
}

@Dao
interface GoalMilestoneDao {
    @Query("SELECT * FROM goal_milestones ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<GoalMilestoneEntity>>

    @Query("SELECT * FROM goal_milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, id ASC")
    suspend fun getForGoalOnce(goalId: Long): List<GoalMilestoneEntity>

    @Query("SELECT * FROM goal_milestones")
    suspend fun getAllOnce(): List<GoalMilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(milestone: GoalMilestoneEntity): Long

    @Update
    suspend fun update(milestone: GoalMilestoneEntity)

    @Delete
    suspend fun delete(milestone: GoalMilestoneEntity)

    @Query("DELETE FROM goal_milestones WHERE goalId = :goalId")
    suspend fun deleteForGoal(goalId: Long)

    @Query("DELETE FROM goal_milestones")
    suspend fun deleteAll()
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isArchived ASC, isCompleted ASC, createdAt DESC")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAll()
}

@Dao
interface SavingsContributionDao {
    @Query("SELECT * FROM savings_contributions ORDER BY dateEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_contributions WHERE savingsGoalId = :goalId ORDER BY dateEpochMs DESC, id DESC")
    suspend fun getForGoalOnce(goalId: Long): List<SavingsContributionEntity>

    @Query("SELECT * FROM savings_contributions")
    suspend fun getAllOnce(): List<SavingsContributionEntity>

    @Query("SELECT COUNT(*) FROM savings_contributions WHERE requestToken = :token AND requestToken != ''")
    suspend fun countByToken(token: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SavingsContributionEntity): Long

    @Update
    suspend fun update(entry: SavingsContributionEntity)

    @Delete
    suspend fun delete(entry: SavingsContributionEntity)

    @Query("DELETE FROM savings_contributions WHERE savingsGoalId = :goalId")
    suspend fun deleteForGoal(goalId: Long)

    @Query("DELETE FROM savings_contributions")
    suspend fun deleteAll()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isArchived ASC, createdAt ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets")
    suspend fun getAllOnce(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Delete
    suspend fun delete(wallet: WalletEntity)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface WalletTransactionDao {
    @Query("SELECT * FROM wallet_transactions ORDER BY dateEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<WalletTransactionEntity>>

    @Query("SELECT * FROM wallet_transactions")
    suspend fun getAllOnce(): List<WalletTransactionEntity>

    @Query("SELECT * FROM wallet_transactions WHERE transferGroupId = :groupId")
    suspend fun getByTransferGroup(groupId: String): List<WalletTransactionEntity>

    @Query("SELECT * FROM wallet_transactions WHERE walletId = :walletId")
    suspend fun getForWalletOnce(walletId: Long): List<WalletTransactionEntity>

    @Query("SELECT COUNT(*) FROM wallet_transactions WHERE requestToken = :token AND requestToken != ''")
    suspend fun countByToken(token: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: WalletTransactionEntity): Long

    @Update
    suspend fun update(tx: WalletTransactionEntity)

    @Delete
    suspend fun delete(tx: WalletTransactionEntity)

    @Query("DELETE FROM wallet_transactions WHERE transferGroupId = :groupId")
    suspend fun deleteByTransferGroup(groupId: String)

    @Query("DELETE FROM wallet_transactions WHERE walletId = :walletId")
    suspend fun deleteForWallet(walletId: Long)

    @Query("DELETE FROM wallet_transactions")
    suspend fun deleteAll()
}

@Dao
interface WalletCategoryDao {
    @Query("SELECT * FROM wallet_categories ORDER BY isDefault DESC, name ASC")
    fun observeAll(): Flow<List<WalletCategoryEntity>>

    @Query("SELECT * FROM wallet_categories")
    suspend fun getAllOnce(): List<WalletCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: WalletCategoryEntity): Long

    @Delete
    suspend fun delete(category: WalletCategoryEntity)

    @Query("DELETE FROM wallet_categories")
    suspend fun deleteAll()
}

@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rate_entries ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ExchangeRateEntryEntity>>

    @Query("SELECT * FROM exchange_rate_entries WHERE pairKey = :pairKey LIMIT 1")
    suspend fun getByPair(pairKey: String): ExchangeRateEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ExchangeRateEntryEntity)

    @Query("DELETE FROM exchange_rate_entries")
    suspend fun deleteAll()
}
