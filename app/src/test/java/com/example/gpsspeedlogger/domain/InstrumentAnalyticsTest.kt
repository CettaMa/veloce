package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceRunsTest {

    private val ns = 1_000_000_000L

    private fun p(
        i: Int,
        speedMps: Float,
        lat: Double = 52.0 + i * 0.001,
        lon: Double = 13.0 + i * 0.0005,
        seg: Int = 0,
        accuracy: Float = 6f,
        calcMps: Float? = speedMps
    ) = LocationPoint(
        sessionId = "s",
        timestampUtc = (i * 1000L),
        elapsedRealtimeNanos = (i * 1000L) * 1_000_000L,
        latitude = lat,
        longitude = lon,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = accuracy,
        gpsSpeedMps = speedMps,
        calculatedSpeedMps = calcMps,
        bearingDegrees = null,
        segmentIndex = seg
    )

    /** Build an accelerating profile at 1 Hz: 0..120 km/h over ~12 s at ~2.8 m/s². */
    private fun accelProfile(): List<LocationPoint> {
        val pts = ArrayList<LocationPoint>(20)
        var v = 0f
        for (i in 0..14) {
            pts.add(p(i, v))
            v += 8f / 3.6f // ~+2.2 m/s per 1s
        }
        return pts
    }

    @Test
    fun acceleratesFromStandstill_to100() {
        val runs = PerformanceRuns.detectAccelerations(accelProfile(), listOf(AccelTarget(0.0, 100.0, "0-100")))
        assertTrue("no 0-100 run detected", runs.isNotEmpty())
        val run = runs.first()
        assertEquals("0-100", run.label)
        assertTrue(run.durationSeconds > 3.0)
        assertTrue(run.confidence > 0f && run.confidence <= 1f)
    }

    @Test
    fun accelerationRequiresStationaryBaseline() {
        // A track already moving at 50 km/h with no stationary baseline.
        val moving = (0..20).map { p(it, 30f, calcMps = 30f) } // constant 30 m/s
        val runs = PerformanceRuns.detectAccelerations(moving, listOf(AccelTarget(0.0, 100.0, "x")))
        assertTrue("must not detect accel without standing start", runs.isEmpty())
    }

    @Test
    fun brakingDetected() {
        // 100..0 km/h braking profile.
        val pts = ArrayList<LocationPoint>()
        var v = 100f / 3.6f
        for (i in 0..12) {
            pts.add(p(i, v))
            v -= 12f / 3.6f // ~ -3.3 m/s per s
            if (v < 0) v = 0f
        }
        val runs = PerformanceRuns.detectBraking(pts, listOf(AccelTarget(100.0, 0.0, "100-0")))
        assertTrue("no braking run", runs.isNotEmpty())
        assertTrue(runs.first().peak > 0) // decel in g
    }

    @Test
    fun standingDistanceDetected() {
        // A launch from stationary then a long straight run.
        val pts = ArrayList<LocationPoint>()
        pts.add(p(0, 0f, lat = 52.0, lon = 13.0))
        var v = 10f
        var lat = 52.0
        var lon = 13.0
        for (i in 1..200) {
            v = (v + 2).coerceAtMost(55f) // km/h-ish, ensure movement
            // move ~15 m per second
            lat += 0.000135 * 10
            lon -= 0.000135 * 5
            pts.add(p(i, (v / 3.6).toFloat(), lat = lat, lon = lon))
            // only add every 5th to keep it light
            if (i % 2 != 0) continue
        }
        val runs = PerformanceRuns.detectStandingDistance(pts, listOf(DistanceTarget(400.0, "400 m")))
        assertTrue("no standing-distance run", runs.isNotEmpty())
        val run = runs.first()
        assertTrue(run.distanceMeters >= 390.0)
    }
}

class DriftAnalyticsTest {

    private val ns = 1_000_000_000L

    private fun pt(i: Int, doppler: Float?, calc: Float, seg: Int = 0, acc: Float = 5f) = LocationPoint(
        sessionId = "s",
        timestampUtc = i * 1000L,
        elapsedRealtimeNanos = i * 1000L * 1_000_000L,
        latitude = 52.0 + i * 0.001,
        longitude = 13.0 + i * 0.001,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = acc,
        gpsSpeedMps = doppler,
        calculatedSpeedMps = calc,
        bearingDegrees = null,
        segmentIndex = seg
    )

    @Test
    fun noPairedPoints_returnsEmpty() {
        val r = DriftAnalytics.analyze(listOf(pt(0, null, 10f)))
        assertEquals(0, r.pairedCount)
        assertEquals(0.0, r.maxDivergenceMps, 1e-9)
    }

