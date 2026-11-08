package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.Session
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object KmlSerializer {

    private fun getIsoFormatter(): SimpleDateFormat {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    /**
     * Serializes session tracks and markers into standard KML 2.2 for Google Earth.
     */
    fun exportToStream(
        outputStream: OutputStream,
        session: Session?,
        points: List<LocationPoint>,
        markers: List<Marker> = emptyList()
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            val sessionName = session?.label ?: session?.id ?: "GPS Speed Logger Track"
            val isoFormat = getIsoFormatter()

            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            writer.write("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
            writer.write("  <Document>\n")
            writer.write("    <name>${escapeXml(sessionName)}</name>\n")
            writer.write("    <description>Exported from GPS Speed Logger</description>\n")

            // Styles
            writer.write("    <Style id=\"trackLine\">\n")
            writer.write("      <LineStyle>\n")
            writer.write("        <color>ff00ffff</color>\n") // aabbggrr -> amber / cyan
            writer.write("        <width>4</width>\n")
            writer.write("      </LineStyle>\n")
            writer.write("    </Style>\n")

            writer.write("    <Folder>\n")
            writer.write("      <name>Track Segments</name>\n")

            val segments = points.groupBy { it.segmentIndex }.toSortedMap()
            for ((segIndex, segPoints) in segments) {
                if (segPoints.isEmpty()) continue

                val segStart = isoFormat.format(Date(segPoints.first().timestampUtc))
                val segEnd = isoFormat.format(Date(segPoints.last().timestampUtc))

                writer.write("      <Placemark>\n")
                writer.write("        <name>Segment $segIndex</name>\n")
                writer.write("        <description>Points: ${segPoints.size}, Start: $segStart, End: $segEnd</description>\n")
                writer.write("        <styleUrl>#trackLine</styleUrl>\n")
                writer.write("        <LineString>\n")
                writer.write("          <extrude>1</extrude>\n")
                writer.write("          <tessellate>1</tessellate>\n")
                writer.write("          <altitudeMode>absolute</altitudeMode>\n")
                writer.write("          <coordinates>\n")

                val coordStr = segPoints.joinToString(" ") { p ->
                    "${p.longitude},${p.latitude},${String.format(Locale.US, "%.2f", p.altitudeMeters)}"
                }
                writer.write("            $coordStr\n")
                writer.write("          </coordinates>\n")
                writer.write("        </LineString>\n")
                writer.write("      </Placemark>\n")
            }
            writer.write("    </Folder>\n")

            if (markers.isNotEmpty()) {
                writer.write("    <Folder>\n")
                writer.write("      <name>Markers</name>\n")
                for (m in markers) {
                    val mTime = isoFormat.format(Date(m.timestampUtc))
                    val mLabel = m.label ?: "${m.type.name} Marker"
                    writer.write("      <Placemark>\n")
                    writer.write("        <name>${escapeXml(mLabel)}</name>\n")
                    writer.write("        <description>Type: ${m.type.name}, Time: $mTime</description>\n")
                    writer.write("        <Point>\n")
                    writer.write("          <coordinates>${m.longitude},${m.latitude},0</coordinates>\n")
                    writer.write("        </Point>\n")
                    writer.write("      </Placemark>\n")
                }
                writer.write("    </Folder>\n")
            }

            writer.write("  </Document>\n")
            writer.write("</kml>\n")
            writer.flush()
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
