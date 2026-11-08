package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import java.util.UUID

/**
 * Veloce HUD route: vertical card document in mockup block order —
 * map, hero velocity, record trigger, telemetry mosaic, 60s trace,
 * recording-profile footer.
 *
 * Every number traces to [MainViewModel.lastPoint], `liveTelemetry`, or
 * `settings`. Mockup elements without a real backing source are omitted.
 */
@Composable
fun HudRoute(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
    onOpenFullscreenHud: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val lastPoint by viewModel.lastPoint.collectAsStateWithLifecycle(null)
    val unit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val isLogging by viewModel.isLogging.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val telemetry by viewModel.liveTelemetry.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = VeloceSpace.Gutter, vertical = VeloceSpace.Md),
        verticalArrangement = Arrangement.spacedBy(VeloceSpace.Md),
    ) {
        // (1) Track-position map card with honest GNSS chips.
        HudMapCard(
            point = lastPoint,
            profileLabel = settings.recordingProfile.label.uppercase(),
            isLogging = isLogging,
            elevationMeters = telemetry.numbers.elevationMeters,
            unit = unit,
            onOpenFullscreen = onOpenFullscreenHud,
        )

        // (2) Hero Doppler velocity with direct unit selection.
        HudHeroCard(
            point = lastPoint,
            unit = unit,
            speedAlertActive = telemetry.speedAlertActive,
            pointCount = telemetry.numbers.pointCount,
            onSelectUnit = { selectedUnit -> viewModel.setSpeedUnit(selectedUnit) },
        )

        // (3) Full-bleed record trigger + pause/resume affordance.
        HudTrigger(
            isLogging = isLogging,
            isPaused = isPaused,
            autoPaused = telemetry.autoPaused,
            onToggleLogging = {
                if (isLogging) viewModel.stopLogging(context)
                else viewModel.startLogging(context, UUID.randomUUID().toString())
            },
            onTogglePause = {
                if (isPaused) viewModel.resumeLogging(context)
                else viewModel.pauseLogging(context)
            },
        )

        // (4) 2-col telemetry mosaic from liveTelemetry.numbers.
        HudGridCard(numbers = telemetry.numbers, unit = unit)

        // (5) 60s GPS trace from the real sparkline window.
        HudTraceCard(sparkline = telemetry.numbers.sparkline, unit = unit)

        // (6) Recording-profile footer -> settings.
        HudProfileFooter(
            profileLabel = settings.recordingProfile.label.uppercase(),
            profileDetail = "${settings.recordingProfile.drainEstimateLabel} · " +
                "${settings.recordingProfile.intervalMs / 1000}S FIX",
            onOpenSettings = onOpenSettings,
        )
    }
}

/** Correction-profile footer row: real recording profile, routes to settings. */
@Composable
private fun HudProfileFooter(
    profileLabel: String,
    profileDetail: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VeloceCard(
        modifier = modifier.clickable(onClick = onOpenSettings),
        contentPadding = VeloceSpace.Sm,
        spacing = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(VeloceRadius.Precision))
                    .background(SurfaceCardHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.GpsFixed,
                    contentDescription = null,
                    tint = PrimaryLime,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(VeloceSpace.Md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RECORDING PROFILE: $profileLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceText,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = profileDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                )
            }
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "Open settings",
                tint = OnSurfaceMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
