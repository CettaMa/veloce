package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.domain.LiveCockpitNumbers
import com.example.gpsspeedlogger.domain.SprintPhase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * (4) 2-column secondary telemetry mosaic from [LiveCockpitNumbers]:
 * DURATION, DISTANCE, MAX, AVG, 0–100 sprint, ELEVATION.
 * Each tile has a header row with label + 14dp icon.
 */
@Composable
internal fun HudGridCard(
    numbers: LiveCockpitNumbers,
    unit: SpeedUnit,
    modifier: Modifier = Modifier,
) {
    val (distValue, distUnit) = unit.formatDistance(numbers.distanceMeters)
    val (elevValue, elevUnit) = unit.formatAltitude(numbers.elevationMeters)
    val maxText = numbers.maxSpeedMps?.let { unit.formatSpeed(it) } ?: "--"
    val avgMps = numbers.avgMovingMps ?: numbers.avgOverallMps
    val avgText = avgMps?.let { unit.formatSpeed(it) } ?: "--"

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Md
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
        ) {
            HudMetric(
                label = "DURATION",
                icon = Icons.Default.Timer,
                value = formatDuration(numbers.recordingElapsedSeconds),
                unitLabel = "",
                sub = if (numbers.recordingElapsedSeconds > 0) "UTC SYNCED" else "STANDBY",
                valueColor = OnSurfaceText,
                modifier = Modifier.weight(1f),
            )
            HudMetric(
                label = "DISTANCE",
                icon = Icons.Default.Straighten,
                value = distValue,
                unitLabel = distUnit,
                sub = "ELLIPSOID WGS84",
                valueColor = PrimaryLime,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
        ) {
            HudMetric(
                label = "MAX SPEED",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                value = maxText,
                unitLabel = unit.speedUnitLabel,
                sub = "PEAK 1-SEC BUFFER",
                valueColor = PrimaryLime,
                modifier = Modifier.weight(1f),
            )
            HudMetric(
                label = "AVG SPEED",
                icon = Icons.Default.Equalizer,
                value = avgText,
                unitLabel = unit.speedUnitLabel,
                sub = "ROLLING ACTIVE",
                valueColor = PrimaryLime,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
        ) {
            SprintTile(numbers = numbers, modifier = Modifier.weight(1f))
            HudMetric(
                label = "ELEVATION",
                icon = Icons.Default.Terrain,
                value = elevValue,
                unitLabel = elevUnit,
                sub = "GNSS ALTITUDE",
                valueColor = OnSurfaceText,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HudMetric(
    label: String,
    icon: ImageVector,
    value: String,
    unitLabel: String,
    sub: String? = null,
    valueColor: Color = OnSurfaceText,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OnSurfaceMuted,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = valueColor,
                fontWeight = FontWeight.SemiBold,
            )
            if (unitLabel.isNotEmpty()) {
                Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceMuted,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        if (sub != null) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
        }
    }
}

/** 0–100 tile driven by the real sprint detector phase. */
@Composable
private fun SprintTile(numbers: LiveCockpitNumbers, modifier: Modifier = Modifier) {
    val sprint = numbers.sprint
    val (value, sub) = when (sprint.phase) {
        SprintPhase.STANDBY -> "READY" to "AUTO-START ARMED"
        SprintPhase.RUNNING -> (sprint.elapsedSeconds?.let {
            String.format(Locale.US, "%.1f S", it)
        } ?: "RUNNING") to "SPRINT → 100"
        SprintPhase.REACHED -> (sprint.elapsedSeconds?.let {
            String.format(Locale.US, "%.1f S", it)
        } ?: "HIT") to "100 REACHED"
    }
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "0–100 KM/H",
                style = MaterialTheme.typography.labelSmall,
                color = SecondaryCyan
            )
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = SecondaryCyan,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall,
            color = if (sprint.phase == SprintPhase.STANDBY) OnSurfaceText else PrimaryLime,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = OnSurfaceMuted
        )
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
