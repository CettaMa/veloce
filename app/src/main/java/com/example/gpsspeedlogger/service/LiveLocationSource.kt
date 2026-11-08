package com.example.gpsspeedlogger.service

import android.content.Context
import android.location.Location
import android.os.Looper
import com.example.gpsspeedlogger.ServiceLocator
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground-only live location feed, independent of any recording session.
 * Provides the HUD's speed/position while the app is visible. When there is no
 * current fix it emits null — so the HUD shows NO FIX / STANDBY instead of a
 * stale speed from a previous session.
 */
class LiveLocationSource(private val context: Context) {

    private val fused = ServiceLocator.fusedLocationClient()
    private val _location = MutableStateFlow<Location?>(null)
    val location: StateFlow<Location?> = _location.asStateFlow()

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { _location.value = it }
        }
    }

    private var active = false

    /** Start listening (call while the app is visible). Safe to re-call. */
    fun start() {
        if (active) return
        active = true
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()
        try {
            val navLocale = _location.value
            if (navLocale == null) _location.value = null // keep STANDBY until first fix
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            active = false
        }
    }

    /** Stop listening (call when the app hides). */
    fun stop() {
        if (!active) return
        active = false
        fused.removeLocationUpdates(callback)
        // Drop the feed so the UI never holds a stale fix across sessions.
        _location.value = null
    }
}