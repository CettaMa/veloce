package com.example.gpsspeedlogger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.OnConflictStrategy
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: Session)

    @Query("SELECT * FROM sessions ORDER BY startedAtUtc DESC")
    fun observeAll(): Flow<List<Session>>

    @Query("SELECT * FROM sessions ORDER BY startedAtUtc DESC")
    suspend fun getAll(): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    suspend fun getById(sessionId: String): Session?

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    fun observeById(sessionId: String): Flow<Session?>

    @Update
    suspend fun update(session: Session)

    @Query("UPDATE sessions SET label = :label WHERE id = :sessionId")
    suspend fun updateLabel(sessionId: String, label: String?)

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun delete(sessionId: String)

    @Query("DELETE FROM sessions WHERE id IN (:sessionIds)")
    suspend fun deleteAll(sessionIds: Collection<String>)

    @Query("DELETE FROM sessions")
    suspend fun deleteEverything()

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    @Query("SELECT COALESCE(SUM(pointCount), 0) FROM sessions")
    suspend fun totalPoints(): Int

    @Query("SELECT COUNT(DISTINCT id) FROM sessions WHERE summaryJson IS NULL")
    suspend fun countMissingSummary(): Int
}