    @Test
    fun meanBiasAndRmse() {
        // Doppler consistently 2 m/s higher than Haversine.
        val pts = (0..9).map { pt(it, (20 + it).toFloat(), (18 + it).toFloat()) }
        val r = DriftAnalytics.analyze(pts)
        assertEquals(10, r.pairedCount)
        assertEquals(2.0, r.meanBiasMps, 0.01)
        assertEquals(2.0, r.rmseMps, 0.01)
        assertEquals(2.0, r.maxDivergenceMps, 0.01)
    }

    @Test
    fun perfectCorrelation_whenProportional() {
        val pts = (0..9).map { pt(it, (it * 5).toFloat(), (it * 5).toFloat()) }
        val r = DriftAnalytics.analyze(pts)
        assertTrue(r.pearsonCorrelation > 0.99)
        assertEquals(0.0, r.meanBiasMps, 1e-6)
    }

    @Test
    fun divergenceWindowFlagged() {
        // First 10 points agree; then 8 points diverge hard (> 8 m/s).
        val pts = ArrayList<LocationPoint>()
        for (i in 0..9) pts.add(pt(i, 20f, 20f))
        for (i in 10..17) pts.add(pt(i, 30f, 10f)) // 20 m/s divergence
        for (i in 18..20) pts.add(pt(i, 20f, 20f))
        val r = DriftAnalytics.analyze(pts, divergenceThresholdMps = 8.0, windowMinSeconds = 3)
        assertTrue("expected a flagged divergence window", r.flaggedWindows.isNotEmpty())
        assertEquals(20.0, r.maxDivergenceMps, 0.01)
    }

    @Test
    fun accuracyBucketsPopulated() {
        val pts = listOf(
            pt(0, 10f, 9f, acc = 5f),
            pt(1, 11f, 10f, acc = 6f),
            pt(2, 12f, 10f, acc = 45f)
        )
        val r = DriftAnalytics.analyze(pts)
        assertTrue(r.byAccuracyBuckets.isNotEmpty())
        val highAcc = r.byAccuracyBuckets.filter { it.maxAccuracyMeters > 40f }
        assertTrue(highAcc.isNotEmpty())
        assertEquals(1, highAcc.first().sampleCount)
    }
}

class LapAnalysisTest {

    private fun pt(i: Int, speed: Float = 20f, ts: Long = i * 1000L, seg: Int = 0) = LocationPoint(
        sessionId = "s",
        timestampUtc = ts,
        elapsedRealtimeNanos = i * 1000L * 1_000_000L,
        latitude = 52.0 + i * 0.001,
        longitude = 13.0 + i * 0.001,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = 5f,
        gpsSpeedMps = speed,
        calculatedSpeedMps = speed,
        bearingDegrees = null,
        segmentIndex = seg
    )

    @Test
    fun twoLaps_bestAndTheoretical() {
        // 3 lap markers: lap1 (0..10s), lap2 (10..22s slower).
        val pts = (0..30).map { pt(it, 20f, it * 1000L) }
        val markers = listOf(0L, 10_000L, 22_000L)
        val r = LapAnalyzer.analyze(pts, markers)
        assertEquals(2, r.lapCount)
        // Lap 1 (10 s) is best.
        assertEquals(10.0, r.bestLapSeconds!!, 0.5)
        assertEquals(0, r.bestLapSector)
        assertTrue(r.theoreticalBestSeconds == 10.0)
        // Lap 2 slower.
        val lap2 = r.laps[1]
        assertTrue(lap2.durationSeconds > 10.0)
    }

    @Test
    fun fewerThanTwoMarkers_noLaps() {
        val pts = (0..10).map { pt(it) }
        val r = LapAnalyzer.analyze(pts, listOf(0L))
        assertEquals(0, r.lapCount)
        assertEquals(null, r.bestLapSeconds)
    }

    @Test
    fun pauseGapNeverInflatesLap() {
        // Lap crossing a 60 s pause (segment gap) — distance must not bridge it.
        val seg0 = (0..4).map { pt(it, 20f, it * 1000L, seg = 0) }
        val seg1 = (5..9).map { pt(it, 20f, (it + 60) * 1000L, seg = 1) } // 60s gap
        val pts = seg0 + seg1
        val markers = listOf(0L, 9_000L)
        val r = LapAnalyzer.analyze(pts, markers)
        assertEquals(1, r.lapCount)
        // Duration only sums within-segment deltas: 4s (seg0) + 4s (seg1) = ~8s, not 69s.
        assertTrue(r.laps.first().durationSeconds < 10.0)
    }
}