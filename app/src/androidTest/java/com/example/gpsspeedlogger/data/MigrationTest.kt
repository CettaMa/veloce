package com.example.gpsspeedlogger.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented migration tests: MigrationTestHelper reads exported schemas
 * from androidTest assets and runs on a real (emulator) SQLite.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate1To2_preservesRowsAndAddsDefaults() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO location_points " +
                        "(sessionId, timestampUtc, latitude, longitude, altitudeMeters, " +
                        "horizontalAccuracyMeters, gpsSpeedMps, calculatedSpeedMps, bearingDegrees) " +
                        "VALUES ('sess1', 1700000000000, 52.0, 13.0, 100.0, 5.0, 10.0, 9.5, 90.0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, AppDatabase.MIGRATION_1_2)
        db.query("SELECT sessionId, timestampUtc, elapsedRealtimeNanos, segmentIndex, qualityFlags FROM location_points").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("sess1", c.getString(0))
            assertEquals(1700000000000L, c.getLong(1))
            assertEquals(0L, c.getLong(2))       // elapsedRealtimeNanos default
            assertEquals(0, c.getInt(3))         // segmentIndex default
            assertEquals(0, c.getInt(4))         // qualityFlags default
        }
        db.close()
    }

    @Test
    fun migrate2To3_backfillsSessionsAndPreservesPoints() {
        helper.createDatabase(TEST_DB, 2).apply {
            execSQL(
                "INSERT INTO location_points " +
                        "(sessionId, timestampUtc, elapsedRealtimeNanos, latitude, longitude, altitudeMeters, " +
                        "horizontalAccuracyMeters, gpsSpeedMps, calculatedSpeedMps, bearingDegrees, segmentIndex, qualityFlags) " +
                        "VALUES ('legacyA', 1700000000000, 0, 52.0, 13.0, 100.0, 5.0, 10.0, 9.5, 90.0, 0, 0)," +
                        "('legacyA', 1700000001000, 1000000000, 52.001, 13.0, 100.0, 5.0, 11.0, 10.5, 91.0, 0, 0)," +
                        "('legacyB', 1700000002000, 0, 53.0, 14.0, 200.0, 4.0, 12.0, 11.5, 92.0, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 3, true, AppDatabase.MIGRATION_2_3)

        // Back-filled sessions with correct bounds and counts.
        db.query("SELECT id, startedAtUtc, endedAtUtc, pointCount FROM sessions ORDER BY id").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("legacyA", c.getString(0))
            assertEquals(1700000000000L, c.getLong(1))
            assertEquals(1700000001000L, c.getLong(2))
            assertEquals(2, c.getInt(3))
            assertTrue(c.moveToNext())
            assertEquals("legacyB", c.getString(0))
            assertEquals(1700000002000L, c.getLong(1))
            assertEquals(1, c.getInt(3))
        }

        // Points preserved under back-filled parents.
        db.query("SELECT COUNT(*) FROM location_points WHERE sessionId = 'legacyA'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }

        // FK cascade: deleting a back-filled session removes its points.
        db.execSQL("DELETE FROM sessions WHERE id = 'legacyB'")
        db.query("SELECT COUNT(*) FROM location_points WHERE sessionId = 'legacyB'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }

        db.close()
    }

    @Test
    fun migrate3To4_createsMarkersTable() {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL("INSERT INTO sessions (id, startedAtUtc, unitAtCapture, segmentCount, pointCount) VALUES ('s1', 1000, 'KMH', 1, 0)")
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 4, true, AppDatabase.MIGRATION_3_4)
        // Empty markers table exists and is queryable.
        db.query("SELECT COUNT(*) FROM markers").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        // A marker can be inserted and cascades away with its session.
        db.execSQL("INSERT INTO markers (sessionId, timestampUtc, type, label, latitude, longitude) VALUES ('s1', 2000, 'LAP', 'Lap 1', 52.0, 13.0)")
        db.query("SELECT COUNT(*) FROM markers WHERE sessionId = 's1'").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0))
        }
        db.execSQL("DELETE FROM sessions WHERE id = 's1'")
        db.query("SELECT COUNT(*) FROM markers WHERE sessionId = 's1'").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(0, c.getInt(0))
        }
        db.close()
    }

    companion object {
        private const val TEST_DB = "migration-test.db"
    }
}