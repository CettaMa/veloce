package com.example.gpsspeedlogger.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

/**
 * Single entry point to the database. The ViewModel, the location service,
 * and the exporters all go through this repository; never the DAOs directly.
 */
class SessionRepository(
    private val pointDao: LocationPointDao,
    private val sessionDao: SessionDao,
    private val markerDao: MarkerDao
) {

    // ---- Session metadata ---------------------------------------------------

    /** Live, ordered session list (newest first). */
    val sessions: Flow<List<Session>> = sessionDao.observeAll()

    fun observeSession(sessionId: String): Flow<Session?> = sessionDao.observeById(sessionId)

    suspend fun getSession(sessionId: String): Session? = sessionDao.getById(sessionId)

    /** Live point count for a session (for the live HUD deck). */
    fun pointCountFlow(sessionId: String): Flow<Int> = pointDao.getPointCountForSession(sessionId)

    /** Create the sessions row BEFORE the first fix so a zero-fix run still shows up. */
    suspend fun createSession(
        id: String,
        startedAtUtc: Long,
        unitAtCapture: String = "KMH"
    ) {
        sessionDao.insert(
            Session(
                id = id,
                startedAtUtc = startedAtUtc,
                unitAtCapture = unitAtCapture
            )
        )
    }

    /** Idempotent: ensures the sessions row exists (used on START_STICKY restart). */
    suspend fun ensureSessionExists(id: String, unitAtCapture: String = "KMH") {
        if (sessionDao.getById(id) == null) {
            sessionDao.insert(
                Session(id = id, startedAtUtc = System.currentTimeMillis(), unitAtCapture = unitAtCapture)
            )
        }
    }

    suspend fun endSession(
        id: String,
        endedAtUtc: Long,
        segmentCount: Int,
        summaryJson: String?
    ) {
        val existing = sessionDao.getById(id) ?: return
        sessionDao.update(
            existing.copy(
                endedAtUtc = endedAtUtc,
                segmentCount = segmentCount,
                pointCount = pointDao.getPointCountForSessionSync(id),
                summaryJson = summaryJson
            )
        )
    }

    suspend fun updateSessionSummary(id: String, summaryJson: String, segmentCount: Int) {
        val existing = sessionDao.getById(id) ?: return
        sessionDao.update(existing.copy(summaryJson = summaryJson, segmentCount = segmentCount))
    }

    // ---- Points --------------------------------------------------------------

    fun getPoints(sessionId: String): Flow<List<LocationPoint>> = pointDao.getPointsForSession(sessionId)

    suspend fun getPointsSync(sessionId: String): List<LocationPoint> = pointDao.getPointsForSessionSync(sessionId)

    suspend fun getPointsDownsampled(sessionId: String, modulo: Int): List<LocationPoint> =
        pointDao.getPointsForSessionDownsampled(sessionId, modulo)

    suspend fun addPoint(point: LocationPoint) = pointDao.insert(point)

    suspend fun addPoints(points: List<LocationPoint>) = pointDao.insertAll(points)

    suspend fun getLastPointForSession(sessionId: String): LocationPoint? =
        pointDao.getLastPointForSessionSync(sessionId)

    suspend fun getPointCount(sessionId: String): Int = pointDao.getPointCountForSessionSync(sessionId)

    suspend fun getSessionStartTime(sessionId: String): Long? =
        pointDao.getSessionStartTime(sessionId).firstOrNull()

    /** Flow of the session's first fix time (for the live elapsed timer). */
    fun sessionStartTimeFlow(sessionId: String): Flow<Long?> = pointDao.getSessionStartTime(sessionId)

    // ---- Deletion: session row cascades to points via FK ----------------------

    suspend fun deleteSession(sessionId: String) = sessionDao.delete(sessionId)

    suspend fun deleteSessions(sessionIds: Set<String>) = sessionDao.deleteAll(sessionIds)

    /** Wipes every session (and, via cascade, every point/marker) from the device. */
    suspend fun deleteAllSessions() = sessionDao.deleteEverything()

    suspend fun renameSession(sessionId: String, label: String?) = sessionDao.updateLabel(sessionId, label)

    suspend fun getSessionCount(): Int = sessionDao.count()

    suspend fun getMissingSummaryCount(): Int = sessionDao.countMissingSummary()

    // ---- Markers --------------------------------------------------------------

    suspend fun addMarker(marker: Marker): Long = markerDao.insert(marker)

    fun observeMarkers(sessionId: String): Flow<List<Marker>> = markerDao.observeForSession(sessionId)

    suspend fun getMarkers(sessionId: String): List<Marker> = markerDao.getForSession(sessionId)
}