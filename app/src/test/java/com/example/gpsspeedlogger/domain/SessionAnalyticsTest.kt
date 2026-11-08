package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Analytics tests build synthetic tracks directly (no Android deps).
 * elapsedRealtimeNanos is 1 Hz unless stated otherwise.
 */
class SessionAnalyticsTest {

    private val ns = 1_000_000_000L

    private fun point(
        tSec: Long,
        lat: Double = 52.0,
        lon: Double = 13.0,
        speedMps: Float? = null,
        calcMps: Float? = null,
        segment: Int = 0,
        alt: Double = 100.0,
        accuracy: Float = 5f,
        flags: Int = 0,
        elapsedSec: Long = tSec
    ) = LocationPoint(
        sessionId = "s",
        timestampUtc = tSec * 1000,
        elapsedRealtimeNanos = elapsedSec * ns,
        latitude = lat,
        longitude = lon,
        altitudeMeters = alt,
        horizontalAccuracyMeters = accuracy,
        gpsSpeedMps = speedMps,
        calculatedSpeedMps = calcMps,
        bearingDegrees = null,
        segmentIndex = segment,
        qualityFlags = flags
    )

    @Test
    fun emptyList_zeroes() {
        val a = SessionAnalytics.calculate(emptyList())
        assertEquals(0f, a.maxGpsMps)
        assertEquals(0.0, a.totalDistanceMeters, 1e-9)
        assertEquals(0, a.totalPointCount)
        assertEquals(0, a.excludedPointCount)
    }

    @Test
    fun singlePoint_noDeltas_distanceZero() {
        val a = SessionAnalytics.calculate(listOf(point(0, speedMps = 10f)))
        assertEquals(0.0, a.totalDistanceMeters, 1e-9)
        assertEquals(10f, a.maxGpsMps)
        assertEquals(0L, a.totalDurationSeconds)
    }

    @Test
    fun allIdleTrack_noMovingTime() {
        val pts = (0..10L).map { point(it, speedMps = 0f, calcMps = 0f) }
        val a = SessionAnalytics.calculate(pts)
        assertEquals(0L, a.movingDurationSeconds)
        assertEquals(0.0, a.elevationGainMeters, 1e-9)
        assertEquals(0.0, a.elevationLossMeters, 1e-9)
    }

    @Test
    fun segmentBreak_gapDistanceNotCounted() {
        // Two clusters 111 m apart in latitude, 60 s apart (> 30 s break),
        // forced into different segments.
        val clusterA = listOf(
            point(0, lat = 52.000, speedMps = 1f, calcMps = 1f),
            point(1, lat = 52.001, speedMps = 1f, calcMps = 1f) // ~111 m
        )
        val clusterB = listOf(
            point(61, lat = 52.002, speedMps = 1f, calcMps = 1f, segment = 1, elapsedSec = 61),
            point(62, lat = 52.003, speedMps = 1f, calcMps = 1f, segment = 1, elapsedSec = 62) // ~111 m
        )
        val a = SessionAnalytics.calculate(clusterA + clusterB)
        // Only the two in-segment hops count; the ~222 m gap hop does not.
        assertEquals(222.0, a.totalDistanceMeters, 5.0)
        assertTrue("cross-segment delta was counted", a.totalDistanceMeters < 300.0)
    }

    @Test
    fun timeWeightedVsSampleWeighted_divergeOnUnevenIntervals() {
        // Point A: speed 10 m/s held for 10 s. Point B: speed 30 m/s held for 1 s.
        val pts = listOf(
            point(0, speedMps = 10f),
            point(10, speedMps = 10f, elapsedSec = 10),
            point(11, speedMps = 30f, elapsedSec = 11)
        )
        val a = SessionAnalytics.calculate(pts)
        // Time-weighted avg overall: (10*10 + 30*1)/11 = 11.818...
        assertEquals(11.818f, a.avgOverallMps, 0.01f)
        // A sample-weighted average would be (10+30+30)/3 = 23.3 — must not be that.
        assertTrue(a.avgOverallMps < 15f)
    }

    @Test
    fun elevationHysteresis_smallNoiseNotCounted() {
        // 1 m ripple around 100 m: below the 3 m threshold -> no gain, no loss.
        val pts = listOf(
            point(0, alt = 100.0),
            point(1, alt = 101.0, elapsedSec = 1),
            point(2, alt = 99.0, elapsedSec = 2),
            point(3, alt = 101.0, elapsedSec = 3),
            point(4, alt = 99.5, elapsedSec = 4)
        )
        val a = SessionAnalytics.calculate(pts)
        assertEquals(0.0, a.elevationGainMeters, 1e-9)
        assertEquals(0.0, a.elevationLossMeters, 1e-9)
    }

    @Test
    fun elevationHysteresis_realClimbCounted() {
        val pts = listOf(
            point(0, alt = 100.0),
            point(1, alt = 101.0, elapsedSec = 1),
            point(2, alt = 102.0, elapsedSec = 2),
            point(3, alt = 103.5, elapsedSec = 3),
            point(4, alt = 103.0, elapsedSec = 4)
        )
        val a = SessionAnalytics.calculate(pts)
        // Reference ratchets: 100 -> 103.5 gain once it passes 103.0.
        assertEquals(3.5, a.elevationGainMeters, 0.3)
        assertEquals(0.0, a.elevationLossMeters, 1e-9)
    }

    @Test
    fun maxSpeed_ignoresOutlierFix_kpiUsesSustained() {
        // Steady 20 m/s run; one wild 90 m/s fix with good accuracy.
        val pts = mutableListOf(
            point(0, speedMps = 20f),
            point(1, speedMps = 20f, elapsedSec = 1),
            point(2, speedMps = 20f, elapsedSec = 2),
            point(3, speedMps = 20f, elapsedSec = 3),
            point(4, speedMps = 20f, elapsedSec = 4)
        )
        pts.add(2, point(2, speedMps = 90f, elapsedSec = 2, accuracy = 4f))
        val a = SessionAnalytics.calculate(pts)
        // Instantaneous peak catches the outlier...
        assertEquals(90f, a.maxGpsMps)
        // ...but the KPI figure is the sustained max, which cannot.
        assertEquals(20f, a.kpiMaxMps, 0.01f)
    }

    @Test
    fun excludedPoints_reported() {
        val pts = listOf(
            point(0, speedMps = 10f),
            point(1, speedMps = 10f, flags = QualityFlags.LOW_ACCURACY, elapsedSec = 1),
            point(2, speedMps = 10f, elapsedSec = 2)
        )
        val a = SessionAnalytics.calculate(pts)
        assertEquals(3, a.totalPointCount)
        assertEquals(1, a.excludedPointCount)
    }

    @Test
    fun barometricSourceRecorded() {
        val a = SessionAnalytics.calculate(listOf(point(0)), barometricElevation = true)
        assertEquals(ElevationSource.BAROMETRIC, a.elevationSource)
        val b = SessionAnalytics.calculate(listOf(point(0)))
        assertEquals(ElevationSource.GPS, b.elevationSource)
    }
}
