package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ui.theme.CustomThemeTokens

/**
 * Clean personal profile entity stored in the existing `player_profile` table
 * so upgrades preserve user name, avatar, preferences, reminders, and audio settings.
 * Zero RPG fields.
 */
@Entity(tableName = "player_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "User",
    val username: String = "",
    val email: String = "",
    val passcodeHash: String = "",
    val passcodeSalt: String = "",
    val passcodeEnabled: Boolean = false,
    val isSessionLocked: Boolean = false,
    val avatarIndex: Int = 0,
    val customAvatarPath: String = "",
    val appearanceMode: String = "CUSTOM", // DARK, LIGHT, CUSTOM, SYSTEM
    val autoSwitchEnabled: Boolean = false,
    val lightStartHour: Int = 7,
    val lightStartMinute: Int = 0,
    val lightEndHour: Int = 19,
    val lightEndMinute: Int = 0,
    val accentPreset: String = "CUSTOM",
    val customAccentArgb: Long = 0xFF8A74F4L,
    val backgroundPreset: String = "DEEP_CHARCOAL",
    val lightBackgroundPreset: String = "LAVENDER_MIST",
    val glassStyle: String = "FROSTED",
    val activeThemePreset: String = "PASTEL_LAVENDER",
    val activeCustomThemeId: Long = 0L,
    val preferredCurrencyCode: String = "PHP",
    val dailyFocusTargetMinutes: Int = 60,
    val streakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val totalFocusMinutes: Int = 0,
    val lastActiveEpochDay: Long = 0L,
    val notifDailyEnabled: Boolean = true,
    val notifFocusEnabled: Boolean = true,
    val notifDeadlineEnabled: Boolean = true,
    val notifResetEnabled: Boolean = true,
    val notifStreakEnabled: Boolean = true,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 30,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = false,
    val masterVolume: Float = 0.8f,
    val sfxVolume: Float = 0.8f,
    val musicVolume: Float = 0.4f,
    val isMuted: Boolean = false,
    val musicMood: String = "CALM",
    val showPinnedCountdown: Boolean = true,
    val showActiveGoal: Boolean = true,
    val showActiveSavings: Boolean = true,
    val showSleepSummary: Boolean = true,
    val showWeeklyProgress: Boolean = true,
    val showUpcomingTasks: Boolean = true,
    val showDailySchedule: Boolean = true,
    val showImportantReminders: Boolean = true
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val mainBackground: Long = 0xFF0C0D10L,
    val secondaryBackground: Long = 0xFF111317L,
    val surface: Long = 0xFF15171CL,
    val primaryText: Long = 0xFFF4F5F7L,
    val secondaryText: Long = 0xFF9AA3B2L,
    val accent: Long = 0xFF3B82F6L,
    val buttonColor: Long = 0xFF3B82F6L,
    val navBackground: Long = 0xFF121419L,
    val navActiveIndicator: Long = 0xFF1E2B44L,
    val borderDivider: Long = 0xFF252932L,
    val progressIndicator: Long = 0xFF3B82F6L,
    val interactiveControl: Long = 0xFF3B82F6L,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toTokens(): CustomThemeTokens = CustomThemeTokens(
        mainBackground = mainBackground,
        secondaryBackground = secondaryBackground,
        surface = surface,
        primaryText = primaryText,
        secondaryText = secondaryText,
        accent = accent,
        buttonColor = buttonColor,
        navBackground = navBackground,
        navActiveIndicator = navActiveIndicator,
        borderDivider = borderDivider,
        progressIndicator = progressIndicator,
        interactiveControl = interactiveControl
    )

    companion object {
        fun fromTokens(id: Long = 0L, name: String, tokens: CustomThemeTokens): CustomThemeEntity =
            CustomThemeEntity(
                id = id,
                name = name.trim().ifEmpty { "Custom Theme" },
                mainBackground = tokens.mainBackground,
                secondaryBackground = tokens.secondaryBackground,
                surface = tokens.surface,
                primaryText = tokens.primaryText,
                secondaryText = tokens.secondaryText,
                accent = tokens.accent,
                buttonColor = tokens.buttonColor,
                navBackground = tokens.navBackground,
                navActiveIndicator = tokens.navActiveIndicator,
                borderDivider = tokens.borderDivider,
                progressIndicator = tokens.progressIndicator,
                interactiveControl = tokens.interactiveControl,
                updatedAt = System.currentTimeMillis()
            )
    }
}

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: String = "General",
    val schedule: String = "DAILY", // DAILY, WEEKLY, INTERVAL, CUSTOM
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val reminderEnabled: Boolean = false,
    val alarmSoundType: String = "SOFT_BELL",
    val linkedAlarmId: Long = 0L,
    val durationMinutes: Int = 0,
    val isPaused: Boolean = false,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalCompletions: Int = 0,
    val lastCompletedEpochDay: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val habitType: String = "BUILD", // BUILD, QUIT
    val goalType: String = "CHECK", // CHECK, COUNT, TIMER
    val targetValue: Int = 1,
    val unitLabel: String = "times",
    val todayProgress: Int = 0,
    val lastProgressEpochDay: Long = 0L,
    val repeatDaysCsv: String = "1,2,3,4,5,6,7", // Calendar.DAY_OF_WEEK 1=Sun..7=Sat
    val intervalDays: Int = 1,
    val timeOfDay: String = "ANYTIME", // ANYTIME, MORNING, AFTERNOON, EVENING, NIGHT
    val accentColorHex: Long = 0xFF3B82F6L
)

@Entity(tableName = "habit_logs")
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val habitId: Long,
    val epochDay: Long,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Personal",
    val priority: String = "NORMAL", // LOW, NORMAL, HIGH
    val dueEpochDay: Long = 0L,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val linkedAlarmId: Long = 0L,
    val isRepeating: Boolean = false,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(tableName = "planner_events")
