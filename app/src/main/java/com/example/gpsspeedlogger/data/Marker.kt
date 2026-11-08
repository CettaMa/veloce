package com.example.gpsspeedlogger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MarkerType { LAP, WAYPOINT, PAUSE_BOUNDARY, LANDMARK }

@Entity(
    tableName = "markers",
    foreignKeys = [
        ForeignKey(
            entity = Session::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId", "timestampUtc"])]
)
data class Marker(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val timestampUtc: Long,
    val type: MarkerType,
    val label: String? = null,
    val latitude: Double,
    val longitude: Double
)