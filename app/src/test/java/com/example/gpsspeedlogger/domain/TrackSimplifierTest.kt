package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TrackSimplifierTest {

    private fun p(
        lat: Double,
        lon: Double,
        tSec: Long,
        seg: Int = 0,
        speed: Float = 30f
    ) = LocationPoint(
        sessionId = "s",
        timestampUtc = tSec * 1000,
        elapsedRealtimeNanos = tSec * 1_000_000_000L,
        latitude = lat,
        longitude = lon,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = 5f,
        gpsSpeedMps = speed,
        calculatedSpeedMps = speed,
        bearingDegrees = null,
        segmentIndex = seg
    )

    @Test
    fun straightLine_collapsesToEndpoints() {
        // A perfectly straight 40-point line: DP collapses to endpoints.
        val points = (0..40).map { p(52.0 + it * 0.0001, 13.0 + it * 0.0001, it.toLong()) }
        val out = TrackSimplifier.simplify(points, zoom = 18.0)
        assertEquals(points.first(), out.first())
        assertEquals(points.last(), out.last())
        assertEquals(2, out.size)
    }

    @Test
    fun endpointsPreserved() {
        val points = (0..30).map { p(52.0 + (it % 3) * 0.01, 13.0 + it * 0.0001, it.toLong()) }
        val out = TrackSimplifier.simplify(points, zoom = 14.0)
        assertEquals(points.first(), out.first())
        assertEquals(points.last(), out.last())
    }

    @Test
    fun maxSpeedPointPinned() {
        val points = (0..50).map { i ->
            p(52.0 + i * 0.0002, 13.0 + i * 0.0002, i.toLong(), speed = if (i == 25) 120f else 30f)
        }
        val out = TrackSimplifier.simplify(points, zoom = 15.0).map { it.gpsSpeedMps }
        assertTrue("max-speed point was dropped", out.contains(120f))
    }

    @Test
    fun segmentBoundariesPinned() {
        val seg0 = (0..20).map { p(52.0 + it * 0.0002, 13.0, it.toLong(), seg = 0) }
        val seg1 = (21..40).map { p(52.0 + it * 0.0002, 13.1, it.toLong(), seg = 1) }
        val points = seg0 + seg1
        val out = TrackSimplifier.simplify(points, zoom = 15.0)
        // The boundary points (last of seg0 / first of seg1) are pinned.
        assertTrue(out.any { it.segmentIndex == 0 && it.timestampUtc == 20_000L })
        assertTrue(out.any { it.segmentIndex == 1 && it.timestampUtc == 21_000L })
        assertTrue(out.map { it.segmentIndex }.distinct().contains(0))
        assertTrue(out.map { it.segmentIndex }.distinct().contains(1))
    }

    @Test
    fun maxDeviationBoundedAtHighZoom() {
        // A curved (half-arc) path; at high zoom the epsilon is tiny so the
        // simplified line stays within a few meters of the true path.
        val points = (0..60).map { i ->
            val ang = Math.toRadians(i * 1.5) // 0..90 deg arc
            val lat = 52.0 + 0.01 * kotlin.math.sin(ang)
            val lon = 13.0 + 0.01 * (1 - kotlin.math.cos(ang))
            p(lat, lon, i.toLong())
        }
        val simplified = TrackSimplifier.simplify(points, zoom = 18.0)
        val dev = TrackSimplifier.maxDeviationMeters(points, simplified)
        assertTrue("unexpectedly large deviation: $dev m", dev < 5.0)
    }

    @Test
    fun shortTrack_returnedAsIs() {
        val points = listOf(p(52.0, 13.0, 0), p(52.001, 13.001, 1))
        val out = TrackSimplifier.simplify(points, zoom = 10.0)
        assertEquals(points, out)
    }
}