data class PlannerEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Personal", // Daily Activity, Routine, School, Work, Event, Deadline, Personal Goal
    val epochDay: Long,
    val startHour: Int = 9,
    val startMinute: Int = 0,
    val endHour: Int = 10,
    val endMinute: Int = 0,
    val isAllDay: Boolean = false,
    val isCompleted: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderMinutesBefore: Int = 15,
    val linkedAlarmId: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val modeName: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val startedAt: Long,
    val completedAt: Long,
    val epochDay: Long,
    val isCompleted: Boolean = true
)

@Entity(tableName = "training_routines")
data class TrainingRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = "STRENGTH",
    val exercisesText: String = "",
    val exercisesJson: String = "",
    val sets: Int = 3,
    val reps: Int = 12,
    val durationMinutes: Int = 20,
    val restSeconds: Int = 60,
    val scheduleDays: String = "Mon, Wed, Fri",
    val scheduleDaysCsv: String = "2,4,6",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 0,
    val alarmSoundType: String = "SYSTEM_CHIME",
    val linkedAlarmId: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "training_logs")
data class TrainingLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val routineId: Long,
    val routineName: String,
    val category: String,
    val durationMinutes: Int,
    val totalSetsCompleted: Int = 0,
    val totalVolume: Float = 0f,
    val summaryText: String = "",
    val completedAt: Long = System.currentTimeMillis(),
    val epochDay: Long
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val category: String = "Morning",
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatDaysCsv: String = "2,3,4,5,6",
    val soundType: String = "SYSTEM_CHIME",
    val vibrate: Boolean = true,
    val isEnabled: Boolean = true,
    val lastTriggeredAt: Long = 0L,
    val sourceType: String = "CUSTOM", // CUSTOM, HABIT, TRAINING, TASK, EVENT
    val sourceId: Long = 0L,
    val oneTimeEpochMs: Long = 0L
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val type: String = "INFO", // INFO, HABIT, TASK, EVENT, ALARM, SLEEP, GOAL, WALLET
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(tableName = "sleep_schedules")
data class SleepScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String = "Night Sleep Schedule",
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 0,
    val wakeHour: Int = 6,
    val wakeMinute: Int = 0,
    val repeatDaysCsv: String = "1,2,3,4,5,6,7",
    val isEnabled: Boolean = true,
    val advanceReminderMinutes: Int = 30,
    val bedtimeSoundType: String = "SOFT_BELL",
    val wakeSoundType: String = "RISE_TONE",
    val wakeVolume: Float = 0.85f,
    val vibrate: Boolean = true,
    val snoozeDurationMinutes: Int = 10,
    val sleepGoalMinutes: Int = 480,
    val autoDndInSleepMode: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sleep_records")
data class SleepRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Long,
    val scheduleId: Long = 0L,
    val sleepModeActivatedAt: Long = 0L,
    val estimatedSleepStartAt: Long = 0L,
    val wakeUpAt: Long = 0L,
    val estimatedDurationMinutes: Int = 0,
    val goalMinutes: Int = 480,
    val isManualEdit: Boolean = false,
    val notes: String = "",
    val status: String = "COMPLETED" // ACTIVE, COMPLETED
)

// ---- Part 4: Countdowns, Personal Goals, Savings Goals ----

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Personal Events", // Personal Events, Important Dates, School Events, Birthdays, Holidays, Goals, Custom
    val targetEpochMs: Long,
    val hasTargetTime: Boolean = false,
    val iconKey: String = "event",
    val customImagePath: String = "",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "personal_goals")
data class PersonalGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val targetEpochDay: Long = 0L,
    val progressType: String = "PERCENT", // PERCENT, MEASURE, MILESTONES
    val currentValue: Float = 0f,
    val targetValue: Float = 100f,
    val unitLabel: String = "%",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goal_milestones")
data class GoalMilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
    val completedAt: Long? = null
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val currencyCode: String = "PHP",
    val targetAmountMinor: Long,
    val currentAmountMinor: Long = 0L,
    val targetEpochDay: Long = 0L,
    val iconKey: String = "savings",
    val customImagePath: String = "",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "savings_contributions")
data class SavingsContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val savingsGoalId: Long,
    val type: String = "CONTRIBUTION", // CONTRIBUTION, WITHDRAWAL, CORRECTION
    val amountMinor: Long, // positive for CONTRIBUTION, positive magnitudes for WITHDRAWAL, signed delta for CORRECTION
    val dateEpochMs: Long = System.currentTimeMillis(),
    val description: String = "",
    val linkedWalletId: Long = 0L,
    val linkedWalletTxId: Long = 0L,
    val requestToken: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

// ---- Part 5: Manual Wallet Tracker & Multi-Currency ----

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val currencyCode: String = "PHP",
    val startingBalanceMinor: Long = 0L,
    val description: String = "",
    val iconKey: String = "wallet",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallet_transactions")
data class WalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val walletId: Long,
    val type: String, // INCOME, EXPENSE, TRANSFER_OUT, TRANSFER_IN
    val amountMinor: Long, // always positive; direction determined by `type`
    val category: String,
    val dateEpochMs: Long = System.currentTimeMillis(),
    val description: String = "",
    val transferGroupId: String = "",
    val counterpartyWalletId: Long = 0L,
    val exchangeRateText: String = "",
    val requestToken: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallet_categories")
data class WalletCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String, // INCOME, EXPENSE
    val isDefault: Boolean = false
)

@Entity(tableName = "exchange_rate_entries")
data class ExchangeRateEntryEntity(
    @PrimaryKey val pairKey: String, // e.g. "USD_PHP"
    val fromCode: String,
    val toCode: String,
    val rateText: String,
    val isManual: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)
