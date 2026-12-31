package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WorkoutDayEntity::class,
        ExerciseEntity::class,
        ExerciseGroupEntity::class,
        WorkoutSessionEntity::class,
        SetLogEntity::class,
        CardioEntryEntity::class,
        PlankEntryEntity::class,
        BetweenSetPlankEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class GymPilotDatabase : RoomDatabase() {
    abstract fun dao(): GymPilotDao

    companion object {
        @Volatile
        private var INSTANCE: GymPilotDatabase? = null

        /**
         * Explicit non-destructive migration preserving all existing user workout history,
         * sets, cardio logs, plank logs, and custom edits.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercises ADD COLUMN replacesExerciseId TEXT")
                db.execSQL("ALTER TABLE exercises ADD COLUMN minimalLabelMode INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE set_logs ADD COLUMN status TEXT NOT NULL DEFAULT 'pending'")
                db.execSQL("UPDATE set_logs SET status = CASE WHEN completed = 1 THEN 'completed' ELSE 'pending' END")

                db.execSQL("ALTER TABLE plank_entries ADD COLUMN status TEXT NOT NULL DEFAULT 'completed'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS between_set_planks (
                        id TEXT NOT NULL PRIMARY KEY,
                        sessionId TEXT NOT NULL,
                        exerciseId TEXT NOT NULL,
                        afterSetNumber INTEGER NOT NULL,
                        targetSeconds INTEGER NOT NULL,
                        completedSeconds INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        recordedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Additive non-destructive migration v2 -> v3 adding set-level tracking metadata
         * (setType and restDurationSeconds) while preserving every historical set row intact.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE set_logs ADD COLUMN setType TEXT NOT NULL DEFAULT 'working'")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN restDurationSeconds INTEGER")
            }
        }

        /**
         * Additive non-destructive migration v3 -> v4 adding optional setLabel (e.g., OPEN / CLOSE)
         * while preserving every historical set row intact.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE set_logs ADD COLUMN setLabel TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): GymPilotDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GymPilotDatabase::class.java,
                    "gym_pilot_muck_v1.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
