package com.example.gpsspeedlogger.service

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.Landmark
import com.example.gpsspeedlogger.utils.LocationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LandmarkTriggerTest {

    @Test
    fun withinRadius_triggersLandmarkDetection() {
        val target = Landmark(
            id = "lm_1",
            name = "Monza Chicane",
            latitude = -6.8500,
            longitude = 107.5000,
            radiusMeters = 25f
        )

        // Point is ~10 meters away
        val nearbyPoint = LocationPoint(
            sessionId = "session_123",
            timestampUtc = 1695500000000L,
            latitude = -6.85005,
            longitude = 107.50005,
            altitudeMeters = 700.0,
            horizontalAccuracyMeters = 2.0f,
            gpsSpeedMps = 20.0f,
            calculatedSpeedMps = 20.0f,
            bearingDegrees = 45f
        )

        val distance = LocationUtils.calculateHaversineDistance(
            nearbyPoint.latitude, nearbyPoint.longitude,
            target.latitude, target.longitude
        )

        assertTrue("Distance ($distance m) should be within radius (${target.radiusMeters} m)", distance <= target.radiusMeters)
    }

    @Test
    fun outsideRadius_doesNotTrigger() {
        val target = Landmark(
            id = "lm_2",
            name = "Mugello Apex",
            latitude = -6.8500,
            longitude = 107.5000,
            radiusMeters = 25f
        )

        // Point is ~100 meters away
        val farPoint = LocationPoint(
            sessionId = "session_123",
            timestampUtc = 1695500000000L,
            latitude = -6.8510,
            longitude = 107.5000,
            altitudeMeters = 700.0,
            horizontalAccuracyMeters = 2.0f,
            gpsSpeedMps = 20.0f,
            calculatedSpeedMps = 20.0f,
            bearingDegrees = 45f
        )

        val distance = LocationUtils.calculateHaversineDistance(
            farPoint.latitude, farPoint.longitude,
            target.latitude, target.longitude
        )

        assertTrue("Distance ($distance m) should be outside radius (${target.radiusMeters} m)", distance > target.radiusMeters)
    }
}
