package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.domain.FilterConfig
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class SessionExportBundle(
    val session: Session,
    val points: List<LocationPoint>,
    val markers: List<Marker> = emptyList()
)

object BatchExporter {

    /**
     * Packages multiple sessions into a ZIP archive output stream.
     */
    fun exportToZipStream(
        outputStream: OutputStream,
        bundles: List<SessionExportBundle>,
        format: ExportFormat = ExportFormat.CSV,
        filterConfig: FilterConfig? = null,
        appVersion: String = "1.0"
    ) {
        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val zipOut = ZipOutputStream(outputStream)

        for (bundle in bundles) {
            val session = bundle.session
            val points = bundle.points
            val markers = bundle.markers

            val startTime = points.firstOrNull()?.timestampUtc ?: session.startedAtUtc
            val dateStr = dateFormat.format(Date(startTime))
            val shortId = session.id.take(8)
            val baseName = "gps_log_${shortId}_${dateStr}"
            val entryName = "$baseName.${format.extension}"

            val entry = ZipEntry(entryName)
            zipOut.putNextEntry(entry)

            val byteStream = ByteArrayOutputStream()
            when (format) {
                ExportFormat.CSV -> {
                    CsvSerializer.exportToStream(
                        byteStream,
                        session,
                        points,
                        markers,
                        filterConfig = filterConfig,
                        appVersion = appVersion
                    )
                }
                ExportFormat.GPX -> {
                    GpxSerializer.exportToStream(
                        byteStream,
                        session,
                        points,
                        markers,
                        appVersion = appVersion
                    )
                }
                ExportFormat.GEOJSON -> {
                    GeoJsonSerializer.exportToStream(
                        byteStream,
                        session,
                        points,
                        markers
                    )
                }
                ExportFormat.KML -> {
                    KmlSerializer.exportToStream(
                        byteStream,
                        session,
                        points,
                        markers
                    )
                }
            }

            zipOut.write(byteStream.toByteArray())
            zipOut.closeEntry()
        }

        zipOut.finish()
        zipOut.flush()
    }
}
