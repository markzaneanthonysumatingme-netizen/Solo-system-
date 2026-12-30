package com.example.util

import androidx.room.withTransaction
import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.CountdownEntity
import com.example.data.model.CustomThemeEntity
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline JSON Backup & Restore for THE SYSTEM 4.0.
 * Backward-compatible with legacy v2 backups (imports useful profile, habits, tasks,
 * sleep, training, and alarms while cleanly ignoring obsolete RPG fields).
 */
object BackupManager {

    const val BACKUP_VERSION = 3
    val SUPPORTED_VERSIONS = setOf(2, 3)
    val FORBIDDEN_PROFILE_KEYS = setOf(
        "passcodeHash",
        "passcodeSalt",
        "passcodeEnabled",
        "isSessionLocked"
    )
    private val KNOWN_ARRAY_SECTIONS = listOf(
        "customThemes",
        "habits",
        "habitLogs",
        "tasks",
        "quests",
        "plannerEvents",
        "focusSessions",
        "trainingRoutines",
        "trainingLogs",
        "alarms",
        "sleepSchedules",
        "sleepRecords",
        "countdowns",
        "personalGoals",
        "goalMilestones",
        "savingsGoals",
        "savingsContributions",
        "wallets",
        "walletTransactions",
        "walletCategories"
    )

    data class BackupPreviewInfo(
        val version: Int,
        val exportedAtMs: Long,
        val profileName: String,
        val sectionCounts: Map<String, Int>,
        val totalRecords: Int,
        val charLength: Int,
        val utf8Bytes: Int,
        val missingImportedSoundCount: Int = 0
    )

    sealed interface BackupValidationResult {
        data class Valid(val info: BackupPreviewInfo) : BackupValidationResult
        data class Invalid(val reason: String) : BackupValidationResult
    }

    data class CloudRestoreResult(
        val success: Boolean,
        val fallbackSoundCount: Int = 0,
        val errorMessage: String? = null
    )

    data class SanitizedSoundResult(
        val sanitizedJson: String,
        val fallbackCount: Int
    )

    data class SyncEnvelopeMeta(
        val revision: Long,
        val updatedAtMs: Long,
        val originSession: String,
        val ownerUid: String
    )

    fun extractSyncMeta(jsonText: String): SyncEnvelopeMeta? {
        return try {
            val root = JSONObject(jsonText)
            val meta = root.optJSONObject("syncMeta") ?: return null
            SyncEnvelopeMeta(
                revision = meta.optLong("revision", 0L).coerceAtLeast(0L),
                updatedAtMs = meta.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                originSession = meta.optString("originSession", ""),
                ownerUid = meta.optString("ownerUid", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun enrichWithSyncEnvelope(
        baseCompactJson: String,
        meta: SyncEnvelopeMeta,
        avatarBase64: String? = null,
        hasCustomAvatar: Boolean = false,
        avatarRemoved: Boolean = false,
        portableSettings: JSONObject? = null
    ): String {
        val root = JSONObject(baseCompactJson)
        root.put(
            "syncMeta",
            JSONObject().apply {
                put("revision", meta.revision)
                put("updatedAtMs", meta.updatedAtMs)
                put("originSession", meta.originSession)
                put("ownerUid", meta.ownerUid)
            }
        )
        if (hasCustomAvatar && !avatarBase64.isNullOrBlank()) {
            root.put("syncAvatarBase64", avatarBase64)
        } else if (avatarRemoved) {
            root.put("syncAvatarRemoved", true)
        }
        if (portableSettings != null) {
            root.put("portableSettings", portableSettings)
        }
        return root.toString()
    }

    suspend fun exportToJson(db: SoloSystemDatabase, pretty: Boolean = true): String {
        val root = JSONObject()
        root.put("backupVersion", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        db.userProfileDao().getProfileOnce()?.let { p ->
            root.put("profile", JSONObject().apply {
                put("name", p.name)
                put("username", p.username)
                put("email", p.email)
                put("avatarIndex", p.avatarIndex)
                put("appearanceMode", p.appearanceMode)
                put("autoSwitchEnabled", p.autoSwitchEnabled)
                put("lightStartHour", p.lightStartHour)
                put("lightStartMinute", p.lightStartMinute)
                put("lightEndHour", p.lightEndHour)
                put("lightEndMinute", p.lightEndMinute)
                put("accentPreset", p.accentPreset)
                put("customAccentArgb", p.customAccentArgb)
                put("backgroundPreset", p.backgroundPreset)
                put("lightBackgroundPreset", p.lightBackgroundPreset)
                put("glassStyle", p.glassStyle)
                put("activeThemePreset", p.activeThemePreset)
                put("activeCustomThemeId", p.activeCustomThemeId)
                put("preferredCurrencyCode", p.preferredCurrencyCode)
                put("dailyFocusTargetMinutes", p.dailyFocusTargetMinutes)
                put("streakDays", p.streakDays)
                put("bestStreakDays", p.bestStreakDays)
                put("totalFocusMinutes", p.totalFocusMinutes)
                put("soundEnabled", p.soundEnabled)
                put("musicEnabled", p.musicEnabled)
                put("masterVolume", p.masterVolume.toDouble())
                put("sfxVolume", p.sfxVolume.toDouble())
                put("musicVolume", p.musicVolume.toDouble())
                put("isMuted", p.isMuted)
                put("musicMood", p.musicMood)
                put("reminderHour", p.reminderHour)
                put("reminderMinute", p.reminderMinute)
                put("showPinnedCountdown", p.showPinnedCountdown)
                put("showActiveGoal", p.showActiveGoal)
                put("showActiveSavings", p.showActiveSavings)
                put("showSleepSummary", p.showSleepSummary)
                put("showWeeklyProgress", p.showWeeklyProgress)
                put("showUpcomingTasks", p.showUpcomingTasks)
                put("showDailySchedule", p.showDailySchedule)
                put("showImportantReminders", p.showImportantReminders)
            })
        }

        root.put("customThemes", JSONArray().apply {
            db.customThemeDao().getAllOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("mainBackground", t.mainBackground)
                    put("secondaryBackground", t.secondaryBackground)
                    put("surface", t.surface)
                    put("primaryText", t.primaryText)
                    put("secondaryText", t.secondaryText)
                    put("accent", t.accent)
                    put("buttonColor", t.buttonColor)
                    put("navBackground", t.navBackground)
                    put("navActiveIndicator", t.navActiveIndicator)
                    put("borderDivider", t.borderDivider)
                    put("progressIndicator", t.progressIndicator)
                    put("interactiveControl", t.interactiveControl)
                })
            }
        })

        root.put("habits", JSONArray().apply {
            db.habitDao().getAllOnce().forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("name", h.name)
                    put("description", h.description)
                    put("category", h.category)
                    put("schedule", h.schedule)
                    put("reminderHour", h.reminderHour)
                    put("reminderMinute", h.reminderMinute)
                    put("reminderEnabled", h.reminderEnabled)
                    put("alarmSoundType", h.alarmSoundType)
                    put("durationMinutes", h.durationMinutes)
                    put("isPaused", h.isPaused)
                    put("currentStreak", h.currentStreak)
                    put("longestStreak", h.longestStreak)
                    put("totalCompletions", h.totalCompletions)
                    put("lastCompletedEpochDay", h.lastCompletedEpochDay)
                    put("habitType", h.habitType)
                    put("goalType", h.goalType)
                    put("targetValue", h.targetValue)
                    put("unitLabel", h.unitLabel)
                    put("repeatDaysCsv", h.repeatDaysCsv)
                    put("intervalDays", h.intervalDays)
                    put("timeOfDay", h.timeOfDay)
                    put("accentColorHex", h.accentColorHex)
                })
            }
        })

