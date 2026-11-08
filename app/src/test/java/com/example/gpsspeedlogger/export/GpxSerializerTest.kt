package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class GpxSerializerTest {

    private fun sampleData(sessionId: String): Pair<List<LocationPoint>, List<Marker>> {
        val points = listOf(
            LocationPoint(
                sessionId = sessionId,
                timestampUtc = 1693414800000L, // 2023-08-30T17:00:00.000Z
                latitude = 52.5200,
                longitude = 13.4050,
                altitudeMeters = 34.2,
                horizontalAccuracyMeters = 2.5f,
                gpsSpeedMps = 15.0f,
                calculatedSpeedMps = 15.0f,
                bearingDegrees = 180.0f,
                segmentIndex = 0
            ),
            LocationPoint(
                sessionId = sessionId,
                timestampUtc = 1693414805000L, // 2023-08-30T17:00:05.000Z
                latitude = 52.5210,
                longitude = 13.4060,
                altitudeMeters = 35.0,
                horizontalAccuracyMeters = 3.0f,
                gpsSpeedMps = 18.2f,
                calculatedSpeedMps = 18.0f,
                bearingDegrees = 185.0f,
                segmentIndex = 0
            ),
            LocationPoint(
                sessionId = sessionId,
                timestampUtc = 1693414860000L, // 2023-08-30T17:01:00.000Z (new segment after pause)
                latitude = 52.5250,
                longitude = 13.4100,
                altitudeMeters = 36.0,
                horizontalAccuracyMeters = 2.0f,
                gpsSpeedMps = 22.0f,
                calculatedSpeedMps = 22.0f,
                bearingDegrees = 190.0f,
                segmentIndex = 1
            )
        )

        val markers = listOf(
            Marker(
                sessionId = sessionId,
                timestampUtc = 1693414805000L,
                type = MarkerType.LAP,
                label = "Lap 1",
                latitude = 52.5210,
                longitude = 13.4060
            )
        )

        return points to markers
    }

    @Test
    fun export_producesGpx11_withSegmentsAndExtensions() {
        val session = Session(
            id = "sess-gpx-1",
            startedAtUtc = 1693414800000L,
            label = "Berlin Sprint"
        )
        val (points, markers) = sampleData(session.id)

        val out = ByteArrayOutputStream()
        GpxSerializer.exportToStream(
            outputStream = out,
            session = session,
            points = points,
            markers = markers,
            appVersion = "1.0"
        )

        val gpxXml = String(out.toByteArray(), StandardCharsets.UTF_8)

        // 1. Schema check
        assertTrue("Must contain gpx version 1.1", gpxXml.contains("<gpx version=\"1.1\""))
        assertTrue("Must declare GPX 1.1 namespace", gpxXml.contains("xmlns=\"http://www.topografix.com/GPX/1/1\""))
        assertTrue("Must have schema location", gpxXml.contains("http://www.topografix.com/GPX/1/1/gpx.xsd"))

        // 2. Metadata & Name
        assertTrue(gpxXml.contains("<name>Berlin Sprint</name>"))
        assertTrue(gpxXml.contains("<time>2023-08-30T17:00:00.000Z</time>"))

        // 3. Waypoint (Marker)
        assertTrue(gpxXml.contains("<wpt lat=\"52.521\" lon=\"13.406\">"))
        assertTrue(gpxXml.contains("<name>Lap 1</name>"))
        assertTrue(gpxXml.contains("<type>LAP</type>"))

        // 4. Two separate trkseg blocks for the two segments
        val trksegCount = gpxXml.split("<trkseg>").size - 1
        assertEquals(2, trksegCount)

        // 5. trkpt extensions: speed, accuracy, course
        assertTrue(gpxXml.contains("<ele>34.20</ele>"))
        assertTrue(gpxXml.contains("<speed>15.00</speed>"))
        assertTrue(gpxXml.contains("<accuracy>2.50</accuracy>"))
        assertTrue(gpxXml.contains("<course>180.0</course>"))
    }

    @Test
    fun parse_reconstructsPointsAndMarkersFromGpx() {
        val rawGpx = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="GPS Speed Logger" xmlns="http://www.topografix.com/GPX/1/1">
              <metadata>
                <name>Monza Hot Lap</name>
                <time>2023-08-30T17:00:00.000Z</time>
              </metadata>
              <wpt lat="45.6189" lon="9.2811">
                <time>2023-08-30T17:01:20.000Z</time>
                <name>Turn 1</name>
                <type>WAYPOINT</type>
              </wpt>
              <trk>
                <name>Monza Hot Lap</name>
                <trkseg>
                  <trkpt lat="45.6189" lon="9.2811">
                    <ele>162.0</ele>
                    <time>2023-08-30T17:00:00.000Z</time>
                    <extensions>
                      <speed>45.5</speed>
                      <accuracy>1.8</accuracy>
                      <course>45.0</course>
                    </extensions>
                  </trkpt>
                  <trkpt lat="45.6200" lon="9.2825">
                    <ele>163.0</ele>
                    <time>2023-08-30T17:00:05.000Z</time>
                    <extensions>
                      <speed>52.0</speed>
                      <accuracy>1.5</accuracy>
                      <course>46.0</course>
                    </extensions>
                  </trkpt>
                </trkseg>
                <trkseg>
                  <trkpt lat="45.6250" lon="9.2890">
                    <ele>165.0</ele>
                    <time>2023-08-30T17:02:00.000Z</time>
                    <extensions>
                      <speed>60.0</speed>
                      <accuracy>2.0</accuracy>
                      <course>50.0</course>
                    </extensions>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val parsed = GpxSerializer.parseFromStream(
            ByteArrayInputStream(rawGpx.toByteArray(StandardCharsets.UTF_8)),
            fallbackSessionId = "monza-1"
        )

        assertNotNull(parsed)
        assertEquals("Monza Hot Lap", parsed.session.label)
        assertEquals(3, parsed.points.size)
        assertEquals(1, parsed.markers.size)
        assertEquals(2, parsed.session.segmentCount)

        // Point 1
        val p1 = parsed.points[0]
        assertEquals(45.6189, p1.latitude, 0.0001)
        assertEquals(9.2811, p1.longitude, 0.0001)
        assertEquals(162.0, p1.altitudeMeters, 0.1)
        assertEquals(45.5f, p1.gpsSpeedMps ?: 0f, 0.1f)
        assertEquals(1.8f, p1.horizontalAccuracyMeters, 0.1f)
        assertEquals(45.0f, p1.bearingDegrees ?: 0f, 0.1f)
        assertEquals(0, p1.segmentIndex)

        // Point 3 (in segment 1)
        val p3 = parsed.points[2]
        assertEquals(45.6250, p3.latitude, 0.0001)
        assertEquals(1, p3.segmentIndex)

        // Marker
        val m = parsed.markers[0]
        assertEquals("Turn 1", m.label)
        assertEquals(MarkerType.WAYPOINT, m.type)
        assertEquals(45.6189, m.latitude, 0.0001)
        assertEquals(9.2811, m.longitude, 0.0001)
    }
}
