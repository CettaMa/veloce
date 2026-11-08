package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.MarkerType
import com.example.gpsspeedlogger.data.Session
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

object GpxSerializer {

    private fun getIsoFormatter(): SimpleDateFormat {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    /**
     * Serializes session points and markers into a valid GPX 1.1 XML document.
     */
    fun exportToStream(
        outputStream: OutputStream,
        session: Session?,
        points: List<LocationPoint>,
        markers: List<Marker> = emptyList(),
        appVersion: String = "1.0"
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            val isoFormat = getIsoFormatter()
            val sessionName = session?.label ?: session?.id ?: "GPS Speed Logger Track"
            val startTimeIso = points.firstOrNull()?.let { isoFormat.format(Date(it.timestampUtc)) }
                ?: isoFormat.format(Date(session?.startedAtUtc ?: System.currentTimeMillis()))

            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            writer.write(
                "<gpx version=\"1.1\" creator=\"GPS Speed Logger $appVersion\"\n" +
                        "     xmlns=\"http://www.topografix.com/GPX/1/1\"\n" +
                        "     xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n" +
                        "     xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n"
            )

            // Metadata
            writer.write("  <metadata>\n")
            writer.write("    <name>${escapeXml(sessionName)}</name>\n")
            writer.write("    <time>$startTimeIso</time>\n")
            writer.write("  </metadata>\n")

            // Waypoints (Markers)
            markers.forEach { marker ->
                val markerTime = isoFormat.format(Date(marker.timestampUtc))
                writer.write("  <wpt lat=\"${marker.latitude}\" lon=\"${marker.longitude}\">\n")
                writer.write("    <time>$markerTime</time>\n")
                if (!marker.label.isNullOrBlank()) {
                    writer.write("    <name>${escapeXml(marker.label)}</name>\n")
                }
                writer.write("    <type>${marker.type.name}</type>\n")
                writer.write("  </wpt>\n")
            }

            // Track & Segments
            writer.write("  <trk>\n")
            writer.write("    <name>${escapeXml(sessionName)}</name>\n")

            // Group points by segmentIndex
            val segments = points.groupBy { it.segmentIndex }.toSortedMap()
            if (segments.isEmpty() && points.isNotEmpty()) {
                writeSegment(writer, points, isoFormat)
            } else {
                segments.values.forEach { segPoints ->
                    writeSegment(writer, segPoints, isoFormat)
                }
            }

            writer.write("  </trk>\n")
            writer.write("</gpx>\n")
            writer.flush()
        }
    }

    private fun writeSegment(
        writer: OutputStreamWriter,
        points: List<LocationPoint>,
        isoFormat: SimpleDateFormat
    ) {
        writer.write("    <trkseg>\n")
        points.forEach { p ->
            val timeIso = isoFormat.format(Date(p.timestampUtc))
            val speed = p.gpsSpeedMps ?: p.calculatedSpeedMps

            writer.write("      <trkpt lat=\"${p.latitude}\" lon=\"${p.longitude}\">\n")
            writer.write("        <ele>${String.format(Locale.US, "%.2f", p.altitudeMeters)}</ele>\n")
            writer.write("        <time>$timeIso</time>\n")
            writer.write("        <extensions>\n")
            if (speed != null) {
                writer.write("          <speed>${String.format(Locale.US, "%.2f", speed)}</speed>\n")
            }
            writer.write("          <accuracy>${String.format(Locale.US, "%.2f", p.horizontalAccuracyMeters)}</accuracy>\n")
            if (p.bearingDegrees != null) {
                writer.write("          <course>${String.format(Locale.US, "%.1f", p.bearingDegrees)}</course>\n")
            }
            writer.write("        </extensions>\n")
            writer.write("      </trkpt>\n")
        }
        writer.write("    </trkseg>\n")
    }

