package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSessionTelemetryTest {

    private val ns = 1_000_000_000L

    private fun p(
        i: Int,
        speedMps: Float,
        seg: Int = 0,
        flags: Int = 0,
        lat: Double = 0.0,
        lon: Double = 0.0
    ) = LocationPoint(
        sessionId = "s",
        timestampUtc = (i * 1000L),
        elapsedRealtimeNanos = (i * ns),
        latitude = lat,
        longitude = lon,
        altitudeMeters = 100.0 + i,
        horizontalAccuracyMeters = 5f,
        gpsSpeedMps = speedMps,
        calculatedSpeedMps = speedMps,
        bearingDegrees = null,
        segmentIndex = seg,
        qualityFlags = flags
    )

    /** Feed points with manual prev control; returns true if handed same-segment prev. */
    private fun feed(telemetry: LiveSessionTelemetry, points: List<Pair<LocationPoint, LocationPoint?>>) {
        for ((pt, prev) in points) telemetry.onFix(pt, prev)
    }

    @Test
    fun timeWeightedAverage_notSampleWeighted() {
        val t = LiveSessionTelemetry()
        // Uneven cadence (0s, 1s, 3s, 4s → dt 1s, 2s, 1s), speeds 0,10,30,0.
        // Weighted = (10·1 + 30·2 + 0·1) / 4 = 17.5  ≠ sample avg 10.
        fun pt(i: Int, realNs: Long, speed: Float) = LocationPoint(
            sessionId = "s", timestampUtc = realNs / 1_000_000L, elapsedRealtimeNanos = realNs,
            latitude = 52.0, longitude = 13.0, altitudeMeters = 100.0, horizontalAccuracyMeters = 5f,
            gpsSpeedMps = speed, calculatedSpeedMps = speed, bearingDegrees = null, segmentIndex = 0
        )
        val p0 = pt(0, 0L, 0f)
        val p1 = pt(1, ns, 10f)
        val p2 = pt(2, 3 * ns, 30f)
        val p3 = pt(3, 4 * ns, 0f)
        t.onFix(p0, null)
        t.onFix(p1, p0)
        t.onFix(p2, p1)
        t.onFix(p3, p2)
        val s = t.snapshot()
        assertEquals(17.5, s.avgOverallMps!!.toDouble(), 0.01)
        // Moving avg = (10·1 + 30·2) / 3 ≈ 23.33
        assertEquals(70.0 / 3.0, s.avgMovingMps!!.toDouble(), 0.01)
        assertEquals(4L, s.recordingElapsedSeconds)
        assertEquals(30f, s.maxSpeedMps!!, 0f)
    }

    @Test
    fun nonPositiveDt_isSkipped() {
        val t = LiveSessionTelemetry()
        // Second point has a smaller realNs than the previous → invalid Δt.
        val a = LocationPoint(
            sessionId = "s", timestampUtc = 0L, elapsedRealtimeNanos = 2L * ns,
            latitude = 0.0, longitude = 0.0, altitudeMeters = 0.0, horizontalAccuracyMeters = 5f,
            gpsSpeedMps = 10f, calculatedSpeedMps = 10f, bearingDegrees = null, segmentIndex = 0
        )
        val b = a.copy(elapsedRealtimeNanos = ns) // 1s before a
        t.onFix(a, null)
        t.onFix(b, a)
        val s = t.snapshot()
        assertEquals(0L, s.recordingElapsedSeconds)
        assertEquals(0.0, s.distanceMeters, 0.0)
    }

    @Test
    fun segmentBoundary_isNotBridged() {
        val t = LiveSessionTelemetry()
        // seg0: 1s of time; then seg1: 1s of time. The seg0→seg1 gap must not count.
        val a = p(0, 10f, seg = 0, lat = 52.0, lon = 13.0)
        val b = p(1, 12f, seg = 0, lat = 52.0001, lon = 13.0)
        val c = p(2, 20f, seg = 1, lat = 52.0010, lon = 13.0) // far jump = new segment
        val d = p(3, 22f, seg = 1, lat = 52.0011, lon = 13.0)
        t.onFix(a, null)
        t.onFix(b, a)          // within seg0 → 1s accumulates
        t.onFix(c, null)       // seg1 opens → no dt, no distance
        t.onFix(d, c)          // within seg1 → 1s accumulates
        val s = t.snapshot()
        assertEquals(2L, s.recordingElapsedSeconds)
        assertEquals(4, s.pointCount)
        // Distance = d(a,b) + d(c,d); the b→c jump is excluded.
        val expected = LocationUtilsDist.haversine(a, b) + LocationUtilsDist.haversine(c, d)
        assertEquals(expected, s.distanceMeters, 1e-6)
    }

    @Test
    fun rollingWindow_trimsTo60s() {
        val t = LiveSessionTelemetry(windowSeconds = 60)
        var prev: LocationPoint? = null
        for (i in 0..69) {
            val pt = p(i, (i % 10).toFloat(), lat = 52.0, lon = 13.0 + i * 0.0001)
            t.onFix(pt, prev)
            prev = pt
        }
        val s = t.snapshot()
        assertTrue("expected ≤61 sparkline samples, got ${s.sparkline.size}", s.sparkline.size <= 61)
        assertTrue(s.sparkline.size >= 59)
    }

    @Test
    fun maxSpeed_gatesImplausibleAndLowAccuracy() {
        val t = LiveSessionTelemetry()
        t.onFix(p(0, 40f, lat = 52.0, lon = 13.0), null)
        // An absurd 500 m/s outlier flagged IMPLAUSIBLE must not raise the live peak.
        t.onFix(
            p(1, 500f, flags = QualityFlags.IMPLAUSIBLE_SPEED, lat = 52.0, lon = 13.0001),
            p(0, 40f, lat = 52.0, lon = 13.0)
        )
        // A low-accuracy 300 m/s point must also be excluded.
        t.onFix(
            p(2, 300f, flags = QualityFlags.LOW_ACCURACY, lat = 52.0, lon = 13.0002),
            p(1, 500f, flags = QualityFlags.IMPLAUSIBLE_SPEED, lat = 52.0, lon = 13.0001)
        )
        val s = t.snapshot()
        assertEquals(40f, s.maxSpeedMps!!, 0f)
    }

    @Test
    fun elevation_minMaxTracked() {
        val t = LiveSessionTelemetry()
        val pts = listOf(
            p(0, 0f, lat = 52.0, lon = 13.0) to null,
            p(1, 2f, lat = 52.0, lon = 13.0001) to p(0, 0f, lat = 52.0, lon = 13.0)
        )
        feed(t, pts)
        val s = t.snapshot()
        assertEquals(101.0, s.maxElevationMeters!!, 0.001)
        assertEquals(100.0, s.minElevationMeters!!, 0.001)
        assertEquals(101.0, s.elevationMeters!!, 0.001)
    }

    @Test
    fun reset_clearsAllAccumulators() {
        val t = LiveSessionTelemetry()
        t.onFix(p(0, 10f, lat = 52.0, lon = 13.0), null)
        t.onFix(p(1, 20f, lat = 52.0, lon = 13.0001), p(0, 10f, lat = 52.0, lon = 13.0))
        assertTrue(t.snapshot().distanceMeters > 0)
        t.reset()
        val s = t.snapshot()
        assertEquals(0L, s.recordingElapsedSeconds)
        assertEquals(0.0, s.distanceMeters, 0.0)
        assertEquals(0, s.pointCount)
        assertNull(s.maxSpeedMps)
        assertTrue(s.sparkline.isEmpty())
    }

    // ---- Live sprint detector (pure function) -------------------------------

    @Test
    fun sprint_standby_whenNoStandingStart() {
        val speeds = listOf(5.0, 5.1, 5.2, 5.3) // already rolling, no baseline
        val reals = speeds.indices.map { it * ns }
        val s = LiveSessionTelemetry.computeLiveSprint(speeds, reals, 100.0)
        assertEquals(SprintPhase.STANDBY, s.phase)
        assertNull(s.elapsedSeconds)
    }

    @Test
    fun sprint_standby_whenStationary() {
        val speeds = listOf(0.1, 0.2, 0.15, 0.12)
        val reals = speeds.indices.map { it * ns }
        val s = LiveSessionTelemetry.computeLiveSprint(speeds, reals, 100.0)
        assertEquals(SprintPhase.STANDBY, s.phase)
    }

    @Test
    fun sprint_running_fromStandstill() {
        val speeds = listOf(0.2, 0.3, 0.6, 1.2, 3.0, 8.0)
        val reals = speeds.indices.map { it * ns }
        val s = LiveSessionTelemetry.computeLiveSprint(speeds, reals, 100.0)
        assertEquals(SprintPhase.RUNNING, s.phase)
        // launch at index 3 (first sample > 0.7 m/s), elapsed to last (index 5): 2 s
        assertEquals(2.0, s.elapsedSeconds!!, 0.01)
    }

    @Test
    fun sprint_reached_whenTargetCrossed() {
        val speeds = listOf(0.2, 5.0, 15.0, 25.0, 30.0) // 30 m/s ≈ 108 km/h > 100
        val reals = speeds.indices.map { it * ns }
        val s = LiveSessionTelemetry.computeLiveSprint(speeds, reals, 100.0)
        assertEquals(SprintPhase.REACHED, s.phase)
        assertEquals(3.0, s.elapsedSeconds!!, 0.01)
    }

    @Test
    fun sprint_usesLatestLaunch() {
        val speeds = listOf(0.2, 0.3, 1.0, 2.0, 3.0, 0.2, 0.3, 1.5, 4.0)
        val reals = speeds.indices.map { it * ns }
        val s = LiveSessionTelemetry.computeLiveSprint(speeds, reals, 100.0)
        assertEquals(SprintPhase.RUNNING, s.phase)
        // latest launch at index 7 → elapsed (8-7) = 1 s
        assertEquals(1.0, s.elapsedSeconds!!, 0.01)
    }

    @Test
    fun sprint_singleSample_isStandby() {
        val s = LiveSessionTelemetry.computeLiveSprint(listOf(0.5), listOf(0L), 100.0)
        assertEquals(SprintPhase.STANDBY, s.phase)
    }

    private object LocationUtilsDist {
        fun haversine(a: LocationPoint, b: LocationPoint): Double =
            com.example.gpsspeedlogger.utils.LocationUtils.calculateHaversineDistance(
                a.latitude, a.longitude, b.latitude, b.longitude
            )
    }
}