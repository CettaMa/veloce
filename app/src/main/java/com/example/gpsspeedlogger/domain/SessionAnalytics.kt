package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.utils.LocationUtils
import com.example.gpsspeedlogger.utils.SpeedUnit
import kotlinx.serialization.Serializable
import kotlin.math.max

/** Speed-zone id; UI maps ids to theme colors (Color Role Exclusivity rule). */
@Serializable
enum class SpeedBracketId { B0_20, B20_50, B50_80, B80_PLUS }

@Serializable
data class SpeedBracket(
    val id: SpeedBracketId,
    /** Bracket label rendered in the user's selected unit. */
    val label: String,
    /** Fraction (0..1) of tracked time inside the bracket. */
    val percentage: Float,
    val seconds: Long
)

/** Elevation source actually used by an analytics run. */
@Serializable
enum class ElevationSource { BAROMETRIC, GPS }

@Serializable
data class SessionAnalytics(
    val maxGpsMps: Float = 0f,
    val maxCalcMps: Float = 0f,
    /** Highest speed held for >= 3 consecutive seconds (accuracy-gated). */
    val maxSustainedMps: Float = 0f,
    val avgOverallMps: Float = 0f,
    val avgMovingMps: Float = 0f,
    val avgCalcMps: Float = 0f,
    val totalDistanceMeters: Double = 0.0,
    val totalDurationSeconds: Long = 0L,
    val movingDurationSeconds: Long = 0L,
    val idleDurationSeconds: Long = 0L,
    val minAltitudeMeters: Double? = null,
    val maxAltitudeMeters: Double? = null,
    val elevationGainMeters: Double = 0.0,
    val elevationLossMeters: Double = 0.0,
    val elevationSource: ElevationSource = ElevationSource.GPS,
    val elevationHysteresisMeters: Double = DEFAULT_ELEVATION_HYSTERESIS,
    val totalPointCount: Int = 0,
    val excludedPointCount: Int = 0,
    val speedBrackets: List<SpeedBracket> = emptyList()
) {
    val maxGpsSpeedKmh: Float get() = maxGpsMps * 3.6f
    val maxCalcSpeedKmh: Float get() = maxCalcMps * 3.6f
    val avgGpsSpeedKmh: Float get() = avgOverallMps * 3.6f
    val avgCalcSpeedKmh: Float get() = avgCalcMps * 3.6f

    /** KPI card figure: sustained max preferred over the instantaneous peak. */
    val kpiMaxMps: Float get() = if (maxSustainedMps > 0f) maxSustainedMps else maxGpsMps

    fun formattedMaxSpeed(unit: SpeedUnit): String = unit.formatSpeed(kpiMaxMps)
    fun formattedAvgSpeed(unit: SpeedUnit): String = unit.formatSpeed(avgOverallMps)
    fun formattedDistance(unit: SpeedUnit): Pair<String, String> = unit.formatDistance(totalDistanceMeters)
    fun formattedElevationGain(unit: SpeedUnit): Pair<String, String> = unit.formatAltitude(elevationGainMeters)

    companion object {
        const val SUSTAINED_WINDOW_SECONDS = 3.0
        const val DEFAULT_ELEVATION_HYSTERESIS = 3.0

        /**
         * Pure computation over raw stored points (ascending by timestampUtc).
         *
         * @param config filter thresholds; flagged points are excluded from
         *        derived figures only — raw data is never mutated
         * @param barometricElevation true when elevation came from the barometer
         * @param elevationHysteresisMeters minimum rise/fall before gain/loss accrues
         */
        fun calculate(
            points: List<LocationPoint>,
            config: FilterConfig = FilterConfig(),
            barometricElevation: Boolean = false,
            elevationHysteresisMeters: Double = DEFAULT_ELEVATION_HYSTERESIS
        ): SessionAnalytics {
            if (points.isEmpty()) return SessionAnalytics(
                totalPointCount = points.size,
                elevationHysteresisMeters = elevationHysteresisMeters
            )

            val filtered = TrackFilter.filter(points, config)
            val kept = filtered.kept
            if (kept.isEmpty()) {
                return SessionAnalytics(
                    totalPointCount = filtered.totalPointCount,
                    excludedPointCount = filtered.excludedPointCount,
                    elevationHysteresisMeters = elevationHysteresisMeters
                )
            }

            var maxGps = 0f
            var maxCalc = 0f
            var sumSpeedTime = 0.0
            var totalTimeMs = 0L
            var sumMovingSpeedTime = 0.0
            var sumMovingTimeMs = 0L
            var movingTimeMs = 0L
            var totalDistance = 0.0

            var minAlt = Double.MAX_VALUE
            var maxAlt = -Double.MAX_VALUE
            var elevGain = 0.0
            var elevLoss = 0.0
            var altReference = kept.first().altitudeMeters

            var b0 = 0L
            var b1 = 0L
            var b2 = 0L
            var b3 = 0L

            var prev: LocationPoint? = null
            for (cur in kept) {
                val prevPt = prev

                val alt = cur.altitudeMeters
                if (alt < minAlt) minAlt = alt
                if (alt > maxAlt) maxAlt = alt

                if (prevPt != null && prevPt.segmentIndex == cur.segmentIndex) {
                    // Monotonic Δt from elapsed-realtime; non-positive Δt is skipped.
                    val dtMs = (cur.elapsedRealtimeNanos - prevPt.elapsedRealtimeNanos) / 1_000_000L
                    if (dtMs > 0) {
                        totalTimeMs += dtMs

                        totalDistance += LocationUtils.calculateHaversineDistance(
                            prevPt.latitude, prevPt.longitude,
                            cur.latitude, cur.longitude
                        )

                        val speedMps = cur.gpsSpeedMps ?: cur.calculatedSpeedMps ?: 0f
                        sumSpeedTime += speedMps * dtMs

                        if (speedMps * 3.6f > 1.5f) {
                            movingTimeMs += dtMs
                            sumMovingTimeMs += dtMs
                            sumMovingSpeedTime += speedMps * dtMs
                        }

                        val kmh = speedMps * 3.6f
                        when {
                            kmh < 20f -> b0 += dtMs
                            kmh < 50f -> b1 += dtMs
                            kmh < 80f -> b2 += dtMs
                            else -> b3 += dtMs
                        }
                    }
                }

                // Elevation hysteresis against the running reference (never
                // across segment boundaries).
                if (prevPt == null || prevPt.segmentIndex == cur.segmentIndex) {
                    val diff = alt - altReference
                    when {
                        diff >= elevationHysteresisMeters -> {
                            elevGain += diff
                            altReference = alt
                        }
                        -diff >= elevationHysteresisMeters -> {
                            elevLoss += -diff
                            altReference = alt
                        }
                    }
                } else {
                    altReference = alt
                }

                prev = cur
            }

            // Instantaneous peak from accuracy-gated Doppler fixes only.
            var maxInstant = 0f
            for (p in kept) {
                val s = p.gpsSpeedMps ?: continue
                if (QualityFlags.has(p.qualityFlags, QualityFlags.LOW_ACCURACY) ||
                    QualityFlags.has(p.qualityFlags, QualityFlags.IMPLAUSIBLE_SPEED)
                ) continue
                if (s > maxInstant) maxInstant = s
            }

            val maxSustained = computeSustainedMax(kept, SUSTAINED_WINDOW_SECONDS)

            val bracketTotal = (b0 + b1 + b2 + b3).coerceAtLeast(1L)
            val brackets = listOf(
                SpeedBracket(SpeedBracketId.B0_20, "0–20", b0.toFloat() / bracketTotal, b0 / 1000),
                SpeedBracket(SpeedBracketId.B20_50, "20–50", b1.toFloat() / bracketTotal, b1 / 1000),
                SpeedBracket(SpeedBracketId.B50_80, "50–80", b2.toFloat() / bracketTotal, b2 / 1000),
                SpeedBracket(SpeedBracketId.B80_PLUS, "80+", b3.toFloat() / bracketTotal, b3 / 1000)
            )

            val totalSec = totalTimeMs / 1000
            val movingSec = movingTimeMs / 1000

            return SessionAnalytics(
                maxGpsMps = maxInstant,
                maxCalcMps = maxCalc,
                maxSustainedMps = maxSustained,
                avgOverallMps = if (totalTimeMs > 0) (sumSpeedTime / totalTimeMs).toFloat() else 0f,
                avgMovingMps = if (sumMovingTimeMs > 0) (sumMovingSpeedTime / sumMovingTimeMs).toFloat() else 0f,
                avgCalcMps = 0f,
                totalDistanceMeters = totalDistance,
                totalDurationSeconds = totalSec,
                movingDurationSeconds = movingSec,
                idleDurationSeconds = (totalSec - movingSec).coerceAtLeast(0L),
                minAltitudeMeters = if (minAlt != Double.MAX_VALUE) minAlt else null,
                maxAltitudeMeters = if (maxAlt != -Double.MAX_VALUE) maxAlt else null,
                elevationGainMeters = elevGain,
                elevationLossMeters = elevLoss,
                elevationSource = if (barometricElevation) ElevationSource.BAROMETRIC else ElevationSource.GPS,
                elevationHysteresisMeters = elevationHysteresisMeters,
                totalPointCount = filtered.totalPointCount,
                excludedPointCount = filtered.excludedPointCount,
                speedBrackets = brackets
            )
        }

        /**
         * Highest speed held for at least [minDurationSeconds] of consecutive
         * in-segment samples. Formally: max s such that a continuous span of
         * >= minDuration exists where every sample's Doppler speed >= s.
         * A single outlier fix can only represent itself for one sample
         * duration, so it can never qualify.
         */
        fun computeSustainedMax(
            points: List<LocationPoint>,
            minDurationSeconds: Double = SUSTAINED_WINDOW_SECONDS
        ): Float {
            if (points.isEmpty()) return 0f
            val minDurationNs = (minDurationSeconds * 1_000_000_000L).toLong()

            var best = 0f
            for ((i, p) in points.withIndex()) {
                val s = p.gpsSpeedMps ?: continue
                if (s <= best) continue

                // Continuous span around i (within the segment) with speed >= s.
                var spanNs = 0L
                // Backward to the left edge of the qualifying span.
                var j = i
                var prevIdx = i
                while (j > 0) {
                    val q = points[j - 1]
                    val qSpeed = q.gpsSpeedMps ?: break
                    if (qSpeed < s || q.segmentIndex != p.segmentIndex) break
                    val dt = points[j].elapsedRealtimeNanos - q.elapsedRealtimeNanos
                    spanNs += if (dt > 0) dt else 0L
                    j--
                    prevIdx = j
                }
                // Forward from the right edge.
                var k = i
                while (k < points.size - 1) {
                    val q = points[k + 1]
                    val qSpeed = q.gpsSpeedMps ?: break
                    if (qSpeed < s || q.segmentIndex != p.segmentIndex) break
                    val dt = q.elapsedRealtimeNanos - points[k].elapsedRealtimeNanos
                    spanNs += if (dt > 0) dt else 0L
                    k++
                    if (spanNs >= minDurationNs) break
                }

                if (spanNs >= minDurationNs) best = s
            }
            return best
        }
    }
}