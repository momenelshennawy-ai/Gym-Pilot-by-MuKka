package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEngine
import com.example.analytics.AnalyticsTrend
import com.example.analytics.MuscleAnalyticsGroup
import com.example.analytics.QuarterPeriod
import com.example.data.local.BetweenSetPlankEntity
import com.example.data.local.ExerciseGroupEntity
import com.example.data.local.GymPilotDatabase
import com.example.data.local.GymPilotSeedData
import com.example.data.local.PlankEntryEntity
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.repository.GymPilotRepository
import com.example.pdf.PdfReportGenerator
import com.example.ui.screens.SupersetFlowHelper
import com.example.ui.screens.SupersetNextTransition
import com.example.ui.screens.SupersetStep
import kotlinx.coroutines.runBlocking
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
class GymPilotUpdateTest {

    private fun epochFor(year: Int, monthZeroIndexed: Int, day: Int = 15): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroIndexed, day, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `user settings enforce 30s base progressive plank, 40s between-set plank, and 120s rest`() {
        val settings = UserSettings()
        assertEquals(120, settings.restDurationSeconds)
        assertEquals(40, settings.betweenSetPlankSeconds)
        assertEquals(30, settings.copy(plankWeekOverride = 1).effectivePlankTargetSeconds())
        assertEquals(40, settings.copy(plankWeekOverride = 2).effectivePlankTargetSeconds())
        assertEquals(50, settings.copy(plankWeekOverride = 3).effectivePlankTargetSeconds())
        assertEquals(60, settings.copy(plankWeekOverride = 4).effectivePlankTargetSeconds())
    }

    @Test
    fun `seed data satisfies all day replacements, additions, minimal label, superset, and default sets`() {
        val byId = GymPilotSeedData.exercises.associateBy { it.id }

        // Day 1 archived originals preserved & replaced by new exercises
        assertTrue(byId.getValue(GymPilotSeedData.ID_DAY1_OLD_INCLINE).isArchived)
        val standingFly = byId.getValue(GymPilotSeedData.ID_DAY1_STANDING_FLY)
        assertFalse(standingFly.isArchived)
        assertEquals("Standing Chest Fly", standingFly.name)
        assertEquals(GymPilotSeedData.ID_DAY1_OLD_INCLINE, standingFly.replacesExerciseId)

        assertTrue(byId.getValue(GymPilotSeedData.ID_DAY1_OLD_MULTI_HIP).isArchived)
        val seatedRow = byId.getValue(GymPilotSeedData.ID_DAY1_SEATED_ROW)
        assertFalse(seatedRow.isArchived)
        assertEquals("Seated Row Machine", seatedRow.name)
        assertEquals(GymPilotSeedData.ID_DAY1_OLD_MULTI_HIP, seatedRow.replacesExerciseId)

        val day1Groups = GymPilotSeedData.defaultGroupsForDay("day1")
        assertTrue(day1Groups.any { GymPilotSeedData.ID_DAY1_STANDING_FLY in it.exerciseIds() })
        assertTrue(day1Groups.any { GymPilotSeedData.ID_DAY1_SEATED_ROW in it.exerciseIds() })
        assertFalse(day1Groups.any { GymPilotSeedData.ID_DAY1_OLD_INCLINE in it.exerciseIds() })
        assertFalse(day1Groups.any { GymPilotSeedData.ID_DAY1_OLD_MULTI_HIP in it.exerciseIds() })

        // Day 2 Wrist & Forearm Exercise added with minimal label mode while Seated Shoulder Press remains intact
        val shoulderPress = byId.getValue("day2_07")
        assertFalse(shoulderPress.isArchived)
        assertEquals("Seated Shoulder Press (reference)", shoulderPress.name)

        val wrist = byId.getValue(GymPilotSeedData.ID_DAY2_WRIST_FOREARM)
        assertEquals("Wrist & Forearm Exercise", wrist.name)
        assertEquals(4, wrist.order)
        assertTrue(wrist.minimalLabelMode)
        val day2Groups = GymPilotSeedData.defaultGroupsForDay("day2")
        assertEquals("day2_g5", day2Groups.last().id)
        assertEquals(listOf(GymPilotSeedData.ID_DAY2_WRIST_FOREARM), day2Groups.last().exerciseIds())

        // Day 3 Glute Drive paired with Seated Calf Raise as Superset 3
        val day3G3 = GymPilotSeedData.defaultGroupsForDay("day3").first { it.id == "day3_g3" }
        assertEquals("superset", day3G3.type)
        assertEquals(listOf(GymPilotSeedData.ID_DAY3_SEATED_CALF, GymPilotSeedData.ID_DAY3_GLUTE_DRIVE), day3G3.exerciseIds())

        // Finisher exact temporary label & default 3 sets
        val finisherAbs = byId.getValue(GymPilotSeedData.ID_FINISHER_ABS)
        assertEquals("Abdominal Exercise", finisherAbs.name)
        assertEquals(3, finisherAbs.defaultSets)

        // All active exercises default to 3 sets EXCEPT Hip Abductor / Adductor (day3_04) which defaults to 6 sets (3 OPEN + 3 CLOSE)
        GymPilotSeedData.exercises.filter { !it.isArchived }.forEach { ex ->
            val expected = if (ex.id == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR) 6 else 3
            assertEquals("Expected $expected default sets for ${ex.id}", expected, ex.defaultSets)
        }
    }

