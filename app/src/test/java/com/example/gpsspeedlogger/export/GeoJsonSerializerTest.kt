package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class GeoJsonSerializerTest {

    @Test
    fun export_producesValidRfc7946FeatureCollection() {
        val session = Session(
            id = "sess-geojson-1",
            startedAtUtc = 1693414800000L,
            label = "Silverstone Outing"
        )
        val points = listOf(
            LocationPoint(
                sessionId = session.id,
                timestampUtc = 1693414800000L,
                latitude = 52.0786,
                longitude = -1.0169,
                altitudeMeters = 150.0,
                horizontalAccuracyMeters = 2.0f,
                gpsSpeedMps = 20.0f,
                calculatedSpeedMps = 20.0f,
                bearingDegrees = 100f,
                segmentIndex = 0
            ),
            LocationPoint(
                sessionId = session.id,
                timestampUtc = 1693414802000L,
                latitude = 52.0790,
                longitude = -1.0150,
                altitudeMeters = 151.0,
                horizontalAccuracyMeters = 2.0f,
                gpsSpeedMps = 30.0f,
                calculatedSpeedMps = 30.0f,
                bearingDegrees = 105f,
                segmentIndex = 0
            )
        )
        val markers = listOf(
            Marker(
                sessionId = session.id,
                timestampUtc = 1693414800000L,
                type = MarkerType.LAP,
                label = "Start/Finish",
                latitude = 52.0786,
                longitude = -1.0169
            )
        )

        val out = ByteArrayOutputStream()
        GeoJsonSerializer.exportToStream(out, session, points, markers)

        val jsonStr = String(out.toByteArray(), StandardCharsets.UTF_8)
        val root = Json.parseToJsonElement(jsonStr).jsonObject

        assertEquals("FeatureCollection", root["type"]?.jsonPrimitive?.content)
        val features = root["features"]?.jsonArray
        assertNotNull(features)
        assertEquals(2, features!!.size) // 1 LineString + 1 Point

        // Feature 1: LineString
        val lineFeature = features[0].jsonObject
        assertEquals("Feature", lineFeature["type"]?.jsonPrimitive?.content)
        val geometry = lineFeature["geometry"]?.jsonObject
        assertEquals("LineString", geometry?.get("type")?.jsonPrimitive?.content)

        val coords = geometry?.get("coordinates")?.jsonArray
        assertNotNull(coords)
        assertEquals(2, coords!!.size)
        val coord1 = coords[0].jsonArray
        // RFC 7946 coordinates: [longitude, latitude, elevation]
        assertEquals(-1.0169, coord1[0].jsonPrimitive.double, 0.0001)
        assertEquals(52.0786, coord1[1].jsonPrimitive.double, 0.0001)
        assertEquals(150.0, coord1[2].jsonPrimitive.double, 0.1)

        val props = lineFeature["properties"]?.jsonObject
        assertNotNull(props)
        assertEquals(0, props!!["segmentIndex"]?.jsonPrimitive?.int)
        assertEquals(2, props["pointCount"]?.jsonPrimitive?.int)
        assertEquals(25.0, props["avgSpeedMps"]?.jsonPrimitive?.double ?: 0.0, 0.1)
        assertEquals(30.0, props["maxSpeedMps"]?.jsonPrimitive?.double ?: 0.0, 0.1)

        // Feature 2: Point (Marker)
        val pointFeature = features[1].jsonObject
        val pointGeom = pointFeature["geometry"]?.jsonObject
        assertEquals("Point", pointGeom?.get("type")?.jsonPrimitive?.content)
        val ptCoord = pointGeom?.get("coordinates")?.jsonArray
        assertEquals(-1.0169, ptCoord!![0].jsonPrimitive.double, 0.0001)
        assertEquals(52.0786, ptCoord[1].jsonPrimitive.double, 0.0001)

        val ptProps = pointFeature["properties"]?.jsonObject
        assertEquals("LAP", ptProps?.get("type")?.jsonPrimitive?.content)
        assertEquals("Start/Finish", ptProps?.get("label")?.jsonPrimitive?.content)
    }
}
