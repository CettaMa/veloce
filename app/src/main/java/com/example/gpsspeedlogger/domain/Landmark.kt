package com.example.gpsspeedlogger.domain

import kotlinx.serialization.Serializable

/**
 * A target landmark geographic checkpoint. When recording, if a fix falls within [radiusMeters],
 * a landmark passage is triggered and tagged as a [com.example.gpsspeedlogger.data.Marker] of type LANDMARK.
 */
@Serializable
data class Landmark(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 25f
)
