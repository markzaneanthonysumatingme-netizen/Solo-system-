package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AchievementEntity
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.model.SystemRewardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observePlayer(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getPlayerOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerProfileEntity)
}

@Dao
interface QuestDao {
    @Query("SELECT * FROM quests ORDER BY isRecoveryQuest DESC, isCompleted ASC, createdAt DESC")
    fun observeAllQuests(): Flow<List<QuestEntity>>

    @Query("SELECT * FROM quests")
    suspend fun getAllQuestsOnce(): List<QuestEntity>

    @Query("SELECT * FROM quests WHERE id = :id")
    suspend fun getQuestById(id: Long): QuestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuest(quest: QuestEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuests(quests: List<QuestEntity>)

    @Update
    suspend fun updateQuest(quest: QuestEntity)

    @Delete
    suspend fun deleteQuest(quest: QuestEntity)

    @Query("DELETE FROM quests WHERE isRecoveryQuest = 1")
    suspend fun clearRecoveryQuests()

    @Query("SELECT COUNT(*) FROM quests WHERE category = 'DAILY' AND isRecoveryQuest = 0")
    suspend fun countDailyQuests(): Int

    @Query("DELETE FROM quests")
    suspend fun deleteAllQuests()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE epochDay >= :sinceEpochDay ORDER BY completedAt DESC")
    fun observeSessionsSince(sinceEpochDay: Long): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Query("SELECT COALESCE(SUM(completedMinutes), 0) FROM focus_sessions WHERE epochDay = :epochDay")
    suspend fun getFocusMinutesForDay(epochDay: Long): Int

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface ExpHistoryDao {
    @Query("SELECT * FROM exp_history ORDER BY timestamp DESC")
    fun observeAllHistory(): Flow<List<ExpHistoryEntity>>

    @Query("SELECT * FROM exp_history WHERE epochDay >= :sinceEpochDay ORDER BY timestamp ASC")
    fun observeHistorySince(sinceEpochDay: Long): Flow<List<ExpHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: ExpHistoryEntity)

    @Query("SELECT COUNT(*) FROM exp_history WHERE sourceTitle = :title AND epochDay = :epochDay")
    suspend fun countHistoryByTitleForDay(title: String, epochDay: Long): Int

    @Query("DELETE FROM exp_history")
    suspend fun deleteAllHistory()
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, requiredValue ASC")
    fun observeAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievementsOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(achievements: List<AchievementEntity>)

    @Update
    suspend fun updateAchievement(achievement: AchievementEntity)

    @Query("DELETE FROM achievements")
    suspend fun deleteAllAchievements()
}

@Dao
interface SystemRewardDao {
    @Query("SELECT * FROM system_rewards ORDER BY requiredLevel ASC")
    fun observeAllRewards(): Flow<List<SystemRewardEntity>>

    @Query("SELECT * FROM system_rewards")
    suspend fun getAllRewardsOnce(): List<SystemRewardEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rewards: List<SystemRewardEntity>)

    @Update
    suspend fun updateReward(reward: SystemRewardEntity)

    @Query("UPDATE system_rewards SET isEquipped = CASE WHEN id = :id THEN 1 ELSE 0 END WHERE rewardType = :rewardType")
    suspend fun equipReward(id: String, rewardType: String)

    @Query("DELETE FROM system_rewards")
    suspend fun deleteAllRewards()
}
