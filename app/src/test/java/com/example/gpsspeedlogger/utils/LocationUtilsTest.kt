package com.example.gpsspeedlogger.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LocationUtilsTest {

    private fun assertMeters(actual: Double, expected: Double, tolerancePercent: Double = 0.5) {
        val tol = expected * tolerancePercent / 100.0
        assertTrue(
            "expected ~$expected m, got $actual m",
            abs(actual - expected) <= tol
        )
    }

    @Test
    fun identicalPoints_distanceZero() {
        assertEquals(0.0, LocationUtils.calculateHaversineDistance(52.5200, 13.4050, 52.5200, 13.4050), 1e-9)
    }

    @Test
    fun knownReferencePair_oneDegreeLatitude() {
        // 1 degree of latitude ~= 111.19 km on a 6371 km sphere.
        val d = LocationUtils.calculateHaversineDistance(0.0, 0.0, 1.0, 0.0)
        assertMeters(d, 111_195.0)
    }

    @Test
    fun knownReferencePair_equatorQuarter() {
        // A quarter of the equator = 10_018 km (half circumference / 2).
        val d = LocationUtils.calculateHaversineDistance(0.0, 0.0, 0.0, 90.0)
        assertMeters(d, 10_018_000.0, 0.5)
    }

    @Test
    fun antimeridianCrossing_isShortWay() {
        // 179.9E to 179.9W at the equator: ~22.24 km across the dateline,
        // not ~40_000 km the long way around.
        val d = LocationUtils.calculateHaversineDistance(0.0, 179.9, 0.0, -179.9)
        assertMeters(d, 22_240.0, 1.0)
    }

    @Test
    fun polarCase_poleToEquator() {
        val d = LocationUtils.calculateHaversineDistance(90.0, 0.0, 0.0, 0.0)
        assertMeters(d, 10_018_000.0, 0.5)
    }

    @Test
    fun symmetry() {
        val ab = LocationUtils.calculateHaversineDistance(35.6895, 139.6917, -33.8688, 151.2093)
        val ba = LocationUtils.calculateHaversineDistance(-33.8688, 151.2093, 35.6895, 139.6917)
        assertEquals(ab, ba, 1e-6)
    }
}
