package com.example.gpsspeedlogger.domain

/**
 * Battery/accuracy trade-off profile for GPS fix requests (Phase 6 §9.2).
 * Pure data — no Android or Play Services imports, matching the rest of
 * `domain/`; [LocationLoggingService] maps [highAccuracy] to a
 * FusedLocationProviderClient Priority constant.
 */
enum class RecordingProfile(
    val label: String,
    val highAccuracy: Boolean,
    val intervalMs: Long,
    val minUpdateIntervalMs: Long,
    val minUpdateDistanceMeters: Float,
    val waitForAccurateLocation: Boolean,
    val drainEstimateLabel: String,
    val description: String
) {
    HIGH_ACCURACY(
        label = "High Accuracy",
        highAccuracy = true,
        intervalMs = 1000L,
        minUpdateIntervalMs = 500L,
        minUpdateDistanceMeters = 0f,
        waitForAccurateLocation = false,
        drainEstimateLabel = "HIGH DRAIN",
        description = "1 Hz fixes, no distance filter. Best for performance runs and lap timing."
    ),
    BALANCED(
        label = "Balanced",
        highAccuracy = true,
        intervalMs = 2000L,
        minUpdateIntervalMs = 1000L,
        minUpdateDistanceMeters = 1f,
        waitForAccurateLocation = false,
        drainEstimateLabel = "MODERATE DRAIN",
        description = "0.5 Hz fixes. Good default for everyday drives."
    ),
    ENDURANCE(
        label = "Endurance",
        highAccuracy = false,
        intervalMs = 5000L,
        minUpdateIntervalMs = 3000L,
        minUpdateDistanceMeters = 5f,
        waitForAccurateLocation = true,
        drainEstimateLabel = "LOW DRAIN",
        description = "Coarser fixes with a distance filter. Best for long tours where battery matters more than precision."
    );

    companion object {
        val DEFAULT = BALANCED
        fun fromNameOrDefault(name: String?): RecordingProfile =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
