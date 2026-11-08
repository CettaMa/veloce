package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.FakeLocationPointDao
import com.example.gpsspeedlogger.data.FakeMarkerDao
import com.example.gpsspeedlogger.data.FakeSessionDao
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.data.SessionRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ImportExportRoundTripTest {

    private lateinit var pointDao: FakeLocationPointDao
    private lateinit var sessionDao: FakeSessionDao
    private lateinit var markerDao: FakeMarkerDao
    private lateinit var repository: SessionRepository

    @Before
    fun setUp() {
        pointDao = FakeLocationPointDao()
        sessionDao = FakeSessionDao(pointDao)
        markerDao = FakeMarkerDao()
        repository = SessionRepository(pointDao, sessionDao, markerDao)
    }

    private fun samplePoints(sessionId: String) = listOf(
        LocationPoint(
            sessionId = sessionId,
            timestampUtc = 1693414800000L,
            elapsedRealtimeNanos = 100_000_000_000L,
            latitude = 52.520008,
            longitude = 13.404954,
            altitudeMeters = 34.50,
            horizontalAccuracyMeters = 2.4f,
            gpsSpeedMps = 14.50f,
            calculatedSpeedMps = 14.50f,
            bearingDegrees = 178.5f,
            segmentIndex = 0,
            qualityFlags = 0
        ),
        LocationPoint(
            sessionId = sessionId,
            timestampUtc = 1693414802000L,
            elapsedRealtimeNanos = 102_000_000_000L,
            latitude = 52.520500,
            longitude = 13.405500,
            altitudeMeters = 35.20,
            horizontalAccuracyMeters = 2.8f,
            gpsSpeedMps = 16.20f,
            calculatedSpeedMps = 16.00f,
            bearingDegrees = 180.0f,
            segmentIndex = 0,
            qualityFlags = 0
        ),
        LocationPoint(
            sessionId = sessionId,
            timestampUtc = 1693414860000L,
            elapsedRealtimeNanos = 160_000_000_000L,
            latitude = 52.525000,
            longitude = 13.410000,
            altitudeMeters = 38.00,
            horizontalAccuracyMeters = 3.0f,
            gpsSpeedMps = 24.00f,
            calculatedSpeedMps = 24.00f,
            bearingDegrees = 185.0f,
            segmentIndex = 1,
            qualityFlags = 0
        )
    )

    private fun sampleMarkers(sessionId: String) = listOf(
        Marker(
            sessionId = sessionId,
            timestampUtc = 1693414802000L,
            type = MarkerType.LAP,
            label = "Lap 1 Split",
            latitude = 52.520500,
            longitude = 13.405500
        )
    )

    @Test
    fun csv_roundTrip_exportThenImport_preservesPointsWithinTolerance() {
        val originalSession = Session(
            id = "csv-roundtrip-1",
            startedAtUtc = 1693414800000L,
            endedAtUtc = 1693414860000L,
            label = "CSV Roundtrip Run",
            unitAtCapture = "KMH",
            segmentCount = 2,
            pointCount = 3
        )
        val originalPoints = samplePoints(originalSession.id)

        // 1. Export to CSV
        val out = ByteArrayOutputStream()
        CsvSerializer.exportToStream(out, originalSession, originalPoints)

        // 2. Parse from CSV
        val imported = CsvSerializer.parseFromStream(
            ByteArrayInputStream(out.toByteArray()),
            fallbackSessionId = "fallback-id"
        )

        // 3. Verify session
        assertEquals(originalSession.id, imported.session.id)
        assertEquals(originalSession.label, imported.session.label)
        assertEquals(originalSession.unitAtCapture, imported.session.unitAtCapture)
        assertEquals(originalPoints.size, imported.points.size)

        // 4. Verify point-for-point equality
        for (i in originalPoints.indices) {
            val expected = originalPoints[i]
            val actual = imported.points[i]

            assertEquals(expected.timestampUtc, actual.timestampUtc)
            assertEquals(expected.latitude, actual.latitude, 0.00001)
            assertEquals(expected.longitude, actual.longitude, 0.00001)
            assertEquals(expected.altitudeMeters, actual.altitudeMeters, 0.01)
            assertEquals(expected.horizontalAccuracyMeters, actual.horizontalAccuracyMeters, 0.01f)
            assertEquals(expected.gpsSpeedMps ?: 0f, actual.gpsSpeedMps ?: 0f, 0.01f)
            assertEquals(expected.bearingDegrees ?: 0f, actual.bearingDegrees ?: 0f, 0.1f)
            assertEquals(expected.segmentIndex, actual.segmentIndex)
        }
    }

    @Test
    fun gpx_roundTrip_exportThenImport_preservesPointsAndMarkersWithinTolerance() {
        val originalSession = Session(
            id = "gpx-roundtrip-1",
            startedAtUtc = 1693414800000L,
            endedAtUtc = 1693414860000L,
            label = "GPX Roundtrip Run"
        )
        val originalPoints = samplePoints(originalSession.id)
        val originalMarkers = sampleMarkers(originalSession.id)

        // 1. Export to GPX
        val out = ByteArrayOutputStream()
        GpxSerializer.exportToStream(out, originalSession, originalPoints, originalMarkers)

        // 2. Parse from GPX
        val imported = GpxSerializer.parseFromStream(
            ByteArrayInputStream(out.toByteArray()),
            fallbackSessionId = "fallback-gpx"
        )

        // 3. Verify session
        assertEquals(originalSession.label, imported.session.label)
        assertEquals(originalPoints.size, imported.points.size)
        assertEquals(originalMarkers.size, imported.markers.size)

        // 4. Verify points
        for (i in originalPoints.indices) {
            val expected = originalPoints[i]
            val actual = imported.points[i]

            assertEquals(expected.timestampUtc, actual.timestampUtc)
            assertEquals(expected.latitude, actual.latitude, 0.00001)
            assertEquals(expected.longitude, actual.longitude, 0.00001)
            assertEquals(expected.altitudeMeters, actual.altitudeMeters, 0.01)
            assertEquals(expected.horizontalAccuracyMeters, actual.horizontalAccuracyMeters, 0.01f)
            assertEquals(expected.gpsSpeedMps ?: 0f, actual.gpsSpeedMps ?: 0f, 0.01f)
            assertEquals(expected.bearingDegrees ?: 0f, actual.bearingDegrees ?: 0f, 0.1f)
            assertEquals(expected.segmentIndex, actual.segmentIndex)
        }

        // 5. Verify markers
        val expMarker = originalMarkers[0]
        val actMarker = imported.markers[0]
        assertEquals(expMarker.type, actMarker.type)
        assertEquals(expMarker.label, actMarker.label)
        assertEquals(expMarker.latitude, actMarker.latitude, 0.00001)
        assertEquals(expMarker.longitude, actMarker.longitude, 0.00001)
    }

    @Test
    fun sessionImporter_importsFileDirectlyIntoRepository() {
        runBlocking {
            val originalSession = Session(
                id = "repo-import-test",
                startedAtUtc = 1693414800000L,
                label = "Direct Repo Import"
            )
            val originalPoints = samplePoints(originalSession.id)
            val originalMarkers = sampleMarkers(originalSession.id)

            val out = ByteArrayOutputStream()
            GpxSerializer.exportToStream(out, originalSession, originalPoints, originalMarkers)

            val savedSession = SessionImporter.importFromStream(
                repository = repository,
                inputStream = ByteArrayInputStream(out.toByteArray()),
                originalFilename = "track.gpx"
            )

            assertNotNull(savedSession)
            val loadedSession = repository.getSession(savedSession.id)
            assertNotNull(loadedSession)
            assertEquals(3, loadedSession!!.pointCount)
            assertEquals(2, loadedSession.segmentCount)
            assertTrue(loadedSession.summaryJson != null && loadedSession.summaryJson!!.isNotEmpty())

            val loadedPoints = repository.getPointsSync(savedSession.id)
            assertEquals(3, loadedPoints.size)

            val loadedMarkers = repository.getMarkers(savedSession.id)
            assertEquals(1, loadedMarkers.size)
            assertEquals("Lap 1 Split", loadedMarkers[0].label)
        }
    }
}
