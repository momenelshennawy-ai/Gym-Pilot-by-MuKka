package com.example.analytics

import com.example.data.local.ExerciseEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutSessionEntity
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Quarterly period following the required independent calendar cycle:
 * - Dec–Feb (WINTER)
 * - Mar–May (SPRING)
 * - Jun–Aug (SUMMER)
 * - Sep–Nov (AUTUMN)
 */
data class QuarterPeriod(
    val seasonIndex: Int, // 0=Dec-Feb, 1=Mar-May, 2=Jun-Aug, 3=Sep-Nov
    val anchorYear: Int   // Year of the quarter's starting month (Dec belongs to next winter anchorYear = that Dec's year)
) : Comparable<QuarterPeriod> {

    val label: String
        get() = when (seasonIndex) {
            0 -> "Dec $anchorYear – Feb ${anchorYear + 1}"
            1 -> "Mar – May $anchorYear"
            2 -> "Jun – Aug $anchorYear"
            else -> "Sep – Nov $anchorYear"
        }

    val shortLabel: String
        get() = when (seasonIndex) {
            0 -> "Dec–Feb"
            1 -> "Mar–May"
            2 -> "Jun–Aug"
            else -> "Sep–Nov"
        }

    fun previous(): QuarterPeriod = when (seasonIndex) {
        0 -> QuarterPeriod(3, anchorYear)       // Dec 2025–Feb 2026 -> Sep–Nov 2025
        1 -> QuarterPeriod(0, anchorYear - 1)   // Mar–May 2026 -> Dec 2025–Feb 2026
        else -> QuarterPeriod(seasonIndex - 1, anchorYear)
    }

    override fun compareTo(other: QuarterPeriod): Int {
        val cmpYear = anchorYear.compareTo(other.anchorYear)
        return if (cmpYear != 0) cmpYear else seasonIndex.compareTo(other.seasonIndex)
    }

    companion object {
        fun fromEpochMillis(epochMillis: Long): QuarterPeriod {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            val month = cal.get(Calendar.MONTH) // 0=Jan..11=Dec
            val year = cal.get(Calendar.YEAR)
            return when (month) {
                Calendar.DECEMBER -> QuarterPeriod(0, year)
                Calendar.JANUARY, Calendar.FEBRUARY -> QuarterPeriod(0, year - 1)
                Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> QuarterPeriod(1, year)
                Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> QuarterPeriod(2, year)
                else -> QuarterPeriod(3, year)
            }
        }
    }
}

enum class AnalyticsTrend { UP, DOWN, STABLE, NO_PREVIOUS_DATA }

/**
 * The three independent muscle group analytics buckets (never compared against each other).
 */
enum class MuscleAnalyticsGroup(val id: String, val displayName: String, val dayId: String) {
    CHEST_BACK("chest_back", "Chest & Back", "day1"),
    ARMS("arms", "Arms", "day2"),
    LEGS("legs", "Legs", "day3");

    companion object {
        fun fromDayId(dayId: String): MuscleAnalyticsGroup? = entries.firstOrNull { it.dayId == dayId }
    }
}

data class SessionVolumeSummary(
    val sessionId: String,
    val dayId: String,
    val dateMillis: Long,
    val totalVolume: Double,
    val totalEquipmentUsed: Int,
    val totalSets: Int,
    val totalReps: Int,
    val unit: String
)

data class VolumeBarPoint(
    val label: String,
    val value: Double,
    val dateMillis: Long
)

data class MuscleGroupAnalytics(
    val group: MuscleAnalyticsGroup,
    val currentQuarter: QuarterPeriod,
    val totalVolumeScore: Double,
    val totalEquipmentUsed: Int,
    val totalSets: Int,
    val totalReps: Int,
    val sessionsInQuarter: Int,
    val benchmarkVolume: Double?,
    val benchmarkSourceLabel: String, // e.g., "Quarter Start Baseline", "Prev Quarter Best", or "No Previous Data"
    val percentChange: Double?,
    val trend: AnalyticsTrend,
    val comparisonLabel: String,
    val personalRecordVolume: Double?,
    val unit: String,
    val last3MonthsPoints: List<VolumeBarPoint>
)

