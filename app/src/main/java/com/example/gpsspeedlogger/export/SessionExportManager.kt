package com.example.gpsspeedlogger.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.domain.FilterConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SessionExportManager {

    private const val SUBFOLDER = "GPSSpeedLogger"

    /**
     * Purges temporary export files stored in cacheDir/exports.
     */
    fun purgeExportCache(context: Context) {
        try {
            val exportDir = File(context.cacheDir, "exports")
            if (exportDir.exists() && exportDir.isDirectory) {
                exportDir.listFiles()?.forEach { it.delete() }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Exports a single session to public device storage (Downloads/GPSSpeedLogger).
     * Returns the relative display path or null on failure.
     */
    suspend fun exportSessionToFile(
        context: Context,
        repository: SessionRepository,
        sessionId: String,
        format: ExportFormat = ExportFormat.CSV,
        filterConfig: FilterConfig? = null
    ): String? = withContext(Dispatchers.IO) {
        val points = repository.getPointsSync(sessionId)
        if (points.isEmpty()) return@withContext null

        val session = repository.getSession(sessionId)
        val markers = repository.getMarkers(sessionId)

        val startTime = points.first().timestampUtc
        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val dateStr = dateFormat.format(Date(startTime))
        val shortId = sessionId.take(8)
        val filename = "gps_log_${shortId}_${dateStr}.${format.extension}"

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { os ->
                        writeSessionData(os, format, session, points, markers, filterConfig)
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    return@withContext "Downloads/$SUBFOLDER/$filename"
                }
            }

            // Fallback for public downloads
            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(publicDownloads, SUBFOLDER).apply { mkdirs() }
            val targetFile = File(targetDir, filename)

            FileOutputStream(targetFile).use { fos ->
                writeSessionData(fos, format, session, points, markers, filterConfig)
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(format.mimeType),
                null
            )

            "Downloads/$SUBFOLDER/$filename"
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Writes the export file to cache and builds an ACTION_SEND Intent with FileProvider URI.
     * The returned Intent should be started on the UI layer.
     */
    suspend fun prepareShareSession(
        context: Context,
        repository: SessionRepository,
        sessionId: String,
        format: ExportFormat = ExportFormat.CSV,
        filterConfig: FilterConfig? = null
    ): Intent? = withContext(Dispatchers.IO) {
        val points = repository.getPointsSync(sessionId)
        if (points.isEmpty()) return@withContext null

        val session = repository.getSession(sessionId)
        val markers = repository.getMarkers(sessionId)

        val startTime = points.first().timestampUtc
        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val dateStr = dateFormat.format(Date(startTime))
        val shortId = sessionId.take(8)
        val filename = "gps_log_${shortId}_${dateStr}.${format.extension}"

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, filename)

        FileOutputStream(file).use { fos ->
            writeSessionData(fos, format, session, points, markers, filterConfig)
        }

        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "GPS Telemetry Log - $shortId (${format.name})")
            putExtra(Intent.EXTRA_TEXT, "Exported GPS telemetry log from GPS Speed Logger.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        Intent.createChooser(shareIntent, "Share GPS Telemetry (${format.name})")
    }

    /**
     * Exports multiple sessions into a single ZIP archive in Downloads/GPSSpeedLogger.
     */
    suspend fun exportBatchToDownloads(
        context: Context,
        repository: SessionRepository,
        sessionIds: Set<String>,
        format: ExportFormat = ExportFormat.CSV,
        filterConfig: FilterConfig? = null
    ): String? = withContext(Dispatchers.IO) {
        val bundles = mutableListOf<SessionExportBundle>()
        for (sid in sessionIds) {
            val session = repository.getSession(sid) ?: continue
            val points = repository.getPointsSync(sid)
            if (points.isEmpty()) continue
            val markers = repository.getMarkers(sid)
            bundles.add(SessionExportBundle(session, points, markers))
        }

        if (bundles.isEmpty()) return@withContext null

        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val timestamp = dateFormat.format(Date())
        val filename = "gps_export_batch_${timestamp}.zip"

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { os ->
                        BatchExporter.exportToZipStream(os, bundles, format, filterConfig)
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    return@withContext "Downloads/$SUBFOLDER/$filename"
                }
            }

            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(publicDownloads, SUBFOLDER).apply { mkdirs() }
            val targetFile = File(targetDir, filename)

            FileOutputStream(targetFile).use { fos ->
                BatchExporter.exportToZipStream(fos, bundles, format, filterConfig)
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf("application/zip"),
                null
            )

            "Downloads/$SUBFOLDER/$filename"
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Packages multiple sessions into a ZIP in cache and creates a share chooser Intent.
     */
    suspend fun prepareBatchShare(
        context: Context,
        repository: SessionRepository,
        sessionIds: Set<String>,
        format: ExportFormat = ExportFormat.CSV,
        filterConfig: FilterConfig? = null
    ): Intent? = withContext(Dispatchers.IO) {
        val bundles = mutableListOf<SessionExportBundle>()
        for (sid in sessionIds) {
            val session = repository.getSession(sid) ?: continue
            val points = repository.getPointsSync(sid)
            if (points.isEmpty()) continue
            val markers = repository.getMarkers(sid)
            bundles.add(SessionExportBundle(session, points, markers))
        }

        if (bundles.isEmpty()) return@withContext null

        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val timestamp = dateFormat.format(Date())
        val filename = "gps_export_batch_${timestamp}.zip"

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, filename)

        FileOutputStream(file).use { fos ->
            BatchExporter.exportToZipStream(fos, bundles, format, filterConfig)
        }

        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "GPS Telemetry Batch Export ($timestamp)")
            putExtra(Intent.EXTRA_TEXT, "Exported ${bundles.size} sessions from GPS Speed Logger.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        Intent.createChooser(shareIntent, "Share Telemetry Batch (${bundles.size} sessions)")
    }

    private fun writeSessionData(
        outputStream: OutputStream,
        format: ExportFormat,
        session: com.example.gpsspeedlogger.data.Session?,
        points: List<com.example.gpsspeedlogger.data.LocationPoint>,
        markers: List<com.example.gpsspeedlogger.data.Marker>,
        filterConfig: FilterConfig?
    ) {
        when (format) {
            ExportFormat.CSV -> CsvSerializer.exportToStream(
                outputStream,
                session,
                points,
                markers,
                filterConfig = filterConfig
            )
            ExportFormat.GPX -> GpxSerializer.exportToStream(
                outputStream,
                session,
                points,
                markers
            )
            ExportFormat.GEOJSON -> GeoJsonSerializer.exportToStream(
                outputStream,
                session,
                points,
                markers
            )
            ExportFormat.KML -> KmlSerializer.exportToStream(
                outputStream,
                session,
                points,
                markers
            )
        }
    }
}
