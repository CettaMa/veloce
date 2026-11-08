package com.example.gpsspeedlogger.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val VeloceDarkColorScheme = darkColorScheme(
    primary = PrimaryLime,
    onPrimary = OnPrimaryLime,
    primaryContainer = PrimaryLime,
    onPrimaryContainer = OnPrimaryLime,

    secondary = SecondaryCyan,
    onSecondary = ObsidianBase,
    secondaryContainer = SecondaryCyanDim,
    onSecondaryContainer = SecondaryCyan,

    tertiary = OnSurfaceMuted,
    onTertiary = OnSurfaceText,

    error = CriticalRed,
    onError = OnSurfaceText,
    errorContainer = CriticalRedDim,
    onErrorContainer = CriticalRed,

    background = ObsidianBase,
    onBackground = OnSurfaceText,

    surface = SurfaceCard,
    onSurface = OnSurfaceText,
    surfaceVariant = SurfaceCardHigh,
    onSurfaceVariant = OnSurfaceMuted,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceCardHigh,
    surfaceContainerHighest = SurfaceCardHighest,

    outline = HairlineBorder,
    outlineVariant = HairlineBorder
)

@Composable
fun VeloceTheme(
    content: @Composable () -> Unit,
) {
    // Strictly consistent Veloce Precision Instrument scheme — no dynamic
    // Material You to maintain instrument-grade brand integrity.
    val colorScheme = VeloceDarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = ObsidianBase.toArgb()
                window.navigationBarColor = ObsidianBase.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VeloceShapes,
        content = content
    )
}
