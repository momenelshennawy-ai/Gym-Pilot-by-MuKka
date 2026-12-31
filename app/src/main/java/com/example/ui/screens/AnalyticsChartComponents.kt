package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.FiberNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.analytics.AnalyticsEngine
import com.example.analytics.ExerciseBaselineProgress
import com.example.analytics.ExerciseSessionMetrics
import com.example.analytics.PeriodMetricPoint
import com.example.analytics.ProgressIndicator
import com.example.analytics.TrainingConsistencySummary
import com.example.data.local.SetLogEntity
import com.example.ui.components.MusclePill
import com.example.ui.components.PilotCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ExerciseChartMode(val label: String) {
    WEIGHT("Weight"),
    REPS("Reps"),
    VOLUME("Volume"),
    WEIGHT_REPS("W + R")
}

@Composable
internal fun TrainingConsistencyCard(consistency: TrainingConsistencySummary) {
    PilotCard(accentStripColor = ElectricLime) {
        Text(
            text = "TRAINING CONSISTENCY",
            style = MaterialTheme.typography.labelSmall,
            color = ElectricLime
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalyticsMiniStat("SESSIONS", "${consistency.completedSessionsCount}", Modifier.weight(1f))
            AnalyticsMiniStat("ACTIVE WKS", "${consistency.activeWeeksCount}", Modifier.weight(1f))
            AnalyticsMiniStat(
                "AVG / WK",
                String.format(Locale.US, "%.1f", consistency.avgSessionsPerWeek),
                Modifier.weight(1f)
            )
            AnalyticsMiniStat("COMPLETION", "${consistency.completionRatePercent}%", Modifier.weight(1f))
        }
        consistency.daysSinceLastWorkout?.let { days ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (days) {
                    0 -> "Last completed workout: Today"
                    1 -> "Last completed workout: Yesterday"
                    else -> "Last completed workout: $days days ago"
                },
                style = MaterialTheme.typography.bodySmall,
                color = CoolLightGray
            )
        }
    }
}

