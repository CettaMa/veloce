package com.example.gpsspeedlogger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "location_points",
    indices = [Index(value = ["sessionId", "timestampUtc"])],
    foreignKeys = [
        ForeignKey(
            entity = Session::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class LocationPoint(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: String,
    /** Fix time (GPS epoch millis) — used for display, sorting, export. */
    val timestampUtc: Long,
    /** Monotonic clock at fix time — used for every Δt computation. */
    val elapsedRealtimeNanos: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val horizontalAccuracyMeters: Float,
    val gpsSpeedMps: Float?,
    val calculatedSpeedMps: Float?,
    val bearingDegrees: Float?,
    /** In-segment ordinal; increments on resume and on gaps > SEGMENT_BREAK_SECONDS. */
    val segmentIndex: Int = 0,
    /** QualityFlags bitmask stamped at ingest; never removes the point. */
    val qualityFlags: Int = 0
)