data class OverallAnalyticsSnapshot(
    val currentQuarter: QuarterPeriod,
    val totalVolumeScore: Double,
    val totalEquipmentUsed: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalCompletedSessions: Int,
    val percentChange: Double?,
    val trend: AnalyticsTrend,
    val comparisonLabel: String,
    val unit: String,
    val groupAnalytics: List<MuscleGroupAnalytics>,
    val last3MonthsSessionBars: List<VolumeBarPoint>
)

/**
 * Directional progress indicator calculated from comparable strength measurements
 * (never treating increased volume alone as proven strength improvement).
 */
enum class ProgressIndicator(val code: String) {
    UP("UP"),
    DOWN("DOWN"),
    FLAT("FLAT"),
    NEW("NEW")
}

data class ExerciseSessionMetrics(
    val sessionId: String,
    val dateMillis: Long,
    val totalSets: Int,
    val completedSets: Int,
    val totalReps: Int,
    val totalVolume: Double,
    val maxWorkingWeight: Double,
    val repsAtMaxWeight: Int,
    val bestSetVolume: Double,
    val unit: String,
    val sets: List<SetLogEntity>
) {
    /** Total weight lifted equals sum(weight * reps) over completed sets. */
    val totalWeightLifted: Double get() = totalVolume
}

data class ExerciseBaselineProgress(
    val exerciseId: String,
    val baseline: ExerciseSessionMetrics?,
    val latest: ExerciseSessionMetrics?,
    val bestComparable: ExerciseSessionMetrics?,
    val indicator: ProgressIndicator,
    val weightDeltaVsBaseline: Double?,
    val repsDeltaAtMaxVsBaseline: Int?,
    val volumeDeltaPctVsBaseline: Double?,
    val weightDeltaVsPrev: Double?,
    val history: List<ExerciseSessionMetrics>,
    val explanationLabel: String,
    val volumeSummaryLabel: String
)

data class PeriodMetricPoint(
    val label: String,
    val totalVolume: Double,
    val maxWeight: Double,
    val totalReps: Int,
    val totalSets: Int,
    val sessionsCount: Int,
    val periodStartMillis: Long
)

data class TrainingConsistencySummary(
    val completedSessionsCount: Int,
    val activeWeeksCount: Int,
    val avgSessionsPerWeek: Double,
    val daysSinceLastWorkout: Int?,
    val completionRatePercent: Int
)

data class PersonalRecordEntry(
    val exerciseId: String,
    val exerciseName: String,
    val maxWeight: Double,
    val repsAtMax: Int,
    val bestSetVolume: Double,
    val unit: String,
    val dateMillis: Long
)

object AnalyticsEngine {

    private const val THREE_MONTHS_MS = 92L * 24L * 60L * 60L * 1000L

    /**
     * Training Volume = sum(weight * reps) over completed sets.
     * For uniform sets this equals (Weight × Reps × Sets).
     */
    fun calculateSetLogsVolume(logs: List<SetLogEntity>): Double =
        logs.filter { it.completed }.sumOf { it.weight * it.reps }

    fun summarizeSession(
        session: WorkoutSessionEntity,
        setLogs: List<SetLogEntity>,
        defaultUnit: String
    ): SessionVolumeSummary {
        val completed = setLogs.filter { it.sessionId == session.id && it.completed }
        val unit = completed.firstOrNull()?.unit ?: defaultUnit
        return SessionVolumeSummary(
            sessionId = session.id,
            dayId = session.dayId,
            dateMillis = session.completedAt ?: session.startedAt,
            totalVolume = calculateSetLogsVolume(completed),
            totalEquipmentUsed = completed.map { it.exerciseId }.distinct().size,
            totalSets = completed.size,
            totalReps = completed.sumOf { it.reps },
            unit = unit
        )
    }

