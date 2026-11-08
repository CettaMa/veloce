package com.example.gpsspeedlogger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MarkerDao {
    @Insert
    suspend fun insert(marker: Marker): Long

    @Query("SELECT * FROM markers WHERE sessionId = :sessionId ORDER BY timestampUtc ASC")
    fun observeForSession(sessionId: String): Flow<List<Marker>>

    @Query("SELECT * FROM markers WHERE sessionId = :sessionId ORDER BY timestampUtc ASC")
    suspend fun getForSession(sessionId: String): List<Marker>

    @Query("DELETE FROM markers WHERE sessionId = :sessionId")
    suspend fun deleteForSession(sessionId: String)
}