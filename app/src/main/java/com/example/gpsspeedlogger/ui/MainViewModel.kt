package com.example.gpsspeedlogger.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gpsspeedlogger.ServiceLocator
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.data.Settings
import com.example.gpsspeedlogger.data.SettingsRepository
import com.example.gpsspeedlogger.service.LiveLocationSource
import com.example.gpsspeedlogger.service.LiveCockpitState
import com.example.gpsspeedlogger.service.LocationLoggingService
import com.example.gpsspeedlogger.utils.CsvExporter
import com.example.gpsspeedlogger.utils.SpeedUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SessionRepository = ServiceLocator.repository()
    private val settingsRepository: SettingsRepository = ServiceLocator.settingsRepository()
    private val liveLocationSource = LiveLocationSource(application)

    private val prefs = application.getSharedPreferences(LocationLoggingService.PREF_FILE, Context.MODE_PRIVATE)

    val speedUnit: StateFlow<SpeedUnit> = settingsRepository.speedUnit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SpeedUnit.KMH)

    /** Full structured settings snapshot for the settings screen. */
    val settings: StateFlow<Settings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    // Logging state persisted in SharedPreferences (read synchronously on
    // service restart, so it stays prefs-backed rather than suspending).
    private val _isLogging = MutableStateFlow(prefs.getBoolean(LocationLoggingService.KEY_LOGGING, false))
    val isLogging: StateFlow<Boolean> = _isLogging.asStateFlow()

    private val _currentSessionId = MutableStateFlow(prefs.getString(LocationLoggingService.KEY_SESSION_ID, null))
    val currentSessionId: StateFlow<String?> = _currentSessionId.asStateFlow()

    private val _isPaused = MutableStateFlow(prefs.getBoolean(LocationLoggingService.KEY_PAUSED, false))
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    /** Set when the service had to end a session outside the user's control (§6.7). */
    private val _stopReason = MutableStateFlow(prefs.getString(LocationLoggingService.KEY_STOP_REASON, null))
    val stopReason: StateFlow<String?> = _stopReason.asStateFlow()

    /** Acknowledge and clear the one-shot stop-reason banner. */
    fun consumeStopReason() {
        prefs.edit().remove(LocationLoggingService.KEY_STOP_REASON).apply()
        _stopReason.value = null
    }

    val sessions: StateFlow<List<Session>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    /** All-time dashboard aggregates, recomputed off the main thread whenever the session list changes. */
    val tripStats: StateFlow<com.example.gpsspeedlogger.domain.TripStats> = repository.sessions
        .map { com.example.gpsspeedlogger.domain.TripStats.compute(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.gpsspeedlogger.domain.TripStats.EMPTY)

    /** Live fix from the foreground-only source; null when there is no fix yet. */
    val liveLocation: StateFlow<Location?> = liveLocationSource.location

    /** Live fix mapped to the display shape (LocationPoint) or null for NO FIX. */
    val lastPoint: StateFlow<LocationPoint?> = liveLocationSource.location
        .map { it?.toLocationPoint() }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    /**
     * Live recording telemetry (distance/max/avg/elevation/sparkline/sprint) fed
     * by the location service. When idle (not recording) it resets to defaults.
     */
    val liveTelemetry: StateFlow<LiveCockpitState> = ServiceLocator.telemetryBus().state

    /** Start/stop the foreground live-location listen (HUD). */
    fun startLiveLocation() = liveLocationSource.start()
    fun stopLiveLocation() = liveLocationSource.stop()

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch { settingsRepository.setSpeedUnit(unit) }
    }

    fun toggleSpeedUnit() {
        val current = speedUnit.value
        val next = current.next()
        viewModelScope.launch { settingsRepository.setSpeedUnit(next) }
    }

    // ---- Settings setters (used by the settings screen) ----
    fun setMaxAccuracyMeters(v: Float) = viewModelScope.launch { settingsRepository.setMaxAccuracyMeters(v) }
    fun setSegmentBreakSeconds(v: Long) = viewModelScope.launch { settingsRepository.setSegmentBreakSeconds(v) }
    fun setRecordingProfile(v: com.example.gpsspeedlogger.domain.RecordingProfile) =
        viewModelScope.launch { settingsRepository.setRecordingProfile(v) }
    fun setAutoPause(v: Boolean) = viewModelScope.launch { settingsRepository.setAutoPause(v) }
    fun setAutoPauseStationarySeconds(v: Long) = viewModelScope.launch { settingsRepository.setAutoPauseStationarySeconds(v) }
    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { settingsRepository.setKeepScreenOn(v) }
    fun setSpeedAlert(v: Float?) = viewModelScope.launch { settingsRepository.setSpeedAlert(v) }
    fun setHudMirror(v: Boolean) = viewModelScope.launch { settingsRepository.setHudMirror(v) }
    fun setHudNightDim(v: Boolean) = viewModelScope.launch { settingsRepository.setHudNightDim(v) }
    fun setDefaultExportFormat(v: String) = viewModelScope.launch { settingsRepository.setDefaultExportFormat(v) }
    fun setUseBarometricElevation(v: Boolean) = viewModelScope.launch { settingsRepository.setUseBarometricElevation(v) }
    fun addLandmark(landmark: com.example.gpsspeedlogger.domain.Landmark) =
        viewModelScope.launch { settingsRepository.addLandmark(landmark) }
    fun removeLandmark(landmarkId: String) =
        viewModelScope.launch { settingsRepository.removeLandmark(landmarkId) }

    fun startLogging(context: Context, sessionId: String) {
        // Set UI state + prefs immediately for instant feedback.
        prefs.edit()
            .putBoolean(LocationLoggingService.KEY_LOGGING, true)
            .putString(LocationLoggingService.KEY_SESSION_ID, sessionId)
            .putBoolean(LocationLoggingService.KEY_PAUSED, false)
            .apply()
        _isLogging.value = true
        _currentSessionId.value = sessionId
        _isPaused.value = false

        viewModelScope.launch {
            // Create the session row before first fix (zero-fix runs still appear).
            val settings = settingsRepository.getSettings()
            repository.createSession(sessionId, System.currentTimeMillis(), settings.speedUnit.name)
            startService(context, LocationLoggingService.ACTION_START, sessionId)
        }
    }

    fun stopLogging(context: Context) {
        prefs.edit()
            .putBoolean(LocationLoggingService.KEY_LOGGING, false)
            .remove(LocationLoggingService.KEY_SESSION_ID)
            .putBoolean(LocationLoggingService.KEY_PAUSED, false)
            .apply()
        _isLogging.value = false
        _currentSessionId.value = null
        _isPaused.value = false
        startService(context, LocationLoggingService.ACTION_STOP, null)
    }

    fun pauseLogging(context: Context) {
        _isPaused.value = true
        startService(context, LocationLoggingService.ACTION_PAUSE, null)
    }

    fun resumeLogging(context: Context) {
        _isPaused.value = false
        startService(context, LocationLoggingService.ACTION_RESUME, null)
    }

    /** Re-read persisted logging state (e.g. after acting via a notification). */
    fun syncLoggingState() {
        _isLogging.value = prefs.getBoolean(LocationLoggingService.KEY_LOGGING, false)
        _currentSessionId.value = prefs.getString(LocationLoggingService.KEY_SESSION_ID, null)
        _isPaused.value = prefs.getBoolean(LocationLoggingService.KEY_PAUSED, false)
        _stopReason.value = prefs.getString(LocationLoggingService.KEY_STOP_REASON, null)
    }

    fun getPointsForSession(sessionId: String) = repository.getPoints(sessionId)

    fun getPointCountForSession(sessionId: String): Flow<Int> = repository.pointCountFlow(sessionId)

    fun observeMarkers(sessionId: String): Flow<List<com.example.gpsspeedlogger.data.Marker>> =
        repository.observeMarkers(sessionId)

    fun addMarker(
        sessionId: String,
        type: com.example.gpsspeedlogger.data.MarkerType,
        label: String?,
        lat: Double,
        lon: Double
    ) {
        viewModelScope.launch {
            repository.addMarker(
                com.example.gpsspeedlogger.data.Marker(
                    sessionId = sessionId,
                    timestampUtc = System.currentTimeMillis(),
                    type = type,
                    label = label,
                    latitude = lat,
                    longitude = lon
                )
            )
        }
    }

    fun getSessionStartTime(sessionId: String): Flow<Long?> =
        repository.sessionStartTimeFlow(sessionId)

    fun exportSession(
        context: Context,
        sessionId: String,
        format: com.example.gpsspeedlogger.export.ExportFormat? = null,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val s = settingsRepository.getSettings()
            val targetFormat = format ?: com.example.gpsspeedlogger.export.ExportFormat.fromString(s.defaultExportFormat)
            val path = com.example.gpsspeedlogger.export.SessionExportManager.exportSessionToFile(
                context = context,
                repository = repository,
                sessionId = sessionId,
                format = targetFormat,
                filterConfig = s.filterConfig
            )
            onResult(path)
        }
    }

    fun prepareShareSession(
        context: Context,
        sessionId: String,
        format: com.example.gpsspeedlogger.export.ExportFormat? = null,
        onReady: (Intent?) -> Unit
    ) {
        viewModelScope.launch {
            val s = settingsRepository.getSettings()
            val targetFormat = format ?: com.example.gpsspeedlogger.export.ExportFormat.fromString(s.defaultExportFormat)
            val intent = com.example.gpsspeedlogger.export.SessionExportManager.prepareShareSession(
                context = context,
                repository = repository,
                sessionId = sessionId,
                format = targetFormat,
                filterConfig = s.filterConfig
            )
            onReady(intent)
        }
    }

    fun shareSession(context: Context, sessionId: String) {
        prepareShareSession(context, sessionId) { intent ->
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    fun exportBatch(
        context: Context,
        sessionIds: Set<String>,
        format: com.example.gpsspeedlogger.export.ExportFormat? = null,
        onResult: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val s = settingsRepository.getSettings()
            val targetFormat = format ?: com.example.gpsspeedlogger.export.ExportFormat.fromString(s.defaultExportFormat)
            val path = com.example.gpsspeedlogger.export.SessionExportManager.exportBatchToDownloads(
                context = context,
                repository = repository,
                sessionIds = sessionIds,
                format = targetFormat,
                filterConfig = s.filterConfig
            )
            onResult(path)
        }
    }

    fun prepareBatchShare(
        context: Context,
        sessionIds: Set<String>,
        format: com.example.gpsspeedlogger.export.ExportFormat? = null,
        onReady: (Intent?) -> Unit
    ) {
        viewModelScope.launch {
            val s = settingsRepository.getSettings()
            val targetFormat = format ?: com.example.gpsspeedlogger.export.ExportFormat.fromString(s.defaultExportFormat)
            val intent = com.example.gpsspeedlogger.export.SessionExportManager.prepareBatchShare(
                context = context,
                repository = repository,
                sessionIds = sessionIds,
                format = targetFormat,
                filterConfig = s.filterConfig
            )
            onReady(intent)
        }
    }

    fun importSession(
        inputStream: java.io.InputStream,
        filename: String? = null,
        onResult: (Session?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val session = com.example.gpsspeedlogger.export.SessionImporter.importFromStream(
                    repository = repository,
                    inputStream = inputStream,
                    originalFilename = filename
                )
                onResult(session)
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(null)
            }
        }
    }

    fun deleteSession(sessionId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            onComplete()
        }
    }

    fun deleteSessions(sessionIds: Set<String>, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteSessions(sessionIds)
            onComplete()
        }
    }

    fun deleteAllSessions(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAllSessions()
            onComplete()
        }
    }

    fun renameSession(sessionId: String, label: String?) {
        viewModelScope.launch { repository.renameSession(sessionId, label?.trim()?.ifBlank { null }) }
    }

    private fun startService(context: Context, action: String, sessionId: String?) {
        val intent = Intent(context, LocationLoggingService::class.java).apply {
            this.action = action
            if (sessionId != null) putExtra("EXTRA_SESSION_ID", sessionId)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && action == LocationLoggingService.ACTION_START) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}

/** Map a raw [Location] to the HUD display shape. */
private fun Location.toLocationPoint() = LocationPoint(
    sessionId = "",
    timestampUtc = time,
    elapsedRealtimeNanos = elapsedRealtimeNanos,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitude,
    horizontalAccuracyMeters = accuracy,
    gpsSpeedMps = if (hasSpeed()) speed else null,
    calculatedSpeedMps = null,
    bearingDegrees = if (hasBearing()) bearing else null
)