    /**
     * Computes full analytics for the current quarter without comparing different muscle groups against each other.
     */
    fun computeOverview(
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        exercises: List<ExerciseEntity>,
        defaultUnit: String,
        nowMillis: Long = System.currentTimeMillis()
    ): OverallAnalyticsSnapshot {
        val completedSessions = sessions
            .filter { it.completedAt != null }
            .sortedBy { it.completedAt }
        val currentQuarter = QuarterPeriod.fromEpochMillis(nowMillis)
        val logsBySession = setLogs.groupBy { it.sessionId }
        val summaries = completedSessions.map { summarizeSession(it, logsBySession[it.id].orEmpty(), defaultUnit) }

        val groupAnalytics = MuscleAnalyticsGroup.entries.map { group ->
            computeMuscleGroupAnalytics(
                group = group,
                currentQuarter = currentQuarter,
                allSummaries = summaries,
                defaultUnit = defaultUnit,
                nowMillis = nowMillis
            )
        }

        val currentQuarterSummaries = summaries.filter { QuarterPeriod.fromEpochMillis(it.dateMillis) == currentQuarter }
        val prevQuarter = currentQuarter.previous()
        val prevQuarterSummaries = summaries.filter { QuarterPeriod.fromEpochMillis(it.dateMillis) == prevQuarter }

        val totalVolume = currentQuarterSummaries.sumOf { it.totalVolume }
            .takeIf { currentQuarterSummaries.isNotEmpty() }
            ?: summaries.sumOf { it.totalVolume }
        val totalSets = currentQuarterSummaries.sumOf { it.totalSets }
            .takeIf { currentQuarterSummaries.isNotEmpty() }
            ?: summaries.sumOf { it.totalSets }
        val totalReps = currentQuarterSummaries.sumOf { it.totalReps }
            .takeIf { currentQuarterSummaries.isNotEmpty() }
            ?: summaries.sumOf { it.totalReps }
        val equipmentIds = if (currentQuarterSummaries.isNotEmpty()) {
            val ids = currentQuarterSummaries.map { it.sessionId }.toSet()
            setLogs.filter { it.sessionId in ids && it.completed }.map { it.exerciseId }.distinct().size
        } else {
            setLogs.filter { it.completed }.map { it.exerciseId }.distinct().size
        }

        val (pct, trend, label) = when {
            currentQuarterSummaries.size >= 2 -> {
                val latest = currentQuarterSummaries.last().totalVolume
                val baseline = currentQuarterSummaries.first().totalVolume
                compareVolumes(latest, baseline, "vs Quarter Start")
            }
            currentQuarterSummaries.size == 1 && prevQuarterSummaries.isNotEmpty() -> {
                val prevBest = prevQuarterSummaries.maxOf { it.totalVolume }
                compareVolumes(currentQuarterSummaries.first().totalVolume, prevBest, "vs Prev Qtr Best")
            }
            else -> Triple(null, AnalyticsTrend.NO_PREVIOUS_DATA, "No Previous Data")
        }

        val cutoff = nowMillis - THREE_MONTHS_MS
        val bars = summaries
            .filter { it.dateMillis >= cutoff }
            .takeLast(12)
            .map { s ->
                val shortDay = s.dayId.replace("day", "D")
                VolumeBarPoint(shortDay, s.totalVolume, s.dateMillis)
            }

        // Reference exercises parameter cleanly for future muscle-level filtering
        val unit = setLogs.firstOrNull { it.completed && exercises.any { e -> e.id == it.exerciseId } }?.unit ?: defaultUnit

        return OverallAnalyticsSnapshot(
            currentQuarter = currentQuarter,
            totalVolumeScore = totalVolume,
            totalEquipmentUsed = equipmentIds,
            totalSets = totalSets,
            totalReps = totalReps,
            totalCompletedSessions = completedSessions.size,
            percentChange = pct,
            trend = trend,
            comparisonLabel = label,
            unit = unit,
            groupAnalytics = groupAnalytics,
            last3MonthsSessionBars = bars
        )
    }

