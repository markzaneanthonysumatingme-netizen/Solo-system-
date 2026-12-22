package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AchievementEntity
import com.example.data.model.AlarmEntity
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.InventoryItemEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.model.ShadowUnlockEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.SystemRewardEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity

@Database(
    entities = [
        PlayerProfileEntity::class,
        QuestEntity::class,
        FocusSessionEntity::class,
        ExpHistoryEntity::class,
        AchievementEntity::class,
        SystemRewardEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        TaskEntity::class,
        TrainingRoutineEntity::class,
        TrainingLogEntity::class,
        SkillUnlockEntity::class,
        DungeonProgressEntity::class,
        BossProgressEntity::class,
        InventoryItemEntity::class,
        ShadowUnlockEntity::class,
        AlarmEntity::class,
        NotificationLogEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class SoloSystemDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun questDao(): QuestDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun expHistoryDao(): ExpHistoryDao
    abstract fun achievementDao(): AchievementDao
    abstract fun systemRewardDao(): SystemRewardDao
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun taskDao(): TaskDao
    abstract fun trainingRoutineDao(): TrainingRoutineDao
    abstract fun trainingLogDao(): TrainingLogDao
    abstract fun skillUnlockDao(): SkillUnlockDao
    abstract fun dungeonProgressDao(): DungeonProgressDao
    abstract fun bossProgressDao(): BossProgressDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun shadowUnlockDao(): ShadowUnlockDao
    abstract fun alarmDao(): AlarmDao
    abstract fun notificationLogDao(): NotificationLogDao

    companion object {
        @Volatile
        private var INSTANCE: SoloSystemDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN customAvatarPath TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN themeStyle TEXT NOT NULL DEFAULT 'MIDNIGHT_GLASS'"
                )
                db.execSQL(
                    "ALTER TABLE player_profile ADD COLUMN glassStyle TEXT NOT NULL DEFAULT 'FROSTED'"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS ai_messages")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN gold INTEGER NOT NULL DEFAULT 250")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN evolutionStage INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN soundEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN musicEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN masterVolume REAL NOT NULL DEFAULT 0.8")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN sfxVolume REAL NOT NULL DEFAULT 0.8")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN musicVolume REAL NOT NULL DEFAULT 0.4")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN musicMood TEXT NOT NULL DEFAULT 'AMBIENT'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN equippedWeaponId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN equippedArmorId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN equippedAccessoryId TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habits (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        category TEXT NOT NULL,
                        schedule TEXT NOT NULL,
                        difficulty TEXT NOT NULL,
                        attributeCode TEXT NOT NULL,
                        reminderHour INTEGER NOT NULL,
                        expReward INTEGER NOT NULL,
                        goldReward INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        isPaused INTEGER NOT NULL,
                        currentStreak INTEGER NOT NULL,
                        longestStreak INTEGER NOT NULL,
                        totalCompletions INTEGER NOT NULL,
                        lastCompletedEpochDay INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        habitId INTEGER NOT NULL,
                        epochDay INTEGER NOT NULL,
                        completedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        category TEXT NOT NULL,
                        priority TEXT NOT NULL,
                        dueEpochDay INTEGER NOT NULL,
                        reminderHour INTEGER NOT NULL,
                        isRepeating INTEGER NOT NULL,
                        isCompleted INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL,
                        expReward INTEGER NOT NULL,
                        goldReward INTEGER NOT NULL,
                        attributeCode TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        completedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_routines (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        category TEXT NOT NULL,
                        exercisesText TEXT NOT NULL,
                        sets INTEGER NOT NULL,
                        reps INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        restSeconds INTEGER NOT NULL,
                        scheduleDays TEXT NOT NULL,
                        attributeCode TEXT NOT NULL,
                        expReward INTEGER NOT NULL,
                        goldReward INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        routineId INTEGER NOT NULL,
                        routineName TEXT NOT NULL,
                        category TEXT NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        expEarned INTEGER NOT NULL,
                        goldEarned INTEGER NOT NULL,
                        completedAt INTEGER NOT NULL,
                        epochDay INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS skill_unlocks (
                        skillId TEXT NOT NULL PRIMARY KEY,
                        level INTEGER NOT NULL,
                        unlockedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dungeon_progress (
                        dungeonId TEXT NOT NULL PRIMARY KEY,
                        currentStage INTEGER NOT NULL,
                        completedCount INTEGER NOT NULL,
                        lastClearedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS boss_progress (
                        bossId TEXT NOT NULL PRIMARY KEY,
                        currentProgress INTEGER NOT NULL,
                        defeatedCount INTEGER NOT NULL,
                        lastDefeatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS inventory_items (
                        itemId TEXT NOT NULL PRIMARY KEY,
                        quantity INTEGER NOT NULL,
                        isEquipped INTEGER NOT NULL,
                        discoveredAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shadow_unlocks (
                        shadowId TEXT NOT NULL PRIMARY KEY,
                        isUnlocked INTEGER NOT NULL,
                        unlockedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS alarms (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        category TEXT NOT NULL,
                        hour INTEGER NOT NULL,
                        minute INTEGER NOT NULL,
                        repeatDaysCsv TEXT NOT NULL,
                        soundType TEXT NOT NULL,
                        vibrate INTEGER NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        lastTriggeredAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notification_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        type TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        isRead INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SoloSystemDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoloSystemDatabase::class.java,
                    "solo_system_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
