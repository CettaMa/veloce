package com.example.gpsspeedlogger

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.gpsspeedlogger.data.AppDatabase
import com.example.gpsspeedlogger.data.SessionRepository
import com.example.gpsspeedlogger.data.SettingsRepository
import com.example.gpsspeedlogger.service.LiveTelemetryBus
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices

/**
 * Lightweight manual dependency container (survives the Hilt Gradle plugin's
 * incompatibility with AGP 9 — see phase report). Provides process-wide
 * singletons; every component that needs the DB/repository/settings goes
 * through here instead of calling AppDatabase.getDatabase() directly.
 */
object ServiceLocator {
    private lateinit var context: Context

    @Volatile private var database: AppDatabase? = null
    @Volatile private var repository: SessionRepository? = null
    @Volatile private var settingsRepository: SettingsRepository? = null
    @Volatile private var dataStore: DataStore<Preferences>? = null
    @Volatile private var fusedLocationClient: FusedLocationProviderClient? = null
    @Volatile private var telemetryBus: LiveTelemetryBus? = null

    fun init(context: Context) {
        this.context = context.applicationContext
    }

    fun database(): AppDatabase =
        database ?: synchronized(this) {
            database ?: AppDatabase.getDatabase(context).also { database = it }
        }

    fun repository(): SessionRepository =
        repository ?: synchronized(this) {
            repository ?: SessionRepository(
                database().locationPointDao(),
                database().sessionDao(),
                database().markerDao()
            ).also { repository = it }
        }

    fun settingsRepository(): SettingsRepository =
        settingsRepository ?: synchronized(this) {
            settingsRepository ?: SettingsRepository(dataStore()).also { settingsRepository = it }
        }

    fun dataStore(): DataStore<Preferences> =
        dataStore ?: synchronized(this) {
            dataStore ?: PreferenceDataStoreFactory.create(
                produceFile = { context.preferencesDataStoreFile("settings") }
            ).also { dataStore = it }
        }

    fun fusedLocationClient(): FusedLocationProviderClient =
        fusedLocationClient ?: synchronized(this) {
            fusedLocationClient ?: LocationServices.getFusedLocationProviderClient(context)
                .also { fusedLocationClient = it }
        }

    /** Live cockpit telemetry bus shared by the service and the ViewModel. */
    fun telemetryBus(): LiveTelemetryBus =
        telemetryBus ?: synchronized(this) {
            telemetryBus ?: LiveTelemetryBus().also { telemetryBus = it }
        }
}