    /**
     * Independent quarterly progression for a SINGLE muscle group:
     * - Compares within the same quarter against the accumulated history from quarter start.
     * - At the start of a new quarter (0 workouts logged yet), displays the previous quarter's best as benchmark.
     * - Never deletes historical data.
     */
    fun computeMuscleGroupAnalytics(
        group: MuscleAnalyticsGroup,
        currentQuarter: QuarterPeriod,
        allSummaries: List<SessionVolumeSummary>,
        defaultUnit: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MuscleGroupAnalytics {
        val groupSessions = allSummaries
            .filter { it.dayId == group.dayId }
            .sortedBy { it.dateMillis }
        val inQuarter = groupSessions.filter { QuarterPeriod.fromEpochMillis(it.dateMillis) == currentQuarter }
        val prevQuarter = currentQuarter.previous()
        val inPrevQuarter = groupSessions.filter { QuarterPeriod.fromEpochMillis(it.dateMillis) == prevQuarter }
        val prevQuarterBest = inPrevQuarter.maxOfOrNull { it.totalVolume }

        val prVolume = groupSessions.maxOfOrNull { it.totalVolume }
        val unit = groupSessions.lastOrNull()?.unit ?: defaultUnit

        val totalVolume = inQuarter.sumOf { it.totalVolume }
        val totalSets = inQuarter.sumOf { it.totalSets }
        val totalReps = inQuarter.sumOf { it.totalReps }
        val maxEquip = inQuarter.maxOfOrNull { it.totalEquipmentUsed } ?: 0

        val benchmark: Double?
        val benchmarkSource: String
        val pctChange: Double?
        val trend: AnalyticsTrend
        val comparisonLabel: String

        when {
            inQuarter.isEmpty() && prevQuarterBest != null && prevQuarterBest > 0.0 -> {
                benchmark = prevQuarterBest
                benchmarkSource = "Prev Quarter Best Benchmark"
                pctChange = null
                trend = AnalyticsTrend.NO_PREVIOUS_DATA
                comparisonLabel = "No Previous Data"
            }
            inQuarter.isEmpty() -> {
                benchmark = null
                benchmarkSource = "No Previous Data"
                pctChange = null
                trend = AnalyticsTrend.NO_PREVIOUS_DATA
                comparisonLabel = "No Previous Data"
            }
            inQuarter.size == 1 -> {
                // First workout of the new quarter resets the active baseline while preserving history
                if (prevQuarterBest != null && prevQuarterBest > 0.0) {
                    benchmark = prevQuarterBest
                    benchmarkSource = "Prev Quarter Best"
                    val cmp = compareVolumes(inQuarter.first().totalVolume, prevQuarterBest, "vs Prev Qtr Best")
                    pctChange = cmp.first
                    trend = cmp.second
                    comparisonLabel = cmp.third
                } else {
                    benchmark = inQuarter.first().totalVolume
                    benchmarkSource = "Quarter Baseline Set"
                    pctChange = null
                    trend = AnalyticsTrend.NO_PREVIOUS_DATA
                    comparisonLabel = "No Previous Data"
                }
            }
            else -> {
                val quarterStartVolume = inQuarter.first().totalVolume
                val latestVolume = inQuarter.last().totalVolume
                benchmark = quarterStartVolume
                benchmarkSource = "Quarter Start Baseline"
                val cmp = compareVolumes(latestVolume, quarterStartVolume, "vs Quarter Start")
                pctChange = cmp.first
                trend = cmp.second
                comparisonLabel = cmp.third
            }
        }

        val cutoff = nowMillis - THREE_MONTHS_MS
        val chartPoints = groupSessions
            .filter { it.dateMillis >= cutoff }
            .takeLast(10)
            .mapIndexed { idx, s -> VolumeBarPoint("S${idx + 1}", s.totalVolume, s.dateMillis) }

        return MuscleGroupAnalytics(
            group = group,
            currentQuarter = currentQuarter,
            totalVolumeScore = totalVolume,
            totalEquipmentUsed = maxEquip,
            totalSets = totalSets,
            totalReps = totalReps,
            sessionsInQuarter = inQuarter.size,
            benchmarkVolume = benchmark,
            benchmarkSourceLabel = benchmarkSource,
            percentChange = pctChange,
            trend = trend,
            comparisonLabel = comparisonLabel,
            personalRecordVolume = prVolume,
            unit = unit,
            last3MonthsPoints = chartPoints
        )
    }

    fun compareVolumes(current: Double, previous: Double, suffix: String): Triple<Double?, AnalyticsTrend, String> {
        if (previous <= 0.0) {
            return Triple(null, AnalyticsTrend.NO_PREVIOUS_DATA, "No Previous Data")
        }
        val pct = ((current - previous) / previous) * 100.0
        return when {
            pct > 0.5 -> Triple(pct, AnalyticsTrend.UP, String.format(Locale.US, "+%.1f%% %s", pct, suffix))
            pct < -0.5 -> Triple(pct, AnalyticsTrend.DOWN, String.format(Locale.US, "%.1f%% %s", pct, suffix))
            else -> Triple(pct, AnalyticsTrend.STABLE, "Stable $suffix")
        }
    }

    fun filterSessionsForMonth(
        sessions: List<WorkoutSessionEntity>,
        year: Int,
        monthZeroIndexed: Int
    ): List<WorkoutSessionEntity> {
        val cal = Calendar.getInstance()
        return sessions.filter { s ->
            val ts = s.completedAt ?: return@filter false
            cal.timeInMillis = ts
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == monthZeroIndexed
        }.sortedBy { it.completedAt }
    }

    fun filterSessionsForQuarter(
        sessions: List<WorkoutSessionEntity>,
        quarter: QuarterPeriod
    ): List<WorkoutSessionEntity> = sessions.filter { s ->
        val ts = s.completedAt ?: return@filter false
        QuarterPeriod.fromEpochMillis(ts) == quarter
    }.sortedBy { it.completedAt }

    /**
     * Computes independent, set-level performance metrics for an exercise with a PERMANENT baseline:
     * - Baseline = FIRST chronological completed session containing >= 1 completed working set
     *   (falls back to all completed sets if a session only logged warmup sets).
     * - Baseline is NEVER auto-reset across months or quarters.
     * - Directional indicator (UP / DOWN / FLAT / NEW) is based on comparable strength:
     *   maxWorkingWeight, tie-broken by repsAtMaxWeight.
     * - Increased volume alone (e.g., extra sets at identical weight & reps) is NEVER reported as UP strength.
     */
    fun computeExerciseProgress(
        exerciseId: String,
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        defaultUnit: String
    ): ExerciseBaselineProgress {
        val completedById = sessions
            .filter { it.completedAt != null }
            .associateBy { it.id }

        val grouped = setLogs
            .filter { it.exerciseId == exerciseId && it.sessionId in completedById }
            .groupBy { it.sessionId }

        val history = grouped.entries
            .mapNotNull { (sessionId, sessionSets) ->
                val completedSets = sessionSets.filter { it.completed }.sortedBy { it.setNumber }
                if (completedSets.isEmpty()) return@mapNotNull null
                val sessionDate = completedById[sessionId]?.completedAt
                    ?: completedById[sessionId]?.startedAt
                    ?: return@mapNotNull null

                val workingSets = completedSets.filter { !it.isWarmup }.ifEmpty { completedSets }
                val bestStrengthSet = workingSets.maxWithOrNull(
                    compareBy<SetLogEntity>({ it.weight }, { it.reps })
                ) ?: return@mapNotNull null

                val totalVol = completedSets.sumOf { it.weight * it.reps }
                val bestSetVol = completedSets.maxOfOrNull { it.weight * it.reps } ?: 0.0
                val unit = bestStrengthSet.unit.ifBlank { defaultUnit }

                ExerciseSessionMetrics(
                    sessionId = sessionId,
                    dateMillis = sessionDate,
                    totalSets = sessionSets.size,
                    completedSets = completedSets.size,
                    totalReps = completedSets.sumOf { it.reps },
                    totalVolume = totalVol,
                    maxWorkingWeight = bestStrengthSet.weight,
                    repsAtMaxWeight = bestStrengthSet.reps,
                    bestSetVolume = bestSetVol,
                    unit = unit,
                    sets = sessionSets.sortedBy { it.setNumber }
                )
            }
            .sortedBy { it.dateMillis }

        val baseline = history.firstOrNull()
        val latest = history.lastOrNull()
        val bestComparable = history.maxWithOrNull(
            compareBy<ExerciseSessionMetrics>({ it.maxWorkingWeight }, { it.repsAtMaxWeight })
        )

        if (baseline == null || latest == null || history.size < 2) {
            return ExerciseBaselineProgress(
                exerciseId = exerciseId,
                baseline = baseline,
                latest = latest,
                bestComparable = bestComparable,
                indicator = ProgressIndicator.NEW,
                weightDeltaVsBaseline = null,
                repsDeltaAtMaxVsBaseline = null,
                volumeDeltaPctVsBaseline = null,
                weightDeltaVsPrev = null,
                history = history,
                explanationLabel = if (baseline == null) "NEW: No sessions logged" else "NEW: Baseline recorded",
                volumeSummaryLabel = latest?.let { "Vol: ${formatVolume(it.totalVolume, it.unit)}" } ?: "Vol: 0 $defaultUnit"
            )
        }

        val weightDelta = latest.maxWorkingWeight - baseline.maxWorkingWeight
        val repsDeltaAtMax = latest.repsAtMaxWeight - baseline.repsAtMaxWeight
        val prev = history[history.size - 2]
        val weightDeltaVsPrev = latest.maxWorkingWeight - prev.maxWorkingWeight

        val volDeltaPct = if (baseline.totalVolume > 0.0) {
            ((latest.totalVolume - baseline.totalVolume) / baseline.totalVolume) * 100.0
        } else null

        val indicator = when {
            weightDelta > 0.01 -> ProgressIndicator.UP
            weightDelta < -0.01 -> ProgressIndicator.DOWN
            repsDeltaAtMax > 0 -> ProgressIndicator.UP
            repsDeltaAtMax < 0 -> ProgressIndicator.DOWN
            else -> ProgressIndicator.FLAT
        }

        val volNote = if (volDeltaPct != null && abs(volDeltaPct) >= 0.5) {
            val sign = if (volDeltaPct > 0) "+" else ""
            String.format(Locale.US, "vol %s%.0f%%", sign, volDeltaPct)
        } else {
            "vol unchanged"
        }

        val explanation = when (indicator) {
            ProgressIndicator.UP -> when {
                weightDelta > 0.01 -> String.format(Locale.US, "UP: +%s vs Baseline", formatCompactNumber(weightDelta) + " " + latest.unit)
                else -> "UP: +$repsDeltaAtMax reps at ${formatCompactNumber(latest.maxWorkingWeight)} ${latest.unit}"
            }
            ProgressIndicator.DOWN -> when {
                weightDelta < -0.01 -> String.format(Locale.US, "DOWN: %s vs Baseline", formatCompactNumber(weightDelta) + " " + latest.unit)
                else -> "DOWN: $repsDeltaAtMax reps at ${formatCompactNumber(latest.maxWorkingWeight)} ${latest.unit}"
            }
            ProgressIndicator.FLAT -> {
                if (volDeltaPct != null && volDeltaPct > 0.5) {
                    "FLAT: Same strength ($volNote)"
                } else {
                    "FLAT: Stable vs Baseline"
                }
            }
            ProgressIndicator.NEW -> "NEW: Baseline recorded"
        }

        val volumeSummary = if (volDeltaPct != null) {
            val sign = if (volDeltaPct >= 0) "+" else ""
            String.format(Locale.US, "Volume %s%.1f%% vs Baseline", sign, volDeltaPct)
        } else {
            "Vol: ${formatVolume(latest.totalVolume, latest.unit)}"
        }

        return ExerciseBaselineProgress(
            exerciseId = exerciseId,
            baseline = baseline,
            latest = latest,
            bestComparable = bestComparable,
            indicator = indicator,
            weightDeltaVsBaseline = weightDelta,
            repsDeltaAtMaxVsBaseline = repsDeltaAtMax,
            volumeDeltaPctVsBaseline = volDeltaPct,
            weightDeltaVsPrev = weightDeltaVsPrev,
            history = history,
            explanationLabel = explanation,
            volumeSummaryLabel = volumeSummary
        )
    }

    fun computeMonthlySeries(
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        defaultUnit: String,
        monthsCount: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): List<PeriodMetricPoint> {
        val completed = sessions.filter { it.completedAt != null }
        val logsBySession = setLogs.groupBy { it.sessionId }
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -(monthsCount - 1))
        }
        val monthFmt = java.text.SimpleDateFormat("MMM", Locale.US)
        val out = mutableListOf<PeriodMetricPoint>()
        repeat(monthsCount) {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            val startMs = cal.timeInMillis
            val inMonth = filterSessionsForMonth(completed, y, m)
            val completedSets = inMonth.flatMap { logsBySession[it.id].orEmpty() }.filter { it.completed }
            val workingSets = completedSets.filter { !it.isWarmup }.ifEmpty { completedSets }
            out += PeriodMetricPoint(
                label = monthFmt.format(cal.time),
                totalVolume = calculateSetLogsVolume(completedSets),
                maxWeight = workingSets.maxOfOrNull { it.weight } ?: 0.0,
                totalReps = completedSets.sumOf { it.reps },
                totalSets = completedSets.size,
                sessionsCount = inMonth.size,
                periodStartMillis = startMs
            )
            cal.add(Calendar.MONTH, 1)
        }
        return out
    }

    fun computeQuarterlySeries(
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        defaultUnit: String,
        quartersCount: Int = 4,
        nowMillis: Long = System.currentTimeMillis()
    ): List<PeriodMetricPoint> {
        val completed = sessions.filter { it.completedAt != null }
        val logsBySession = setLogs.groupBy { it.sessionId }
        val quarters = mutableListOf<QuarterPeriod>()
        var cursor = QuarterPeriod.fromEpochMillis(nowMillis)
        repeat(quartersCount) {
            quarters += cursor
            cursor = cursor.previous()
        }
        return quarters.reversed().map { q ->
            val inQuarter = filterSessionsForQuarter(completed, q)
            val completedSets = inQuarter.flatMap { logsBySession[it.id].orEmpty() }.filter { it.completed }
            val workingSets = completedSets.filter { !it.isWarmup }.ifEmpty { completedSets }
            val startCal = Calendar.getInstance().apply {
                val startMonth = when (q.seasonIndex) {
                    0 -> Calendar.DECEMBER
                    1 -> Calendar.MARCH
                    2 -> Calendar.JUNE
                    else -> Calendar.SEPTEMBER
                }
                set(q.anchorYear, startMonth, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            PeriodMetricPoint(
                label = q.shortLabel,
                totalVolume = calculateSetLogsVolume(completedSets),
                maxWeight = workingSets.maxOfOrNull { it.weight } ?: 0.0,
                totalReps = completedSets.sumOf { it.reps },
                totalSets = completedSets.size,
                sessionsCount = inQuarter.size,
                periodStartMillis = startCal.timeInMillis
            )
        }
    }

    fun computeTrainingConsistency(
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): TrainingConsistencySummary {
        val completed = sessions.filter { it.completedAt != null }.sortedBy { it.completedAt }
        if (completed.isEmpty()) {
            return TrainingConsistencySummary(
                completedSessionsCount = 0,
                activeWeeksCount = 0,
                avgSessionsPerWeek = 0.0,
                daysSinceLastWorkout = null,
                completionRatePercent = 0
            )
        }
        val cal = Calendar.getInstance()
        val weekBuckets = completed.map { s ->
            cal.timeInMillis = s.completedAt ?: s.startedAt
            "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.WEEK_OF_YEAR)}"
        }.toSet()
        val lastMs = completed.last().completedAt ?: completed.last().startedAt
        val daysSince = ((nowMillis - lastMs).coerceAtLeast(0L) / (24L * 60L * 60L * 1000L)).toInt()
        val avgPerWeek = completed.size.toDouble() / weekBuckets.size.coerceAtLeast(1)

        val completedIds = completed.map { it.id }.toSet()
        val relevantSets = setLogs.filter { it.sessionId in completedIds }
        val completionPct = if (relevantSets.isNotEmpty()) {
            ((relevantSets.count { it.completed } * 100.0) / relevantSets.size).toInt().coerceIn(0, 100)
        } else {
            100
        }

        return TrainingConsistencySummary(
            completedSessionsCount = completed.size,
            activeWeeksCount = weekBuckets.size,
            avgSessionsPerWeek = avgPerWeek,
            daysSinceLastWorkout = daysSince,
            completionRatePercent = completionPct
        )
    }

    fun computePersonalRecords(
        exercises: List<ExerciseEntity>,
        sessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        defaultUnit: String
    ): List<PersonalRecordEntry> {
        val exMap = exercises.associateBy { it.id }
        return setLogs.map { it.exerciseId }.distinct().mapNotNull { exId ->
            val progress = computeExerciseProgress(exId, sessions, setLogs, defaultUnit)
            val best = progress.bestComparable ?: return@mapNotNull null
            if (best.maxWorkingWeight <= 0.0 && best.bestSetVolume <= 0.0) return@mapNotNull null
            PersonalRecordEntry(
                exerciseId = exId,
                exerciseName = exMap[exId]?.name ?: exId,
                maxWeight = best.maxWorkingWeight,
                repsAtMax = best.repsAtMaxWeight,
                bestSetVolume = best.bestSetVolume,
                unit = best.unit,
                dateMillis = best.dateMillis
            )
        }.sortedByDescending { it.maxWeight }
    }

    private fun formatCompactNumber(v: Double): String =
        if (abs(v % 1.0) < 0.05) String.format(Locale.US, "%.0f", v)
        else String.format(Locale.US, "%.1f", v)

    fun formatVolume(volume: Double, unit: String): String {
        val rounded = if (abs(volume % 1.0) < 0.05) {
            String.format(Locale.US, "%,.0f", volume)
        } else {
            String.format(Locale.US, "%,.1f", volume)
        }
        return "$rounded $unit"
    }
}
