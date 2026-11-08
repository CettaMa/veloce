package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.LocationPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFilterTest {

    private fun point(
        lat: Double = 52.0,
        lon: Double = 13.0,
        accuracy: Float = 5f,
        speed: Float? = 10f,
        calc: Float? = 10f
    ) = LocationPoint(
        sessionId = "s",
        timestampUtc = 0L,
        elapsedRealtimeNanos = 0L,
        latitude = lat,
        longitude = lon,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = accuracy,
        gpsSpeedMps = speed,
        calculatedSpeedMps = calc,
        bearingDegrees = null
    )

    private val cfg = FilterConfig()

    @Test
    fun lowAccuracy_flagged() {
        val p = point(accuracy = 50f) // > 25 m default
        val flags = TrackFilter.computeQualityFlags(p, null, cfg)
        assertTrue(QualityFlags.has(flags, QualityFlags.LOW_ACCURACY))
        assertFalse(QualityFlags.has(flags, QualityFlags.JITTER))
        assertFalse(QualityFlags.has(flags, QualityFlags.NO_DOPPLER))
    }

    @Test
    fun implausibleSpeed_flagged() {
        val p = point(speed = 500f) // 1800 km/h > 400 km/h
        val flags = TrackFilter.computeQualityFlags(p, null, cfg)
        assertTrue(QualityFlags.has(flags, QualityFlags.IMPLAUSIBLE_SPEED))
    }

    @Test
    fun implausibleCalcSpeed_flagged() {
        val p = point(speed = 10f, calc = 500f)
        val flags = TrackFilter.computeQualityFlags(p, null, cfg)
        assertTrue(QualityFlags.has(flags, QualityFlags.IMPLAUSIBLE_SPEED))
    }

    @Test
    fun missingDoppler_flagged() {
        val p = point(speed = null)
        val flags = TrackFilter.computeQualityFlags(p, null, cfg)
        assertTrue(QualityFlags.has(flags, QualityFlags.NO_DOPPLER))
        assertFalse(QualityFlags.has(flags, QualityFlags.IMPLAUSIBLE_SPEED))
    }

    @Test
    fun jitter_flaggedOnlyWithPrevious() {
        // Stationary: displacement ~0, accuracy 5 m -> displacement < 2.5 m.
        val prev = point()
        val cur = point(lon = 13.000001)
        val flags = TrackFilter.computeQualityFlags(cur, prev, cfg)
        assertTrue(QualityFlags.has(flags, QualityFlags.JITTER))

        // Same geometry without a previous point: no jitter possible.
        val noPrev = TrackFilter.computeQualityFlags(cur, null, cfg)
        assertFalse(QualityFlags.has(noPrev, QualityFlags.JITTER))

        // Real movement (111 m) is never jitter.
        val moved = point(lat = 52.001)
        val flagsMoved = TrackFilter.computeQualityFlags(moved, prev, cfg)
        assertFalse(QualityFlags.has(flagsMoved, QualityFlags.JITTER))
    }

    @Test
    fun cleanPoint_noFlags() {
        val prev = point()
        val cur = point(lat = 52.001, lon = 13.001) // real displacement, good fix
        val flags = TrackFilter.computeQualityFlags(cur, prev, cfg)
        assertEquals(0, flags)
    }

    @Test
    fun filter_removesOnlyFlagged_andReportsCounts() {
        val clean1 = point()
        val flagged = point().copy(qualityFlags = QualityFlags.LOW_ACCURACY)
        val clean2 = point(lat = 52.001)
        val result = TrackFilter.filter(listOf(clean1, flagged, clean2), cfg)

        assertEquals(3, result.totalPointCount)
        assertEquals(1, result.excludedPointCount)
        assertEquals(listOf(clean1, clean2), result.kept)
    }

    @Test
    fun filter_emptyInput() {
        val result = TrackFilter.filter(emptyList(), cfg)
        assertEquals(0, result.totalPointCount)
        assertEquals(0, result.excludedPointCount)
        assertTrue(result.kept.isEmpty())
    }
}
