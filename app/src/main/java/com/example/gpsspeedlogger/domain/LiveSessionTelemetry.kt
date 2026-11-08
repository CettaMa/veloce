package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.utils.LocationUtils
import java.util.ArrayDeque

/**
 * Phase of the live acceleration (0–100 / etc.) sprint readout.
 */
enum class SprintPhase {
    /** No standing-start in the current segment window — not sprinting. */
    STANDBY,
    /** Accelerating from a detected standstill toward the target. */
    RUNNING,
    /** Target speed already reached this run. */
    REACHED
}

/**
 * Result of the live sprint detector: the phase plus (when RUNNING/REACHED)
 * the elapsed seconds since the standstill that launched the run.
 */
data class LiveSprint(
    val phase: SprintPhase,
    val elapsedSeconds: Double?
)

/** The numeric accumulators the cockpit deck renders (unit-independent). */
data class LiveCockpitNumbers(
    val distanceMeters: Double = 0.0,
    val maxSpeedMps: Float? = null,
    val avgOverallMps: Float? = null,
    val avgMovingMps: Float? = null,
    val elevationMeters: Double? = null,
    val minElevationMeters: Double? = null,
    val maxElevationMeters: Double? = null,
    val recordingElapsedSeconds: Long = 0L,
    val pointCount: Int = 0,
    /** Doppler speed over the trailing [windowSeconds], for the sparkline. */
    val sparkline: List<Float> = emptyList(),
    val sprint: LiveSprint = LiveSprint(SprintPhase.STANDBY, null)
)

/**
 * Incremental, single-consumer live telemetry accumulator for the cockpit
 * deck and the foreground notification. Fed one built [LocationPoint] at a
 * time by the location service; mirrors [SessionAnalytics] but computed only
 * over the live prefix of the current recording.
 *
 * Ground rules (same as the batch analytics):
 *  - Δt is monotonic [LocationPoint.elapsedRealtimeNanos]; non-positive Δt is skipped.
 *  - Distance, time, and averages never accumulate across a segment boundary
 *    ([previousInSegment] == null when the point opens a new segment).
 *  - Averages are time-weighted (sum(speed·dt) / sum(dt)), not sample-weighted,
 *    so an uneven sample interval cannot distort the readout.
 *  - Live peak speed is accuracy- and plausibility-gated (implausible /
 *    low-accuracy fixes are excluded from the max, mirroring the batch KPI).
 *
 * Pure: no clock reads, no Android deps — unit-testable.
 */
