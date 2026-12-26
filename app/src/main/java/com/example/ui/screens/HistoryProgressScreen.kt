package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.analytics.AnalyticsEngine
import com.example.analytics.AnalyticsTrend
import com.example.analytics.ExerciseBaselineProgress
import com.example.analytics.ExerciseSessionMetrics
import com.example.analytics.MuscleGroupAnalytics
import com.example.analytics.PeriodMetricPoint
import com.example.analytics.ProgressIndicator
import com.example.analytics.QuarterPeriod
import com.example.analytics.TrainingConsistencySummary
import com.example.analytics.VolumeBarPoint
import com.example.data.local.SetLogEntity
import com.example.ui.ExerciseTrendPoint
import com.example.ui.GymPilotUiState
import com.example.ui.TrendDirection
import com.example.ui.components.MaleAnatomyDiagram
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
import com.example.ui.components.PilotOutlinedButton
import com.example.ui.components.SafetyFormFooter
import com.example.ui.components.formatDurationMinutes
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatWeight
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonDim
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDim
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.CharcoalInset
import com.example.ui.theme.CoolLightGray
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.dayAccentColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun HistoryProgressScreen(
    uiState: GymPilotUiState,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportMonthlyPdf: (year: Int, monthZeroIndexed: Int) -> Unit,
    onExportQuarterlyPdf: (QuarterPeriod) -> Unit,
    isExportingAiReport: Boolean = false,
    onExportAiReport: (sessionId: String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Analytics & Reports, 1 = Sessions, 2 = Exercise Trend, 3 = Muscle Groups
    var filterDayId by remember { mutableStateOf<String?>(null) }
    var filterDaysWindow by remember { mutableStateOf<Int?>(null) }
    var selectedExerciseId by remember(uiState.exercises) {
        mutableStateOf(uiState.exercises.firstOrNull { !it.isArchived }?.id ?: uiState.exercises.firstOrNull()?.id ?: "")
    }

    val overview = remember(uiState.completedSessions, uiState.setLogs, uiState.exercises, uiState.settings.defaultUnit) {
        uiState.analyticsOverview()
    }
    val monthlySeries = remember(uiState.completedSessions, uiState.setLogs, uiState.settings.defaultUnit) {
        uiState.monthlyPerformanceSeries(6)
    }
    val quarterlySeries = remember(uiState.completedSessions, uiState.setLogs, uiState.settings.defaultUnit) {
        uiState.quarterlyPerformanceSeries(4)
    }
    val consistency = remember(uiState.completedSessions, uiState.setLogs) {
        uiState.trainingConsistency()
    }

    val now = System.currentTimeMillis()
    val calNow = remember { Calendar.getInstance() }
    val filteredSessions = remember(uiState.completedSessions, filterDayId, filterDaysWindow) {
        uiState.completedSessions.filter { session ->
            val matchesDay = filterDayId == null || session.dayId == filterDayId
            val matchesDate = filterDaysWindow == null || (session.completedAt != null &&
                (now - session.completedAt) <= TimeUnit.DAYS.toMillis(filterDaysWindow!!.toLong()))
            matchesDay && matchesDate
        }
    }

    val activeExerciseId = if (uiState.exercises.any { it.id == selectedExerciseId }) {
        selectedExerciseId
    } else {
        uiState.exercises.firstOrNull()?.id ?: ""
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "QUARTERLY ANALYTICS & REPORTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureWhite
                    )
                    Text(
                        text = "Quarter: ${overview.currentQuarter.label}  •  Cycle: Dec–Feb, Mar–May, Jun–Aug, Sep–Nov",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
            }

            // Segmented Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(50))
                        .background(SlateSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf("Dashboard", "Sessions", "Exercises", "Muscles")
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) ElectricLime else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("history_tab_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) CharcoalBg else CoolLightGray
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                // Tab 0: Analytics Dashboard + Separate Muscle Groups + Centralized PDF Reports
                0 -> {
                    // Overall Training Volume Performance Score Card
                    item {
                        PilotCard(accentStripColor = ElectricLime) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "OVERALL VOLUME SCORE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricLime
                                )
                                AnalyticsTrendPill(overview.trend, overview.comparisonLabel)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = AnalyticsEngine.formatVolume(overview.totalVolumeScore, overview.unit),
                                style = MaterialTheme.typography.displaySmall,
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MiniMetricPill("EQUIPMENT", "${overview.totalEquipmentUsed}", Modifier.weight(1f))
                                MiniMetricPill("TOTAL SETS", "${overview.totalSets}", Modifier.weight(1f))
                                MiniMetricPill("TOTAL REPS", "${overview.totalReps}", Modifier.weight(1f))
                            }
                        }
                    }

                    // Bar Chart: Last 3 Months Session Volume
                    item {
                        PilotCard(accentStripColor = ChampagneGold) {
                            Text(
                                text = "LAST 3 MONTHS VOLUME TREND",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (overview.last3MonthsSessionBars.isEmpty()) {
                                Text(
                                    text = "No Previous Data — complete workouts to generate your volume bar chart.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoolLightGray
                                )
                            } else {
                                VolumeBarChartCanvas(
                                    bars = overview.last3MonthsSessionBars,
                                    barColor = ElectricLime,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp)
                                )
                            }
                        }
                    }

                    // Training Consistency Summary
                    item {
                        TrainingConsistencyCard(consistency = consistency)
                    }

                    // Interactive Monthly Performance Chart
                    item {
                        InteractivePeriodChartCard(
                            title = "MONTHLY PERFORMANCE (6 MONTHS)",
                            points = monthlySeries,
                            unit = overview.unit,
                            barColor = ElectricLime,
                            testTag = "monthly_performance_chart"
                        )
                    }

                    // Interactive Quarterly Performance Chart
                    item {
                        InteractivePeriodChartCard(
                            title = "QUARTERLY PERFORMANCE (4 QUARTERS)",
                            points = quarterlySeries,
                            unit = overview.unit,
                            barColor = ChampagneGold,
                            testTag = "quarterly_performance_chart"
                        )
                    }

                    // Separate Muscle Group Analytics (Chest & Back, Arms, Legs — NEVER compared against each other!)
                    item {
                        Text(
                            text = "INDEPENDENT MUSCLE GROUP PROGRESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                    }
                    items(overview.groupAnalytics, key = { it.group.id }) { grpData ->
                        IndependentMuscleGroupCard(data = grpData)
                    }

                    // Centralized PDF Reports & JSON Backup Section
                    item {
                        PilotCard(
                            borderColorOverride = ChampagneGold.copy(alpha = 0.5f),
                            accentStripColor = ChampagneGold
                        ) {
                            Text(
                                text = "CENTRALIZED REPORTS (SAVED TO DOWNLOADS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Export English Dashboard PDF Reports",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PilotOutlinedButton(
                                    text = "Monthly PDF",
                                    onClick = {
                                        onExportMonthlyPdf(
                                            calNow.get(Calendar.YEAR),
                                            calNow.get(Calendar.MONTH)
                                        )
                                    },
                                    icon = Icons.Outlined.PictureAsPdf,
                                    accentBorder = ElectricLime.copy(alpha = 0.5f),
                                    contentColor = ElectricLime,
                                    modifier = Modifier.weight(1f),
                                    testTag = "reports_export_monthly_pdf"
                                )
                                PilotOutlinedButton(
                                    text = "Quarterly PDF",
                                    onClick = { onExportQuarterlyPdf(overview.currentQuarter) },
                                    icon = Icons.Outlined.PictureAsPdf,
                                    accentBorder = ChampagneGold.copy(alpha = 0.55f),
                                    contentColor = ChampagneGold,
                                    modifier = Modifier.weight(1f),
                                    testTag = "reports_export_quarterly_pdf"
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PilotOutlinedButton(
                                    text = stringResource(R.string.history_export_json),
                                    onClick = onExportJson,
                                    icon = Icons.Outlined.Upload,
                                    modifier = Modifier.weight(1f),
                                    testTag = "history_export_json_button"
                                )
                                PilotOutlinedButton(
                                    text = stringResource(R.string.history_import_json),
                                    onClick = onImportJson,
                                    icon = Icons.Outlined.Download,
                                    modifier = Modifier.weight(1f),
                                    testTag = "history_import_json_button"
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = HairlineBorder)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Single-Image High-Contrast Workout Report (JPEG)",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolLightGray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            PilotOutlinedButton(
                                text = if (isExportingAiReport) "Exporting AI Report..." else "Export AI Report",
                                onClick = { onExportAiReport(uiState.lastCompletedSession?.id) },
                                icon = Icons.Outlined.Description,
                                accentBorder = ElectricLime.copy(alpha = 0.65f),
                                contentColor = ElectricLime,
                                enabled = !isExportingAiReport,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "reports_export_ai_report_button"
                            )
                        }
                    }
                }

                // Tab 1: Historical Sessions List
                1 -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChipPill("All Days", filterDayId == null) { filterDayId = null }
                            uiState.days.forEach { day ->
                                FilterChipPill(day.subtitle, filterDayId == day.id) {
                                    filterDayId = if (filterDayId == day.id) null else day.id
                                }
                            }
                            FilterChipPill("All Time", filterDaysWindow == null) { filterDaysWindow = null }
                            FilterChipPill("30d", filterDaysWindow == 30) { filterDaysWindow = 30 }
                            FilterChipPill("90d", filterDaysWindow == 90) { filterDaysWindow = 90 }
                        }
                    }

                    if (filteredSessions.isEmpty()) {
                        item {
                            PilotCard {
                                Text(
                                    text = "No Previous Data",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.history_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolLightGray
                                )
                            }
                        }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            val day = uiState.dayById(session.dayId)
                            val logs = uiState.setLogsForSession(session.id).filter { it.completed }
                            val vol = AnalyticsEngine.calculateSetLogsVolume(logs)
                            val unit = logs.firstOrNull()?.unit ?: uiState.settings.defaultUnit
                            val plank = uiState.plankForSession(session.id)

                            PilotCard(
                                accentStripColor = dayAccentColor(session.dayId),
                                onClick = { onOpenSession(session.id) },
                                modifier = Modifier.testTag("history_session_card_${session.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${day?.subtitle ?: ""} — ${day?.title ?: ""}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = PureWhite
                                        )
                                        Text(
                                            text = "${formatShortDate(session.completedAt)}  •  ${formatDurationMinutes(session.startedAt, session.completedAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CoolLightGray
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteSession(session.id) },
                                        modifier = Modifier.testTag("history_delete_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete session",
                                            tint = AlertCrimson
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MusclePill(
                                        AnalyticsEngine.formatVolume(vol, unit),
                                        ElectricLimeDim,
                                        textColor = ElectricLime,
                                        borderColor = ElectricLime.copy(alpha = 0.4f)
                                    )
                                    MusclePill("${logs.size} sets", SlateElevated, textColor = PureWhite)
                                    if (plank != null) {
                                        val pLbl = if (plank.isSkipped) "Plank Skipped" else "Plank ${plank.completedSeconds}s"
                                        MusclePill(pLbl, ChampagneGoldDim, textColor = ChampagneGold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab 2: Exercise Trend (includes archived historical exercises so their records are always preserved & viewable!)
                2 -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Select Exercise (Active & Historical)",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.exercises.forEach { ex ->
                                    val label = if (ex.isArchived) "${ex.name} (History)" else ex.name
                                    FilterChipPill(
                                        label = label,
                                        selected = activeExerciseId == ex.id,
                                        onClick = { selectedExerciseId = ex.id }
                                    )
                                }
                            }
                        }
                    }

                    val selectedEx = uiState.exerciseById(activeExerciseId)

                    item {
                        val baselineProgress = remember(
                            activeExerciseId,
                            uiState.completedSessions,
                            uiState.setLogs,
                            uiState.settings.defaultUnit
                        ) {
                            if (activeExerciseId.isNotEmpty()) {
                                uiState.exerciseBaselineProgress(activeExerciseId)
                            } else null
                        }
                        ExerciseAnalyticsDetailCard(
                            exerciseName = selectedEx?.name ?: "Exercise Trend",
                            isArchived = selectedEx?.isArchived == true,
                            progress = baselineProgress,
                            defaultUnit = uiState.settings.defaultUnit,
                            personalRecord = baselineProgress?.bestComparable
                        )
                    }
                }

                // Tab 3: Anatomy & Muscle Zones
                3 -> {
                    val summaries = uiState.muscleGroupSummaries()
                    val activeKeys = summaries.filter { it.sessionsCount > 0 }.map { it.muscleKey }.toSet()

                    item {
                        MaleAnatomyDiagram(
                            activeMuscleKeys = activeKeys.ifEmpty { setOf("chest", "lats", "front_delts", "quads") },
                            compact = false,
                            showFrontBackToggle = true
                        )
                    }

                    items(summaries, key = { it.muscleKey }) { summary ->
                        PilotCard(accentStripColor = if (summary.sessionsCount > 0) ElectricLime else null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite
                                    )
                                    Text(
                                        text = "${summary.sessionsCount} sessions logged",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoolLightGray
                                    )
                                }
                                if (summary.latestMaxWeight != null) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatWeight(summary.latestMaxWeight, summary.unit),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        TrendIndicatorBadge(summary.direction, summary.delta, summary.unit)
                                    }
                                } else {
                                    MusclePill("No Previous Data", CharcoalInset, textColor = MutedSlate)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SafetyFormFooter()
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun IndependentMuscleGroupCard(data: MuscleGroupAnalytics) {
    PilotCard(accentStripColor = dayAccentColor(data.group.dayId)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data.group.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold
                )
                Text(
                    text = AnalyticsEngine.formatVolume(data.totalVolumeScore, data.unit),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
            }
            AnalyticsTrendPill(data.trend, data.comparisonLabel)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniMetricPill("SESSIONS", "${data.sessionsInQuarter}", Modifier.weight(1f))
            MiniMetricPill("SETS", "${data.totalSets}", Modifier.weight(1f))
            MiniMetricPill("REPS", "${data.totalReps}", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        val prLabel = data.personalRecordVolume?.let {
            "PR: ${AnalyticsEngine.formatVolume(it, data.unit)}"
        } ?: "PR: No Previous Data"
        Text(
            text = "$prLabel  •  ${data.benchmarkSourceLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = CoolLightGray
        )
        if (data.last3MonthsPoints.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            VolumeBarChartCanvas(
                bars = data.last3MonthsPoints,
                barColor = dayAccentColor(data.group.dayId),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            )
        }
    }
}

@Composable
private fun MiniMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PureWhite)
    }
}