@Composable
internal fun InteractivePeriodChartCard(
    title: String,
    points: List<PeriodMetricPoint>,
    unit: String,
    barColor: Color,
    testTag: String
) {
    var selectedIdx by remember(points) {
        mutableIntStateOf(
            points.indexOfLast { it.sessionsCount > 0 }.takeIf { it >= 0 } ?: (points.lastIndex.coerceAtLeast(0))
        )
    }
    val selectedPoint = points.getOrNull(selectedIdx)
    val maxVol = (points.maxOfOrNull { it.totalVolume } ?: 1.0).coerceAtLeast(1.0)

    PilotCard(
        accentStripColor = barColor,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = barColor)
            Text(text = "Tap bar to inspect", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (points.all { it.totalVolume <= 0.0 }) {
            Text(
                text = "No completed sessions in this window yet.",
                style = MaterialTheme.typography.bodySmall,
                color = CoolLightGray
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalInset)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slot = size.width.toFloat() / points.size
                                selectedIdx = (offset.x / slot).toInt().coerceIn(0, points.lastIndex)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val slotW = w / points.size.coerceAtLeast(1)
                val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 32.dp.toPx())
                drawLine(HairlineBorder, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())

                points.forEachIndexed { idx, pt ->
                    val bh = if (pt.totalVolume <= 0.0) 3.dp.toPx()
                    else ((pt.totalVolume / maxVol) * (h * 0.86f)).toFloat().coerceAtLeast(6.dp.toPx())
                    val left = idx * slotW + (slotW - barW) / 2f
                    val isSelected = idx == selectedIdx
                    drawRoundRect(
                        color = when {
                            isSelected -> barColor
                            pt.totalVolume > 0.0 -> barColor.copy(alpha = 0.42f)
                            else -> HairlineBorder
                        },
                        topLeft = Offset(left, h - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEachIndexed { idx, pt ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedIdx = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == selectedIdx) PureWhite else MutedSlate,
                            maxLines = 1
                        )
                    }
                }
            }

            if (selectedPoint != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateElevated)
                        .border(1.dp, barColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedPoint.label} • ${selectedPoint.sessionsCount} sessions",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = "${selectedPoint.totalSets} sets • ${selectedPoint.totalReps} reps • Peak ${formatWeight(selectedPoint.maxWeight, unit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolLightGray
                        )
                    }
                    Text(
                        text = AnalyticsEngine.formatVolume(selectedPoint.totalVolume, unit),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExerciseAnalyticsDetailCard(
    exerciseName: String,
    isArchived: Boolean,
    progress: ExerciseBaselineProgress?,
    defaultUnit: String,
    personalRecord: ExerciseSessionMetrics?
) {
    var chartMode by remember { mutableStateOf(ExerciseChartMode.WEIGHT_REPS) }
    val history = progress?.history.orEmpty()
    var selectedIdx by remember(history) { mutableIntStateOf(history.lastIndex.coerceAtLeast(0)) }
    val selectedSession = history.getOrNull(selectedIdx)

    PilotCard(accentStripColor = ElectricLime) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = exerciseName, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                if (isArchived) {
                    Text(
                        text = "Archived historical record (kept separate from replacements)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChampagneGold
                    )
                }
            }
            if (progress != null) {
                ProgressIndicatorBadge(progress.indicator)
            }
        }

        if (progress != null && progress.baseline != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = progress.explanationLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = when (progress.indicator) {
                    ProgressIndicator.UP -> ElectricLime
                    ProgressIndicator.DOWN -> AlertCrimson
                    ProgressIndicator.FLAT -> PureWhite
                    ProgressIndicator.NEW -> ChampagneGold
                }
            )
            Text(
                text = "${progress.volumeSummaryLabel}  •  Volume is tracked separately from strength.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val b = progress.baseline
                AnalyticsMiniStat(
                    label = "BASELINE",
                    value = "${formatWeight(b.maxWorkingWeight, b.unit)}×${b.repsAtMaxWeight}",
                    sub = formatShortDate(b.dateMillis),
                    modifier = Modifier.weight(1f)
                )
                personalRecord?.let { pr ->
                    AnalyticsMiniStat(
                        label = "BEST COMP.",
                        value = "${formatWeight(pr.maxWorkingWeight, pr.unit)}×${pr.repsAtMaxWeight}",
                        sub = formatShortDate(pr.dateMillis),
                        modifier = Modifier.weight(1f)
                    )
                }
                progress.latest?.let { lt ->
                    AnalyticsMiniStat(
                        label = "LATEST",
                        value = "${formatWeight(lt.maxWorkingWeight, lt.unit)}×${lt.repsAtMaxWeight}",
                        sub = formatShortDate(lt.dateMillis),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (history.isEmpty()) {
            Text(
                text = "No Previous Data — complete sets for this exercise to establish its permanent baseline.",
                style = MaterialTheme.typography.bodyMedium,
                color = CoolLightGray
            )
            return@PilotCard
        }

        // Metric Toggle Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExerciseChartMode.entries.forEach { mode ->
                val active = chartMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) ElectricLime else CharcoalInset)
                        .border(1.dp, if (active) ElectricLime else HairlineBorder, RoundedCornerShape(50))
                        .clickable { chartMode = mode }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("chart_mode_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) CharcoalBg else CoolLightGray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Interactive Canvas Line Chart with permanent baseline reference line
        InteractiveExerciseLineChart(
            history = history,
            mode = chartMode,
            selectedIdx = selectedIdx,
            onSelectIdx = { selectedIdx = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Selected Session Exact Set-Level Breakdown (raw sets, never averages!)
        if (selectedSession != null) {
            SessionSetBreakdownCard(
                metrics = selectedSession,
                isBaseline = selectedIdx == 0,
                defaultUnit = defaultUnit
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "SESSION HISTORY (PERMANENT BASELINE LOCKED)",
            style = MaterialTheme.typography.labelSmall,
            color = ChampagneGold
        )
        Spacer(modifier = Modifier.height(6.dp))
        history.indices.reversed().forEachIndexed { listIdx, rawIdx ->
            val m = history[rawIdx]
            val isSelected = rawIdx == selectedIdx
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) SlateElevated else Color.Transparent)
                    .clickable { selectedIdx = rawIdx }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatShortDate(m.dateMillis) + if (rawIdx == 0) "  •  Baseline" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (rawIdx == 0) ChampagneGold else PureWhite
                    )
                    Text(
                        text = "${m.completedSets} sets • ${m.totalReps} reps • Vol ${AnalyticsEngine.formatVolume(m.totalVolume, m.unit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoolLightGray
                    )
                }
                Text(
                    text = "${formatWeight(m.maxWorkingWeight, m.unit)}×${m.repsAtMaxWeight}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ElectricLime
                )
            }
            if (listIdx < history.lastIndex) {
                HorizontalDivider(color = HairlineBorder)
            }
        }
    }
}

