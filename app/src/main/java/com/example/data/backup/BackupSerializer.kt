package com.example.data.backup

import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.CardioEntryEntity
import com.example.data.local.ExerciseEntity
import com.example.data.local.ExerciseGroupEntity
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.prefs.UserSettings
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class GymPilotBackupPayload(
    val schemaVersion: Int = 4,
    val appName: String = "Gym Pilot by MuKka",
    val exportedAt: Long = System.currentTimeMillis(),
    val days: List<WorkoutDayEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val groups: List<ExerciseGroupEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val setLogs: List<SetLogEntity> = emptyList(),
    val cardioEntries: List<CardioEntryEntity> = emptyList(),
    val plankEntries: List<PlankEntryEntity> = emptyList(),
    val betweenSetPlanks: List<BetweenSetPlankEntity> = emptyList(),
    val settings: UserSettings? = null
)

object BackupSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(GymPilotBackupPayload::class.java).indent("  ")

    fun toJson(payload: GymPilotBackupPayload): String = adapter.toJson(payload)

    fun fromJson(json: String): Result<GymPilotBackupPayload> = runCatching {
        val parsed = adapter.fromJson(json)
            ?: throw IllegalArgumentException("Empty or invalid backup JSON.")
        require(parsed.schemaVersion >= 1) { "Unsupported backup schema version." }
        parsed
    }
}
