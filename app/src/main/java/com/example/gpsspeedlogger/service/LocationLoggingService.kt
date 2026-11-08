package com.example.gpsspeedlogger.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.gpsspeedlogger.MainActivity
import com.example.gpsspeedlogger.R
import com.example.gpsspeedlogger.ServiceLocator
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.data.SettingsRepository
import com.example.gpsspeedlogger.data.LocationPoint
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.gpsspeedlogger.domain.FilterConfig
import com.example.gpsspeedlogger.domain.LiveSessionTelemetry
import com.example.gpsspeedlogger.domain.RecordingProfile
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.domain.TrackFilter
import com.example.gpsspeedlogger.utils.LocationUtils
import com.example.gpsspeedlogger.utils.SpeedUnit
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

/**
 * Foreground location service. Ingestion is a single-consumer pipeline with
 * batched inserts: fixes queue into an unlimited channel and a single coroutine
 * builds points (critical section), buffers up to [BATCH_SIZE] points or
 * [FLUSH_INTERVAL_MS], and flushes to the repository. Insert order equals fix
 * order; the buffer flushes before stop.
 *
 * Δt for speed/distance/duration uses the monotonic Location.elapsedRealtimeNanos.
 * Segments increment on resume and on gaps > segmentBreakSeconds.
 *
 * Live features (Phase 4, §7.4–7.6):
 *  - The build loop feeds a pure [LiveSessionTelemetry] accumulator whose
 *    snapshot is published to a process-wide [LiveTelemetryBus] for the cockpit
 *    deck and the notification.
 *  - Auto-pause: when stationary for [autoPauseStationarySeconds] the service
 *    stops building/recording points (live counters freeze) and marks
 *    auto-paused; movement silently auto-resumes and opens a new segment.
 *  - Speed alert: crossing the configured threshold plays a tone, vibrates, and
 *    raises the Signal Coral alert flag in the live state.
 *  - The notification shows live speed/distance/elapsed and is reposted at most
 *    once per second (never per fix), with working Pause/Resume/Stop actions.
 */
class LocationLoggingService : Service() {

    private lateinit var repository: SessionRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var telemetryBus: LiveTelemetryBus

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var locationCallback: LocationCallback
    private lateinit var prefs: SharedPreferences
    private var currentSessionId: String = ""
    private var lastLocationPoint: LocationPoint? = null
    private var isPaused = false
    private var loggingActive = false
    private var currentSegmentIndex = 0

    private var filterConfig = FilterConfig()
    private var segmentBreakSeconds = 30L
    private var recordingProfile = RecordingProfile.DEFAULT

    // Live cockpit accumulator + control state (§7.4).
    private val liveTelemetry = LiveSessionTelemetry()
    private var lastLiveSpeedMps: Float? = null

    // Auto-pause (§7.6).
    private var autoPauseEnabled = false
    private var autoPauseStationarySeconds = 10L
    private var autoPaused = false
    private var stationarySinceNs: Long? = null

    // Speed alert (§7.6).
    private var speedAlertMps: Float? = null
    private var isSpeedAlertActive = false
    private var toneGenerator: ToneGenerator? = null

    private var notifierJob: Job? = null
    private var notifUnit: SpeedUnit = SpeedUnit.KMH

    private var sensorManager: SensorManager? = null
    private var pressureListener: SensorEventListener? = null
    private var latestPressureAltitude: Double? = null
    private var usedBarometricElevation = false

    private val fixChannel = Channel<Location>(Channel.UNLIMITED)
    private val buffer = ArrayList<LocationPoint>()
    private var targetLandmarks = listOf<com.example.gpsspeedlogger.domain.Landmark>()
    private val triggeredLandmarksInSession = HashSet<String>()
    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_PAUSE = "ACTION_PAUSE"
        const val ACTION_RESUME = "ACTION_RESUME"

        const val PREF_FILE = "speed_logger_prefs"
        const val KEY_LOGGING = "logging_active"
        const val KEY_SESSION_ID = "logging_session_id"
        const val KEY_PAUSED = "logging_paused"
        /** Ephemeral: set when the service had to stop itself outside the user's control. */
        const val KEY_STOP_REASON = "logging_stop_reason"
        const val STOP_REASON_PERMISSION_REVOKED = "permission_revoked"
        const val STOP_REASON_FGS_START_BLOCKED = "fgs_start_blocked"

        private const val BATCH_SIZE = 10
        private const val FLUSH_INTERVAL_MS = 5_000L