    @Test
    fun `quarter periods bucket Dec-Feb, Mar-May, Jun-Aug, Sep-Nov accurately`() {
        val dec2025 = QuarterPeriod.fromEpochMillis(epochFor(2025, Calendar.DECEMBER))
        val jan2026 = QuarterPeriod.fromEpochMillis(epochFor(2026, Calendar.JANUARY))
        val feb2026 = QuarterPeriod.fromEpochMillis(epochFor(2026, Calendar.FEBRUARY))
        val mar2026 = QuarterPeriod.fromEpochMillis(epochFor(2026, Calendar.MARCH))
        val jun2026 = QuarterPeriod.fromEpochMillis(epochFor(2026, Calendar.JUNE))
        val sep2026 = QuarterPeriod.fromEpochMillis(epochFor(2026, Calendar.SEPTEMBER))

        assertEquals(dec2025, jan2026)
        assertEquals(jan2026, feb2026)
        assertEquals(0, dec2025.seasonIndex)
        assertEquals(2025, dec2025.anchorYear)
        assertEquals("Dec–Feb", dec2025.shortLabel)

        assertEquals(1, mar2026.seasonIndex)
        assertEquals("Mar–May", mar2026.shortLabel)
        assertEquals(dec2025, mar2026.previous())

        assertEquals(2, jun2026.seasonIndex)
        assertEquals("Jun–Aug", jun2026.shortLabel)
        assertEquals(mar2026, jun2026.previous())

        assertEquals(3, sep2026.seasonIndex)
        assertEquals("Sep–Nov", sep2026.shortLabel)
        assertEquals(jun2026, sep2026.previous())

        val sep2025 = QuarterPeriod.fromEpochMillis(epochFor(2025, Calendar.SEPTEMBER))
        assertEquals(sep2025, dec2025.previous())
    }

