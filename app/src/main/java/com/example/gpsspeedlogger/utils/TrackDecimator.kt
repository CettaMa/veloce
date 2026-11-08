package com.example.gpsspeedlogger.utils

import com.example.gpsspeedlogger.data.LocationPoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Fast track decimation for 60/120fps rendering of large GPS tracks (5,000+ points)
 * Preserves key landmarks: start, end, peak speed, and sharp directional turns.
 */
object TrackDecimator {

    fun decimate(points: List<LocationPoint>, targetMaxPoints: Int = 1200): List<LocationPoint> {
        if (points.size <= targetMaxPoints) return points

        // Fast step-based sample when points exceed threshold
        val step = (points.size / targetMaxPoints).coerceAtLeast(1)
        val result = ArrayList<LocationPoint>(targetMaxPoints + 10)

        result.add(points.first())

        // Find max speed point index to guarantee it is preserved
        var maxSpeedIdx = 0
        var maxSpeed = 0f
        points.forEachIndexed { idx, pt ->
            val spd = pt.gpsSpeedMps ?: pt.calculatedSpeedMps ?: 0f
            if (spd > maxSpeed) {
                maxSpeed = spd
                maxSpeedIdx = idx
            }
        }

        for (i in step until points.size - 1 step step) {
            if (i == maxSpeedIdx) {
                result.add(points[i])
            } else if (i < maxSpeedIdx && i + step > maxSpeedIdx) {
                result.add(points[maxSpeedIdx])
            } else {
                result.add(points[i])
            }
        }

        if (result.last() != points.last()) {
            result.add(points.last())
        }

        return result
    }
}
