package com.example.gpsspeedlogger.ui.veloce.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import com.example.gpsspeedlogger.utils.TrackDecimator
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/**
 * Velocity telemetry deck: 44sp hero speed readout + MIN/AVG/PEAK from
 * SessionAnalytics + 192dp Canvas speed trace with gradient fill and threshold axis labels.
 */
@Composable
internal fun VelocityDeck(
    points: List<LocationPoint>,
    cursorIndex: Int,
    analytics: SessionAnalytics,
    unit: SpeedUnit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val cursor = points[cursorIndex.coerceIn(points.indices)]

    val hasCalcSeries = remember(points) { points.any { it.calculatedSpeedMps != null } }

    val heroMps = cursor.gpsSpeedMps ?: cursor.calculatedSpeedMps
    val heroText = unit.formatSpeed(heroMps)

    val gpsSeries = remember(points, unit) {
        points.map { unit.convertSpeed(it.gpsSpeedMps) ?: 0f }
    }
    val minText = String.format(Locale.US, "%.1f", gpsSeries.minOrNull() ?: 0f)
    val avgText = unit.formatSpeed(analytics.avgOverallMps)
    val peakText = unit.formatSpeed(analytics.kpiMaxMps)

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        // Top header row: title + speed + legend swatches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "VELOCITY TELEMETRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = heroText,
                        style = MaterialTheme.typography.displayMedium,
                        color = OnSurfaceText,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = unit.speedUnitLabel,
                        style = DataMd,
                        color = OnSurfaceMuted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                LegendSwatch(color = PrimaryLime, label = "GPS RAW", labelColor = PrimaryLime)
                if (hasCalcSeries) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LegendSwatch(
                        color = SecondaryCyan,
                        label = "CALC HAVERSINE",
                        labelColor = SecondaryCyan,
                        dashed = true
                    )
                }
            }
        }

        val renderPoints = remember(points) { TrackDecimator.decimate(points, 800) }
        var maxSpeed = points.maxOfOrNull {
            max(
                unit.convertSpeed(it.gpsSpeedMps) ?: 0f,
                unit.convertSpeed(it.calculatedSpeedMps) ?: 0f
            )
        } ?: 10f
        if (maxSpeed < 10f) maxSpeed = 10f
        val yCeil = (ceil(maxSpeed / 10.0) * 10).toFloat()

        // 192dp Canvas with threshold labels overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // 4 Horizontal gridlines at 1px Color.White.copy(0.05f)
                val gridColor = Color.White.copy(alpha = 0.05f)
                val steps = 3
                for (i in 0..steps) {
                    val y = h - (i.toFloat() / steps) * (h - 8.dp.toPx()) - 4.dp.toPx()
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                fun xFor(i: Int): Float =
                    if (renderPoints.size <= 1) 0f
                    else (i.toFloat() / (renderPoints.size - 1)) * w

                fun yFor(converted: Float): Float =
                    h - 4.dp.toPx() - (converted / yCeil) * (h - 8.dp.toPx())

                // Fill path + solid lime line for GPS trace
                val gpsPath = Path()
                var gpsStarted = false
                var firstX = 0f
                var lastX = 0f
                renderPoints.forEachIndexed { i, p ->
                    val v = unit.convertSpeed(p.gpsSpeedMps) ?: return@forEachIndexed
                    val x = xFor(i)
                    val y = yFor(v)
                    if (!gpsStarted) {
                        gpsPath.moveTo(x, y)
                        firstX = x
                        gpsStarted = true
                    } else {
                        gpsPath.lineTo(x, y)
                    }
                    lastX = x
                }

                if (gpsStarted) {
                    val fillPath = Path().apply {
                        addPath(gpsPath)
                        lineTo(lastX, h)
                        lineTo(firstX, h)
                        close()
                    }
                    drawPath(
                        fillPath,
                        brush = Brush.verticalGradient(
                            listOf(PrimaryLime.copy(alpha = 0.22f), PrimaryLime.copy(alpha = 0.0f))
                        )
                    )
                    drawPath(gpsPath, color = PrimaryLime, style = Stroke(width = 2.dp.toPx()))
                }

                // Calc Haversine dashed cyan trace
                if (hasCalcSeries) {
                    val calcPath = Path()
                    var calcStarted = false
                    renderPoints.forEachIndexed { i, p ->
                        val v = unit.convertSpeed(p.calculatedSpeedMps) ?: return@forEachIndexed
                        val x = xFor(i)
                        val y = yFor(v)
                        if (!calcStarted) {
                            calcPath.moveTo(x, y)
                            calcStarted = true
                        } else {
                            calcPath.lineTo(x, y)
                        }
                    }
                    drawPath(
                        calcPath,
                        color = SecondaryCyan,
                        style = Stroke(
                            width = 1.8.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                    )
                }

                // Cursor vertical line + marker circle
                val frac = if (points.size <= 1) 0f
                else cursorIndex.coerceIn(points.indices).toFloat() / (points.size - 1)
                val cx = frac * w
                drawLine(
                    color = OnSurfaceText.copy(alpha = 0.75f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, h),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
                )
                val cursorSpeed = unit.convertSpeed(heroMps) ?: 0f
                drawCircle(color = PrimaryLime, radius = 4.dp.toPx(), center = Offset(cx, yFor(cursorSpeed)))
            }

            // Left threshold labels overlay
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${yCeil.toInt()} ${unit.speedUnitLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "${(yCeil * 0.66f).toInt()} ${unit.speedUnitLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "${(yCeil * 0.33f).toInt()} ${unit.speedUnitLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "0 ${unit.speedUnitLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
            }
        }

        // Summary footer stats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatMini(label = "MIN", value = "$minText ${unit.speedUnitLabel}")
            StatMini(label = "AVG", value = "$avgText ${unit.speedUnitLabel}")
            StatMini(label = "PEAK", value = "$peakText ${unit.speedUnitLabel}", highlight = true)
        }
    }
}

@Composable
private fun LegendSwatch(
    color: Color,
    label: String,
    labelColor: Color,
    dashed: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(width = 10.dp, height = 2.dp)
                .background(color, RoundedCornerShape(1.dp))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label + if (dashed) " - -" else "",
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
    }
}

@Composable
private fun StatMini(label: String, value: String, highlight: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelSmall,
            color = OnSurfaceMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) PrimaryLime else OnSurfaceText,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
