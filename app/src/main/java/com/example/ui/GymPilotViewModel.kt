package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analytics.AnalyticsEngine
import com.example.analytics.OverallAnalyticsSnapshot
import com.example.analytics.QuarterPeriod
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.CardioEntryEntity
import com.example.data.local.ExerciseEntity
import com.example.data.local.ExerciseGroupEntity
import com.example.data.local.GymPilotDatabase
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.repository.DeletedSessionSnapshot
import com.example.data.repository.GymPilotRepository
import com.example.export.AiReportExportResult
import com.example.export.AiReportImageGenerator
import com.example.pdf.PdfExportResult
import com.example.pdf.PdfReportGenerator
import com.example.util.TimerAlertHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

enum class TrendDirection { UP, DOWN, SAME, FIRST }

data class ExerciseTrendPoint(
    val sessionId: String,
    val dateMillis: Long,
    val maxWeight: Double,
    val totalReps: Int,
    val totalSets: Int,
    val totalVolume: Double,
    val unit: String,
    val delta: Double,
    val direction: TrendDirection
)

data class MuscleProgressSummary(
    val muscleKey: String,
    val label: String,
    val sessionsCount: Int,
    val latestMaxWeight: Double?,
    val unit: String,
    val direction: TrendDirection,
    val delta: Double,
    val daysCovered: Set<String>
)

data class CountdownTimerState(
    val totalSeconds: Int = 120,
    val remainingMillis: Long = 120_000L,
    val endElapsedRealtime: Long? = null,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val showInAppAlert: Boolean = false
) {
    val remainingSeconds: Int
        get() = ((remainingMillis + 999L) / 1000L).toInt().coerceAtLeast(0)

    val progressFraction: Float
        get() = if (totalSeconds <= 0) 0f else (remainingMillis.toFloat() / (totalSeconds * 1000f)).coerceIn(0f, 1f)
}

