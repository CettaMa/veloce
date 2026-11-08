package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.map.SpeedMapController
import com.example.gpsspeedlogger.ui.map.SpeedMapView
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * (1) Track-position map card: real [SpeedMapView] driven by the live fix,
 * honest status chips, bottom gradient overlay, 144dp map height,
 * ELEVATION/ACCURACY/BEARING strip, and a FULLSCREEN MAP pill.
 */
@Composable
internal fun HudMapCard(
    point: LocationPoint?,
    profileLabel: String,
    isLogging: Boolean,
    elevationMeters: Double?,
    unit: SpeedUnit,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val controller = remember(context) { SpeedMapController(context) }

    LaunchedEffect(point?.latitude, point?.longitude) {
        if (point != null) {
            controller.setPosition(point.latitude, point.longitude)
            controller.animateTo(point.latitude, point.longitude)
        } else {
            controller.clearPosition()
        }
    }

    val (elevValue, elevUnit) = unit.formatAltitude(elevationMeters)

    VeloceCard(
        modifier = modifier,
        contentPadding = 0.dp,
        spacing = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp),
        ) {
            SpeedMapView(controller = controller, modifier = Modifier.matchParentSize())

            // Bottom gradient overlay to blend map into card background
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.6f to SurfaceCard.copy(alpha = 0.4f),
                            1f to SurfaceCard
                        )
                    )
            )

            // Top-left: honest fix/recording chip with green dot
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(VeloceSpace.Sm),
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudChip(
                    text = when {
                        point == null -> "NO FIX · STANDBY"
                        isLogging -> "REC · GPS FIX"
                        else -> "GPS FIX"
                    },
                    accent = point != null,
                    showDot = point != null
                )
            }

            // Top-right: real recording profile
            HudChip(
                text = profileLabel,
                accent = false,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(VeloceSpace.Sm),
            )

            // Bottom-right: FULLSCREEN MAP pill
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(VeloceSpace.Sm)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenFullscreen),
                color = ObsidianBase.copy(alpha = 0.9f),
                shape = RoundedCornerShape(VeloceRadius.Pill),
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "Open fullscreen HUD",
                        tint = OnSurfaceMuted,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "FULLSCREEN MAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ELEVATION / ACCURACY / BEARING strip with top hairline divider
        Surface(
            modifier = Modifier.fillMaxWidth().height(1.dp),
            color = HairlineBorder
        ) {}
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCardHigh)
                .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudStripField(
                label = "ELEVATION",
                value = elevValue,
                unitLabel = elevUnit,
                modifier = Modifier.weight(1f),
            )
            HudStripDivider()
            HudStripField(
                label = "ACCURACY",
                value = point?.let { String.format(Locale.US, "±%.1f", it.horizontalAccuracyMeters) } ?: "--",
                unitLabel = "M",
                modifier = Modifier.weight(1f),
            )
            HudStripDivider()
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "BEARING",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                )
                Text(
                    text = point?.bearingDegrees?.let {
                        String.format(Locale.US, "%03.0f° %s", it, compassWind(it))
                    } ?: "--",
                    style = DataMd,
                    color = SecondaryCyan,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HudChip(
    text: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    Surface(
        modifier = modifier,
        color = ObsidianBase.copy(alpha = 0.9f),
        shape = RoundedCornerShape(VeloceRadius.Pill),
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(PrimaryLime, CircleShape)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (accent) PrimaryLime else OnSurfaceMuted,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun HudStripField(label: String, value: String, unitLabel: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = DataMd,
                color = OnSurfaceText,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(VeloceSpace.Xs))
            Text(text = unitLabel, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        }
    }
}

@Composable
private fun HudStripDivider() {
    Spacer(modifier = Modifier.width(VeloceSpace.Sm))
    Box(
        modifier = Modifier
            .size(width = 1.dp, height = 24.dp)
            .background(HairlineBorder),
    )
    Spacer(modifier = Modifier.width(VeloceSpace.Sm))
}

private fun compassWind(degrees: Float): String {
    val winds = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((degrees + 22.5f) / 45f).toInt() % 8 + 8) % 8
    return winds[idx]
}
