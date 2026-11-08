package com.example.gpsspeedlogger.utils

import android.content.Context
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.export.SessionExportManager

/**
 * Backwards compatibility delegate for CSV exporting.
 * New code should prefer using [SessionExportManager].
 */
object CsvExporter {

    suspend fun exportSession(context: Context, repository: SessionRepository, sessionId: String): String? {
        return SessionExportManager.exportSessionToFile(
            context = context,
            repository = repository,
            sessionId = sessionId,
            format = ExportFormat.CSV
        )
    }

    suspend fun shareSession(context: Context, repository: SessionRepository, sessionId: String) {
        val intent = SessionExportManager.prepareShareSession(
            context = context,
            repository = repository,
            sessionId = sessionId,
            format = ExportFormat.CSV
        )
        if (intent != null) {
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
