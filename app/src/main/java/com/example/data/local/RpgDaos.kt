package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AlarmEntity
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.InventoryItemEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.ShadowUnlockEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT COUNT(*) FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun countForDay(habitId: Long, epochDay: Long): Int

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
interface SkillUnlockDao {
    @Query("SELECT * FROM skill_unlocks")
    fun observeAll(): Flow<List<SkillUnlockEntity>>

    @Query("SELECT * FROM skill_unlocks")
    suspend fun getAllOnce(): List<SkillUnlockEntity>

    @Query("SELECT * FROM skill_unlocks WHERE skillId = :skillId")
    suspend fun getById(skillId: String): SkillUnlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(skill: SkillUnlockEntity)

    @Query("DELETE FROM skill_unlocks")
    suspend fun deleteAll()
}

@Dao
interface DungeonProgressDao {
    @Query("SELECT * FROM dungeon_progress")
    fun observeAll(): Flow<List<DungeonProgressEntity>>

    @Query("SELECT * FROM dungeon_progress")
    suspend fun getAllOnce(): List<DungeonProgressEntity>

    @Query("SELECT * FROM dungeon_progress WHERE dungeonId = :dungeonId")
    suspend fun getById(dungeonId: String): DungeonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: DungeonProgressEntity)

    @Query("DELETE FROM dungeon_progress")
    suspend fun deleteAll()
}

@Dao
interface BossProgressDao {
    @Query("SELECT * FROM boss_progress")
    fun observeAll(): Flow<List<BossProgressEntity>>

    @Query("SELECT * FROM boss_progress")
    suspend fun getAllOnce(): List<BossProgressEntity>

    @Query("SELECT * FROM boss_progress WHERE bossId = :bossId")
    suspend fun getById(bossId: String): BossProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: BossProgressEntity)

    @Query("DELETE FROM boss_progress")
    suspend fun deleteAll()
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_items ORDER BY discoveredAt DESC")
    fun observeAll(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items")
    suspend fun getAllOnce(): List<InventoryItemEntity>

    @Query("SELECT * FROM inventory_items WHERE itemId = :itemId")
    suspend fun getById(itemId: String): InventoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items")
    suspend fun deleteAll()
}

@Dao
interface ShadowUnlockDao {
    @Query("SELECT * FROM shadow_unlocks")
    fun observeAll(): Flow<List<ShadowUnlockEntity>>

    @Query("SELECT * FROM shadow_unlocks")
    suspend fun getAllOnce(): List<ShadowUnlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shadow: ShadowUnlockEntity)

    @Query("DELETE FROM shadow_unlocks")
    suspend fun deleteAll()
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAllOnce(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alarm: AlarmEntity): Long

    @Update
    suspend fun update(alarm: AlarmEntity)

    @Delete
    suspend fun delete(alarm: AlarmEntity)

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