class LiveSessionTelemetry(
    private val windowSeconds: Long = 60L,
    private val movingSpeedKmh: Float = 1.5f
) {
    private data class Sample(val realNs: Long, val speedMps: Float)

    private val window = ArrayDeque<Sample>()
    private val windowNs = windowSeconds * 1_000_000_000L

    private var pointCount = 0
    private var totalTimeMs = 0L
    private var sumSpeedTime = 0.0
    private var movingTimeMs = 0L
    private var sumMovingSpeedTime = 0.0
    private var totalDistance = 0.0
    private var maxSpeed = 0f
    private var lastElevation: Double? = null
    private var minElevation = Double.MAX_VALUE
    private var maxElevation = -Double.MAX_VALUE

    /** Feed one built point. [previousInSegment] is null at a segment start. */
    fun onFix(point: LocationPoint, previousInSegment: LocationPoint?) {
        pointCount++

        if (previousInSegment != null && previousInSegment.segmentIndex == point.segmentIndex) {
            val dtMs = (point.elapsedRealtimeNanos - previousInSegment.elapsedRealtimeNanos) / 1_000_000L
            if (dtMs > 0) {
                totalTimeMs += dtMs
                totalDistance += LocationUtils.calculateHaversineDistance(
                    previousInSegment.latitude, previousInSegment.longitude,
                    point.latitude, point.longitude
                )
                val speed = effectiveSpeed(point)
                sumSpeedTime += speed * dtMs
                if (speed * 3.6f > movingSpeedKmh) {
                    movingTimeMs += dtMs
                    sumMovingSpeedTime += speed * dtMs
                }
            }
        } else {
            // New segment: clear the window so the sprint/sparkline never blend
            // across a pause or gap break.
            window.clear()
        }

        val speed = effectiveSpeed(point)
        if (window.isNotEmpty() && point.elapsedRealtimeNanos < window.last.realNs) {
            // Out-of-order guard (should not happen in a serial pipeline).
            window.clear()
        }
        window.addLast(Sample(point.elapsedRealtimeNanos, speed))
        trimWindow(point.elapsedRealtimeNanos)
        trimAbsurdEntries()

        val gated = !QualityFlags.has(point.qualityFlags, QualityFlags.IMPLAUSIBLE_SPEED) &&
                !QualityFlags.has(point.qualityFlags, QualityFlags.LOW_ACCURACY)
        if (gated && speed > maxSpeed) maxSpeed = speed

        point.altitudeMeters.let { alt ->
            lastElevation = alt
            if (alt < minElevation) minElevation = alt
            if (alt > maxElevation) maxElevation = alt
        }
    }

    /** Reset all accumulators (called on a fresh START / full stop). */
    fun reset() {
        window.clear()
        pointCount = 0
        totalTimeMs = 0L
        sumSpeedTime = 0.0
        movingTimeMs = 0L
        sumMovingSpeedTime = 0.0
        totalDistance = 0.0
        maxSpeed = 0f
        lastElevation = null
        minElevation = Double.MAX_VALUE
        maxElevation = -Double.MAX_VALUE
    }

    fun snapshot(): LiveCockpitNumbers = LiveCockpitNumbers(
        distanceMeters = totalDistance,
        maxSpeedMps = if (maxSpeed > 0f) maxSpeed else null,
        avgOverallMps = if (totalTimeMs > 0) (sumSpeedTime / totalTimeMs).toFloat() else null,
        avgMovingMps = if (movingTimeMs > 0) (sumMovingSpeedTime / movingTimeMs).toFloat() else null,
        elevationMeters = lastElevation,
        minElevationMeters = if (minElevation != Double.MAX_VALUE) minElevation else null,
        maxElevationMeters = if (maxElevation != -Double.MAX_VALUE) maxElevation else null,
        recordingElapsedSeconds = totalTimeMs / 1000L,
        pointCount = pointCount,
        sparkline = window.map { it.speedMps },
        sprint = computeLiveSprint(window.toList(), SPRINT_TARGET_KMH)
    )

    private fun effectiveSpeed(point: LocationPoint): Float = point.gpsSpeedMps ?: point.calculatedSpeedMps ?: 0f

    private fun trimWindow(nowNs: Long) {
        while (window.size > 1 && window.first.realNs < nowNs - windowNs) window.removeFirst()
    }

    /** Drop absurd Doppler outliers from the window (plausibility ceiling). */
    private fun trimAbsurdEntries() {
        val ceiling = 400f / 3.6f
        while (window.isNotEmpty() && window.first.speedMps > ceiling) window.removeFirst()
    }

    companion object {
        /** Live sprint target: the deck shows a 0–100 km/h timer. */
        private const val SPRINT_TARGET_KMH = 100.0
        private const val STANDSTILL_MPS = 0.55f    // ~2 km/h
        private const val LAUNCH_MPS = 0.7f          // a little above standstill

        /**
         * Pure live sprint detection over the in-segment trailing window.
         * Finds the most recent standstill → launch and reports the elapsed
         * time since it, or STANDBY when the current window has no such run.
         */
        private fun computeLiveSprint(samples: List<Sample>, targetKmh: Double): LiveSprint
            = computeLiveSprint(samples.map { it.speedMps.toDouble() }, samples.map { it.realNs }, targetKmh)

        /**
         * Pure, exposed for tests: [speeds] and [realNs] are parallel,
         * ascending by real time, within a single segment.
         */
        fun computeLiveSprint(speeds: List<Double>, realNs: List<Long>, targetKmh: Double): LiveSprint {
            val targetMps = targetKmh / 3.6
            if (speeds.size < 2) return LiveSprint(SprintPhase.STANDBY, null)

            // Find the most recent launch: last segment of the array where we
            // go from standstill to moving and keep rising.
            var launchIdx = -1
            var i = 0
            while (i < speeds.size) {
                if (speeds[i] <= STANDSTILL_MPS) {
                    // Consume the stationary run, then look for the first
                    // sample that has started moving.
                    var j = i
                    while (j < speeds.size && speeds[j] <= LAUNCH_MPS) j++
                    if (j < speeds.size && j + 1 < speeds.size) {
                        launchIdx = j
                    }
                    i = j
                } else {
                    i++
                }
            }

            if (launchIdx < 0) return LiveSprint(SprintPhase.STANDBY, null)

            val launchNs = realNs[launchIdx]
            val nowNs = realNs.last()
            val elapsed = (nowNs - launchNs).coerceAtLeast(0L) / 1_000_000_000.0
            val current = speeds.last()
            val phase = if (current >= targetMps) SprintPhase.REACHED else SprintPhase.RUNNING
            return LiveSprint(phase, elapsed)
        }
    }
}