        root.put("habitLogs", JSONArray().apply {
            db.habitLogDao().getAllOnce().forEach { l ->
                put(JSONObject().apply {
                    put("habitId", l.habitId)
                    put("epochDay", l.epochDay)
                    put("completedAt", l.completedAt)
                })
            }
        })

        root.put("tasks", JSONArray().apply {
            db.taskDao().getAllOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("description", t.description)
                    put("category", t.category)
                    put("priority", t.priority)
                    put("dueEpochDay", t.dueEpochDay)
                    put("reminderEnabled", t.reminderEnabled)
                    put("reminderHour", t.reminderHour)
                    put("reminderMinute", t.reminderMinute)
                    put("isRepeating", t.isRepeating)
                    put("isCompleted", t.isCompleted)
                    put("isArchived", t.isArchived)
                    put("completedAt", t.completedAt ?: 0L)
                })
            }
        })

        root.put("plannerEvents", JSONArray().apply {
            db.plannerEventDao().getAllOnce().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("description", e.description)
                    put("category", e.category)
                    put("epochDay", e.epochDay)
                    put("startHour", e.startHour)
                    put("startMinute", e.startMinute)
                    put("endHour", e.endHour)
                    put("endMinute", e.endMinute)
                    put("isAllDay", e.isAllDay)
                    put("isCompleted", e.isCompleted)
                    put("reminderEnabled", e.reminderEnabled)
                    put("reminderMinutesBefore", e.reminderMinutesBefore)
                })
            }
        })

        root.put("focusSessions", JSONArray().apply {
            db.focusSessionDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("label", s.label)
                    put("modeName", s.modeName)
                    put("plannedMinutes", s.plannedMinutes)
                    put("completedMinutes", s.completedMinutes)
                    put("startedAt", s.startedAt)
                    put("completedAt", s.completedAt)
                    put("epochDay", s.epochDay)
                })
            }
        })

        root.put("trainingRoutines", JSONArray().apply {
            db.trainingRoutineDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("category", r.category)
                    put("exercisesText", r.exercisesText)
                    put("exercisesJson", r.exercisesJson)
                    put("sets", r.sets)
                    put("reps", r.reps)
                    put("durationMinutes", r.durationMinutes)
                    put("restSeconds", r.restSeconds)
                    put("scheduleDays", r.scheduleDays)
                    put("scheduleDaysCsv", r.scheduleDaysCsv)
                    put("reminderEnabled", r.reminderEnabled)
                    put("reminderHour", r.reminderHour)
                    put("reminderMinute", r.reminderMinute)
                    put("alarmSoundType", r.alarmSoundType)
                    put("notes", r.notes)
                })
            }
        })

        root.put("trainingLogs", JSONArray().apply {
            db.trainingLogDao().getAllOnce().forEach { l ->
                put(JSONObject().apply {
                    put("routineId", l.routineId)
                    put("routineName", l.routineName)
                    put("category", l.category)
                    put("durationMinutes", l.durationMinutes)
                    put("totalSetsCompleted", l.totalSetsCompleted)
                    put("totalVolume", l.totalVolume.toDouble())
                    put("summaryText", l.summaryText)
                    put("completedAt", l.completedAt)
                    put("epochDay", l.epochDay)
                })
            }
        })

        root.put("alarms", JSONArray().apply {
            db.alarmDao().getAllOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("label", a.label)
                    put("category", a.category)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("repeatDaysCsv", a.repeatDaysCsv)
                    put("soundType", a.soundType)
                    put("vibrate", a.vibrate)
                    put("isEnabled", a.isEnabled)
                    put("sourceType", a.sourceType)
                    put("sourceId", a.sourceId)
                    put("oneTimeEpochMs", a.oneTimeEpochMs)
                })
            }
        })

        root.put("sleepSchedules", JSONArray().apply {
            db.sleepScheduleDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("bedtimeHour", s.bedtimeHour)
                    put("bedtimeMinute", s.bedtimeMinute)
                    put("wakeHour", s.wakeHour)
                    put("wakeMinute", s.wakeMinute)
                    put("repeatDaysCsv", s.repeatDaysCsv)
                    put("isEnabled", s.isEnabled)
                    put("advanceReminderMinutes", s.advanceReminderMinutes)
                    put("bedtimeSoundType", s.bedtimeSoundType)
                    put("wakeSoundType", s.wakeSoundType)
                    put("wakeVolume", s.wakeVolume.toDouble())
                    put("vibrate", s.vibrate)
                    put("snoozeDurationMinutes", s.snoozeDurationMinutes)
                    put("sleepGoalMinutes", s.sleepGoalMinutes)
                    put("autoDndInSleepMode", s.autoDndInSleepMode)
                })
            }
        })

        root.put("sleepRecords", JSONArray().apply {
            db.sleepRecordDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("epochDay", r.epochDay)
                    put("scheduleId", r.scheduleId)
                    put("sleepModeActivatedAt", r.sleepModeActivatedAt)
                    put("estimatedSleepStartAt", r.estimatedSleepStartAt)
                    put("wakeUpAt", r.wakeUpAt)
                    put("estimatedDurationMinutes", r.estimatedDurationMinutes)
                    put("goalMinutes", r.goalMinutes)
                    put("isManualEdit", r.isManualEdit)
                    put("notes", r.notes)
                    put("status", r.status)
                })
            }
        })

        root.put("countdowns", JSONArray().apply {
            db.countdownDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("title", c.title)
                    put("description", c.description)
                    put("category", c.category)
                    put("targetEpochMs", c.targetEpochMs)
                    put("hasTargetTime", c.hasTargetTime)
                    put("iconKey", c.iconKey)
                    put("isPinned", c.isPinned)
                    put("isArchived", c.isArchived)
                })
            }
        })

        root.put("personalGoals", JSONArray().apply {
            db.personalGoalDao().getAllOnce().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("title", g.title)
                    put("description", g.description)
                    put("targetEpochDay", g.targetEpochDay)
                    put("progressType", g.progressType)
                    put("currentValue", g.currentValue.toDouble())
                    put("targetValue", g.targetValue.toDouble())
                    put("unitLabel", g.unitLabel)
                    put("isCompleted", g.isCompleted)
                    put("completedAt", g.completedAt ?: 0L)
                    put("isArchived", g.isArchived)
                })
            }
        })

        root.put("goalMilestones", JSONArray().apply {
            db.goalMilestoneDao().getAllOnce().forEach { m ->
                put(JSONObject().apply {
                    put("goalId", m.goalId)
                    put("title", m.title)
                    put("isCompleted", m.isCompleted)
                    put("sortOrder", m.sortOrder)
                })
            }
        })

        root.put("savingsGoals", JSONArray().apply {
            db.savingsGoalDao().getAllOnce().forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("description", g.description)
                    put("currencyCode", g.currencyCode)
                    put("targetAmountMinor", g.targetAmountMinor)
                    put("currentAmountMinor", g.currentAmountMinor)
                    put("targetEpochDay", g.targetEpochDay)
                    put("iconKey", g.iconKey)
                    put("isCompleted", g.isCompleted)
                    put("isArchived", g.isArchived)
                })
            }
        })

        root.put("savingsContributions", JSONArray().apply {
            db.savingsContributionDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("savingsGoalId", c.savingsGoalId)
                    put("type", c.type)
                    put("amountMinor", c.amountMinor)
                    put("dateEpochMs", c.dateEpochMs)
                    put("description", c.description)
                    put("linkedWalletId", c.linkedWalletId)
                    put("linkedWalletTxId", c.linkedWalletTxId)
                    put("requestToken", c.requestToken)
                })
            }
        })

        root.put("wallets", JSONArray().apply {
            db.walletDao().getAllOnce().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("name", w.name)
                    put("currencyCode", w.currencyCode)
                    put("startingBalanceMinor", w.startingBalanceMinor)
                    put("description", w.description)
                    put("iconKey", w.iconKey)
                    put("isArchived", w.isArchived)
                })
            }
        })

        root.put("walletTransactions", JSONArray().apply {
            db.walletTransactionDao().getAllOnce().forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id)
                    put("walletId", tx.walletId)
                    put("type", tx.type)
                    put("amountMinor", tx.amountMinor)
                    put("category", tx.category)
                    put("dateEpochMs", tx.dateEpochMs)
                    put("description", tx.description)
                    put("transferGroupId", tx.transferGroupId)
                    put("counterpartyWalletId", tx.counterpartyWalletId)
                    put("exchangeRateText", tx.exchangeRateText)
                    put("requestToken", tx.requestToken)
                })
            }
        })

        root.put("walletCategories", JSONArray().apply {
            db.walletCategoryDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("name", c.name)
                    put("type", c.type)
                    put("isDefault", c.isDefault)
                })
            }
        })

        return if (pretty) root.toString(2) else root.toString()
    }

    /**
     * Lightweight validator and preview metadata parser for cloud backup JSON.
     * Enforces supported backupVersion, valid top-level section types, and strictly rejects
     * any restricted passcode or lock state fields in profile/player.
     */
    fun readBackupInfo(
        jsonText: String,
        availableImportedSoundIds: Set<String> = emptySet()
    ): BackupValidationResult {
        if (jsonText.isBlank()) {
            return BackupValidationResult.Invalid("Backup data is empty.")
        }
        val trimmed = jsonText.trim()
        if (!trimmed.startsWith("{")) {
            return BackupValidationResult.Invalid("Backup data must be a valid JSON object.")
        }

        val root = try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            return BackupValidationResult.Invalid("Backup JSON could not be parsed.")
        }

        if (!root.has("backupVersion")) {
            return BackupValidationResult.Invalid("Backup is missing required backupVersion field.")
        }
        val rawVersion = root.opt("backupVersion")
        val version = when (rawVersion) {
            is Int -> rawVersion
            is Long -> if (rawVersion in Int.MIN_VALUE..Int.MAX_VALUE) rawVersion.toInt() else -1
            else -> -1
        }
        if (version !in SUPPORTED_VERSIONS) {
            return BackupValidationResult.Invalid("Unsupported backup version ($rawVersion).")
        }

        val hasProfile = root.has("profile")
        val hasPlayer = root.has("player")
        if (hasProfile && root.opt("profile") !is JSONObject) {
            return BackupValidationResult.Invalid("Backup 'profile' section has an invalid format.")
        }
        if (hasPlayer && root.opt("player") !is JSONObject) {
            return BackupValidationResult.Invalid("Backup 'player' section has an invalid format.")
        }
        val pObj = root.optJSONObject("profile") ?: root.optJSONObject("player")
            ?: return BackupValidationResult.Invalid("Backup is missing profile data.")

        val foundForbidden = FORBIDDEN_PROFILE_KEYS.firstOrNull { key ->
            root.optJSONObject("profile")?.has(key) == true ||
                root.optJSONObject("player")?.has(key) == true
        }
        if (foundForbidden != null) {
            return BackupValidationResult.Invalid(
                "Cloud restore blocked: backup contains restricted local security field ($foundForbidden)."
            )
        }

        val exportedAtMs = if (root.has("exportedAt")) {
            val rawExp = root.opt("exportedAt")
            if (rawExp !is Number) {
                return BackupValidationResult.Invalid("Backup 'exportedAt' timestamp has an invalid type.")
            }
            rawExp.toLong().coerceAtLeast(0L)
        } else {
            0L
        }

        val sectionCounts = linkedMapOf<String, Int>()
        var totalRecords = 0
        for (section in KNOWN_ARRAY_SECTIONS) {
            if (!root.has(section) || root.isNull(section)) continue
            val value = root.opt(section)
            if (value !is JSONArray) {
                return BackupValidationResult.Invalid("Backup section '$section' has an invalid type.")
            }
            sectionCounts[section] = value.length()
            totalRecords += value.length()
        }

        val missingSoundCount = countMissingImportedSounds(root, availableImportedSoundIds)

        return BackupValidationResult.Valid(
            BackupPreviewInfo(
                version = version,
                exportedAtMs = exportedAtMs,
                profileName = pObj.optString("name", "User").ifBlank { "User" },
                sectionCounts = sectionCounts,
                totalRecords = totalRecords,
                charLength = jsonText.length,
                utf8Bytes = jsonText.toByteArray(Charsets.UTF_8).size,
                missingImportedSoundCount = missingSoundCount
            )
        )
    }

    /**
     * Replaces references to imported:<id> sounds that do not exist on this device
     * with safe built-in defaults so restored alarms/reminders always play cleanly.
     */
    fun sanitizeMissingImportedSounds(
        jsonText: String,
        availableImportedSoundIds: Set<String>
    ): SanitizedSoundResult {
        val root = JSONObject(jsonText)
        var fallbackCount = 0

        fun sanitizeArrayField(arrayKey: String, fieldKey: String, fallbackValue: String) {
            val arr = root.optJSONArray(arrayKey) ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val current = obj.optString(fieldKey, "")
                if (isMissingImportedSound(current, availableImportedSoundIds)) {
                    obj.put(fieldKey, fallbackValue)
                    fallbackCount++
                }
            }
        }

        sanitizeArrayField("alarms", "soundType", "SYSTEM_CHIME")
        sanitizeArrayField("habits", "alarmSoundType", "SOFT_BELL")
        sanitizeArrayField("trainingRoutines", "alarmSoundType", "SYSTEM_CHIME")
        sanitizeArrayField("sleepSchedules", "bedtimeSoundType", "SOFT_BELL")
        sanitizeArrayField("sleepSchedules", "wakeSoundType", "RISE_TONE")

        return SanitizedSoundResult(
            sanitizedJson = root.toString(),
            fallbackCount = fallbackCount
        )
    }

    private fun countMissingImportedSounds(
        root: JSONObject,
        availableImportedSoundIds: Set<String>
    ): Int {
        var count = 0
        fun scan(arrayKey: String, fieldKey: String) {
            val arr = root.optJSONArray(arrayKey) ?: return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (isMissingImportedSound(obj.optString(fieldKey, ""), availableImportedSoundIds)) {
                    count++
                }
            }
        }
        scan("alarms", "soundType")
        scan("habits", "alarmSoundType")
        scan("trainingRoutines", "alarmSoundType")
        scan("sleepSchedules", "bedtimeSoundType")
        scan("sleepSchedules", "wakeSoundType")
        return count
    }

    private fun isMissingImportedSound(soundRef: String, availableIds: Set<String>): Boolean {
        if (!soundRef.startsWith("imported:")) return false
        val rawId = soundRef.removePrefix("imported:")
        return rawId.isBlank() || !availableIds.contains(rawId)
    }

    /**
     * Validates and restores a cloud backup snapshot without altering manual JSON import behavior.
     * Rejects forbidden passcode fields and safely falls back missing imported sound references.
     */
    suspend fun importFromCloudJson(
        db: SoloSystemDatabase,
        jsonText: String,
        availableImportedSoundIds: Set<String>
    ): CloudRestoreResult {
        val validation = readBackupInfo(jsonText, availableImportedSoundIds)
        if (validation is BackupValidationResult.Invalid) {
            return CloudRestoreResult(success = false, errorMessage = validation.reason)
        }
        val sanitized = try {
            sanitizeMissingImportedSounds(jsonText, availableImportedSoundIds)
        } catch (_: Exception) {
            return CloudRestoreResult(success = false, errorMessage = "Failed to prepare cloud backup for restore.")
        }
        val imported = importFromJson(db, sanitized.sanitizedJson)
        return if (imported) {
            CloudRestoreResult(success = true, fallbackSoundCount = sanitized.fallbackCount)
        } else {
            CloudRestoreResult(success = false, errorMessage = "Could not restore backup data. Local data was kept unchanged.")
        }
    }

    suspend fun importFromJson(db: SoloSystemDatabase, jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            val pObj = root.optJSONObject("profile") ?: root.optJSONObject("player") ?: return false

            db.withTransaction {
                val existing = db.userProfileDao().getProfileOnce() ?: UserProfileEntity()
                db.userProfileDao().upsert(
                    existing.copy(
                        name = pObj.optString("name", existing.name).ifBlank { existing.name },
                        username = pObj.optString("username", existing.username),
                        email = pObj.optString("email", existing.email),
                        avatarIndex = pObj.optInt("avatarIndex", existing.avatarIndex),
                        appearanceMode = pObj.optString("appearanceMode", existing.appearanceMode),
                        autoSwitchEnabled = pObj.optBoolean("autoSwitchEnabled", existing.autoSwitchEnabled),
                        lightStartHour = pObj.optInt("lightStartHour", existing.lightStartHour),
                        lightStartMinute = pObj.optInt("lightStartMinute", existing.lightStartMinute),
                        lightEndHour = pObj.optInt("lightEndHour", existing.lightEndHour),
                        lightEndMinute = pObj.optInt("lightEndMinute", existing.lightEndMinute),
                        accentPreset = pObj.optString("accentPreset", existing.accentPreset),
                        customAccentArgb = pObj.optLong("customAccentArgb", existing.customAccentArgb),
                        backgroundPreset = pObj.optString("backgroundPreset", existing.backgroundPreset),
                        lightBackgroundPreset = pObj.optString("lightBackgroundPreset", existing.lightBackgroundPreset),
                        glassStyle = pObj.optString("glassStyle", existing.glassStyle),
                        activeThemePreset = pObj.optString("activeThemePreset", existing.activeThemePreset),
                        activeCustomThemeId = pObj.optLong("activeCustomThemeId", existing.activeCustomThemeId),
                        preferredCurrencyCode = pObj.optString("preferredCurrencyCode", existing.preferredCurrencyCode),
                        dailyFocusTargetMinutes = pObj.optInt("dailyFocusTargetMinutes", existing.dailyFocusTargetMinutes),
                        streakDays = pObj.optInt("streakDays", existing.streakDays),
                        bestStreakDays = pObj.optInt("bestStreakDays", existing.bestStreakDays),
                        totalFocusMinutes = pObj.optInt("totalFocusMinutes", existing.totalFocusMinutes),
                        soundEnabled = pObj.optBoolean("soundEnabled", existing.soundEnabled),
                        musicEnabled = pObj.optBoolean("musicEnabled", existing.musicEnabled),
                        masterVolume = pObj.optDouble("masterVolume", existing.masterVolume.toDouble()).toFloat(),
                        sfxVolume = pObj.optDouble("sfxVolume", existing.sfxVolume.toDouble()).toFloat(),
                        musicVolume = pObj.optDouble("musicVolume", existing.musicVolume.toDouble()).toFloat(),
                        isMuted = pObj.optBoolean("isMuted", existing.isMuted),
                        musicMood = pObj.optString("musicMood", existing.musicMood).let { if (it == "DUNGEON") "CALM" else it },
                        reminderHour = pObj.optInt("reminderHour", existing.reminderHour),
                        reminderMinute = pObj.optInt("reminderMinute", existing.reminderMinute),
                        showPinnedCountdown = pObj.optBoolean("showPinnedCountdown", existing.showPinnedCountdown),
                        showActiveGoal = pObj.optBoolean("showActiveGoal", existing.showActiveGoal),
                        showActiveSavings = pObj.optBoolean("showActiveSavings", existing.showActiveSavings),
                        showSleepSummary = pObj.optBoolean("showSleepSummary", existing.showSleepSummary),
                        showWeeklyProgress = pObj.optBoolean("showWeeklyProgress", existing.showWeeklyProgress),
                        showUpcomingTasks = pObj.optBoolean("showUpcomingTasks", existing.showUpcomingTasks),
                        showDailySchedule = pObj.optBoolean("showDailySchedule", existing.showDailySchedule),
                        showImportantReminders = pObj.optBoolean("showImportantReminders", existing.showImportantReminders)
                    )
                )

                root.optJSONArray("customThemes")?.let { arr ->
                    db.customThemeDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.customThemeDao().insert(
                            CustomThemeEntity(
                                id = o.optLong("id", 0L),
                                name = o.optString("name", "Custom Theme"),
                                mainBackground = o.optLong("mainBackground", 0xFF0C0D10L),
                                secondaryBackground = o.optLong("secondaryBackground", 0xFF111317L),
                                surface = o.optLong("surface", 0xFF15171CL),
                                primaryText = o.optLong("primaryText", 0xFFF4F5F7L),
                                secondaryText = o.optLong("secondaryText", 0xFF9AA3B2L),
                                accent = o.optLong("accent", 0xFF3B82F6L),
                                buttonColor = o.optLong("buttonColor", 0xFF3B82F6L),
                                navBackground = o.optLong("navBackground", 0xFF121419L),
                                navActiveIndicator = o.optLong("navActiveIndicator", 0xFF1E2B44L),
                                borderDivider = o.optLong("borderDivider", 0xFF252932L),
                                progressIndicator = o.optLong("progressIndicator", 0xFF3B82F6L),
                                interactiveControl = o.optLong("interactiveControl", 0xFF3B82F6L)
                            )
                        )
                    }
                }

                root.optJSONArray("habits")?.let { arr ->
                    db.habitDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.habitDao().insert(
                            HabitEntity(
                                id = o.optLong("id", 0L),
                                name = o.getString("name"),
                                description = o.optString("description", ""),
                                category = o.optString("category", "General"),
                                schedule = o.optString("schedule", "DAILY"),
                                reminderHour = o.optInt("reminderHour", 8),
                                reminderMinute = o.optInt("reminderMinute", 0),
                                reminderEnabled = o.optBoolean("reminderEnabled", false),
                                alarmSoundType = o.optString("alarmSoundType", "SOFT_BELL"),
                                durationMinutes = o.optInt("durationMinutes", 0),
                                isPaused = o.optBoolean("isPaused", false),
                                currentStreak = o.optInt("currentStreak", 0),
                                longestStreak = o.optInt("longestStreak", 0),
                                totalCompletions = o.optInt("totalCompletions", 0),
                                lastCompletedEpochDay = o.optLong("lastCompletedEpochDay", 0L),
                                habitType = o.optString("habitType", "BUILD"),
                                goalType = o.optString("goalType", "CHECK"),
                                targetValue = o.optInt("targetValue", 1),
                                unitLabel = o.optString("unitLabel", "times"),
                                repeatDaysCsv = o.optString("repeatDaysCsv", "1,2,3,4,5,6,7"),
                                intervalDays = o.optInt("intervalDays", 1),
                                timeOfDay = o.optString("timeOfDay", "ANYTIME"),
                                accentColorHex = o.optLong("accentColorHex", 0xFF3B82F6L)
                            )
                        )
                    }
                }

                root.optJSONArray("habitLogs")?.let { arr ->
                    db.habitLogDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.habitLogDao().insert(
                            HabitLogEntity(
                                habitId = o.optLong("habitId", 0L),
                                epochDay = o.optLong("epochDay", 0L),
                                completedAt = o.optLong("completedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                root.optJSONArray("tasks")?.let { arr ->
                    db.taskDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val legacyRemHour = o.optInt("reminderHour", -1)
                        val remEnabled = if (o.has("reminderEnabled")) o.optBoolean("reminderEnabled", false) else legacyRemHour >= 0
                        db.taskDao().insert(
                            TaskEntity(
                                id = o.optLong("id", 0L),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                category = o.optString("category", "Personal"),
                                priority = o.optString("priority", "NORMAL"),
                                dueEpochDay = o.optLong("dueEpochDay", 0L),
                                reminderEnabled = remEnabled,
                                reminderHour = if (legacyRemHour >= 0) legacyRemHour else 9,
                                reminderMinute = o.optInt("reminderMinute", 0),
                                isRepeating = o.optBoolean("isRepeating", false),
                                isCompleted = o.optBoolean("isCompleted", false),
                                isArchived = o.optBoolean("isArchived", false),
                                completedAt = o.optLong("completedAt", 0L).takeIf { it > 0L }
                            )
                        )
                    }
                }

                // Import non-recovery legacy quests as tasks if present
                root.optJSONArray("quests")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        if (o.optString("category") != "RECOVERY") {
                            db.taskDao().insert(
                                TaskEntity(
                                    title = o.optString("title", "Task"),
                                    description = o.optString("description", ""),
                                    category = "Personal",
                                    dueEpochDay = o.optLong("dueEpochDay", 0L),
                                    isCompleted = o.optBoolean("isCompleted", false)
                                )
                            )
                        }
                    }
                }

                root.optJSONArray("plannerEvents")?.let { arr ->
                    db.plannerEventDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.plannerEventDao().insert(
                            PlannerEventEntity(
                                id = o.optLong("id", 0L),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                category = o.optString("category", "Personal"),
                                epochDay = o.optLong("epochDay", DateTimeUtils.localEpochDay()),
                                startHour = o.optInt("startHour", 9),
                                startMinute = o.optInt("startMinute", 0),
                                endHour = o.optInt("endHour", 10),
                                endMinute = o.optInt("endMinute", 0),
                                isAllDay = o.optBoolean("isAllDay", false),
                                isCompleted = o.optBoolean("isCompleted", false),
                                reminderEnabled = o.optBoolean("reminderEnabled", false),
                                reminderMinutesBefore = o.optInt("reminderMinutesBefore", 15)
                            )
                        )
                    }
                }

                root.optJSONArray("focusSessions")?.let { arr ->
                    db.focusSessionDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.focusSessionDao().insert(
                            FocusSessionEntity(
                                label = o.optString("label", "Focus Session"),
                                modeName = o.optString("modeName", "POMODORO"),
                                plannedMinutes = o.optInt("plannedMinutes", 25),
                                completedMinutes = o.optInt("completedMinutes", 25),
                                startedAt = o.optLong("startedAt", System.currentTimeMillis()),
                                completedAt = o.optLong("completedAt", System.currentTimeMillis()),
                                epochDay = o.optLong("epochDay", DateTimeUtils.localEpochDay())
                            )
                        )
                    }
                }

                root.optJSONArray("trainingRoutines")?.let { arr ->
                    db.trainingRoutineDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.trainingRoutineDao().insert(
                            TrainingRoutineEntity(
                                id = o.optLong("id", 0L),
                                name = o.getString("name"),
                                category = o.optString("category", "STRENGTH"),
                                exercisesText = o.optString("exercisesText", ""),
                                exercisesJson = o.optString("exercisesJson", ""),
                                sets = o.optInt("sets", 3),
                                reps = o.optInt("reps", 12),
                                durationMinutes = o.optInt("durationMinutes", 20),
                                restSeconds = o.optInt("restSeconds", 60),
                                scheduleDays = o.optString("scheduleDays", "Mon, Wed, Fri"),
                                scheduleDaysCsv = o.optString("scheduleDaysCsv", "2,4,6"),
                                reminderEnabled = o.optBoolean("reminderEnabled", false),
                                reminderHour = o.optInt("reminderHour", 7),
                                reminderMinute = o.optInt("reminderMinute", 0),
                                alarmSoundType = o.optString("alarmSoundType", "SYSTEM_CHIME"),
                                notes = o.optString("notes", "")
                            )
                        )
                    }
                }

                root.optJSONArray("trainingLogs")?.let { arr ->
                    db.trainingLogDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.trainingLogDao().insert(
                            TrainingLogEntity(
                                routineId = o.optLong("routineId", 0L),
                                routineName = o.optString("routineName", "Workout"),
                                category = o.optString("category", "STRENGTH"),
                                durationMinutes = o.optInt("durationMinutes", 20),
                                totalSetsCompleted = o.optInt("totalSetsCompleted", 0),
                                totalVolume = o.optDouble("totalVolume", 0.0).toFloat(),
                                summaryText = o.optString("summaryText", ""),
                                completedAt = o.optLong("completedAt", System.currentTimeMillis()),
                                epochDay = o.optLong("epochDay", DateTimeUtils.localEpochDay())
                            )
                        )
                    }
                }

                root.optJSONArray("alarms")?.let { arr ->
                    db.alarmDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.alarmDao().insert(
                            AlarmEntity(
                                id = o.optLong("id", 0L),
                                label = o.getString("label"),
                                category = o.optString("category", "Morning"),
                                hour = o.optInt("hour", 7),
                                minute = o.optInt("minute", 0),
                                repeatDaysCsv = o.optString("repeatDaysCsv", "2,3,4,5,6"),
                                soundType = o.optString("soundType", "SYSTEM_CHIME"),
                                vibrate = o.optBoolean("vibrate", true),
                                isEnabled = o.optBoolean("isEnabled", true),
                                sourceType = o.optString("sourceType", "CUSTOM"),
                                sourceId = o.optLong("sourceId", 0L),
                                oneTimeEpochMs = o.optLong("oneTimeEpochMs", 0L)
                            )
                        )
                    }
                }

                root.optJSONArray("sleepSchedules")?.let { arr ->
                    db.sleepScheduleDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.sleepScheduleDao().insert(
                            SleepScheduleEntity(
                                id = o.optLong("id", 0L),
                                label = o.optString("label", "Night Sleep Schedule"),
                                bedtimeHour = o.optInt("bedtimeHour", 22),
                                bedtimeMinute = o.optInt("bedtimeMinute", 0),
                                wakeHour = o.optInt("wakeHour", 6),
                                wakeMinute = o.optInt("wakeMinute", 0),
                                repeatDaysCsv = o.optString("repeatDaysCsv", "1,2,3,4,5,6,7"),
                                isEnabled = o.optBoolean("isEnabled", true),
                                advanceReminderMinutes = o.optInt("advanceReminderMinutes", 30),
                                bedtimeSoundType = o.optString("bedtimeSoundType", "SOFT_BELL"),
                                wakeSoundType = o.optString("wakeSoundType", "RISE_TONE"),
                                wakeVolume = o.optDouble("wakeVolume", 0.85).toFloat(),
                                vibrate = o.optBoolean("vibrate", true),
                                snoozeDurationMinutes = o.optInt("snoozeDurationMinutes", 10),
                                sleepGoalMinutes = o.optInt("sleepGoalMinutes", 480),
                                autoDndInSleepMode = o.optBoolean("autoDndInSleepMode", true)
                            )
                        )
                    }
                }

                root.optJSONArray("sleepRecords")?.let { arr ->
                    db.sleepRecordDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.sleepRecordDao().insert(
                            SleepRecordEntity(
                                epochDay = o.optLong("epochDay", 0L),
                                scheduleId = o.optLong("scheduleId", 0L),
                                sleepModeActivatedAt = o.optLong("sleepModeActivatedAt", 0L),
                                estimatedSleepStartAt = o.optLong("estimatedSleepStartAt", 0L),
                                wakeUpAt = o.optLong("wakeUpAt", 0L),
                                estimatedDurationMinutes = o.optInt("estimatedDurationMinutes", 0),
                                goalMinutes = o.optInt("goalMinutes", 480),
                                isManualEdit = o.optBoolean("isManualEdit", false),
                                notes = o.optString("notes", ""),
                                status = o.optString("status", "COMPLETED")
                            )
                        )
                    }
                }

                root.optJSONArray("countdowns")?.let { arr ->
                    db.countdownDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.countdownDao().insert(
                            CountdownEntity(
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                category = o.optString("category", "Personal Events"),
                                targetEpochMs = o.getLong("targetEpochMs"),
                                hasTargetTime = o.optBoolean("hasTargetTime", false),
                                iconKey = o.optString("iconKey", "event"),
                                isPinned = o.optBoolean("isPinned", false),
                                isArchived = o.optBoolean("isArchived", false)
                            )
                        )
                    }
                }

                root.optJSONArray("personalGoals")?.let { arr ->
                    db.personalGoalDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.personalGoalDao().insert(
                            PersonalGoalEntity(
                                id = o.optLong("id", 0L),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                targetEpochDay = o.optLong("targetEpochDay", 0L),
                                progressType = o.optString("progressType", "PERCENT"),
                                currentValue = o.optDouble("currentValue", 0.0).toFloat(),
                                targetValue = o.optDouble("targetValue", 100.0).toFloat(),
                                unitLabel = o.optString("unitLabel", "%"),
                                isCompleted = o.optBoolean("isCompleted", false),
                                completedAt = o.optLong("completedAt", 0L).takeIf { it > 0L },
                                isArchived = o.optBoolean("isArchived", false)
                            )
                        )
                    }
                }

                root.optJSONArray("goalMilestones")?.let { arr ->
                    db.goalMilestoneDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.goalMilestoneDao().insert(
                            GoalMilestoneEntity(
                                goalId = o.optLong("goalId", 0L),
                                title = o.getString("title"),
                                isCompleted = o.optBoolean("isCompleted", false),
                                sortOrder = o.optInt("sortOrder", i)
                            )
                        )
                    }
                }

                root.optJSONArray("savingsGoals")?.let { arr ->
                    db.savingsGoalDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.savingsGoalDao().insert(
                            SavingsGoalEntity(
                                id = o.optLong("id", 0L),
                                name = o.getString("name"),
                                description = o.optString("description", ""),
                                currencyCode = o.optString("currencyCode", "PHP"),
                                targetAmountMinor = o.optLong("targetAmountMinor", 0L),
                                currentAmountMinor = o.optLong("currentAmountMinor", 0L),
                                targetEpochDay = o.optLong("targetEpochDay", 0L),
                                iconKey = o.optString("iconKey", "savings"),
                                isCompleted = o.optBoolean("isCompleted", false),
                                isArchived = o.optBoolean("isArchived", false)
                            )
                        )
                    }
                }

                root.optJSONArray("savingsContributions")?.let { arr ->
                    db.savingsContributionDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.savingsContributionDao().insert(
                            SavingsContributionEntity(
                                savingsGoalId = o.optLong("savingsGoalId", 0L),
                                type = o.optString("type", "CONTRIBUTION"),
                                amountMinor = o.optLong("amountMinor", 0L),
                                dateEpochMs = o.optLong("dateEpochMs", System.currentTimeMillis()),
                                description = o.optString("description", ""),
                                linkedWalletId = o.optLong("linkedWalletId", 0L),
                                linkedWalletTxId = o.optLong("linkedWalletTxId", 0L),
                                requestToken = o.optString("requestToken", "")
                            )
                        )
                    }
                }

                root.optJSONArray("wallets")?.let { arr ->
                    db.walletDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.walletDao().insert(
                            WalletEntity(
                                id = o.optLong("id", 0L),
                                name = o.getString("name"),
                                currencyCode = o.optString("currencyCode", "PHP"),
                                startingBalanceMinor = o.optLong("startingBalanceMinor", 0L),
                                description = o.optString("description", ""),
                                iconKey = o.optString("iconKey", "wallet"),
                                isArchived = o.optBoolean("isArchived", false)
                            )
                        )
                    }
                }

                root.optJSONArray("walletTransactions")?.let { arr ->
                    db.walletTransactionDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.walletTransactionDao().insert(
                            WalletTransactionEntity(
                                id = o.optLong("id", 0L),
                                walletId = o.optLong("walletId", 0L),
                                type = o.optString("type", "EXPENSE"),
                                amountMinor = o.optLong("amountMinor", 0L),
                                category = o.optString("category", "Other"),
                                dateEpochMs = o.optLong("dateEpochMs", System.currentTimeMillis()),
                                description = o.optString("description", ""),
                                transferGroupId = o.optString("transferGroupId", ""),
                                counterpartyWalletId = o.optLong("counterpartyWalletId", 0L),
                                exchangeRateText = o.optString("exchangeRateText", ""),
                                requestToken = o.optString("requestToken", "")
                            )
                        )
                    }
                }

                root.optJSONArray("walletCategories")?.let { arr ->
                    db.walletCategoryDao().deleteAll()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.walletCategoryDao().insert(
                            WalletCategoryEntity(
                                name = o.getString("name"),
                                type = o.optString("type", "EXPENSE"),
                                isDefault = o.optBoolean("isDefault", false)
                            )
                        )
                    }
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
