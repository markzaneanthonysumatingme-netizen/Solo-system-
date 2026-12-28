package com.example.data.repository

import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.RoutineTemplate
import com.example.data.model.TrackingType

/**
 * Curated offline personal movement library across all 11 workout categories,
 * plus dedicated Stretching, Yoga, and Mobility sub-categories and starter sequences.
 * Strictly wellness & movement focused — no calorie/weight-loss/appearance scoring.
 */
object TrainingCatalog {

    val stretchingCategories = listOf(
        "Full Body", "Neck", "Shoulders", "Chest", "Back", "Arms",
        "Hips", "Hamstrings", "Quadriceps", "Calves", "Morning Stretch", "Evening Stretch"
    )

    val yogaCategories = listOf(
        "Beginner Yoga", "Morning Yoga", "Evening Yoga", "Full Body Yoga",
        "Gentle Yoga", "Relaxation Yoga", "Balance and Mobility"
    )

    val mobilityCategories = listOf(
        "Shoulder Mobility", "Hip Mobility", "Ankle Mobility",
        "Wrist Mobility", "Back Mobility", "Full Body Mobility"
    )

    val builtInExercises: List<ExerciseLibraryItem> = listOf(
        // ---- STRENGTH ----
        ExerciseLibraryItem(
            id = "ex_bench_press", name = "Barbell Bench Press", category = "Strength",
            muscleGroup = "Chest", equipment = "Barbell", difficulty = "Intermediate",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 4, defaultReps = 8, defaultRestSec = 90,
            instructions = "Lie flat with feet planted. Lower the bar smoothly to mid-chest, pause briefly, and press straight up keeping shoulder blades retracted.",
            illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_barbell_squat", name = "Barbell Back Squat", category = "Strength",
            muscleGroup = "Legs", equipment = "Barbell", difficulty = "Intermediate",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 4, defaultReps = 6, defaultRestSec = 120,
            instructions = "Brace your core and keep chest tall. Sit hips back and down until thighs are parallel, then drive firmly through mid-foot.",
            illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_rdl", name = "Romanian Deadlift", category = "Strength",
            muscleGroup = "Hamstrings", equipment = "Dumbbell", difficulty = "Beginner",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 90,
            instructions = "Hinge at the hips with a soft bend in your knees, sliding dumbbells close down the thighs until you feel a hamstring stretch. Return smoothly.",
            illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_db_row", name = "Single-Arm Dumbbell Row", category = "Strength",
            muscleGroup = "Back", equipment = "Dumbbell", difficulty = "Beginner",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 75,
            instructions = "Support one hand on a bench, spine neutral. Pull the dumbbell toward your hip, squeezing your shoulder blade back before lowering under control.",
            isLeftRight = true, illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_shoulder_press", name = "Overhead Dumbbell Press", category = "Strength",
            muscleGroup = "Shoulders", equipment = "Dumbbell", difficulty = "Beginner",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 75,
            instructions = "Hold dumbbells at shoulder height with braced core. Press smoothly overhead without arching your lower back, then lower with control.",
            illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_bicep_curl", name = "Dumbbell Bicep Curl", category = "Strength",
            muscleGroup = "Arms", equipment = "Dumbbell", difficulty = "Beginner",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 3, defaultReps = 12, defaultRestSec = 60,
            instructions = "Keep elbows tucked near your ribs. Curl weights smoothly upward, pause at the top, and lower slowly.",
            illustrationKey = "strength"
        ),
        ExerciseLibraryItem(
            id = "ex_goblet_squat", name = "Goblet Squat", category = "Strength",
            muscleGroup = "Quadriceps", equipment = "Kettlebell", difficulty = "Beginner",
            trackingType = TrackingType.WEIGHT_REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 75,
            instructions = "Hold a kettlebell or dumbbell close at chest height. Lower into a deep upright squat with elbows inside knees, then stand tall.",
            illustrationKey = "strength"
        ),

        // ---- CALISTHENICS ----
        ExerciseLibraryItem(
            id = "ex_pushups", name = "Push-ups", category = "Calisthenics",
            muscleGroup = "Chest", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 12, defaultRestSec = 60,
            instructions = "Hands slightly wider than shoulders, body in one straight line. Lower chest near the floor, elbows angled roughly 45°, and press back up.",
            illustrationKey = "calisthenics"
        ),
        ExerciseLibraryItem(
            id = "ex_pullups", name = "Pull-ups", category = "Calisthenics",
            muscleGroup = "Back", equipment = "Pull-up Bar", difficulty = "Intermediate",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 6, defaultRestSec = 90,
            instructions = "Start from a controlled dead hang. Pull your chest toward the bar by driving elbows down and back, then lower all the way with control.",
            illustrationKey = "calisthenics"
        ),
        ExerciseLibraryItem(
            id = "ex_bw_squat", name = "Bodyweight Squats", category = "Calisthenics",
            muscleGroup = "Legs", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 15, defaultRestSec = 60,
            instructions = "Feet shoulder-width apart, toes slightly out. Lower hips smoothly while keeping knees tracking over toes, then drive back up.",
            illustrationKey = "calisthenics"
        ),
        ExerciseLibraryItem(
            id = "ex_dips", name = "Bench / Chair Dips", category = "Calisthenics",
            muscleGroup = "Arms", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 60,
            instructions = "Hands on a sturdy edge, shoulders down away from ears. Bend elbows back until upper arms are near parallel, then press cleanly up.",
            illustrationKey = "calisthenics"
        ),
        ExerciseLibraryItem(
            id = "ex_plank", name = "Forearm Plank Hold", category = "Calisthenics",
            muscleGroup = "Core", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.TIMED, defaultSets = 3, defaultDurationSec = 45, defaultRestSec = 45,
            instructions = "Elbows directly beneath shoulders, glutes and core engaged. Keep neck neutral and breathe steadily without sagging at the hips.",
            breathingCue = "Steady nasal inhale 4s, exhale 4s", illustrationKey = "calisthenics"
        ),
        ExerciseLibraryItem(
            id = "ex_dead_hang", name = "Dead Hang", category = "Calisthenics",
            muscleGroup = "Back", equipment = "Pull-up Bar", difficulty = "Beginner",
            trackingType = TrackingType.TIMED, defaultSets = 2, defaultDurationSec = 30, defaultRestSec = 60,
            instructions = "Grip the bar firmly shoulder-width apart and let your spine lengthen softly while keeping shoulders mildly engaged.",
            illustrationKey = "calisthenics"
        ),

        // ---- STRETCHING ----
        ExerciseLibraryItem(
            id = "st_neck_tilt", name = "Lateral Neck Release", category = "Stretching", subCategory = "Neck",
            muscleGroup = "Neck", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 30, defaultRestSec = 10,
            instructions = "Sit or stand tall. Gently draw one ear toward the same shoulder while letting the opposite shoulder soften downward.",
            breathingCue = "Exhale gently to soften tension", isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_cross_shoulder", name = "Cross-Body Shoulder Stretch", category = "Stretching", subCategory = "Shoulders",
            muscleGroup = "Shoulders", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 30, defaultRestSec = 10,
            instructions = "Draw one straight arm smoothly across your chest, supporting lightly above or below the elbow while keeping shoulders relaxed.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_chest_opener", name = "Doorway Chest Opener", category = "Stretching", subCategory = "Chest",
            muscleGroup = "Chest", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Place forearms on a doorway or open arms behind you. Step gently forward until you feel an open stretch across the front chest.",
            breathingCue = "Open ribcage on each inhale", illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_child_back", name = "Extended Child's Back Stretch", category = "Stretching", subCategory = "Back",
            muscleGroup = "Back", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "Kneel with hips settled toward heels and walk hands forward long on the mat. Rest your forehead down and soften the upper back.",
            breathingCue = "Slow deep belly breaths", illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_tricep_arm", name = "Overhead Triceps Stretch", category = "Stretching", subCategory = "Arms",
            muscleGroup = "Arms", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 30, defaultRestSec = 10,
            instructions = "Reach one hand down between your shoulder blades and gently guide the elbow back with the opposite hand.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_hip_flexor", name = "Kneeling Hip Flexor Stretch", category = "Stretching", subCategory = "Hips",
            muscleGroup = "Hips", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Start in a half-kneeling stance. Tuck your tailbone gently under and shift hips slightly forward until the front of the hip opens.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_hamstring_fold", name = "Seated Hamstring Reach", category = "Stretching", subCategory = "Hamstrings",
            muscleGroup = "Hamstrings", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Extend legs ahead with spine tall. Hinge forward from the hips rather than rounding the back, reaching comfortably toward shins or toes.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_quad_standing", name = "Standing Quad Stretch", category = "Stretching", subCategory = "Quadriceps",
            muscleGroup = "Quadriceps", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 35, defaultRestSec = 10,
            instructions = "Hold a wall or balance tall. Bring one heel smoothly toward your glutes, keeping both knees together and hips level.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_calf_wall", name = "Wall Calf Stretch", category = "Stretching", subCategory = "Calves",
            muscleGroup = "Calves", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 35, defaultRestSec = 10,
            instructions = "Step one foot back with heel pressed softly down and back knee straight. Lean forward lightly until you feel a calm stretch in the calf.",
            isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_morning_reach", name = "Full-Body Morning Reach", category = "Stretching", subCategory = "Morning Stretch",
            muscleGroup = "Full Body", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 30, defaultRestSec = 10,
            instructions = "Interlace fingers overhead, lengthen tall through both sides of your torso, then gently lean right and left with relaxed breath.",
            illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_evening_twist", name = "Supine Spinal Twist", category = "Stretching", subCategory = "Evening Stretch",
            muscleGroup = "Back", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "Lie on your back, draw one knee across the body while resting both shoulders softly toward the mat. Gaze comfortably away from the knee.",
            breathingCue = "Long slow 5-second exhales", isLeftRight = true, illustrationKey = "stretch"
        ),
        ExerciseLibraryItem(
            id = "st_full_body_fold", name = "Standing Forward Fold", category = "Stretching", subCategory = "Full Body",
            muscleGroup = "Full Body", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Soften your knees generously, hinge at the hips, and let your torso and head hang effortlessly downward to release the spine.",
            illustrationKey = "stretch"
        ),

        // ---- YOGA ----
        ExerciseLibraryItem(
            id = "yg_mountain", name = "Mountain Pose (Tadasana)", category = "Yoga", subCategory = "Beginner Yoga",
            muscleGroup = "Full Body", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 45, defaultRestSec = 5,
            instructions = "Stand grounded with feet hip-width apart. Lengthen upward through the crown of the head, palms softly open by your sides.",
            breathingCue = "Inhale 4s lifting tall, exhale 4s grounding", illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_cat_cow", name = "Cat–Cow Flow", category = "Yoga", subCategory = "Morning Yoga",
            muscleGroup = "Back", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 60, defaultRestSec = 5,
            instructions = "On hands and knees, alternate smoothly between lifting the gaze with a soft belly drop (Cow) and rounding the spine upward (Cat).",
            breathingCue = "Inhale into Cow, exhale into Cat", illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_down_dog", name = "Downward-Facing Dog", category = "Yoga", subCategory = "Full Body Yoga",
            muscleGroup = "Full Body", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "Press palms firmly into the mat and lift hips high toward an inverted V. Keep knees slightly soft so the spine stays long.",
            breathingCue = "Slow even breaths through the nose", illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_warrior2", name = "Warrior II", category = "Yoga", subCategory = "Full Body Yoga",
            muscleGroup = "Legs", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Step wide, bend front knee over ankle, extend arms calmly parallel to the floor, and gaze softly over the front fingertips.",
            breathingCue = "Steady expansive breath", isLeftRight = true, illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_tree", name = "Tree Pose (Vrksasana)", category = "Yoga", subCategory = "Balance and Mobility",
            muscleGroup = "Balance", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 35, defaultRestSec = 10,
            instructions = "Root through one standing foot and rest the opposite sole gently on your ankle or calf (avoiding the knee joint). Bring palms together at heart.",
            breathingCue = "Soft focal point, unhurried exhale", isLeftRight = true, illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_cobra", name = "Gentle Cobra Pose", category = "Yoga", subCategory = "Gentle Yoga",
            muscleGroup = "Back", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 35, defaultRestSec = 10,
            instructions = "Lying face down, place palms beside your ribs and lift your chest gently without forcing the lower back. Keep shoulders down.",
            breathingCue = "Inhale to gently open chest", illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_legs_wall", name = "Legs Up the Wall", category = "Yoga", subCategory = "Evening Yoga",
            muscleGroup = "Full Body", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 90, defaultRestSec = 0,
            instructions = "Lie comfortably with hips near a wall and rest legs vertically upward. Let arms open wide and jaw unclench.",
            breathingCue = "Inhale 4s, exhale 6s to unwind", illustrationKey = "yoga"
        ),
        ExerciseLibraryItem(
            id = "yg_savasana", name = "Relaxation Pose (Savasana)", category = "Yoga", subCategory = "Relaxation Yoga",
            muscleGroup = "Full Body", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.YOGA_HOLD, defaultDurationSec = 90, defaultRestSec = 0,
            instructions = "Lie flat with palms facing up and feet falling gently outward. Let every muscle group soften without trying to hold posture.",
            breathingCue = "Natural unforced quiet breath", illustrationKey = "yoga"
        ),

        // ---- MOBILITY ----
        ExerciseLibraryItem(
            id = "mb_shoulder_cars", name = "Shoulder Circles (CARs)", category = "Mobility", subCategory = "Shoulder Mobility",
            muscleGroup = "Shoulders", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "Trace slow, controlled full-range circles with one straight arm close to your body while keeping your torso completely still.",
            isLeftRight = true, illustrationKey = "mobility"
        ),
        ExerciseLibraryItem(
            id = "mb_hip_9090", name = "90/90 Hip Switches", category = "Mobility", subCategory = "Hip Mobility",
            muscleGroup = "Hips", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 60, defaultRestSec = 10,
            instructions = "Seated with both knees bent at 90°, smoothly rotate legs from side to side while keeping the chest lifted and movements controlled.",
            illustrationKey = "mobility"
        ),
        ExerciseLibraryItem(
            id = "mb_ankle_rocks", name = "Knee-to-Wall Ankle Rocks", category = "Mobility", subCategory = "Ankle Mobility",
            muscleGroup = "Ankles", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "Half-kneeling facing a wall, keep the front heel glued down and gently glide your knee forward over toes, then ease back.",
            isLeftRight = true, illustrationKey = "mobility"
        ),
        ExerciseLibraryItem(
            id = "mb_wrist_rolls", name = "Wrist Prep & Rocks", category = "Mobility", subCategory = "Wrist Mobility",
            muscleGroup = "Wrists", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 45, defaultRestSec = 10,
            instructions = "On hands and knees, rock gently forward, back, and side to side with fingers spread wide to warm the wrists through comfortable range.",
            illustrationKey = "mobility"
        ),
        ExerciseLibraryItem(
            id = "mb_thoracic", name = "Open-Book Thoracic Rotation", category = "Mobility", subCategory = "Back Mobility",
            muscleGroup = "Back", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 50, defaultRestSec = 10,
            instructions = "Lie on your side with knees stacked. Slowly sweep your top arm open across the room following it with your gaze, then return smoothly.",
            isLeftRight = true, illustrationKey = "mobility"
        ),
        ExerciseLibraryItem(
            id = "mb_world_greatest", name = "World's Greatest Flow", category = "Mobility", subCategory = "Full Body Mobility",
            muscleGroup = "Full Body", equipment = "Mat", difficulty = "Intermediate",
            trackingType = TrackingType.MOBILITY_DURATION, defaultDurationSec = 60, defaultRestSec = 15,
            instructions = "From a deep lunge, drop your inner elbow near the ankle, then open that same arm toward the ceiling while tracking with your eyes.",
            isLeftRight = true, illustrationKey = "mobility"
        ),

        // ---- CARDIO ----
        ExerciseLibraryItem(
            id = "cd_easy_run", name = "Steady Jog / Run", category = "Cardio",
            muscleGroup = "Cardio", equipment = "Bodyweight", difficulty = "All Levels",
            trackingType = TrackingType.CARDIO_DISTANCE, defaultDurationSec = 1200, defaultDistanceKm = 3.0f, defaultRestSec = 0,
            instructions = "Keep shoulders relaxed, cadence light, and pace conversational throughout your distance or time goal.",
            illustrationKey = "cardio"
        ),
        ExerciseLibraryItem(
            id = "cd_brisk_walk", name = "Brisk Walk", category = "Cardio",
            muscleGroup = "Cardio", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.CARDIO_DISTANCE, defaultDurationSec = 900, defaultDistanceKm = 1.5f, defaultRestSec = 0,
            instructions = "Maintain upright posture and a steady rhythmic arm swing to build gentle aerobic consistency.",
            illustrationKey = "cardio"
        ),
        ExerciseLibraryItem(
            id = "cd_jump_rope", name = "Jump Rope Intervals", category = "Cardio",
            muscleGroup = "Cardio", equipment = "Jump Rope", difficulty = "Intermediate",
            trackingType = TrackingType.TIMED, defaultSets = 4, defaultDurationSec = 60, defaultRestSec = 30,
            instructions = "Stay light on the balls of your feet, elbows close to your sides, rotating from the wrists with calm steady breathing.",
            illustrationKey = "cardio"
        ),
        ExerciseLibraryItem(
            id = "cd_cycling", name = "Outdoor / Indoor Cycling", category = "Cardio",
            muscleGroup = "Cardio", equipment = "Other", difficulty = "All Levels",
            trackingType = TrackingType.CARDIO_DISTANCE, defaultDurationSec = 1500, defaultDistanceKm = 8.0f, defaultRestSec = 0,
            instructions = "Choose smooth resistance and steady RPM to build endurance without knee strain.",
            illustrationKey = "cardio"
        ),

        // ---- PILATES ----
        ExerciseLibraryItem(
            id = "pl_dead_bug", name = "Pilates Dead Bug", category = "Pilates",
            muscleGroup = "Core", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 10, defaultRestSec = 45,
            instructions = "Lie on your back with lower spine gently grounded. Extend opposite arm and leg slowly out, exhale to return with control.",
            breathingCue = "Exhale on reach, inhale on return", illustrationKey = "pilates"
        ),
        ExerciseLibraryItem(
            id = "pl_glute_bridge", name = "Articulated Glute Bridge", category = "Pilates",
            muscleGroup = "Hips", equipment = "Mat", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 12, defaultRestSec = 45,
            instructions = "Roll hips up one vertebra at a time until body forms a clean line from knees to shoulders, then articulate gently back down.",
            illustrationKey = "pilates"
        ),
        ExerciseLibraryItem(
            id = "pl_hundred", name = "Pilates Hundred Prep", category = "Pilates",
            muscleGroup = "Core", equipment = "Mat", difficulty = "Intermediate",
            trackingType = TrackingType.TIMED, defaultSets = 2, defaultDurationSec = 45, defaultRestSec = 30,
            instructions = "Hold legs in tabletop and gently pulse straight arms beside hips while drawing the navel softly inward.",
            illustrationKey = "pilates"
        ),

        // ---- FULL BODY ----
        ExerciseLibraryItem(
            id = "fb_lunges", name = "Alternating Reverse Lunges", category = "Full Body",
            muscleGroup = "Legs", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 12, defaultRestSec = 60,
            instructions = "Step smoothly backward, lowering rear knee softly toward the floor while keeping the front torso tall. Press up to standing.",
            illustrationKey = "full_body"
        ),
        ExerciseLibraryItem(
            id = "fb_burpee_step", name = "Step-Back Squat Thrust", category = "Full Body",
            muscleGroup = "Full Body", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.REPS, defaultSets = 3, defaultReps = 8, defaultRestSec = 60,
            instructions = "Lower hands to the floor, step smoothly back into a plank, step feet back in, and stand tall with arms lifted overhead.",
            illustrationKey = "full_body"
        ),

        // ---- WARM-UP ----
        ExerciseLibraryItem(
            id = "wu_jumping_jacks", name = "Low-Impact Jacks", category = "Warm-up",
            muscleGroup = "Full Body", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.TIMED, defaultSets = 1, defaultDurationSec = 45, defaultRestSec = 15,
            instructions = "Step side-to-side or hop lightly while sweeping arms overhead to gradually elevate circulation.",
            illustrationKey = "warmup"
        ),
        ExerciseLibraryItem(
            id = "wu_arm_swings", name = "Dynamic Arm Swings", category = "Warm-up",
            muscleGroup = "Shoulders", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.TIMED, defaultSets = 1, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Swing arms smoothly across your chest and open wide, alternating which arm crosses on top.",
            illustrationKey = "warmup"
        ),
        ExerciseLibraryItem(
            id = "wu_hip_circles", name = "Standing Hip Circles", category = "Warm-up",
            muscleGroup = "Hips", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.TIMED, defaultSets = 1, defaultDurationSec = 40, defaultRestSec = 10,
            instructions = "Hands on hips, trace slow comfortable circles clockwise and counter-clockwise to prepare the lower back and pelvis.",
            illustrationKey = "warmup"
        ),

        // ---- COOLDOWN ----
        ExerciseLibraryItem(
            id = "co_box_breathing", name = "Box Breathing Recovery", category = "Cooldown",
            muscleGroup = "Full Body", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 60, defaultRestSec = 0,
            instructions = "Sit or lie comfortably with shoulders relaxed. Inhale, hold, exhale, and rest equally to settle your heart rate.",
            breathingCue = "4s inhale · 4s hold · 4s exhale · 4s rest", illustrationKey = "cooldown"
        ),
        ExerciseLibraryItem(
            id = "co_shoulder_roll", name = "Slow Shoulder Unwind", category = "Cooldown",
            muscleGroup = "Shoulders", equipment = "Bodyweight", difficulty = "Beginner",
            trackingType = TrackingType.STRETCH_HOLD, defaultDurationSec = 40, defaultRestSec = 0,
            instructions = "Roll shoulders slowly up, back, and smoothly downward, letting jaw and neck muscles soften completely.",
            illustrationKey = "cooldown"
        )
    )

