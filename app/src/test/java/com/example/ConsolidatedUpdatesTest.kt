package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEngine
import com.example.data.backup.BackupSerializer
import com.example.data.backup.GymPilotBackupPayload
import com.example.data.local.GymPilotDatabase
import com.example.data.local.GymPilotSeedData
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.repository.GymPilotRepository
import com.example.ui.screens.SupersetFlowHelper
import com.example.ui.screens.SupersetNextTransition
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConsolidatedUpdatesTest {

    @Test
    fun `migration 3 to 4 adds setLabel column with empty default and preserves existing rows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_4_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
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
                                updatedAt INTEGER NOT NULL,
                                status TEXT NOT NULL,
                                setType TEXT NOT NULL,
                                restDurationSeconds INTEGER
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
                "INSERT INTO set_logs VALUES ('s1','sess1','day3_04',1,12,45.0,'kg',1,'',1000,'completed','working',120)"
            )
            db.execSQL(
                "INSERT INTO set_logs VALUES ('s2','sess1','day3_04',4,12,50.0,'kg',1,'',2000,'completed','working',120)"
            )

            GymPilotDatabase.MIGRATION_3_4.migrate(db)

            db.query("SELECT id, weight, setLabel FROM set_logs ORDER BY setNumber").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("s1", c.getString(0))
                assertEquals(45.0, c.getDouble(1), 0.001)
                assertEquals("", c.getString(2))

                assertTrue(c.moveToNext())
                assertEquals("s2", c.getString(0))
                assertEquals(50.0, c.getDouble(1), 0.001)
                assertEquals("", c.getString(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `effectiveSetLabel assigns OPEN for sets 1-3 and CLOSE for sets 4-6 on Hip Abductor Adductor only`() {
        val openLabels = (1..3).map {
            SetLogEntity("o$it", "s", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, it, 12, 40.0, "kg", false).effectiveSetLabel
        }
        val closeLabels = (4..6).map {
            SetLogEntity("c$it", "s", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, it, 12, 50.0, "kg", false).effectiveSetLabel
        }
        assertEquals(listOf("OPEN", "OPEN", "OPEN"), openLabels)
        assertEquals(listOf("CLOSE", "CLOSE", "CLOSE"), closeLabels)

        val other = SetLogEntity("x1", "s", "day3_03", 1, 12, 40.0, "kg", false)
        assertEquals("", other.effectiveSetLabel)
    }

    @Test
    fun `active session upgrades Hip Abductor Adductor from 3 to 6 sets without mutating completed history`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, GymPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.dao()
            val prefs = UserPreferencesRepository(context)
            val repo = GymPilotRepository(dao, prefs)

            // Simulate pre-update DB with day3_04 still having defaultSets = 3
            prefs.setHipAbductor6SetsMigrated(false)
            prefs.setDefaultSets3Migrated(true)
            dao.insertDays(GymPilotSeedData.days)
            dao.insertExercises(
                GymPilotSeedData.exercises.map { ex ->
                    if (ex.id == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR) ex.copy(defaultSets = 3) else ex
                }
            )
            dao.insertGroups(GymPilotSeedData.allDefaultGroups)

            // Completed historical session with 3 sets must NOT be mutated
            dao.insertSession(WorkoutSessionEntity("hist_done", "day3", 1000L, 5000L))
            dao.insertSetLogs(
                (1..3).map { n ->
                    SetLogEntity("h_$n", "hist_done", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, n, 12, 40.0 + n, "kg", completed = true)
                }
            )

            // Active in-progress session with 3 existing sets (1 already logged at 55 kg)
            dao.insertSession(WorkoutSessionEntity("act_day3", "day3", 9000L, completedAt = null))
            dao.insertSetLogs(
                listOf(
                    SetLogEntity("a_1", "act_day3", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, 1, 15, 55.0, "kg", completed = true),
                    SetLogEntity("a_2", "act_day3", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, 2, 12, 55.0, "kg", completed = false),
                    SetLogEntity("a_3", "act_day3", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, 3, 12, 55.0, "kg", completed = false)
                )
            )

            repo.ensureSeeded()
            assertTrue(prefs.isHipAbductor6SetsMigrated())

            // Exercise default updated to 6
            val updatedEx = dao.getAllExercisesOnce().first { it.id == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR }
            assertEquals(6, updatedEx.defaultSets)

            // Historical completed session untouched (still 3 sets)
            val histLogs = dao.getSetLogsForSessionExercise("hist_done", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR)
            assertEquals(3, histLogs.size)
            assertEquals(43.0, histLogs.last().weight, 0.001)

            // Active session upgraded to 6 sets with OPEN/CLOSE labels & preserved Set 1 data
            val activeLogs = dao.getSetLogsForSessionExercise("act_day3", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR)
            assertEquals(6, activeLogs.size)
            assertEquals(listOf("OPEN", "OPEN", "OPEN", "CLOSE", "CLOSE", "CLOSE"), activeLogs.map { it.setLabel })
            assertEquals(55.0, activeLogs[0].weight, 0.001)
            assertEquals(15, activeLogs[0].reps)
            assertTrue(activeLogs[0].completed)
            // CLOSE sets must NOT copy OPEN weight automatically
            assertEquals(0.0, activeLogs[3].weight, 0.001)
            assertFalse(activeLogs[3].completed)
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `ensureSupersetRounds preserves 3 sets for Seated Leg Curl and 6 sets for Hip Abductor Adductor without cross-copying OPEN weight to CLOSE`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, GymPilotDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.dao()
            val prefs = UserPreferencesRepository(context)
            val repo = GymPilotRepository(dao, prefs)
            repo.ensureSeeded()

            val session = repo.startOrResumeSession("day3")
            val exCurl = dao.getAllExercisesOnce().first { it.id == "day3_03" }
            val exHip = dao.getAllExercisesOnce().first { it.id == GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR }

            repo.ensureSupersetRounds(session.id, listOf(exCurl, exHip), "kg")

            val curlSets = dao.getSetLogsForSessionExercise(session.id, exCurl.id)
            val hipSets = dao.getSetLogsForSessionExercise(session.id, exHip.id)
            assertEquals(3, curlSets.size)
            assertEquals(6, hipSets.size)
            assertEquals(listOf("OPEN", "OPEN", "OPEN", "CLOSE", "CLOSE", "CLOSE"), hipSets.map { it.setLabel })

            // Saving Set 3 (OPEN) must NOT overwrite Set 4 (CLOSE)
            repo.saveSetAndPropagateDefaultToNext(session.id, exHip.id, hipSets[2].copy(weight = 62.5, reps = 14, completed = true))
            val updatedHipSets = dao.getSetLogsForSessionExercise(session.id, exHip.id)
            assertEquals(62.5, updatedHipSets[2].weight, 0.001)
            assertEquals(0.0, updatedHipSets[3].weight, 0.001)
            assertEquals(exHip.defaultReps, updatedHipSets[3].reps)

            // Saving Set 4 (CLOSE) propagates to Set 5 (CLOSE) safely
            repo.saveSetAndPropagateDefaultToNext(session.id, exHip.id, updatedHipSets[3].copy(weight = 70.0, reps = 12, completed = true))
            val updatedAfterClose = dao.getSetLogsForSessionExercise(session.id, exHip.id)
            assertEquals(70.0, updatedAfterClose[4].weight, 0.001)
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `analytics engine aggregates all 6 OPEN and CLOSE sets with no duplication`() {
        val session = WorkoutSessionEntity("s6", "day3", 10_000L, 50_000L)
        val logs = (1..6).map { n ->
            val label = if (n <= 3) "OPEN" else "CLOSE"
            val weight = if (n <= 3) 40.0 else 50.0
            SetLogEntity("l$n", "s6", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, n, 10, weight, "kg", completed = true, setLabel = label)
        }
        // Expected total volume: 3 * (40 * 10) + 3 * (50 * 10) = 1200 + 1500 = 2700
        assertEquals(2700.0, AnalyticsEngine.calculateSetLogsVolume(logs), 0.001)

        val progress = AnalyticsEngine.computeExerciseProgress(
            exerciseId = GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR,
            sessions = listOf(session),
            setLogs = logs,
            defaultUnit = "kg"
        )
        assertEquals(1, progress.history.size)
        assertEquals(6, progress.history.first().sets.size)
        assertEquals(6, progress.history.first().completedSets)
        assertEquals(2700.0, progress.history.first().totalVolume, 0.001)
        assertEquals(50.0, progress.history.first().maxWorkingWeight, 0.001)
    }

    @Test
    fun `superset flow supports both A-then-B and B-then-A with Plank and Cardio between sets and Rest between rounds`() {
        // Option A: Start with Machine A in Round 1 (symmetric 3x3)
        val a1Next = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 0, activeSlot = 0, visitedSlotsInRound = emptySet(),
            setsACount = 3, setsBCount = 3, exerciseAId = "A", exerciseBId = "B", hasMoreGroupsAfterThis = true
        )
        assertEquals(SupersetNextTransition.BetweenSetBreak(0, 1, "A", 1), a1Next)

        val b1Next = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 0, activeSlot = 1, visitedSlotsInRound = setOf(0),
            setsACount = 3, setsBCount = 3, exerciseAId = "A", exerciseBId = "B", hasMoreGroupsAfterThis = true
        )
        // Round end -> Rest directly (NO Plank, NO Cardio)
        assertEquals(SupersetNextTransition.RoundRest(1), b1Next)

        // Option B: Start with Machine B in Round 1 (symmetric 3x3)
        val bFirstNext = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 0, activeSlot = 1, visitedSlotsInRound = emptySet(),
            setsACount = 3, setsBCount = 3, exerciseAId = "A", exerciseBId = "B", hasMoreGroupsAfterThis = true
        )
        assertEquals(SupersetNextTransition.BetweenSetBreak(0, 0, "B", 1), bFirstNext)

        val aSecondNext = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 0, activeSlot = 0, visitedSlotsInRound = setOf(1),
            setsACount = 3, setsBCount = 3, exerciseAId = "A", exerciseBId = "B", hasMoreGroupsAfterThis = true
        )
        assertEquals(SupersetNextTransition.RoundRest(1), aSecondNext)

        // Asymmetric Superset 2: A=day3_03 (3 sets), B=day3_04 (6 sets: 3 OPEN + 3 CLOSE)
        // Round 3 (idx 2): A & B both exist -> after second finishes, go to RoundRest(3)
        val r3End = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 2, activeSlot = 1, visitedSlotsInRound = setOf(0),
            setsACount = 3, setsBCount = 6, exerciseAId = "day3_03", exerciseBId = "day3_04", hasMoreGroupsAfterThis = false
        )
        assertEquals(SupersetNextTransition.RoundRest(3), r3End)

        // Round 4 (idx 3): only B exists -> BetweenSetBreak to Set 5 (idx 4, slot 1)
        val r4Next = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 3, activeSlot = 1, visitedSlotsInRound = emptySet(),
            setsACount = 3, setsBCount = 6, exerciseAId = "day3_03", exerciseBId = "day3_04", hasMoreGroupsAfterThis = false
        )
        assertEquals(SupersetNextTransition.BetweenSetBreak(4, 1, "day3_04", 4), r4Next)

        // Round 6 (idx 5): final set of final round -> CompleteGroup (no Plank/Cardio after final set)
        val r6End = SupersetFlowHelper.computeNextAfterSet(
            currentRoundIdx = 5, activeSlot = 1, visitedSlotsInRound = emptySet(),
            setsACount = 3, setsBCount = 6, exerciseAId = "day3_03", exerciseBId = "day3_04", hasMoreGroupsAfterThis = false
        )
        assertEquals(SupersetNextTransition.CompleteGroup, r6End)

        // Slot resolution jumps cleanly to B in rounds 4-6 when user preferred A
        assertEquals(1, SupersetFlowHelper.resolveSlotForRound(preferredSlot = 0, roundIdx = 3, setsACount = 3, setsBCount = 6))
        assertEquals(0, SupersetFlowHelper.resolveSlotForRound(preferredSlot = 0, roundIdx = 0, setsACount = 3, setsBCount = 6))
    }

    @Test
    fun `backup serializer round-trips setLabel in v4 and reads legacy v3 json without setLabel`() {
        val log = SetLogEntity("l1", "s1", GymPilotSeedData.ID_DAY3_HIP_ABDUCTOR_ADDUCTOR, 4, 12, 55.0, "kg", true, setLabel = "CLOSE")
        val payload = GymPilotBackupPayload(
            schemaVersion = 4,
            exportedAt = 123456L,
            settings = UserSettings(),
            days = emptyList(),
            exercises = emptyList(),
            groups = emptyList(),
            sessions = emptyList(),
            setLogs = listOf(log),
            cardioEntries = emptyList(),
            plankEntries = emptyList()
        )
        val json = BackupSerializer.toJson(payload)
        assertTrue(json.contains("\"setLabel\":\"CLOSE\"") || json.contains("\"setLabel\": \"CLOSE\""))
        val decoded = BackupSerializer.fromJson(json).getOrThrow()
        assertEquals("CLOSE", decoded.setLogs.first().setLabel)

        val legacyV3Json = """
            {
              "schemaVersion": 3,
              "exportedAt": 123456,
              "settings": {},
              "days": [],
              "exercises": [],
              "groups": [],
              "sessions": [],
              "setLogs": [
                {
                  "id": "old1",
                  "sessionId": "s0",
                  "exerciseId": "day3_04",
                  "setNumber": 2,
                  "reps": 12,
                  "weight": 45.0,
                  "unit": "kg",
                  "completed": true
                }
              ],
              "cardioEntries": [],
              "plankEntries": []
            }
        """.trimIndent()
        val legacyDecoded = BackupSerializer.fromJson(legacyV3Json).getOrThrow()
        assertEquals("", legacyDecoded.setLogs.first().setLabel)
        assertEquals("OPEN", legacyDecoded.setLogs.first().effectiveSetLabel)
    }
}