@Composable
private fun AnalyticsTrendPill(trend: AnalyticsTrend, label: String) {
    val (bg, border, icon, tint) = when (trend) {
        AnalyticsTrend.UP -> Quad(ElectricLimeDim, ElectricLime.copy(alpha = 0.45f), Icons.AutoMirrored.Rounded.TrendingUp, ElectricLime)
        AnalyticsTrend.DOWN -> Quad(AlertCrimsonDim, AlertCrimson.copy(alpha = 0.45f), Icons.AutoMirrored.Rounded.TrendingDown, AlertCrimson)
        AnalyticsTrend.STABLE -> Quad(CharcoalInset, HairlineBorder, Icons.AutoMirrored.Rounded.TrendingFlat, CoolLightGray)
        AnalyticsTrend.NO_PREVIOUS_DATA -> Quad(CharcoalInset, HairlineBorder, Icons.AutoMirrored.Rounded.TrendingFlat, MutedSlate)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun VolumeBarChartCanvas(
    bars: List<VolumeBarPoint>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = (bars.maxOfOrNull { it.value } ?: 1.0).coerceAtLeast(1.0)
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        val w = size.width
        val h = size.height
        val slotW = w / bars.size.coerceAtLeast(1)
        val barW = (slotW * 0.56f).coerceIn(6.dp.toPx(), 28.dp.toPx())

        drawLine(HairlineBorder, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
        bars.forEachIndexed { idx, pt ->
            val bh = ((pt.value / maxVal) * (h * 0.88f)).toFloat().coerceAtLeast(4.dp.toPx())
            val left = idx * slotW + (slotW - barW) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, h - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ElectricLime else SlateSurface)
            .border(1.dp, if (selected) ElectricLime else HairlineBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) CharcoalBg else CoolLightGray
        )
    }
}

@Composable
private fun TrendIndicatorBadge(
    direction: TrendDirection,
    delta: Double,
    unit: String
) {
    val (bg, border, icon, text, tint) = when (direction) {
        TrendDirection.UP -> Quintuple(
            ElectricLimeDim,
            ElectricLime.copy(alpha = 0.45f),
            Icons.AutoMirrored.Rounded.TrendingUp,
            "+${formatWeight(delta, unit)}",
            ElectricLime
        )
        TrendDirection.DOWN -> Quintuple(
            AlertCrimsonDim,
            AlertCrimson.copy(alpha = 0.45f),
            Icons.AutoMirrored.Rounded.TrendingDown,
            formatWeight(delta, unit),
            AlertCrimson
        )
        TrendDirection.SAME -> Quintuple(
            CharcoalInset,
            HairlineBorder,
            Icons.AutoMirrored.Rounded.TrendingFlat,
            "Stable",
            CoolLightGray
        )
        TrendDirection.FIRST -> Quintuple(
            ChampagneGoldDim,
            ChampagneGold.copy(alpha = 0.45f),
            Icons.AutoMirrored.Rounded.TrendingFlat,
            "Baseline",
            ChampagneGold
        )
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = text, tint = tint, modifier = Modifier.size(14.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)

@Composable
private fun DualToneLuxuryTrendChart(
    points: List<ExerciseTrendPoint>,
    modifier: Modifier = Modifier
) {
    val maxWeight = (points.maxOfOrNull { it.maxWeight } ?: 10.0).coerceAtLeast(1.0)
    val minWeight = (points.minOfOrNull { it.maxWeight } ?: 0.0).coerceAtMost(maxWeight)
    val weightSpan = (maxWeight - minWeight).takeIf { it > 0.01 } ?: 10.0

    val volumes = points.map { it.totalVolume }
    val maxVol = (volumes.maxOrNull() ?: 10.0).coerceAtLeast(1.0)
    val minVol = (volumes.minOrNull() ?: 0.0).coerceAtMost(maxVol)
    val volSpan = (maxVol - minVol).takeIf { it > 0.01 } ?: 10.0

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot("Max Weight", ElectricLime)
            ChartLegendDot("Total Volume", ChampagneGold)
        }
        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(CharcoalInset)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(HairlineBorder, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }
            if (points.size == 1) {
                val center = Offset(w / 2f, h * 0.45f)
                drawCircle(ElectricLime.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = center)
                drawCircle(ElectricLime, radius = 5.dp.toPx(), center = center)
            } else {
                val weightCoords = points.mapIndexed { idx, pt ->
                    val x = (idx.toFloat() / (points.size - 1).toFloat()) * w
                    val normY = ((pt.maxWeight - minWeight) / weightSpan).toFloat().coerceIn(0f, 1f)
                    Offset(x, h - (normY * (h * 0.78f) + h * 0.12f))
                }
                val volCoords = volumes.mapIndexed { idx, vol ->
                    val x = (idx.toFloat() / (volumes.size - 1).toFloat()) * w
                    val normY = ((vol - minVol) / volSpan).toFloat().coerceIn(0f, 1f)
                    Offset(x, h - (normY * (h * 0.65f) + h * 0.10f))
                }

                val goldPath = buildSmoothCurvePath(volCoords)
                drawPath(goldPath, ChampagneGold.copy(alpha = 0.22f), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(goldPath, ChampagneGold, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                val limePath = buildSmoothCurvePath(weightCoords)
                val fillPath = Path().apply {
                    addPath(limePath)
                    lineTo(weightCoords.last().x, h)
                    lineTo(weightCoords.first().x, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(ElectricLime.copy(alpha = 0.20f), Color.Transparent),
                        startY = 0f,
                        endY = h
                    )
                )
                drawPath(limePath, ElectricLime.copy(alpha = 0.28f), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(limePath, ElectricLime, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                weightCoords.forEach { pt ->
                    drawCircle(CharcoalInset, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(ElectricLime, radius = 3.5.dp.toPx(), center = pt)
                }
            }
        }
    }
}

private fun buildSmoothCurvePath(coords: List<Offset>): Path = Path().apply {
    if (coords.isEmpty()) return@apply
    moveTo(coords.first().x, coords.first().y)
    for (i in 0 until coords.lastIndex) {
        val p0 = coords[i]
        val p1 = coords[i + 1]
        val midX = (p0.x + p1.x) / 2f
        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = CoolLightGray)
    }
}
