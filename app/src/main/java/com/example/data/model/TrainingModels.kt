package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/**
 * Custom set types for strength & conditioning routines.
 */
enum class ExerciseSetType(val code: String, val label: String) {
    WARMUP("W", "Warm-up"),
    NORMAL("N", "Normal"),
    DROP("D", "Drop"),
    FAILURE("F", "Failure");

    companion object {
        fun fromCode(code: String): ExerciseSetType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) } ?: NORMAL
    }
}

/**
 * Format-aware tracking types so routines only show relevant inputs.
 */
enum class TrackingType(val label: String) {
    REPS("Sets & Reps"),
    WEIGHT_REPS("Weight × Reps"),
    TIMED("Timed Hold"),
    STRETCH_HOLD("Stretch Hold"),
    YOGA_HOLD("Yoga Hold"),
    MOBILITY_DURATION("Duration"),
    CARDIO_DISTANCE("Distance & Time");

    val isTimed: Boolean
        get() = this == TIMED || this == STRETCH_HOLD || this == YOGA_HOLD || this == MOBILITY_DURATION

    val isStrength: Boolean
        get() = this == REPS || this == WEIGHT_REPS

    companion object {
        fun fromName(name: String): TrackingType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: REPS
    }
}

/**
 * The 11 primary workout & movement categories requested for Training & Focus.
 */
enum class TrainingCategory(
    val id: String,
    val label: String,
    val description: String,
    val illustrationKey: String,
    val defaultTracking: TrackingType
) {
    STRENGTH("Strength", "Strength", "Progressive resistance & compound lifts", "strength", TrackingType.WEIGHT_REPS),
    CALISTHENICS("Calisthenics", "Calisthenics", "Bodyweight control & functional strength", "calisthenics", TrackingType.REPS),
    STRETCHING("Stretching", "Stretching", "Static holds & gentle tension relief", "stretch", TrackingType.STRETCH_HOLD),
    YOGA("Yoga", "Yoga", "Guided poses, balance & mindful breath", "yoga", TrackingType.YOGA_HOLD),
    MOBILITY("Mobility", "Mobility", "Joint range, control & movement prep", "mobility", TrackingType.MOBILITY_DURATION),
    CARDIO("Cardio", "Cardio", "Aerobic endurance & steady pacing", "cardio", TrackingType.CARDIO_DISTANCE),
    PILATES("Pilates", "Pilates", "Core stability & controlled alignment", "pilates", TrackingType.REPS),
    FULL_BODY("Full Body", "Full Body", "Balanced total-body sessions", "full_body", TrackingType.REPS),
    WARM_UP("Warm-up", "Warm-up", "Activation & heart-rate prep", "warmup", TrackingType.TIMED),
    COOLDOWN("Cooldown", "Cooldown", "Down-regulation & recovery flow", "cooldown", TrackingType.STRETCH_HOLD),
    CUSTOM("Custom", "Custom", "Your personalized movement blocks", "strength", TrackingType.REPS);

    companion object {
        fun fromLabel(raw: String): TrainingCategory {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.id.equals(clean, true) || it.label.equals(clean, true) || it.name.equals(clean, true)
            } ?: CUSTOM
        }
    }
}

enum class TrainingTab(val label: String) {
    OVERVIEW("Overview"),
    WORKOUTS("Workouts"),
    STRETCHING("Stretching"),
    YOGA("Yoga"),
    MOBILITY("Mobility"),
    HISTORY("History")
}

data class CustomSet(
    val id: String = UUID.randomUUID().toString(),
    val type: ExerciseSetType = ExerciseSetType.NORMAL,
    val weightKg: Float = 0f,
    val reps: Int = 10,
    val durationSec: Int = 45,
    val distanceKm: Float = 0f,
    val isDone: Boolean = false
)

data class CustomExercise(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val category: String = "Strength",
    val muscleGroup: String = "Full Body",
    val equipment: String = "Bodyweight",
    val difficulty: String = "Beginner",
    val trackingType: TrackingType = TrackingType.REPS,
    val restSeconds: Int = 60,
    val notes: String = "",
    val instructions: String = "",
    val breathingCue: String = "",
    val isLeftRight: Boolean = false,
    val illustrationKey: String = "strength",
    val sets: List<CustomSet> = listOf(CustomSet(), CustomSet(), CustomSet())
)

/**
 * Rich exercise library item (built-in or user-created custom exercise).
 */
