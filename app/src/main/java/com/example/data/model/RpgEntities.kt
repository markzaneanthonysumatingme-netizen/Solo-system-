package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val category: String = "General",
    val schedule: String = "DAILY", // DAILY, WEEKLY, CUSTOM
    val difficulty: String = "NORMAL",
    val attributeCode: String = "DISC",
    val reminderHour: Int = -1,
    val expReward: Int = 45,
    val goldReward: Int = 15,
    val durationMinutes: Int = 0,
    val isPaused: Boolean = false,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalCompletions: Int = 0,
    val lastCompletedEpochDay: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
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
    val reminderHour: Int = -1,
    val isRepeating: Boolean = false,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val expReward: Int = 40,
    val goldReward: Int = 15,
    val attributeCode: String = "DISC",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

@Entity(tableName = "training_routines")
data class TrainingRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = "STRENGTH", // STRENGTH, MOBILITY, FITNESS, SKILL
    val exercisesText: String = "",
    val sets: Int = 3,
    val reps: Int = 12,
    val durationMinutes: Int = 20,
    val restSeconds: Int = 60,
    val scheduleDays: String = "Mon, Wed, Fri",
    val attributeCode: String = "STR",
    val expReward: Int = 80,
    val goldReward: Int = 30,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "training_logs")
data class TrainingLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val routineId: Long,
    val routineName: String,
    val category: String,
    val durationMinutes: Int,
    val expEarned: Int,
    val goldEarned: Int,
    val completedAt: Long = System.currentTimeMillis(),
    val epochDay: Long
)

@Entity(tableName = "skill_unlocks")
data class SkillUnlockEntity(
    @PrimaryKey val skillId: String,
    val level: Int = 0,
    val unlockedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dungeon_progress")
data class DungeonProgressEntity(
    @PrimaryKey val dungeonId: String,
    val currentStage: Int = 0,
    val completedCount: Int = 0,
    val lastClearedAt: Long = 0L
)

@Entity(tableName = "boss_progress")
data class BossProgressEntity(
    @PrimaryKey val bossId: String,
    val currentProgress: Int = 0,
    val defeatedCount: Int = 0,
    val lastDefeatedAt: Long = 0L
)

@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
    @PrimaryKey val itemId: String,
    val quantity: Int = 0,
    val isEquipped: Boolean = false,
    val discoveredAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shadow_unlocks")
data class ShadowUnlockEntity(
    @PrimaryKey val shadowId: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long = 0L
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val category: String = "Morning",
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatDaysCsv: String = "1,2,3,4,5", // Calendar day codes or labels
    val soundType: String = "CHIME",
    val vibrate: Boolean = true,
    val isEnabled: Boolean = true,
    val lastTriggeredAt: Long = 0L
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val type: String = "INFO", // QUEST, EXP, LEVEL, ITEM, DUNGEON, EVOLUTION, ALARM, ACHIEVEMENT
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
