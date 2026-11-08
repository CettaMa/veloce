package com.example.gpsspeedlogger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationPointDao {
    @Insert
    suspend fun insert(point: LocationPoint)

    @Insert
    suspend fun insertAll(points: List<LocationPoint>)

    @Upsert
    suspend fun upsertAll(points: List<LocationPoint>)

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestampUtc ASC")
    fun getPointsForSession(sessionId: String): Flow<List<LocationPoint>>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestampUtc ASC")
    suspend fun getPointsForSessionSync(sessionId: String): List<LocationPoint>

    @Query("SELECT * FROM location_points ORDER BY timestampUtc DESC LIMIT 1")
    fun getLastPoint(): Flow<LocationPoint?>

    @Query("SELECT * FROM location_points WHERE sessionId = :sessionId ORDER BY timestampUtc DESC LIMIT 1")
    suspend fun getLastPointForSessionSync(sessionId: String): LocationPoint?

    @Query("SELECT COUNT(*) FROM location_points WHERE sessionId = :sessionId")
    fun getPointCountForSession(sessionId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM location_points WHERE sessionId = :sessionId")
    suspend fun getPointCountForSessionSync(sessionId: String): Int

    @Query("SELECT DISTINCT sessionId FROM location_points GROUP BY sessionId ORDER BY MAX(timestampUtc) DESC")
    fun getAllSessionIds(): Flow<List<String>>

    @Query("SELECT MIN(timestampUtc) FROM location_points WHERE sessionId = :sessionId")
    fun getSessionStartTime(sessionId: String): Flow<Long?>

    @Query("DELETE FROM location_points WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Transaction
    @Query("DELETE FROM location_points WHERE sessionId IN (:sessionIds)")
    suspend fun deleteSessions(sessionIds: Collection<String>)

    /** Downsampled read for chart rendering (every Nth point by rowid). */
    @Query(
        "SELECT * FROM location_points " +
                "WHERE sessionId = :sessionId " +
                "AND (id % :modulo = 0 OR id = (SELECT MAX(id) FROM location_points WHERE sessionId = :sessionId)) " +
                "ORDER BY timestampUtc ASC"
    )
    suspend fun getPointsForSessionDownsampled(sessionId: String, modulo: Int): List<LocationPoint>
}
