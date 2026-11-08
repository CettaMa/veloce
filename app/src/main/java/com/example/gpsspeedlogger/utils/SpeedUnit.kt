package com.example.gpsspeedlogger.utils

import java.util.Locale

enum class SpeedUnit(
    val label: String,
    val speedUnitLabel: String,
    val distUnitLabel: String,
    val altUnitLabel: String
) {
    KMH("KM/H", "KM/H", "KM", "M"),
    MPH("MPH", "MPH", "MILES", "FT"),
    KNOTS("KTS", "KNOTS", "NM", "M");

    fun convertSpeed(mps: Float?): Float? {
        if (mps == null) return null
        return when (this) {
            KMH -> mps * 3.6f
            MPH -> mps * 2.236936f
            KNOTS -> mps * 1.943844f
        }
    }

    fun formatSpeed(mps: Float?): String {
        val converted = convertSpeed(mps) ?: return "00.0"
        return String.format(Locale.US, "%.1f", converted)
    }

    fun formatDistance(meters: Double): Pair<String, String> {
        return when (this) {
            KMH -> {
                val km = meters / 1000.0
                if (km >= 1.0) Pair(String.format(Locale.US, "%.2f", km), "KM")
                else Pair(String.format(Locale.US, "%.0f", meters), "METERS")
            }
            MPH -> {
                val miles = meters * 0.000621371
                if (miles >= 0.1) Pair(String.format(Locale.US, "%.2f", miles), "MILES")
                else Pair(String.format(Locale.US, "%.0f", meters * 3.28084), "FEET")
            }
            KNOTS -> {
                val nm = meters * 0.000539957
                if (nm >= 0.1) Pair(String.format(Locale.US, "%.2f", nm), "NM")
                else Pair(String.format(Locale.US, "%.0f", meters), "METERS")
            }
        }
    }

    fun formatAltitude(meters: Double?): Pair<String, String> {
        if (meters == null) return Pair("--", altUnitLabel)
        return when (this) {
            KMH, KNOTS -> Pair(String.format(Locale.US, "%.0f", meters), "M")
            MPH -> Pair(String.format(Locale.US, "%.0f", meters * 3.28084), "FT")
        }
    }

    fun next(): SpeedUnit {
        return when (this) {
            KMH -> MPH
            MPH -> KNOTS
            KNOTS -> KMH
        }
    }
}
