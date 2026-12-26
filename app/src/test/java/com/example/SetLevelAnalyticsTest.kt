package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.analytics.AnalyticsEngine
import com.example.analytics.ProgressIndicator
import com.example.data.backup.BackupSerializer
import com.example.data.local.GymPilotDatabase
import com.example.data.local.GymPilotSeedData
import com.example.data.local.SetLogEntity
import com.example.data.local.WorkoutSessionEntity
import org.junit.Assert.assertEquals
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
class SetLevelAnalyticsTest {

    private fun epochFor(year: Int, monthZeroIndexed: Int, day: Int = 15): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroIndexed, day, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `migration 2 to 3 preserves all v2 set_logs with default working type and null rest duration`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v2_v3_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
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
                                status TEXT NOT NULL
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
                "INSERT INTO set_logs VALUES ('sl_old_1','sess_old','day1_01',1,10,60.0,'kg',1,'great form',12345,'completed')"
            )
            db.execSQL(
                "INSERT INTO set_logs VALUES ('sl_old_2','sess_old','day1_01',2,8,65.0,'kg',0,'',12346,'skipped')"
            )

            GymPilotDatabase.MIGRATION_2_3.migrate(db)

            db.query("SELECT id, weight, reps, status, setType, restDurationSeconds FROM set_logs ORDER BY setNumber").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("sl_old_1", c.getString(0))
                assertEquals(60.0, c.getDouble(1), 0.001)
                assertEquals(10, c.getInt(2))
                assertEquals("completed", c.getString(3))
                assertEquals("working", c.getString(4))
                assertTrue(c.isNull(5))

                assertTrue(c.moveToNext())
                assertEquals("sl_old_2", c.getString(0))
                assertEquals("skipped", c.getString(3))
                assertEquals("working", c.getString(4))
                assertTrue(c.isNull(5))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `legacy v2 json backup without setType or restDurationSeconds restores cleanly with defaults`() {
        val legacyJson = """
            {
              "schemaVersion": 2,
              "appName": "Gym Pilot by MuKka",
              "exportedAt": 1700000000000,
              "setLogs": [
                {
                  "id": "old_set_1",
                  "sessionId": "s1",
                  "exerciseId": "day1_01",
                  "setNumber": 1,
                  "reps": 12,
                  "weight": 55.0,
                  "unit": "kg",
                  "completed": true,
                  "note": "legacy",
                  "updatedAt": 1700000000000,
                  "status": "completed"
                }
              ]
            }
        """.trimIndent()

        val result = BackupSerializer.fromJson(legacyJson)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals(1, payload.setLogs.size)
        val restored = payload.setLogs.first()
        assertEquals(55.0, restored.weight, 0.001)
        assertEquals(12, restored.reps)
        assertEquals(SetLogEntity.TYPE_WORKING, restored.setType)
        assertNull(restored.restDurationSeconds)
    }

    @Test
    fun `permanent baseline never resets across months or quarters and separates volume from strength`() {
        val janDate = epochFor(2026, Calendar.JANUARY, 10)   // Dec-Feb quarter
        val aprDate = epochFor(2026, Calendar.APRIL, 12)     // Mar-May quarter
        val julDate = epochFor(2026, Calendar.JULY, 18)      // Jun-Aug quarter

        val s1 = WorkoutSessionEntity("s1", "day1", janDate, janDate + 3600_000L)
        val s2 = WorkoutSessionEntity("s2", "day1", aprDate, aprDate + 3600_000L)
        val s3 = WorkoutSessionEntity("s3", "day1", julDate, julDate + 3600_000L)

        // Session 1 (permanent baseline): 2 working sets of 60 kg x 10 = 1200 volume
        // Plus a heavy warmup typo? No — warmup 30 kg x 15 should be ignored for max working weight
        val logsS1 = listOf(
            SetLogEntity("l1_w", "s1", "day1_01", 1, 15, 30.0, "kg", completed = true, setType = SetLogEntity.TYPE_WARMUP),
            SetLogEntity("l1_1", "s1", "day1_01", 2, 10, 60.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING, restDurationSeconds = 120),
            SetLogEntity("l1_2", "s1", "day1_01", 3, 10, 60.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING, restDurationSeconds = 120)
        )

        // Single session -> NEW
        val firstSnap = AnalyticsEngine.computeExerciseProgress("day1_01", listOf(s1), logsS1, "kg")
        assertEquals(ProgressIndicator.NEW, firstSnap.indicator)
        val baseline = requireNotNull(firstSnap.baseline)
        assertEquals(60.0, baseline.maxWorkingWeight, 0.001)
        assertEquals(10, baseline.repsAtMaxWeight)
        assertEquals(1650.0, baseline.totalVolume, 0.001) // includes completed warmup set volume (450 + 600 + 600)

        // Session 2 (new quarter!): SAME 60 kg x 10, but 4 sets -> higher volume, SAME strength => FLAT (NOT UP!)
        val logsS2 = (1..4).map { n ->
            SetLogEntity("l2_$n", "s2", "day1_01", n, 10, 60.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING, restDurationSeconds = 120)
        }
        val secondSnap = AnalyticsEngine.computeExerciseProgress("day1_01", listOf(s1, s2), logsS1 + logsS2, "kg")
        assertEquals(ProgressIndicator.FLAT, secondSnap.indicator)
        assertEquals("s1", secondSnap.baseline!!.sessionId) // Permanent baseline did NOT reset in April!
        assertTrue(secondSnap.explanationLabel.contains("FLAT"))
        assertTrue((secondSnap.volumeDeltaPctVsBaseline ?: 0.0) > 0.0)

        // Session 3 (another new quarter!): 60 kg x 12 (more reps at same weight) => UP!
        val logsS3 = listOf(
            SetLogEntity("l3_1", "s3", "day1_01", 1, 12, 60.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING, restDurationSeconds = 90)
        )
        val repUpSnap = AnalyticsEngine.computeExerciseProgress("day1_01", listOf(s1, s2, s3), logsS1 + logsS2 + logsS3, "kg")
        assertEquals(ProgressIndicator.UP, repUpSnap.indicator)
        assertEquals("s1", repUpSnap.baseline!!.sessionId) // Still permanently locked to Jan session!
        assertEquals(2, repUpSnap.repsDeltaAtMaxVsBaseline)

        // Session 3 alternative: lower weight 50 kg x 10 => DOWN
        val logsS3Down = listOf(
            SetLogEntity("l3_d", "s3", "day1_01", 1, 10, 50.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING)
        )
        val downSnap = AnalyticsEngine.computeExerciseProgress("day1_01", listOf(s1, s3), logsS1 + logsS3Down, "kg")
        assertEquals(ProgressIndicator.DOWN, downSnap.indicator)
        assertEquals(-10.0, downSnap.weightDeltaVsBaseline ?: 0.0, 0.001)
    }

    @Test
    fun `warmup-only sets do not hide real working sets and monthly quarterly consistency series are accurate`() {
        val mar1 = epochFor(2026, Calendar.MARCH, 5)
        val mar2 = epochFor(2026, Calendar.MARCH, 12)
        val jun1 = epochFor(2026, Calendar.JUNE, 8)
        val now = epochFor(2026, Calendar.JUNE, 10)

        val sessions = listOf(
            WorkoutSessionEntity("sm1", "day1", mar1, mar1 + 3600_000L),
            WorkoutSessionEntity("sm2", "day2", mar2, mar2 + 3600_000L),
            WorkoutSessionEntity("sj1", "day1", jun1, jun1 + 3600_000L)
        )
        val logs = listOf(
            SetLogEntity("a1", "sm1", "day1_01", 1, 10, 80.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING, restDurationSeconds = 120),
            SetLogEntity("a2", "sm1", "day1_01", 2, 10, 80.0, "kg", completed = false, status = SetLogEntity.STATUS_SKIPPED),
            SetLogEntity("a3", "sm2", "day2_01", 1, 12, 20.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING),
            SetLogEntity("a4", "sj1", "day1_01", 1, 10, 90.0, "kg", completed = true, setType = SetLogEntity.TYPE_WARMUP), // warmup higher ignored if working exists
            SetLogEntity("a5", "sj1", "day1_01", 2, 8, 85.0, "kg", completed = true, setType = SetLogEntity.TYPE_WORKING)
        )

        val exProgress = AnalyticsEngine.computeExerciseProgress("day1_01", sessions, logs, "kg")
        assertEquals(ProgressIndicator.UP, exProgress.indicator)
        assertEquals(85.0, exProgress.latest!!.maxWorkingWeight, 0.001) // ignores 90 kg warmup

        val monthly = AnalyticsEngine.computeMonthlySeries(sessions, logs, "kg", monthsCount = 6, nowMillis = now)
        assertEquals(6, monthly.size)
        assertEquals("Jun", monthly.last().label)
        assertEquals(1, monthly.last().sessionsCount)

        val quarterly = AnalyticsEngine.computeQuarterlySeries(sessions, logs, "kg", quartersCount = 4, nowMillis = now)
        assertEquals(4, quarterly.size)
        assertEquals("Jun–Aug", quarterly.last().label)
        assertEquals(1, quarterly.last().sessionsCount)

        val consistency = AnalyticsEngine.computeTrainingConsistency(sessions, logs, nowMillis = now)
        assertEquals(3, consistency.completedSessionsCount)
        assertEquals(3, consistency.activeWeeksCount)
        assertEquals(1.0, consistency.avgSessionsPerWeek, 0.01)
        assertEquals(1, consistency.daysSinceLastWorkout) // Jun 8 11:00 -> Jun 10 10:00 = 47h = 1 full day
        assertEquals(80, consistency.completionRatePercent) // 4 completed of 5 total

        val prs = AnalyticsEngine.computePersonalRecords(GymPilotSeedData.exercises, sessions, logs, "kg")
        assertEquals("day1_01", prs.first().exerciseId)
        assertEquals(85.0, prs.first().maxWeight, 0.001)
    }
}
