package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** A detected acceleration, braking, or standing-distance performance run. */
data class PerformanceRun(
    val type: RunType,
    val startIndex: Int,
    val endIndex: Int,
    /** From speed threshold (m/s) at [startIndex]. */
    val startSpeedMps: Double,
    /** To speed threshold (m/s) at [endIndex]. */
    val endSpeedMps: Double,
    /** Elapsed time (s); sub-sample-interval precision via interpolation. */
    val durationSeconds: Double,
    /** Distance covered during the run (m). */
    val distanceMeters: Double,
    /** Peak magnitude (accel g, decel g, or trap speed). */
    val peak: Double,
    /** 0..1 confidence from fix accuracy + sample density. */
    val confidence: Float,
    /** Human label, e.g. "0–100 km/h". */
    val label: String? = null,
    /** True when the target was crossed between samples (interpolated). */
    val interpolated: Boolean = false
)

enum class RunType { ACCELERATION, BRAKING, STANDING_DISTANCE }

/** The speed/accel targets the instrument tracks. */
data class AccelTarget(val fromKmh: Double, val toKmh: Double, val label: String)

/** Standing-distance targets. */
data class DistanceTarget(val meters: Double, val label: String)

/**
 * Pure, segment-aware performance detection over a filtered point list.
 *
 * All detection is within a single segment — it never bridges a pause/gap —
 * and it reports an honest confidence figure derived from sample density and
 * fix accuracy (a 1 Hz GPS cannot truthfully claim ±0.01 s).
 */
object PerformanceRuns {

    val ACCEL_TARGETS = listOf(
        AccelTarget(0.0, 100.0, "0–100 km/h"),
        AccelTarget(0.0, 60.0, "0–60 mph"),
        AccelTarget(0.0, 200.0, "0–200 km/h"),
        AccelTarget(60.0, 130.0, "60–130 mph"),
        AccelTarget(100.0, 200.0, "100–200 km/h")
    )

    val BRAKE_TARGETS = listOf(
        AccelTarget(100.0, 0.0, "100–0 km/h"),
        AccelTarget(60.0, 0.0, "60–0 mph")
    )

    val DISTANCE_TARGETS = listOf(
        DistanceTarget(402.336, "1/8 mi"),   // 1/8 mi = 402.336 m
        DistanceTarget(402.336, "1/4 mi"),        // 1/4 mi
        DistanceTarget(400.0, "400 m"),
        DistanceTarget(1000.0, "1000 m")
    )

    private const val STATIONARY_SPEED_MPS = 2.0 / 3.6  // < 2 km/h = baseline
    private const val BASELINE_HOLD_SECONDS = 1.0

    /** Detect all acceleration runs to [targets]. */
    fun detectAccelerations(
        points: List<LocationPoint>,
        targets: List<AccelTarget> = ACCEL_TARGETS
    ): List<PerformanceRun> {
        if (points.size < 3) return emptyList()
        val filtered = TrackFilter.filter(points, FilterConfig()).kept

        val result = mutableListOf<PerformanceRun>()
        for (target in targets) {
            detectSpan(filtered, target.fromKmh, target.toKmh, RunType.ACCELERATION, target.label)
                ?.let { result += it }
        }
        return result.sortedBy { it.startIndex }
    }

    /** Detect braking runs (from→to where to < from). */
    fun detectBraking(
        points: List<LocationPoint>,
        targets: List<AccelTarget> = BRAKE_TARGETS
    ): List<PerformanceRun> {
        if (points.size < 3) return emptyList()
        val filtered = TrackFilter.filter(points, FilterConfig()).kept
        val result = mutableListOf<PerformanceRun>()
        for (target in targets) {
            detectSpan(filtered, target.fromKmh, target.toKmh, RunType.BRAKING, target.label)
                ?.let { result += it }
        }
        return result.sortedBy { it.startIndex }
    }

