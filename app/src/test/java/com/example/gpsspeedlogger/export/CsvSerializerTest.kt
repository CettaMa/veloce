package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.domain.FilterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class CsvSerializerTest {

    private fun samplePoints(sessionId: String) = listOf(
        LocationPoint(
            sessionId = sessionId,
            timestampUtc = 1693414800000L, // 2023-08-30T17:00:00.000Z
            elapsedRealtimeNanos = 100_000_000_000L,
            latitude = 37.7749,
            longitude = -122.4194,
            altitudeMeters = 15.5,
            horizontalAccuracyMeters = 3.2f,
            gpsSpeedMps = 12.5f,
            calculatedSpeedMps = 12.4f,
            bearingDegrees = 90.0f,
            segmentIndex = 0,
            qualityFlags = 0
        ),
        LocationPoint(
            sessionId = sessionId,
            timestampUtc = 1693414802000L, // 2023-08-30T17:00:02.000Z
            elapsedRealtimeNanos = 102_000_000_000L,
            latitude = 37.7751,
            longitude = -122.4190,
            altitudeMeters = 16.0,
            horizontalAccuracyMeters = 2.8f,
            gpsSpeedMps = 25.0f,
            calculatedSpeedMps = 24.8f,
            bearingDegrees = 95.0f,
            segmentIndex = 1,
            qualityFlags = 1
        )
    )

    @Test
    fun export_containsBom_metadata_headers_andIsoTimestamps() {
        val session = Session(
            id = "test-session-12345",
            startedAtUtc = 1693414800000L,
            label = "Track Run Alpha",
            unitAtCapture = "KMH"
        )
        val points = samplePoints(session.id)
        val filterConfig = FilterConfig(maxAccuracyMeters = 20f, maxPlausibleMps = 100f, minDisplacementFactor = 0.5f)

        val out = ByteArrayOutputStream()
        CsvSerializer.exportToStream(
            outputStream = out,
            session = session,
            points = points,
            filterConfig = filterConfig,
            appVersion = "1.0",
            deviceInfo = "Google Pixel 8"
        )

        val csvString = String(out.toByteArray(), StandardCharsets.UTF_8)

        // 1. Starts with UTF-8 BOM
        assertTrue("Must start with UTF-8 BOM", csvString.startsWith("\uFEFF"))

        // 2. Metadata comments
        assertTrue(csvString.contains("# App: GPS Speed Logger v1.0"))
        assertTrue(csvString.contains("# Device: Google Pixel 8"))
        assertTrue(csvString.contains("# Session ID: test-session-12345"))
        assertTrue(csvString.contains("# Label: Track Run Alpha"))
        assertTrue(csvString.contains("# Unit: KMH"))
        assertTrue(csvString.contains("# Filter Config: maxAccuracy=20.0m, maxPlausible=100.0m/s, minDisplacement=0.5"))
        assertTrue(csvString.contains("# Points: 2"))

        // 3. Header row
        assertTrue(csvString.contains("timestamp_utc,timestamp_iso8601,elapsed_realtime_ns,segment_index,quality_flags,latitude,longitude,altitude_m,accuracy_m,gps_speed_mps,gps_speed_kmh,gps_speed_mph,gps_speed_knots,calc_speed_mps,calc_speed_kmh,calc_speed_mph,calc_speed_knots,bearing_deg"))

        // 4. ISO-8601 format verification
        assertTrue(csvString.contains("2023-08-30T17:00:00.000Z"))
        assertTrue(csvString.contains("2023-08-30T17:00:02.000Z"))

        // 5. Segments and quality flags
        assertTrue(csvString.contains(",0,0,37.7749,-122.4194"))
        assertTrue(csvString.contains(",1,1,37.7751,-122.419"))
    }

    @Test
    fun parse_reconstructsSessionAndPoints() {
        val rawCsv = """
            # App: GPS Speed Logger v1.0
            # Session ID: parsed-sess-99
            # Label: Evening Run
            # Unit: MPH
            # Points: 2
            timestamp_utc,timestamp_iso8601,elapsed_realtime_ns,segment_index,quality_flags,latitude,longitude,altitude_m,accuracy_m,gps_speed_mps,gps_speed_kmh,gps_speed_mph,gps_speed_knots,calc_speed_mps,calc_speed_kmh,calc_speed_mph,calc_speed_knots,bearing_deg
            1693414800000,2023-08-30T17:00:00.000Z,100000000000,0,0,37.7749,-122.4194,15.5,3.2,12.50,45.00,27.96,24.30,12.40,44.64,27.74,24.10,90.0
            1693414802000,2023-08-30T17:00:02.000Z,102000000000,1,2,37.7751,-122.4190,16.0,2.8,25.00,90.00,55.92,48.60,24.80,89.28,55.48,48.21,95.0
        """.trimIndent()

        val parsed = CsvSerializer.parseFromStream(ByteArrayInputStream(rawCsv.toByteArray(StandardCharsets.UTF_8)))
        assertNotNull(parsed)
        assertEquals("parsed-sess-99", parsed.session.id)
        assertEquals("Evening Run", parsed.session.label)
        assertEquals("MPH", parsed.session.unitAtCapture)
        assertEquals(2, parsed.session.segmentCount)
        assertEquals(2, parsed.points.size)

        val p1 = parsed.points[0]
        assertEquals(1693414800000L, p1.timestampUtc)
        assertEquals(100_000_000_000L, p1.elapsedRealtimeNanos)
        assertEquals(37.7749, p1.latitude, 0.0001)
        assertEquals(-122.4194, p1.longitude, 0.0001)
        assertEquals(15.5, p1.altitudeMeters, 0.01)
        assertEquals(3.2f, p1.horizontalAccuracyMeters, 0.01f)
        assertEquals(12.5f, p1.gpsSpeedMps ?: 0f, 0.01f)
        assertEquals(0, p1.segmentIndex)
        assertEquals(0, p1.qualityFlags)

        val p2 = parsed.points[1]
        assertEquals(1, p2.segmentIndex)
        assertEquals(2, p2.qualityFlags)
    }

    @Test
    fun parse_legacyCsvFormat_handlesMissingColumnsGracefully() {
        val legacyCsv = """
            timestamp_utc,latitude,longitude,altitude_m,accuracy_m,gps_speed_mps,gps_speed_kmh,gps_speed_mph,gps_speed_knots,calc_speed_mps,calc_speed_kmh,calc_speed_mph,calc_speed_knots,bearing_deg
            1693414800000,52.5200,13.4050,45.0,4.0,10.0,36.0,22.37,19.44,10.0,36.0,22.37,19.44,180.0
        """.trimIndent()

        val parsed = CsvSerializer.parseFromStream(
            ByteArrayInputStream(legacyCsv.toByteArray(StandardCharsets.UTF_8)),
            fallbackSessionId = "fallback-1"
        )
        assertEquals("fallback-1", parsed.session.id)
        assertEquals(1, parsed.points.size)
        val p = parsed.points[0]
        assertEquals(52.5200, p.latitude, 0.0001)
        assertEquals(13.4050, p.longitude, 0.0001)
        assertEquals(0, p.segmentIndex)
        assertEquals(0, p.qualityFlags)
        assertEquals(1693414800000L * 1_000_000L, p.elapsedRealtimeNanos)
    }

    @Test
    fun export_writesLandmarkMarkerOnMatchingPointRow() {
        val session = Session(
            id = "sess-marker-1",
            startedAtUtc = 1693414800000L,
            endedAtUtc = 1693414802000L,
            pointCount = 2
        )
        val points = samplePoints(session.id)
        val markers = listOf(
            Marker(
                sessionId = session.id,
                timestampUtc = 1693414802000L,
                type = MarkerType.LANDMARK,
                label = "Gate, North",
                latitude = 37.7751,
                longitude = -122.4190
            )
        )

        val out = ByteArrayOutputStream()
        CsvSerializer.exportToStream(
            outputStream = out,
            session = session,
            points = points,
            markers = markers
        )

        val csv = String(out.toByteArray(), StandardCharsets.UTF_8)
        assertTrue(csv.contains("# Markers: 1"))
        assertTrue(csv.contains(",bearing_deg,marker_type,marker_label\n"))

        val lines = csv.lines()
        // First point row has no markers, ends with trailing empty marker columns (,,)
        val firstPointLine = lines.first { it.startsWith("1693414800000,") }
        assertTrue("First point row should have empty marker columns", firstPointLine.endsWith(",,"))

        // Second point row matches the marker timestamp, ends with ,LANDMARK,"Gate, North"
        val secondPointLine = lines.first { it.startsWith("1693414802000,") }
        assertTrue(
            "Second point row should contain escaped marker label",
            secondPointLine.endsWith(",LANDMARK,\"Gate, North\"")
        )
    }

    @Test
    fun roundTrip_preservesMarkers() {
        val session = Session(
            id = "sess-marker-rt",
            startedAtUtc = 1693414800000L,
            endedAtUtc = 1693414802000L,
            pointCount = 2
        )
        val points = samplePoints(session.id)
        // Marker timestamp is 500ms off from 1693414802000L; nearest point is points[1]
        val markers = listOf(
            Marker(
                sessionId = session.id,
                timestampUtc = 1693414802500L,
                type = MarkerType.LANDMARK,
                label = "Gate, North",
                latitude = 37.7751,
                longitude = -122.4190
            )
        )

        val out = ByteArrayOutputStream()
        CsvSerializer.exportToStream(
            outputStream = out,
            session = session,
            points = points,
            markers = markers
        )

        val parsed = CsvSerializer.parseFromStream(
            ByteArrayInputStream(out.toByteArray()),
            fallbackSessionId = "fallback-id"
        )

        assertEquals(1, parsed.markers.size)
        val m = parsed.markers[0]
        assertEquals(session.id, m.sessionId)
        assertEquals(MarkerType.LANDMARK, m.type)
        assertEquals("Gate, North", m.label)
        // Snapped to nearest point timestamp
        assertEquals(1693414802000L, m.timestampUtc)
        assertEquals(37.7751, m.latitude, 0.0001)
        assertEquals(-122.4190, m.longitude, 0.0001)
    }
}