        private const val NOTIFICATION_CHANNEL_ID = "location_logging_channel"
        private const val NOTIFICATION_ID = 1

        // Movement detection thresholds for auto-pause.
        private const val AUTO_RESUME_SPEED_MPS = 0.6f
        private const val AUTO_RESUME_DISPLACEMENT_M = 3.0
    }

    override fun onCreate() {
        super.onCreate()
        repository = ServiceLocator.repository()
        settingsRepository = ServiceLocator.settingsRepository()
        fusedLocationClient = ServiceLocator.fusedLocationClient()
        telemetryBus = ServiceLocator.telemetryBus()
        prefs = getSharedPreferences(PREF_FILE, MODE_PRIVATE)

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location -> fixChannel.trySend(location) }
            }
        }

        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
        } catch (_: Throwable) {
            toneGenerator = null // some devices/emulators lack the tone backend
        }

        startIngestionPipeline()
        registerPressureSensor()
    }

    private fun startIngestionPipeline() {
        serviceScope.launch {
            // Load settings once per pipeline lifetime.
            val settings = settingsRepository.getSettings()
            filterConfig = settings.filterConfig
            segmentBreakSeconds = settings.segmentBreakSeconds
            recordingProfile = settings.recordingProfile
            // The initial fix request in startLogging() may have already gone out
            // on the default profile before this load completed; re-issue it now.
            if (loggingActive && !isPaused) requestLocationUpdates()

            while (true) {
                val location = withTimeoutOrNull(FLUSH_INTERVAL_MS) { fixChannel.receive() }
                if (location != null) {
                    val pt = buildPoint(location)
                    if (pt != null) {
                        buffer.add(pt)
                        if (buffer.size >= BATCH_SIZE) flush()
                    }
                } else {
                    flush() // 5 s elapsed with no fix
                }
            }
        }
    }

    /** Flush buffered points to the DB (single-consumer, so no locking needed). */
    private suspend fun flush() {
        if (buffer.isEmpty()) return
        repository.addPoints(buffer.toList())
        buffer.clear()
    }

    private suspend fun buildPoint(location: Location): LocationPoint? {
        // Auto-pause gates whether this fix is recorded at all.
        if (autoPauseEnabled && !isPaused && !updateAutoPause(location)) return null

        repository.ensureSessionExists(currentSessionId)

        val timestampUtc = location.time
        val elapsedNs = location.elapsedRealtimeNanos

        if (lastLocationPoint == null) {
            lastLocationPoint = repository.getLastPointForSession(currentSessionId)
        }
        val prev = lastLocationPoint

        var segmentIndex = currentSegmentIndex
        if (prev != null && prev.segmentIndex == currentSegmentIndex) {
            val gapSeconds = (timestampUtc - prev.timestampUtc) / 1000L
            if (gapSeconds > segmentBreakSeconds) {
                segmentIndex++
                currentSegmentIndex = segmentIndex
            }
        }
        val isNewSegmentStart = prev == null || segmentIndex != prev.segmentIndex

        var calcSpeedMps: Float? = null
        if (prev != null && !isNewSegmentStart) {
            val dtNanos = elapsedNs - prev.elapsedRealtimeNanos
            if (dtNanos > 0) {
                val distance = LocationUtils.calculateHaversineDistance(
                    prev.latitude, prev.longitude,
                    location.latitude, location.longitude
                )
                calcSpeedMps = (distance / (dtNanos / 1_000_000_000.0)).toFloat()
            }
        }

        val elevationMeters = latestPressureAltitude ?: location.altitude
        if (latestPressureAltitude != null) usedBarometricElevation = true

        val candidate = LocationPoint(
            sessionId = currentSessionId,
            timestampUtc = timestampUtc,
            elapsedRealtimeNanos = elapsedNs,
            latitude = location.latitude,
            longitude = location.longitude,
            altitudeMeters = elevationMeters,
            horizontalAccuracyMeters = location.accuracy,
            gpsSpeedMps = if (location.hasSpeed()) location.speed else null,
            calculatedSpeedMps = calcSpeedMps,
            bearingDegrees = if (location.hasBearing()) location.bearing else null,
            segmentIndex = segmentIndex
        )

        val flags = TrackFilter.computeQualityFlags(candidate, if (isNewSegmentStart) null else prev, filterConfig)
        val point = candidate.copy(qualityFlags = flags)

        lastLiveSpeedMps = point.gpsSpeedMps ?: point.calculatedSpeedMps
        checkSpeedAlert(lastLiveSpeedMps)

        // Feed the live accumulator with the same-segment predecessor so no
        // distance/time/average ever crosses a segment boundary.
        liveTelemetry.onFix(point, if (isNewSegmentStart) null else prev)
        publishTelemetry()

        // Auto-detect Landmark crossings during recording
        checkLandmarkTrigger(point)

        lastLocationPoint = point
        return point
    }

    /**
     * Auto-pause state machine. Returns true when the fix should be recorded,
     * false when it should be dropped. Records the single fix that triggers the
     * pause, then drops stationary fixes until movement resumes (which opens a
     * new segment, matching manual-resume semantics).
     */
    private fun updateAutoPause(location: Location): Boolean {
        val nowNs = location.elapsedRealtimeNanos
        val moving = isMoving(location)

        when {
            autoPaused -> {
                if (moving) {
                    // Auto-resume: open a segment boundary and record this fix.
                    autoPaused = false
                    stationarySinceNs = null
                    currentSegmentIndex++
                    publishTelemetry()
                    notifyForeground()
                    return true
                }
                return false
            }
            !moving -> {
                val sinceNs = stationarySinceNs
                if (sinceNs == null) {
                    stationarySinceNs = nowNs
                } else if (nowNs - sinceNs >= autoPauseStationarySeconds * 1_000_000_000L) {
                    autoPaused = true
                    stationarySinceNs = null
                    publishTelemetry()
                    notifyForeground()
                }
                return true
            }
            else -> {
                stationarySinceNs = null
                return true
            }
        }
    }

    private fun isMoving(location: Location): Boolean {
        val bySpeed = location.hasSpeed() && location.speed >= AUTO_RESUME_SPEED_MPS
        if (bySpeed) return true
        val last = lastLocationPoint ?: return false
        val byDisplacement = LocationUtils.calculateHaversineDistance(
            last.latitude, last.longitude, location.latitude, location.longitude
        ) >= AUTO_RESUME_DISPLACEMENT_M
        return byDisplacement
    }

    /** Edge-triggered over-speed alert: tone + haptic on crossing above the limit. */
    private fun checkSpeedAlert(speedMps: Float?) {
        val limit = speedAlertMps ?: return
        if (speedMps == null) return
        val active = speedMps > limit
        if (active && !isSpeedAlertActive) alertFeedback()
        isSpeedAlertActive = active
    }

    private fun alertFeedback() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 500)
        } catch (_: Throwable) { }
        vibrate()
    }

    private fun vibrate() {
        try {
            val effect = VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        } catch (_: Throwable) { }
    }

    private fun checkLandmarkTrigger(point: LocationPoint) {
        if (targetLandmarks.isEmpty()) return
        for (landmark in targetLandmarks) {
            if (triggeredLandmarksInSession.contains(landmark.id)) continue
            val distance = LocationUtils.calculateHaversineDistance(
                point.latitude, point.longitude,
                landmark.latitude, landmark.longitude
            )
            if (distance <= landmark.radiusMeters) {
                triggeredLandmarksInSession.add(landmark.id)
                val marker = com.example.gpsspeedlogger.data.Marker(
                    sessionId = currentSessionId,
                    timestampUtc = point.timestampUtc,
                    type = com.example.gpsspeedlogger.data.MarkerType.LANDMARK,
                    label = landmark.name,
                    latitude = point.latitude,
                    longitude = point.longitude
                )
                serviceScope.launch {
                    repository.addMarker(marker)
                }
                alertFeedback()
                Log.i("LocationLoggingService", "Landmark tagged: ${landmark.name} at ${point.timestampUtc}")
            }
        }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sessionId = intent.getStringExtra("EXTRA_SESSION_ID") ?: UUID.randomUUID().toString()
                startLogging(sessionId)
            }
            ACTION_STOP -> stopLogging()
            ACTION_PAUSE -> pauseLogging()
            ACTION_RESUME -> resumeLogging()
            null -> {
                if (prefs.getBoolean(KEY_LOGGING, false)) {
                    val sessionId = prefs.getString(KEY_SESSION_ID, null) ?: UUID.randomUUID().toString()
                    startLogging(sessionId)
                    if (prefs.getBoolean(KEY_PAUSED, false)) pauseLogging()
                }
            }
        }
        return START_STICKY
    }

    private fun startLogging(sessionId: String) {
        if (!hasLocationPermission()) {
            Log.e("LocationLoggingService", "Cannot start logging without location permission")
            prefs.edit().putString(KEY_STOP_REASON, STOP_REASON_PERMISSION_REVOKED).apply()
            stopSelf()
            return
        }

        currentSessionId = sessionId
        lastLocationPoint = null
        isPaused = false
        loggingActive = true
        currentSegmentIndex = 0
        latestPressureAltitude = null
        autoPaused = false
        stationarySinceNs = null
        isSpeedAlertActive = false
        lastLiveSpeedMps = null
        triggeredLandmarksInSession.clear()
        liveTelemetry.reset()
        publishTelemetry()
        prefs.edit()
            .putBoolean(KEY_LOGGING, true)
            .putString(KEY_SESSION_ID, sessionId)
            .putBoolean(KEY_PAUSED, false)
            .remove(KEY_STOP_REASON)
            .apply()

        createNotificationChannel()
        if (!startForegroundInternal()) return
        startNotifier()
        requestLocationUpdates()
    }

    /**
     * Android 12+ can refuse to promote a service to the foreground (e.g. the
     * app was started from the background outside an exemption) and throws
     * ForegroundServiceStartNotAllowedException. Rather than crash or leave a
     * half-started service, fail cleanly and surface why via prefs.
     */
    private fun startForegroundInternal(): Boolean {
        val notification = createNotification()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            // Covers ForegroundServiceStartNotAllowedException (API 31+) and any
            // other platform refusal; both are IllegalStateException subclasses.
            Log.e("LocationLoggingService", "Foreground service start was blocked", e)
            loggingActive = false
            prefs.edit()
                .putBoolean(KEY_LOGGING, false)
                .remove(KEY_SESSION_ID)
                .putString(KEY_STOP_REASON, STOP_REASON_FGS_START_BLOCKED)
                .apply()
            stopSelf()
            false
        }
    }

    private fun stopLogging() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isPaused = false
        loggingActive = false
        autoPaused = false
        stationarySinceNs = null
        notifierJob?.cancel()
        prefs.edit()
            .putBoolean(KEY_LOGGING, false)
            .remove(KEY_SESSION_ID)
            .putBoolean(KEY_PAUSED, false)
            .apply()

        // Flush buffered points, compute + persist summary, then stop. Ordering
        // inside one coroutine guarantees no data is lost before stopSelf().
        val sessionId = currentSessionId
        val segmentCount = currentSegmentIndex + 1
        serviceScope.launch {
            flush()
            val points = repository.getPointsSync(sessionId)
            val analytics = SessionAnalytics.calculate(points, filterConfig, usedBarometricElevation)
            val json = Json { ignoreUnknownKeys = true }.encodeToString(SessionAnalytics.serializer(), analytics)
            repository.endSession(sessionId, System.currentTimeMillis(), segmentCount, json)
            liveTelemetry.reset()
            publishTelemetry()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun pauseLogging() {
        if (!loggingActive) {
            stopLogging()
            return
        }
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isPaused = true
        autoPaused = false
        stationarySinceNs = null
        prefs.edit().putBoolean(KEY_PAUSED, true).apply()
        publishTelemetry()
        notifyForeground()
    }

    private fun resumeLogging() {
        if (!loggingActive) return
        isPaused = false
        autoPaused = false
        stationarySinceNs = null
        prefs.edit().putBoolean(KEY_PAUSED, false).apply()
        currentSegmentIndex++
        publishTelemetry()
        requestLocationUpdates()
        notifyForeground()
    }

    /** Repost the notification every second; also refreshes alert/auto-pause settings. */
    private fun startNotifier() {
        notifierJob = serviceScope.launch {
            while (loggingActive) {
                refreshSettings()
                // Defense in depth: some OEM location stacks stop delivering
                // fixes silently (no SecurityException) once a permission is
                // revoked mid-session rather than tearing down the callback.
                if (!hasLocationPermission()) {
                    handlePermissionRevoked()
                    break
                }
                publishTelemetry()
                notifyForeground()
                delay(1000)
            }
        }
    }

    private suspend fun refreshSettings() {
        val s = settingsRepository.getSettings()
        speedAlertMps = s.speedAlertMps
        autoPauseEnabled = s.autoPauseEnabled
        autoPauseStationarySeconds = s.autoPauseStationarySeconds
        notifUnit = s.speedUnit
        if (s.recordingProfile != recordingProfile) {
            recordingProfile = s.recordingProfile
            // Profile change takes effect immediately if we're actively requesting fixes.
            if (loggingActive && !isPaused && !autoPaused) requestLocationUpdates()
        }
        targetLandmarks = s.targetLandmarks
    }

    private fun publishTelemetry() {
        telemetryBus.publish(
            LiveCockpitState(
                numbers = liveTelemetry.snapshot(),
                recording = loggingActive,
                isPaused = isPaused,
                autoPaused = autoPaused,
                speedLimitMps = speedAlertMps,
                speedAlertActive = isSpeedAlertActive
            )
        )
    }

    private fun notifyForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, createNotification())
    }

    private fun requestLocationUpdates() {
        if (!hasLocationPermission()) {
            Log.e("LocationLoggingService", "Location permission missing/revoked; stopping session")
            handlePermissionRevoked()
            return
        }
        val profile = recordingProfile
        val priority = if (profile.highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val locationRequest = LocationRequest.Builder(priority, profile.intervalMs)
            .setMinUpdateIntervalMillis(profile.minUpdateIntervalMs)
            .setMinUpdateDistanceMeters(profile.minUpdateDistanceMeters)
            .setWaitForAccurateLocation(profile.waitForAccurateLocation)
            .build()
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, android.os.Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.e("LocationLoggingService", "Missing location permissions", e)
            handlePermissionRevoked()
        }
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Android lets the user revoke a granted runtime permission while the app
     * (and this foreground service) is still running. Rather than sit as a
     * useless foreground service silently failing every fix request, end the
     * session cleanly — same shutdown path as a manual stop — and leave a
     * one-shot reason in prefs so the UI can explain what happened.
     */
    private fun handlePermissionRevoked() {
        prefs.edit().putString(KEY_STOP_REASON, STOP_REASON_PERMISSION_REVOKED).apply()
        stopLogging()
    }

    private fun registerPressureSensor() {
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val pressure = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) ?: return
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val hPa = event.values.firstOrNull() ?: return
                latestPressureAltitude = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, hPa).toDouble()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        pressureListener = listener
        sensorManager?.registerListener(listener, pressure, SensorManager.SENSOR_DELAY_UI)
    }

    private fun unregisterPressureSensor() {
        pressureListener?.let { sensorManager?.unregisterListener(it) }
        pressureListener = null
    }

    private fun createNotification(): Notification {
        val stopIntent = Intent(this, LocationLoggingService::class.java).apply { action = ACTION_STOP }
        val pauseIntent = Intent(this, LocationLoggingService::class.java).apply { action = ACTION_PAUSE }
        val resumeIntent = Intent(this, LocationLoggingService::class.java).apply { action = ACTION_RESUME }
        val stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val pausePendingIntent = PendingIntent.getService(this, 1, pauseIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val resumePendingIntent = PendingIntent.getService(this, 2, resumeIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val mainIntent = Intent(this, MainActivity::class.java)
        val mainPendingIntent = PendingIntent.getActivity(this, 0, mainIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val numbers = liveTelemetry.snapshot()
        val speedStr = notifUnit.formatSpeed(lastLiveSpeedMps)
        val (distVal, distUnit) = notifUnit.formatDistance(numbers.distanceMeters)
        val elapsed = formatElapsed(numbers.recordingElapsedSeconds)

        val title = when {
            isPaused -> getString(R.string.notif_title_paused)
            autoPaused -> getString(R.string.notif_title_auto_paused)
            else -> getString(R.string.notif_title_recording) + "  $speedStr ${notifUnit.speedUnitLabel}"
        }
        val body = "SPD $speedStr ${notifUnit.speedUnitLabel}  ·  DIST $distVal $distUnit  ·  $elapsed"

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(mainPendingIntent)
            .setOngoing(true)

        if (isPaused || autoPaused) builder.addAction(android.R.drawable.ic_media_play, getString(R.string.notif_action_resume), resumePendingIntent)
        else builder.addAction(android.R.drawable.ic_media_pause, getString(R.string.notif_action_pause), pausePendingIntent)
        builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.notif_action_stop), stopPendingIntent)
        return builder.build()
    }

    private fun formatElapsed(totalSeconds: Long): String =
        String.format(Locale.US, "%02d:%02d:%02d", totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(NOTIFICATION_CHANNEL_ID, "Location Logging Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        unregisterPressureSensor()
        toneGenerator?.release()
        toneGenerator = null
        super.onDestroy()
    }
}