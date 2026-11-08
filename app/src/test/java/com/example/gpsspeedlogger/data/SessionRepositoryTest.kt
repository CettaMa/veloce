package com.example.gpsspeedlogger.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SessionRepositoryTest {

    private lateinit var pointDao: FakeLocationPointDao
    private lateinit var sessionDao: FakeSessionDao
    private lateinit var markerDao: FakeMarkerDao
    private lateinit var repo: SessionRepository

    @Before
    fun setUp() {
        pointDao = FakeLocationPointDao()
        sessionDao = FakeSessionDao(pointDao)
        markerDao = FakeMarkerDao()
        repo = SessionRepository(pointDao, sessionDao, markerDao)
    }

    private fun point(sessionId: String, ts: Long, seg: Int = 0) = LocationPoint(
        sessionId = sessionId,
        timestampUtc = ts,
        elapsedRealtimeNanos = ts * 1_000_000L,
        latitude = 52.0,
        longitude = 13.0,
        altitudeMeters = 100.0,
        horizontalAccuracyMeters = 5f,
        gpsSpeedMps = 10f,
        calculatedSpeedMps = 10f,
        bearingDegrees = null,
        segmentIndex = seg
    )

    @Test
    fun createSession_thenDelete_cascadesPoints() {
        runBlocking {
            repo.createSession("s1", 1000)
            repo.addPoints(listOf(point("s1", 1000), point("s1", 2000)))

            assertNotNull(repo.getSession("s1"))
            assertEquals(2, repo.getPointCount("s1"))

            // Cascade delete: session row removed, points follow via FK.
            repo.deleteSession("s1")
            assertNull(repo.getSession("s1"))
            assertEquals(0, repo.getPointCount("s1"))
        }
    }

    @Test
    fun sessionsOrderedNewestFirst() {
        runBlocking {
            repo.createSession("older", 1000)
            repo.createSession("newer", 5000)
            val all = repo.sessions.first()
            assertEquals(listOf("newer", "older"), all.map { it.id })
        }
    }

    @Test
    fun addPoints_batchInsertsAll_inOrder() {
        runBlocking {
            repo.createSession("s1", 1000)
            val pts = (1..10).map { point("s1", it * 1000L) }
            repo.addPoints(pts)

            val stored = repo.getPointsSync("s1")
            assertEquals(10, stored.size)
            // Insert order preserved.
            assertTrue(stored.zipWithNext().all { (a, b) -> a.timestampUtc <= b.timestampUtc })
        }
    }

    @Test
    fun endSession_writesSummaryAndCounts() {
        runBlocking {
            repo.createSession("s1", 1000)
            repo.addPoints(listOf(point("s1", 1000), point("s1", 2000)))
            repo.endSession("s1", endedAtUtc = 9000, segmentCount = 2, summaryJson = "{}")

            val s = repo.getSession("s1")
            assertNotNull(s)
            assertEquals(9000L, s!!.endedAtUtc)
            assertEquals(2, s.segmentCount)
            assertEquals(2, s.pointCount)
            assertEquals("{}", s.summaryJson)
        }
    }

    @Test
    fun ensureSessionExists_isIdempotent() {
        runBlocking {
            repo.ensureSessionExists("dup")
            repo.ensureSessionExists("dup")
            assertEquals(1, repo.getSessionCount())
        }
    }

    @Test
    fun renameSession_updatesLabel() {
        runBlocking {
            repo.createSession("s1", 1000)
            repo.renameSession("s1", "Track Day")
            assertEquals("Track Day", repo.getSession("s1")?.label)

            repo.renameSession("s1", null)
            assertNull(repo.getSession("s1")?.label)
        }
    }

    @Test
    fun deleteAllSessions_wipesEverythingIncludingPoints() {
        runBlocking {
            repo.createSession("s1", 1000)
            repo.createSession("s2", 2000)
            repo.addPoints(listOf(point("s1", 1000), point("s2", 2000)))

            repo.deleteAllSessions()

            assertEquals(0, repo.getSessionCount())
            assertEquals(0, repo.getPointCount("s1"))
            assertEquals(0, repo.getPointCount("s2"))
        }
    }
}

class FakeSessionDao(private val pointDao: FakeLocationPointDao) : SessionDao {
    private val sessionsMap = mutableMapOf<String, Session>()
    private val sessionsFlow = MutableStateFlow<List<Session>>(emptyList())

    private fun emit() {
        sessionsFlow.value = sessionsMap.values.sortedByDescending { it.startedAtUtc }
    }

    override suspend fun insert(session: Session) {
        if (!sessionsMap.containsKey(session.id)) {
            sessionsMap[session.id] = session
            emit()
        }
    }

    override fun observeAll(): Flow<List<Session>> = sessionsFlow

    override suspend fun getAll(): List<Session> = sessionsMap.values.sortedByDescending { it.startedAtUtc }

