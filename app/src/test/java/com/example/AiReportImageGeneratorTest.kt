package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.CardioEntryEntity
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.export.AiReportImageGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiReportImageGeneratorTest {

    private fun epochFor(year: Int, monthZeroIndexed: Int, day: Int, hour: Int = 10, min: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, monthZeroIndexed, day, hour, min, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `aiReportFileName returns exact GymPilot_AI_Report_YYYY-MM-DD jpg format`() {
        val session = WorkoutSessionEntity(
            id = "s_date",
            dayId = "day1",
            startedAt = epochFor(2026, Calendar.MARCH, 7, 18, 0),
            completedAt = epochFor(2026, Calendar.MARCH, 7, 19, 12)
        )
        assertEquals("GymPilot_AI_Report_2026-03-07.jpg", AiReportImageGenerator.aiReportFileName(session))

        // In-progress session falls back to startedAt
        val activeSession = WorkoutSessionEntity(
            id = "s_active",
            dayId = "day2",
            startedAt = epochFor(2026, Calendar.DECEMBER, 25, 9, 30),
            completedAt = null
        )
        assertEquals("GymPilot_AI_Report_2026-12-25.jpg", AiReportImageGenerator.aiReportFileName(activeSession))
    }

    @Test
    fun `buildReportData collects real workout metrics, skips, supersets, planks, cardio, notes, and historical PRs without inventing data`() {
        val prevDate = epochFor(2026, Calendar.MARCH, 1, 10, 0)
        val currStart = epochFor(2026, Calendar.MARCH, 8, 10, 0)
        val currEnd = currStart + (55L * 60_000L) // 55m

        val prevSession = WorkoutSessionEntity("s_prev", "day3", prevDate, prevDate + 3600_000L)
        val currSession = WorkoutSessionEntity(
            id = "s_curr",
            dayId = "day3",
            startedAt = currStart,
            completedAt = currEnd,
            groupsCompletedCsv = "day3_g1,day3_g2,day3_g3",
            notes = "Felt strong on leg press; kept strict tempo on calf raise."
        )

        val day3 = GymPilotSeedData.days.first { it.id == "day3" }
        val day3Groups = GymPilotSeedData.defaultGroupsForDay("day3")

        val allSetLogs = listOf(
            // Prior session max on day3_01 = 60 kg
            SetLogEntity("p1", "s_prev", "day3_01", 1, 10, 60.0, "kg", completed = true),
            // Current session: day3_01 hits 70 kg (NEW PR!), 1 set skipped (must not count toward volume)
            SetLogEntity("c1", "s_curr", "day3_01", 1, 10, 65.0, "kg", completed = true),
            SetLogEntity("c2", "s_curr", "day3_01", 2, 10, 70.0, "kg", completed = true, note = "Paused reps"),
            SetLogEntity("c3", "s_curr", "day3_01", 3, 10, 70.0, "kg", completed = false, status = SetLogEntity.STATUS_SKIPPED),
            // First-ever exercise with no prior data (must NOT claim NEW PR)
            SetLogEntity("c4", "s_curr", GymPilotSeedData.ID_DAY3_GLUTE_DRIVE, 1, 12, 40.0, "kg", completed = true),
            // Finisher abs
            SetLogEntity("c5", "s_curr", GymPilotSeedData.ID_FINISHER_ABS, 1, 15, 0.0, "kg", completed = true)
        )

        val cardio = listOf(
            CardioEntryEntity("card1", "s_curr", "day3_g3", "treadmill", durationSeconds = 180, speed = 7.5),
            CardioEntryEntity("card2", "s_curr", "day3_g2", "skipped", durationSeconds = 0)
        )
        val betweenPlanks = listOf(
            BetweenSetPlankEntity("bp1", "s_curr", GymPilotSeedData.ID_DAY3_GLUTE_DRIVE, 1, 40, 40, BetweenSetPlankEntity.STATUS_COMPLETED),
            BetweenSetPlankEntity("bp2", "s_curr", GymPilotSeedData.ID_DAY3_GLUTE_DRIVE, 2, 40, 0, BetweenSetPlankEntity.STATUS_SKIPPED)
        )
        val finisherPlank = PlankEntryEntity("pl1", "s_curr", weekNumber = 2, targetSeconds = 40, completedSeconds = 40, status = PlankEntryEntity.STATUS_COMPLETED)

        val data = AiReportImageGenerator.buildReportData(
            session = currSession,
            day = day3,
            dayGroups = day3Groups,
            allExercises = GymPilotSeedData.exercises,
            allSessions = listOf(prevSession, currSession),
            allSetLogs = allSetLogs,
            cardioEntries = cardio,
            plankEntry = finisherPlank,
            betweenSetPlanks = betweenPlanks,
            configuredRestSeconds = 120,
            defaultUnit = "kg"
        )

        assertEquals("GymPilot_AI_Report_2026-03-08.jpg", data.fileName)
        assertEquals("2026-03-08", data.workoutDateIso)
        assertEquals("55m 0s", data.durationDisplay)
        assertEquals("${day3.subtitle} — ${day3.title}", data.workoutTypeLabel)
        assertEquals("Completed", data.completionStatusLabel)
        assertEquals(3, data.totalExercises)
        assertEquals(4, data.completedSets)
        assertEquals(1, data.skippedSets)
        assertEquals(5, data.totalSets)
        assertEquals(10 + 10 + 12 + 15, data.totalReps)
        // Volume: 65*10 + 70*10 + 40*12 + 0*15 = 650 + 700 + 480 = 1830 (skipped 70*10 excluded)
        assertEquals(1830.0, data.totalVolume, 0.001)
        assertEquals(120, data.configuredRestSeconds)
        assertEquals(1, data.personalRecordsCount)

        val legExt = data.exercises.first { it.exerciseId == "day3_01" }
        assertTrue(legExt.isNewPersonalRecord)
        assertEquals(60.0, legExt.previousBestWeight ?: 0.0, 0.001)
        assertEquals(70.0, legExt.sessionMaxWeight ?: 0.0, 0.001)
        assertEquals(1350.0, legExt.totalVolume, 0.001)
        assertEquals(1, legExt.skippedSets)
        assertEquals("Paused reps", legExt.sets.first { it.setNumber == 2 }.note)

        val gluteDrive = data.exercises.first { it.exerciseId == GymPilotSeedData.ID_DAY3_GLUTE_DRIVE }
        assertFalse(gluteDrive.isNewPersonalRecord)
        assertNull(gluteDrive.previousBestWeight)
        assertEquals(40.0, gluteDrive.historicalPrWeight ?: 0.0, 0.001)

        val absFinisher = data.exercises.first { it.exerciseId == GymPilotSeedData.ID_FINISHER_ABS }
        assertTrue(absFinisher.isFinisher)
        assertNull(absFinisher.sessionMaxWeight) // 0 kg bodyweight not fabricated as a PR

        assertEquals(3, data.groups.size)
        assertEquals("SUPERSET", data.groups.last().typeLabel)
        assertEquals(2, data.betweenRoundPlanks.size)
        assertEquals(2, data.cardioBreaks.size)
        assertTrue(data.finisherPlankIsCompleted)
        assertFalse(data.finisherPlankIsSkipped)
        assertTrue(data.notes.contains("strict tempo"))
    }

    @Test
    fun `dynamic height expands vertically for long workout reports with many exercises, sets, and wrapped notes`() {
        val now = epochFor(2026, Calendar.APRIL, 10)
        val session = WorkoutSessionEntity("s_len", "day1", now, now + 3600_000L, notes = "Short note")
        val day = GymPilotSeedData.days.first { it.id == "day1" }
        val groups = GymPilotSeedData.defaultGroupsForDay("day1")

        val shortLogs = listOf(
            SetLogEntity("sl1", "s_len", "day1_01", 1, 10, 40.0, "kg", completed = true)
        )
        val shortData = AiReportImageGenerator.buildReportData(
            session, day, groups, GymPilotSeedData.exercises, listOf(session), shortLogs,
            emptyList(), null, emptyList(), 120, "kg"
        )

        val longNotes = List(12) { "Long detailed workout note line $it describing seat position, tempo, and grip." }
            .joinToString(" ")
        val longSession = session.copy(notes = longNotes)
        val longLogs = GymPilotSeedData.exercises.take(10).flatMapIndexed { exIdx, ex ->
            (1..5).map { setNum ->
                SetLogEntity(
                    id = "ll_${exIdx}_$setNum",
                    sessionId = "s_len",
                    exerciseId = ex.id,
                    setNumber = setNum,
                    reps = 12,
                    weight = 30.0 + exIdx * 5.0,
                    unit = "kg",
                    completed = true,
                    note = if (setNum == 5) "Drop set note with extra effort and controlled eccentric phase." else ""
                )
            }
        }
        val longData = AiReportImageGenerator.buildReportData(
            longSession, day, groups, GymPilotSeedData.exercises, listOf(longSession), longLogs,
            emptyList(), null, emptyList(), 120, "kg"
        )

        val shortH = AiReportImageGenerator.calculateTotalHeightPx(shortData)
        val longH = AiReportImageGenerator.calculateTotalHeightPx(longData)

        assertTrue("Expected short height > 1000, got $shortH", shortH > 1000)
        assertTrue("Expected long report ($longH) to be significantly taller than short report ($shortH)", longH > shortH + 2000)
    }

    @Test
    fun `wrapText wraps sentences and breaks oversized unbroken tokens within maxWidth`() {
        val charW = 10f
        val maxW = 100f
        val wrapped = AiReportImageGenerator.wrapText(
            text = "alpha beta gamma delta\nABCDEFGHIJKLMNOP",
            maxWidth = maxW,
            measureWidth = { it.length * charW }
        )
        assertTrue(wrapped.size >= 4)
        wrapped.forEach { line ->
            assertTrue("Line exceeded maxWidth: '$line'", line.length * charW <= maxW)
        }
    }

    @Test
    fun `generateAiReportJpegBytes creates a valid single JPEG image with exact dynamic dimensions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = epochFor(2026, Calendar.MAY, 12, 18, 0)
        val session = WorkoutSessionEntity(
            id = "s_jpeg",
            dayId = "day2",
            startedAt = now,
            completedAt = now + 2700_000L,
            notes = "Clean arms session."
        )
        val day = GymPilotSeedData.days.first { it.id == "day2" }
        val groups = GymPilotSeedData.defaultGroupsForDay("day2")
        val logs = listOf(
            SetLogEntity("j1", "s_jpeg", "day2_01", 1, 12, 15.0, "kg", completed = true),
            SetLogEntity("j2", "s_jpeg", "day2_02", 1, 10, 45.0, "kg", completed = true),
            SetLogEntity("j3", "s_jpeg", "day2_03", 1, 10, 25.0, "kg", completed = false, status = SetLogEntity.STATUS_SKIPPED)
        )
        val plank = PlankEntryEntity("jp1", "s_jpeg", 1, 30, 30, status = PlankEntryEntity.STATUS_COMPLETED)

        val data = AiReportImageGenerator.buildReportData(
            session = session,
            day = day,
            dayGroups = groups,
            allExercises = GymPilotSeedData.exercises,
            allSessions = listOf(session),
            allSetLogs = logs,
            cardioEntries = emptyList(),
            plankEntry = plank,
            betweenSetPlanks = emptyList(),
            configuredRestSeconds = 120,
            defaultUnit = "kg"
        )

        val (bytes, width, height) = AiReportImageGenerator.generateAiReportJpegBytes(context, data)

        assertNotNull(bytes)
        assertTrue("Expected non-empty JPEG bytes", bytes.size > 1000)
        assertEquals(AiReportImageGenerator.IMAGE_WIDTH_PX, width)
        assertTrue("Expected positive dynamic height, got $height", height > 1200)
        // Verify JPEG SOI header bytes (0xFF, 0xD8, 0xFF)
        assertEquals(0xFF, bytes[0].toInt() and 0xFF)
        assertEquals(0xD8, bytes[1].toInt() and 0xFF)
        assertEquals(0xFF, bytes[2].toInt() and 0xFF)
    }

    @Test
    fun `empty workout session produces zero counts with no invented PRs or exercises`() {
        val now = epochFor(2026, Calendar.MAY, 15)
        val session = WorkoutSessionEntity("s_empty", "day1", now, completedAt = null)
        val data = AiReportImageGenerator.buildReportData(
            session = session,
            day = GymPilotSeedData.days.first { it.id == "day1" },
            dayGroups = GymPilotSeedData.defaultGroupsForDay("day1"),
            allExercises = GymPilotSeedData.exercises,
            allSessions = emptyList(),
            allSetLogs = emptyList(),
            cardioEntries = emptyList(),
            plankEntry = null,
            betweenSetPlanks = emptyList(),
            configuredRestSeconds = 120,
            defaultUnit = "kg"
        )

        assertEquals(0, data.totalExercises)
        assertEquals(0, data.completedSets)
        assertEquals(0, data.totalSets)
        assertEquals(0, data.totalReps)
        assertEquals(0.0, data.totalVolume, 0.001)
        assertEquals(0, data.personalRecordsCount)
        assertEquals("In Progress", data.completionStatusLabel)
        assertEquals("Not Recorded", data.finisherPlankStatusLabel)
        assertTrue(data.notes.isBlank())
    }
}
