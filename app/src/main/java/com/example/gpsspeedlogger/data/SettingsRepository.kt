package com.example.gpsspeedlogger.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.gpsspeedlogger.domain.FilterConfig
import com.example.gpsspeedlogger.domain.Landmark
import com.example.gpsspeedlogger.domain.RecordingProfile
import com.example.gpsspeedlogger.utils.SpeedUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Structured user settings, backed by DataStore Preferences. */
data class Settings(
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val maxAccuracyMeters: Float = 25f,
    val maxPlausibleMps: Float = 400f / 3.6f,
    val minDisplacementFactor: Float = 0.5f,
    val segmentBreakSeconds: Long = 30L,
    val recordingProfile: RecordingProfile = RecordingProfile.DEFAULT,
    val autoPauseEnabled: Boolean = false,
    val autoPauseStationarySeconds: Long = 10L,
    val keepScreenOn: Boolean = true,
    val speedAlertMps: Float? = null,
    val hudMirror: Boolean = false,
    val hudNightDim: Boolean = false,
    val defaultExportFormat: String = "csv",
    val useBarometricElevation: Boolean = true,
    val targetLandmarks: List<Landmark> = emptyList()
) {
    val filterConfig: FilterConfig
        get() = FilterConfig(
            maxAccuracyMeters = maxAccuracyMeters,
            maxPlausibleMps = maxPlausibleMps,
            minDisplacementFactor = minDisplacementFactor
        )
}

