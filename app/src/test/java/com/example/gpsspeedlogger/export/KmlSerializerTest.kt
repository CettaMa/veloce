package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class KmlSerializerTest {

    @Test
    fun export_producesValidKml22Document() {
        val session = Session(
            id = "sess-kml-1",
            startedAtUtc = 1693414800000L,
            label = "Nurburgring Nordschleife"
        )
        val points = listOf(
            LocationPoint(
                sessionId = session.id,
                timestampUtc = 1693414800000L,
                latitude = 50.3356,
                longitude = 6.9475,
                altitudeMeters = 620.0,
                horizontalAccuracyMeters = 2.0f,
                gpsSpeedMps = 35.0f,
                calculatedSpeedMps = 35.0f,
                bearingDegrees = 45f,
                segmentIndex = 0
            ),
            LocationPoint(
                sessionId = session.id,
                timestampUtc = 1693414802000L,
                latitude = 50.3360,
                longitude = 6.9480,
                altitudeMeters = 621.5,
                horizontalAccuracyMeters = 2.0f,
                gpsSpeedMps = 38.0f,
                calculatedSpeedMps = 38.0f,
                bearingDegrees = 50f,
                segmentIndex = 0
            )
        )
        val markers = listOf(
            Marker(
                sessionId = session.id,
                timestampUtc = 1693414800000L,
                type = MarkerType.WAYPOINT,
                label = "Flugplatz",
                latitude = 50.3356,
                longitude = 6.9475
            )
        )

        val out = ByteArrayOutputStream()
        KmlSerializer.exportToStream(out, session, points, markers)

        val kmlXml = String(out.toByteArray(), StandardCharsets.UTF_8)

        // 1. Root and Namespace
        assertTrue(kmlXml.contains("<kml xmlns=\"http://www.opengis.net/kml/2.2\">"))
        assertTrue(kmlXml.contains("<Document>"))
        assertTrue(kmlXml.contains("<name>Nurburgring Nordschleife</name>"))

        // 2. LineString coordinates format (lon,lat,alt)
        assertTrue(kmlXml.contains("<LineString>"))
        assertTrue(kmlXml.contains("6.9475,50.3356,620.00 6.948,50.336,621.50"))

        // 3. Markers
        assertTrue(kmlXml.contains("<name>Flugplatz</name>"))
        assertTrue(kmlXml.contains("<Point>"))
        assertTrue(kmlXml.contains("<coordinates>6.9475,50.3356,0</coordinates>"))
    }
}
