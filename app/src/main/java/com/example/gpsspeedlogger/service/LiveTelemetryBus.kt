package com.example.gpsspeedlogger.service

import com.example.gpsspeedlogger.domain.LiveCockpitNumbers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The full UI-facing live cockpit state: the numeric accumulators populated by
 * the recording service, overlaid with the control flags (recording, manual
 * pause, auto-pause) that only the service/service state knows.
 *
 * Held in a process-wide singleton so both the foreground service and the
 * ViewModel read the same live feed — the deck, the HUD, and the notification
 * never disagree about the current session.
 */
data class LiveCockpitState(
    val numbers: LiveCockpitNumbers = LiveCockpitNumbers(),
    /** A recording session is active and accepting fixes. */
    val recording: Boolean = false,
    /** Manual pause is active (logging stopped by the user). */
    val isPaused: Boolean = false,
    /** Auto-pause (stationary) is active — distinct from manual pause. */
    val autoPaused: Boolean = false,
    /** Configured over-speed threshold, if any. */
    val speedLimitMps: Float? = null,
    /** Over-speed alert is currently armed (above the threshold). */
    val speedAlertActive: Boolean = false
) {
    companion object {
        val IDLE = LiveCockpitState()
    }
}

/** Simple process-wide mutable holder for [LiveCockpitState]. */
class LiveTelemetryBus {
    private val _state = MutableStateFlow(LiveCockpitState.IDLE)
    val state: StateFlow<LiveCockpitState> = _state.asStateFlow()
    fun publish(s: LiveCockpitState) { _state.value = s }
}