    @Test
    fun `analytics engine computes volume, isolates muscle groups, and handles missing previous data`() {
        val decDate = epochFor(2025, Calendar.DECEMBER, 10)
        val marDate1 = epochFor(2026, Calendar.MARCH, 5)
        val marDate2 = epochFor(2026, Calendar.MARCH, 12)

        val sPrev = WorkoutSessionEntity("s_prev", "day1", decDate, decDate + 3600_000L)
        val sCurr1 = WorkoutSessionEntity("s_curr1", "day1", marDate1, marDate1 + 3600_000L)
        val sCurr2 = WorkoutSessionEntity("s_curr2", "day1", marDate2, marDate2 + 3600_000L)
        val sArms = WorkoutSessionEntity("s_arms", "day2", marDate1, marDate1 + 3600_000L)

        val logs = listOf(
            // Prev quarter Chest & Back: 50 * 10 * 2 = 1000
            SetLogEntity("l1", "s_prev", "day1_01", 1, 10, 50.0, "kg", completed = true),
            SetLogEntity("l2", "s_prev", "day1_01", 2, 10, 50.0, "kg", completed = true),
            // Skipped set must NOT count toward volume
            SetLogEntity("l3", "s_prev", "day1_01", 3, 10, 99.0, "kg", completed = false, status = SetLogEntity.STATUS_SKIPPED),
            // Current quarter session 1: 60 * 10 * 2 = 1200 (+20% vs prev qtr best)
            SetLogEntity("l4", "s_curr1", "day1_01", 1, 10, 60.0, "kg", completed = true),
            SetLogEntity("l5", "s_curr1", "day1_01", 2, 10, 60.0, "kg", completed = true),
            // Current quarter session 2: 75 * 10 * 2 = 1500 (+25% vs quarter start 1200)
            SetLogEntity("l6", "s_curr2", "day1_01", 1, 10, 75.0, "kg", completed = true),
            SetLogEntity("l7", "s_curr2", "day1_01", 2, 10, 75.0, "kg", completed = true),
            // Arms session: 20 * 10 * 3 = 600 (single session, no previous quarter data)
            SetLogEntity("l8", "s_arms", "day2_01", 1, 10, 20.0, "kg", completed = true),
            SetLogEntity("l9", "s_arms", "day2_01", 2, 10, 20.0, "kg", completed = true),
            SetLogEntity("l10", "s_arms", "day2_01", 3, 10, 20.0, "kg", completed = true)
        )

        assertEquals(1000.0, AnalyticsEngine.calculateSetLogsVolume(logs.filter { it.sessionId == "s_prev" }), 0.001)

        // When only 1 workout in new quarter, compares against prev quarter best (1200 vs 1000 = +20%)
        val oneSessionSnap = AnalyticsEngine.computeOverview(
            sessions = listOf(sPrev, sCurr1, sArms),
            setLogs = logs,
            exercises = GymPilotSeedData.exercises,
            defaultUnit = "kg",
            nowMillis = marDate1 + 10_000L
        )
        val chestOne = oneSessionSnap.groupAnalytics.first { it.group == MuscleAnalyticsGroup.CHEST_BACK }
        assertEquals(1200.0, chestOne.totalVolumeScore, 0.001)
        assertEquals(AnalyticsTrend.UP, chestOne.trend)
        assertEquals(20.0, chestOne.percentChange ?: 0.0, 0.1)

        // Arms has no previous data
        val armsSnap = oneSessionSnap.groupAnalytics.first { it.group == MuscleAnalyticsGroup.ARMS }
        assertEquals(600.0, armsSnap.totalVolumeScore, 0.001)
        assertEquals(AnalyticsTrend.NO_PREVIOUS_DATA, armsSnap.trend)
        assertEquals("No Previous Data", armsSnap.comparisonLabel)
        assertNull(armsSnap.percentChange)

        // Legs has zero sessions -> No Previous Data
        val legsSnap = oneSessionSnap.groupAnalytics.first { it.group == MuscleAnalyticsGroup.LEGS }
        assertEquals(0.0, legsSnap.totalVolumeScore, 0.001)
        assertEquals("No Previous Data", legsSnap.comparisonLabel)

        // After 2nd workout in same quarter, compares against quarter start baseline (1500 vs 1200 = +25%)
        val twoSessionSnap = AnalyticsEngine.computeOverview(
            sessions = listOf(sPrev, sCurr1, sCurr2, sArms),
            setLogs = logs,
            exercises = GymPilotSeedData.exercises,
            defaultUnit = "kg",
            nowMillis = marDate2 + 10_000L
        )
        val chestTwo = twoSessionSnap.groupAnalytics.first { it.group == MuscleAnalyticsGroup.CHEST_BACK }
        assertEquals(2700.0, chestTwo.totalVolumeScore, 0.001)
        assertEquals(AnalyticsTrend.UP, chestTwo.trend)
        assertEquals(25.0, chestTwo.percentChange ?: 0.0, 0.1)
    }

