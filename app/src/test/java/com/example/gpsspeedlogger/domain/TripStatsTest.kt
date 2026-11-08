package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.Session
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripStatsTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun summaryFor(distanceMeters: Double, durationSeconds: Long, maxMps: Float): String =
        json.encodeToString(
            SessionAnalytics.serializer(),
            SessionAnalytics(
                totalDistanceMeters = distanceMeters,
                totalDurationSeconds = durationSeconds,
                movingDurationSeconds = durationSeconds,
                maxSustainedMps = maxMps
            )
        )

    private fun session(id: String, startedAtUtc: Long, summary: String?) = Session(
        id = id,
        startedAtUtc = startedAtUtc,
        unitAtCapture = "KMH",
        summaryJson = summary
    )

    @Test
    fun emptyList_returnsEmptyStats() {
        val stats = TripStats.compute(emptyList())
        assertEquals(TripStats.EMPTY, stats)
    }

    @Test
    fun aggregatesAcrossSessions() {
        val now = 100_000_000L
        val sessions = listOf(
            session("a", now - 1000, summaryFor(1000.0, 60, 20f)),
            session("b", now - 2000, summaryFor(5000.0, 300, 40f)),
            session("c", now - 3000, summaryFor(2000.0, 120, 10f))
        )

        val stats = TripStats.compute(sessions, nowUtc = now)

        assertEquals(3, stats.sessionCount)
        assertEquals(8000.0, stats.totalDistanceMeters, 0.001)
        assertEquals(480L, stats.totalDurationSeconds)
        assertEquals(40f, stats.allTimeMaxMps, 0.001f)
        assertEquals("b", stats.allTimeMaxSessionId)
        assertEquals("b", stats.longestDistanceSessionId)
        assertEquals(5000.0, stats.longestDistanceMeters, 0.001)
    }

    @Test
    fun sessionsMissingSummary_areCountedButExcludedFromTotals() {
        val sessions = listOf(
            session("a", 1000, summaryFor(100.0, 10, 5f)),
            session("b", 2000, null)
        )

        val stats = TripStats.compute(sessions)

        assertEquals(2, stats.sessionCount)
        assertEquals(1, stats.sessionsMissingSummary)
        assertEquals(100.0, stats.totalDistanceMeters, 0.001)
    }

    @Test
    fun distanceWindows_onlyCountRecentSessions() {
        val now = 100L * 24 * 3600 * 1000 // day 100 in epoch-ms terms
        val sessions = listOf(
            session("recent", now - 1000, summaryFor(500.0, 60, 10f)),
            session("within30", now - 20L * 24 * 3600 * 1000, summaryFor(700.0, 60, 10f)),
            session("old", now - 60L * 24 * 3600 * 1000, summaryFor(900.0, 60, 10f))
        )

        val stats = TripStats.compute(sessions, nowUtc = now)

        assertEquals(500.0, stats.distanceLast7DaysMeters, 0.001)
        assertEquals(1200.0, stats.distanceLast30DaysMeters, 0.001)
        assertEquals(2100.0, stats.totalDistanceMeters, 0.001)
    }

    @Test
    fun corruptSummaryJson_treatedAsMissing() {
        val sessions = listOf(session("bad", 1000, "not valid json"))
        val stats = TripStats.compute(sessions)
        assertEquals(1, stats.sessionsMissingSummary)
        assertEquals(0.0, stats.totalDistanceMeters, 0.001)
        assertNull(stats.allTimeMaxSessionId)
    }
}
