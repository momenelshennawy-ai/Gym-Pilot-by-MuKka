package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.R
import com.example.analytics.AnalyticsEngine
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.CardioEntryEntity
import com.example.data.local.ExerciseEntity
import com.example.data.local.ExerciseGroupEntity
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutDayEntity
import com.example.data.local.WorkoutSessionEntity
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Result returned when generating and/or saving an AI Report single JPEG image.
 */
data class AiReportExportResult(
    val success: Boolean,
    val fileName: String,
    val uri: Uri? = null,
    val jpegBytes: ByteArray? = null,
    val needsSafFallback: Boolean = false,
    val savedLocationLabel: String = "",
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val message: String
)

data class AiReportSetItem(
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val unit: String,
    val volume: Double,
    val statusLabel: String,
    val isCompleted: Boolean,
    val isSkipped: Boolean,
    val note: String,
    val setLabel: String = ""
)

data class AiReportExerciseItem(
    val exerciseId: String,
    val name: String,
    val groupLabel: String?,
    val isArchived: Boolean,
    val isFinisher: Boolean,
    val completedSets: Int,
    val skippedSets: Int,
    val pendingSets: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolume: Double,
    val unit: String,
    val sessionMaxWeight: Double?,
    val historicalPrWeight: Double?,
    val previousBestWeight: Double?,
    val isNewPersonalRecord: Boolean,
    val sets: List<AiReportSetItem>
)

data class AiReportGroupItem(
    val title: String,
    val typeLabel: String,
    val exerciseNames: List<String>
)

data class AiReportCardioItem(
    val summary: String,
    val isSkipped: Boolean
)

data class AiReportBetweenRoundPlankItem(
    val label: String,
    val statusLabel: String,
    val isSkipped: Boolean
)

/**
 * Immutable snapshot of real recorded workout data to render into a single AI/OCR-ready JPEG image.
 * Missing data is represented explicitly (null or empty) and never invented.
 */
data class AiReportData(
    val sessionId: String,
    val fileName: String,
    val workoutDateIso: String,
    val workoutDateDisplay: String,
    val durationDisplay: String,
    val workoutTypeLabel: String,
    val completionStatusLabel: String,
    val unit: String,
    val totalExercises: Int,
    val completedSets: Int,
    val skippedSets: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolume: Double,
    val configuredRestSeconds: Int,
    val personalRecordsCount: Int,
    val groups: List<AiReportGroupItem>,
    val exercises: List<AiReportExerciseItem>,
    val betweenRoundPlanks: List<AiReportBetweenRoundPlankItem>,
    val cardioBreaks: List<AiReportCardioItem>,
    val finisherPlankLabel: String,
    val finisherPlankStatusLabel: String,
    val finisherPlankIsCompleted: Boolean,
    val finisherPlankIsSkipped: Boolean,
    val notes: String,
    val generatedAtDisplay: String
)

/**
 * Generates ONE SINGLE vertically extended, high-resolution, high-contrast JPEG image
 * containing the entire end-of-workout report, optimized for ChatGPT / AI-based OCR analysis.
 *
 * Uses native Android Bitmap + Canvas + Paint (zero external dependencies) and saves to
 * Pictures/GymPilot via MediaStore.Images.Media on API 29+ (no broad storage permissions).
 * On API 24-28 returns jpegBytes with [AiReportExportResult.needsSafFallback] = true so the
 * caller can save through Storage Access Framework (CreateDocument("image/jpeg")).
 */
object AiReportImageGenerator {

    const val IMAGE_WIDTH_PX = 1080
    private const val JPEG_QUALITY = 92
    private const val PADDING_X = 48f
    private const val CARD_PADDING_X = 28f
    private const val CARD_PADDING_Y = 24f
    private const val CONTENT_WIDTH = IMAGE_WIDTH_PX - (PADDING_X * 2f)
    private const val CARD_INNER_WIDTH = CONTENT_WIDTH - (CARD_PADDING_X * 2f)
    private const val CARD_RADIUS = 20f
    private const val SECTION_GAP = 28f
    private const val CARD_GAP = 18f

    // High-contrast Stealth Luxury palette tuned for crisp AI/OCR readability
    private val COLOR_BG = Color.rgb(15, 17, 21)          // #0F1115
    private val COLOR_CARD = Color.rgb(26, 29, 36)        // #1A1D24
    private val COLOR_INSET = Color.rgb(20, 23, 29)       // #14171D
    private val COLOR_BORDER = Color.rgb(48, 54, 66)      // crisp subtle border
    private val COLOR_LIME = Color.rgb(200, 245, 88)      // #C8F558
    private val COLOR_LIME_DIM = Color.rgb(38, 49, 25)
    private val COLOR_GOLD = Color.rgb(212, 175, 55)      // #D4AF37
    private val COLOR_GOLD_DIM = Color.rgb(52, 43, 20)
    private val COLOR_WHITE = Color.WHITE                 // #FFFFFF
    private val COLOR_LIGHT_GRAY = Color.rgb(203, 213, 225) // boosted for crisp OCR contrast
    private val COLOR_MUTED_GRAY = Color.rgb(156, 163, 175) // #9CA3AF
    private val COLOR_CRIMSON = Color.rgb(248, 113, 113)  // high-contrast red on dark bg
    private val COLOR_CRIMSON_DIM = Color.rgb(56, 26, 28)

    fun aiReportFileName(session: WorkoutSessionEntity): String {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .format(Date(session.completedAt ?: session.startedAt))
        return "GymPilot_AI_Report_$dateStamp.jpg"
    }

