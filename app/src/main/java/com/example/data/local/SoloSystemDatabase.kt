package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AchievementEntity
import com.example.data.model.AiMessageEntity
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.model.SystemRewardEntity

@Database(
    entities = [
        PlayerProfileEntity::class,
        QuestEntity::class,
        FocusSessionEntity::class,
        ExpHistoryEntity::class,
        AchievementEntity::class,
        SystemRewardEntity::class,
        AiMessageEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SoloSystemDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun questDao(): QuestDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun expHistoryDao(): ExpHistoryDao
    abstract fun achievementDao(): AchievementDao
    abstract fun systemRewardDao(): SystemRewardDao
    abstract fun aiMessageDao(): AiMessageDao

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

        fun getInstance(context: Context): SoloSystemDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoloSystemDatabase::class.java,
                    "solo_system_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
