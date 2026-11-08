package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * (2) Hero Doppler velocity card: displayMedium (44sp) mono readout,
 * speed icon, segmented pill selecting unit directly, and CALC VELOCITY diagnostics.
 */
@Composable
internal fun HudHeroCard(
    point: LocationPoint?,
    unit: SpeedUnit,
    speedAlertActive: Boolean,
    pointCount: Int,
    onSelectUnit: (SpeedUnit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val heroText = unit.formatSpeed(point?.gpsSpeedMps)
    val heroColor = if (speedAlertActive) CriticalRed else PrimaryLime
    val calcText = unit.formatSpeed(point?.calculatedSpeedMps)

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Lg,
        spacing = VeloceSpace.Xs
    ) {
        // Title row: speed icon + VELOCITY (DOPPLER) + unit pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = null,
                    tint = PrimaryLime,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "VELOCITY (DOPPLER)",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
            HudUnitPill(unit = unit, onSelectUnit = onSelectUnit)
        }

        Spacer(modifier = Modifier.height(VeloceSpace.Xs))

        // Hero speed readout numeral (44sp displayMedium) + unit label (DataMd)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = heroText,
                    style = MaterialTheme.typography.displayMedium,
                    color = heroColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Text(
                    text = unit.label,
                    style = DataMd,
                    color = heroColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            if (point == null) {
                Text(
                    text = "AWAITING FIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                )
            }
        }

        Spacer(modifier = Modifier.height(VeloceSpace.Xs))

        // Sub-diagnostics: CALC VELOCITY and fix accuracy
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(SecondaryCyan, CircleShape),
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                Text(
                    text = "CALC VELOCITY:",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                Text(
                    text = calcText,
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryCyan,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = fixMeta(point, pointCount),
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
            )
        }
    }
}

/** Segmented unit pill; reflects DESIGN.md Mode Toggles, direct unit selection. */
@Composable
private fun HudUnitPill(unit: SpeedUnit, onSelectUnit: (SpeedUnit) -> Unit) {
    Surface(
        color = ObsidianBase,
        shape = RoundedCornerShape(VeloceRadius.Pill)
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpeedUnit.entries.forEach { entry ->
                val active = entry == unit
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .widthIn(min = 44.dp)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = { if (!active) onSelectUnit(entry) }
                        )
                        .background(
                            if (active) SurfaceCardHigh else Color.Transparent,
                            RoundedCornerShape(VeloceRadius.Pill)
                        )
                        .drawBehind {
                            if (active) {
                                val strokeW = 2.dp.toPx()
                                drawLine(
                                    color = PrimaryLime,
                                    start = Offset(0f, size.height - strokeW / 2),
                                    end = Offset(size.width, size.height - strokeW / 2),
                                    strokeWidth = strokeW
                                )
                            }
                        }
                        .padding(horizontal = VeloceSpace.Sm, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) OnSurfaceText else OnSurfaceMuted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun fixMeta(point: LocationPoint?, pointCount: Int): String {
    val acc = point?.let { String.format(Locale.US, "±%.0fM", it.horizontalAccuracyMeters) } ?: "NO FIX"
    return "$acc · $pointCount PTS"
}
