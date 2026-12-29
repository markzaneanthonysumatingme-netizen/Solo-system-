package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.ActiveExerciseState
import com.example.data.model.ActiveWorkoutSession
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.TrackingType
import com.example.data.model.TrainingJsonCodec
import com.example.data.model.WorkoutScheduleItem
import com.example.data.model.WorkoutSessionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Offline-first reactive JSON persistence layer for extended Training & Workout features:
 * - Custom user-created exercises
 * - Favorite exercises, stretches, yoga poses, and routines
 * - Routine schedules (weekdays, start/optional end dates, circular clock reminder time)
 * - Active workout session auto-save & crash recovery
 * - Detailed session summary records with duplicate-record prevention
 *
 * Preserves Room's existing `training_routines` and `training_logs` tables untouched.
 */
class TrainingStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customExercises = MutableStateFlow(loadCustomExercises())
    val customExercises: StateFlow<List<ExerciseLibraryItem>> = _customExercises.asStateFlow()

    private val _favoriteExerciseIds = MutableStateFlow(loadStringSet(KEY_FAV_EXERCISES))
    val favoriteExerciseIds: StateFlow<Set<String>> = _favoriteExerciseIds.asStateFlow()

    private val _favoriteRoutineIds = MutableStateFlow(loadStringSet(KEY_FAV_ROUTINES))
    val favoriteRoutineIds: StateFlow<Set<String>> = _favoriteRoutineIds.asStateFlow()

    private val _schedules = MutableStateFlow(loadSchedules())
    val schedules: StateFlow<List<WorkoutScheduleItem>> = _schedules.asStateFlow()

    private val _activeSession = MutableStateFlow(loadActiveSession())
    val activeSession: StateFlow<ActiveWorkoutSession?> = _activeSession.asStateFlow()

    private val _sessionRecords = MutableStateFlow(loadSessionRecords())
    val sessionRecords: StateFlow<List<WorkoutSessionRecord>> = _sessionRecords.asStateFlow()

    // ---- Custom Exercises ----

    fun saveCustomExercise(item: ExerciseLibraryItem) {
        val clean = item.copy(
            id = item.id.ifBlank { "custom_${UUID.randomUUID()}" },
            name = item.name.trim(),
            isCustom = true
        )
        val updated = (_customExercises.value.filterNot { it.id == clean.id } + clean)
            .sortedBy { it.name.lowercase() }
        _customExercises.value = updated
        persistCustomExercises(updated)
    }

    fun deleteCustomExercise(id: String) {
        val updated = _customExercises.value.filterNot { it.id == id }
        _customExercises.value = updated
        persistCustomExercises(updated)
        if (_favoriteExerciseIds.value.contains(id)) toggleFavoriteExercise(id)
    }

    // ---- Favorites ----

    fun toggleFavoriteExercise(id: String) {
        val cur = _favoriteExerciseIds.value.toMutableSet()
        if (!cur.add(id)) cur.remove(id)
        _favoriteExerciseIds.value = cur
        prefs.edit().putStringSet(KEY_FAV_EXERCISES, cur).apply()
    }

    fun toggleFavoriteRoutine(routineId: Long) {
        val key = routineId.toString()
        val cur = _favoriteRoutineIds.value.toMutableSet()
        if (!cur.add(key)) cur.remove(key)
        _favoriteRoutineIds.value = cur
        prefs.edit().putStringSet(KEY_FAV_ROUTINES, cur).apply()
    }

    // ---- Schedules ----

    fun saveSchedule(schedule: WorkoutScheduleItem) {
        val updated = _schedules.value.filterNot { it.id == schedule.id } + schedule
        _schedules.value = updated
        persistSchedules(updated)
    }

    fun deleteSchedule(id: String) {
        val updated = _schedules.value.filterNot { it.id == id }
        _schedules.value = updated
        persistSchedules(updated)
    }

    // ---- Active Session Auto-Save & Recovery ----

    fun saveActiveSession(session: ActiveWorkoutSession) {
        _activeSession.value = session
        persistActiveSession(session)
    }

    fun clearActiveSession() {
        _activeSession.value = null
        prefs.edit().remove(KEY_ACTIVE_SESSION).apply()
    }

    // ---- Detailed Session Records (with duplicate prevention) ----

    fun saveSessionRecord(record: WorkoutSessionRecord): Boolean {
        val existingIds = loadStringSet(KEY_SAVED_SESSION_IDS)
        if (existingIds.contains(record.sessionId)) return false
        val updated = (listOf(record) + _sessionRecords.value.filterNot { it.sessionId == record.sessionId })
            .sortedByDescending { it.completedAt }
            .take(500)
        _sessionRecords.value = updated
        persistSessionRecords(updated)
        val newIds = (existingIds + record.sessionId).toMutableSet()
        prefs.edit().putStringSet(KEY_SAVED_SESSION_IDS, newIds).apply()
        return true
    }

    fun hasRecordedSession(sessionId: String): Boolean {
        return loadStringSet(KEY_SAVED_SESSION_IDS).contains(sessionId)
    }

    // ---- Persistence helpers ----

    private fun loadStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    private fun loadCustomExercises(): List<ExerciseLibraryItem> {
        val raw = prefs.getString(KEY_CUSTOM_EXERCISES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ExerciseLibraryItem(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    category = o.optString("category", "Custom"),
                    subCategory = o.optString("subCategory", ""),
                    muscleGroup = o.optString("muscleGroup", "Full Body"),
                    equipment = o.optString("equipment", "Bodyweight"),
                    difficulty = o.optString("difficulty", "Beginner"),
                    trackingType = TrackingType.fromName(o.optString("trackingType", "REPS")),
                    defaultSets = o.optInt("defaultSets", 3),
                    defaultReps = o.optInt("defaultReps", 10),
                    defaultDurationSec = o.optInt("defaultDurationSec", 45),
                    defaultDistanceKm = o.optDouble("defaultDistanceKm", 1.0).toFloat(),
                    defaultRestSec = o.optInt("defaultRestSec", 60),
                    instructions = o.optString("instructions", ""),
                    breathingCue = o.optString("breathingCue", ""),
                    isLeftRight = o.optBoolean("isLeftRight", false),
                    illustrationKey = o.optString("illustrationKey", "strength"),
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistCustomExercises(list: List<ExerciseLibraryItem>) {
        val arr = JSONArray()
        list.forEach { ex ->
            arr.put(JSONObject().apply {
                put("id", ex.id)
                put("name", ex.name)
                put("category", ex.category)
                put("subCategory", ex.subCategory)
                put("muscleGroup", ex.muscleGroup)
                put("equipment", ex.equipment)
                put("difficulty", ex.difficulty)
                put("trackingType", ex.trackingType.name)
                put("defaultSets", ex.defaultSets)
                put("defaultReps", ex.defaultReps)
                put("defaultDurationSec", ex.defaultDurationSec)
                put("defaultDistanceKm", ex.defaultDistanceKm.toDouble())
                put("defaultRestSec", ex.defaultRestSec)
                put("instructions", ex.instructions)
                put("breathingCue", ex.breathingCue)
                put("isLeftRight", ex.isLeftRight)
                put("illustrationKey", ex.illustrationKey)
            })
        }
        prefs.edit().putString(KEY_CUSTOM_EXERCISES, arr.toString()).apply()
    }

    private fun loadSchedules(): List<WorkoutScheduleItem> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WorkoutScheduleItem(
                    id = o.optString("id"),
                    routineId = o.optLong("routineId"),
                    routineName = o.optString("routineName"),
                    category = o.optString("category", "Strength"),
                    weekdaysCsv = o.optString("weekdaysCsv", "2,4,6"),
                    startEpochDay = o.optLong("startEpochDay", 0L),
                    endEpochDay = o.optLong("endEpochDay", 0L),
                    reminderEnabled = o.optBoolean("reminderEnabled", false),
                    reminderHour = o.optInt("reminderHour", 7),
                    reminderMinute = o.optInt("reminderMinute", 30),
                    isActive = o.optBoolean("isActive", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistSchedules(list: List<WorkoutScheduleItem>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("routineId", s.routineId)
                put("routineName", s.routineName)
                put("category", s.category)
                put("weekdaysCsv", s.weekdaysCsv)
                put("startEpochDay", s.startEpochDay)
                put("endEpochDay", s.endEpochDay)
                put("reminderEnabled", s.reminderEnabled)
                put("reminderHour", s.reminderHour)
                put("reminderMinute", s.reminderMinute)
                put("isActive", s.isActive)
            })
        }
        prefs.edit().putString(KEY_SCHEDULES, arr.toString()).apply()
    }

    private fun loadActiveSession(): ActiveWorkoutSession? {
        val raw = prefs.getString(KEY_ACTIVE_SESSION, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val exercises = TrainingJsonCodec.decodeExercises(o.optString("exercisesJson", "[]"))
            if (exercises.isEmpty()) return null
            val stArr = o.optJSONArray("states") ?: JSONArray()
            val states = (0 until stArr.length()).map { i ->
                val s = stArr.getJSONObject(i)
                ActiveExerciseState(
                    exerciseIndex = s.optInt("exerciseIndex", i),
                    currentSetIndex = s.optInt("currentSetIndex", 0),
                    completedSets = s.optInt("completedSets", 0),
                    completedReps = s.optInt("completedReps", 0),
                    completedDurationSec = s.optInt("completedDurationSec", 0),
                    side = s.optString("side", "BOTH"),
                    leftDone = s.optBoolean("leftDone", false),
                    rightDone = s.optBoolean("rightDone", false),
                    isCompleted = s.optBoolean("isCompleted", false)
                )
            }
            ActiveWorkoutSession(
                sessionId = o.optString("sessionId", UUID.randomUUID().toString()),
                routineId = o.optLong("routineId", 0L),
                routineName = o.optString("routineName", "Workout"),
                category = o.optString("category", "Strength"),
                startedAt = o.optLong("startedAt", System.currentTimeMillis()),
                elapsedSeconds = o.optInt("elapsedSeconds", 0),
                currentExerciseIndex = o.optInt("currentExerciseIndex", 0).coerceIn(0, (exercises.size - 1).coerceAtLeast(0)),
                exercises = exercises,
                states = if (states.size == exercises.size) states else exercises.indices.map { ActiveExerciseState(it) },
                notes = o.optString("notes", "")
            )
        }.getOrNull()
    }

    private fun persistActiveSession(session: ActiveWorkoutSession) {
        val stArr = JSONArray()
        session.states.forEach { s ->
            stArr.put(JSONObject().apply {
                put("exerciseIndex", s.exerciseIndex)
                put("currentSetIndex", s.currentSetIndex)
                put("completedSets", s.completedSets)
                put("completedReps", s.completedReps)
                put("completedDurationSec", s.completedDurationSec)
                put("side", s.side)
                put("leftDone", s.leftDone)
                put("rightDone", s.rightDone)
                put("isCompleted", s.isCompleted)
            })
        }
        val obj = JSONObject().apply {
            put("sessionId", session.sessionId)
            put("routineId", session.routineId)
            put("routineName", session.routineName)
            put("category", session.category)
            put("startedAt", session.startedAt)
            put("elapsedSeconds", session.elapsedSeconds)
            put("currentExerciseIndex", session.currentExerciseIndex)
            put("exercisesJson", TrainingJsonCodec.encodeExercises(session.exercises))
            put("states", stArr)
            put("notes", session.notes)
        }
        prefs.edit().putString(KEY_ACTIVE_SESSION, obj.toString()).apply()
    }

    private fun loadSessionRecords(): List<WorkoutSessionRecord> {
        val raw = prefs.getString(KEY_SESSION_RECORDS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val sumArr = o.optJSONArray("exerciseSummaries") ?: JSONArray()
                WorkoutSessionRecord(
                    sessionId = o.optString("sessionId"),
                    completedAt = o.optLong("completedAt"),
                    epochDay = o.optLong("epochDay"),
                    routineId = o.optLong("routineId"),
                    routineName = o.optString("routineName"),
                    category = o.optString("category"),
                    durationMinutes = o.optInt("durationMinutes", 1),
                    durationSeconds = o.optInt("durationSeconds", 60),
                    exercisesCompleted = o.optInt("exercisesCompleted", 0),
                    totalExercises = o.optInt("totalExercises", 0),
                    totalSetsCompleted = o.optInt("totalSetsCompleted", 0),
                    totalRepsCompleted = o.optInt("totalRepsCompleted", 0),
                    totalVolumeKg = o.optDouble("totalVolumeKg", 0.0).toFloat(),
                    totalDistanceKm = o.optDouble("totalDistanceKm", 0.0).toFloat(),
                    status = o.optString("status", "Completed"),
                    notes = o.optString("notes", ""),
                    exerciseSummaries = (0 until sumArr.length()).map { sumArr.optString(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistSessionRecords(list: List<WorkoutSessionRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            val sumArr = JSONArray()
            r.exerciseSummaries.forEach { sumArr.put(it) }
            arr.put(JSONObject().apply {
                put("sessionId", r.sessionId)
                put("completedAt", r.completedAt)
                put("epochDay", r.epochDay)
                put("routineId", r.routineId)
                put("routineName", r.routineName)
                put("category", r.category)
                put("durationMinutes", r.durationMinutes)
                put("durationSeconds", r.durationSeconds)
                put("exercisesCompleted", r.exercisesCompleted)
                put("totalExercises", r.totalExercises)
                put("totalSetsCompleted", r.totalSetsCompleted)
                put("totalRepsCompleted", r.totalRepsCompleted)
                put("totalVolumeKg", r.totalVolumeKg.toDouble())
                put("totalDistanceKm", r.totalDistanceKm.toDouble())
                put("status", r.status)
                put("notes", r.notes)
                put("exerciseSummaries", sumArr)
            })
        }
        prefs.edit().putString(KEY_SESSION_RECORDS, arr.toString()).apply()
    }

    fun exportPortableJson(): JSONObject = JSONObject().apply {
        put("customExercises", prefs.getString(KEY_CUSTOM_EXERCISES, "[]") ?: "[]")
        put("favoriteExercises", JSONArray(prefs.getStringSet(KEY_FAV_EXERCISES, emptySet()).orEmpty().toList()))
        put("favoriteRoutines", JSONArray(prefs.getStringSet(KEY_FAV_ROUTINES, emptySet()).orEmpty().toList()))
        put("schedules", prefs.getString(KEY_SCHEDULES, "[]") ?: "[]")
        put("sessionRecords", prefs.getString(KEY_SESSION_RECORDS, "[]") ?: "[]")
        put("savedSessionIds", JSONArray(prefs.getStringSet(KEY_SAVED_SESSION_IDS, emptySet()).orEmpty().toList()))
    }

    fun applyPortableJson(obj: JSONObject) {
        val editor = prefs.edit()
        if (obj.has("customExercises")) {
            editor.putString(KEY_CUSTOM_EXERCISES, obj.optString("customExercises", "[]"))
        }
        obj.optJSONArray("favoriteExercises")?.let { arr ->
            editor.putStringSet(KEY_FAV_EXERCISES, (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet())
        }
        obj.optJSONArray("favoriteRoutines")?.let { arr ->
            editor.putStringSet(KEY_FAV_ROUTINES, (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet())
        }
        if (obj.has("schedules")) {
            editor.putString(KEY_SCHEDULES, obj.optString("schedules", "[]"))
        }
        if (obj.has("sessionRecords")) {
            editor.putString(KEY_SESSION_RECORDS, obj.optString("sessionRecords", "[]"))
        }
        obj.optJSONArray("savedSessionIds")?.let { arr ->
            editor.putStringSet(KEY_SAVED_SESSION_IDS, (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet())
        }
        editor.apply()
        _customExercises.value = loadCustomExercises()
        _favoriteExerciseIds.value = loadStringSet(KEY_FAV_EXERCISES)
        _favoriteRoutineIds.value = loadStringSet(KEY_FAV_ROUTINES)
        _schedules.value = loadSchedules()
        _sessionRecords.value = loadSessionRecords()
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        _customExercises.value = emptyList()
        _favoriteExerciseIds.value = emptySet()
        _favoriteRoutineIds.value = emptySet()
        _schedules.value = emptyList()
        _activeSession.value = null
        _sessionRecords.value = emptyList()
    }

    companion object {
        private const val PREFS_NAME = "system_training_store"
        private const val KEY_CUSTOM_EXERCISES = "custom_exercises"
        private const val KEY_FAV_EXERCISES = "favorite_exercises"
        private const val KEY_FAV_ROUTINES = "favorite_routines"
        private const val KEY_SCHEDULES = "workout_schedules"
        private const val KEY_ACTIVE_SESSION = "active_workout_session"
        private const val KEY_SESSION_RECORDS = "session_records"
        private const val KEY_SAVED_SESSION_IDS = "saved_session_ids"
    }
}
