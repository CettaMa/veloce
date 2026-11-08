package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint

/** A single completed lap between two LAP markers. */
data class Lap(
    val startTimestampUtc: Long,
    val endTimestampUtc: Long,
    val durationSeconds: Double,
    val distanceMeters: Double,
    val maxSpeedMps: Float,
    val avgSpeedMps: Float,
    /** Sector index this lap represents (0-based; theoretical-best uses these). */
    val sector: Int = 0
)

data class LapAnalysis(
    val laps: List<Lap>,
    val bestLapSeconds: Double?,
    val bestLapSector: Int?,
    /** Theoretical best = best sector time, if at least 2 sectors.). */
    val theoreticalBestSeconds: Double?,
    val lapCount: Int
) {
    val overallBestLapSeconds: Double?
        get() = laps.minOfOrNull { it.durationSeconds }
}

/**
 * Pure lap derivation from a point list and LAP markers. Each lap runs from one
 * LAP marker timestamp to the next, summed only within segments (a pause never
 * inflates a lap). A lap needs at least 2 points.
 */
object LapAnalyzer {

    fun analyze(
        points: List<LocationPoint>,
        lapTimestampsUtc: List<Long>
    ): LapAnalysis {
        if (lapTimestampsUtc.size < 2 || points.size < 2) {
            return LapAnalysis(emptyList(), null, null, null, 0)
        }
        val sorted = lapTimestampsUtc.sorted()

        val laps = ArrayList<Lap>(sorted.size - 1)
        for (i in 0 until sorted.size - 1) {
            val startTs = sorted[i]
            val endTs = sorted[i + 1]
            val slice = points.filter { it.timestampUtc in startTs..endTs }
            if (slice.size < 2) continue

            // Only accumulate within-segment deltas.
            var dist = 0.0
            var maxSpd = 0f
            var timeMs = 0L
            var prev: LocationPoint? = null
            for (pt in slice) {
                val p = prev
                if (p != null && p.segmentIndex == pt.segmentIndex) {
                    dist += com.example.gpsspeedlogger.utils.LocationUtils.calculateHaversineDistance(
                        p.latitude, p.longitude, pt.latitude, pt.longitude
                    )
                    val dtNs = pt.elapsedRealtimeNanos - p.elapsedRealtimeNanos
                    if (dtNs > 0) timeMs += dtNs / 1_000_000L
                }
                (pt.gpsSpeedMps ?: 0f).let { if (it > maxSpd) maxSpd = it }
                prev = pt
            }
            val durationSec = timeMs / 1000.0
            if (durationSec <= 0) continue
            laps.add(
                Lap(
                    startTimestampUtc = startTs,
                    endTimestampUtc = endTs,
                    durationSeconds = durationSec,
                    distanceMeters = dist,
                    maxSpeedMps = maxSpd,
                    avgSpeedMps = if (durationSec > 0) (dist / durationSec).toFloat() else 0f,
                    sector = i
                )
            )
        }

        val best = laps.minByOrNull { it.durationSeconds }
        val theoretical = if (laps.size >= 2) laps.map { it.durationSeconds }.minOrNull() else null
        return LapAnalysis(
            laps = laps,
            bestLapSeconds = best?.durationSeconds,
            bestLapSector = best?.sector,
            theoreticalBestSeconds = theoretical,
            lapCount = laps.size
        )
    }
}