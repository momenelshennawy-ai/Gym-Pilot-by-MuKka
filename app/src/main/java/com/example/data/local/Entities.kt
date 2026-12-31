package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
@Entity(tableName = "workout_days")
data class WorkoutDayEntity(
    @PrimaryKey val id: String,
    val order: Int,
    val title: String,
    val subtitle: String,
    val suggestedNextDayId: String
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val dayId: String,
    val order: Int,
    val name: String,
    val imagePath: String,
    val targetMuscles: String,
    val muscleKeys: String,
    val explanation: String,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val isEditable: Boolean = true,
    val isArchived: Boolean = false,
    val replacesExerciseId: String? = null,
    val minimalLabelMode: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "exercise_groups")
data class ExerciseGroupEntity(
    @PrimaryKey val id: String,
    val dayId: String,
    val title: String,
    val type: String, // "superset" or "standalone"
    val exerciseIdsCsv: String,
    val order: Int
) {
    fun exerciseIds(): List<String> =
        exerciseIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val dayId: String,
    val startedAt: Long,
    val completedAt: Long? = null,
    val groupsCompletedCsv: String = "",
    val notes: String = ""
) {
    fun completedGroupIds(): Set<String> =
        groupsCompletedCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "set_logs")
data class SetLogEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val setNumber: Int,
    val reps: Int,
    val weight: Double,
    val unit: String,
    val completed: Boolean,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val status: String = if (completed) STATUS_COMPLETED else STATUS_PENDING,
    val setType: String = TYPE_WORKING,
    val restDurationSeconds: Int? = null,
    val setLabel: String = ""
) {
    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_SKIPPED = "skipped"

        const val TYPE_WORKING = "working"
        const val TYPE_WARMUP = "warmup"
        const val TYPE_DROP = "dropset"
        const val TYPE_FAILURE = "failure"

        val allSetTypes: List<String> = listOf(TYPE_WORKING, TYPE_WARMUP, TYPE_DROP, TYPE_FAILURE)
    }

    val isSkipped: Boolean get() = status == STATUS_SKIPPED
    val isWarmup: Boolean get() = setType == TYPE_WARMUP
    val volume: Double get() = if (completed) weight * reps else 0.0
    val effectiveSetLabel: String
        get() = setLabel.ifBlank { GymPilotSeedData.defaultSetLabel(exerciseId, setNumber) }

    val setTypeShortLabel: String
        get() = when (setType) {
            TYPE_WARMUP -> "Warm"
            TYPE_DROP -> "Drop"
            TYPE_FAILURE -> "Fail"
            else -> "Work"
        }

    val setTypeLabel: String
        get() = when (setType) {
            TYPE_WARMUP -> "Warm-up"
            TYPE_DROP -> "Drop Set"
            TYPE_FAILURE -> "Failure"
            else -> "Working"
        }

    fun nextSetType(): String {
        val idx = allSetTypes.indexOf(setType)
        return allSetTypes[(idx + 1) % allSetTypes.size]
    }
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "cardio_entries")
data class CardioEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val afterGroupId: String,
    val type: String, // "treadmill", "jumping_jacks", "high_knees", "custom", "skipped"
    val durationSeconds: Int = 180,
    val speed: Double? = null,
    val count: Int? = null,
    val customText: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "plank_entries")
data class PlankEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val weekNumber: Int,
    val targetSeconds: Int,
    val completedSeconds: Int,
    val completedAt: Long = System.currentTimeMillis(),
    val status: String = STATUS_COMPLETED // "completed" or "skipped"
) {
    companion object {
        const val STATUS_COMPLETED = "completed"
        const val STATUS_SKIPPED = "skipped"
    }

    val isSkipped: Boolean get() = status == STATUS_SKIPPED
}

/**
 * Independent between-set plank records (separate from the end-of-workout weekly progressive plank).
 */
@JsonClass(generateAdapter = true)
@Entity(tableName = "between_set_planks")
data class BetweenSetPlankEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val afterSetNumber: Int,
    val targetSeconds: Int,
    val completedSeconds: Int,
    val status: String, // "completed" or "skipped"
    val recordedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_COMPLETED = "completed"
        const val STATUS_SKIPPED = "skipped"
    }

    val isSkipped: Boolean get() = status == STATUS_SKIPPED
}
