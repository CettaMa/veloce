package com.example.gpsspeedlogger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingProfileTest {

    @Test
    fun fromNameOrDefault_resolvesKnownNames() {
        assertEquals(RecordingProfile.HIGH_ACCURACY, RecordingProfile.fromNameOrDefault("HIGH_ACCURACY"))
        assertEquals(RecordingProfile.ENDURANCE, RecordingProfile.fromNameOrDefault("ENDURANCE"))
    }

    @Test
    fun fromNameOrDefault_fallsBackToDefault() {
        assertEquals(RecordingProfile.DEFAULT, RecordingProfile.fromNameOrDefault("nonsense"))
        assertEquals(RecordingProfile.DEFAULT, RecordingProfile.fromNameOrDefault(null))
    }

    @Test
    fun profilesAreOrderedFromMostToLeastAggressive() {
        // Higher accuracy => shorter interval and less distance filtering.
        assertTrue(RecordingProfile.HIGH_ACCURACY.intervalMs < RecordingProfile.BALANCED.intervalMs)
        assertTrue(RecordingProfile.BALANCED.intervalMs < RecordingProfile.ENDURANCE.intervalMs)
        assertTrue(RecordingProfile.HIGH_ACCURACY.minUpdateDistanceMeters <= RecordingProfile.BALANCED.minUpdateDistanceMeters)
        assertTrue(RecordingProfile.BALANCED.minUpdateDistanceMeters <= RecordingProfile.ENDURANCE.minUpdateDistanceMeters)
    }
}
