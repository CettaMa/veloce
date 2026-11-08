package com.example.gpsspeedlogger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LocationPoint::class, Session::class, Marker::class],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun locationPointDao(): LocationPointDao
    abstract fun sessionDao(): SessionDao
    abstract fun markerDao(): MarkerDao

    companion object {
        const val NAME = "gps_logger_database"

        /** v1 -> v2: monotonic time base, segments, quality flags, composite index. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE location_points ADD COLUMN elapsedRealtimeNanos INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_points ADD COLUMN segmentIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE location_points ADD COLUMN qualityFlags INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_location_points_sessionId_timestampUtc ON location_points (sessionId, timestampUtc)")
            }
        }

        /**
         * v2 -> v3: creates the first-class `sessions` table, back-fills it from
         * existing location_point groups (existing data survives), and re-creates
         * location_points with a CASCADE foreign-key into sessions.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sessions` (" +
                            "`id` TEXT NOT NULL PRIMARY KEY, " +
                            "`startedAtUtc` INTEGER NOT NULL, " +
                            "`endedAtUtc` INTEGER, " +
                            "`label` TEXT, " +
                            "`vehicle` TEXT, " +
                            "`notes` TEXT, " +
                            "`unitAtCapture` TEXT NOT NULL, " +
                            "`segmentCount` INTEGER NOT NULL, " +
                            "`pointCount` INTEGER NOT NULL, " +
                            "`summaryJson` TEXT)"
                )

                // Back-fill: every existing point group becomes a session.
                db.execSQL(
                    "INSERT INTO `sessions` (`id`, `startedAtUtc`, `endedAtUtc`, `unitAtCapture`, `segmentCount`, `pointCount`) " +
                            "SELECT `sessionId`, MIN(`timestampUtc`), MAX(`timestampUtc`), 'KMH', 1, COUNT(*) " +
                            "FROM `location_points` GROUP BY `sessionId`"
                )

                // Re-create location_points with the FK, preserving all columns.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `location_points_new` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`sessionId` TEXT NOT NULL, " +
                            "`timestampUtc` INTEGER NOT NULL, " +
                            "`elapsedRealtimeNanos` INTEGER NOT NULL, " +
                            "`latitude` REAL NOT NULL, " +
                            "`longitude` REAL NOT NULL, " +
                            "`altitudeMeters` REAL NOT NULL, " +
                            "`horizontalAccuracyMeters` REAL NOT NULL, " +
                            "`gpsSpeedMps` REAL, " +
                            "`calculatedSpeedMps` REAL, " +
                            "`bearingDegrees` REAL, " +
                            "`segmentIndex` INTEGER NOT NULL, " +
                            "`qualityFlags` INTEGER NOT NULL, " +
                            "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO `location_points_new` (" +
                            "`id`, `sessionId`, `timestampUtc`, `elapsedRealtimeNanos`, `latitude`, `longitude`, `altitudeMeters`, " +
                            "`horizontalAccuracyMeters`, `gpsSpeedMps`, `calculatedSpeedMps`, `bearingDegrees`, `segmentIndex`, `qualityFlags`) " +
                            "SELECT `id`, `sessionId`, `timestampUtc`, `elapsedRealtimeNanos`, `latitude`, `longitude`, `altitudeMeters`, " +
                            "`horizontalAccuracyMeters`, `gpsSpeedMps`, `calculatedSpeedMps`, `bearingDegrees`, `segmentIndex`, `qualityFlags` " +
                            "FROM `location_points`"
                )
                db.execSQL("DROP TABLE `location_points`")
                db.execSQL("ALTER TABLE `location_points_new` RENAME TO `location_points`")

                db.execSQL("CREATE INDEX IF NOT EXISTS `index_location_points_sessionId_timestampUtc` ON `location_points` (`sessionId`, `timestampUtc`)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `markers` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`sessionId` TEXT NOT NULL, " +
                            "`timestampUtc` INTEGER NOT NULL, " +
                            "`type` TEXT NOT NULL, " +
                            "`label` TEXT, " +
                            "`latitude` REAL NOT NULL, " +
                            "`longitude` REAL NOT NULL, " +
                            "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_markers_sessionId_timestampUtc ON markers (sessionId, timestampUtc)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}