data class ExerciseLibraryItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    val subCategory: String = "",
    val muscleGroup: String,
    val equipment: String = "Bodyweight",
    val difficulty: String = "Beginner",
    val trackingType: TrackingType = TrackingType.REPS,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultDurationSec: Int = 45,
    val defaultDistanceKm: Float = 1.0f,
    val defaultRestSec: Int = 60,
    val instructions: String = "",
    val breathingCue: String = "",
    val isLeftRight: Boolean = false,
    val illustrationKey: String = "strength",
    val isCustom: Boolean = false
) {
    fun toCustomExercise(): CustomExercise {
        val setCount = when {
            trackingType == TrackingType.STRETCH_HOLD || trackingType == TrackingType.YOGA_HOLD -> 1
            trackingType == TrackingType.MOBILITY_DURATION || trackingType == TrackingType.CARDIO_DISTANCE -> 1
            else -> defaultSets.coerceIn(1, 10)
        }
        return CustomExercise(
            id = UUID.randomUUID().toString(),
            name = name,
            category = category,
            muscleGroup = muscleGroup,
            equipment = equipment,
            difficulty = difficulty,
            trackingType = trackingType,
            restSeconds = defaultRestSec.coerceIn(0, 600),
            instructions = instructions,
            breathingCue = breathingCue,
            isLeftRight = isLeftRight,
            illustrationKey = illustrationKey,
            sets = List(setCount) {
                CustomSet(
                    reps = defaultReps,
                    durationSec = defaultDurationSec,
                    distanceKm = if (trackingType == TrackingType.CARDIO_DISTANCE) defaultDistanceKm else 0f
                )
            }
        )
    }
}

/**
 * Built-in curated routine template for Stretching, Yoga, Mobility, and Workouts.
 */
data class RoutineTemplate(
    val id: String,
    val name: String,
    val category: String,
    val subCategory: String = "",
    val description: String,
    val durationMinutes: Int,
    val difficulty: String = "Beginner",
    val exerciseIds: List<String>,
    val illustrationKey: String
)

/**
 * Persistent routine schedule with weekday toggles, optional end date, and clock reminder.
 */
data class WorkoutScheduleItem(
    val id: String = UUID.randomUUID().toString(),
    val routineId: Long,
    val routineName: String,
    val category: String = "Strength",
    val weekdaysCsv: String = "2,4,6", // Calendar.DAY_OF_WEEK
    val startEpochDay: Long = 0L,
    val endEpochDay: Long = 0L, // 0 = no end date
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 30,
    val isActive: Boolean = true
)

/**
 * Active exercise progress stored for crash/close recovery.
 */
data class ActiveExerciseState(
    val exerciseIndex: Int,
    val currentSetIndex: Int = 0,
    val completedSets: Int = 0,
    val completedReps: Int = 0,
    val completedDurationSec: Int = 0,
    val side: String = "BOTH", // BOTH, LEFT, RIGHT
    val leftDone: Boolean = false,
    val rightDone: Boolean = false,
    val isCompleted: Boolean = false,
    val loggedSetsJson: String = "[]"
)

/**
 * Auto-saved active workout session for instant recovery if the app closes unexpectedly.
 */
data class ActiveWorkoutSession(
    val sessionId: String = UUID.randomUUID().toString(),
    val routineId: Long = 0L,
    val routineName: String,
    val category: String,
    val startedAt: Long = System.currentTimeMillis(),
    val elapsedSeconds: Int = 0,
    val currentExerciseIndex: Int = 0,
    val exercises: List<CustomExercise>,
    val states: List<ActiveExerciseState>,
    val notes: String = ""
)

/**
 * Rich session detail record persisted alongside Room's TrainingLogEntity.
 */
data class WorkoutSessionRecord(
    val sessionId: String,
    val completedAt: Long,
    val epochDay: Long,
    val routineId: Long,
    val routineName: String,
    val category: String,
    val durationMinutes: Int,
    val durationSeconds: Int,
    val exercisesCompleted: Int,
    val totalExercises: Int,
    val totalSetsCompleted: Int,
    val totalRepsCompleted: Int,
    val totalVolumeKg: Float,
    val totalDistanceKm: Float,
    val status: String = "Completed",
    val notes: String = "",
    val exerciseSummaries: List<String> = emptyList()
)

enum class AlarmTone(val id: String, val label: String, val description: String) {
    SYSTEM_CHIME("SYSTEM_CHIME", "Crystal Chime", "Warm harmonic bell triad"),
    SOFT_BELL("SOFT_BELL", "Soft Celesta", "Gentle marimba/bell arpeggio"),
    RISE_TONE("RISE_TONE", "Sunrise Pad", "Smooth rising chord swell"),
    DEVICE_ALARM("DEVICE_ALARM", "Phone Alarm", "Uses your device alarm sound");

