package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.R
import com.example.analytics.AnalyticsEngine
import com.example.analytics.AnalyticsTrend
import com.example.analytics.MuscleAnalyticsGroup
import com.example.analytics.ProgressIndicator
import com.example.analytics.QuarterPeriod
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.ExerciseEntity
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutSessionEntity
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PdfExportResult(
    val success: Boolean,
    val fileName: String,
    val uri: Uri? = null,
    val pdfBytes: ByteArray? = null,
    val message: String
)

/**
 * Generates dashboard-style, 100% English PDF reports using native Android PdfDocument.
 * - Individual Workout Report
 * - Monthly Report
 * - Quarterly Report (Dec-Feb, Mar-May, Jun-Aug, Sep-Nov)
 * Saves directly to the Android Downloads folder via MediaStore.Downloads on API 29+
 * (zero broad storage permissions required). On API 24-28 returns raw bytes so the UI can
 * save through Android Storage Access Framework (CreateDocument).
 */
object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f

    // Stealth luxury editorial palette tuned for crisp PDF printing & screen viewing
    private val COLOR_BG = Color.rgb(15, 17, 21)
    private val COLOR_CARD = Color.rgb(26, 29, 36)
    private val COLOR_BORDER = Color.rgb(44, 49, 60)
    private val COLOR_LIME = Color.rgb(200, 245, 88)
    private val COLOR_GOLD = Color.rgb(212, 175, 55)
    private val COLOR_WHITE = Color.WHITE
    private val COLOR_GRAY = Color.rgb(156, 163, 175)
    private val COLOR_CRIMSON = Color.rgb(239, 68, 68)

    fun generateWorkoutReportBytes(
        context: Context,
        session: WorkoutSessionEntity,
        day: WorkoutDayEntity?,
        exercises: List<ExerciseEntity>,
        setLogs: List<SetLogEntity>,
        plankEntry: PlankEntryEntity?,
        betweenSetPlanks: List<BetweenSetPlankEntity>,
        defaultUnit: String,
        allSessions: List<WorkoutSessionEntity> = emptyList()
    ): ByteArray {
        val doc = PdfDocument()
        val dateStr = formatDate(session.completedAt ?: session.startedAt)
        val durationStr = formatDuration(session.startedAt, session.completedAt)
        val sessionLogs = setLogs.filter { it.sessionId == session.id }
        val completedLogs = sessionLogs.filter { it.completed }
        val totalVolume = AnalyticsEngine.calculateSetLogsVolume(completedLogs)
        val totalSets = completedLogs.size
        val totalReps = completedLogs.sumOf { it.reps }
        val equipCount = completedLogs.map { it.exerciseId }.distinct().size
        val unit = completedLogs.firstOrNull()?.unit ?: defaultUnit
        val exMap = exercises.associateBy { it.id }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        drawBackground(canvas)
        var y = drawHeader(
            context = context,
            canvas = canvas,
            title = "WORKOUT REPORT",
            subtitle = "${day?.subtitle ?: "Session"} - ${day?.title ?: "Training"}  |  $dateStr  |  $durationStr"
        )

        // KPI Row
        y = drawKpiRow(
            canvas = canvas,
            startY = y,
            items = listOf(
                Triple("VOLUME SCORE", AnalyticsEngine.formatVolume(totalVolume, unit), COLOR_LIME),
                Triple("EQUIPMENT", "$equipCount machines", COLOR_WHITE),
                Triple("TOTAL SETS", "$totalSets sets", COLOR_WHITE),
                Triple("TOTAL REPS", "$totalReps reps", COLOR_GOLD)
            )
        )

        y += 14f

        // Per-exercise volume bar chart
        val exVolumes = sessionLogs.groupBy { it.exerciseId }.entries
            .map { (exId, logs) ->
                val name = exMap[exId]?.name ?: exId
                name.take(12) to AnalyticsEngine.calculateSetLogsVolume(logs)
            }
            .filter { it.second > 0.0 }
        if (exVolumes.isNotEmpty()) {
            y = drawBarChartCard(canvas, y, "Exercise Volume Breakdown ($unit)", exVolumes, COLOR_LIME)
            y += 14f
        }

        // Exercise Breakdown Tables
        val sectionPaint = textPaint(11f, COLOR_GOLD, bold = true)
        canvas.drawText("EXERCISE & SET DETAILS", MARGIN, y, sectionPaint)
        y += 10f

        val grouped = sessionLogs.groupBy { it.exerciseId }
        for ((exId, logsRaw) in grouped) {
            val ex = exMap[exId]
            val logs = logsRaw.sortedBy { it.setNumber }
            val exVol = AnalyticsEngine.calculateSetLogsVolume(logs)
            val progress = if (allSessions.isNotEmpty()) {
                AnalyticsEngine.computeExerciseProgress(exId, allSessions, setLogs, defaultUnit)
            } else null
            val cardHeight = 46f + (logs.size * 16f)

            if (y + cardHeight > PAGE_HEIGHT - 56f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                drawBackground(canvas)
                y = MARGIN + 10f
            }

            drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + cardHeight)
            val titleP = textPaint(11f, COLOR_WHITE, bold = true)
            val indColor = when (progress?.indicator) {
                ProgressIndicator.UP -> COLOR_LIME
                ProgressIndicator.DOWN -> COLOR_CRIMSON
                ProgressIndicator.FLAT -> COLOR_WHITE
                else -> COLOR_GOLD
            }
            val indSuffix = progress?.let { " [${it.indicator.code}]" } ?: ""
            val volP = textPaint(9.5f, indColor, bold = true).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(ex?.name ?: exId, MARGIN + 12f, y + 18f, titleP)
            canvas.drawText("Vol: ${AnalyticsEngine.formatVolume(exVol, unit)}$indSuffix", PAGE_WIDTH - MARGIN - 12f, y + 18f, volP)

            if (progress != null) {
                canvas.drawText(
                    "${progress.explanationLabel}  |  ${progress.volumeSummaryLabel}",
                    MARGIN + 12f,
                    y + 30f,
                    textPaint(7.8f, COLOR_GRAY)
                )
            }

            var rowY = y + 42f
            val bodyP = textPaint(9f, COLOR_GRAY)
            val statusP = textPaint(8.5f, COLOR_LIME, bold = true).apply { textAlign = Paint.Align.RIGHT }
            logs.forEach { set ->
                val restTxt = set.restDurationSeconds?.let { " | Rest ${it}s" } ?: ""
                val phasePrefix = set.effectiveSetLabel.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                val line = "Set ${set.setNumber} [$phasePrefix${set.setTypeShortLabel}]: ${formatWeight(set.weight, set.unit)} x ${set.reps}$restTxt"
                canvas.drawText(line, MARGIN + 16f, rowY, bodyP)
                val statusLabel = when {
                    set.completed -> "DONE (${AnalyticsEngine.formatVolume(set.weight * set.reps, set.unit)})"
                    set.isSkipped -> "SKIPPED"
                    else -> "PENDING"
                }
                statusP.color = when {
                    set.completed -> COLOR_LIME
                    set.isSkipped -> COLOR_CRIMSON
                    else -> COLOR_GRAY
                }
                canvas.drawText(statusLabel, PAGE_WIDTH - MARGIN - 12f, rowY, statusP)
                rowY += 16f
            }
            y += cardHeight + 10f
        }

        // Finisher & Between-Set Planks Summary
        val plankCardHeight = 58f + (if (betweenSetPlanks.isNotEmpty()) 18f else 0f)
        if (y + plankCardHeight > PAGE_HEIGHT - 56f) {
            drawFooter(canvas, pageNum)
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            drawBackground(canvas)
            y = MARGIN + 10f
        }
        drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + plankCardHeight)
        canvas.drawText("PLANK & FINISHER STATUS", MARGIN + 12f, y + 18f, textPaint(10.5f, COLOR_GOLD, bold = true))
        val finisherLine = if (plankEntry != null) {
            val status = if (plankEntry.isSkipped) "Not Completed (Skipped)" else "Completed ${plankEntry.completedSeconds}s"
            "End-of-Workout Progressive Plank (Week ${plankEntry.weekNumber}, Target ${plankEntry.targetSeconds}s): $status"
        } else {
            "End-of-Workout Progressive Plank: Not Recorded"
        }
        canvas.drawText(finisherLine, MARGIN + 12f, y + 38f, textPaint(9.5f, COLOR_WHITE))
        if (betweenSetPlanks.isNotEmpty()) {
            val doneBsp = betweenSetPlanks.count { !it.isSkipped }
            val skipBsp = betweenSetPlanks.count { it.isSkipped }
            canvas.drawText(
                "Between-Set 40s Plank Timer: $doneBsp completed, $skipBsp skipped",
                MARGIN + 12f,
                y + 56f,
                textPaint(9.5f, COLOR_GRAY)
            )
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)
        return doc.toBytesAndClose()
    }

    fun generatePeriodReportBytes(
        context: Context,
        reportTitle: String,
        periodSubtitle: String,
        periodSessions: List<WorkoutSessionEntity>,
        allSessions: List<WorkoutSessionEntity>,
        setLogs: List<SetLogEntity>,
        exercises: List<ExerciseEntity>,
        quarter: QuarterPeriod,
        defaultUnit: String
    ): ByteArray {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        drawBackground(canvas)

        var y = drawHeader(
            context = context,
            canvas = canvas,
            title = reportTitle,
            subtitle = "$periodSubtitle  |  Generated ${formatDate(System.currentTimeMillis())}"
        )

        val logsBySession = setLogs.groupBy { it.sessionId }
        val periodSummaries = periodSessions.map {
            AnalyticsEngine.summarizeSession(it, logsBySession[it.id].orEmpty(), defaultUnit)
        }
        val allSummaries = allSessions.filter { it.completedAt != null }.map {
            AnalyticsEngine.summarizeSession(it, logsBySession[it.id].orEmpty(), defaultUnit)
        }
        val consistency = AnalyticsEngine.computeTrainingConsistency(periodSessions, setLogs)
        val prs = AnalyticsEngine.computePersonalRecords(exercises, allSessions, setLogs, defaultUnit)

        val totalVol = periodSummaries.sumOf { it.totalVolume }
        val totalSets = periodSummaries.sumOf { it.totalSets }
        val totalReps = periodSummaries.sumOf { it.totalReps }
        val unit = periodSummaries.firstOrNull()?.unit ?: defaultUnit
        val periodSessionIds = periodSessions.map { it.id }.toSet()
        val equipmentUsed = setLogs.filter { it.sessionId in periodSessionIds && it.completed }
            .map { it.exerciseId }.distinct().size

        y = drawKpiRow(
            canvas = canvas,
            startY = y,
            items = listOf(
                Triple("TOTAL VOLUME", AnalyticsEngine.formatVolume(totalVol, unit), COLOR_LIME),
                Triple("SESSIONS", "${periodSessions.size}", COLOR_WHITE),
                Triple("SETS / REPS", "$totalSets / $totalReps", COLOR_WHITE),
                Triple("EQUIPMENT", "$equipmentUsed", COLOR_GOLD)
            )
        )

        y += 10f
        // Training Consistency card
        drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + 40f)
        canvas.drawText("TRAINING CONSISTENCY", MARGIN + 12f, y + 15f, textPaint(8.5f, COLOR_LIME, bold = true))
        canvas.drawText(
            "Active Weeks: ${consistency.activeWeeksCount}   |   " +
                "Avg/Week: ${String.format(Locale.US, "%.1f", consistency.avgSessionsPerWeek)}   |   " +
                "Set Completion: ${consistency.completionRatePercent}%   |   " +
                "Volume tracked separately from strength.",
            MARGIN + 12f,
            y + 30f,
            textPaint(8.8f, COLOR_WHITE)
        )
        y += 52f

        // Separate independent muscle group sections (never compared against each other)
        canvas.drawText("INDEPENDENT MUSCLE GROUP PERFORMANCE", MARGIN, y, textPaint(11f, COLOR_GOLD, bold = true))
        y += 10f

        MuscleAnalyticsGroup.entries.forEach { grp ->
            val analytics = AnalyticsEngine.computeMuscleGroupAnalytics(
                group = grp,
                currentQuarter = quarter,
                allSummaries = allSummaries,
                defaultUnit = defaultUnit
            )
            drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f)
            canvas.drawText(grp.displayName.uppercase(), MARGIN + 12f, y + 18f, textPaint(11f, COLOR_WHITE, bold = true))
            val trendColor = when (analytics.trend) {
                AnalyticsTrend.UP -> COLOR_LIME
                AnalyticsTrend.DOWN -> COLOR_CRIMSON
                AnalyticsTrend.STABLE -> COLOR_WHITE
                AnalyticsTrend.NO_PREVIOUS_DATA -> COLOR_GRAY
            }
            val rightPaint = textPaint(10f, trendColor, bold = true).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(analytics.comparisonLabel, PAGE_WIDTH - MARGIN - 12f, y + 18f, rightPaint)

            val metricsLine = "Volume: ${AnalyticsEngine.formatVolume(analytics.totalVolumeScore, analytics.unit)}   |   " +
                "Sessions: ${analytics.sessionsInQuarter}   |   " +
                "Sets: ${analytics.totalSets}   |   Reps: ${analytics.totalReps}"
            canvas.drawText(metricsLine, MARGIN + 12f, y + 38f, textPaint(9.5f, COLOR_GRAY))

            val prText = analytics.personalRecordVolume?.let {
                "PR Volume: ${AnalyticsEngine.formatVolume(it, analytics.unit)}"
            } ?: "PR Volume: No Previous Data"
            canvas.drawText(
                "$prText   |   Benchmark: ${analytics.benchmarkSourceLabel}",
                MARGIN + 12f,
                y + 54f,
                textPaint(9f, COLOR_GOLD)
            )
            y += 74f
        }

        // Chart of Volume History
        if (periodSummaries.isNotEmpty()) {
            val chartPairs = periodSummaries.takeLast(12).map { s ->
                val lbl = SimpleDateFormat("MMM d", Locale.US).format(Date(s.dateMillis))
                lbl to s.totalVolume
            }
            if (y + 144f > PAGE_HEIGHT - 44f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                drawBackground(canvas)
                y = MARGIN + 12f
            }
            y = drawBarChartCard(canvas, y, "Session Volume Trend ($unit)", chartPairs, COLOR_LIME)
            y += 12f
        } else {
            drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + 48f)
            canvas.drawText(
                "No completed workouts recorded for this period. Status: No Previous Data.",
                MARGIN + 14f,
                y + 28f,
                textPaint(10f, COLOR_GRAY)
            )
            y += 60f
        }

        // Page 2: Exercise Progression (Permanent Baseline) + Personal Records
        val periodExIds = setLogs.filter { it.sessionId in periodSessionIds && it.completed }.map { it.exerciseId }.distinct()
        if (periodExIds.isNotEmpty() || prs.isNotEmpty()) {
            drawFooter(canvas, pageNum)
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            canvas = page.canvas
            drawBackground(canvas)
            y = drawHeader(
                context = context,
                canvas = canvas,
                title = "PROGRESSION & RECORDS",
                subtitle = "Permanent First-Session Baseline  |  Strength vs Volume Separated"
            )

            val exMap = exercises.associateBy { it.id }
            if (periodExIds.isNotEmpty()) {
                canvas.drawText("EXERCISE PROGRESSION (VS PERMANENT BASELINE)", MARGIN, y, textPaint(10.5f, COLOR_GOLD, bold = true))
                y += 10f
                periodExIds.forEach { exId ->
                    val prog = AnalyticsEngine.computeExerciseProgress(exId, allSessions, setLogs, defaultUnit)
                    val rowH = 38f
                    if (y + rowH > PAGE_HEIGHT - 48f) {
                        drawFooter(canvas, pageNum)
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                        canvas = page.canvas
                        drawBackground(canvas)
                        y = MARGIN + 12f
                    }
                    drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH)
                    val indCol = when (prog.indicator) {
                        ProgressIndicator.UP -> COLOR_LIME
                        ProgressIndicator.DOWN -> COLOR_CRIMSON
                        ProgressIndicator.FLAT -> COLOR_WHITE
                        ProgressIndicator.NEW -> COLOR_GOLD
                    }
                    canvas.drawText(exMap[exId]?.name ?: exId, MARGIN + 12f, y + 15f, textPaint(9.5f, COLOR_WHITE, bold = true))
                    val rp = textPaint(9f, indCol, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(prog.indicator.code, PAGE_WIDTH - MARGIN - 12f, y + 15f, rp)
                    val baseTxt = prog.baseline?.let { "${formatWeight(it.maxWorkingWeight, it.unit)}x${it.repsAtMaxWeight}" } ?: "-"
                    val latestTxt = prog.latest?.let { "${formatWeight(it.maxWorkingWeight, it.unit)}x${it.repsAtMaxWeight}" } ?: "-"
                    canvas.drawText(
                        "Base: $baseTxt  ->  Latest: $latestTxt  |  ${prog.explanationLabel}  |  ${prog.volumeSummaryLabel}",
                        MARGIN + 12f,
                        y + 30f,
                        textPaint(7.8f, COLOR_GRAY)
                    )
                    y += rowH + 6f
                }
                y += 10f
            }

            if (prs.isNotEmpty()) {
                if (y + 36f > PAGE_HEIGHT - 48f) {
                    drawFooter(canvas, pageNum)
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    drawBackground(canvas)
                    y = MARGIN + 12f
                }
                canvas.drawText("PERSONAL RECORDS (ALL-TIME BEST COMPARABLE)", MARGIN, y, textPaint(10.5f, COLOR_GOLD, bold = true))
                y += 10f
                prs.take(12).forEach { pr ->
                    val rowH = 26f
                    if (y + rowH > PAGE_HEIGHT - 48f) {
                        drawFooter(canvas, pageNum)
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                        canvas = page.canvas
                        drawBackground(canvas)
                        y = MARGIN + 12f
                    }
                    drawCard(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH)
                    canvas.drawText(pr.exerciseName, MARGIN + 12f, y + 16f, textPaint(9f, COLOR_WHITE))
                    val rp = textPaint(9f, COLOR_LIME, bold = true).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText(
                        "${formatWeight(pr.maxWeight, pr.unit)} x ${pr.repsAtMax} (${formatDate(pr.dateMillis)})",
                        PAGE_WIDTH - MARGIN - 12f,
                        y + 16f,
                        rp
                    )
                    y += rowH + 5f
                }
            }
        }

        val activeExCount = exercises.count { !it.isArchived && it.dayId != "finisher" }
        canvas.drawText(
            "Active Program Exercises Tracked: $activeExCount  |  Quarters: Dec-Feb, Mar-May, Jun-Aug, Sep-Nov",
            MARGIN,
            PAGE_HEIGHT - 36f,
            textPaint(8f, COLOR_GRAY)
        )

        drawFooter(canvas, pageNum)
        doc.finishPage(page)
        return doc.toBytesAndClose()
    }

    /**
     * Saves PDF bytes directly to the Android Downloads folder via MediaStore.Downloads (API 29+).
     * On API 24-28 returns pdfBytes so the UI can invoke SAF CreateDocument without requesting broad storage permissions.
     */
    fun savePdfToDownloads(
        context: Context,
        fileName: String,
        pdfBytes: ByteArray
    ): PdfExportResult {
        val safeName = if (fileName.endsWith(".pdf")) fileName else "$fileName.pdf"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create file in Downloads")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                } ?: error("Could not open output stream")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                PdfExportResult(
                    success = true,
                    fileName = safeName,
                    uri = uri,
                    pdfBytes = pdfBytes,
                    message = "Saved to Downloads/$safeName"
                )
            }.getOrElse { err ->
                PdfExportResult(
                    success = false,
                    fileName = safeName,
                    pdfBytes = pdfBytes,
                    message = "Could not save PDF: ${err.message}"
                )
            }
        }
        return PdfExportResult(
            success = false,
            fileName = safeName,
            pdfBytes = pdfBytes,
            message = "Select destination to save $safeName"
        )
    }

    fun monthlyFileName(year: Int, monthZeroIndexed: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
        }
        val mStr = SimpleDateFormat("yyyy_MM", Locale.US).format(cal.time)
        return "Pilot_by_Mukka_Monthly_$mStr.pdf"
    }

    fun quarterlyFileName(quarter: QuarterPeriod): String =
        "Pilot_by_Mukka_Quarter_${quarter.shortLabel.replace("–", "_")}_${quarter.anchorYear}.pdf"

    fun workoutFileName(session: WorkoutSessionEntity): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
            .format(Date(session.completedAt ?: session.startedAt))
        return "Pilot_by_Mukka_Workout_${session.dayId}_$stamp.pdf"
    }

    private fun PdfDocument.toBytesAndClose(): ByteArray {
        val out = ByteArrayOutputStream()
        writeTo(out)
        close()
        return out.toByteArray()
    }

    private fun drawBackground(canvas: Canvas) {
        canvas.drawColor(COLOR_BG)
    }

    private fun drawHeader(
        context: Context,
        canvas: Canvas,
        title: String,
        subtitle: String
    ): Float {
        // Brand Logo from official uploaded asset
        runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.img_brand_logo)
            if (raw != null) {
                val logoSize = 48
                val scaled = Bitmap.createScaledBitmap(raw, logoSize, logoSize, true)
                canvas.drawBitmap(scaled, MARGIN, MARGIN, null)
            }
        }

        val leftX = MARGIN + 60f
        canvas.drawText("PILOT BY MUKKA", leftX, MARGIN + 15f, textPaint(9.5f, COLOR_GOLD, bold = true))
        canvas.drawText(title, leftX, MARGIN + 34f, textPaint(19f, COLOR_WHITE, bold = true))
        canvas.drawText(subtitle, leftX, MARGIN + 49f, textPaint(9.5f, COLOR_GRAY))

        val linePaint = Paint().apply {
            color = COLOR_LIME
            strokeWidth = 2f
        }
        canvas.drawLine(MARGIN, MARGIN + 60f, PAGE_WIDTH - MARGIN, MARGIN + 60f, linePaint)
        return MARGIN + 74f
    }

    private fun drawKpiRow(
        canvas: Canvas,
        startY: Float,
        items: List<Triple<String, String, Int>>
    ): Float {
        val gap = 8f
        val avail = PAGE_WIDTH - (MARGIN * 2)
        val boxW = (avail - gap * (items.size - 1)) / items.size
        val boxH = 52f
        items.forEachIndexed { idx, (label, value, valColor) ->
            val left = MARGIN + idx * (boxW + gap)
            drawCard(canvas, left, startY, left + boxW, startY + boxH)
            canvas.drawText(label, left + 10f, startY + 17f, textPaint(7.8f, COLOR_GRAY, bold = true))
            canvas.drawText(value, left + 10f, startY + 38f, textPaint(12f, valColor, bold = true))
        }
        return startY + boxH
    }

    private fun drawBarChartCard(
        canvas: Canvas,
        startY: Float,
        title: String,
        pairs: List<Pair<String, Double>>,
        barColor: Int
    ): Float {
        val h = 132f
        drawCard(canvas, MARGIN, startY, PAGE_WIDTH - MARGIN, startY + h)
        canvas.drawText(title, MARGIN + 12f, startY + 18f, textPaint(10f, COLOR_GOLD, bold = true))

        val chartLeft = MARGIN + 16f
        val chartRight = PAGE_WIDTH - MARGIN - 16f
        val chartTop = startY + 32f
        val chartBottom = startY + h - 24f
        val chartH = chartBottom - chartTop
        val chartW = chartRight - chartLeft

        val maxVal = (pairs.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
        val gridPaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 1f }
        canvas.drawLine(chartLeft, chartBottom, chartRight, chartBottom, gridPaint)

        val slotW = chartW / pairs.size.coerceAtLeast(1)
        val barW = (slotW * 0.56f).coerceIn(8f, 36f)
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }
        val lblPaint = textPaint(7.2f, COLOR_GRAY).apply { textAlign = Paint.Align.CENTER }

        pairs.forEachIndexed { idx, (label, value) ->
            val cx = chartLeft + idx * slotW + slotW / 2f
            val bh = ((value / maxVal) * chartH).toFloat().coerceAtLeast(3f)
            val rect = RectF(cx - barW / 2f, chartBottom - bh, cx + barW / 2f, chartBottom)
            canvas.drawRoundRect(rect, 4f, 4f, barPaint)
            canvas.drawText(label.take(8), cx, chartBottom + 12f, lblPaint)
        }
        return startY + h
    }

    private fun drawCard(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val rect = RectF(left, top, right, bottom)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 10f, 10f, fill)
        canvas.drawRoundRect(rect, 10f, 10f, border)
    }

    private fun drawFooter(canvas: Canvas, pageNum: Int) {
        val p = textPaint(8f, COLOR_GRAY)
        canvas.drawText(
            "Gym Pilot by MuKka  |  Offline Personal Training Report  |  English Edition",
            MARGIN,
            PAGE_HEIGHT - 18f,
            p
        )
        val rightP = textPaint(8f, COLOR_GRAY).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Page $pageNum", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 18f, rightP)
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
        }

    private fun formatDate(epoch: Long): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epoch))

    private fun formatDuration(start: Long, end: Long?): String {
        val totalSec = (((end ?: System.currentTimeMillis()) - start) / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return if (min > 0) "${min}m ${sec}s" else "${sec}s"
    }

    private fun formatWeight(weight: Double, unit: String): String =
        if (weight % 1.0 == 0.0) "${weight.toInt()} $unit" else String.format(Locale.US, "%.1f %s", weight, unit)
}
