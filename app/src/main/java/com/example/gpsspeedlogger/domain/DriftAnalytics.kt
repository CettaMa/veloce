package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Sensor drift diagnostics: compares the Doppler stream (gpsSpeedMps, snapshot
 * of ground speed) against the derived Haversine stream (calculatedSpeedMps).
 * Pure over a kept point list; never mutates data.
 */
data class DriftReport(
    val pairedCount: Int,
    val meanBiasMps: Double,        // Doppler - Haversine average
    val rmseMps: Double,
    val maxDivergenceMps: Double,
    val p95DivergenceMps: Double,
    val pearsonCorrelation: Double,
    val meanAbsDivergenceMps: Double,
    /** Divergence (m/s) bucketed by the point's horizontal accuracy. */
    val byAccuracyBuckets: List<AccuracyBucket>,
    /** Time windows where |divergence| exceeds [thresholdMps]. */
    val flaggedWindows: List<DivergenceWindow>
)

data class AccuracyBucket(
    val maxAccuracyMeters: Float,
    val sampleCount: Int,
    val meanAbsDivergenceMps: Double
)

data class DivergenceWindow(
    val startTimestampUtc: Long,
    val endTimestampUtc: Long,
    val peakDivergenceMps: Double
)

object DriftAnalytics {

    /**
     * @param points kept, segment-aware points (filtered or raw — caller decides)
     * @param divergenceThresholdMps window flag threshold
     * @param windowMinSeconds minimum contiguous duration to count as a window
     */
    fun analyze(
        points: List<LocationPoint>,
        divergenceThresholdMps: Double = 8.0,
        windowMinSeconds: Long = 5
    ): DriftReport {
        if (points.isEmpty()) return DriftReport(0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyList(), emptyList())

        val diffs = ArrayList<Double>(points.size)
        var sum = 0.0
        var sumSq = 0.0
        var maxAbs = 0.0

        // Buckets by accuracy (rounded to 10 m band).
        val bucketMap = sortedMapOf<Int, MutableList<Double>>()
        for (p in points) {
            val doppler = p.gpsSpeedMps
            val haversine = p.calculatedSpeedMps
            if (doppler == null || haversine == null) continue
            val d = (doppler - haversine).toDouble()
            diffs.add(d)
            sum += d
            sumSq += d * d
            if (abs(d) > maxAbs) maxAbs = abs(d)

            val band = (p.horizontalAccuracyMeters / 10).toInt()
            bucketMap.getOrPut(band) { mutableListOf() }.add(abs(d))
        }
        if (diffs.isEmpty()) return DriftReport(0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, emptyList(), emptyList())

        val n = diffs.size.toDouble()
        val mean = sum / n
        val meanAbs = diffs.map { abs(it) }.average()
        val rmse = sqrt(sumSq / n)

        val sortedAbs = diffs.map { abs(it) }.sorted()
        val p95 = sortedAbs[(sortedAbs.size * 0.95).toInt().coerceAtMost(sortedAbs.size - 1)]

        // Pearson correlation between Doppler and Calibrated.
        val dopplerVals = ArrayList<Double>()
        val havVals = ArrayList<Double>()
        for (p in points) {
            val d = p.gpsSpeedMps; val h = p.calculatedSpeedMps
            if (d != null && h != null) { dopplerVals.add(d.toDouble()); havVals.add(h.toDouble()) }
        }
        val r = pearson(dopplerVals, havVals)

        val buckets = bucketMap.map { (band, list) ->
            AccuracyBucket(
                maxAccuracyMeters = (band + 1) * 10f,
                sampleCount = list.size,
                meanAbsDivergenceMps = list.average()
            )
        }

        // Flag contiguous windows where divergence exceeds threshold (within segment).
        val windows = mutableListOf<DivergenceWindow>()
        var winStart: LocationPoint? = null
        var winPeak = 0.0
        var winCount = 0L
        var prev: LocationPoint? = null
        for (p in points) {
            val d = (p.gpsSpeedMps?.minus(p.calculatedSpeedMps ?: 0f) ?: 0f).toDouble()
            val flagged = abs(d) > divergenceThresholdMps
            if (flagged && (winStart == null || prev == null || p.segmentIndex != prev.segmentIndex)) {
                winStart = p
                winPeak = abs(d)
                winCount = 1L
            } else if (flagged && winStart != null) {
                if (abs(d) > winPeak) winPeak = abs(d)
                winCount += 1L
            } else if (winStart != null) {
                val durSec = (prev?.timestampUtc?.minus(winStart.timestampUtc) ?: 0) / 1000
                if (durSec >= windowMinSeconds) {
                    windows.add(DivergenceWindow(winStart.timestampUtc, prev?.timestampUtc ?: winStart.timestampUtc, winPeak))
                }
                winStart = null
                winCount = 0L
                winPeak = 0.0
            }
            prev = p
        }
        if (winStart != null) {
            val durSec = (prev?.timestampUtc?.minus(winStart.timestampUtc) ?: 0) / 1000
            if (durSec >= windowMinSeconds) {
                windows.add(DivergenceWindow(winStart.timestampUtc, prev?.timestampUtc ?: winStart.timestampUtc, winPeak))
            }
        }

        return DriftReport(
            pairedCount = diffs.size,
            meanBiasMps = mean,
            rmseMps = rmse,
            maxDivergenceMps = maxAbs,
            p95DivergenceMps = p95,
            pearsonCorrelation = r,
            meanAbsDivergenceMps = meanAbs,
            byAccuracyBuckets = buckets,
            flaggedWindows = windows
        )
    }

    private fun pearson(x: List<Double>, y: List<Double>): Double {
        val n = x.size
        if (n < 2) return 1.0
        val mx = x.average(); val my = y.average()
        var num = 0.0; var dx2 = 0.0; var dy2 = 0.0
        for (i in 0 until n) {
            val dx = x[i] - mx; val dy = y[i] - my
            num += dx * dy; dx2 += dx * dx; dy2 += dy * dy
        }
        if (dx2 == 0.0 || dy2 == 0.0) return 1.0
        return (num / sqrt(dx2 * dy2)).coerceIn(-1.0, 1.0)
    }
}