package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class BatchExporterTest {

    @Test
    fun exportToZipStream_createsValidZipWithAllSessions() {
        val s1 = Session(id = "session-11111111", startedAtUtc = 1693414800000L, label = "Run 1")
        val s2 = Session(id = "session-22222222", startedAtUtc = 1693418400000L, label = "Run 2")

        val p1 = listOf(
            LocationPoint(sessionId = s1.id, timestampUtc = s1.startedAtUtc, latitude = 52.0, longitude = 13.0, altitudeMeters = 10.0, horizontalAccuracyMeters = 3f, gpsSpeedMps = 10f, calculatedSpeedMps = 10f, bearingDegrees = null)
        )
        val p2 = listOf(
            LocationPoint(sessionId = s2.id, timestampUtc = s2.startedAtUtc, latitude = 53.0, longitude = 14.0, altitudeMeters = 20.0, horizontalAccuracyMeters = 3f, gpsSpeedMps = 20f, calculatedSpeedMps = 20f, bearingDegrees = null)
        )

        val bundles = listOf(
            SessionExportBundle(s1, p1),
            SessionExportBundle(s2, p2)
        )

        val out = ByteArrayOutputStream()
        BatchExporter.exportToZipStream(out, bundles, ExportFormat.GPX)

        val zipIn = ZipInputStream(ByteArrayInputStream(out.toByteArray()))
        val entryNames = mutableListOf<String>()

        var entry = zipIn.nextEntry
        while (entry != null) {
            entryNames.add(entry.name)
            val bytes = zipIn.readBytes()
            assertTrue(bytes.isNotEmpty())
            entry = zipIn.nextEntry
        }

        assertEquals(2, entryNames.size)
        assertTrue(entryNames.any { it.contains("session-") && it.endsWith(".gpx") })
    }
}
