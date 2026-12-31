package com.example.data.local

/**
 * Seed data for Gym Pilot by MuKka reflecting all 9 update requirements:
 * - Default 3 sets for active exercises (and 3 rounds for supersets).
 * - Day 1: Standing Chest Fly replaces Incline Chest Press; Seated Row Machine replaces Multi-Hip Machine
 *   (replaced exercises are preserved as archived records so history is never deleted or merged).
 * - Day 2: Wrist & Forearm Exercise added after Seated Shoulder Press (reference) with order = 4 and minimalLabelMode = true.
 * - Day 3: Glute Drive Machine added and paired with Seated Calf Raise as Superset 3.
 * - Finisher: Temporary-labeled "Abdominal Exercise" (3 sets default).
 */
object GymPilotSeedData {

    const val ID_DAY1_OLD_INCLINE = "day1_03"
    const val ID_DAY1_STANDING_FLY = "day1_03_standing_fly"
    const val ID_DAY1_OLD_MULTI_HIP = "day1_06"
    const val ID_DAY1_SEATED_ROW = "day1_06_seated_row"
    const val ID_DAY2_WRIST_FOREARM = "day2_wrist_forearm"
    const val ID_DAY3_HIP_ABDUCTOR_ADDUCTOR = "day3_04"
    const val ID_DAY3_SEATED_CALF = "day3_05"
    const val ID_DAY3_GLUTE_DRIVE = "day3_06_glute_drive"
    const val ID_FINISHER_ABS = "finisher_abs"

    /**
     * Returns the fixed directional label for exercises with distinct set halves.
     * Hip Abductor / Adductor: Sets 1-3 = OPEN, Sets 4-6 = CLOSE.
     */
    fun defaultSetLabel(exerciseId: String, setNumber: Int): String =
        if (exerciseId == ID_DAY3_HIP_ABDUCTOR_ADDUCTOR) {
            when (setNumber) {
                in 1..3 -> "OPEN"
                in 4..6 -> "CLOSE"
                else -> ""
            }
        } else {
            ""
        }

    val days: List<WorkoutDayEntity> = listOf(
        WorkoutDayEntity(
            id = "day1",
            order = 1,
            title = "Chest & Back",
            subtitle = "Day 1",
            suggestedNextDayId = "day2"
        ),
        WorkoutDayEntity(
            id = "day2",
            order = 2,
            title = "Full Arms",
            subtitle = "Day 2",
            suggestedNextDayId = "day3"
        ),
        WorkoutDayEntity(
            id = "day3",
            order = 3,
            title = "Full Legs",
            subtitle = "Day 3",
            suggestedNextDayId = "day1"
        )
    )

