package com.example.gpsspeedlogger.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.gpsspeedlogger.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: FontWeight) =
    Font(res, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))

// Monospaced Telemetry Engine: JetBrains Mono variable TTF
val MonoFont = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
        .map { variable(R.font.jetbrains_mono, it) }
)

// Geometric Command Engine: Space Grotesk variable TTF
val SansFont = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
        .map { variable(R.font.space_grotesk, it) }
)

/** data-md: 18/22 JetBrains Mono 500 — secondary telemetry values. */
val DataMd = TextStyle(
    fontFamily = MonoFont,
    fontWeight = FontWeight.Medium,
    fontSize = 18.sp,
    lineHeight = 22.sp,
    letterSpacing = (-0.18).sp,
    color = OnSurfaceText
)

val Typography = Typography(
    // display-xl: hero telemetry numeral (speed readout) — 64/68 JetBrains Mono 700 (-0.03em)
    displayLarge = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 64.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.92).sp,
        color = OnSurfaceText
    ),
    // display-xl-mobile: compact hero numeral for constrained viewports — 44/48 JetBrains Mono 700 (-0.03em)
    displayMedium = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.32).sp,
        color = OnSurfaceText
    ),
    // data-lg: KPI summary metric values — 28/32 JetBrains Mono 600 (-0.02em)
    displaySmall = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.56).sp,
        color = OnSurfaceText
    ),

    // headline-lg: screen titles and modal headings — 24/30 Space Grotesk 700 (0.04em)
    headlineLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.96.sp,
        color = OnSurfaceText
    ),
    // headline-md: module titles, section banners — 18/24 Space Grotesk 600 (0.02em)
    headlineMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.36.sp,
        color = OnSurfaceText
    ),
    headlineSmall = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.3.sp,
        color = OnSurfaceText
    ),

    // title-sm: card/module titles, session headers — 14/18 Space Grotesk 600 (0.05em)
    titleLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.5.sp,
        color = OnSurfaceText
    ),
    titleMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.7.sp,
        color = OnSurfaceText
    ),
    titleSmall = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        color = OnSurfaceMuted
    ),

    // body-md: explanatory copy, permissions, dialog text — 14/20 Space Grotesk 400 (0em)
    bodyLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.15.sp,
        color = OnSurfaceText
    ),
    bodyMedium = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        color = OnSurfaceText
    ),
    bodySmall = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        color = OnSurfaceMuted
    ),

    // label-caps / data-sm: button CTAs, telemetry unit chips, status tags
    labelLarge = TextStyle(
        fontFamily = SansFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.2.sp,
        color = OnSurfaceText
    ),
    // data-sm: 13/16 JetBrains Mono 500 (0em)
    labelMedium = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        color = OnSurfaceMuted
    ),
    // label-caps: 11/14 JetBrains Mono 600 (0.12em) — clamped to 11sp min per AGENT_PROMPT
    labelSmall = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.32.sp,
        color = OnSurfaceMuted
    )
)