    /**
     * Parses a GPX XML input stream into session, points, and markers using standard DOM parser.
     */
    fun parseFromStream(
        inputStream: InputStream,
        fallbackSessionId: String = UUID.randomUUID().toString()
    ): ImportedSessionData {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(inputStream)
        doc.documentElement.normalize()

        var sessionId = fallbackSessionId
        var sessionName: String? = null

        val metadataNodes = doc.getElementsByTagName("metadata")
        if (metadataNodes.length > 0) {
            val metaElem = metadataNodes.item(0) as? Element
            val nameNode = metaElem?.getElementsByTagName("name")?.item(0)
            if (nameNode != null) {
                sessionName = nameNode.textContent.trim()
            }
        }

        if (sessionName == null) {
            val trkNodes = doc.getElementsByTagName("trk")
            if (trkNodes.length > 0) {
                val trkElem = trkNodes.item(0) as? Element
                val nameNode = trkElem?.getElementsByTagName("name")?.item(0)
                if (nameNode != null) {
                    sessionName = nameNode.textContent.trim()
                }
            }
        }

        val markers = mutableListOf<Marker>()
        val wptNodes = doc.getElementsByTagName("wpt")
        val isoFormat = getIsoFormatter()

        for (i in 0 until wptNodes.length) {
            val wptElem = wptNodes.item(i) as? Element ?: continue
            val lat = wptElem.getAttribute("lat").toDoubleOrNull() ?: continue
            val lon = wptElem.getAttribute("lon").toDoubleOrNull() ?: continue
            val name = wptElem.getElementsByTagName("name").item(0)?.textContent?.trim()
            val typeStr = wptElem.getElementsByTagName("type").item(0)?.textContent?.trim()
            val timeStr = wptElem.getElementsByTagName("time").item(0)?.textContent?.trim()

            val timestamp = timeStr?.let { parseTime(it, isoFormat) } ?: System.currentTimeMillis()
            val type = try {
                if (typeStr != null) MarkerType.valueOf(typeStr.uppercase()) else MarkerType.WAYPOINT
            } catch (_: Exception) {
                MarkerType.WAYPOINT
            }

            markers.add(
                Marker(
                    sessionId = sessionId,
                    timestampUtc = timestamp,
                    type = type,
                    label = name,
                    latitude = lat,
                    longitude = lon
                )
            )
        }

        val points = mutableListOf<LocationPoint>()
        val trksegNodes = doc.getElementsByTagName("trkseg")

        for (segIdx in 0 until trksegNodes.length) {
            val segElem = trksegNodes.item(segIdx) as? Element ?: continue
            val trkptNodes = segElem.getElementsByTagName("trkpt")

            for (ptIdx in 0 until trkptNodes.length) {
                val ptElem = trkptNodes.item(ptIdx) as? Element ?: continue
                val lat = ptElem.getAttribute("lat").toDoubleOrNull() ?: continue
                val lon = ptElem.getAttribute("lon").toDoubleOrNull() ?: continue

                val ele = ptElem.getElementsByTagName("ele").item(0)?.textContent?.trim()?.toDoubleOrNull() ?: 0.0
                val timeStr = ptElem.getElementsByTagName("time").item(0)?.textContent?.trim()
                val timestamp = timeStr?.let { parseTime(it, isoFormat) }
                    ?: (points.lastOrNull()?.timestampUtc?.plus(1000L) ?: System.currentTimeMillis())

                val speed = ptElem.getElementsByTagName("speed").item(0)?.textContent?.trim()?.toFloatOrNull()
                val accuracy = ptElem.getElementsByTagName("accuracy").item(0)?.textContent?.trim()?.toFloatOrNull() ?: 5.0f
                val course = ptElem.getElementsByTagName("course").item(0)?.textContent?.trim()?.toFloatOrNull()

                points.add(
                    LocationPoint(
                        sessionId = sessionId,
                        timestampUtc = timestamp,
                        elapsedRealtimeNanos = timestamp * 1_000_000L,
                        latitude = lat,
                        longitude = lon,
                        altitudeMeters = ele,
                        horizontalAccuracyMeters = accuracy,
                        gpsSpeedMps = speed,
                        calculatedSpeedMps = speed,
                        bearingDegrees = course,
                        segmentIndex = segIdx
                    )
                )
            }
        }

        val sortedPoints = points.sortedBy { it.timestampUtc }
        val startUtc = sortedPoints.firstOrNull()?.timestampUtc ?: System.currentTimeMillis()
        val endUtc = sortedPoints.lastOrNull()?.timestampUtc ?: startUtc
        val segCount = if (trksegNodes.length > 0) trksegNodes.length else (sortedPoints.maxOfOrNull { it.segmentIndex } ?: 0) + 1

        val session = Session(
            id = sessionId,
            startedAtUtc = startUtc,
            endedAtUtc = endUtc,
            label = sessionName,
            unitAtCapture = "KMH",
            segmentCount = segCount,
            pointCount = sortedPoints.size
        )

        return ImportedSessionData(
            session = session,
            points = sortedPoints,
            markers = markers
        )
    }

    private fun parseTime(timeStr: String, isoFormat: SimpleDateFormat): Long? {
        return try {
            isoFormat.parse(timeStr)?.time
        } catch (_: Exception) {
            try {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(timeStr)?.time
            } catch (_: Exception) {
                timeStr.toLongOrNull()
            }
        }
    }

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
