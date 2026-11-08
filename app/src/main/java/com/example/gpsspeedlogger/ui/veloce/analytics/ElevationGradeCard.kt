package com.example.gpsspeedlogger.ui.veloce.analytics

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import com.example.gpsspeedlogger.utils.TrackDecimator

/**
 * Elevation profile card: Landscape header icon, MIN/MAX stats, 96dp altitude curve
 * with vertical gradient fade, peak indicator dot, and net elevation badge overlay.
 */
@Composable
internal fun ElevationGradeCard(
    points: List<LocationPoint>,
    analytics: SessionAnalytics,
    unit: SpeedUnit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val renderPoints = remember(points) { TrackDecimator.decimate(points, 800) }

    val minAlt = analytics.minAltitudeMeters
    val maxAlt = analytics.maxAltitudeMeters
    val (minText, minUnit) = unit.formatAltitude(minAlt)
    val (maxText, maxUnit) = unit.formatAltitude(maxAlt)
    val netMeters = if (minAlt != null && maxAlt != null) maxAlt - minAlt else null
    val (netText, netUnit) = unit.formatAltitude(netMeters)
    val (gainText, gainUnit) = unit.formatAltitude(analytics.elevationGainMeters)
    val (lossText, lossUnit) = unit.formatAltitude(analytics.elevationLossMeters)

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Landscape,
                    contentDescription = null,
                    tint = OnSurfaceMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "ELEVATION & GRADE",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row {
                Text(
                    text = "MIN ",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "$minText$minUnit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "   MAX ",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "$maxText$maxUnit",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryLime
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val alts = renderPoints.map { it.altitudeMeters }
                val lo = alts.minOrNull() ?: 0.0
                val hi = alts.maxOrNull() ?: 1.0
                val span = (hi - lo).takeIf { it > 0 } ?: 1.0
                val w = size.width
                val h = size.height

                fun xFor(i: Int): Float =
                    if (renderPoints.size <= 1) 0f
                    else (i.toFloat() / (renderPoints.size - 1)) * w

                fun yFor(alt: Double): Float =
                    (h - 4.dp.toPx() - ((alt - lo) / span) * (h - 8.dp.toPx())).toFloat()

                val fill = Path()
                val line = Path()
                var peakIndex = 0
                var peakAlt = lo
                renderPoints.forEachIndexed { i, p ->
                    val x = xFor(i)
                    val y = yFor(p.altitudeMeters)
                    if (p.altitudeMeters > peakAlt) {
                        peakAlt = p.altitudeMeters
                        peakIndex = i
                    }
                    if (i == 0) {
                        fill.moveTo(x, h)
                        fill.lineTo(x, y)
                        line.moveTo(x, y)
                    } else {
                        fill.lineTo(x, y)
                        line.lineTo(x, y)
                    }
                }
                fill.lineTo(w, h)
                fill.close()

                drawPath(
                    fill,
                    brush = Brush.verticalGradient(
                        listOf(SecondaryCyan.copy(alpha = 0.25f), SecondaryCyan.copy(alpha = 0.0f))
                    )
                )
                drawPath(line, color = SecondaryCyan, style = Stroke(width = 1.8.dp.toPx()))

                // Peak dot marker
                if (renderPoints.isNotEmpty()) {
                    drawCircle(
                        color = SecondaryCyan,
                        radius = 4.dp.toPx(),
                        center = Offset(xFor(peakIndex), yFor(peakAlt))
                    )
                }
            }

            // Net elevation pill overlay at top-end
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                color = SurfaceCardHigh,
                shape = RoundedCornerShape(VeloceRadius.Chip)
            ) {
                Text(
                    text = "+$netText $netUnit NET",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryCyan,
                    modifier = Modifier.padding(horizontal = VeloceSpace.Xs, vertical = 2.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ElevStat(label = "NET", value = "$netText $netUnit")
            ElevStat(label = "GAIN", value = "$gainText $gainUnit")
            ElevStat(label = "LOSS", value = "$lossText $lossUnit")
        }
    }
}

@Composable
private fun ElevStat(label: String, value: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(text = "$label: ", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}
