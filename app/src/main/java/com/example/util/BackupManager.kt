package com.example.util

import com.example.data.local.SoloSystemDatabase
import com.example.data.model.AlarmEntity
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.InventoryItemEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.model.ShadowUnlockEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TrainingLogEntity
import com.example.data.model.TrainingRoutineEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full offline JSON backup & restore serializer using org.json.
 * Designed for zero-permission Storage Access Framework (CreateDocument / OpenDocument).
 */
object BackupManager {

    private const val BACKUP_VERSION = 1

    suspend fun exportToJson(db: SoloSystemDatabase): String {
        val root = JSONObject()
        root.put("backupVersion", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        db.playerDao().getPlayerOnce()?.let { p ->
            root.put("player", JSONObject().apply {
                put("name", p.name)
                put("title", p.title)
                put("level", p.level)
                put("currentExp", p.currentExp)
                put("totalExp", p.totalExp)
                put("availableStatPoints", p.availableStatPoints)
                put("str", p.str)
                put("intStat", p.intStat)
                put("vit", p.vit)
                put("disc", p.disc)
                put("foc", p.foc)
                put("cha", p.cha)
                put("streakDays", p.streakDays)
                put("bestStreakDays", p.bestStreakDays)
                put("totalQuestsCompleted", p.totalQuestsCompleted)
                put("totalFocusMinutes", p.totalFocusMinutes)
                put("dailyFocusTargetMinutes", p.dailyFocusTargetMinutes)
                put("avatarIndex", p.avatarIndex)
                put("themeStyle", p.themeStyle)
                put("glassStyle", p.glassStyle)
                put("gold", p.gold)
                put("evolutionStage", p.evolutionStage)
                put("equippedWeaponId", p.equippedWeaponId)
                put("equippedArmorId", p.equippedArmorId)
                put("equippedAccessoryId", p.equippedAccessoryId)
                put("soundEnabled", p.soundEnabled)
                put("musicEnabled", p.musicEnabled)
                put("masterVolume", p.masterVolume.toDouble())
                put("sfxVolume", p.sfxVolume.toDouble())
                put("musicVolume", p.musicVolume.toDouble())
                put("isMuted", p.isMuted)
                put("musicMood", p.musicMood)
            })
        }

        root.put("quests", JSONArray().apply {
            db.questDao().getAllQuestsOnce().forEach { q ->
                put(JSONObject().apply {
                    put("title", q.title)
                    put("description", q.description)
                    put("category", q.category)
                    put("difficulty", q.difficulty)
                    put("primaryAttribute", q.primaryAttribute)
                    put("expReward", q.expReward)
                    put("statPointsReward", q.statPointsReward)
                    put("targetCount", q.targetCount)
                    put("currentCount", q.currentCount)
                    put("isCompleted", q.isCompleted)
                    put("dueEpochDay", q.dueEpochDay)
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
                    put("difficulty", h.difficulty)
                    put("attributeCode", h.attributeCode)
                    put("expReward", h.expReward)
                    put("goldReward", h.goldReward)
                    put("durationMinutes", h.durationMinutes)
                    put("isPaused", h.isPaused)
                    put("currentStreak", h.currentStreak)
                    put("longestStreak", h.longestStreak)
                    put("totalCompletions", h.totalCompletions)
                    put("lastCompletedEpochDay", h.lastCompletedEpochDay)
                })
            }
        })

        root.put("tasks", JSONArray().apply {
            db.taskDao().getAllOnce().forEach { t ->
                put(JSONObject().apply {
                    put("title", t.title)
                    put("description", t.description)
                    put("category", t.category)
                    put("priority", t.priority)
                    put("dueEpochDay", t.dueEpochDay)
                    put("isRepeating", t.isRepeating)
                    put("isCompleted", t.isCompleted)
                    put("isArchived", t.isArchived)
                    put("expReward", t.expReward)
                    put("goldReward", t.goldReward)
                    put("attributeCode", t.attributeCode)
                })
            }
        })

        root.put("trainingRoutines", JSONArray().apply {
            db.trainingRoutineDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("name", r.name)
                    put("category", r.category)
                    put("exercisesText", r.exercisesText)
                    put("sets", r.sets)
                    put("reps", r.reps)
                    put("durationMinutes", r.durationMinutes)
                    put("restSeconds", r.restSeconds)
                    put("scheduleDays", r.scheduleDays)
                    put("attributeCode", r.attributeCode)
                    put("expReward", r.expReward)
                    put("goldReward", r.goldReward)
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
                    put("expEarned", l.expEarned)
                    put("goldEarned", l.goldEarned)
                    put("completedAt", l.completedAt)
                    put("epochDay", l.epochDay)
                })
            }
        })

        root.put("skills", JSONArray().apply {
            db.skillUnlockDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("skillId", s.skillId)
                    put("level", s.level)
                    put("unlockedAt", s.unlockedAt)
                })
            }
        })

        root.put("dungeons", JSONArray().apply {
            db.dungeonProgressDao().getAllOnce().forEach { d ->
                put(JSONObject().apply {
                    put("dungeonId", d.dungeonId)
                    put("currentStage", d.currentStage)
                    put("completedCount", d.completedCount)
                    put("lastClearedAt", d.lastClearedAt)
                })
            }
        })

        root.put("bosses", JSONArray().apply {
            db.bossProgressDao().getAllOnce().forEach { b ->
                put(JSONObject().apply {
                    put("bossId", b.bossId)
                    put("currentProgress", b.currentProgress)
                    put("defeatedCount", b.defeatedCount)
                    put("lastDefeatedAt", b.lastDefeatedAt)
                })
            }
        })

        root.put("inventory", JSONArray().apply {
            db.inventoryDao().getAllOnce().forEach { i ->
                put(JSONObject().apply {
                    put("itemId", i.itemId)
                    put("quantity", i.quantity)
                    put("isEquipped", i.isEquipped)
                    put("discoveredAt", i.discoveredAt)
                })
            }
        })

        root.put("shadows", JSONArray().apply {
            db.shadowUnlockDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("shadowId", s.shadowId)
                    put("isUnlocked", s.isUnlocked)
                    put("unlockedAt", s.unlockedAt)
                })
            }
        })

        root.put("alarms", JSONArray().apply {
            db.alarmDao().getAllOnce().forEach { a ->
                put(JSONObject().apply {
                    put("label", a.label)
                    put("category", a.category)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("repeatDaysCsv", a.repeatDaysCsv)
                    put("soundType", a.soundType)
                    put("vibrate", a.vibrate)
                    put("isEnabled", a.isEnabled)
                })
            }
        })

        return root.toString(2)
    }

    suspend fun importFromJson(db: SoloSystemDatabase, jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            if (!root.has("player")) return false
            val pObj = root.getJSONObject("player")
            val existing = db.playerDao().getPlayerOnce() ?: PlayerProfileEntity()
            db.playerDao().upsertPlayer(
                existing.copy(
                    name = pObj.optString("name", existing.name),
                    title = pObj.optString("title", existing.title),
                    level = pObj.optInt("level", existing.level).coerceAtLeast(1),
                    currentExp = pObj.optInt("currentExp", existing.currentExp).coerceAtLeast(0),
                    totalExp = pObj.optLong("totalExp", existing.totalExp).coerceAtLeast(0L),
                    availableStatPoints = pObj.optInt("availableStatPoints", existing.availableStatPoints).coerceAtLeast(0),
                    str = pObj.optInt("str", existing.str).coerceAtLeast(1),
                    intStat = pObj.optInt("intStat", existing.intStat).coerceAtLeast(1),
                    vit = pObj.optInt("vit", existing.vit).coerceAtLeast(1),
                    disc = pObj.optInt("disc", existing.disc).coerceAtLeast(1),
                    foc = pObj.optInt("foc", existing.foc).coerceAtLeast(1),
                    cha = pObj.optInt("cha", existing.cha).coerceAtLeast(1),
                    streakDays = pObj.optInt("streakDays", existing.streakDays),
                    bestStreakDays = pObj.optInt("bestStreakDays", existing.bestStreakDays),
                    totalQuestsCompleted = pObj.optInt("totalQuestsCompleted", existing.totalQuestsCompleted),
                    totalFocusMinutes = pObj.optInt("totalFocusMinutes", existing.totalFocusMinutes),
                    dailyFocusTargetMinutes = pObj.optInt("dailyFocusTargetMinutes", existing.dailyFocusTargetMinutes),
                    avatarIndex = pObj.optInt("avatarIndex", existing.avatarIndex),
                    themeStyle = pObj.optString("themeStyle", existing.themeStyle),
                    glassStyle = pObj.optString("glassStyle", existing.glassStyle),
                    gold = pObj.optInt("gold", existing.gold).coerceAtLeast(0),
                    evolutionStage = pObj.optInt("evolutionStage", existing.evolutionStage).coerceIn(1, 7),
                    equippedWeaponId = pObj.optString("equippedWeaponId", ""),
                    equippedArmorId = pObj.optString("equippedArmorId", ""),
                    equippedAccessoryId = pObj.optString("equippedAccessoryId", ""),
                    soundEnabled = pObj.optBoolean("soundEnabled", existing.soundEnabled),
                    musicEnabled = pObj.optBoolean("musicEnabled", existing.musicEnabled),
                    masterVolume = pObj.optDouble("masterVolume", existing.masterVolume.toDouble()).toFloat(),
                    sfxVolume = pObj.optDouble("sfxVolume", existing.sfxVolume.toDouble()).toFloat(),
                    musicVolume = pObj.optDouble("musicVolume", existing.musicVolume.toDouble()).toFloat(),
                    isMuted = pObj.optBoolean("isMuted", existing.isMuted),
                    musicMood = pObj.optString("musicMood", existing.musicMood),
                    hasSeenAwakening = true
                )
            )

            root.optJSONArray("quests")?.let { arr ->
                db.questDao().deleteAllQuests()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.questDao().insertQuest(
                        QuestEntity(
                            title = o.getString("title"),
                            description = o.optString("description", ""),
                            category = o.optString("category", "CUSTOM"),
                            difficulty = o.optString("difficulty", "NORMAL"),
                            primaryAttribute = o.optString("primaryAttribute", "DISC"),
                            expReward = o.optInt("expReward", 50),
                            statPointsReward = o.optInt("statPointsReward", 0),
                            targetCount = o.optInt("targetCount", 1),
                            currentCount = o.optInt("currentCount", 0),
                            isCompleted = o.optBoolean("isCompleted", false),
                            dueEpochDay = o.optLong("dueEpochDay", 0L)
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
                            name = o.getString("name"),
                            description = o.optString("description", ""),
                            category = o.optString("category", "General"),
                            schedule = o.optString("schedule", "DAILY"),
                            difficulty = o.optString("difficulty", "NORMAL"),
                            attributeCode = o.optString("attributeCode", "DISC"),
                            expReward = o.optInt("expReward", 45),
                            goldReward = o.optInt("goldReward", 15),
                            durationMinutes = o.optInt("durationMinutes", 0),
                            isPaused = o.optBoolean("isPaused", false),
                            currentStreak = o.optInt("currentStreak", 0),
                            longestStreak = o.optInt("longestStreak", 0),
                            totalCompletions = o.optInt("totalCompletions", 0),
                            lastCompletedEpochDay = o.optLong("lastCompletedEpochDay", 0L)
                        )
                    )
                }
            }

            root.optJSONArray("tasks")?.let { arr ->
                db.taskDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.taskDao().insert(
                        TaskEntity(
                            title = o.getString("title"),
                            description = o.optString("description", ""),
                            category = o.optString("category", "Personal"),
                            priority = o.optString("priority", "NORMAL"),
                            dueEpochDay = o.optLong("dueEpochDay", 0L),
                            isRepeating = o.optBoolean("isRepeating", false),
                            isCompleted = o.optBoolean("isCompleted", false),
                            isArchived = o.optBoolean("isArchived", false),
                            expReward = o.optInt("expReward", 40),
                            goldReward = o.optInt("goldReward", 15),
                            attributeCode = o.optString("attributeCode", "DISC")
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
                            name = o.getString("name"),
                            category = o.optString("category", "STRENGTH"),
                            exercisesText = o.optString("exercisesText", ""),
                            sets = o.optInt("sets", 3),
                            reps = o.optInt("reps", 12),
                            durationMinutes = o.optInt("durationMinutes", 20),
                            restSeconds = o.optInt("restSeconds", 60),
                            scheduleDays = o.optString("scheduleDays", "Mon, Wed, Fri"),
                            attributeCode = o.optString("attributeCode", "STR"),
                            expReward = o.optInt("expReward", 80),
                            goldReward = o.optInt("goldReward", 30)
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
                            routineName = o.optString("routineName", "Session"),
                            category = o.optString("category", "STRENGTH"),
                            durationMinutes = o.optInt("durationMinutes", 20),
                            expEarned = o.optInt("expEarned", 60),
                            goldEarned = o.optInt("goldEarned", 25),
                            completedAt = o.optLong("completedAt", System.currentTimeMillis()),
                            epochDay = o.optLong("epochDay", 0L)
                        )
                    )
                }
            }

            root.optJSONArray("skills")?.let { arr ->
                db.skillUnlockDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.skillUnlockDao().upsert(
                        SkillUnlockEntity(o.getString("skillId"), o.optInt("level", 1), o.optLong("unlockedAt", 0L))
                    )
                }
            }

            root.optJSONArray("dungeons")?.let { arr ->
                db.dungeonProgressDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.dungeonProgressDao().upsert(
                        DungeonProgressEntity(o.getString("dungeonId"), o.optInt("currentStage", 0), o.optInt("completedCount", 0), o.optLong("lastClearedAt", 0L))
                    )
                }
            }

            root.optJSONArray("bosses")?.let { arr ->
                db.bossProgressDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.bossProgressDao().upsert(
                        BossProgressEntity(o.getString("bossId"), o.optInt("currentProgress", 0), o.optInt("defeatedCount", 0), o.optLong("lastDefeatedAt", 0L))
                    )
                }
            }

            root.optJSONArray("inventory")?.let { arr ->
                db.inventoryDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.inventoryDao().upsert(
                        InventoryItemEntity(o.getString("itemId"), o.optInt("quantity", 1), o.optBoolean("isEquipped", false), o.optLong("discoveredAt", 0L))
                    )
                }
            }

            root.optJSONArray("shadows")?.let { arr ->
                db.shadowUnlockDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.shadowUnlockDao().upsert(
                        ShadowUnlockEntity(o.getString("shadowId"), o.optBoolean("isUnlocked", false), o.optLong("unlockedAt", 0L))
                    )
                }
            }

            root.optJSONArray("alarms")?.let { arr ->
                db.alarmDao().deleteAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.alarmDao().insert(
                        AlarmEntity(
                            label = o.getString("label"),
                            category = o.optString("category", "Morning"),
                            hour = o.optInt("hour", 7),
                            minute = o.optInt("minute", 0),
                            repeatDaysCsv = o.optString("repeatDaysCsv", "1,2,3,4,5"),
                            soundType = o.optString("soundType", "CHIME"),
                            vibrate = o.optBoolean("vibrate", true),
                            isEnabled = o.optBoolean("isEnabled", true)
                        )
                    )
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