    val starterTemplates: List<RoutineTemplate> = listOf(
        RoutineTemplate(
            id = "tpl_stretch_morning", name = "Morning Wake-Up Stretch", category = "Stretching", subCategory = "Morning Stretch",
            description = "Gentle full-body opener to start your day clear and loose.",
            durationMinutes = 6, exerciseIds = listOf("st_morning_reach", "st_neck_tilt", "st_chest_opener", "st_hip_flexor", "st_full_body_fold"),
            illustrationKey = "stretch"
        ),
        RoutineTemplate(
            id = "tpl_stretch_evening", name = "Evening Unwind Stretch", category = "Stretching", subCategory = "Evening Stretch",
            description = "Calm holds to release desk and daily tension before rest.",
            durationMinutes = 7, exerciseIds = listOf("st_child_back", "st_cross_shoulder", "st_hamstring_fold", "st_calf_wall", "st_evening_twist"),
            illustrationKey = "stretch"
        ),
        RoutineTemplate(
            id = "tpl_yoga_morning", name = "Morning Gentle Yoga Flow", category = "Yoga", subCategory = "Morning Yoga",
            description = "Guided sequence linking breath, posture, and steady focus.",
            durationMinutes = 10, exerciseIds = listOf("yg_mountain", "yg_cat_cow", "yg_down_dog", "yg_warrior2", "yg_tree", "yg_savasana"),
            illustrationKey = "yoga"
        ),
        RoutineTemplate(
            id = "tpl_yoga_relax", name = "Evening Relaxation Yoga", category = "Yoga", subCategory = "Relaxation Yoga",
            description = "Restorative slow floor poses with calm exhale cues.",
            durationMinutes = 8, exerciseIds = listOf("st_child_back", "yg_cobra", "st_evening_twist", "yg_legs_wall", "yg_savasana"),
            illustrationKey = "yoga"
        ),
        RoutineTemplate(
            id = "tpl_mobility_full", name = "Daily Full Body Mobility", category = "Mobility", subCategory = "Full Body Mobility",
            description = "Crisp joint preparation for shoulders, hips, ankles, wrists, and spine.",
            durationMinutes = 8, exerciseIds = listOf("mb_wrist_rolls", "mb_shoulder_cars", "mb_thoracic", "mb_hip_9090", "mb_ankle_rocks", "mb_world_greatest"),
            illustrationKey = "mobility"
        ),
        RoutineTemplate(
            id = "tpl_strength_full", name = "Essential Full Body Bodyweight", category = "Full Body",
            description = "Zero-equipment strength & control circuit.",
            durationMinutes = 20, exerciseIds = listOf("wu_jumping_jacks", "ex_pushups", "ex_bw_squat", "pl_glute_bridge", "pl_dead_bug", "ex_plank", "co_box_breathing"),
            illustrationKey = "full_body"
        ),
        RoutineTemplate(
            id = "tpl_warmup_quick", name = "5-Min Active Warm-up", category = "Warm-up",
            description = "Quick dynamic prep before any strength or cardio session.",
            durationMinutes = 5, exerciseIds = listOf("wu_jumping_jacks", "wu_arm_swings", "wu_hip_circles", "mb_world_greatest"),
            illustrationKey = "warmup"
        )
    )

    fun findExercise(id: String, customExercises: List<ExerciseLibraryItem>): ExerciseLibraryItem? {
        return builtInExercises.firstOrNull { it.id == id } ?: customExercises.firstOrNull { it.id == id }
    }
}