    val exercises: List<ExerciseEntity> = listOf(
        // --- Day 1: Chest & Back ---
        ExerciseEntity(
            id = "day1_01",
            dayId = "day1",
            order = 1,
            name = "Pec Deck / Rear Delt",
            imagePath = "gym_pilot_reference/day1/01_pec_deck_rear_delt.png",
            targetMuscles = "Pectorals, Rear Deltoids",
            muscleKeys = "chest,rear_delts",
            explanation = "Adjust seat height so handles align with mid-chest. Control the squeeze in front for pectorals or face the pad for rear deltoids.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day1_02",
            dayId = "day1",
            order = 2,
            name = "Seated Cable Row",
            imagePath = "gym_pilot_reference/day1/02_seated_cable_row.png",
            targetMuscles = "Upper Back / Lats, Biceps",
            muscleKeys = "lats,upper_back,biceps",
            explanation = "Keep your chest tall and shoulders down. Pull the handle toward your lower ribs and pause briefly while squeezing your shoulder blades.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        // Archived historical record (preserved separately, never deleted or merged)
        ExerciseEntity(
            id = ID_DAY1_OLD_INCLINE,
            dayId = "day1",
            order = 3,
            name = "Incline Chest Press",
            imagePath = "gym_pilot_reference/day1/03_incline_chest_press.png",
            targetMuscles = "Upper Chest, Anterior Deltoids, Triceps",
            muscleKeys = "chest,front_delts,triceps",
            explanation = "Historical exercise record replaced by Standing Chest Fly.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true,
            isArchived = true
        ),
        // Active Day 1 replacement #3 (Mod 4)
        ExerciseEntity(
            id = ID_DAY1_STANDING_FLY,
            dayId = "day1",
            order = 3,
            name = "Standing Chest Fly",
            imagePath = "gym_pilot_reference/updates/chest_standing_fly.jpeg",
            targetMuscles = "Pectorals, Anterior Deltoids",
            muscleKeys = "chest,front_delts",
            explanation = "Stand centered with a staggered stance and slight elbow bend. Bring both handles smoothly forward in an arc, squeezing the chest before returning under control.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true,
            isArchived = false,
            replacesExerciseId = ID_DAY1_OLD_INCLINE
        ),
        ExerciseEntity(
            id = "day1_04",
            dayId = "day1",
            order = 4,
            name = "Lat Pulldown",
            imagePath = "gym_pilot_reference/day1/04_lat_pulldown.png",
            targetMuscles = "Lats, Upper Back, Biceps",
            muscleKeys = "lats,upper_back,biceps",
            explanation = "Grip slightly wider than shoulder width. Drive elbows down toward your sides and bring the bar to upper chest height with control.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day1_05",
            dayId = "day1",
            order = 5,
            name = "Seated Chest Press",
            imagePath = "gym_pilot_reference/day1/05_seated_chest_press.png",
            targetMuscles = "Chest, Anterior Deltoids, Triceps",
            muscleKeys = "chest,front_delts,triceps",
            explanation = "Align handles at mid-chest level. Press forward steadily and return slowly to a comfortable stretch.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        // Archived historical record (preserved separately, never deleted or merged)
        ExerciseEntity(
            id = ID_DAY1_OLD_MULTI_HIP,
            dayId = "day1",
            order = 6,
            name = "Multi-Hip Machine",
            imagePath = "gym_pilot_reference/day1/06_multi_hip_machine.png",
            targetMuscles = "Hip Abductors / Adductors, Glutes",
            muscleKeys = "hips,glutes",
            explanation = "Historical exercise record replaced by Seated Row Machine.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true,
            isArchived = true
        ),
        // Active Day 1 replacement #6 (Mod 5)
        ExerciseEntity(
            id = ID_DAY1_SEATED_ROW,
            dayId = "day1",
            order = 6,
            name = "Seated Row Machine",
            imagePath = "gym_pilot_reference/updates/back_seated_row.jpeg",
            targetMuscles = "Upper Back, Lats, Biceps",
            muscleKeys = "upper_back,lats,biceps",
            explanation = "Keep chest tall and torso steady. Pull smoothly through your elbows toward your torso, squeezing the upper back at peak contraction.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true,
            isArchived = false,
            replacesExerciseId = ID_DAY1_OLD_MULTI_HIP
        ),

        // --- Day 2: Full Arms ---
        ExerciseEntity(
            id = "day2_01",
            dayId = "day2",
            order = 1,
            name = "Cable Lateral Raise",
            imagePath = "gym_pilot_reference/day2/01_cable_lateral_raise.png",
            targetMuscles = "Lateral Deltoid",
            muscleKeys = "side_delts",
            explanation = "Set the pulley low. Raise your arm smoothly to shoulder height with a slight elbow bend and control the descent.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_02",
            dayId = "day2",
            order = 2,
            name = "Chest Press Machine",
            imagePath = "gym_pilot_reference/day2/02_chest_press_machine.png",
            targetMuscles = "Pectorals, Anterior Deltoids, Triceps",
            muscleKeys = "chest,front_delts,triceps",
            explanation = "Keep back flat against the pad and wrists neutral. Push forward evenly and avoid shrugging your shoulders.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_03",
            dayId = "day2",
            order = 3,
            name = "Biceps Curl Machine",
            imagePath = "gym_pilot_reference/day2/03_biceps_curl_machine.png",
            targetMuscles = "Biceps",
            muscleKeys = "biceps",
            explanation = "Rest upper arms solidly on the preacher pad and align elbows with the machine pivot. Curl smoothly and lower with control.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_04",
            dayId = "day2",
            order = 4,
            name = "Triceps Pushdown",
            imagePath = "gym_pilot_reference/day2/04_triceps_pushdown.png",
            targetMuscles = "Triceps",
            muscleKeys = "triceps",
            explanation = "Tuck elbows close to your ribs and keep shoulders steady. Extend your forearms fully downward and squeeze the triceps.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_05",
            dayId = "day2",
            order = 5,
            name = "Utility Bench",
            imagePath = "gym_pilot_reference/day2/05_utility_bench.png",
            targetMuscles = "Configurable (depends on exercise selected)",
            muscleKeys = "biceps,triceps,front_delts",
            explanation = "Configurable station — tap Edit Exercise to customize the movement name, targeted muscles, and personal cues.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_06",
            dayId = "day2",
            order = 6,
            name = "Cable Chest Fly",
            imagePath = "gym_pilot_reference/day2/06_cable_chest_fly.png",
            targetMuscles = "Pectorals, Anterior Deltoids",
            muscleKeys = "chest,front_delts",
            explanation = "Step into a stable staggered stance with soft elbows. Bring handles together in an arc across the chest and pause at contraction.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day2_07",
            dayId = "day2",
            order = 7,
            name = "Seated Shoulder Press (reference)",
            imagePath = "gym_pilot_reference/day2/07_seated_shoulder_press.png",
            targetMuscles = "Deltoids, Triceps",
            muscleKeys = "front_delts,side_delts,triceps",
            explanation = "Adjust seat so handles start near ear level. Brace your core, press overhead smoothly, and lower under control.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        // Mod 6: New independent exercise placed after Seated Shoulder Press (reference),
        // labeled with minimalLabelMode = true so ONLY the exercise name is shown beside the image.
        ExerciseEntity(
            id = ID_DAY2_WRIST_FOREARM,
            dayId = "day2",
            order = 4,
            name = "Wrist & Forearm Exercise",
            imagePath = "gym_pilot_reference/updates/arms_wrist_forearm.jpeg",
            targetMuscles = "Forearms",
            muscleKeys = "forearms",
            explanation = "Perform controlled wrist and forearm repetitions with steady tension and full range of motion.",
            defaultSets = 3,
            defaultReps = 12,
            isEditable = true,
            isArchived = false,
            minimalLabelMode = true
        ),

        // --- Day 3: Full Legs ---
        ExerciseEntity(
            id = "day3_01",
            dayId = "day3",
            order = 1,
            name = "Leg Extension",
            imagePath = "gym_pilot_reference/day3/01_leg_extension.png",
            targetMuscles = "Quadriceps",
            muscleKeys = "quads",
            explanation = "Align knee joint with the pivot and place the roller pad above your ankles. Extend smoothly and pause briefly at the top.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day3_02",
            dayId = "day3",
            order = 2,
            name = "Leg Press",
            imagePath = "gym_pilot_reference/day3/02_leg_press.png",
            targetMuscles = "Quadriceps, Hamstrings, Glutes",
            muscleKeys = "quads,hamstrings,glutes",
            explanation = "Place feet shoulder-width on the sled and keep lower back pressed into the pad. Lower under control and press through mid-foot without locking knees.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = "day3_03",
            dayId = "day3",
            order = 3,
            name = "Seated Leg Curl",
            imagePath = "gym_pilot_reference/day3/03_seated_leg_curl.png",
            targetMuscles = "Hamstrings",
            muscleKeys = "hamstrings",
            explanation = "Secure the thigh pad firmly above your knees. Pull heels back underneath the seat and return slowly.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = ID_DAY3_HIP_ABDUCTOR_ADDUCTOR,
            dayId = "day3",
            order = 4,
            name = "Hip Abductor / Adductor",
            imagePath = "gym_pilot_reference/day3/04_hip_abductor_adductor.png",
            targetMuscles = "Adductors, Abductors",
            muscleKeys = "hips,glutes",
            explanation = "Sit upright against the backrest. Sets 1–3: OPEN (abductors outward). Sets 4–6: CLOSE (adductors inward) with steady breathing.",
            defaultSets = 6,
            defaultReps = 10,
            isEditable = true
        ),
        ExerciseEntity(
            id = ID_DAY3_SEATED_CALF,
            dayId = "day3",
            order = 5,
            name = "Seated Calf Raise",
            imagePath = "gym_pilot_reference/day3/05_seated_calf_raise.png",
            targetMuscles = "Calves",
            muscleKeys = "calves",
            explanation = "Rest the balls of your feet on the platform with the pad above your knees. Lower heels into a stretch, then press up smoothly onto your toes.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),
        // Mod 7: Glute Drive Machine paired with Seated Calf Raise as Superset 3
        ExerciseEntity(
            id = ID_DAY3_GLUTE_DRIVE,
            dayId = "day3",
            order = 6,
            name = "Glute Drive Machine",
            imagePath = "gym_pilot_reference/updates/back2_glute_drive.jpeg",
            targetMuscles = "Glutes, Hamstrings",
            muscleKeys = "glutes,hamstrings",
            explanation = "Secure the belt snugly across your hips and plant feet firmly on the platform. Drive hips upward to full extension and squeeze glutes at the top.",
            defaultSets = 3,
            defaultReps = 10,
            isEditable = true
        ),

        // --- End-of-Workout Finisher (All Days) - Temporary Label (Mod 9) ---
        ExerciseEntity(
            id = ID_FINISHER_ABS,
            dayId = "finisher",
            order = 1,
            name = "Abdominal Exercise",
            imagePath = "gym_pilot_reference/updates/abdominal_exercise.jpeg",
            targetMuscles = "Core, Abdominals",
            muscleKeys = "abs,core",
            explanation = "End-of-workout abdominal exercise finisher. Log independent weight and reps per set.",
            defaultSets = 3,
            defaultReps = 15,
            isEditable = true
        )
    )

    fun defaultGroupsForDay(dayId: String): List<ExerciseGroupEntity> = when (dayId) {
        "day1" -> listOf(
            ExerciseGroupEntity("day1_g1", "day1", "Superset 1", "superset", "day1_01,day1_02", 1),
            ExerciseGroupEntity("day1_g2", "day1", "Superset 2", "superset", "$ID_DAY1_STANDING_FLY,day1_04", 2),
            ExerciseGroupEntity("day1_g3", "day1", "Superset 3", "superset", "day1_05,$ID_DAY1_SEATED_ROW", 3)
        )
        "day2" -> listOf(
            ExerciseGroupEntity("day2_g1", "day2", "Superset 1", "superset", "day2_01,day2_02", 1),
            ExerciseGroupEntity("day2_g2", "day2", "Superset 2", "superset", "day2_03,day2_04", 2),
            ExerciseGroupEntity("day2_g3", "day2", "Superset 3", "superset", "day2_05,day2_06", 3),
            ExerciseGroupEntity("day2_g4", "day2", "Standalone", "standalone", "day2_07", 4),
            ExerciseGroupEntity("day2_g5", "day2", "Standalone", "standalone", ID_DAY2_WRIST_FOREARM, 5)
        )
        "day3" -> listOf(
            ExerciseGroupEntity("day3_g1", "day3", "Superset 1", "superset", "day3_01,day3_02", 1),
            ExerciseGroupEntity("day3_g2", "day3", "Superset 2", "superset", "day3_03,day3_04", 2),
            ExerciseGroupEntity("day3_g3", "day3", "Superset 3", "superset", "$ID_DAY3_SEATED_CALF,$ID_DAY3_GLUTE_DRIVE", 3)
        )
        else -> emptyList()
    }

    val allDefaultGroups: List<ExerciseGroupEntity> =
        defaultGroupsForDay("day1") + defaultGroupsForDay("day2") + defaultGroupsForDay("day3")
}
