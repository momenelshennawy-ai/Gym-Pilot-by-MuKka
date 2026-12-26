package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GymPilotDao {

    // --- Workout Days ---
    @Query("SELECT * FROM workout_days ORDER BY `order` ASC")
    fun observeDays(): Flow<List<WorkoutDayEntity>>

    @Query("SELECT * FROM workout_days ORDER BY `order` ASC")
    suspend fun getAllDaysOnce(): List<WorkoutDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<WorkoutDayEntity>)

    // --- Exercises ---
    @Query("SELECT * FROM exercises ORDER BY dayId ASC, `order` ASC")
    fun observeAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE dayId = :dayId ORDER BY `order` ASC")
    fun observeExercisesByDay(dayId: String): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :exerciseId LIMIT 1")
    fun observeExercise(exerciseId: String): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises ORDER BY dayId ASC, `order` ASC")
    suspend fun getAllExercisesOnce(): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercisesIgnore(exercises: List<ExerciseEntity>)

    @Update
    suspend fun updateExercise(exercise: ExerciseEntity)

    // --- Exercise Groups ---
    @Query("SELECT * FROM exercise_groups ORDER BY dayId ASC, `order` ASC")
    fun observeAllGroups(): Flow<List<ExerciseGroupEntity>>

    @Query("SELECT * FROM exercise_groups WHERE dayId = :dayId ORDER BY `order` ASC")
    fun observeGroupsByDay(dayId: String): Flow<List<ExerciseGroupEntity>>

    @Query("SELECT * FROM exercise_groups ORDER BY dayId ASC, `order` ASC")
    suspend fun getAllGroupsOnce(): List<ExerciseGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<ExerciseGroupEntity>)

    @Query("DELETE FROM exercise_groups WHERE dayId = :dayId")
    suspend fun deleteGroupsForDay(dayId: String)

    @Transaction
    suspend fun replaceGroupsForDay(dayId: String, groups: List<ExerciseGroupEntity>) {
        deleteGroupsForDay(dayId)
        insertGroups(groups)
    }

    // --- Workout Sessions ---
    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE completedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSession(sessionId: String): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC")
    suspend fun getAllSessionsOnce(): List<WorkoutSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<WorkoutSessionEntity>)

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    // --- Set Logs ---
    @Query("SELECT * FROM set_logs ORDER BY updatedAt ASC")
    fun observeAllSetLogs(): Flow<List<SetLogEntity>>

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY exerciseId ASC, setNumber ASC")
    fun observeSetLogsForSession(sessionId: String): Flow<List<SetLogEntity>>

    @Query("SELECT * FROM set_logs WHERE exerciseId = :exerciseId ORDER BY updatedAt DESC")
    suspend fun getRecentSetLogsForExercise(exerciseId: String): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId AND exerciseId = :exerciseId ORDER BY setNumber ASC")
    suspend fun getSetLogsForSessionExercise(sessionId: String, exerciseId: String): List<SetLogEntity>

    @Query("SELECT * FROM set_logs ORDER BY updatedAt ASC")
    suspend fun getAllSetLogsOnce(): List<SetLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLog(setLog: SetLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetLogs(setLogs: List<SetLogEntity>)

    @Query("DELETE FROM set_logs WHERE id = :setLogId")
    suspend fun deleteSetLogById(setLogId: String)

    @Query("DELETE FROM set_logs WHERE sessionId = :sessionId")
    suspend fun deleteSetLogsForSession(sessionId: String)

    // --- Cardio Entries ---
    @Query("SELECT * FROM cardio_entries ORDER BY recordedAt DESC")
    fun observeAllCardioEntries(): Flow<List<CardioEntryEntity>>

    @Query("SELECT * FROM cardio_entries WHERE sessionId = :sessionId ORDER BY recordedAt ASC")
    fun observeCardioForSession(sessionId: String): Flow<List<CardioEntryEntity>>

    @Query("SELECT * FROM cardio_entries ORDER BY recordedAt ASC")
    suspend fun getAllCardioEntriesOnce(): List<CardioEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCardioEntry(entry: CardioEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCardioEntries(entries: List<CardioEntryEntity>)

    @Query("DELETE FROM cardio_entries WHERE sessionId = :sessionId")
    suspend fun deleteCardioForSession(sessionId: String)

    // --- Plank Entries (End-of-Workout Progressive Finisher) ---
    @Query("SELECT * FROM plank_entries ORDER BY completedAt DESC")
    fun observeAllPlankEntries(): Flow<List<PlankEntryEntity>>

    @Query("SELECT * FROM plank_entries WHERE sessionId = :sessionId LIMIT 1")
    fun observePlankForSession(sessionId: String): Flow<PlankEntryEntity?>

    @Query("SELECT * FROM plank_entries ORDER BY completedAt ASC")
    suspend fun getAllPlankEntriesOnce(): List<PlankEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlankEntry(entry: PlankEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlankEntries(entries: List<PlankEntryEntity>)

    @Query("DELETE FROM plank_entries WHERE sessionId = :sessionId")
    suspend fun deletePlankForSession(sessionId: String)

    // --- Between-Set Plank Entries (Independent 40s Card) ---
    @Query("SELECT * FROM between_set_planks ORDER BY recordedAt DESC")
    fun observeAllBetweenSetPlanks(): Flow<List<BetweenSetPlankEntity>>

    @Query("SELECT * FROM between_set_planks WHERE sessionId = :sessionId ORDER BY recordedAt ASC")
    suspend fun getBetweenSetPlanksForSession(sessionId: String): List<BetweenSetPlankEntity>

    @Query("SELECT * FROM between_set_planks ORDER BY recordedAt ASC")
    suspend fun getAllBetweenSetPlanksOnce(): List<BetweenSetPlankEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBetweenSetPlank(entry: BetweenSetPlankEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBetweenSetPlanks(entries: List<BetweenSetPlankEntity>)

    @Query("DELETE FROM between_set_planks WHERE sessionId = :sessionId")
    suspend fun deleteBetweenSetPlanksForSession(sessionId: String)

    @Transaction
    suspend fun deleteFullSession(sessionId: String) {
        deleteSetLogsForSession(sessionId)
        deleteCardioForSession(sessionId)
        deletePlankForSession(sessionId)
        deleteBetweenSetPlanksForSession(sessionId)
        deleteSessionById(sessionId)
    }

    @Transaction
    suspend fun restoreBackup(
        days: List<WorkoutDayEntity>,
        exercises: List<ExerciseEntity>,
        groups: List<ExerciseGroupEntity>,
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        cardioEntries: List<CardioEntryEntity>,
        plankEntries: List<PlankEntryEntity>,
        betweenSetPlanks: List<BetweenSetPlankEntity> = emptyList()
    ) {
        insertDays(days)
        insertExercises(exercises)
        insertGroups(groups)
        insertSessions(sessions)
        insertSetLogs(setLogs)
        insertCardioEntries(cardioEntries)
        insertPlankEntries(plankEntries)
        insertBetweenSetPlanks(betweenSetPlanks)
    }
}
