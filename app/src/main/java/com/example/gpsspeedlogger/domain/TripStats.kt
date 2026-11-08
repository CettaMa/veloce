package com.example.gpsspeedlogger.domain

import com.example.gpsspeedlogger.data.Session
import kotlinx.serialization.json.Json

/**
 * All-time trip dashboard aggregates (Phase 6 §9.5), computed cheaply from
 * each session's cached [Session.summaryJson] — never by re-scanning raw
 * points across the whole history.
 */
data class TripStats(
    val sessionCount: Int,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Long,
    val totalMovingSeconds: Long,
    val allTimeMaxMps: Float,
    val allTimeMaxSessionId: String?,
    val longestDistanceSessionId: String?,
    val longestDistanceMeters: Double,
    val distanceLast7DaysMeters: Double,
    val distanceLast30DaysMeters: Double,
    /** Sessions whose summary hasn't been computed yet (e.g. killed mid-run); excluded from the totals above. */
    val sessionsMissingSummary: Int
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        val EMPTY = TripStats(0, 0.0, 0L, 0L, 0f, null, null, 0.0, 0.0, 0.0, 0)

        private const val DAY_MS = 24L * 3600 * 1000

        fun compute(sessions: List<Session>, nowUtc: Long = System.currentTimeMillis()): TripStats {
            if (sessions.isEmpty()) return EMPTY

            var totalDistance = 0.0
            var totalDuration = 0L
            var totalMoving = 0L
            var maxMps = 0f
            var maxSessionId: String? = null
            var longestDistId: String? = null
            var longestDist = 0.0
            var dist7 = 0.0
            var dist30 = 0.0
            var missing = 0

            val sevenDaysAgo = nowUtc - 7 * DAY_MS
            val thirtyDaysAgo = nowUtc - 30 * DAY_MS

            for (s in sessions) {
                val analytics = s.summaryJson?.let {
                    runCatching { json.decodeFromString(SessionAnalytics.serializer(), it) }.getOrNull()
                }
                if (analytics == null) {
                    missing++
                    continue
                }
                totalDistance += analytics.totalDistanceMeters
                totalDuration += analytics.totalDurationSeconds
                totalMoving += analytics.movingDurationSeconds
                if (analytics.kpiMaxMps > maxMps) {
                    maxMps = analytics.kpiMaxMps
                    maxSessionId = s.id
                }
                if (analytics.totalDistanceMeters > longestDist) {
                    longestDist = analytics.totalDistanceMeters
                    longestDistId = s.id
                }
                if (s.startedAtUtc >= sevenDaysAgo) dist7 += analytics.totalDistanceMeters
                if (s.startedAtUtc >= thirtyDaysAgo) dist30 += analytics.totalDistanceMeters
            }

            return TripStats(
                sessionCount = sessions.size,
                totalDistanceMeters = totalDistance,
                totalDurationSeconds = totalDuration,
                totalMovingSeconds = totalMoving,
                allTimeMaxMps = maxMps,
                allTimeMaxSessionId = maxSessionId,
                longestDistanceSessionId = longestDistId,
                longestDistanceMeters = longestDist,
                distanceLast7DaysMeters = dist7,
                distanceLast30DaysMeters = dist30,
                sessionsMissingSummary = missing
            )
        }
    }
}
