package com.example.gpsspeedlogger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey
    val id: String,
    val startedAtUtc: Long,
    val endedAtUtc: Long? = null,
    val label: String? = null,
    val vehicle: String? = null,
    val notes: String? = null,
    val unitAtCapture: String = "KMH",
    val segmentCount: Int = 0,
    val pointCount: Int = 0,
    /** Serialized SessionAnalytics (established on stop; recomputed lazily if null). */
    val summaryJson: String? = null
)