class SettingsRepository(
    private val dataStore: DataStore<Preferences>
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val KEY_SPEED_UNIT = stringPreferencesKey("speed_unit")
        private val KEY_MAX_ACCURACY = floatPreferencesKey("max_accuracy_meters")
        private val KEY_MAX_PLAUSIBLE = floatPreferencesKey("max_plausible_mps")
        private val KEY_MIN_DISPLACEMENT = floatPreferencesKey("min_displacement_factor")
        private val KEY_SEGMENT_BREAK = longPreferencesKey("segment_break_seconds")
        private val KEY_RECORDING_PROFILE = stringPreferencesKey("recording_profile")
        private val KEY_AUTO_PAUSE = booleanPreferencesKey("auto_pause_enabled")
        private val KEY_AUTO_PAUSE_SECONDS = longPreferencesKey("auto_pause_stationary_seconds")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val KEY_SPEED_ALERT = floatPreferencesKey("speed_alert_mps")
        private val KEY_HUD_MIRROR = booleanPreferencesKey("hud_mirror")
        private val KEY_HUD_NIGHT_DIM = booleanPreferencesKey("hud_night_dim")
        private val KEY_EXPORT_FORMAT = stringPreferencesKey("default_export_format")
        private val KEY_BAROMETRIC = booleanPreferencesKey("use_barometric_elevation")
        private val KEY_TARGET_LANDMARKS = stringPreferencesKey("target_landmarks")
    }

    val settings: Flow<Settings> = dataStore.data.map { prefs ->
        val landmarks = prefs[KEY_TARGET_LANDMARKS]?.let { raw ->
            runCatching { json.decodeFromString<List<Landmark>>(raw) }.getOrDefault(emptyList())
        } ?: emptyList()

        Settings(
            speedUnit = runCatching { SpeedUnit.valueOf(prefs[KEY_SPEED_UNIT] ?: SpeedUnit.KMH.name) }
                .getOrDefault(SpeedUnit.KMH),
            maxAccuracyMeters = prefs[KEY_MAX_ACCURACY] ?: 25f,
            maxPlausibleMps = prefs[KEY_MAX_PLAUSIBLE] ?: (400f / 3.6f),
            minDisplacementFactor = prefs[KEY_MIN_DISPLACEMENT] ?: 0.5f,
            segmentBreakSeconds = prefs[KEY_SEGMENT_BREAK] ?: 30L,
            recordingProfile = RecordingProfile.fromNameOrDefault(prefs[KEY_RECORDING_PROFILE]),
            autoPauseEnabled = prefs[KEY_AUTO_PAUSE] ?: false,
            autoPauseStationarySeconds = prefs[KEY_AUTO_PAUSE_SECONDS] ?: 10L,
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            speedAlertMps = prefs[KEY_SPEED_ALERT],
            hudMirror = prefs[KEY_HUD_MIRROR] ?: false,
            hudNightDim = prefs[KEY_HUD_NIGHT_DIM] ?: false,
            defaultExportFormat = prefs[KEY_EXPORT_FORMAT] ?: "csv",
            useBarometricElevation = prefs[KEY_BAROMETRIC] ?: true,
            targetLandmarks = landmarks
        )
    }

    val speedUnit: Flow<SpeedUnit> = settings.map { it.speedUnit }
    val recordingProfile: Flow<RecordingProfile> = settings.map { it.recordingProfile }
    val segmentBreakSeconds: Flow<Long> = settings.map { it.segmentBreakSeconds }

    suspend fun getSettings(): Settings = settings.first()

    suspend fun setSpeedUnit(unit: SpeedUnit) =
        dataStore.edit { it[KEY_SPEED_UNIT] = unit.name }

    suspend fun setMaxAccuracyMeters(v: Float) =
        dataStore.edit { it[KEY_MAX_ACCURACY] = v }

    suspend fun setMaxPlausibleMps(v: Float) =
        dataStore.edit { it[KEY_MAX_PLAUSIBLE] = v }

    suspend fun setMinDisplacementFactor(v: Float) =
        dataStore.edit { it[KEY_MIN_DISPLACEMENT] = v }

    suspend fun setSegmentBreakSeconds(v: Long) =
        dataStore.edit { it[KEY_SEGMENT_BREAK] = v }

    suspend fun setRecordingProfile(v: RecordingProfile) =
        dataStore.edit { it[KEY_RECORDING_PROFILE] = v.name }

    suspend fun setAutoPause(v: Boolean) =
        dataStore.edit { it[KEY_AUTO_PAUSE] = v }

    suspend fun setAutoPauseStationarySeconds(v: Long) =
        dataStore.edit { it[KEY_AUTO_PAUSE_SECONDS] = v }

    suspend fun setKeepScreenOn(v: Boolean) =
        dataStore.edit { it[KEY_KEEP_SCREEN_ON] = v }

    suspend fun setSpeedAlert(v: Float?) =
        dataStore.edit { if (v == null) it.remove(KEY_SPEED_ALERT) else it[KEY_SPEED_ALERT] = v }

    suspend fun setHudMirror(v: Boolean) =
        dataStore.edit { it[KEY_HUD_MIRROR] = v }

    suspend fun setHudNightDim(v: Boolean) =
        dataStore.edit { it[KEY_HUD_NIGHT_DIM] = v }

    suspend fun setDefaultExportFormat(v: String) =
        dataStore.edit { it[KEY_EXPORT_FORMAT] = v }

    suspend fun setUseBarometricElevation(v: Boolean) =
        dataStore.edit { it[KEY_BAROMETRIC] = v }

    suspend fun addLandmark(landmark: Landmark) =
        dataStore.edit { prefs ->
            val existing = prefs[KEY_TARGET_LANDMARKS]?.let { raw ->
                runCatching { json.decodeFromString<List<Landmark>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = existing.filter { it.id != landmark.id } + landmark
            prefs[KEY_TARGET_LANDMARKS] = json.encodeToString(updated)
        }

    suspend fun removeLandmark(landmarkId: String) =
        dataStore.edit { prefs ->
            val existing = prefs[KEY_TARGET_LANDMARKS]?.let { raw ->
                runCatching { json.decodeFromString<List<Landmark>>(raw) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = existing.filter { it.id != landmarkId }
            prefs[KEY_TARGET_LANDMARKS] = json.encodeToString(updated)
        }
}