    override suspend fun getById(sessionId: String): Session? = sessionsMap[sessionId]

    override fun observeById(sessionId: String): Flow<Session?> =
        sessionsFlow.map { list -> list.firstOrNull { it.id == sessionId } }

    override suspend fun update(session: Session) {
        sessionsMap[session.id] = session
        emit()
    }

    override suspend fun updateLabel(sessionId: String, label: String?) {
        sessionsMap[sessionId]?.let {
            sessionsMap[sessionId] = it.copy(label = label)
            emit()
        }
    }

    override suspend fun deleteEverything() {
        sessionsMap.keys.toList().forEach { pointDao.deleteSession(it) }
        sessionsMap.clear()
        emit()
    }

    override suspend fun delete(sessionId: String) {
        sessionsMap.remove(sessionId)
        pointDao.deleteSession(sessionId)
        emit()
    }

    override suspend fun deleteAll(sessionIds: Collection<String>) {
        sessionIds.forEach {
            sessionsMap.remove(it)
            pointDao.deleteSession(it)
        }
        emit()
    }

    override suspend fun count(): Int = sessionsMap.size

    override suspend fun totalPoints(): Int = sessionsMap.values.sumOf { it.pointCount }

    override suspend fun countMissingSummary(): Int = sessionsMap.values.count { it.summaryJson == null }
}

class FakeLocationPointDao : LocationPointDao {
    private val pointsList = mutableListOf<LocationPoint>()
    private val pointsFlow = MutableStateFlow<List<LocationPoint>>(emptyList())

    private fun emit() {
        pointsFlow.value = pointsList.toList()
    }

    override suspend fun insert(point: LocationPoint) {
        pointsList.add(point)
        emit()
    }

    override suspend fun insertAll(points: List<LocationPoint>) {
        pointsList.addAll(points)
        emit()
    }

    override suspend fun upsertAll(points: List<LocationPoint>) {
        pointsList.addAll(points)
        emit()
    }

    override fun getPointsForSession(sessionId: String): Flow<List<LocationPoint>> =
        pointsFlow.map { list -> list.filter { it.sessionId == sessionId }.sortedBy { it.timestampUtc } }

    override suspend fun getPointsForSessionSync(sessionId: String): List<LocationPoint> =
        pointsList.filter { it.sessionId == sessionId }.sortedBy { it.timestampUtc }

    override fun getLastPoint(): Flow<LocationPoint?> =
        pointsFlow.map { list -> list.maxByOrNull { it.timestampUtc } }

    override suspend fun getLastPointForSessionSync(sessionId: String): LocationPoint? =
        pointsList.filter { it.sessionId == sessionId }.maxByOrNull { it.timestampUtc }

    override fun getPointCountForSession(sessionId: String): Flow<Int> =
        pointsFlow.map { list -> list.count { it.sessionId == sessionId } }

    override suspend fun getPointCountForSessionSync(sessionId: String): Int =
        pointsList.count { it.sessionId == sessionId }

    override fun getAllSessionIds(): Flow<List<String>> =
        pointsFlow.map { list -> list.map { it.sessionId }.distinct() }

    override fun getSessionStartTime(sessionId: String): Flow<Long?> =
        pointsFlow.map { list -> list.filter { it.sessionId == sessionId }.minOfOrNull { it.timestampUtc } }

    override suspend fun deleteSession(sessionId: String) {
        pointsList.removeAll { it.sessionId == sessionId }
        emit()
    }

    override suspend fun deleteSessions(sessionIds: Collection<String>) {
        pointsList.removeAll { it.sessionId in sessionIds }
        emit()
    }

    override suspend fun getPointsForSessionDownsampled(sessionId: String, modulo: Int): List<LocationPoint> {
        val filtered = pointsList.filter { it.sessionId == sessionId }.sortedBy { it.timestampUtc }
        return filtered.filterIndexed { index, _ -> index % modulo == 0 || index == filtered.lastIndex }
    }
}

class FakeMarkerDao : MarkerDao {
    private val markersList = mutableListOf<Marker>()
    private val markersFlow = MutableStateFlow<List<Marker>>(emptyList())

    private fun emit() {
        markersFlow.value = markersList.toList()
    }

    override suspend fun insert(marker: Marker): Long {
        markersList.add(marker)
        emit()
        return marker.id
    }

    override fun observeForSession(sessionId: String): Flow<List<Marker>> =
        markersFlow.map { list -> list.filter { it.sessionId == sessionId }.sortedBy { it.timestampUtc } }

    override suspend fun getForSession(sessionId: String): List<Marker> =
        markersList.filter { it.sessionId == sessionId }.sortedBy { it.timestampUtc }

    override suspend fun deleteForSession(sessionId: String) {
        markersList.removeAll { it.sessionId == sessionId }
        emit()
    }
}