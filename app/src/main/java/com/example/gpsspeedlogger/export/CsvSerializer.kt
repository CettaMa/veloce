package com.example.gpsspeedlogger.export

import android.os.Build
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.domain.FilterConfig
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class ImportedSessionData(
    val session: Session,
    val points: List<LocationPoint>,
    val markers: List<Marker> = emptyList()
)

object CsvSerializer {

    private const val UTF8_BOM = "\uFEFF"

    private fun getIsoFormatter(): SimpleDateFormat {
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    /**
     * Serializes session telemetry to CSV format with UTF-8 BOM, metadata header,
     * ISO-8601 timestamps, and extended telemetry columns.
     */
    fun exportToStream(
        outputStream: OutputStream,
        session: Session?,
        points: List<LocationPoint>,
        markers: List<Marker> = emptyList(),
        filterConfig: FilterConfig? = null,
        appVersion: String = "1.0",
        deviceInfo: String = "${Build.MANUFACTURER} ${Build.MODEL}"
    ) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            // 1. Explicit UTF-8 BOM for Excel
            writer.write(UTF8_BOM)

            // 2. Commented metadata header
            writer.write("# App: GPS Speed Logger v$appVersion\n")
            writer.write("# Device: $deviceInfo\n")
            writer.write("# Session ID: ${session?.id ?: "UNKNOWN"}\n")
            writer.write("# Label: ${session?.label ?: "None"}\n")
            writer.write("# Unit: ${session?.unitAtCapture ?: "KMH"}\n")
            val filterDesc = filterConfig?.let {
                "maxAccuracy=${it.maxAccuracyMeters}m, maxPlausible=${it.maxPlausibleMps}m/s, minDisplacement=${it.minDisplacementFactor}"
            } ?: "none"
            writer.write("# Filter Config: $filterDesc\n")
            writer.write("# Points: ${points.size}\n")
            writer.write("# Markers: ${markers.size}\n")
            writer.write("# Timezone: ${TimeZone.getDefault().id}\n")

            // 3. Column headers
            writer.write(
                "timestamp_utc,timestamp_iso8601,elapsed_realtime_ns,segment_index,quality_flags," +
                        "latitude,longitude,altitude_m,accuracy_m," +
                        "gps_speed_mps,gps_speed_kmh,gps_speed_mph,gps_speed_knots," +
                        "calc_speed_mps,calc_speed_kmh,calc_speed_mph,calc_speed_knots,bearing_deg," +
                        "marker_type,marker_label\n"
            )

            val isoFormat = getIsoFormatter()

            // Map point index -> markers (snapped to exact timestamp or nearest point)
            val pointMarkers = mutableMapOf<Int, MutableList<Marker>>()
            if (points.isNotEmpty()) {
                markers.sortedBy { it.timestampUtc }.forEach { marker ->
                    val exactIndex = points.indexOfFirst { it.timestampUtc == marker.timestampUtc }
                    val targetIndex = if (exactIndex != -1) {
                        exactIndex
                    } else {
                        var bestIndex = 0
                        var bestDiff = Math.abs(points[0].timestampUtc - marker.timestampUtc)
                        for (i in 1 until points.size) {
                            val diff = Math.abs(points[i].timestampUtc - marker.timestampUtc)
                            if (diff < bestDiff) {
                                bestDiff = diff
                                bestIndex = i
                            }
                        }
                        bestIndex
                    }
                    pointMarkers.getOrPut(targetIndex) { mutableListOf() }.add(marker)
                }
            }

            // 4. Data rows
            points.forEachIndexed { index, p ->
                val gpsMps = p.gpsSpeedMps
                val calcMps = p.calculatedSpeedMps

                val gpsKmh = gpsMps?.let { String.format(Locale.US, "%.2f", it * 3.6f) } ?: ""
                val gpsMph = gpsMps?.let { String.format(Locale.US, "%.2f", it * 2.236936f) } ?: ""
                val gpsKts = gpsMps?.let { String.format(Locale.US, "%.2f", it * 1.943844f) } ?: ""

                val calcKmh = calcMps?.let { String.format(Locale.US, "%.2f", it * 3.6f) } ?: ""
                val calcMph = calcMps?.let { String.format(Locale.US, "%.2f", it * 2.236936f) } ?: ""
                val calcKts = calcMps?.let { String.format(Locale.US, "%.2f", it * 1.943844f) } ?: ""

                val isoTime = isoFormat.format(Date(p.timestampUtc))

                val rowMarkers = pointMarkers[index] ?: emptyList()
                val markerTypeStr = if (rowMarkers.isNotEmpty()) {
                    rowMarkers.joinToString("|") { it.type.name }
                } else {
                    ""
                }
                val markerLabelStr = if (rowMarkers.isNotEmpty()) {
                    val sanitized = rowMarkers.joinToString(" | ") { m ->
                        (m.label ?: "")
                            .replace("\r", " ")
                            .replace("\n", " ")
                            .replace("|", "/")
                    }
                    escapeCsv(sanitized)
                } else {
                    ""
                }

                val row = listOf(
                    p.timestampUtc.toString(),
                    isoTime,
                    p.elapsedRealtimeNanos.toString(),
                    p.segmentIndex.toString(),
                    p.qualityFlags.toString(),
                    p.latitude.toString(),
                    p.longitude.toString(),
                    p.altitudeMeters.toString(),
                    p.horizontalAccuracyMeters.toString(),
                    gpsMps?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                    gpsKmh,
                    gpsMph,
                    gpsKts,
                    calcMps?.let { String.format(Locale.US, "%.2f", it) } ?: "",
                    calcKmh,
                    calcMph,
                    calcKts,
                    p.bearingDegrees?.let { String.format(Locale.US, "%.1f", it) } ?: "",
                    markerTypeStr,
                    markerLabelStr
                ).joinToString(",")

                writer.write("$row\n")
            }
            writer.flush()
        }
    }

    /**
     * Parses a CSV stream (supporting metadata comments, BOM, variable column order)
     * into a reconstructed session and point list.
     */
    fun parseFromStream(
        inputStream: InputStream,
        fallbackSessionId: String = UUID.randomUUID().toString()
    ): ImportedSessionData {
        val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8))
        var sessionId = fallbackSessionId
        var sessionLabel: String? = null
        var unitAtCapture = "KMH"

        var headerMap: Map<String, Int>? = null
        val points = mutableListOf<LocationPoint>()
        val markers = mutableListOf<Marker>()

        var line = reader.readLine()
        while (line != null) {
            var trimmed = line.trim()
            if (trimmed.startsWith("\uFEFF")) {
                trimmed = trimmed.substring(1).trim()
            }

            if (trimmed.isEmpty()) {
                line = reader.readLine()
                continue
            }

            if (trimmed.startsWith("#")) {
                // Parse metadata line
                val comment = trimmed.removePrefix("#").trim()
                val parts = comment.split(":", limit = 2)
                if (parts.size == 2) {
                    val key = parts[0].trim().lowercase()
                    val value = parts[1].trim()
                    when (key) {
                        "session id" -> if (value.isNotBlank() && value != "UNKNOWN") sessionId = value
                        "label" -> if (value.isNotBlank() && value != "None") sessionLabel = value
                        "unit" -> if (value.isNotBlank()) unitAtCapture = value
                    }
                }
                line = reader.readLine()
                continue
            }

            if (headerMap == null) {
                // Header line
                val headers = splitCsvLine(trimmed).map { it.trim().lowercase() }
                headerMap = headers.mapIndexed { index, name -> name to index }.toMap()
                line = reader.readLine()
                continue
            }

            // Data line
            val cols = splitCsvLine(trimmed)
            val point = parseRow(cols, headerMap, sessionId)
            if (point != null) {
                points.add(point)
                val mTypeCol = getColFromMap(cols, headerMap, "marker_type")
                val mLabelCol = getColFromMap(cols, headerMap, "marker_label")
                if (!mTypeCol.isNullOrBlank()) {
                    val types = mTypeCol.split("|").map { it.trim() }
                    val labels = mLabelCol?.split("|")?.map { it.trim().ifEmpty { null } } ?: emptyList()
                    types.forEachIndexed { i, t ->
                        val markerType = runCatching {
                            com.example.gpsspeedlogger.data.MarkerType.valueOf(t.uppercase(Locale.US))
                        }.getOrDefault(com.example.gpsspeedlogger.data.MarkerType.WAYPOINT)
                        markers.add(
                            Marker(
                                sessionId = sessionId,
                                timestampUtc = point.timestampUtc,
                                type = markerType,
                                label = labels.getOrNull(i),
                                latitude = point.latitude,
                                longitude = point.longitude
                            )
                        )
                    }
                }
            }

            line = reader.readLine()
        }

        val sortedPoints = points.sortedBy { it.timestampUtc }
        val startUtc = sortedPoints.firstOrNull()?.timestampUtc ?: System.currentTimeMillis()
        val endUtc = sortedPoints.lastOrNull()?.timestampUtc ?: startUtc
        val segCount = (sortedPoints.maxOfOrNull { it.segmentIndex } ?: 0) + 1

        val session = Session(
            id = sessionId,
            startedAtUtc = startUtc,
            endedAtUtc = endUtc,
            label = sessionLabel,
            unitAtCapture = unitAtCapture,
            segmentCount = segCount,
            pointCount = sortedPoints.size
        )

        return ImportedSessionData(
            session = session,
            points = sortedPoints,
            markers = markers.sortedBy { it.timestampUtc }
        )
    }

    private fun parseRow(
        cols: List<String>,
        headerMap: Map<String, Int>,
        sessionId: String
    ): LocationPoint? {
        fun getCol(vararg names: String): String? {
            for (name in names) {
                val index = headerMap[name.lowercase()] ?: continue
                if (index < cols.size) {
                    val v = cols[index].trim()
                    if (v.isNotEmpty()) return v
                }
            }
            return null
        }

        val lat = getCol("latitude", "lat")?.toDoubleOrNull() ?: return null
        val lon = getCol("longitude", "lon", "lng")?.toDoubleOrNull() ?: return null

        val tsUtc = getCol("timestamp_utc", "timestamp", "time_utc")?.toLongOrNull()
            ?: getCol("timestamp_iso8601", "iso_time")?.let { parseIsoTime(it) }
            ?: System.currentTimeMillis()

        val elapsedNanos = getCol("elapsed_realtime_ns", "elapsed_realtime_nanos")?.toLongOrNull()
            ?: (tsUtc * 1_000_000L)

        val alt = getCol("altitude_m", "altitude", "ele")?.toDoubleOrNull() ?: 0.0
        val acc = getCol("accuracy_m", "accuracy", "horizontal_accuracy")?.toFloatOrNull() ?: 5.0f

        val gpsMps = getCol("gps_speed_mps", "gps_speed")?.toFloatOrNull()
            ?: getCol("gps_speed_kmh")?.toFloatOrNull()?.div(3.6f)
            ?: getCol("gps_speed_mph")?.toFloatOrNull()?.div(2.236936f)
            ?: getCol("gps_speed_knots")?.toFloatOrNull()?.div(1.943844f)

        val calcMps = getCol("calc_speed_mps", "calc_speed")?.toFloatOrNull()
            ?: getCol("calc_speed_kmh")?.toFloatOrNull()?.div(3.6f)
            ?: getCol("calc_speed_mph")?.toFloatOrNull()?.div(2.236936f)
            ?: getCol("calc_speed_knots")?.toFloatOrNull()?.div(1.943844f)

        val bearing = getCol("bearing_deg", "bearing", "course")?.toFloatOrNull()
        val segIndex = getCol("segment_index", "segment")?.toIntOrNull() ?: 0
        val qualityFlags = getCol("quality_flags", "flags")?.toIntOrNull() ?: 0

        return LocationPoint(
            sessionId = sessionId,
            timestampUtc = tsUtc,
            elapsedRealtimeNanos = elapsedNanos,
            latitude = lat,
            longitude = lon,
            altitudeMeters = alt,
            horizontalAccuracyMeters = acc,
            gpsSpeedMps = gpsMps,
            calculatedSpeedMps = calcMps,
            bearingDegrees = bearing,
            segmentIndex = segIndex,
            qualityFlags = qualityFlags
        )
    }

    private fun parseIsoTime(isoString: String): Long? {
        return try {
            getIsoFormatter().parse(isoString)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\r') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                result.add(cur.toString())
                cur.setLength(0)
            } else {
                cur.append(c)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }

    private fun getColFromMap(cols: List<String>, headerMap: Map<String, Int>, vararg names: String): String? {
        for (name in names) {
            val index = headerMap[name.lowercase(Locale.US)] ?: continue
            if (index < cols.size) {
                val v = cols[index].trim()
                if (v.isNotEmpty()) return v
            }
        }
        return null
    }
}
