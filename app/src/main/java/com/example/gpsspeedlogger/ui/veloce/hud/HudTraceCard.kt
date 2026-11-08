package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Icon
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
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import kotlin.math.max

/**
 * (5) Live 60s telemetry trace: solid lime GPS trace + gradient fill from the
 * real [LiveCockpitNumbers.sparkline] window, dashed vertical gridlines,
 * and -60S/-40S/-20S/CURRENT axis.
 */
@Composable
internal fun HudTraceCard(
    sparkline: List<Float>,
    unit: SpeedUnit,
    modifier: Modifier = Modifier,
) {
    // Convert to display unit once; empty window renders a flat baseline.
    val series = remember(sparkline, unit) {
        sparkline.map { (unit.convertSpeed(it) ?: 0f) }
    }
    val peak = series.maxOrNull() ?: 0f

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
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
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = PrimaryLime,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "LIVE TELEMETRY TRACE (60S)",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "■ GPS", style = MaterialTheme.typography.labelSmall, color = PrimaryLime)
                if (series.isNotEmpty()) {
                    Text(
                        text = "  PEAK ${unit.formatSpeed(sparkline.maxOrNull())} ${unit.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
        ) {
            val w = size.width
            val h = size.height
            val gridColor = Color.White.copy(alpha = 0.05f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)

            // Horizontal gridlines (solid 1px translucent)
            for (frac in listOf(0.25f, 0.5f, 0.75f)) {
                drawLine(gridColor, Offset(0f, h * frac), Offset(w, h * frac), strokeWidth = 1.dp.toPx())
            }
            // Vertical ticks (dashed)
            for (i in 1..5) {
                val x = w * i / 6f
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            if (series.size < 2) {
                drawLine(gridColor, Offset(0f, h - 2f), Offset(w, h - 2f), strokeWidth = 1.dp.toPx())
                return@Canvas
            }

            val ceiling = max(peak, 1f) * 1.1f
            fun xAt(i: Int) = w * i / (series.size - 1)
            fun yAt(v: Float) = h - (v / ceiling).coerceIn(0f, 1f) * (h - 8.dp.toPx()) - 2.dp.toPx()

            val trace = Path().apply {
                moveTo(xAt(0), yAt(series[0]))
                for (i in 1 until series.size) lineTo(xAt(i), yAt(series[i]))
            }
            val fill = Path().apply {
                addPath(trace)
                lineTo(xAt(series.size - 1), h)
                lineTo(xAt(0), h)
                close()
            }
            drawPath(
                fill,
                brush = Brush.verticalGradient(
                    0f to PrimaryLime.copy(alpha = 0.18f),
                    1f to PrimaryLime.copy(alpha = 0.0f),
                ),
            )
            drawPath(trace, color = PrimaryLime, style = Stroke(width = 2.dp.toPx()))
            drawCircle(PrimaryLime, radius = 3.dp.toPx(), center = Offset(xAt(series.size - 1), yAt(series.last())))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("-60S", "-40S", "-20S").forEach {
                Text(text = it, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
            }
            Text(
                text = "CURRENT",
                style = MaterialTheme.typography.labelSmall,
                color = PrimaryLime,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