    /**
     * Collects all actual recorded workout data into an [AiReportData] snapshot.
     * Never fabricates missing exercises, PRs, notes, cardio, or plank entries.
     */
    fun buildReportData(
        session: WorkoutSessionEntity,
        day: WorkoutDayEntity?,
        dayGroups: List<ExerciseGroupEntity>,
        allExercises: List<ExerciseEntity>,
        allSessions: List<WorkoutSessionEntity>,
        allSetLogs: List<SetLogEntity>,
        cardioEntries: List<CardioEntryEntity>,
        plankEntry: PlankEntryEntity?,
        betweenSetPlanks: List<BetweenSetPlankEntity>,
        configuredRestSeconds: Int,
        defaultUnit: String,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): AiReportData {
        val exMap = allExercises.associateBy { it.id }
        val sessionLogs = allSetLogs.filter { it.sessionId == session.id }
        val completedLogs = sessionLogs.filter { it.completed }
        val unit = completedLogs.firstOrNull()?.unit
            ?: sessionLogs.firstOrNull()?.unit
            ?: defaultUnit

        val completedSessionIds = allSessions
            .filter { it.completedAt != null }
            .map { it.id }
            .toSet()
        val sessionTime = session.completedAt ?: session.startedAt
        val priorCompletedIds = allSessions
            .filter { it.id != session.id && it.completedAt != null && it.completedAt < sessionTime }
            .map { it.id }
            .toSet()

        // Order exercises strictly by workout groups first, then any archived/extra/finisher exercises
        val orderedGroupList = dayGroups.sortedBy { it.order }
        val groupLabelByExerciseId = mutableMapOf<String, String>()
        orderedGroupList.forEach { grp ->
            val typeLabel = if (grp.type == "superset") "Superset" else "Standalone"
            val label = if (grp.title.equals(typeLabel, ignoreCase = true)) grp.title else "${grp.title} ($typeLabel)"
            grp.exerciseIds().forEach { exId ->
                groupLabelByExerciseId[exId] = label
            }
        }

        val logsByExercise = sessionLogs.groupBy { it.exerciseId }
        val orderedIds = buildList {
            orderedGroupList.forEach { grp ->
                grp.exerciseIds().forEach { exId ->
                    if (exId in logsByExercise && exId !in this) add(exId)
                }
            }
            logsByExercise.keys.sortedBy { exId ->
                if (exId == GymPilotSeedData.ID_FINISHER_ABS) Int.MAX_VALUE
                else exMap[exId]?.order ?: (Int.MAX_VALUE - 1)
            }.forEach { exId ->
                if (exId !in this) add(exId)
            }
        }

        var prCount = 0
        val exerciseItems = orderedIds.map { exId ->
            val ex = exMap[exId]
            val logs = logsByExercise[exId].orEmpty().sortedBy { it.setNumber }
            val exCompleted = logs.filter { it.completed }
            val exSkippedCount = logs.count { it.isSkipped }
            val exPendingCount = logs.count { !it.completed && !it.isSkipped }
            val exUnit = exCompleted.firstOrNull()?.unit ?: logs.firstOrNull()?.unit ?: unit
            val exVolume = AnalyticsEngine.calculateSetLogsVolume(exCompleted)
            val sessionMax = exCompleted.maxOfOrNull { it.weight }?.takeIf { it > 0.0 }

            val allCompletedForEx = allSetLogs.filter {
                it.exerciseId == exId && it.completed && (it.sessionId in completedSessionIds || it.sessionId == session.id)
            }
            val priorCompletedForEx = allSetLogs.filter {
                it.exerciseId == exId && it.completed && it.sessionId in priorCompletedIds
            }
            val previousBest = priorCompletedForEx.maxOfOrNull { it.weight }?.takeIf { it > 0.0 }
            val historicalMax = allCompletedForEx.maxOfOrNull { it.weight }?.takeIf { it > 0.0 }
            val isNewPr = sessionMax != null && previousBest != null && sessionMax > previousBest + 0.01
            if (isNewPr) prCount++

            val setItems = logs.map { log ->
                val statusLabel = when {
                    log.completed -> "Completed"
                    log.isSkipped -> "Not Completed (Skipped)"
                    else -> "Pending"
                }
                AiReportSetItem(
                    setNumber = log.setNumber,
                    weight = log.weight,
                    reps = log.reps,
                    unit = log.unit,
                    volume = if (log.completed) log.weight * log.reps else 0.0,
                    statusLabel = statusLabel,
                    isCompleted = log.completed,
                    isSkipped = log.isSkipped,
                    note = log.note.trim(),
                    setLabel = log.effectiveSetLabel
                )
            }

            AiReportExerciseItem(
                exerciseId = exId,
                name = ex?.name ?: exId,
                groupLabel = groupLabelByExerciseId[exId],
                isArchived = ex?.isArchived == true,
                isFinisher = exId == GymPilotSeedData.ID_FINISHER_ABS,
                completedSets = exCompleted.size,
                skippedSets = exSkippedCount,
                pendingSets = exPendingCount,
                totalSets = logs.size,
                totalReps = exCompleted.sumOf { it.reps },
                totalVolume = exVolume,
                unit = exUnit,
                sessionMaxWeight = sessionMax,
                historicalPrWeight = historicalMax,
                previousBestWeight = previousBest,
                isNewPersonalRecord = isNewPr,
                sets = setItems
            )
        }

        val groupItems = orderedGroupList.mapNotNull { grp ->
            val names = grp.exerciseIds().map { exId -> exMap[exId]?.name ?: exId }
            if (names.isEmpty()) null
            else AiReportGroupItem(
                title = grp.title,
                typeLabel = if (grp.type == "superset") "SUPERSET" else "STANDALONE",
                exerciseNames = names
            )
        }

        val betweenPlankItems = betweenSetPlanks
            .filter { it.sessionId == session.id }
            .sortedBy { it.recordedAt }
            .map { entry ->
                val exName = exMap[entry.exerciseId]?.name ?: entry.exerciseId
                val statusLabel = if (entry.isSkipped) {
                    "Not Completed (Skipped)"
                } else {
                    "Completed (${entry.completedSeconds}s / ${entry.targetSeconds}s)"
                }
                AiReportBetweenRoundPlankItem(
                    label = "$exName — After Set/Round ${entry.afterSetNumber}",
                    statusLabel = statusLabel,
                    isSkipped = entry.isSkipped
                )
            }

        val cardioItems = cardioEntries
            .filter { it.sessionId == session.id }
            .sortedBy { it.recordedAt }
            .map { entry ->
                val isSkipped = entry.type.equals("skipped", ignoreCase = true)
                val summary = when (entry.type.lowercase(Locale.US)) {
                    "treadmill" -> {
                        val min = entry.durationSeconds / 60
                        val rem = entry.durationSeconds % 60
                        val dur = if (rem == 0) "${min}m" else "${min}m ${rem}s"
                        val spd = entry.speed?.let { " @ Speed ${formatCleanNumber(it)}" } ?: ""
                        "Treadmill — $dur$spd"
                    }
                    "jumping_jacks" -> {
                        val countPart = entry.count?.let { "$it reps" } ?: "${entry.durationSeconds}s"
                        "Jumping Jacks — $countPart"
                    }
                    "high_knees" -> {
                        val countPart = entry.count?.let { "$it reps" } ?: "${entry.durationSeconds}s"
                        "High Knees — $countPart"
                    }
                    "skipped" -> "Cardio Break — Skipped"
                    else -> entry.customText.ifBlank { "${entry.type} — ${entry.durationSeconds}s" }
                }
                AiReportCardioItem(summary = summary, isSkipped = isSkipped)
            }

        val (plankLabel, plankStatus, plankCompleted, plankSkipped) = if (plankEntry != null) {
            val lbl = "Week ${plankEntry.weekNumber}  •  Target ${plankEntry.targetSeconds}s"
            if (plankEntry.isSkipped) {
                Quad4(lbl, "Not Completed (Skipped)", false, true)
            } else {
                Quad4(lbl, "Completed (${plankEntry.completedSeconds}s)", true, false)
            }
        } else {
            Quad4("End-of-Workout Progressive Plank", "Not Recorded", false, false)
        }

        val workoutDateMillis = session.completedAt ?: session.startedAt
        val workoutDateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(workoutDateMillis))
        val workoutDateDisplay = SimpleDateFormat("EEE, MMM d, yyyy  •  HH:mm", Locale.US).format(Date(workoutDateMillis))
        val generatedAtDisplay = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(generatedAtMillis))
        val workoutTypeLabel = when {
            day != null -> "${day.subtitle} — ${day.title}"
            else -> session.dayId
        }
        val completionStatusLabel = if (session.completedAt != null) "Completed" else "In Progress"

        return AiReportData(
            sessionId = session.id,
            fileName = aiReportFileName(session),
            workoutDateIso = workoutDateIso,
            workoutDateDisplay = workoutDateDisplay,
            durationDisplay = formatDuration(session.startedAt, session.completedAt),
            workoutTypeLabel = workoutTypeLabel,
            completionStatusLabel = completionStatusLabel,
            unit = unit,
            totalExercises = exerciseItems.size,
            completedSets = completedLogs.size,
            skippedSets = sessionLogs.count { it.isSkipped },
            totalSets = sessionLogs.size,
            totalReps = completedLogs.sumOf { it.reps },
            totalVolume = AnalyticsEngine.calculateSetLogsVolume(completedLogs),
            configuredRestSeconds = configuredRestSeconds,
            personalRecordsCount = prCount,
            groups = groupItems,
            exercises = exerciseItems,
            betweenRoundPlanks = betweenPlankItems,
            cardioBreaks = cardioItems,
            finisherPlankLabel = plankLabel,
            finisherPlankStatusLabel = plankStatus,
            finisherPlankIsCompleted = plankCompleted,
            finisherPlankIsSkipped = plankSkipped,
            notes = session.notes.trim(),
            generatedAtDisplay = generatedAtDisplay
        )
    }

    /**
     * Pure layout measurement pass so the exact vertical height is computed before bitmap allocation.
     * Both measurement and drawing use the same [buildRenderLayout] output to eliminate clipping or overlap.
     */
    fun calculateTotalHeightPx(data: AiReportData): Int {
        val layout = buildRenderLayout(data)
        return layout.totalHeightPx
    }

    /**
     * Renders the entire workout report onto ONE SINGLE vertically extended Bitmap and compresses it to JPEG.
     * Throws [OutOfMemoryError] or [Exception] only on unexpected platform failures (caller handles safely).
     */
    fun generateAiReportJpegBytes(
        context: Context,
        data: AiReportData
    ): Triple<ByteArray, Int, Int> {
        val paints = ReportPaints()
        val layout = buildRenderLayout(data, paints)
        val totalHeight = layout.totalHeightPx.coerceAtLeast(400)

        var bitmap: Bitmap? = null
        try {
            bitmap = Bitmap.createBitmap(IMAGE_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawReport(context, canvas, data, layout, paints)

            val out = ByteArrayOutputStream()
            val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            check(compressed) { "JPEG compression returned false." }
            return Triple(out.toByteArray(), IMAGE_WIDTH_PX, totalHeight)
        } finally {
            bitmap?.recycle()
        }
    }

    /**
     * Saves JPEG bytes to Pictures/GymPilot via MediaStore.Images.Media on API 29+ (zero broad storage permissions).
     * On API 24-28 returns jpegBytes with [AiReportExportResult.needsSafFallback] = true so MainActivity can save via SAF.
     */
    fun saveJpegToGallery(
        context: Context,
        fileName: String,
        jpegBytes: ByteArray,
        imageWidth: Int,
        imageHeight: Int
    ): AiReportExportResult {
        val safeName = if (fileName.endsWith(".jpg", ignoreCase = true)) fileName else "$fileName.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GymPilot")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create JPEG entry in Gallery.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(jpegBytes)
                        out.flush()
                    } ?: error("Could not open image output stream.")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (writeErr: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw writeErr
                }
                AiReportExportResult(
                    success = true,
                    fileName = safeName,
                    uri = uri,
                    jpegBytes = null,
                    needsSafFallback = false,
                    savedLocationLabel = "Pictures/GymPilot/$safeName",
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    message = "AI Report saved to Pictures/GymPilot/$safeName"
                )
            }.getOrElse { err ->
                AiReportExportResult(
                    success = false,
                    fileName = safeName,
                    jpegBytes = null,
                    needsSafFallback = false,
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    message = "Failed to save AI Report: ${err.message ?: "Storage error"}"
                )
            }
        }
        return AiReportExportResult(
            success = false,
            fileName = safeName,
            jpegBytes = jpegBytes,
            needsSafFallback = true,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            message = "Choose a folder to save $safeName"
        )
    }

    /**
     * Pure Kotlin greedy word-wrapping utility used identically by layout measurement and Canvas drawing.
     * Supports explicit newlines and breaks overly long tokens so no text ever overflows card boundaries.
     */
    internal fun wrapText(
        text: String,
        maxWidth: Float,
        measureWidth: (String) -> Float
    ): List<String> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        val paragraphs = text.replace("\r\n", "\n").split("\n")
        for (paragraph in paragraphs) {
            if (paragraph.isBlank()) {
                result += ""
                continue
            }
            val words = paragraph.trim().split(Regex("\\s+"))
            var currentLine = StringBuilder()
            for (word in words) {
                val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (measureWidth(candidate) <= maxWidth) {
                    currentLine = StringBuilder(candidate)
                } else {
                    if (currentLine.isNotEmpty()) {
                        result += currentLine.toString()
                        currentLine = StringBuilder()
                    }
                    if (measureWidth(word) <= maxWidth) {
                        currentLine.append(word)
                    } else {
                        // Break very long unbroken token character by character
                        var chunk = StringBuilder()
                        for (ch in word) {
                            val next = "$chunk$ch"
                            if (chunk.isNotEmpty() && measureWidth(next) > maxWidth) {
                                result += chunk.toString()
                                chunk = StringBuilder().append(ch)
                            } else {
                                chunk.append(ch)
                            }
                        }
                        if (chunk.isNotEmpty()) {
                            currentLine = chunk
                        }
                    }
                }
            }
            if (currentLine.isNotEmpty()) {
                result += currentLine.toString()
            }
        }
        return result
    }

    // --- Two-pass layout plan ---

    private data class MeasuredExerciseBlock(
        val item: AiReportExerciseItem,
        val nameLines: List<String>,
        val setNoteLines: Map<Int, List<String>>,
        val heightPx: Float
    )

    private data class MeasuredGroupBlock(
        val item: AiReportGroupItem,
        val namesLines: List<String>,
        val heightPx: Float
    )

    private data class MeasuredLinePair(
        val labelLines: List<String>,
        val statusText: String,
        val isSkipped: Boolean,
        val heightPx: Float
    )

    private data class RenderLayout(
        val headerHeight: Float,
        val summaryCardHeight: Float,
        val workoutTypeLines: List<String>,
        val kpiSectionHeight: Float,
        val groupBlocks: List<MeasuredGroupBlock>,
        val groupCardHeight: Float,
        val exerciseBlocks: List<MeasuredExerciseBlock>,
        val plankItems: List<MeasuredLinePair>,
        val cardioLines: List<Pair<List<String>, Boolean>>,
        val restCardHeight: Float,
        val finisherCardHeight: Float,
        val notesLines: List<String>,
        val notesCardHeight: Float,
        val footerHeight: Float,
        val totalHeightPx: Int
    )

    private class ReportPaints {
        val brandKicker = makePaint(22f, COLOR_GOLD, bold = true, letterSpacing = 0.08f)
        val title = makePaint(42f, COLOR_WHITE, bold = true)
        val subtitle = makePaint(22f, COLOR_LIGHT_GRAY)
        val sectionTitle = makePaint(22f, COLOR_GOLD, bold = true, letterSpacing = 0.08f)
        val cardTitle = makePaint(29f, COLOR_WHITE, bold = true)
        val cardTitleSmall = makePaint(24f, COLOR_WHITE, bold = true)
        val body = makePaint(23f, COLOR_LIGHT_GRAY)
        val bodyWhite = makePaint(23f, COLOR_WHITE)
        val bodyBold = makePaint(23f, COLOR_WHITE, bold = true)
        val bodySmall = makePaint(20f, COLOR_MUTED_GRAY)
        val noteText = makePaint(21f, COLOR_LIGHT_GRAY)
        val kpiLabel = makePaint(20f, COLOR_MUTED_GRAY, bold = true, letterSpacing = 0.05f)
        val kpiValue = makePaint(34f, COLOR_WHITE, bold = true)
        val badgeText = makePaint(20f, COLOR_LIME, bold = true)
        val footer = makePaint(20f, COLOR_MUTED_GRAY)
        val tableHeader = makePaint(20f, COLOR_MUTED_GRAY, bold = true, letterSpacing = 0.04f)
        val setValue = makePaint(23f, COLOR_WHITE, bold = false)
        val setStatus = makePaint(21f, COLOR_LIME, bold = true)

        val bgFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BG }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD }
        val insetFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INSET }
        val borderStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 1.5f
        }
        val limeLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LIME
            strokeWidth = 4f
        }
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_LIME }
        val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_LIME_DIM }
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LIME
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        private fun makePaint(
            size: Float,
            color: Int,
            bold: Boolean = false,
            letterSpacing: Float = 0f
        ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
            this.letterSpacing = letterSpacing
        }
    }

    private fun buildRenderLayout(
        data: AiReportData,
        paints: ReportPaints? = null
    ): RenderLayout {
        // Fallback width estimator (~0.56 * fontSize per char) allows pure JVM calculation without Robolectric Paint quirks
        fun measureFor(sizePx: Float, paint: Paint?): (String) -> Float = { text ->
            val measured = paint?.measureText(text) ?: 0f
            if (measured > 0f) measured else text.length * sizePx * 0.56f
        }

        val headerHeight = 148f

        val workoutTypeLines = wrapText(
            data.workoutTypeLabel,
            CARD_INNER_WIDTH - 240f,
            measureFor(29f, paints?.cardTitle)
        )
        val summaryCardHeight = CARD_PADDING_Y * 2f +
            (workoutTypeLines.size.coerceAtLeast(1) * 38f) +
            14f + 34f + 34f + 6f

        // 2 rows x 3 cols KPI grid for generous OCR spacing
        val kpiCardH = 112f
        val kpiSectionHeight = (kpiCardH * 2f) + CARD_GAP

        // Superset & Group Structure (stacked pill above names for zero horizontal overlap)
        val groupBlocks = data.groups.map { grp ->
            val joined = grp.exerciseNames.joinToString("  +  ")
            val namesLines = wrapText(joined, CARD_INNER_WIDTH, measureFor(23f, paints?.body))
            val h = 42f + (namesLines.size.coerceAtLeast(1) * 32f) + 12f
            MeasuredGroupBlock(grp, namesLines, h)
        }
        val groupCardHeight = if (groupBlocks.isEmpty()) {
            0f
        } else {
            CARD_PADDING_Y * 2f + 36f + groupBlocks.sumOf { it.heightPx.toDouble() }.toFloat() +
                ((groupBlocks.size - 1).coerceAtLeast(0) * 14f)
        }

        // Exercise & Set Detail cards
        val exerciseBlocks = data.exercises.map { ex ->
            val nameLines = wrapText(ex.name, CARD_INNER_WIDTH - 260f, measureFor(29f, paints?.cardTitle))
            val setNoteLines = mutableMapOf<Int, List<String>>()
            var notesHeightSum = 0f
            ex.sets.forEach { s ->
                if (s.note.isNotBlank()) {
                    val wrapped = wrapText("Note: ${s.note}", CARD_INNER_WIDTH - 56f, measureFor(21f, paints?.noteText))
                    setNoteLines[s.setNumber] = wrapped
                    notesHeightSum += (wrapped.size * 28f) + 8f
                }
            }
            val metaLineCount = if (ex.groupLabel != null) 3 else 2
            val headerPart = CARD_PADDING_Y + (nameLines.size.coerceAtLeast(1) * 38f) +
                (metaLineCount * 30f) + 18f
            val tableHeaderH = 38f
            val rowsH = if (ex.sets.isEmpty()) 40f else (ex.sets.size * 44f) + notesHeightSum
            val totalH = headerPart + tableHeaderH + rowsH + CARD_PADDING_Y
            MeasuredExerciseBlock(ex, nameLines, setNoteLines, totalH)
        }

        // Between-Round Plank & Cardio Breaks card
        val plankItems = data.betweenRoundPlanks.map { item ->
            val wrapped = wrapText(item.label, CARD_INNER_WIDTH - 340f, measureFor(23f, paints?.bodyWhite))
            val h = (wrapped.size.coerceAtLeast(1) * 31f) + 14f
            MeasuredLinePair(wrapped, item.statusLabel, item.isSkipped, h)
        }
        val cardioLines = data.cardioBreaks.map { item ->
            wrapText("•  ${item.summary}", CARD_INNER_WIDTH, measureFor(23f, paints?.body)) to item.isSkipped
        }
        val plankBlockH = if (plankItems.isEmpty()) {
            34f
        } else {
            plankItems.sumOf { it.heightPx.toDouble() }.toFloat() + 6f
        }
        val cardioBlockH = if (cardioLines.isEmpty()) {
            34f
        } else {
            cardioLines.sumOf { (lines, _) -> (lines.size.coerceAtLeast(1) * 31f + 8f).toDouble() }.toFloat()
        }
        val restCardHeight = CARD_PADDING_Y * 2f +
            34f + // Rest setting line
            24f + // Divider + gap
            32f + plankBlockH + // Between-round plank header + items
            24f + // Divider + gap
            32f + cardioBlockH  // Cardio header + items

        // End-of-Workout Progressive Plank card
        val finisherCardHeight = CARD_PADDING_Y * 2f + 42f + 36f

        // Workout Notes card
        val notesText = if (data.notes.isNotBlank()) data.notes else "No workout notes recorded."
        val notesLines = wrapText(notesText, CARD_INNER_WIDTH, measureFor(23f, paints?.body))
        val notesCardHeight = CARD_PADDING_Y * 2f + 34f + (notesLines.size.coerceAtLeast(1) * 32f)

        val footerHeight = 96f

        var totalY = 42f // top margin
        totalY += headerHeight + SECTION_GAP
        totalY += 36f + summaryCardHeight + SECTION_GAP // Summary section
        totalY += 36f + kpiSectionHeight + SECTION_GAP  // Performance KPIs section
        if (groupBlocks.isNotEmpty()) {
            totalY += 36f + groupCardHeight + SECTION_GAP
        }
        totalY += 36f // "EXERCISE & SET DETAILS" heading
        if (exerciseBlocks.isEmpty()) {
            totalY += 100f + SECTION_GAP
        } else {
            totalY += exerciseBlocks.sumOf { it.heightPx.toDouble() }.toFloat()
            totalY += ((exerciseBlocks.size - 1).coerceAtLeast(0) * CARD_GAP) + SECTION_GAP
        }
        totalY += 36f + restCardHeight + SECTION_GAP
        totalY += 36f + finisherCardHeight + SECTION_GAP
        totalY += 36f + notesCardHeight + SECTION_GAP
        totalY += footerHeight

        return RenderLayout(
            headerHeight = headerHeight,
            summaryCardHeight = summaryCardHeight,
            workoutTypeLines = workoutTypeLines,
            kpiSectionHeight = kpiSectionHeight,
            groupBlocks = groupBlocks,
            groupCardHeight = groupCardHeight,
            exerciseBlocks = exerciseBlocks,
            plankItems = plankItems,
            cardioLines = cardioLines,
            restCardHeight = restCardHeight,
            finisherCardHeight = finisherCardHeight,
            notesLines = notesLines,
            notesCardHeight = notesCardHeight,
            footerHeight = footerHeight,
            totalHeightPx = kotlin.math.ceil(totalY).toInt()
        )
    }

    private fun drawReport(
        context: Context,
        canvas: Canvas,
        data: AiReportData,
        layout: RenderLayout,
        paints: ReportPaints
    ) {
        canvas.drawRect(0f, 0f, IMAGE_WIDTH_PX.toFloat(), layout.totalHeightPx.toFloat(), paints.bgFill)
        var y = 42f

        // 1. Header with Brand Logo
        var textStartX = PADDING_X
        runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.img_brand_logo)
            if (raw != null) {
                val logoSize = 96
                val scaled = Bitmap.createScaledBitmap(raw, logoSize, logoSize, true)
                val dest = RectF(PADDING_X, y + 6f, PADDING_X + logoSize, y + 6f + logoSize)
                canvas.drawRoundRect(dest, 18f, 18f, paints.cardFill)
                canvas.drawBitmap(scaled, PADDING_X, y + 6f, null)
                canvas.drawRoundRect(dest, 18f, 18f, paints.borderStroke)
                if (scaled !== raw) scaled.recycle()
                raw.recycle()
                textStartX = PADDING_X + logoSize + 24f
            }
        }

        canvas.drawText("GYM PILOT BY MUKKA", textStartX, y + 32f, paints.brandKicker)
        canvas.drawText("AI WORKOUT REPORT", textStartX, y + 78f, paints.title)
        canvas.drawText(
            "Single-Image High-Contrast Report  •  Optimized for AI & OCR",
            textStartX,
            y + 112f,
            paints.subtitle
        )
        canvas.drawLine(PADDING_X, y + 136f, IMAGE_WIDTH_PX - PADDING_X, y + 136f, paints.limeLine)
        y += layout.headerHeight + SECTION_GAP

        // 2. Workout Summary Card
        canvas.drawText("WORKOUT SUMMARY", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + layout.summaryCardHeight, COLOR_LIME, paints)

        var sy = y + CARD_PADDING_Y + 26f
        val isCompleted = data.completionStatusLabel == "Completed"
        drawPillRight(
            canvas = canvas,
            rightX = IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X,
            centerY = sy - 9f,
            text = data.completionStatusLabel.uppercase(Locale.US),
            bgColor = if (isCompleted) COLOR_LIME_DIM else COLOR_GOLD_DIM,
            textColor = if (isCompleted) COLOR_LIME else COLOR_GOLD,
            paints = paints
        )
        layout.workoutTypeLines.forEach { line ->
            canvas.drawText(line, PADDING_X + CARD_PADDING_X, sy, paints.cardTitle)
            sy += 38f
        }
        sy += 12f
        canvas.drawText("Date: ${data.workoutDateDisplay}", PADDING_X + CARD_PADDING_X, sy, paints.bodyWhite)
        sy += 34f
        canvas.drawText(
            "Duration: ${data.durationDisplay}    |    Report ID: ${data.workoutDateIso}",
            PADDING_X + CARD_PADDING_X,
            sy,
            paints.body
        )
        y += layout.summaryCardHeight + SECTION_GAP

        // 3. Training Performance KPI Grid (2 rows × 3 cols)
        canvas.drawText("TRAINING PERFORMANCE", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        val kpiGap = CARD_GAP
        val kpiW = (CONTENT_WIDTH - (kpiGap * 2f)) / 3f
        val kpiH = 112f
        val setsSummary = if (data.skippedSets > 0) {
            "${data.completedSets}/${data.totalSets} (${data.skippedSets} skip)"
        } else {
            "${data.completedSets}/${data.totalSets}"
        }
        val kpisRow1 = listOf(
            Triple("TOTAL VOLUME", AnalyticsEngine.formatVolume(data.totalVolume, data.unit), COLOR_LIME),
            Triple("EXERCISES", "${data.totalExercises}", COLOR_WHITE),
            Triple("COMPLETED SETS", setsSummary, COLOR_WHITE)
        )
        val kpisRow2 = listOf(
            Triple("TOTAL REPS", "${data.totalReps}", COLOR_GOLD),
            Triple("REST PERIOD", "${data.configuredRestSeconds}s", COLOR_WHITE),
            Triple("NEW PRs", if (data.personalRecordsCount > 0) "${data.personalRecordsCount}" else "None", COLOR_GOLD)
        )
        drawKpiRow(canvas, y, kpiW, kpiH, kpiGap, kpisRow1, paints)
        drawKpiRow(canvas, y + kpiH + kpiGap, kpiW, kpiH, kpiGap, kpisRow2, paints)
        y += layout.kpiSectionHeight + SECTION_GAP

        // 4. Superset & Group Structure
        if (layout.groupBlocks.isNotEmpty()) {
            canvas.drawText("SUPERSET & GROUP STRUCTURE", PADDING_X, y + 22f, paints.sectionTitle)
            y += 36f
            drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + layout.groupCardHeight, COLOR_GOLD, paints)
            var gy = y + CARD_PADDING_Y + 22f
            canvas.drawText("Configured workout groups for ${data.workoutTypeLabel}", PADDING_X + CARD_PADDING_X, gy, paints.bodySmall)
            gy += 24f
            layout.groupBlocks.forEachIndexed { idx, block ->
                val isSuperset = block.item.typeLabel == "SUPERSET"
                drawPillLeft(
                    canvas = canvas,
                    leftX = PADDING_X + CARD_PADDING_X,
                    topY = gy,
                    text = "${block.item.title} • ${block.item.typeLabel}",
                    bgColor = if (isSuperset) COLOR_GOLD_DIM else COLOR_INSET,
                    textColor = if (isSuperset) COLOR_GOLD else COLOR_LIGHT_GRAY,
                    paints = paints
                )
                var ly = gy + 62f
                block.namesLines.forEach { line ->
                    canvas.drawText(line, PADDING_X + CARD_PADDING_X, ly, paints.bodyWhite)
                    ly += 32f
                }
                gy += block.heightPx
                if (idx < layout.groupBlocks.lastIndex) {
                    canvas.drawLine(
                        PADDING_X + CARD_PADDING_X,
                        gy - 6f,
                        IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X,
                        gy - 6f,
                        paints.divider
                    )
                    gy += 14f
                }
            }
            y += layout.groupCardHeight + SECTION_GAP
        }

        // 5. Complete Exercise & Set Details
        canvas.drawText("EXERCISE & SET DETAILS", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        if (layout.exerciseBlocks.isEmpty()) {
            drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + 100f, null, paints)
            canvas.drawText(
                "No exercises or sets were recorded in this session.",
                PADDING_X + CARD_PADDING_X,
                y + 58f,
                paints.body
            )
            y += 100f + SECTION_GAP
        } else {
            layout.exerciseBlocks.forEachIndexed { idx, block ->
                val ex = block.item
                val accent = when {
                    ex.isNewPersonalRecord -> COLOR_GOLD
                    ex.completedSets == ex.totalSets && ex.totalSets > 0 -> COLOR_LIME
                    ex.skippedSets > 0 -> COLOR_CRIMSON
                    else -> null
                }
                drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + block.heightPx, accent, paints)
                var ey = y + CARD_PADDING_Y + 26f

                // Volume pill on the top-right
                drawPillRight(
                    canvas = canvas,
                    rightX = IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X,
                    centerY = ey - 8f,
                    text = "VOL ${AnalyticsEngine.formatVolume(ex.totalVolume, ex.unit)}",
                    bgColor = COLOR_LIME_DIM,
                    textColor = COLOR_LIME,
                    paints = paints
                )

                block.nameLines.forEach { line ->
                    canvas.drawText(line, PADDING_X + CARD_PADDING_X, ey, paints.cardTitle)
                    ey += 38f
                }

                // Meta badges / summary lines
                if (ex.groupLabel != null) {
                    val tags = buildList {
                        add(ex.groupLabel)
                        if (ex.isArchived) add("Archived History")
                        if (ex.isFinisher) add("Finisher")
                    }.joinToString("  •  ")
                    canvas.drawText(tags, PADDING_X + CARD_PADDING_X, ey, paints.bodySmall)
                    ey += 30f
                }
                val statsLine = "Sets: ${ex.completedSets}/${ex.totalSets} completed" +
                    (if (ex.skippedSets > 0) " (${ex.skippedSets} skipped)" else "") +
                    "  •  Reps: ${ex.totalReps}"
                paints.body.color = COLOR_LIGHT_GRAY
                canvas.drawText(statsLine, PADDING_X + CARD_PADDING_X, ey, paints.body)
                ey += 30f

                val prLine = when {
                    ex.isNewPersonalRecord && ex.sessionMaxWeight != null && ex.previousBestWeight != null ->
                        "Personal Record: NEW PR ${formatWeight(ex.sessionMaxWeight, ex.unit)} (prev best ${formatWeight(ex.previousBestWeight, ex.unit)})"
                    ex.historicalPrWeight != null ->
                        "Personal Record: ${formatWeight(ex.historicalPrWeight, ex.unit)}" +
                            (ex.sessionMaxWeight?.let { "  •  Session Max: ${formatWeight(it, ex.unit)}" } ?: "")
                    else -> "Personal Record: No Previous Data"
                }
                val prPaint = Paint(paints.bodySmall).apply {
                    color = if (ex.isNewPersonalRecord) COLOR_GOLD else COLOR_MUTED_GRAY
                    typeface = if (ex.isNewPersonalRecord) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
                }
                canvas.drawText(prLine, PADDING_X + CARD_PADDING_X, ey, prPaint)
                ey += 18f

                // Set table header
                val colSetX = PADDING_X + CARD_PADDING_X
                val colWeightX = colSetX + 120f
                val colRepsX = colSetX + 310f
                val colVolX = colSetX + 460f
                val colStatusRightX = IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X

                canvas.drawLine(colSetX, ey, colStatusRightX, ey, paints.divider)
                ey += 26f
                canvas.drawText("SET", colSetX, ey, paints.tableHeader)
                canvas.drawText("WEIGHT", colWeightX, ey, paints.tableHeader)
                canvas.drawText("REPS", colRepsX, ey, paints.tableHeader)
                canvas.drawText("VOLUME", colVolX, ey, paints.tableHeader)
                paints.tableHeader.textAlign = Paint.Align.RIGHT
                canvas.drawText("STATUS", colStatusRightX, ey, paints.tableHeader)
                paints.tableHeader.textAlign = Paint.Align.LEFT
                ey += 12f
                canvas.drawLine(colSetX, ey, colStatusRightX, ey, paints.divider)

                if (ex.sets.isEmpty()) {
                    ey += 30f
                    canvas.drawText("No sets recorded.", colSetX, ey, paints.bodySmall)
                } else {
                    ex.sets.forEachIndexed { sIdx, s ->
                        val rowMidY = ey + 29f
                        if (sIdx % 2 == 1) {
                            canvas.drawRect(
                                colSetX - 6f,
                                ey + 1f,
                                colStatusRightX + 6f,
                                ey + 43f,
                                paints.insetFill
                            )
                        }
                        val setTitle = if (s.setLabel.isNotBlank()) "#${s.setNumber} ${s.setLabel}" else "#${s.setNumber}"
                        canvas.drawText(setTitle, colSetX, rowMidY, paints.bodyBold)
                        canvas.drawText(formatWeight(s.weight, s.unit), colWeightX, rowMidY, paints.setValue)
                        canvas.drawText("${s.reps}", colRepsX, rowMidY, paints.setValue)
                        val volStr = if (s.isCompleted) AnalyticsEngine.formatVolume(s.volume, s.unit) else "—"
                        canvas.drawText(volStr, colVolX, rowMidY, paints.body)

                        paints.setStatus.color = when {
                            s.isCompleted -> COLOR_LIME
                            s.isSkipped -> COLOR_CRIMSON
                            else -> COLOR_MUTED_GRAY
                        }
                        paints.setStatus.textAlign = Paint.Align.RIGHT
                        val shortStatus = when {
                            s.isCompleted -> "Completed"
                            s.isSkipped -> "Skipped"
                            else -> "Pending"
                        }
                        canvas.drawText(shortStatus, colStatusRightX, rowMidY, paints.setStatus)
                        paints.setStatus.textAlign = Paint.Align.LEFT
                        ey += 44f

                        block.setNoteLines[s.setNumber]?.let { wrappedNote ->
                            ey += 4f
                            wrappedNote.forEach { nLine ->
                                canvas.drawText(nLine, colSetX + 24f, ey + 18f, paints.noteText)
                                ey += 28f
                            }
                            ey += 4f
                        }
                    }
                }
                y += block.heightPx
                if (idx < layout.exerciseBlocks.lastIndex) {
                    y += CARD_GAP
                } else {
                    y += SECTION_GAP
                }
            }
        }

        // 6. Rest, Between-Round Plank & Cardio Breaks
        canvas.drawText("REST, BETWEEN-ROUND PLANK & CARDIO", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + layout.restCardHeight, COLOR_GOLD, paints)
        var ry = y + CARD_PADDING_Y + 22f
        canvas.drawText(
            "Configured Rest Period Between Rounds: ${data.configuredRestSeconds} seconds",
            PADDING_X + CARD_PADDING_X,
            ry,
            paints.bodyBold
        )
        ry += 22f
        canvas.drawLine(PADDING_X + CARD_PADDING_X, ry, IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X, ry, paints.divider)
        ry += 26f
        canvas.drawText("BETWEEN-ROUND 40S PLANK", PADDING_X + CARD_PADDING_X, ry, paints.tableHeader)
        ry += 22f
        if (layout.plankItems.isEmpty()) {
            canvas.drawText("No between-round plank entries recorded.", PADDING_X + CARD_PADDING_X, ry + 10f, paints.bodySmall)
            ry += 34f
        } else {
            layout.plankItems.forEach { pItem ->
                var py = ry + 10f
                pItem.labelLines.forEach { line ->
                    canvas.drawText(line, PADDING_X + CARD_PADDING_X, py, paints.bodyWhite)
                    py += 31f
                }
                paints.setStatus.color = if (pItem.isSkipped) COLOR_CRIMSON else COLOR_LIME
                paints.setStatus.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    pItem.statusText,
                    IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X,
                    ry + 10f,
                    paints.setStatus
                )
                paints.setStatus.textAlign = Paint.Align.LEFT
                ry += pItem.heightPx
            }
            ry += 6f
        }

        canvas.drawLine(PADDING_X + CARD_PADDING_X, ry, IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X, ry, paints.divider)
        ry += 26f
        canvas.drawText("CARDIO BREAKS", PADDING_X + CARD_PADDING_X, ry, paints.tableHeader)
        ry += 22f
        if (layout.cardioLines.isEmpty()) {
            canvas.drawText("No cardio breaks recorded.", PADDING_X + CARD_PADDING_X, ry + 10f, paints.bodySmall)
        } else {
            layout.cardioLines.forEach { (lines, isSkipped) ->
                paints.body.color = if (isSkipped) COLOR_CRIMSON else COLOR_LIGHT_GRAY
                lines.forEach { line ->
                    canvas.drawText(line, PADDING_X + CARD_PADDING_X, ry + 10f, paints.body)
                    ry += 31f
                }
                ry += 8f
            }
            paints.body.color = COLOR_LIGHT_GRAY
        }
        y += layout.restCardHeight + SECTION_GAP

        // 7. End-of-Workout Progressive Plank Finisher
        canvas.drawText("END-OF-WORKOUT PROGRESSIVE PLANK", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        val finisherAccent = when {
            data.finisherPlankIsCompleted -> COLOR_LIME
            data.finisherPlankIsSkipped -> COLOR_CRIMSON
            else -> COLOR_GOLD
        }
        drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + layout.finisherCardHeight, finisherAccent, paints)
        val fy = y + CARD_PADDING_Y + 26f
        canvas.drawText("Progressive Finisher Plank", PADDING_X + CARD_PADDING_X, fy, paints.cardTitleSmall)
        canvas.drawText(data.finisherPlankLabel, PADDING_X + CARD_PADDING_X, fy + 38f, paints.body)
        drawPillRight(
            canvas = canvas,
            rightX = IMAGE_WIDTH_PX - PADDING_X - CARD_PADDING_X,
            centerY = fy + 8f,
            text = data.finisherPlankStatusLabel,
            bgColor = when {
                data.finisherPlankIsCompleted -> COLOR_LIME_DIM
                data.finisherPlankIsSkipped -> COLOR_CRIMSON_DIM
                else -> COLOR_INSET
            },
            textColor = when {
                data.finisherPlankIsCompleted -> COLOR_LIME
                data.finisherPlankIsSkipped -> COLOR_CRIMSON
                else -> COLOR_MUTED_GRAY
            },
            paints = paints
        )
        y += layout.finisherCardHeight + SECTION_GAP

        // 8. Workout Notes
        canvas.drawText("WORKOUT NOTES", PADDING_X, y + 22f, paints.sectionTitle)
        y += 36f
        drawCard(canvas, PADDING_X, y, IMAGE_WIDTH_PX - PADDING_X, y + layout.notesCardHeight, null, paints)
        var ny = y + CARD_PADDING_Y + 26f
        paints.body.color = if (data.notes.isNotBlank()) COLOR_WHITE else COLOR_MUTED_GRAY
        layout.notesLines.forEach { line ->
            canvas.drawText(line, PADDING_X + CARD_PADDING_X, ny, paints.body)
            ny += 32f
        }
        paints.body.color = COLOR_LIGHT_GRAY
        y += layout.notesCardHeight + SECTION_GAP

        // 9. Footer
        canvas.drawLine(PADDING_X, y + 8f, IMAGE_WIDTH_PX - PADDING_X, y + 8f, paints.divider)
        canvas.drawText(
            "Gym Pilot by MuKka  |  Single-Image AI & OCR Report",
            PADDING_X,
            y + 44f,
            paints.footer
        )
        paints.footer.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Generated ${data.generatedAtDisplay}",
            IMAGE_WIDTH_PX - PADDING_X,
            y + 44f,
            paints.footer
        )
        paints.footer.textAlign = Paint.Align.LEFT
    }

    private fun drawKpiRow(
        canvas: Canvas,
        topY: Float,
        cardW: Float,
        cardH: Float,
        gap: Float,
        items: List<Triple<String, String, Int>>,
        paints: ReportPaints
    ) {
        items.forEachIndexed { idx, (label, value, color) ->
            val left = PADDING_X + idx * (cardW + gap)
            drawCard(canvas, left, topY, left + cardW, topY + cardH, if (color == COLOR_LIME) COLOR_LIME else null, paints)
            canvas.drawText(label, left + 22f, topY + 38f, paints.kpiLabel)
            paints.kpiValue.color = color
            val fitTextSize = if (value.length > 13) 26f else if (value.length > 10) 29f else 34f
            paints.kpiValue.textSize = fitTextSize
            canvas.drawText(value, left + 22f, topY + 84f, paints.kpiValue)
        }
        paints.kpiValue.textSize = 34f
    }

    private fun drawCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accentStripColor: Int?,
        paints: ReportPaints
    ) {
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, CARD_RADIUS, CARD_RADIUS, paints.cardFill)
        if (accentStripColor != null) {
            paints.stripPaint.color = accentStripColor
            val strip = RectF(left, top + 16f, left + 6f, bottom - 16f)
            canvas.drawRoundRect(strip, 3f, 3f, paints.stripPaint)
        }
        canvas.drawRoundRect(rect, CARD_RADIUS, CARD_RADIUS, paints.borderStroke)
    }

    private fun drawPillRight(
        canvas: Canvas,
        rightX: Float,
        centerY: Float,
        text: String,
        bgColor: Int,
        textColor: Int,
        paints: ReportPaints
    ) {
        val textW = paints.badgeText.measureText(text).coerceAtLeast(text.length * 10f)
        val padH = 18f
        val pillH = 38f
        val left = rightX - textW - padH * 2f
        val top = centerY - pillH / 2f
        val rect = RectF(left, top, rightX, top + pillH)
        paints.pillFill.color = bgColor
        paints.pillStroke.color = textColor
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, paints.pillFill)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, paints.pillStroke)
        paints.badgeText.color = textColor
        canvas.drawText(text, left + padH, centerY + 7f, paints.badgeText)
    }

    private fun drawPillLeft(
        canvas: Canvas,
        leftX: Float,
        topY: Float,
        text: String,
        bgColor: Int,
        textColor: Int,
        paints: ReportPaints
    ) {
        val textW = paints.badgeText.measureText(text).coerceAtLeast(text.length * 10f)
        val padH = 14f
        val pillH = 34f
        val rect = RectF(leftX, topY, leftX + textW + padH * 2f, topY + pillH)
        paints.pillFill.color = bgColor
        paints.pillStroke.color = textColor
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, paints.pillFill)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, paints.pillStroke)
        paints.badgeText.color = textColor
        canvas.drawText(text, leftX + padH, topY + 24f, paints.badgeText)
    }

    private fun formatDuration(start: Long, end: Long?): String {
        if (end == null) return "In Progress"
        val totalSec = ((end - start) / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600L
        val min = (totalSec % 3600L) / 60L
        val sec = totalSec % 60L
        return when {
            hrs > 0 -> "${hrs}h ${min}m"
            min > 0 -> "${min}m ${sec}s"
            else -> "${sec}s"
        }
    }

    private fun formatWeight(weight: Double, unit: String): String =
        "${formatCleanNumber(weight)} $unit"

    private fun formatCleanNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(Locale.US, "%.1f", value)

    private data class Quad4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
