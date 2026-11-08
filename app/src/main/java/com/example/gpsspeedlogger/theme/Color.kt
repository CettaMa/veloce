package com.example.gpsspeedlogger.theme

import androidx.compose.ui.graphics.Color

// Veloce Precision Instrument Palette — Nordic Precision / Swiss Technical
// telemetry cockpit. Obsidian dark canvas with high-voltage chromatic
// highlights reserved strictly for actionable states and live data peaks.

// Neutral canvas hierarchy (flat tonal steps, zero drop-shadow philosophy)
val ObsidianBase = Color(0xFF090A0F)          // Level 0: floor / base viewport / raw map plane
val SurfaceCard = Color(0xFF12141A)           // Level 1: primary telemetry cards, map base
val SurfaceCardHigh = Color(0xFF1A1D24)       // Level 2: data modules, input troughs, tab rails
val SurfaceCardHighest = Color(0xFF222733)    // Level 3: hover / active touch feedback
val HairlineBorder = Color(0x14FFFFFF)        // 1px rgba(255,255,255,0.08) structural framing
val AmoledBlack = Color(0xFF000000)          // True black: pixels off on OLED (fullscreen HUD)

// High-voltage instrument accents
val PrimaryLime = Color(0xFFD8FF3E)           // Primary trigger, live recording, delta gains
val PrimaryLimeDim = Color(0x3DD8FF3E)        // ~24% alpha container
val SecondaryCyan = Color(0xFF00E5FF)         // Secondary telemetry vectors, calculated speed
val SecondaryCyanDim = Color(0x3D00E5FF)
val CriticalRed = Color(0xFFFF3B30)           // Critical / braking / delete / stop states
val CriticalRedDim = Color(0x3DFF3B30)
val CautionAmber = Color(0xFFFF9500)          // Sensor warmup / caution accents
val ConfidenceGreen = Color(0xFF30D158)       // High-confidence signal lock

// Typography & content tones
val OnSurfaceText = Color(0xFFFFFFFF)         // Primary text / numeric readouts
val OnSurfaceMuted = Color(0xFF64748B)        // Muted Slate — secondary text, units, captions
val OnPrimaryLime = Color(0xFF090A0F)         // Contrast text on Hyper Lime surfaces
