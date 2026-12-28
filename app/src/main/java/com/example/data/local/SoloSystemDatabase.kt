package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.example.util.DateTimeUtils

@Database(
    entities = [
        UserProfileEntity::class,
        CustomThemeEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        TaskEntity::class,
        PlannerEventEntity::class,
        FocusSessionEntity::class,
        TrainingRoutineEntity::class,
        TrainingLogEntity::class,
        AlarmEntity::class,
        NotificationLogEntity::class,
        SleepScheduleEntity::class,
        SleepRecordEntity::class,
        CountdownEntity::class,
        PersonalGoalEntity::class,
        GoalMilestoneEntity::class,
        SavingsGoalEntity::class,
        SavingsContributionEntity::class,
        WalletEntity::class,
        WalletTransactionEntity::class,
        WalletCategoryEntity::class,
        ExchangeRateEntryEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class SoloSystemDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun customThemeDao(): CustomThemeDao
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun taskDao(): TaskDao
    abstract fun plannerEventDao(): PlannerEventDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun trainingRoutineDao(): TrainingRoutineDao
    abstract fun trainingLogDao(): TrainingLogDao
    abstract fun alarmDao(): AlarmDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun sleepScheduleDao(): SleepScheduleDao
    abstract fun sleepRecordDao(): SleepRecordDao
    abstract fun countdownDao(): CountdownDao
    abstract fun personalGoalDao(): PersonalGoalDao
    abstract fun goalMilestoneDao(): GoalMilestoneDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun savingsContributionDao(): SavingsContributionDao
    abstract fun walletDao(): WalletDao
    abstract fun walletTransactionDao(): WalletTransactionDao
    abstract fun walletCategoryDao(): WalletCategoryDao
    abstract fun exchangeRateDao(): ExchangeRateDao

    companion object {
        @Volatile
        private var INSTANCE: SoloSystemDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN customAvatarPath TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN themeStyle TEXT NOT NULL DEFAULT 'MIDNIGHT_GLASS'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN glassStyle TEXT NOT NULL DEFAULT 'FROSTED'")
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
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, schedule TEXT NOT NULL, difficulty TEXT NOT NULL, attributeCode TEXT NOT NULL,
                        reminderHour INTEGER NOT NULL, expReward INTEGER NOT NULL, goldReward INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL, isPaused INTEGER NOT NULL, currentStreak INTEGER NOT NULL,
                        longestStreak INTEGER NOT NULL, totalCompletions INTEGER NOT NULL, lastCompletedEpochDay INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, habitId INTEGER NOT NULL,
                        epochDay INTEGER NOT NULL, completedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, priority TEXT NOT NULL, dueEpochDay INTEGER NOT NULL,
                        reminderHour INTEGER NOT NULL, isRepeating INTEGER NOT NULL, isCompleted INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL, expReward INTEGER NOT NULL, goldReward INTEGER NOT NULL,
                        attributeCode TEXT NOT NULL, createdAt INTEGER NOT NULL, completedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_routines (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                        exercisesText TEXT NOT NULL, sets INTEGER NOT NULL, reps INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL, restSeconds INTEGER NOT NULL, scheduleDays TEXT NOT NULL,
                        attributeCode TEXT NOT NULL, expReward INTEGER NOT NULL, goldReward INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, routineId INTEGER NOT NULL, routineName TEXT NOT NULL,
                        category TEXT NOT NULL, durationMinutes INTEGER NOT NULL, expEarned INTEGER NOT NULL,
                        goldEarned INTEGER NOT NULL, completedAt INTEGER NOT NULL, epochDay INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE TABLE IF NOT EXISTS skill_unlocks (skillId TEXT NOT NULL PRIMARY KEY, level INTEGER NOT NULL, unlockedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS dungeon_progress (dungeonId TEXT NOT NULL PRIMARY KEY, currentStage INTEGER NOT NULL, completedCount INTEGER NOT NULL, lastClearedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS boss_progress (bossId TEXT NOT NULL PRIMARY KEY, currentProgress INTEGER NOT NULL, defeatedCount INTEGER NOT NULL, lastDefeatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS inventory_items (itemId TEXT NOT NULL PRIMARY KEY, quantity INTEGER NOT NULL, isEquipped INTEGER NOT NULL, discoveredAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS shadow_unlocks (shadowId TEXT NOT NULL PRIMARY KEY, isUnlocked INTEGER NOT NULL, unlockedAt INTEGER NOT NULL)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS alarms (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, category TEXT NOT NULL,
                        hour INTEGER NOT NULL, minute INTEGER NOT NULL, repeatDaysCsv TEXT NOT NULL, soundType TEXT NOT NULL,
                        vibrate INTEGER NOT NULL, isEnabled INTEGER NOT NULL, lastTriggeredAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notification_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, message TEXT NOT NULL,
                        type TEXT NOT NULL, timestamp INTEGER NOT NULL, isRead INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN habitType TEXT NOT NULL DEFAULT 'BUILD'")
                db.execSQL("ALTER TABLE habits ADD COLUMN goalType TEXT NOT NULL DEFAULT 'CHECK'")
                db.execSQL("ALTER TABLE habits ADD COLUMN targetValue INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE habits ADD COLUMN unitLabel TEXT NOT NULL DEFAULT 'times'")
                db.execSQL("ALTER TABLE habits ADD COLUMN todayProgress INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN lastProgressEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN repeatDaysCsv TEXT NOT NULL DEFAULT '1,2,3,4,5,6,7'")
                db.execSQL("ALTER TABLE habits ADD COLUMN intervalDays INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE habits ADD COLUMN timeOfDay TEXT NOT NULL DEFAULT 'ANYTIME'")
                db.execSQL("ALTER TABLE habits ADD COLUMN reminderMinute INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN alarmSoundType TEXT NOT NULL DEFAULT 'SOFT_BELL'")
                db.execSQL("ALTER TABLE habits ADD COLUMN linkedAlarmId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habits ADD COLUMN accentColorHex INTEGER NOT NULL DEFAULT 4282616831")

                db.execSQL("ALTER TABLE training_routines ADD COLUMN exercisesJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN scheduleDaysCsv TEXT NOT NULL DEFAULT '2,4,6'")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN reminderHour INTEGER NOT NULL DEFAULT 7")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN reminderMinute INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN alarmSoundType TEXT NOT NULL DEFAULT 'SYSTEM_CHIME'")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN linkedAlarmId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE training_routines ADD COLUMN notes TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE training_logs ADD COLUMN totalSetsCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE training_logs ADD COLUMN totalVolume REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE training_logs ADD COLUMN summaryText TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE alarms ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'CUSTOM'")
                db.execSQL("ALTER TABLE alarms ADD COLUMN sourceId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE alarms ADD COLUMN oneTimeEpochMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sleep_schedules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL,
                        bedtimeHour INTEGER NOT NULL, bedtimeMinute INTEGER NOT NULL,
                        wakeHour INTEGER NOT NULL, wakeMinute INTEGER NOT NULL,
                        repeatDaysCsv TEXT NOT NULL, isEnabled INTEGER NOT NULL,
                        advanceReminderMinutes INTEGER NOT NULL, bedtimeSoundType TEXT NOT NULL,
                        wakeSoundType TEXT NOT NULL, wakeVolume REAL NOT NULL, vibrate INTEGER NOT NULL,
                        snoozeDurationMinutes INTEGER NOT NULL, sleepGoalMinutes INTEGER NOT NULL,
                        autoDndInSleepMode INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sleep_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, epochDay INTEGER NOT NULL,
                        scheduleId INTEGER NOT NULL, sleepModeActivatedAt INTEGER NOT NULL,
                        estimatedSleepStartAt INTEGER NOT NULL, wakeUpAt INTEGER NOT NULL,
                        estimatedDurationMinutes INTEGER NOT NULL, goalMinutes INTEGER NOT NULL,
                        isManualEdit INTEGER NOT NULL, rewardClaimed INTEGER NOT NULL,
                        notes TEXT NOT NULL, status TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN season2027Activated INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN season2027ActivatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN accentPreset TEXT NOT NULL DEFAULT 'ELECTRIC_BLUE'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN customAccentArgb INTEGER NOT NULL DEFAULT 4282616831")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN backgroundPreset TEXT NOT NULL DEFAULT 'DEEP_CHARCOAL'")
            }
        }

        /**
         * Non-destructive upgrade to THE SYSTEM 4.0:
         * - Preserves user profile preferences, habits, habit logs, tasks, training routines/logs,
         *   focus sessions, alarms, notifications, sleep schedules & records.
         * - Migrates useful non-recovery `quests` rows into `tasks`.
         * - Cleanly removes all obsolete RPG tables and columns.
         * - Creates new tables for Custom Themes, Planner/Calendar, Countdowns, Personal Goals,
         *   Savings Goals & Ledger, and Multi-Currency Wallets.
         * - Migrates the existing Jan 1, 2027 PHT countdown into `countdowns` as a pinned countdown.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Clean player_profile table keeping all non-RPG personal fields
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS player_profile_new (
                        id INTEGER PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        username TEXT NOT NULL,
                        email TEXT NOT NULL,
                        passcodeHash TEXT NOT NULL,
                        passcodeSalt TEXT NOT NULL,
                        passcodeEnabled INTEGER NOT NULL,
                        isSessionLocked INTEGER NOT NULL,
                        avatarIndex INTEGER NOT NULL,
                        customAvatarPath TEXT NOT NULL,
                        appearanceMode TEXT NOT NULL,
                        autoSwitchEnabled INTEGER NOT NULL,
                        lightStartHour INTEGER NOT NULL,
                        lightStartMinute INTEGER NOT NULL,
                        lightEndHour INTEGER NOT NULL,
                        lightEndMinute INTEGER NOT NULL,
                        accentPreset TEXT NOT NULL,
                        customAccentArgb INTEGER NOT NULL,
                        backgroundPreset TEXT NOT NULL,
                        lightBackgroundPreset TEXT NOT NULL,
                        glassStyle TEXT NOT NULL,
                        activeThemePreset TEXT NOT NULL,
                        activeCustomThemeId INTEGER NOT NULL,
                        preferredCurrencyCode TEXT NOT NULL,
                        dailyFocusTargetMinutes INTEGER NOT NULL,
                        streakDays INTEGER NOT NULL,
                        bestStreakDays INTEGER NOT NULL,
                        totalFocusMinutes INTEGER NOT NULL,
                        lastActiveEpochDay INTEGER NOT NULL,
                        notifDailyEnabled INTEGER NOT NULL,
                        notifFocusEnabled INTEGER NOT NULL,
                        notifDeadlineEnabled INTEGER NOT NULL,
                        notifResetEnabled INTEGER NOT NULL,
                        notifStreakEnabled INTEGER NOT NULL,
                        reminderHour INTEGER NOT NULL,
                        reminderMinute INTEGER NOT NULL,
                        soundEnabled INTEGER NOT NULL,
                        musicEnabled INTEGER NOT NULL,
                        masterVolume REAL NOT NULL,
                        sfxVolume REAL NOT NULL,
                        musicVolume REAL NOT NULL,
                        isMuted INTEGER NOT NULL,
                        musicMood TEXT NOT NULL,
                        showPinnedCountdown INTEGER NOT NULL,
                        showActiveGoal INTEGER NOT NULL,
                        showActiveSavings INTEGER NOT NULL,
                        showSleepSummary INTEGER NOT NULL,
                        showWeeklyProgress INTEGER NOT NULL,
                        showUpcomingTasks INTEGER NOT NULL,
                        showDailySchedule INTEGER NOT NULL,
                        showImportantReminders INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO player_profile_new (
                        id, name, username, email, passcodeHash, passcodeSalt, passcodeEnabled, isSessionLocked,
                        avatarIndex, customAvatarPath, appearanceMode, autoSwitchEnabled,
                        lightStartHour, lightStartMinute, lightEndHour, lightEndMinute,
                        accentPreset, customAccentArgb, backgroundPreset, lightBackgroundPreset, glassStyle,
                        activeThemePreset, activeCustomThemeId, preferredCurrencyCode,
                        dailyFocusTargetMinutes, streakDays, bestStreakDays, totalFocusMinutes, lastActiveEpochDay,
                        notifDailyEnabled, notifFocusEnabled, notifDeadlineEnabled, notifResetEnabled, notifStreakEnabled,
                        reminderHour, reminderMinute, soundEnabled, musicEnabled, masterVolume, sfxVolume, musicVolume,
                        isMuted, musicMood, showPinnedCountdown, showActiveGoal, showActiveSavings,
                        showSleepSummary, showWeeklyProgress, showUpcomingTasks, showDailySchedule, showImportantReminders
                    )
                    SELECT
                        id,
                        CASE WHEN name = 'Player One' THEN 'User' ELSE name END,
                        '', '', '', '', 0, 0,
                        avatarIndex, customAvatarPath, 'DARK', 0,
                        7, 0, 19, 0,
                        accentPreset, customAccentArgb, backgroundPreset, 'SOFT_WHITE', 'SOLID',
                        '', 0, 'PHP',
                        dailyFocusTargetMinutes, streakDays, bestStreakDays, totalFocusMinutes, lastActiveEpochDay,
                        notifDailyEnabled, notifFocusEnabled, notifDeadlineEnabled, notifResetEnabled, notifStreakEnabled,
                        reminderHour, reminderMinute, soundEnabled, musicEnabled, masterVolume, sfxVolume, musicVolume,
                        isMuted, CASE WHEN musicMood = 'DUNGEON' THEN 'CALM' ELSE musicMood END,
                        1, 1, 1, 1, 1, 1, 1, 1
                    FROM player_profile
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE player_profile")
                db.execSQL("ALTER TABLE player_profile_new RENAME TO player_profile")

                // 2. Clean habits table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habits_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, schedule TEXT NOT NULL, reminderHour INTEGER NOT NULL,
                        reminderMinute INTEGER NOT NULL, reminderEnabled INTEGER NOT NULL, alarmSoundType TEXT NOT NULL,
                        linkedAlarmId INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, isPaused INTEGER NOT NULL,
                        currentStreak INTEGER NOT NULL, longestStreak INTEGER NOT NULL, totalCompletions INTEGER NOT NULL,
                        lastCompletedEpochDay INTEGER NOT NULL, createdAt INTEGER NOT NULL, habitType TEXT NOT NULL,
                        goalType TEXT NOT NULL, targetValue INTEGER NOT NULL, unitLabel TEXT NOT NULL,
                        todayProgress INTEGER NOT NULL, lastProgressEpochDay INTEGER NOT NULL,
                        repeatDaysCsv TEXT NOT NULL, intervalDays INTEGER NOT NULL, timeOfDay TEXT NOT NULL,
                        accentColorHex INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO habits_new (
                        id, name, description, category, schedule, reminderHour, reminderMinute, reminderEnabled,
                        alarmSoundType, linkedAlarmId, durationMinutes, isPaused, currentStreak, longestStreak,
                        totalCompletions, lastCompletedEpochDay, createdAt, habitType, goalType, targetValue,
                        unitLabel, todayProgress, lastProgressEpochDay, repeatDaysCsv, intervalDays, timeOfDay, accentColorHex
                    )
                    SELECT
                        id, name, description, category, schedule, reminderHour, reminderMinute, reminderEnabled,
                        alarmSoundType, linkedAlarmId, durationMinutes, isPaused, currentStreak, longestStreak,
                        totalCompletions, lastCompletedEpochDay, createdAt, habitType, goalType, targetValue,
                        unitLabel, todayProgress, lastProgressEpochDay, repeatDaysCsv, intervalDays, timeOfDay, accentColorHex
                    FROM habits
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE habits")
                db.execSQL("ALTER TABLE habits_new RENAME TO habits")

                // 3. Clean tasks table & preserve non-recovery user quests as tasks
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tasks_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, priority TEXT NOT NULL, dueEpochDay INTEGER NOT NULL,
                        reminderEnabled INTEGER NOT NULL, reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL,
                        linkedAlarmId INTEGER NOT NULL, isRepeating INTEGER NOT NULL, isCompleted INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL, completedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO tasks_new (
                        id, title, description, category, priority, dueEpochDay,
                        reminderEnabled, reminderHour, reminderMinute, linkedAlarmId,
                        isRepeating, isCompleted, isArchived, createdAt, completedAt
                    )
                    SELECT
                        id, title, description, category, priority, dueEpochDay,
                        CASE WHEN reminderHour >= 0 THEN 1 ELSE 0 END,
                        CASE WHEN reminderHour >= 0 THEN reminderHour ELSE 9 END,
                        0, 0,
                        isRepeating, isCompleted, isArchived, createdAt, completedAt
                    FROM tasks
                    """.trimIndent()
                )
                // Copy useful general user quests into tasks before dropping quests table
                db.execSQL(
                    """
                    INSERT INTO tasks_new (
                        title, description, category, priority, dueEpochDay,
                        reminderEnabled, reminderHour, reminderMinute, linkedAlarmId,
                        isRepeating, isCompleted, isArchived, createdAt, completedAt
                    )
                    SELECT
                        title, description, 'Personal', 'NORMAL', dueEpochDay,
                        0, 9, 0, 0,
                        CASE WHEN category = 'DAILY' THEN 1 ELSE 0 END,
                        isCompleted, 0, createdAt, completedAt
                    FROM quests
                    WHERE isRecoveryQuest = 0
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE tasks")
                db.execSQL("ALTER TABLE tasks_new RENAME TO tasks")

                // 4. Clean focus_sessions
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS focus_sessions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, modeName TEXT NOT NULL,
                        plannedMinutes INTEGER NOT NULL, completedMinutes INTEGER NOT NULL,
                        startedAt INTEGER NOT NULL, completedAt INTEGER NOT NULL,
                        epochDay INTEGER NOT NULL, isCompleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO focus_sessions_new (
                        id, label, modeName, plannedMinutes, completedMinutes, startedAt, completedAt, epochDay, isCompleted
                    )
                    SELECT id, label, modeName, plannedMinutes, completedMinutes, startedAt, completedAt, epochDay, isCompleted
                    FROM focus_sessions
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE focus_sessions")
                db.execSQL("ALTER TABLE focus_sessions_new RENAME TO focus_sessions")

                // 5. Clean training_routines
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_routines_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL,
                        exercisesText TEXT NOT NULL, exercisesJson TEXT NOT NULL, sets INTEGER NOT NULL,
                        reps INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, restSeconds INTEGER NOT NULL,
                        scheduleDays TEXT NOT NULL, scheduleDaysCsv TEXT NOT NULL, reminderEnabled INTEGER NOT NULL,
                        reminderHour INTEGER NOT NULL, reminderMinute INTEGER NOT NULL, alarmSoundType TEXT NOT NULL,
                        linkedAlarmId INTEGER NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO training_routines_new (
                        id, name, category, exercisesText, exercisesJson, sets, reps, durationMinutes,
                        restSeconds, scheduleDays, scheduleDaysCsv, reminderEnabled, reminderHour, reminderMinute,
                        alarmSoundType, linkedAlarmId, notes, createdAt
                    )
                    SELECT
                        id, name, category, exercisesText, exercisesJson, sets, reps, durationMinutes,
                        restSeconds, scheduleDays, scheduleDaysCsv, reminderEnabled, reminderHour, reminderMinute,
                        alarmSoundType, linkedAlarmId, notes, createdAt
                    FROM training_routines
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE training_routines")
                db.execSQL("ALTER TABLE training_routines_new RENAME TO training_routines")

                // 6. Clean training_logs
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS training_logs_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, routineId INTEGER NOT NULL,
                        routineName TEXT NOT NULL, category TEXT NOT NULL, durationMinutes INTEGER NOT NULL,
                        totalSetsCompleted INTEGER NOT NULL, totalVolume REAL NOT NULL, summaryText TEXT NOT NULL,
                        completedAt INTEGER NOT NULL, epochDay INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO training_logs_new (
                        id, routineId, routineName, category, durationMinutes, totalSetsCompleted, totalVolume, summaryText, completedAt, epochDay
                    )
                    SELECT id, routineId, routineName, category, durationMinutes, totalSetsCompleted, totalVolume, summaryText, completedAt, epochDay
                    FROM training_logs
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE training_logs")
                db.execSQL("ALTER TABLE training_logs_new RENAME TO training_logs")

                // 7. Clean sleep_records
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sleep_records_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, epochDay INTEGER NOT NULL,
                        scheduleId INTEGER NOT NULL, sleepModeActivatedAt INTEGER NOT NULL,
                        estimatedSleepStartAt INTEGER NOT NULL, wakeUpAt INTEGER NOT NULL,
                        estimatedDurationMinutes INTEGER NOT NULL, goalMinutes INTEGER NOT NULL,
                        isManualEdit INTEGER NOT NULL, notes TEXT NOT NULL, status TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO sleep_records_new (
                        id, epochDay, scheduleId, sleepModeActivatedAt, estimatedSleepStartAt,
                        wakeUpAt, estimatedDurationMinutes, goalMinutes, isManualEdit, notes, status
                    )
                    SELECT
                        id, epochDay, scheduleId, sleepModeActivatedAt, estimatedSleepStartAt,
                        wakeUpAt, estimatedDurationMinutes, goalMinutes, isManualEdit, notes, status
                    FROM sleep_records
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE sleep_records")
                db.execSQL("ALTER TABLE sleep_records_new RENAME TO sleep_records")

                // 8. Drop obsolete RPG tables
                db.execSQL("DROP TABLE IF EXISTS quests")
                db.execSQL("DROP TABLE IF EXISTS exp_history")
                db.execSQL("DROP TABLE IF EXISTS achievements")
                db.execSQL("DROP TABLE IF EXISTS system_rewards")
                db.execSQL("DROP TABLE IF EXISTS skill_unlocks")
                db.execSQL("DROP TABLE IF EXISTS dungeon_progress")
                db.execSQL("DROP TABLE IF EXISTS boss_progress")
                db.execSQL("DROP TABLE IF EXISTS inventory_items")
                db.execSQL("DROP TABLE IF EXISTS shadow_unlocks")

                // 9. Create new THE SYSTEM 4.0 tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_themes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL,
                        mainBackground INTEGER NOT NULL, secondaryBackground INTEGER NOT NULL,
                        surface INTEGER NOT NULL, primaryText INTEGER NOT NULL, secondaryText INTEGER NOT NULL,
                        accent INTEGER NOT NULL, buttonColor INTEGER NOT NULL, navBackground INTEGER NOT NULL,
                        navActiveIndicator INTEGER NOT NULL, borderDivider INTEGER NOT NULL,
                        progressIndicator INTEGER NOT NULL, interactiveControl INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS planner_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, epochDay INTEGER NOT NULL, startHour INTEGER NOT NULL,
                        startMinute INTEGER NOT NULL, endHour INTEGER NOT NULL, endMinute INTEGER NOT NULL,
                        isAllDay INTEGER NOT NULL, isCompleted INTEGER NOT NULL, reminderEnabled INTEGER NOT NULL,
                        reminderMinutesBefore INTEGER NOT NULL, linkedAlarmId INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS countdowns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                        category TEXT NOT NULL, targetEpochMs INTEGER NOT NULL, hasTargetTime INTEGER NOT NULL,
                        iconKey TEXT NOT NULL, customImagePath TEXT NOT NULL, isPinned INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO countdowns (title, description, category, targetEpochMs, hasTargetTime, iconKey, customImagePath, isPinned, isArchived, createdAt)
                    VALUES ('2027 Start Date', 'Personal development start — January 1, 2027 (PHT)', 'Important Dates', ${DateTimeUtils.JAN_1_2027_PHT_MS}, 1, 'event', '', 1, 0, ${System.currentTimeMillis()})
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personal_goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                        targetEpochDay INTEGER NOT NULL, progressType TEXT NOT NULL, currentValue REAL NOT NULL,
                        targetValue REAL NOT NULL, unitLabel TEXT NOT NULL, isCompleted INTEGER NOT NULL,
                        completedAt INTEGER, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS goal_milestones (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, goalId INTEGER NOT NULL, title TEXT NOT NULL,
                        isCompleted INTEGER NOT NULL, sortOrder INTEGER NOT NULL, completedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS savings_goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, description TEXT NOT NULL,
                        currencyCode TEXT NOT NULL, targetAmountMinor INTEGER NOT NULL, currentAmountMinor INTEGER NOT NULL,
                        targetEpochDay INTEGER NOT NULL, iconKey TEXT NOT NULL, customImagePath TEXT NOT NULL,
                        isCompleted INTEGER NOT NULL, completedAt INTEGER, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS savings_contributions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, savingsGoalId INTEGER NOT NULL, type TEXT NOT NULL,
                        amountMinor INTEGER NOT NULL, dateEpochMs INTEGER NOT NULL, description TEXT NOT NULL,
                        linkedWalletId INTEGER NOT NULL, linkedWalletTxId INTEGER NOT NULL,
                        requestToken TEXT NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, currencyCode TEXT NOT NULL,
                        startingBalanceMinor INTEGER NOT NULL, description TEXT NOT NULL, iconKey TEXT NOT NULL,
                        isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallet_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, walletId INTEGER NOT NULL, type TEXT NOT NULL,
                        amountMinor INTEGER NOT NULL, category TEXT NOT NULL, dateEpochMs INTEGER NOT NULL,
                        description TEXT NOT NULL, transferGroupId TEXT NOT NULL, counterpartyWalletId INTEGER NOT NULL,
                        exchangeRateText TEXT NOT NULL, requestToken TEXT NOT NULL, createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallet_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL,
                        type TEXT NOT NULL, isDefault INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS exchange_rate_entries (
                        pairKey TEXT NOT NULL PRIMARY KEY, fromCode TEXT NOT NULL, toCode TEXT NOT NULL,
                        rateText TEXT NOT NULL, isManual INTEGER NOT NULL, updatedAt INTEGER NOT NULL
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
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                        MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
