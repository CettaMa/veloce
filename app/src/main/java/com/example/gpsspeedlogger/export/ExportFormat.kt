package com.example.gpsspeedlogger.export

/**
 * Supported telemetry data export formats.
 */
enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String
) {
    CSV("csv", "text/csv", "CSV (Comma-Separated)"),
    GPX("gpx", "application/gpx+xml", "GPX 1.1 (GPS Exchange)"),
    GEOJSON("geojson", "application/geo+json", "GeoJSON (RFC 7946)"),
    KML("kml", "application/vnd.google-earth.kml+xml", "KML (Google Earth)");

    companion object {
        fun fromString(value: String?): ExportFormat {
            val normalized = value?.trim()?.lowercase()?.removePrefix(".") ?: return CSV
            return entries.firstOrNull { it.extension == normalized || it.name.lowercase() == normalized } ?: CSV
        }
    }
}