    companion object {
        fun fromId(id: String): AlarmTone = entries.firstOrNull {
            it.id.equals(id, ignoreCase = true) || (id.equals("CHIME", true) && it == SYSTEM_CHIME)
        } ?: SYSTEM_CHIME
    }
}

object DayScheduleHelper {
    val orderedDays: List<Pair<Int, String>> = listOf(
        Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue",
        Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu",
        Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat",
        Calendar.SUNDAY to "Sun"
    )

    val shortLetters: List<Pair<Int, String>> = listOf(
        Calendar.MONDAY to "M",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "W",
        Calendar.THURSDAY to "T",
        Calendar.FRIDAY to "F",
        Calendar.SATURDAY to "S",
        Calendar.SUNDAY to "S"
    )

    fun parseDays(csv: String): Set<Int> {
        if (csv.isBlank()) return emptySet()
        return csv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
    }

    fun toCsv(days: Set<Int>): String = days.filter { it in 1..7 }.sorted().joinToString(",")

    fun formatReadable(csv: String): String {
        val set = parseDays(csv)
        if (set.isEmpty()) return "One-time"
        if (set.size == 7) return "Every day"
        if (set == setOf(2, 3, 4, 5, 6)) return "Weekdays"
        if (set == setOf(1, 7)) return "Weekends"
        return orderedDays.filter { set.contains(it.first) }.joinToString(", ") { it.second }
    }

    fun isScheduledToday(csv: String, calDayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)): Boolean {
        val set = parseDays(csv)
        return set.isEmpty() || set.contains(calDayOfWeek)
    }

    fun formatTime(hour: Int, minute: Int, use24Hour: Boolean = com.example.util.DateTimeUtils.globalUse24Hour): String {
        return com.example.util.DateTimeUtils.formatTime(hour, minute, use24Hour)
    }
}