data class GymPilotUiState(
    val isLoaded: Boolean = false,
    val days: List<WorkoutDayEntity> = emptyList(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val groups: List<ExerciseGroupEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val setLogs: List<SetLogEntity> = emptyList(),
    val cardioEntries: List<CardioEntryEntity> = emptyList(),
    val plankEntries: List<PlankEntryEntity> = emptyList(),
    val betweenSetPlanks: List<BetweenSetPlankEntity> = emptyList(),
    val settings: UserSettings = UserSettings()
) {
    val activeSession: WorkoutSessionEntity?
        get() = sessions.firstOrNull { it.completedAt == null }

    val completedSessions: List<WorkoutSessionEntity>
        get() = sessions.filter { it.completedAt != null }.sortedByDescending { it.completedAt }

    val lastCompletedSession: WorkoutSessionEntity?
        get() = completedSessions.firstOrNull()

    val suggestedNextDay: WorkoutDayEntity?
        get() {
            val last = lastCompletedSession ?: return days.firstOrNull()
            val lastDay = days.firstOrNull { it.id == last.dayId } ?: return days.firstOrNull()
            return days.firstOrNull { it.id == lastDay.suggestedNextDayId } ?: days.firstOrNull()
        }

    fun dayById(dayId: String): WorkoutDayEntity? = days.firstOrNull { it.id == dayId }

    /** Looks up ANY exercise including archived ones so historical logs always retain their original name. */
    fun exerciseById(exerciseId: String): ExerciseEntity? = exercises.firstOrNull { it.id == exerciseId }

    fun finisherAbsExercise(): ExerciseEntity? =
        exercises.firstOrNull { it.id == GymPilotSeedData.ID_FINISHER_ABS }

    /** Active non-archived exercises for a workout day, sorted in group execution order. */
    fun exercisesForDay(dayId: String): List<ExerciseEntity> {
        val dayGroups = groupsForDay(dayId)
        val orderedIds = dayGroups.flatMap { it.exerciseIds() }
        val activeForDay = exercises.filter { it.dayId == dayId && !it.isArchived }
        if (orderedIds.isEmpty()) return activeForDay.sortedBy { it.order }
        val byId = activeForDay.associateBy { it.id }
        val fromGroups = orderedIds.mapNotNull { byId[it] }.distinctBy { it.id }
        val extras = activeForDay.filter { ex -> fromGroups.none { it.id == ex.id } }.sortedBy { it.order }
        return fromGroups + extras
    }

    fun activeNonFinisherExercises(): List<ExerciseEntity> =
        exercises.filter { !it.isArchived && it.dayId != "finisher" }.sortedWith(compareBy({ it.dayId }, { it.order }))

    fun groupsForDay(dayId: String): List<ExerciseGroupEntity> =
        groups.filter { it.dayId == dayId }.sortedBy { it.order }

    fun lastCompletedDateForDay(dayId: String): Long? =
        completedSessions.firstOrNull { it.dayId == dayId }?.completedAt

    fun setLogsForSession(sessionId: String): List<SetLogEntity> =
        setLogs.filter { it.sessionId == sessionId }.sortedWith(compareBy({ it.exerciseId }, { it.setNumber }))

    fun setLogsForSessionExercise(sessionId: String, exerciseId: String): List<SetLogEntity> =
        setLogs.filter { it.sessionId == sessionId && it.exerciseId == exerciseId }.sortedBy { it.setNumber }

    fun cardioForSession(sessionId: String): List<CardioEntryEntity> =
        cardioEntries.filter { it.sessionId == sessionId }.sortedBy { it.recordedAt }

    fun plankForSession(sessionId: String): PlankEntryEntity? =
        plankEntries.firstOrNull { it.sessionId == sessionId }

    fun betweenSetPlanksForSession(sessionId: String): List<BetweenSetPlankEntity> =
        betweenSetPlanks.filter { it.sessionId == sessionId }.sortedBy { it.recordedAt }

    fun isExerciseCompleteInSession(sessionId: String, exerciseId: String): Boolean {
        val logs = setLogsForSessionExercise(sessionId, exerciseId)
        return logs.isNotEmpty() && logs.all { it.completed }
    }

    fun hasSkippedSetsInExercise(sessionId: String, exerciseId: String): Boolean =
        setLogsForSessionExercise(sessionId, exerciseId).any { it.isSkipped }

    fun isGroupCompleteInSession(sessionId: String, group: ExerciseGroupEntity): Boolean {
        val session = sessions.firstOrNull { it.id == sessionId }
        if (session != null && group.id in session.completedGroupIds()) return true
        val exIds = group.exerciseIds()
        return exIds.isNotEmpty() && exIds.all { isExerciseCompleteInSession(sessionId, it) }
    }

    fun analyticsOverview(): OverallAnalyticsSnapshot = AnalyticsEngine.computeOverview(
        sessions = sessions,
        setLogs = setLogs,
        exercises = exercises,
        defaultUnit = settings.defaultUnit
    )

    fun exerciseBaselineProgress(exerciseId: String): com.example.analytics.ExerciseBaselineProgress =
        AnalyticsEngine.computeExerciseProgress(
            exerciseId = exerciseId,
            sessions = sessions,
            setLogs = setLogs,
            defaultUnit = settings.defaultUnit
        )

    fun monthlyPerformanceSeries(monthsCount: Int = 6): List<com.example.analytics.PeriodMetricPoint> =
        AnalyticsEngine.computeMonthlySeries(
            sessions = sessions,
            setLogs = setLogs,
            defaultUnit = settings.defaultUnit,
            monthsCount = monthsCount
        )

    fun quarterlyPerformanceSeries(quartersCount: Int = 4): List<com.example.analytics.PeriodMetricPoint> =
        AnalyticsEngine.computeQuarterlySeries(
            sessions = sessions,
            setLogs = setLogs,
            defaultUnit = settings.defaultUnit,
            quartersCount = quartersCount
        )

    fun trainingConsistency(): com.example.analytics.TrainingConsistencySummary =
        AnalyticsEngine.computeTrainingConsistency(
            sessions = sessions,
            setLogs = setLogs
        )

    fun exerciseTrend(exerciseId: String): List<ExerciseTrendPoint> {
        val completedById = completedSessions.associateBy { it.id }
        val groupedBySession = setLogs
            .filter { it.exerciseId == exerciseId && it.sessionId in completedById && it.completed }
            .groupBy { it.sessionId }

        val chronological = groupedBySession.entries
            .sortedBy { completedById[it.key]?.completedAt ?: 0L }

        val points = mutableListOf<ExerciseTrendPoint>()
        var previousMax: Double? = null
        for ((sessionId, logs) in chronological) {
            val date = completedById[sessionId]?.completedAt ?: continue
            val maxWeight = logs.maxOfOrNull { it.weight } ?: 0.0
            val totalReps = logs.sumOf { it.reps }
            val totalVol = AnalyticsEngine.calculateSetLogsVolume(logs)
            val unit = logs.firstOrNull()?.unit ?: settings.defaultUnit
            val (delta, dir) = if (previousMax == null) {
                0.0 to TrendDirection.FIRST
            } else {
                val diff = maxWeight - previousMax
                when {
                    diff > 0.01 -> diff to TrendDirection.UP
                    diff < -0.01 -> diff to TrendDirection.DOWN
                    else -> 0.0 to TrendDirection.SAME
                }
            }
            points += ExerciseTrendPoint(
                sessionId = sessionId,
                dateMillis = date,
                maxWeight = maxWeight,
                totalReps = totalReps,
                totalSets = logs.size,
                totalVolume = totalVol,
                unit = unit,
                delta = delta,
                direction = dir
            )
            previousMax = maxWeight
        }
        return points
    }

    fun muscleGroupSummaries(): List<MuscleProgressSummary> {
        val bucketDefs = listOf(
            "chest" to "Chest / Pectorals",
            "lats" to "Back / Lats",
            "front_delts" to "Shoulders / Delts",
            "biceps" to "Biceps",
            "triceps" to "Triceps",
            "forearms" to "Forearms",
            "quads" to "Quadriceps",
            "hamstrings" to "Hamstrings",
            "glutes" to "Glutes & Hips",
            "calves" to "Calves",
            "abs" to "Abdominals"
        )
        val completedMap = completedSessions.associateBy { it.id }

        return bucketDefs.map { (bucketKey, label) ->
            val matchingKeys = when (bucketKey) {
                "lats" -> setOf("lats", "upper_back")
                "front_delts" -> setOf("front_delts", "side_delts", "rear_delts")
                "glutes" -> setOf("glutes", "hips")
                "abs" -> setOf("abs", "core")
                else -> setOf(bucketKey)
            }
            val matchingExercises = exercises.filter { ex ->
                val keys = ex.muscleKeys.split(",").map { it.trim() }.toSet()
                keys.any { it in matchingKeys }
            }
            val daysCovered = matchingExercises.filter { it.dayId != "finisher" }.map { it.dayId }.toSet()
            val matchingExIds = matchingExercises.map { it.id }.toSet()

            val logsBySession = setLogs
                .filter { it.exerciseId in matchingExIds && it.sessionId in completedMap && it.completed }
                .groupBy { it.sessionId }
                .entries
                .sortedBy { completedMap[it.key]?.completedAt ?: 0L }

            val sessionMaxes = logsBySession.map { (_, logs) ->
                (logs.maxOfOrNull { it.weight } ?: 0.0) to (logs.firstOrNull()?.unit ?: settings.defaultUnit)
            }
            val latest = sessionMaxes.lastOrNull()
            val prev = if (sessionMaxes.size >= 2) sessionMaxes[sessionMaxes.size - 2] else null
            val (delta, dir) = when {
                latest == null || prev == null -> 0.0 to TrendDirection.FIRST
                latest.first - prev.first > 0.01 -> (latest.first - prev.first) to TrendDirection.UP
                latest.first - prev.first < -0.01 -> (latest.first - prev.first) to TrendDirection.DOWN
                else -> 0.0 to TrendDirection.SAME
            }

            MuscleProgressSummary(
                muscleKey = bucketKey,
                label = label,
                sessionsCount = logsBySession.size,
                latestMaxWeight = latest?.first,
                unit = latest?.second ?: settings.defaultUnit,
                direction = dir,
                delta = delta,
                daysCovered = daysCovered
            )
        }
    }

    fun recentTrainedMuscleKeys(): Set<String> {
        val recentSessions = completedSessions.take(3).map { it.id }.toSet()
        if (recentSessions.isEmpty()) return emptySet()
        val exIds = setLogs.filter { it.sessionId in recentSessions && it.completed }.map { it.exerciseId }.toSet()
        return exercises
            .filter { it.id in exIds }
            .flatMap { it.muscleKeys.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
}

class GymPilotViewModel(application: Application) : AndroidViewModel(application) {

    private val database = GymPilotDatabase.getInstance(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val repository = GymPilotRepository(database.dao(), prefsRepo)

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<GymPilotUiState> = combine(
        repository.daysFlow,
        repository.exercisesFlow,
        repository.groupsFlow,
        repository.sessionsFlow,
        repository.setLogsFlow,
        repository.cardioEntriesFlow,
        repository.plankEntriesFlow,
        repository.betweenSetPlanksFlow,
        prefsRepo.settingsFlow
    ) { values ->
        GymPilotUiState(
            isLoaded = true,
            days = values[0] as List<WorkoutDayEntity>,
            exercises = values[1] as List<ExerciseEntity>,
            groups = values[2] as List<ExerciseGroupEntity>,
            sessions = values[3] as List<WorkoutSessionEntity>,
            setLogs = values[4] as List<SetLogEntity>,
            cardioEntries = values[5] as List<CardioEntryEntity>,
            plankEntries = values[6] as List<PlankEntryEntity>,
            betweenSetPlanks = values[7] as List<BetweenSetPlankEntity>,
            settings = values[8] as UserSettings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GymPilotUiState()
    )

    private val _prefillInfo = MutableStateFlow<Map<String, Long>>(emptyMap())
    val prefillInfo: StateFlow<Map<String, Long>> = _prefillInfo.asStateFlow()

    // Superset round rest timer (default 120s)
    private val _restTimer = MutableStateFlow(CountdownTimerState(totalSeconds = 120, remainingMillis = 120_000L))
    val restTimer: StateFlow<CountdownTimerState> = _restTimer.asStateFlow()

    // End-of-workout progressive plank finisher timer (Week 1 = 30s, +10s/week)
    private val _plankTimer = MutableStateFlow(CountdownTimerState(totalSeconds = 30, remainingMillis = 30_000L))
    val plankTimer: StateFlow<CountdownTimerState> = _plankTimer.asStateFlow()

    // Independent between-set plank card timer (default 40s)
    private val _betweenSetPlankTimer = MutableStateFlow(CountdownTimerState(totalSeconds = 40, remainingMillis = 40_000L))
    val betweenSetPlankTimer: StateFlow<CountdownTimerState> = _betweenSetPlankTimer.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _undoSnapshot = MutableStateFlow<DeletedSessionSnapshot?>(null)
    val undoSnapshot: StateFlow<DeletedSessionSnapshot?> = _undoSnapshot.asStateFlow()

    private val _isExportingAiReport = MutableStateFlow(false)
    val isExportingAiReport: StateFlow<Boolean> = _isExportingAiReport.asStateFlow()

    private var restTimerJob: Job? = null
    private var plankTimerJob: Job? = null
    private var betweenSetPlankJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Workout Session & Set Logging ---

    fun startOrResumeDay(dayId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val session = repository.startOrResumeSession(dayId)
            onReady(session.id)
        }
    }

    fun prepareExerciseSets(sessionId: String, exerciseId: String) {
        viewModelScope.launch {
            val exercise = uiState.value.exerciseById(exerciseId) ?: return@launch
            val defaultUnit = uiState.value.settings.defaultUnit
            val (_, priorTimestamp) = repository.ensureSetsForSessionExercise(sessionId, exercise, defaultUnit)
            if (priorTimestamp != null) {
                _prefillInfo.update { it + ("${sessionId}_$exerciseId" to priorTimestamp) }
            }
        }
    }

    fun prepareSupersetRounds(sessionId: String, groupId: String) {
        viewModelScope.launch {
            val state = uiState.value
            val group = state.groups.firstOrNull { it.id == groupId } ?: return@launch
            val exList = group.exerciseIds().mapNotNull { state.exerciseById(it) }
            if (exList.isEmpty()) return@launch
            repository.ensureSupersetRounds(sessionId, exList, state.settings.defaultUnit)
        }
    }

    fun addRoundToSuperset(sessionId: String, groupId: String) {
        viewModelScope.launch {
            val state = uiState.value
            val group = state.groups.firstOrNull { it.id == groupId } ?: return@launch
            val exList = group.exerciseIds().mapNotNull { state.exerciseById(it) }
            repository.addRoundToSuperset(sessionId, exList, state.settings.defaultUnit)
        }
    }

    fun removeLastRoundFromSuperset(sessionId: String, groupId: String) {
        viewModelScope.launch {
            val state = uiState.value
            val group = state.groups.firstOrNull { it.id == groupId } ?: return@launch
            val exList = group.exerciseIds().mapNotNull { state.exerciseById(it) }
            repository.removeLastRoundFromSuperset(sessionId, exList)
        }
    }

    fun saveSetLog(setLog: SetLogEntity, propagateDefaultToNext: Boolean = true) {
        viewModelScope.launch {
            if (propagateDefaultToNext) {
                repository.saveSetAndPropagateDefaultToNext(setLog.sessionId, setLog.exerciseId, setLog)
            } else {
                repository.saveSetLog(setLog)
            }
            if (setLog.completed && uiState.value.settings.vibrationEnabled) {
                TimerAlertHelper.vibrateShort(getApplication())
            }
        }
    }

    fun markSetSkipped(setLog: SetLogEntity) {
        viewModelScope.launch {
            repository.saveSetLog(
                setLog.copy(
                    completed = false,
                    status = SetLogEntity.STATUS_SKIPPED
                )
            )
        }
    }

    fun addSet(sessionId: String, exerciseId: String) {
        viewModelScope.launch {
            val state = uiState.value
            val exercise = state.exerciseById(exerciseId) ?: return@launch
            val current = state.setLogsForSessionExercise(sessionId, exerciseId)
            repository.addSetToExercise(sessionId, exercise, current, state.settings.defaultUnit)
        }
    }

    fun removeSet(setLogId: String) {
        viewModelScope.launch {
            repository.removeSet(setLogId)
        }
    }

    fun completeSupersetGroup(
        sessionId: String,
        groupId: String,
        onGroupCompleted: (groupId: String) -> Unit,
        onAllGroupsComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val session = state.sessions.firstOrNull { it.id == sessionId } ?: return@launch
            val updatedSession = repository.markGroupCompleted(session, groupId)
            val dayGroups = state.groupsForDay(session.dayId)
            val allGroupsDone = dayGroups.all { it.id in updatedSession.completedGroupIds() }
            if (allGroupsDone) {
                onAllGroupsComplete()
            } else {
                onGroupCompleted(groupId)
            }
        }
    }

    fun completeExerciseAndCheckGroup(
        sessionId: String,
        exerciseId: String,
        onGroupCompleted: (groupId: String) -> Unit,
        onNextExercise: (nextExerciseId: String) -> Unit,
        onAllGroupsComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val session = state.sessions.firstOrNull { it.id == sessionId } ?: return@launch
            val dayGroups = state.groupsForDay(session.dayId)
            val currentGroup = dayGroups.firstOrNull { exerciseId in it.exerciseIds() }
            if (currentGroup != null) {
                val exIdsInGroup = currentGroup.exerciseIds()
                val currentIdxInGroup = exIdsInGroup.indexOf(exerciseId)
                val otherIncompleteInGroup = exIdsInGroup.firstOrNull { otherId ->
                    otherId != exerciseId && !state.isExerciseCompleteInSession(sessionId, otherId)
                }

                if (otherIncompleteInGroup != null) {
                    val nextInOrder = if (currentIdxInGroup + 1 < exIdsInGroup.size) {
                        exIdsInGroup[currentIdxInGroup + 1]
                    } else {
                        otherIncompleteInGroup
                    }
                    onNextExercise(nextInOrder)
                } else {
                    val updatedSession = repository.markGroupCompleted(session, currentGroup.id)
                    val allGroupsDone = dayGroups.all { grp ->
                        grp.id in updatedSession.completedGroupIds() ||
                            grp.exerciseIds().all { id -> id == exerciseId || state.isExerciseCompleteInSession(sessionId, id) }
                    }
                    if (allGroupsDone) {
                        onAllGroupsComplete()
                    } else {
                        onGroupCompleted(currentGroup.id)
                    }
                }
            }
        }
    }

    fun recordCardioEntry(
        sessionId: String,
        afterGroupId: String,
        type: String,
        durationSeconds: Int,
        speed: Double?,
        count: Int?,
        customText: String
    ) {
        viewModelScope.launch {
            repository.recordCardio(
                CardioEntryEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    afterGroupId = afterGroupId,
                    type = type,
                    durationSeconds = durationSeconds,
                    speed = speed,
                    count = count,
                    customText = customText,
                    recordedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // --- 120s Superset Round Rest Timer ---

    fun startRestTimer(durationSeconds: Int = uiState.value.settings.restDurationSeconds) {
        restTimerJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        val totalMs = durationSeconds * 1000L
        _restTimer.value = CountdownTimerState(
            totalSeconds = durationSeconds,
            remainingMillis = totalMs,
            endElapsedRealtime = now + totalMs,
            isRunning = true,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
        runRestTimerLoop()
    }

    fun pauseRestTimer() {
        restTimerJob?.cancel()
        _restTimer.update { current ->
            val end = current.endElapsedRealtime ?: return@update current
            val rem = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            current.copy(remainingMillis = rem, endElapsedRealtime = null, isRunning = false, isPaused = true)
        }
    }

    fun resumeRestTimer() {
        val current = _restTimer.value
        if (!current.isPaused || current.remainingMillis <= 0L) return
        val newEnd = SystemClock.elapsedRealtime() + current.remainingMillis
        _restTimer.value = current.copy(endElapsedRealtime = newEnd, isRunning = true, isPaused = false)
        runRestTimerLoop()
    }

    fun resetRestTimer(durationSeconds: Int = uiState.value.settings.restDurationSeconds) {
        restTimerJob?.cancel()
        _restTimer.value = CountdownTimerState(
            totalSeconds = durationSeconds,
            remainingMillis = durationSeconds * 1000L,
            endElapsedRealtime = null,
            isRunning = false,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
    }

    private fun runRestTimerLoop() {
        restTimerJob?.cancel()
        restTimerJob = viewModelScope.launch {
            while (isActive) {
                val state = _restTimer.value
                val end = state.endElapsedRealtime ?: break
                val remaining = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    val settings = uiState.value.settings
                    TimerAlertHelper.triggerTimerComplete(
                        context = getApplication(),
                        title = "Rest Complete — Pilot by Mukka",
                        body = "${state.totalSeconds}s rest finished. Ready for your next round!",
                        soundEnabled = settings.soundEnabled,
                        vibrationEnabled = settings.vibrationEnabled,
                        notificationsEnabled = settings.notificationsEnabled,
                        notificationId = 2001
                    )
                    _restTimer.value = state.copy(
                        remainingMillis = 0L,
                        endElapsedRealtime = null,
                        isRunning = false,
                        isPaused = false,
                        isCompleted = true,
                        showInAppAlert = true
                    )
                    break
                } else {
                    _restTimer.update { it.copy(remainingMillis = remaining) }
                }
                delay(150L)
            }
        }
    }

    // --- Independent 40s Between-Set Plank Timer ---

    fun startBetweenSetPlank(
        sessionId: String,
        exerciseId: String,
        afterSetNumber: Int,
        durationSeconds: Int = uiState.value.settings.betweenSetPlankSeconds
    ) {
        betweenSetPlankJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        val totalMs = durationSeconds * 1000L
        _betweenSetPlankTimer.value = CountdownTimerState(
            totalSeconds = durationSeconds,
            remainingMillis = totalMs,
            endElapsedRealtime = now + totalMs,
            isRunning = true,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
        betweenSetPlankJob = viewModelScope.launch {
            while (isActive) {
                val state = _betweenSetPlankTimer.value
                val end = state.endElapsedRealtime ?: break
                val remaining = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    val settings = uiState.value.settings
                    TimerAlertHelper.triggerTimerComplete(
                        context = getApplication(),
                        title = "Between-Set Plank Complete!",
                        body = "${durationSeconds}s plank done. Ready for the next set!",
                        soundEnabled = settings.soundEnabled,
                        vibrationEnabled = settings.vibrationEnabled,
                        notificationsEnabled = settings.notificationsEnabled,
                        notificationId = 2003
                    )
                    _betweenSetPlankTimer.value = state.copy(
                        remainingMillis = 0L,
                        endElapsedRealtime = null,
                        isRunning = false,
                        isPaused = false,
                        isCompleted = true,
                        showInAppAlert = true
                    )
                    repository.recordBetweenSetPlank(
                        BetweenSetPlankEntity(
                            id = UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            exerciseId = exerciseId,
                            afterSetNumber = afterSetNumber,
                            targetSeconds = durationSeconds,
                            completedSeconds = durationSeconds,
                            status = BetweenSetPlankEntity.STATUS_COMPLETED
                        )
                    )
                    break
                } else {
                    _betweenSetPlankTimer.update { it.copy(remainingMillis = remaining) }
                }
                delay(120L)
            }
        }
    }

    fun skipBetweenSetPlank(
        sessionId: String,
        exerciseId: String,
        afterSetNumber: Int,
        durationSeconds: Int = uiState.value.settings.betweenSetPlankSeconds
    ) {
        betweenSetPlankJob?.cancel()
        resetBetweenSetPlank(durationSeconds)
        viewModelScope.launch {
            repository.recordBetweenSetPlank(
                BetweenSetPlankEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    afterSetNumber = afterSetNumber,
                    targetSeconds = durationSeconds,
                    completedSeconds = 0,
                    status = BetweenSetPlankEntity.STATUS_SKIPPED
                )
            )
            _snackbarMessage.value = "Between-set plank skipped (recorded as Not Completed)"
        }
    }

    fun resetBetweenSetPlank(durationSeconds: Int = uiState.value.settings.betweenSetPlankSeconds) {
        betweenSetPlankJob?.cancel()
        _betweenSetPlankTimer.value = CountdownTimerState(
            totalSeconds = durationSeconds,
            remainingMillis = durationSeconds * 1000L,
            endElapsedRealtime = null,
            isRunning = false,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
    }

    // --- End-of-Workout Progressive Plank Finisher (30s base + 10s/week) ---

    fun initPlankTimerForCurrentWeek() {
        val target = uiState.value.settings.effectivePlankTargetSeconds()
        val current = _plankTimer.value
        if (!current.isRunning && !current.isPaused && !current.isCompleted) {
            _plankTimer.value = CountdownTimerState(
                totalSeconds = target,
                remainingMillis = target * 1000L
            )
        }
    }

    fun startPlankTimer(sessionId: String) {
        plankTimerJob?.cancel()
        val targetSeconds = uiState.value.settings.effectivePlankTargetSeconds()
        val weekNumber = uiState.value.settings.effectivePlankWeek()
        val now = SystemClock.elapsedRealtime()
        val totalMs = targetSeconds * 1000L
        _plankTimer.value = CountdownTimerState(
            totalSeconds = targetSeconds,
            remainingMillis = totalMs,
            endElapsedRealtime = now + totalMs,
            isRunning = true,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
        runPlankTimerLoop(sessionId, weekNumber, targetSeconds)
    }

    fun pausePlankTimer() {
        plankTimerJob?.cancel()
        _plankTimer.update { current ->
            val end = current.endElapsedRealtime ?: return@update current
            val rem = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            current.copy(remainingMillis = rem, endElapsedRealtime = null, isRunning = false, isPaused = true)
        }
    }

    fun resumePlankTimer(sessionId: String) {
        val current = _plankTimer.value
        if (!current.isPaused || current.remainingMillis <= 0L) return
        val weekNumber = uiState.value.settings.effectivePlankWeek()
        val newEnd = SystemClock.elapsedRealtime() + current.remainingMillis
        _plankTimer.value = current.copy(endElapsedRealtime = newEnd, isRunning = true, isPaused = false)
        runPlankTimerLoop(sessionId, weekNumber, current.totalSeconds)
    }

    fun restartPlankTimer() {
        plankTimerJob?.cancel()
        val target = uiState.value.settings.effectivePlankTargetSeconds()
        _plankTimer.value = CountdownTimerState(
            totalSeconds = target,
            remainingMillis = target * 1000L,
            endElapsedRealtime = null,
            isRunning = false,
            isPaused = false,
            isCompleted = false,
            showInAppAlert = false
        )
    }

    fun skipFinisherPlank(sessionId: String) {
        plankTimerJob?.cancel()
        val targetSeconds = uiState.value.settings.effectivePlankTargetSeconds()
        val weekNumber = uiState.value.settings.effectivePlankWeek()
        viewModelScope.launch {
            repository.saveFinisherPlank(
                sessionId = sessionId,
                weekNumber = weekNumber,
                targetSeconds = targetSeconds,
                completedSeconds = 0,
                status = PlankEntryEntity.STATUS_SKIPPED
            )
            _snackbarMessage.value = "Finisher plank skipped (Not Completed)"
        }
    }

    fun completeWorkoutSession(
        sessionId: String,
        skipUnfinishedFinisherAsNotCompleted: Boolean = false,
        onCompleted: (WorkoutSessionEntity) -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val session = state.sessions.firstOrNull { it.id == sessionId } ?: return@launch
            if (skipUnfinishedFinisherAsNotCompleted) {
                if (state.plankForSession(sessionId) == null) {
                    repository.saveFinisherPlank(
                        sessionId = sessionId,
                        weekNumber = state.settings.effectivePlankWeek(),
                        targetSeconds = state.settings.effectivePlankTargetSeconds(),
                        completedSeconds = 0,
                        status = PlankEntryEntity.STATUS_SKIPPED
                    )
                }
                val absLogs = state.setLogsForSessionExercise(sessionId, GymPilotSeedData.ID_FINISHER_ABS)
                absLogs.filter { !it.completed && it.status == SetLogEntity.STATUS_PENDING }.forEach { set ->
                    repository.saveSetLog(set.copy(completed = false, status = SetLogEntity.STATUS_SKIPPED))
                }
            }
            val completed = repository.finishSession(session)
            onCompleted(completed)
        }
    }

    private fun runPlankTimerLoop(
        sessionId: String,
        weekNumber: Int,
        targetSeconds: Int
    ) {
        plankTimerJob?.cancel()
        plankTimerJob = viewModelScope.launch {
            while (isActive) {
                val state = _plankTimer.value
                val end = state.endElapsedRealtime ?: break
                val remaining = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    val settings = uiState.value.settings
                    TimerAlertHelper.triggerTimerComplete(
                        context = getApplication(),
                        title = "Finisher Plank Complete!",
                        body = "Week $weekNumber (${targetSeconds}s) plank recorded.",
                        soundEnabled = settings.soundEnabled,
                        vibrationEnabled = settings.vibrationEnabled,
                        notificationsEnabled = settings.notificationsEnabled,
                        notificationId = 2002
                    )
                    _plankTimer.value = state.copy(
                        remainingMillis = 0L,
                        endElapsedRealtime = null,
                        isRunning = false,
                        isPaused = false,
                        isCompleted = true,
                        showInAppAlert = true
                    )
                    repository.saveFinisherPlank(
                        sessionId = sessionId,
                        weekNumber = weekNumber,
                        targetSeconds = targetSeconds,
                        completedSeconds = targetSeconds,
                        status = PlankEntryEntity.STATUS_COMPLETED
                    )
                    break
                } else {
                    _plankTimer.update { it.copy(remainingMillis = remaining) }
                }
                delay(120L)
            }
        }
    }

    fun onAppResumed() {
        val now = SystemClock.elapsedRealtime()
        _restTimer.value.endElapsedRealtime?.let { end ->
            if (_restTimer.value.isRunning) {
                _restTimer.update { it.copy(remainingMillis = (end - now).coerceAtLeast(0L)) }
            }
        }
        _plankTimer.value.endElapsedRealtime?.let { end ->
            if (_plankTimer.value.isRunning) {
                _plankTimer.update { it.copy(remainingMillis = (end - now).coerceAtLeast(0L)) }
            }
        }
        _betweenSetPlankTimer.value.endElapsedRealtime?.let { end ->
            if (_betweenSetPlankTimer.value.isRunning) {
                _betweenSetPlankTimer.update { it.copy(remainingMillis = (end - now).coerceAtLeast(0L)) }
            }
        }
    }

    // --- PDF Reports Export (Downloads via MediaStore on API 29+, bytes for SAF fallback) ---

    suspend fun exportWorkoutPdf(sessionId: String): PdfExportResult = withContext(Dispatchers.IO) {
        val state = uiState.value
        val session = state.sessions.firstOrNull { it.id == sessionId }
            ?: return@withContext PdfExportResult(false, "workout_report.pdf", message = "Workout session not found.")
        val bytes = PdfReportGenerator.generateWorkoutReportBytes(
            context = getApplication(),
            session = session,
            day = state.dayById(session.dayId),
            exercises = state.exercises,
            setLogs = state.setLogs,
            plankEntry = state.plankForSession(sessionId),
            betweenSetPlanks = state.betweenSetPlanksForSession(sessionId),
            defaultUnit = state.settings.defaultUnit,
            allSessions = state.completedSessions
        )
        PdfReportGenerator.savePdfToDownloads(
            context = getApplication(),
            fileName = PdfReportGenerator.workoutFileName(session),
            pdfBytes = bytes
        )
    }

    suspend fun exportMonthlyPdf(year: Int, monthZeroIndexed: Int): PdfExportResult = withContext(Dispatchers.IO) {
        val state = uiState.value
        val periodSessions = AnalyticsEngine.filterSessionsForMonth(state.completedSessions, year, monthZeroIndexed)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
        }
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
        val quarter = QuarterPeriod.fromEpochMillis(cal.timeInMillis)
        val bytes = PdfReportGenerator.generatePeriodReportBytes(
            context = getApplication(),
            reportTitle = "MONTHLY REPORT",
            periodSubtitle = monthLabel,
            periodSessions = periodSessions,
            allSessions = state.completedSessions,
            setLogs = state.setLogs,
            exercises = state.exercises,
            quarter = quarter,
            defaultUnit = state.settings.defaultUnit
        )
        PdfReportGenerator.savePdfToDownloads(
            context = getApplication(),
            fileName = PdfReportGenerator.monthlyFileName(year, monthZeroIndexed),
            pdfBytes = bytes
        )
    }

    suspend fun exportQuarterlyPdf(quarter: QuarterPeriod): PdfExportResult = withContext(Dispatchers.IO) {
        val state = uiState.value
        val periodSessions = AnalyticsEngine.filterSessionsForQuarter(state.completedSessions, quarter)
        val bytes = PdfReportGenerator.generatePeriodReportBytes(
            context = getApplication(),
            reportTitle = "QUARTERLY REPORT",
            periodSubtitle = "Quarter: ${quarter.label}",
            periodSessions = periodSessions,
            allSessions = state.completedSessions,
            setLogs = state.setLogs,
            exercises = state.exercises,
            quarter = quarter,
            defaultUnit = state.settings.defaultUnit
        )
        PdfReportGenerator.savePdfToDownloads(
            context = getApplication(),
            fileName = PdfReportGenerator.quarterlyFileName(quarter),
            pdfBytes = bytes
        )
    }

    // --- Single-Image AI Report JPEG Export (Pictures/GymPilot via MediaStore on API 29+, SAF fallback on API 24-28) ---

    suspend fun exportAiReportJpeg(sessionId: String?): AiReportExportResult {
        if (!_isExportingAiReport.compareAndSet(false, true)) {
            return AiReportExportResult(
                success = false,
                fileName = "GymPilot_AI_Report.jpg",
                message = "AI Report export is already in progress."
            )
        }
        return try {
            withContext(Dispatchers.IO) {
                val state = uiState.value
                val session = if (sessionId != null) {
                    state.sessions.firstOrNull { it.id == sessionId }
                } else {
                    state.lastCompletedSession
                } ?: return@withContext AiReportExportResult(
                    success = false,
                    fileName = "GymPilot_AI_Report.jpg",
                    message = "No completed workout report available to export."
                )

                val sessionLogs = state.setLogsForSession(session.id)
                val plankEntry = state.plankForSession(session.id)
                val cardioList = state.cardioForSession(session.id)
                val betweenPlanks = state.betweenSetPlanksForSession(session.id)

                if (sessionLogs.isEmpty() && plankEntry == null && cardioList.isEmpty() && betweenPlanks.isEmpty()) {
                    return@withContext AiReportExportResult(
                        success = false,
                        fileName = AiReportImageGenerator.aiReportFileName(session),
                        message = "Cannot export an empty workout report. Log at least one set first."
                    )
                }

                val reportData = AiReportImageGenerator.buildReportData(
                    session = session,
                    day = state.dayById(session.dayId),
                    dayGroups = state.groupsForDay(session.dayId),
                    allExercises = state.exercises,
                    allSessions = state.completedSessions,
                    allSetLogs = state.setLogs,
                    cardioEntries = cardioList,
                    plankEntry = plankEntry,
                    betweenSetPlanks = betweenPlanks,
                    configuredRestSeconds = state.settings.restDurationSeconds,
                    defaultUnit = state.settings.defaultUnit
                )

                val (jpegBytes, width, height) = AiReportImageGenerator.generateAiReportJpegBytes(
                    context = getApplication(),
                    data = reportData
                )

                AiReportImageGenerator.saveJpegToGallery(
                    context = getApplication(),
                    fileName = reportData.fileName,
                    jpegBytes = jpegBytes,
                    imageWidth = width,
                    imageHeight = height
                )
            }
        } catch (oom: OutOfMemoryError) {
            AiReportExportResult(
                success = false,
                fileName = "GymPilot_AI_Report.jpg",
                message = "Could not generate AI Report: not enough memory for image."
            )
        } catch (e: Exception) {
            AiReportExportResult(
                success = false,
                fileName = "GymPilot_AI_Report.jpg",
                message = "Failed to export AI Report: ${e.message ?: "Unexpected error"}"
            )
        } finally {
            _isExportingAiReport.value = false
        }
    }

    // --- Edits, Groups, History, Backup & Settings ---

    fun updateSessionNotes(sessionId: String, notes: String) {
        viewModelScope.launch {
            val session = uiState.value.sessions.firstOrNull { it.id == sessionId } ?: return@launch
            repository.updateSessionNotes(session, notes)
        }
    }

    fun updateExercise(exercise: ExerciseEntity) {
        viewModelScope.launch {
            repository.updateExercise(exercise)
            _snackbarMessage.value = "Updated ${exercise.name}"
        }
    }

    fun saveDayGroups(dayId: String, groups: List<ExerciseGroupEntity>) {
        viewModelScope.launch {
            repository.saveDayGroups(dayId, groups)
            _snackbarMessage.value = "Saved group order"
        }
    }

    fun resetDayGroups(dayId: String) {
        viewModelScope.launch {
            repository.resetDayGroupsToDefault(dayId)
            _snackbarMessage.value = "Restored default groups"
        }
    }

    fun deleteSessionWithUndo(sessionId: String) {
        viewModelScope.launch {
            val snapshot = repository.deleteSessionWithUndoSnapshot(sessionId)
            if (snapshot != null) {
                _undoSnapshot.value = snapshot
                _snackbarMessage.value = "Session deleted"
            }
        }
    }

    fun undoDeleteSession() {
        viewModelScope.launch {
            val snapshot = _undoSnapshot.value ?: return@launch
            repository.restoreDeletedSession(snapshot)
            _undoSnapshot.value = null
            _snackbarMessage.value = "Session restored"
        }
    }

    fun clearUndoSnapshot() {
        _undoSnapshot.value = null
    }

    suspend fun generateExportJson(): String = repository.exportBackupJson()

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(json)
            _snackbarMessage.value = result.fold(
                onSuccess = { it },
                onFailure = { "Import failed: ${it.message ?: "Invalid JSON"}" }
            )
        }
    }

    // Settings updates
    fun setDefaultUnit(unit: String) = viewModelScope.launch { prefsRepo.setDefaultUnit(unit) }
    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
    fun setVibrationEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setVibrationEnabled(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setNotificationsEnabled(enabled) }
    fun setHighContrastMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHighContrastMode(enabled) }
    fun setPlankWeekOverride(week: Int) = viewModelScope.launch { prefsRepo.setPlankWeekOverride(week) }
    fun setRestDurationSeconds(sec: Int) = viewModelScope.launch { prefsRepo.setRestDurationSeconds(sec) }
    fun setBetweenSetPlankSeconds(sec: Int) = viewModelScope.launch { prefsRepo.setBetweenSetPlankSeconds(sec) }
    fun setLanguageCode(code: String) = viewModelScope.launch { prefsRepo.setLanguageCode(code) }
}