    @Test
    fun `migration 1 to 2 preserves historical records and creates between_set_planks table`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE exercises (
                                id TEXT NOT NULL PRIMARY KEY,
                                dayId TEXT NOT NULL,
                                `order` INTEGER NOT NULL,
                                name TEXT NOT NULL,
                                imagePath TEXT NOT NULL,
                                targetMuscles TEXT NOT NULL,
                                muscleKeys TEXT NOT NULL,
                                explanation TEXT NOT NULL,
                                defaultSets INTEGER NOT NULL,
                                defaultReps INTEGER NOT NULL,
                                isEditable INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE set_logs (
                                id TEXT NOT NULL PRIMARY KEY,
                                sessionId TEXT NOT NULL,
                                exerciseId TEXT NOT NULL,
                                setNumber INTEGER NOT NULL,
                                reps INTEGER NOT NULL,
                                weight REAL NOT NULL,
                                unit TEXT NOT NULL,
                                completed INTEGER NOT NULL,
                                note TEXT NOT NULL,
                                updatedAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE plank_entries (
                                id TEXT NOT NULL PRIMARY KEY,
                                sessionId TEXT NOT NULL,
                                weekNumber INTEGER NOT NULL,
                                targetSeconds INTEGER NOT NULL,
                                completedSeconds INTEGER NOT NULL,
                                completedAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val db = helper.writableDatabase
        try {
            db.execSQL(
                "INSERT INTO exercises VALUES ('day1_03','day1',3,'Incline Chest Press','p','m','k','e',4,10,1)"
            )
            db.execSQL(
                "INSERT INTO set_logs VALUES ('sl1','sess1','day1_03',1,10,45.0,'kg',1,'',1000)"
            )
            db.execSQL(
                "INSERT INTO set_logs VALUES ('sl2','sess1','day1_03',2,10,45.0,'kg',0,'',1000)"
            )
            db.execSQL(
                "INSERT INTO plank_entries VALUES ('p1','sess1',1,30,30,2000)"
            )

            GymPilotDatabase.MIGRATION_1_2.migrate(db)

            db.query("SELECT name, isArchived, minimalLabelMode FROM exercises WHERE id='day1_03'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Incline Chest Press", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertEquals(0, c.getInt(2))
            }
            db.query("SELECT status FROM set_logs WHERE id='sl1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("completed", c.getString(0))
            }
            db.query("SELECT status FROM set_logs WHERE id='sl2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("pending", c.getString(0))
            }
            db.query("SELECT status FROM plank_entries WHERE id='p1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("completed", c.getString(0))
            }

            // Confirm new between_set_planks table accepts inserts
            db.execSQL(
                "INSERT INTO between_set_planks VALUES ('bp1','sess1','day1_01',1,40,40,'completed',3000)"
            )
            db.query("SELECT status, targetSeconds FROM between_set_planks WHERE id='bp1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("completed", c.getString(0))
                assertEquals(40, c.getInt(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `pdf report generator formats deterministic English filenames for workout, monthly, and quarterly exports`() {
        val now = epochFor(2026, Calendar.MARCH, 15)
        val session = WorkoutSessionEntity("pdf_s1", "day1", now, now + 3600_000L, "day1_g1")
        val quarter = QuarterPeriod.fromEpochMillis(now)

        val workoutName = PdfReportGenerator.workoutFileName(session)
        assertTrue(workoutName.startsWith("Pilot_by_Mukka_Workout_day1_"))
        assertTrue(workoutName.endsWith(".pdf"))

        assertEquals("Pilot_by_Mukka_Monthly_2026_03.pdf", PdfReportGenerator.monthlyFileName(2026, Calendar.MARCH))
        assertEquals("Pilot_by_Mukka_Quarter_Mar_May_2026.pdf", PdfReportGenerator.quarterlyFileName(quarter))

        val decQuarter = QuarterPeriod.fromEpochMillis(epochFor(2025, Calendar.DECEMBER, 20))
        assertEquals("Pilot_by_Mukka_Quarter_Dec_Feb_2025.pdf", PdfReportGenerator.quarterlyFileName(decQuarter))
    }

    @Test
    fun `superset between-set sequence places Plank and Cardio between sets and Rest between rounds`() {
        assertEquals(
            listOf(
                SupersetStep.MACHINE_A,
                SupersetStep.PLANK_40S,
                SupersetStep.CARDIO,
                SupersetStep.MACHINE_B
            ),
            SupersetStep.exactBetweenSetOrder
        )
        assertEquals(SupersetStep.REST_120S, SupersetStep.roundTransitionStep)

        val settings = UserSettings()
        assertEquals(40, settings.betweenSetPlankSeconds)
        assertEquals(120, settings.restDurationSeconds)
        // End-of-workout progressive plank remains independent (30s base + 10s/week)
        assertEquals(30, settings.copy(plankWeekOverride = 1).effectivePlankTargetSeconds())
        assertEquals(40, settings.copy(plankWeekOverride = 2).effectivePlankTargetSeconds())
        assertEquals(50, settings.copy(plankWeekOverride = 3).effectivePlankTargetSeconds())
    }

    @Test
    fun `ensureSeeded merges split or standalone Day 3 Seated Calf and Glute Drive into one Superset without deleting history or Day 2 standalones`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, GymPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.dao()
            val prefs = UserPreferencesRepository(context)
            val repo = GymPilotRepository(dao, prefs)

            // Simulate pre-existing DB where Day 3 pair was wrongly split into two Standalone groups + has historical log
            dao.insertDays(GymPilotSeedData.days)
            dao.insertExercises(GymPilotSeedData.exercises)
            dao.insertGroups(
                listOf(
                    ExerciseGroupEntity("day2_g4", "day2", "Standalone", "standalone", "day2_07", 4),
                    ExerciseGroupEntity("day2_g5", "day2", "Standalone", "standalone", GymPilotSeedData.ID_DAY2_WRIST_FOREARM, 5),
                    ExerciseGroupEntity("day3_g1", "day3", "Superset 1", "superset", "day3_01,day3_02", 1),
                    ExerciseGroupEntity("day3_g2", "day3", "Superset 2", "superset", "day3_03,day3_04", 2),
                    ExerciseGroupEntity("day3_g3", "day3", "Standalone", "standalone", GymPilotSeedData.ID_DAY3_SEATED_CALF, 3),
                    ExerciseGroupEntity("day3_g4", "day3", "Standalone", "standalone", GymPilotSeedData.ID_DAY3_GLUTE_DRIVE, 4)
                )
            )
            dao.insertSession(WorkoutSessionEntity("hist_s1", "day3", 1000L, 5000L))
            dao.insertSetLog(
                SetLogEntity("hist_l1", "hist_s1", GymPilotSeedData.ID_DAY3_SEATED_CALF, 1, 12, 40.0, "kg", completed = true)
            )

            repo.ensureSeeded()

            val groups = dao.getAllGroupsOnce()
            val day3Groups = groups.filter { it.dayId == "day3" }.sortedBy { it.order }
            assertEquals(3, day3Groups.size)

            val pairGroups = day3Groups.filter {
                GymPilotSeedData.ID_DAY3_SEATED_CALF in it.exerciseIds() ||
                    GymPilotSeedData.ID_DAY3_GLUTE_DRIVE in it.exerciseIds()
            }
            assertEquals(1, pairGroups.size)
            assertEquals("superset", pairGroups.first().type)
            assertEquals("Superset 3", pairGroups.first().title)
            assertEquals(
                listOf(GymPilotSeedData.ID_DAY3_SEATED_CALF, GymPilotSeedData.ID_DAY3_GLUTE_DRIVE),
                pairGroups.first().exerciseIds()
            )

            // Day 2 legitimate standalone groups remain untouched
            val day2Standalone = groups.filter { it.dayId == "day2" && it.type == "standalone" }
            assertEquals(2, day2Standalone.size)

            // Historical session and set log remain intact
            assertEquals(1, dao.getAllSessionsOnce().size)
            assertEquals(1, dao.getAllSetLogsOnce().size)
            assertEquals(40.0, dao.getAllSetLogsOnce().first().weight, 0.001)
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `ensureSeeded preserves user-customized defaultSets=4, weights, reps, completed history, and in-progress progress`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, GymPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.dao()
            val prefs = UserPreferencesRepository(context)
            val repo = GymPilotRepository(dao, prefs)

            // Seed initial state
            repo.ensureSeeded()

            // Simulate user customizing an exercise to 4 sets & 12 reps
            val origEx = dao.getAllExercisesOnce().first { it.id == "day1_01" }
            dao.updateExercise(origEx.copy(defaultSets = 4, defaultReps = 12))

            // Simulate completed session with logged weight + skipped set + plank finisher
            val completedSession = WorkoutSessionEntity("s_done", "day1", 1000L, 5000L, "day1_g1,day1_g2", "Strong session")
            dao.insertSession(completedSession)
            dao.insertSetLogs(
                listOf(
                    SetLogEntity("sl_done_1", "s_done", "day1_01", 1, 12, 85.5, "kg", completed = true),
                    SetLogEntity("sl_done_2", "s_done", "day1_01", 2, 12, 85.5, "kg", completed = false, status = SetLogEntity.STATUS_SKIPPED)
                )
            )
            dao.insertPlankEntry(PlankEntryEntity("plank_s_done", "s_done", 2, 40, 40, 4900L, PlankEntryEntity.STATUS_COMPLETED))
            dao.insertBetweenSetPlank(BetweenSetPlankEntity("bp_s_done", "s_done", "day1_01", 1, 40, 40, BetweenSetPlankEntity.STATUS_COMPLETED, 2000L))

            // Simulate active (in-progress) workout session with partial group & set progress
            val activeSession = WorkoutSessionEntity("s_active", "day2", 8000L, completedAt = null, groupsCompletedCsv = "day2_g1")
            dao.insertSession(activeSession)
            dao.insertSetLog(SetLogEntity("sl_act_1", "s_active", "day2_01", 1, 10, 22.5, "kg", completed = true))

            // Simulate app relaunch / update calling ensureSeeded() again
            repo.ensureSeeded()

            val updatedEx = dao.getAllExercisesOnce().first { it.id == "day1_01" }
            assertEquals(4, updatedEx.defaultSets)
            assertEquals(12, updatedEx.defaultReps)

            val allSessions = dao.getAllSessionsOnce()
            assertEquals(2, allSessions.size)
            val restoredActive = allSessions.first { it.id == "s_active" }
            assertNull(restoredActive.completedAt)
            assertEquals("day2_g1", restoredActive.groupsCompletedCsv)
            assertEquals("Strong session", allSessions.first { it.id == "s_done" }.notes)

            val doneLogs = dao.getSetLogsForSessionExercise("s_done", "day1_01")
            assertEquals(2, doneLogs.size)
            assertEquals(85.5, doneLogs.first { it.setNumber == 1 }.weight, 0.001)
            assertTrue(doneLogs.first { it.setNumber == 2 }.isSkipped)

            val activeLogs = dao.getSetLogsForSessionExercise("s_active", "day2_01")
            assertEquals(1, activeLogs.size)
            assertEquals(22.5, activeLogs.first().weight, 0.001)
            assertTrue(activeLogs.first().completed)

            assertEquals(1, dao.getAllPlankEntriesOnce().size)
            assertEquals(1, dao.getAllBetweenSetPlanksOnce().size)
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `legacy 4-set default migrates once to 3 sets while preserving history, manual adds, deletes, and future 4-set edits`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, GymPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.dao()
            val prefs = UserPreferencesRepository(context)
            val repo = GymPilotRepository(dao, prefs)

            // Simulate legacy v1 database where active exercises still had defaultSets = 4
            prefs.setDefaultSets3Migrated(false)
            dao.insertDays(GymPilotSeedData.days)
            dao.insertExercises(GymPilotSeedData.exercises.map { it.copy(defaultSets = 4) })
            dao.insertGroups(GymPilotSeedData.allDefaultGroups)

            // Historical completed workout with 4 recorded sets must NEVER be modified
            val histSession = WorkoutSessionEntity("hist_4sets", "day1", 1000L, 5000L)
            dao.insertSession(histSession)
            dao.insertSetLogs(
                (1..4).map { n ->
                    SetLogEntity("hist_4_$n", "hist_4sets", "day1_01", n, 10, 50.0 + n, "kg", completed = true)
                }
            )

            // Run upgrade seed (one-time migration converts 4 -> 3 on exercises table)
            repo.ensureSeeded()
            assertTrue(prefs.isDefaultSets3Migrated())

            // Historical 4-set workout remains untouched
            val histLogs = dao.getSetLogsForSessionExercise("hist_4sets", "day1_01")
            assertEquals(4, histLogs.size)
            assertEquals(54.0, histLogs.last().weight, 0.001)

            // Newly initialized standalone & superset exercises across Day 1, Day 2, Day 3, and Core/Finisher start with 3 sets
            val newSession = repo.startOrResumeSession("day1")
            val exDay1 = dao.getAllExercisesOnce().first { it.id == "day1_01" }
            val exDay1B = dao.getAllExercisesOnce().first { it.id == "day1_02" }
            val exDay2 = dao.getAllExercisesOnce().first { it.id == "day2_01" }
            val exDay3 = dao.getAllExercisesOnce().first { it.id == "day3_01" }
            val exCore = dao.getAllExercisesOnce().first { it.id == GymPilotSeedData.ID_FINISHER_ABS }
            listOf(exDay1, exDay1B, exDay2, exDay3, exCore).forEach { ex ->
                assertEquals("Expected 3 default sets for ${ex.id}", 3, ex.defaultSets)
            }
            val (initSets, _) = repo.ensureSetsForSessionExercise(newSession.id, exDay1, "kg")
            assertEquals(3, initSets.size)

            // User can manually add a 4th and 5th set (no max cap)
            repo.addSetToExercise(newSession.id, exDay1, initSets, "kg")
            var afterAdd = dao.getSetLogsForSessionExercise(newSession.id, exDay1.id)
            assertEquals(4, afterAdd.size)
            repo.addSetToExercise(newSession.id, exDay1, afterAdd, "kg")
            afterAdd = dao.getSetLogsForSessionExercise(newSession.id, exDay1.id)
            assertEquals(5, afterAdd.size)

            // User can delete sets down to 2 without being forced back to 3 on re-entry
            val supersetSession = repo.startOrResumeSession("day3")
            val exLegA = dao.getAllExercisesOnce().first { it.id == "day3_01" }
            val exLegB = dao.getAllExercisesOnce().first { it.id == "day3_02" }
            repo.ensureSupersetRounds(supersetSession.id, listOf(exLegA, exLegB), "kg")
            assertEquals(3, dao.getSetLogsForSessionExercise(supersetSession.id, exLegA.id).size)
            assertEquals(3, dao.getSetLogsForSessionExercise(supersetSession.id, exLegB.id).size)

            repo.removeLastRoundFromSuperset(supersetSession.id, listOf(exLegA, exLegB))
            assertEquals(2, dao.getSetLogsForSessionExercise(supersetSession.id, exLegA.id).size)
            assertEquals(2, dao.getSetLogsForSessionExercise(supersetSession.id, exLegB.id).size)

            // Re-entering superset does NOT force 2 rounds back up to 3
            repo.ensureSupersetRounds(supersetSession.id, listOf(exLegA, exLegB), "kg")
            assertEquals(2, dao.getSetLogsForSessionExercise(supersetSession.id, exLegA.id).size)
            assertEquals(2, dao.getSetLogsForSessionExercise(supersetSession.id, exLegB.id).size)

            // Future manual edit setting defaultSets = 4 is preserved across subsequent ensureSeeded() calls
            dao.updateExercise(exDay2.copy(defaultSets = 4))
            repo.ensureSeeded()
            assertEquals(4, dao.getAllExercisesOnce().first { it.id == "day2_01" }.defaultSets)
        } finally {
            roomDb.close()
        }
    }
}