    /** Detect standing-distance runs (from stationary, elapsed time to each distance). */
    fun detectStandingDistance(
        points: List<LocationPoint>,
        targets: List<DistanceTarget> = DISTANCE_TARGETS
    ): List<PerformanceRun> {
        if (points.size < 3) return emptyList()
        val filtered = TrackFilter.filter(points, FilterConfig()).kept

        // Cumulative distance within the (single) segment; find launch index.
        val result = mutableListOf<PerformanceRun>()
        var segStart = 0
        var i = 0
        while (i < filtered.size) {
            if (i + 1 >= filtered.size || filtered[i].segmentIndex != filtered[i + 1].segmentIndex) {
                // Process segment [segStart..i]
                val launch = findLaunchIndex(filtered, segStart, i)
                if (launch >= 0) {
                    for (t in targets) {
                        val run = detectDistanceTo(filtered, launch, i, t.meters)
                        if (run != null) result += run.copy(label = t.label)
                    }
                }
                segStart = i + 1
            }
            i++
        }
        return result
    }

    // ---- internals ------------------------------------------------------------

    private fun detectSpan(
        pts: List<LocationPoint>,
        fromKmh: Double,
        toKmh: Double,
        type: RunType,
        label: String?
    ): PerformanceRun? {
        val fromMps = fromKmh / 3.6
        val toMps = toKmh / 3.6
        val accelerating = fromMps < toMps

        // For accel runs, require a stationary baseline first.
        var segStart = 0
        var i = 0
        while (i < pts.size) {
            if (i + 1 >= pts.size || pts[i].segmentIndex != pts[i + 1].segmentIndex) {
                val span = detectSpanIn(pts, segStart, i, fromMps, toMps, type, accelerating, label)
                if (span != null) return span
                segStart = i + 1
            }
            i++
        }
        return null
    }

    private fun detectSpanIn(
        pts: List<LocationPoint>,
        start: Int,
        end: Int,
        fromMps: Double,
        toMps: Double,
        type: RunType,
        accelerating: Boolean,
        label: String?
    ): PerformanceRun? {
        // Locate the first sample around fromMps, then find where toMps is crossed.
        val fromIdx = pts.indices.firstOrNull { idx ->
            idx in start..end && speed(pts[idx]) >= fromMps
        } ?: return null

        if (accelerating) {
            // Require a genuine standing/rolling start. For 0-km/h targets the
            // start point itself is stationary; for rolling starts there must
            // be a preceding slower point within the segment.
            val fromSpeed = speed(pts[fromIdx])
            val hasBaseline = if (fromMps <= STATIONARY_SPEED_MPS) {
                fromSpeed <= STATIONARY_SPEED_MPS
            } else {
                (start until fromIdx).any { idx ->
                    speed(pts[idx]) <= fromMps - (fromMps * 0.5) &&
                            (fromIdx - idx) >= (BASELINE_HOLD_SECONDS * 2)
                }
            }
            if (!hasBaseline) return null
        }

        // Find where toMps is first reached (or interpolate).
        var resolution: Pair<Int, Double>? = null
        for (idx in fromIdx..end) {
            val v = speed(pts[idx])
            if (accelerating && v >= toMps) {
                // Interpolate between idx-1 and idx for sub-sample time.
                val prevV = if (idx > 0) speed(pts[idx - 1]) else v
                val t = interpolateCrossing(prevV, v, toMps)
                resolution = idx to t
                break
            } else if (!accelerating && v <= toMps) {
                val prevV = if (idx > 0) speed(pts[idx - 1]) else v
                val t = interpolateCrossing(prevV, v, toMps)
                resolution = idx to t
                break
            }
        }
        val endIdx = resolution?.first ?: end
        val interp = resolution?.second ?: 0.0

        // Distance traveled and duration.
        val dist = (fromIdx + 1..endIdx).sumOf { idx ->
            com.example.gpsspeedlogger.utils.LocationUtils.calculateHaversineDistance(
                pts[idx - 1].latitude, pts[idx - 1].longitude,
                pts[idx].latitude, pts[idx].longitude
            )
        }
        val durBase = elapsedSeconds(pts[fromIdx], pts[endIdx])
        val dur = durBase + interp

        // Confidence from sample density and accuracy (1 Hz -> ~0.6).
        val avgAccuracy = (fromIdx..endIdx).map { pts[it].horizontalAccuracyMeters }.average()
        val density = 1.0 / (elapsedSeconds(pts[fromIdx], pts[endIdx]).coerceAtLeast(0.1))
        val confidence = (density.coerceAtMost(5.0) / 5.0 * 0.5 + (1.0 - (avgAccuracy / 40.0).coerceAtMost(1.0)) * 0.5)
            .coerceIn(0.0, 1.0).toFloat()

        val peak = if (type == RunType.ACCELERATION) peakAccelG(pts, fromIdx, endIdx)
        else if (type == RunType.BRAKING) peakDecelG(pts, fromIdx, endIdx)
        else 0.0

        return PerformanceRun(
            type = type,
            startIndex = fromIdx,
            endIndex = endIdx,
            startSpeedMps = fromMps,
            endSpeedMps = toMps,
            durationSeconds = dur,
            distanceMeters = dist,
            peak = peak,
            confidence = confidence,
            label = label,
            interpolated = resolution != null
        )
    }

