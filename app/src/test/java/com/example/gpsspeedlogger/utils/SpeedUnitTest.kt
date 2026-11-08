package com.example.gpsspeedlogger.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedUnitTest {

    @Test
    fun conversionFactors() {
        // 1 m/s = 3.6 km/h = 2.236936 mph = 1.943844 kts
        assertEquals(3.6f, SpeedUnit.KMH.convertSpeed(1f)!!, 1e-4f)
        assertEquals(2.236936f, SpeedUnit.MPH.convertSpeed(1f)!!, 1e-4f)
        assertEquals(1.943844f, SpeedUnit.KNOTS.convertSpeed(1f)!!, 1e-4f)
    }

    @Test
    fun nullInputConvertsToNull() {
        assertNull(SpeedUnit.KMH.convertSpeed(null))
    }

    @Test
    fun formatting_nullSpeedReturnsPlaceholder() {
        assertEquals("00.0", SpeedUnit.KMH.formatSpeed(null))
        assertEquals("00.0", SpeedUnit.KNOTS.formatSpeed(null))
    }

    @Test
    fun formatting_boundaries() {
        // 27.78 m/s = 100.008 km/h -> "100.0"
        assertEquals("100.0", SpeedUnit.KMH.formatSpeed(27.778f))
        // 0 m/s
        assertEquals("0.0", SpeedUnit.KMH.formatSpeed(0f))
        // 44.704 m/s = 100.006 mph
        assertEquals("100.0", SpeedUnit.MPH.formatSpeed(44.704f))
    }

    @Test
    fun distanceFormatting_kmVsMeters() {
        val (v1, u1) = SpeedUnit.KMH.formatDistance(1500.0)
        assertEquals("1.50", v1); assertEquals("KM", u1)

        val (v2, u2) = SpeedUnit.KMH.formatDistance(850.0)
        assertEquals("850", v2); assertEquals("METERS", u2)

        val (v3, u3) = SpeedUnit.MPH.formatDistance(1609.344)
        assertEquals("1.00", v3); assertEquals("MILES", u3)
    }

    @Test
    fun altitudeFormatting_feetForMPH() {
        val (v, u) = SpeedUnit.MPH.formatAltitude(100.0)
        assertEquals("328", v); assertEquals("FT", u)

        val (v2, u2) = SpeedUnit.KMH.formatAltitude(100.0)
        assertEquals("100", v2); assertEquals("M", u2)

        val (v3, _) = SpeedUnit.MPH.formatAltitude(null)
        assertEquals("--", v3)
    }

    @Test
    fun rotationCoversAllUnits() {
        var u = SpeedUnit.KMH
        val seen = mutableSetOf(u)
        repeat(2) { u = u.next(); seen.add(u) }
        assertEquals(SpeedUnit.entries.toSet(), seen)
        // Full cycle returns to start.
        assertEquals(SpeedUnit.KMH, SpeedUnit.KNOTS.next())
    }
}
