package com.example.gpsspeedlogger.export

import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Marker
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.domain.SessionAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.UUID

object SessionImporter {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Imports a session from an input stream (GPX or CSV format) into the database.
     * Automatically assigns a new UUID if a collision occurs.
     */
    suspend fun importFromStream(
        repository: SessionRepository,
        inputStream: InputStream,
        originalFilename: String? = null
    ): Session = withContext(Dispatchers.IO) {
        val bufferedStream = if (inputStream is BufferedInputStream) inputStream else BufferedInputStream(inputStream)
        bufferedStream.mark(1024)

        val headerBytes = ByteArray(512)
        val readBytes = bufferedStream.read(headerBytes, 0, 512)
        bufferedStream.reset()

        val headerSnippet = if (readBytes > 0) String(headerBytes, 0, readBytes, Charsets.UTF_8).lowercase() else ""
        val isGpx = originalFilename?.endsWith(".gpx", ignoreCase = true) == true ||
                headerSnippet.contains("<gpx") ||
                headerSnippet.contains("<?xml")

        val randomId = UUID.randomUUID().toString()
        val importedData: ImportedSessionData = if (isGpx) {
            GpxSerializer.parseFromStream(bufferedStream, fallbackSessionId = randomId)
        } else {
            CsvSerializer.parseFromStream(bufferedStream, fallbackSessionId = randomId)
        }

        // Determine final session ID: check if existing session with this ID exists
        var finalSessionId = importedData.session.id
        if (repository.getSession(finalSessionId) != null) {
            finalSessionId = UUID.randomUUID().toString()
        }

        val finalPoints = importedData.points.map { p ->
            if (p.sessionId == finalSessionId) p else p.copy(id = 0, sessionId = finalSessionId)
        }

        val finalMarkers = importedData.markers.map { m ->
            if (m.sessionId == finalSessionId) m else m.copy(id = 0, sessionId = finalSessionId)
        }

        // Calculate analytics & summary
        val analytics = SessionAnalytics.calculate(finalPoints)
        val summaryJson = json.encodeToString(analytics)

        val startUtc = finalPoints.firstOrNull()?.timestampUtc ?: importedData.session.startedAtUtc
        val endUtc = finalPoints.lastOrNull()?.timestampUtc ?: importedData.session.endedAtUtc ?: startUtc
        val segCount = (finalPoints.maxOfOrNull { it.segmentIndex } ?: 0) + 1

        val finalSession = importedData.session.copy(
            id = finalSessionId,
            startedAtUtc = startUtc,
            endedAtUtc = endUtc,
            pointCount = finalPoints.size,
            segmentCount = segCount,
            summaryJson = summaryJson
        )

        // Persist to repository
        repository.createSession(
            id = finalSession.id,
            startedAtUtc = finalSession.startedAtUtc,
            unitAtCapture = finalSession.unitAtCapture
        )

        if (finalPoints.isNotEmpty()) {
            repository.addPoints(finalPoints)
        }

        for (marker in finalMarkers) {
            repository.addMarker(marker)
        }

        repository.endSession(
            id = finalSession.id,
            endedAtUtc = finalSession.endedAtUtc ?: endUtc,
            segmentCount = finalSession.segmentCount,
            summaryJson = summaryJson
        )

        finalSession
    }
}