    private fun detectDistanceTo(
        pts: List<LocationPoint>,
        launch: Int,
        end: Int,
        targetMeters: Double
    ): PerformanceRun? {
        var cum = 0.0
        var i = launch
        while (i < end) {
            cum += com.example.gpsspeedlogger.utils.LocationUtils.calculateHaversineDistance(
                pts[i].latitude, pts[i].longitude,
                pts[i + 1].latitude, pts[i + 1].longitude
            )
            if (cum >= targetMeters) {
                val speedAt = speed(pts[i + 1]) * 3.6 // trap speed km/h
                return PerformanceRun(
                    type = RunType.STANDING_DISTANCE,
                    startIndex = launch,
                    endIndex = i + 1,
                    startSpeedMps = 0.0,
                    endSpeedMps = speedAt / 3.6,
                    durationSeconds = elapsedSeconds(pts[launch], pts[i + 1]),
                    distanceMeters = cum.coerceAtMost(targetMeters),
                    peak = speedAt,
                    confidence = 0.6f,
                    interpolated = false
                )
            }
            i++
        }
        return null
    }

    private fun findLaunchIndex(pts: List<LocationPoint>, start: Int, end: Int): Int {
        for (idx in start..end) {
            val stationary = speed(pts[idx]) <= STATIONARY_SPEED_MPS
            // launch when we've been stationary and then move away
            if (!stationary && idx > start) {
                val wasStationary = speed(pts[idx - 1]) <= STATIONARY_SPEED_MPS
                if (wasStationary) return idx
            }
        }
        return -1
    }

    private fun speed(p: LocationPoint): Double = (p.gpsSpeedMps ?: p.calculatedSpeedMps ?: 0f).toDouble()

    private fun elapsedSeconds(a: LocationPoint, b: LocationPoint): Double =
        (b.elapsedRealtimeNanos - a.elapsedRealtimeNanos).coerceAtLeast(0L) / 1_000_000_000.0

    /** Fraction (0..1) into the v_from->v_to interval where target is crossed. */
    private fun interpolateCrossing(vFrom: Double, vTo: Double, target: Double): Double {
        if (vTo == vFrom) return 0.0
        return ((target - vFrom) / (vTo - vFrom))
    }

    private fun peakAccelG(pts: List<LocationPoint>, a: Int, b: Int): Double {
        var peak = 0.0
        for (idx in (a + 1)..b) {
            val dur = (pts[idx].elapsedRealtimeNanos - pts[idx - 1].elapsedRealtimeNanos) / 1e9
            if (dur <= 0) continue
            val accel = (speed(pts[idx]) - speed(pts[idx - 1])) / dur / 9.81
            if (accel > peak) peak = accel
        }
        return peak
    }

    private fun peakDecelG(pts: List<LocationPoint>, a: Int, b: Int): Double {
        var peak = 0.0
        for (idx in (a + 1)..b) {
            val dur = (pts[idx].elapsedRealtimeNanos - pts[idx - 1].elapsedRealtimeNanos) / 1e9
            if (dur <= 0) continue
            val decel = (speed(pts[idx - 1]) - speed(pts[idx])) / dur / 9.81
            if (decel > peak) peak = decel
        }
        return peak
    }
}