@Composable
internal fun ProgressIndicatorBadge(indicator: ProgressIndicator) {
    val (bg, border, fg, icon, text) = when (indicator) {
        ProgressIndicator.UP -> IndStyle(ElectricLimeDim, ElectricLime.copy(alpha = 0.5f), ElectricLime, Icons.AutoMirrored.Rounded.TrendingUp, "UP")
        ProgressIndicator.DOWN -> IndStyle(AlertCrimsonDim, AlertCrimson.copy(alpha = 0.5f), AlertCrimson, Icons.AutoMirrored.Rounded.TrendingDown, "DOWN")
        ProgressIndicator.FLAT -> IndStyle(CharcoalInset, HairlineBorder, CoolLightGray, Icons.AutoMirrored.Rounded.TrendingFlat, "FLAT")
        ProgressIndicator.NEW -> IndStyle(ChampagneGoldDim, ChampagneGold.copy(alpha = 0.5f), ChampagneGold, Icons.Rounded.FiberNew, "NEW")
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
        Icon(imageVector = icon, contentDescription = text, tint = fg, modifier = Modifier.size(14.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
    }
}

private data class IndStyle(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val text: String
)

@Composable
private fun InteractiveExerciseLineChart(
    history: List<ExerciseSessionMetrics>,
    mode: ExerciseChartMode,
    selectedIdx: Int,
    onSelectIdx: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryValues = when (mode) {
        ExerciseChartMode.WEIGHT, ExerciseChartMode.WEIGHT_REPS -> history.map { it.maxWorkingWeight }
        ExerciseChartMode.REPS -> history.map { it.totalReps.toDouble() }
        ExerciseChartMode.VOLUME -> history.map { it.totalVolume }
    }
    val secondaryValues = if (mode == ExerciseChartMode.WEIGHT_REPS) {
        history.map { it.repsAtMaxWeight.toDouble() }
    } else null

    val maxP = (primaryValues.maxOrNull() ?: 10.0).coerceAtLeast(1.0)
    val minP = (primaryValues.minOrNull() ?: 0.0).coerceAtMost(maxP)
    val spanP = (maxP - minP).takeIf { it > 0.01 } ?: 10.0

    val maxS = secondaryValues?.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val minS = secondaryValues?.minOrNull()?.coerceAtMost(maxS) ?: 0.0
    val spanS = (maxS - minS).takeIf { it > 0.01 } ?: 5.0

    val primaryColor = if (mode == ExerciseChartMode.VOLUME) ChampagneGold else ElectricLime

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (mode) {
                ExerciseChartMode.WEIGHT -> LegendDot("Max Working Weight", ElectricLime)
                ExerciseChartMode.REPS -> LegendDot("Total Reps", ElectricLime)
                ExerciseChartMode.VOLUME -> LegendDot("Session Volume", ChampagneGold)
                ExerciseChartMode.WEIGHT_REPS -> {
                    LegendDot("Max Weight", ElectricLime)
                    LegendDot("Reps @ Max", ChampagneGold)
                }
            }
            LegendDot("Baseline", MutedSlate)
        }
        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(CharcoalInset)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .pointerInput(history) {
                    detectTapGestures { offset ->
                        if (history.size <= 1) {
                            onSelectIdx(0)
                        } else if (size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val nearest = (frac * (history.size - 1)).toInt().coerceIn(0, history.lastIndex)
                            val distFloor = kotlin.math.abs(frac * (history.size - 1) - nearest)
                            val idx = if (distFloor > 0.5f && nearest + 1 <= history.lastIndex) nearest + 1 else nearest
                            onSelectIdx(idx)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(HairlineBorder, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            // Permanent Baseline dashed horizontal reference line (index 0)
            val baselineNorm = ((primaryValues.first() - minP) / spanP).toFloat().coerceIn(0f, 1f)
            val baselineY = h - (baselineNorm * (h * 0.76f) + h * 0.12f)
            drawLine(
                color = ChampagneGold.copy(alpha = 0.55f),
                start = Offset(0f, baselineY),
                end = Offset(w, baselineY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )

            if (history.size == 1) {
                val center = Offset(w / 2f, baselineY)
                drawCircle(primaryColor.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = center)
                drawCircle(primaryColor, radius = 5.5.dp.toPx(), center = center)
            } else {
                val coords = primaryValues.mapIndexed { idx, v ->
                    val x = (idx.toFloat() / (primaryValues.size - 1).toFloat()) * w
                    val normY = ((v - minP) / spanP).toFloat().coerceIn(0f, 1f)
                    Offset(x, h - (normY * (h * 0.76f) + h * 0.12f))
                }

                if (secondaryValues != null) {
                    val sCoords = secondaryValues.mapIndexed { idx, v ->
                        val x = (idx.toFloat() / (secondaryValues.size - 1).toFloat()) * w
                        val normY = ((v - minS) / spanS).toFloat().coerceIn(0f, 1f)
                        Offset(x, h - (normY * (h * 0.65f) + h * 0.12f))
                    }
                    val sPath = smoothCurve(sCoords)
                    drawPath(sPath, ChampagneGold.copy(alpha = 0.22f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(sPath, ChampagneGold, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                val pPath = smoothCurve(coords)
                val fill = Path().apply {
                    addPath(pPath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }
                drawPath(
                    fill,
                    Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.18f), Color.Transparent), 0f, h)
                )
                drawPath(pPath, primaryColor.copy(alpha = 0.25f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(pPath, primaryColor, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                coords.forEachIndexed { idx, pt ->
                    val isSel = idx == selectedIdx
                    if (isSel) {
                        drawCircle(primaryColor.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = pt)
                    }
                    drawCircle(CharcoalInset, radius = if (isSel) 6.dp.toPx() else 4.5.dp.toPx(), center = pt)
                    drawCircle(if (idx == 0) ChampagneGold else primaryColor, radius = if (isSel) 4.dp.toPx() else 3.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
private fun SessionSetBreakdownCard(
    metrics: ExerciseSessionMetrics,
    isBaseline: Boolean,
    defaultUnit: String
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CharcoalInset)
            .border(1.dp, if (isBaseline) ChampagneGold.copy(alpha = 0.45f) else HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = (if (isBaseline) "PERMANENT BASELINE • " else "SELECTED SESSION • ") + formatShortDate(metrics.dateMillis),
                style = MaterialTheme.typography.labelSmall,
                color = if (isBaseline) ChampagneGold else ElectricLime
            )
            Text(
                text = "Total ${AnalyticsEngine.formatVolume(metrics.totalVolume, metrics.unit.ifBlank { defaultUnit })}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
        }
        metrics.sets.forEach { set ->
            val volStr = if (set.completed) AnalyticsEngine.formatVolume(set.volume, set.unit) else if (set.isSkipped) "Skipped" else "Pending"
            val restStr = set.restDurationSeconds?.let { "${it}s rest" } ?: "—"
            val typeTag = when (set.setType) {
                SetLogEntity.TYPE_WARMUP -> "Warm"
                SetLogEntity.TYPE_DROP -> "Drop"
                SetLogEntity.TYPE_FAILURE -> "Fail"
                else -> "Work"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val phasePrefix = set.effectiveSetLabel.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                Text(
                    text = "S${set.setNumber} [$phasePrefix$typeTag]  ${formatWeight(set.weight, set.unit)} × ${set.reps}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (set.completed) PureWhite else MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$volStr • $restStr • ${timeFmt.format(Date(set.updatedAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (set.completed) CoolLightGray else AlertCrimson
                )
            }
        }
    }
}

@Composable
private fun AnalyticsMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CharcoalInset)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (sub != null) {
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = ChampagneGold, maxLines = 1)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = CoolLightGray)
    }
}

private fun smoothCurve(coords: List<Offset>): Path = Path().apply {
    if (coords.isEmpty()) return@apply
    moveTo(coords.first().x, coords.first().y)
    for (i in 0 until coords.lastIndex) {
        val p0 = coords[i]
        val p1 = coords[i + 1]
        val midX = (p0.x + p1.x) / 2f
        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
}
