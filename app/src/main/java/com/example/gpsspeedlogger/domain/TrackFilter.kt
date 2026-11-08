package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import kotlinx.serialization.Serializable

/**
 * Bitmask flags stamped onto every raw point at ingest time. Flags never
 * remove data — they only annotate it. Filtering is derived and must always
 * be disclosed in the UI with the excluded count and active thresholds.
 */
object QualityFlags {
    /** Horizontal accuracy above [FilterConfig.maxAccuracyMeters]. */
    const val LOW_ACCURACY = 1

    /** Implied speed above [FilterConfig.maxPlausibleMps] (default 400 km/h). */
    const val IMPLAUSIBLE_SPEED = 2

    /** Displacement since the previous fix is below the accuracy radius (jitter while stationary). */
    const val JITTER = 4

    /** Fix carried no Doppler (hardware) speed. */
    const val NO_DOPPLER = 8

    fun has(flags: Int, flag: Int): Boolean = (flags and flag) != 0
}

/**
 * Thresholds governing quality flags and the derived (never destructive) filter.
 */
@Serializable
data class FilterConfig(
    val maxAccuracyMeters: Float = 25f,
    val maxPlausibleMps: Float = 400f / 3.6f,
    val minDisplacementFactor: Float = 0.5f
)

/**
 * Pure, geometry-only flag computation. Used by the service at ingest time and
 * by tests; identical inputs always produce identical flags.
 */
object TrackFilter {

    /**
     * Compute the quality-flag bitmask for [point] given the previous point in
     * the same segment (null at segment start). Pure: no DB, no clock reads.
     */
    fun computeQualityFlags(
        point: LocationPoint,
        previousInSegment: LocationPoint?,
        config: FilterConfig
    ): Int {
        var flags = 0

        if (point.horizontalAccuracyMeters > config.maxAccuracyMeters) {
            flags = flags or QualityFlags.LOW_ACCURACY
        }

        val speed = point.gpsSpeedMps
        if (speed == null) {
            flags = flags or QualityFlags.NO_DOPPLER
        } else if (speed > config.maxPlausibleMps) {
            flags = flags or QualityFlags.IMPLAUSIBLE_SPEED
        }

        // Implied speed from the calculated stream is also plausibility-gated.
        point.calculatedSpeedMps?.let { calc ->
            if (calc > config.maxPlausibleMps) {
                flags = flags or QualityFlags.IMPLAUSIBLE_SPEED
            }
        }

        if (previousInSegment != null) {
            val displacement = com.example.gpsspeedlogger.utils.LocationUtils
                .calculateHaversineDistance(
                    previousInSegment.latitude, previousInSegment.longitude,
                    point.latitude, point.longitude
                )
            if (displacement < point.horizontalAccuracyMeters * config.minDisplacementFactor) {
                flags = flags or QualityFlags.JITTER
            }
        }

        return flags
    }

    data class FilterResult(
        val kept: List<LocationPoint>,
        val totalPointCount: Int,
        val excludedPointCount: Int
    )

    /**
     * Derived view of the track: drops points whose stored flags violate the
     * config. Never mutates or deletes stored data.
     */
    fun filter(points: List<LocationPoint>, config: FilterConfig): FilterResult {
        if (points.isEmpty()) return FilterResult(emptyList(), 0, 0)

        val kept = ArrayList<LocationPoint>(points.size)
        var excluded = 0
        for (p in points) {
            val f = p.qualityFlags
            val bad = QualityFlags.has(f, QualityFlags.LOW_ACCURACY) ||
                    QualityFlags.has(f, QualityFlags.IMPLAUSIBLE_SPEED) ||
                    QualityFlags.has(f, QualityFlags.JITTER)
            if (bad) excluded++ else kept.add(p)
        }
        return FilterResult(kept, points.size, excluded)
    }
}