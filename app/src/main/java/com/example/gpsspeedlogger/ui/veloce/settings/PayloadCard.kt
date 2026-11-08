package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.Settings
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
/**
 * SENSOR PAYLOAD card: Material Symbols Hub icon, 6 real channel toggles,
 * and dynamic "6 CHANNELS" header tag.
 */
@Composable
internal fun PayloadCard(
    settings: Settings,
    onAutoPause: (Boolean) -> Unit,
    onAutoPauseSeconds: (Long) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onSpeedAlert: (Float?) -> Unit,
    onHudMirror: (Boolean) -> Unit,
    onHudNightDim: (Boolean) -> Unit,
    onBarometric: (Boolean) -> Unit,
) {
    var speedAlertEnabled by remember(settings.speedAlertMps) {
        mutableStateOf(settings.speedAlertMps != null)
    }

    SettingsCard(
        title = "SENSOR PAYLOAD",
        icon = Icons.Default.Hub,
        iconTint = PrimaryLime,
        trailing = "6 CHANNELS"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)) {
            SettingRow(
                title = "GNSS Core",
                subtitle = "PVT POSITION · VELOCITY · HEADING — ALWAYS ON",
                checked = true,
                onChecked = {},
                locked = true,
                badge = "SYS CORE",
            )
            SettingRow(
                title = "Auto-pause when stationary",
                subtitle = "PAUSES RECORDING WHEN STILL — REAL FILTER",
                checked = settings.autoPauseEnabled,
                onChecked = onAutoPause,
            )
            if (settings.autoPauseEnabled) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("STATIONARY TIMEOUT", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                        Text(
                            "${settings.autoPauseStationarySeconds} S",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryLime,
                        )
                    }
                    Slider(
                        value = settings.autoPauseStationarySeconds.toFloat(),
                        onValueChange = { onAutoPauseSeconds(it.toLong().coerceIn(5L, 120L)) },
                        valueRange = 5f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = PrimaryLime,
                            activeTrackColor = PrimaryLime,
                            inactiveTrackColor = SurfaceCardHigh,
                        ),
                    )
                }
            }
            SettingRow(
                title = "Keep screen on",
                subtitle = "WAKE LOCK WHILE RECORDING",
                checked = settings.keepScreenOn,
                onChecked = onKeepScreenOn,
            )
            SettingRow(
                title = "Speed alert",
                subtitle = if (settings.speedAlertMps != null) {
                    "ALERT ABOVE %.0f KM/H".format(settings.speedAlertMps * 3.6f)
                } else "OFF — ENABLE THEN SLIDER APPEARS",
                checked = speedAlertEnabled,
                onChecked = { enabled ->
                    speedAlertEnabled = enabled
                    onSpeedAlert(if (enabled) 100f / 3.6f else null)
                },
            )
            if (speedAlertEnabled) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("ALERT THRESHOLD", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                        Text(
                            "%.0f KM/H".format((settings.speedAlertMps ?: (100f / 3.6f)) * 3.6f),
                            style = MaterialTheme.typography.labelMedium,
                            color = SecondaryCyan,
                        )
                    }
                    Slider(
                        value = settings.speedAlertMps ?: (100f / 3.6f),
                        onValueChange = { onSpeedAlert(it) },
                        valueRange = 5f..80f,
                        colors = SliderDefaults.colors(
                            thumbColor = SecondaryCyan,
                            activeTrackColor = SecondaryCyan,
                            inactiveTrackColor = SurfaceCardHigh,
                        ),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)) {
                Text("HUD MODE", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs),
                ) {
                    HudModeOption(
                        title = "LANGSUNG",
                        subtitle = "MENGHADAP PENGEMUDI",
                        active = !settings.hudMirror,
                        onClick = { onHudMirror(false) },
                        modifier = Modifier.weight(1f),
                    )
                    HudModeOption(
                        title = "PANTULAN KACA",
                        subtitle = "FLIP VERTIKAL",
                        active = settings.hudMirror,
                        onClick = { onHudMirror(true) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            SettingRow(
                title = "HUD night dim",
                subtitle = "LOW-BRIGHTNESS NIGHT COCKPIT",
                checked = settings.hudNightDim,
                onChecked = onHudNightDim,
            )
            SettingRow(
                title = "Barometric elevation",
                subtitle = "USE PRESSURE SENSOR WHEN PRESENT",
                checked = settings.useBarometricElevation,
                onChecked = onBarometric,
                badge = "IF AVAILABLE",
            )
        }
    }
}

@Composable
private fun HudModeOption(
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(VeloceRadius.Precision))
            .background(if (active) PrimaryLime else SurfaceCardHigh)
            .then(
                if (!active) Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(VeloceRadius.Precision))
                else Modifier
            )
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) OnPrimaryLime else OnSurfaceText,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) OnPrimaryLime.copy(alpha = 0.7f) else OnSurfaceMuted,
        )
    }
}