object TrainingJsonCodec {
    fun encodeExercises(list: List<CustomExercise>): String {
        val arr = JSONArray()
        list.forEach { ex ->
            val obj = JSONObject().apply {
                put("id", ex.id)
                put("name", ex.name)
                put("category", ex.category)
                put("muscleGroup", ex.muscleGroup)
                put("equipment", ex.equipment)
                put("difficulty", ex.difficulty)
                put("trackingType", ex.trackingType.name)
                put("restSeconds", ex.restSeconds)
                put("notes", ex.notes)
                put("instructions", ex.instructions)
                put("breathingCue", ex.breathingCue)
                put("isLeftRight", ex.isLeftRight)
                put("illustrationKey", ex.illustrationKey)
                val setsArr = JSONArray()
                ex.sets.forEach { s ->
                    setsArr.put(JSONObject().apply {
                        put("id", s.id)
                        put("type", s.type.code)
                        put("weightKg", s.weightKg.toDouble())
                        put("reps", s.reps)
                        put("durationSec", s.durationSec)
                        put("distanceKm", s.distanceKm.toDouble())
                    })
                }
                put("sets", setsArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeExercises(json: String, fallbackRoutine: TrainingRoutineEntity? = null): List<CustomExercise> {
        if (json.isNotBlank()) {
            try {
                val arr = JSONArray(json)
                val out = mutableListOf<CustomExercise>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val setsArr = o.optJSONArray("sets") ?: JSONArray()
                    val sets = mutableListOf<CustomSet>()
                    for (j in 0 until setsArr.length()) {
                        val s = setsArr.getJSONObject(j)
                        sets.add(
                            CustomSet(
                                id = s.optString("id", UUID.randomUUID().toString()),
                                type = ExerciseSetType.fromCode(s.optString("type", "N")),
                                weightKg = s.optDouble("weightKg", 0.0).toFloat(),
                                reps = s.optInt("reps", 10).coerceAtLeast(1),
                                durationSec = s.optInt("durationSec", 45).coerceAtLeast(5),
                                distanceKm = s.optDouble("distanceKm", 0.0).toFloat()
                            )
                        )
                    }
                    val cat = o.optString("category", fallbackRoutine?.category ?: "Strength")
                    out.add(
                        CustomExercise(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", ""),
                            category = cat,
                            muscleGroup = o.optString("muscleGroup", "Full Body"),
                            equipment = o.optString("equipment", "Bodyweight"),
                            difficulty = o.optString("difficulty", "Beginner"),
                            trackingType = TrackingType.fromName(o.optString("trackingType", "REPS")),
                            restSeconds = o.optInt("restSeconds", 60).coerceIn(0, 600),
                            notes = o.optString("notes", ""),
                            instructions = o.optString("instructions", ""),
                            breathingCue = o.optString("breathingCue", ""),
                            isLeftRight = o.optBoolean("isLeftRight", false),
                            illustrationKey = o.optString("illustrationKey", TrainingCategory.fromLabel(cat).illustrationKey),
                            sets = if (sets.isEmpty()) listOf(CustomSet()) else sets
                        )
                    )
                }
                if (out.isNotEmpty()) return out
            } catch (_: Exception) {
                // Fall back to legacy comma-separated text
            }
        }
        if (fallbackRoutine != null && fallbackRoutine.exercisesText.isNotBlank()) {
            val names = fallbackRoutine.exercisesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val cat = TrainingCategory.fromLabel(fallbackRoutine.category)
            return names.map { nm ->
                CustomExercise(
                    name = nm,
                    category = cat.label,
                    muscleGroup = cat.label,
                    trackingType = cat.defaultTracking,
                    illustrationKey = cat.illustrationKey,
                    restSeconds = fallbackRoutine.restSeconds.coerceIn(0, 300),
                    sets = List(fallbackRoutine.sets.coerceIn(1, 10)) {
                        CustomSet(reps = fallbackRoutine.reps.coerceIn(1, 200))
                    }
                )
            }
        }
        return emptyList()
    }
}

object OptionalPresets {
    val muscleGroups = listOf(
        "Chest", "Back", "Legs", "Shoulders", "Arms", "Core",
        "Full Body", "Cardio", "Neck", "Hips", "Hamstrings",
        "Quadriceps", "Calves", "Ankles", "Wrists", "Balance"
    )
    val equipments = listOf(
        "Bodyweight", "Mat", "Dumbbell", "Barbell", "Kettlebell",
        "Resistance Band", "Pull-up Bar", "Cable", "Machine", "Jump Rope", "Other"
    )
    val difficulties = listOf("Beginner", "Intermediate", "All Levels")
    val habitColors = listOf(0xFF438BFF, 0xFF8B7CFF, 0xFF22C55E, 0xFFF59E0B, 0xFFEF4444, 0xFF38BDF8)

    data class ExercisePreset(val name: String, val muscle: String, val equipment: String, val tracking: TrackingType, val defaultRest: Int)

    val exercises: List<ExercisePreset> = listOf(
        ExercisePreset("Push-ups", "Chest", "Bodyweight", TrackingType.REPS, 60),
        ExercisePreset("Bench Press", "Chest", "Barbell", TrackingType.WEIGHT_REPS, 90),
        ExercisePreset("Pull-ups", "Back", "Bodyweight", TrackingType.REPS, 90),
        ExercisePreset("Dumbbell Row", "Back", "Dumbbell", TrackingType.WEIGHT_REPS, 75),
        ExercisePreset("Bodyweight Squats", "Legs", "Bodyweight", TrackingType.REPS, 60),
        ExercisePreset("Barbell Squat", "Legs", "Barbell", TrackingType.WEIGHT_REPS, 120),
        ExercisePreset("Romanian Deadlift", "Legs", "Dumbbell", TrackingType.WEIGHT_REPS, 90),
        ExercisePreset("Shoulder Press", "Shoulders", "Dumbbell", TrackingType.WEIGHT_REPS, 75),
        ExercisePreset("Plank Hold", "Core", "Bodyweight", TrackingType.TIMED, 45),
        ExercisePreset("Dead Hang", "Back", "Bodyweight", TrackingType.TIMED, 60),
        ExercisePreset("Hip Flexor Stretch", "Hips", "Bodyweight", TrackingType.STRETCH_HOLD, 30),
        ExercisePreset("Jump Rope", "Cardio", "Jump Rope", TrackingType.CARDIO_DISTANCE, 45)
    )

    data class HabitPreset(val name: String, val goalType: String, val target: Int, val unit: String, val timeOfDay: String)

    val habits: List<HabitPreset> = listOf(
        HabitPreset("Drink Water", "COUNT", 8, "glasses", "ANYTIME"),
        HabitPreset("Read Books", "COUNT", 20, "pages", "EVENING"),
        HabitPreset("Morning Walk", "TIMER", 20, "min", "MORNING"),
        HabitPreset("Deep Focus Block", "TIMER", 45, "min", "MORNING"),
        HabitPreset("Journal Reflection", "CHECK", 1, "entry", "NIGHT"),
        HabitPreset("No Doomscrolling", "CHECK", 1, "day", "ANYTIME")
    )
}
