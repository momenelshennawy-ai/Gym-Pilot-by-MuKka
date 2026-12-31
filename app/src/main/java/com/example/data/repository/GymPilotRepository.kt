package com.example.data.repository

import com.example.data.backup.BackupSerializer
import com.example.data.backup.GymPilotBackupPayload
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.CardioEntryEntity
import com.example.data.local.ExerciseEntity
import com.example.data.local.ExerciseGroupEntity
import com.example.data.local.GymPilotDao
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class DeletedSessionSnapshot(
    val session: WorkoutSessionEntity,
    val setLogs: List<SetLogEntity>,
    val cardioEntries: List<CardioEntryEntity>,
    val plankEntry: PlankEntryEntity?,
    val betweenSetPlanks: List<BetweenSetPlankEntity> = emptyList()
)

class GymPilotRepository(
    private val dao: GymPilotDao,
    val prefs: UserPreferencesRepository
) {
    val daysFlow: Flow<List<WorkoutDayEntity>> = dao.observeDays()
    val exercisesFlow: Flow<List<ExerciseEntity>> = dao.observeAllExercises()
    val groupsFlow: Flow<List<ExerciseGroupEntity>> = dao.observeAllGroups()
    val sessionsFlow: Flow<List<WorkoutSessionEntity>> = dao.observeAllSessions()
    val activeSessionFlow: Flow<WorkoutSessionEntity?> = dao.observeActiveSession()
    val setLogsFlow: Flow<List<SetLogEntity>> = dao.observeAllSetLogs()
    val cardioEntriesFlow: Flow<List<CardioEntryEntity>> = dao.observeAllCardioEntries()
    val plankEntriesFlow: Flow<List<PlankEntryEntity>> = dao.observeAllPlankEntries()
    val betweenSetPlanksFlow: Flow<List<BetweenSetPlankEntity>> = dao.observeAllBetweenSetPlanks()

    /**
     * Seeds fresh installs OR safely upgrades an existing v1 database without deleting,
     * overwriting, or merging any historical session or set_logs records.
     */
    suspend fun ensureSeeded() {
        prefs.ensurePlankStartInitialized()
        val existingDays = dao.getAllDaysOnce()
        if (existingDays.isEmpty()) {
            dao.insertDays(GymPilotSeedData.days)
            dao.insertExercises(GymPilotSeedData.exercises)
            dao.insertGroups(GymPilotSeedData.allDefaultGroups)
            prefs.setDefaultSets3Migrated(true)
            prefs.setHipAbductor6SetsMigrated(true)
            return
        }

        // Insert any newly added exercises (IGNORE preserves user edits to existing exercises)
        dao.insertExercisesIgnore(GymPilotSeedData.exercises)

        val currentExercises = dao.getAllExercisesOnce().associateBy { it.id }

        // Ensure replaced Day 1 exercises are archived (history stays completely intact!)
        listOf(GymPilotSeedData.ID_DAY1_OLD_INCLINE, GymPilotSeedData.ID_DAY1_OLD_MULTI_HIP).forEach { oldId ->
            val oldEx = currentExercises[oldId]
            if (oldEx != null && !oldEx.isArchived) {
                dao.updateExercise(oldEx.copy(isArchived = true))
            }
        }

        // One-time migration: update legacy 4-set defaults in existing DBs to 3 sets ONCE.
        // Historical set_logs remain completely untouched, and any future manual user edit to 4+ sets is preserved forever.
        if (!prefs.isDefaultSets3Migrated()) {
            currentExercises.values.filter { !it.isArchived && it.defaultSets == 4 }.forEach { ex ->
                dao.updateExercise(ex.copy(defaultSets = 3))
            }
            prefs.setDefaultSets3Migrated(true)
        }

        // One-time migration: Hip Abductor / Adductor (day3_04) updated from 3 -> 6 sets
        // (Sets 1-3: OPEN, Sets 4-6: CLOSE). Existing completed history is NEVER mutated;
        // active in-progress sessions with < 6 sets receive the missing sets with preserved logs.
        if (!prefs.isHipAbductor6SetsMigrated()) {
            currentExercises[GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR]?.let { hip ->
                if (!hip.isArchived && hip.defaultSets < 6) {
                    dao.updateExercise(
                        hip.copy(
                            defaultSets = 6,
                            explanation = "Sit upright against the backrest. Sets 1–3: OPEN (abductors outward). Sets 4–6: CLOSE (adductors inward) with steady breathing."
                        )
                    )
                }
                val activeSessions = dao.getAllSessionsOnce().filter { it.completedAt == null }
                val defaultUnit = prefs.getSettingsOnce().defaultUnit
                activeSessions.forEach { activeSession ->
                    val existingHipSets = dao.getSetLogsForSessionExercise(activeSession.id, hip.id)
                    if (existingHipSets.isNotEmpty()) {
                        existingHipSets.forEach { s ->
                            val label = GymPilotSeedData.defaultSetLabel(hip.id, s.setNumber)
                            if (s.setLabel != label && label.isNotEmpty()) {
                                dao.insertSetLog(s.copy(setLabel = label))
                            }
                        }
                        if (existingHipSets.size < 6) {
                            val byNum = existingHipSets.associateBy { it.setNumber }
                            val template = existingHipSets.lastOrNull()
                            val missing = (1..6).filter { it !in byNum }.map { num ->
                                SetLogEntity(
                                    id = "${activeSession.id}_${hip.id}_$num",
                                    sessionId = activeSession.id,
                                    exerciseId = hip.id,
                                    setNumber = num,
                                    reps = template?.reps ?: hip.defaultReps,
                                    weight = if (num <= 3) (template?.weight ?: 0.0) else 0.0,
                                    unit = template?.unit ?: defaultUnit,
                                    completed = false,
                                    note = "",
                                    status = SetLogEntity.STATUS_PENDING,
                                    setLabel = GymPilotSeedData.defaultSetLabel(hip.id, num)
                                )
                            }
                            if (missing.isNotEmpty()) {
                                dao.insertSetLogs(missing)
                            }
                        }
                    }
                }
            }
            prefs.setHipAbductor6SetsMigrated(true)
        }

        // Ensure Wrist & Forearm minimalLabelMode flag is preserved
        currentExercises[GymPilotSeedData.ID_DAY2_WRIST_FOREARM]?.let { wrist ->
            if (!wrist.minimalLabelMode || wrist.imagePath != "gym_pilot_reference/updates/arms_wrist_forearm.jpeg") {
                dao.updateExercise(
                    wrist.copy(
                        minimalLabelMode = true,
                        imagePath = "gym_pilot_reference/updates/arms_wrist_forearm.jpeg"
                    )
                )
            }
        }

        // Idempotently upgrade groups so new/replaced exercises appear in the active workout schedule
        val currentGroups = dao.getAllGroupsOnce()
        if (currentGroups.isEmpty()) {
            dao.insertGroups(GymPilotSeedData.allDefaultGroups)
            return
        }

        val groupsById = currentGroups.associateBy { it.id }
        val groupsToUpsert = mutableListOf<ExerciseGroupEntity>()

        // Day 1 Mod 4 & 5: swap references to new IDs without deleting old exercise rows
        groupsById["day1_g2"]?.let { g2 ->
            val updatedIds = g2.exerciseIds().map {
                if (it == GymPilotSeedData.ID_DAY1_OLD_INCLINE) GymPilotSeedData.ID_DAY1_STANDING_FLY else it
            }
            if (updatedIds != g2.exerciseIds()) {
                groupsToUpsert += g2.copy(exerciseIdsCsv = updatedIds.joinToString(","))
            }
        }
        groupsById["day1_g3"]?.let { g3 ->
            val updatedIds = g3.exerciseIds().map {
                if (it == GymPilotSeedData.ID_DAY1_OLD_MULTI_HIP) GymPilotSeedData.ID_DAY1_SEATED_ROW else it
            }
            if (updatedIds != g3.exerciseIds()) {
                groupsToUpsert += g3.copy(exerciseIdsCsv = updatedIds.joinToString(","))
            }
        }

        // Day 2 Mod 6: add Wrist & Forearm standalone group after Seated Shoulder Press (reference)
        val hasWristGroup = currentGroups.any {
            it.dayId == "day2" && GymPilotSeedData.ID_DAY2_WRIST_FOREARM in it.exerciseIds()
        }
        if (!hasWristGroup) {
            val maxOrder = currentGroups.filter { it.dayId == "day2" }.maxOfOrNull { it.order } ?: 4
            groupsToUpsert += ExerciseGroupEntity(
                id = "day2_g5",
                dayId = "day2",
                title = "Standalone",
                type = "standalone",
                exerciseIdsCsv = GymPilotSeedData.ID_DAY2_WRIST_FOREARM,
                order = maxOrder + 1
            )
        }

        // Day 3 Mod 7 / Final Revision: ensure Seated Calf Raise + Glute Drive Machine are always ONE Superset 3 group
        // with type = "superset" (never split into separate Standalone groups), preserving all other days & history.
        val day3Groups = currentGroups.filter { it.dayId == "day3" }.sortedBy { it.order }
        val targetPair = listOf(GymPilotSeedData.ID_DAY3_SEATED_CALF, GymPilotSeedData.ID_DAY3_GLUTE_DRIVE)
        val alreadySingleValidSuperset = day3Groups.any { grp ->
            grp.type == "superset" &&
                grp.exerciseIds().containsAll(targetPair)
        } && day3Groups.none { grp ->
            grp.type != "superset" && grp.exerciseIds().any { it in targetPair }
        }
        if (!alreadySingleValidSuperset) {
            val cleanedDay3 = mutableListOf<ExerciseGroupEntity>()
            var insertedPair = false
            day3Groups.forEach { grp ->
                val remaining = grp.exerciseIds().filter { it !in targetPair }
                if (grp.exerciseIds().any { it in targetPair }) {
                    if (remaining.isNotEmpty()) {
                        cleanedDay3 += grp.copy(
                            type = if (remaining.size >= 2) "superset" else "standalone",
                            exerciseIdsCsv = remaining.joinToString(",")
                        )
                    }
                    if (!insertedPair) {
                        cleanedDay3 += ExerciseGroupEntity(
                            id = "day3_g3",
                            dayId = "day3",
                            title = "Superset 3",
                            type = "superset",
                            exerciseIdsCsv = targetPair.joinToString(","),
                            order = grp.order
                        )
                        insertedPair = true
                    }
                } else {
                    cleanedDay3 += grp
                }
            }
            if (!insertedPair) {
                cleanedDay3 += ExerciseGroupEntity(
                    id = "day3_g3",
                    dayId = "day3",
                    title = "Superset 3",
                    type = "superset",
                    exerciseIdsCsv = targetPair.joinToString(","),
                    order = (cleanedDay3.maxOfOrNull { it.order } ?: 2) + 1
                )
            }
            val normalizedDay3 = cleanedDay3.mapIndexed { idx, grp -> grp.copy(order = idx + 1) }
            dao.replaceGroupsForDay("day3", normalizedDay3)
        }

        if (groupsToUpsert.isNotEmpty()) {
            dao.insertGroups(groupsToUpsert)
        }
    }

    suspend fun startOrResumeSession(dayId: String): WorkoutSessionEntity {
        val allSessions = dao.getAllSessionsOnce()
        val activeForDay = allSessions.firstOrNull { it.dayId == dayId && it.completedAt == null }
        if (activeForDay != null) {
            return activeForDay
        }
        val newSession = WorkoutSessionEntity(
            id = UUID.randomUUID().toString(),
            dayId = dayId,
            startedAt = System.currentTimeMillis(),
            completedAt = null,
            groupsCompletedCsv = "",
            notes = ""
        )
        dao.insertSession(newSession)
        return newSession
    }

    /**
     * Loads or initializes sets for an exercise inside a session.
     * - Default is 3 sets (unless prior session had more sets logged).
     * - Prefills last used weights & reps from the most recent prior session for that SAME exercise ID.
     * - Replaced Day 1 exercises have unique IDs, so history is never mixed or merged.
     */
    suspend fun ensureSetsForSessionExercise(
        sessionId: String,
        exercise: ExerciseEntity,
        defaultUnit: String
    ): Pair<List<SetLogEntity>, Long?> {
        val existing = dao.getSetLogsForSessionExercise(sessionId, exercise.id)
        if (existing.isNotEmpty()) {
            return existing to null
        }

        val priorLogs = dao.getRecentSetLogsForExercise(exercise.id)
            .filter { it.sessionId != sessionId && it.completed }
        val lastPriorSessionId = priorLogs.firstOrNull()?.sessionId
        val priorSetsForLastSession = if (lastPriorSessionId != null) {
            priorLogs.filter { it.sessionId == lastPriorSessionId }.sortedBy { it.setNumber }
        } else {
            emptyList()
        }
        val lastPriorTimestamp = priorSetsForLastSession.maxOfOrNull { it.updatedAt }

        val targetSetCount = exercise.defaultSets.coerceAtLeast(1)
        val generated = (1..targetSetCount).map { setNum ->
            val prior = priorSetsForLastSession.firstOrNull { it.setNumber == setNum }
                ?: if (exercise.id == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR && setNum > 3) {
                    null // Keep CLOSE sets independent unless previously logged
                } else {
                    priorSetsForLastSession.lastOrNull()
                }
            SetLogEntity(
                id = "${sessionId}_${exercise.id}_$setNum",
                sessionId = sessionId,
                exerciseId = exercise.id,
                setNumber = setNum,
                reps = prior?.reps ?: exercise.defaultReps,
                weight = prior?.weight ?: 0.0,
                unit = prior?.unit ?: defaultUnit,
                completed = false,
                note = "",
                status = SetLogEntity.STATUS_PENDING,
                setLabel = GymPilotSeedData.defaultSetLabel(exercise.id, setNum)
            )
        }
        dao.insertSetLogs(generated)
        return generated to lastPriorTimestamp
    }

    /**
     * Ensures each exercise in a superset has its own set rows initialized.
     * Preserves independent defaultCounts (e.g., Seated Leg Curl = 3 sets while Hip Abductor / Adductor = 6 sets)
     * so pairing an asymmetric exercise never inflates or truncates its partner.
     */
    suspend fun ensureSupersetRounds(
        sessionId: String,
        exercises: List<ExerciseEntity>,
        defaultUnit: String
    ) {
        exercises.forEach { ex ->
            ensureSetsForSessionExercise(sessionId, ex, defaultUnit)
        }
    }

    suspend fun saveSetLog(setLog: SetLogEntity) {
        val normalizedStatus = when {
            setLog.completed -> SetLogEntity.STATUS_COMPLETED
            setLog.status == SetLogEntity.STATUS_SKIPPED -> SetLogEntity.STATUS_SKIPPED
            else -> SetLogEntity.STATUS_PENDING
        }
        dao.insertSetLog(setLog.copy(status = normalizedStatus, updatedAt = System.currentTimeMillis()))
    }

    /**
     * Saves the current set and copies its weight/reps into the NEXT set as editable defaults
     * ONLY if the next set has not yet been completed or manually entered.
     */
    suspend fun saveSetAndPropagateDefaultToNext(
        sessionId: String,
        exerciseId: String,
        currentSet: SetLogEntity
    ) {
        saveSetLog(currentSet)
        val allSets = dao.getSetLogsForSessionExercise(sessionId, exerciseId)
        val nextSet = allSets.firstOrNull { it.setNumber == currentSet.setNumber + 1 } ?: return
        if (!nextSet.completed && nextSet.weight == 0.0 && currentSet.weight > 0.0) {
            // Do not auto-copy OPEN (set 3) weight across the OPEN->CLOSE boundary into set 4 unless user enters it
            val crossesOpenClose = currentSet.exerciseId == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR &&
                currentSet.setNumber == 3 && nextSet.setNumber == 4
            if (!crossesOpenClose) {
                dao.insertSetLog(
                    nextSet.copy(
                        weight = currentSet.weight,
                        reps = currentSet.reps,
                        unit = currentSet.unit,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun addSetToExercise(
        sessionId: String,
        exercise: ExerciseEntity,
        currentSets: List<SetLogEntity>,
        defaultUnit: String
    ) {
        val nextNum = (currentSets.maxOfOrNull { it.setNumber } ?: 0) + 1
        val last = currentSets.lastOrNull()
        val newSet = SetLogEntity(
            id = "${sessionId}_${exercise.id}_$nextNum",
            sessionId = sessionId,
            exerciseId = exercise.id,
            setNumber = nextNum,
            reps = last?.reps ?: exercise.defaultReps,
            weight = last?.weight ?: 0.0,
            unit = last?.unit ?: defaultUnit,
            completed = false,
            note = "",
            status = SetLogEntity.STATUS_PENDING,
            setLabel = GymPilotSeedData.defaultSetLabel(exercise.id, nextNum)
        )
        dao.insertSetLog(newSet)
    }

    suspend fun addRoundToSuperset(
        sessionId: String,
        exercises: List<ExerciseEntity>,
        defaultUnit: String
    ) {
        exercises.forEach { ex ->
            val current = dao.getSetLogsForSessionExercise(sessionId, ex.id)
            addSetToExercise(sessionId, ex, current, defaultUnit)
        }
    }

    suspend fun removeLastRoundFromSuperset(
        sessionId: String,
        exercises: List<ExerciseEntity>
    ) {
        val setsPerEx = exercises.map { dao.getSetLogsForSessionExercise(sessionId, it.id) }
        val maxCount = setsPerEx.maxOfOrNull { it.size } ?: 0
        if (maxCount <= 1) return
        // Trim only the exercise(s) at the max set count so symmetric supersets stay balanced
        // and asymmetric supersets (e.g., 3-set + 6-set) don't unexpectedly drop shorter-side sets.
        setsPerEx.filter { it.size == maxCount }.forEach { list ->
            list.lastOrNull()?.let { dao.deleteSetLogById(it.id) }
        }
    }

    suspend fun removeSet(setLogId: String) {
        dao.deleteSetLogById(setLogId)
    }

    suspend fun markGroupCompleted(session: WorkoutSessionEntity, groupId: String): WorkoutSessionEntity {
        val updatedSet = session.completedGroupIds() + groupId
        val updated = session.copy(groupsCompletedCsv = updatedSet.joinToString(","))
        dao.updateSession(updated)
        return updated
    }

    suspend fun recordCardio(entry: CardioEntryEntity) {
        dao.insertCardioEntry(entry)
    }

    suspend fun recordBetweenSetPlank(entry: BetweenSetPlankEntity) {
        dao.insertBetweenSetPlank(entry)
    }

    /**
     * Records the end-of-workout progressive plank finisher (either completed or skipped).
     */
    suspend fun saveFinisherPlank(
        sessionId: String,
        weekNumber: Int,
        targetSeconds: Int,
        completedSeconds: Int,
        status: String
    ) {
        val plankEntry = PlankEntryEntity(
            id = "plank_$sessionId",
            sessionId = sessionId,
            weekNumber = weekNumber,
            targetSeconds = targetSeconds,
            completedSeconds = completedSeconds,
            completedAt = System.currentTimeMillis(),
            status = status
        )
        dao.insertPlankEntry(plankEntry)
    }

    suspend fun finishSession(
        session: WorkoutSessionEntity,
        notes: String = session.notes
    ): WorkoutSessionEntity {
        val completedSession = session.copy(
            completedAt = System.currentTimeMillis(),
            notes = notes
        )
        dao.updateSession(completedSession)
        return completedSession
    }

    suspend fun completePlankAndFinishSession(
        session: WorkoutSessionEntity,
        weekNumber: Int,
        targetSeconds: Int,
        completedSeconds: Int,
        status: String = PlankEntryEntity.STATUS_COMPLETED,
        notes: String = session.notes
    ): WorkoutSessionEntity {
        saveFinisherPlank(session.id, weekNumber, targetSeconds, completedSeconds, status)
        return finishSession(session, notes)
    }

    suspend fun updateSessionNotes(session: WorkoutSessionEntity, notes: String) {
        dao.updateSession(session.copy(notes = notes))
    }

    suspend fun updateExercise(exercise: ExerciseEntity) {
        dao.updateExercise(exercise)
    }

    suspend fun saveDayGroups(dayId: String, groups: List<ExerciseGroupEntity>) {
        val normalized = groups
            .filter { it.exerciseIds().isNotEmpty() }
            .mapIndexed { idx, group ->
                val ids = group.exerciseIds()
                val type = if (ids.size >= 2) "superset" else "standalone"
                val defaultLabel = if (type == "superset") "Superset ${idx + 1}" else "Standalone"
                group.copy(
                    order = idx + 1,
                    type = type,
                    title = if (group.title.startsWith("Superset") || group.title == "Standalone") defaultLabel else group.title
                )
            }
        dao.replaceGroupsForDay(dayId, normalized)
    }

    suspend fun resetDayGroupsToDefault(dayId: String) {
        dao.replaceGroupsForDay(dayId, GymPilotSeedData.defaultGroupsForDay(dayId))
    }

    suspend fun deleteSessionWithUndoSnapshot(sessionId: String): DeletedSessionSnapshot? {
        val session = dao.getAllSessionsOnce().firstOrNull { it.id == sessionId } ?: return null
        val logs = dao.getAllSetLogsOnce().filter { it.sessionId == sessionId }
        val cardio = dao.getAllCardioEntriesOnce().filter { it.sessionId == sessionId }
        val plank = dao.getAllPlankEntriesOnce().firstOrNull { it.sessionId == sessionId }
        val betweenPlanks = dao.getAllBetweenSetPlanksOnce().filter { it.sessionId == sessionId }
        dao.deleteFullSession(sessionId)
        return DeletedSessionSnapshot(session, logs, cardio, plank, betweenPlanks)
    }

    suspend fun restoreDeletedSession(snapshot: DeletedSessionSnapshot) {
        dao.insertSession(snapshot.session)
        dao.insertSetLogs(snapshot.setLogs)
        dao.insertCardioEntries(snapshot.cardioEntries)
        snapshot.plankEntry?.let { dao.insertPlankEntry(it) }
        if (snapshot.betweenSetPlanks.isNotEmpty()) {
            dao.insertBetweenSetPlanks(snapshot.betweenSetPlanks)
        }
    }

    suspend fun exportBackupJson(): String {
        val payload = GymPilotBackupPayload(
            schemaVersion = 4,
            appName = "Gym Pilot by MuKka",
            exportedAt = System.currentTimeMillis(),
            days = dao.getAllDaysOnce(),
            exercises = dao.getAllExercisesOnce(),
            groups = dao.getAllGroupsOnce(),
            sessions = dao.getAllSessionsOnce(),
            setLogs = dao.getAllSetLogsOnce(),
            cardioEntries = dao.getAllCardioEntriesOnce(),
            plankEntries = dao.getAllPlankEntriesOnce(),
            betweenSetPlanks = dao.getAllBetweenSetPlanksOnce(),
            settings = prefs.getSettingsOnce()
        )
        return BackupSerializer.toJson(payload)
    }

    suspend fun importBackupJson(json: String): Result<String> {
        return BackupSerializer.fromJson(json).mapCatching { payload ->
            val days = payload.days.ifEmpty { GymPilotSeedData.days }
            val exercises = payload.exercises.ifEmpty { GymPilotSeedData.exercises }
            val groups = payload.groups.ifEmpty { GymPilotSeedData.allDefaultGroups }
            dao.restoreBackup(
                days = days,
                exercises = exercises,
                groups = groups,
                sessions = payload.sessions,
                setLogs = payload.setLogs,
                cardioEntries = payload.cardioEntries,
                plankEntries = payload.plankEntries,
                betweenSetPlanks = payload.betweenSetPlanks
            )
            payload.settings?.let { prefs.restoreSettings(it) }
            "Imported ${payload.sessions.size} sessions and ${payload.setLogs.size} sets."
        }
    }
}
