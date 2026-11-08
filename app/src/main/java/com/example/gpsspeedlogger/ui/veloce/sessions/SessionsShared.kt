package com.example.gpsspeedlogger.ui.veloce.sessions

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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val analyticsJson = Json { ignoreUnknownKeys = true }

/** Effective speed of a fix: Doppler first, positional fallback, stopped when neither exists. */
internal fun speedOf(point: LocationPoint): Float =
    point.gpsSpeedMps ?: point.calculatedSpeedMps ?: 0f

/** Cached on-stop summary; null when never computed (e.g. killed mid-run). */
internal fun parseSummaryAnalytics(session: Session): SessionAnalytics? =
    session.summaryJson?.let { raw ->
        runCatching { analyticsJson.decodeFromString(SessionAnalytics.serializer(), raw) }.getOrNull()
    }

/**
 * Analytics for a session: cached summary preferred (cheap, survives point
 * pruning), otherwise computed live from stored points. Never fabricated.
 */
internal fun analyticsForSession(session: Session, points: List<LocationPoint>): SessionAnalytics =
    parseSummaryAnalytics(session)
        ?: if (points.isNotEmpty()) SessionAnalytics.calculate(points)
        else SessionAnalytics()

internal fun sessionTitle(session: Session): String {
    val label = session.label?.trim()
    return if (!label.isNullOrEmpty()) label.uppercase(Locale.US)
    else "SESSION ${session.id.take(8).uppercase(Locale.US)}"
}

internal fun formatHms(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

internal fun formatSessionDateTime(startedAtUtc: Long): String =
    SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(Date(startedAtUtc))

internal fun formatClock(timestampUtc: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampUtc))

internal fun formatElapsedOffset(offsetSeconds: Long): String {
    val sign = if (offsetSeconds >= 0) "+" else "-"
    val abs = kotlin.math.abs(offsetSeconds)
    val m = abs / 60
    val s = abs % 60
    return String.format(Locale.US, "%s%02d:%02d", sign, m, s)
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024f * 1024f * 1024f))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}

private fun startOfTodayUtc(): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/**
 * Ledger filters backed ONLY by real [Session] fields.
 */
internal enum class SessionFilter(val title: String) {
    ALL("ALL"),
    TODAY("TODAY"),
    THIS_WEEK("THIS WEEK"),
    LABELLED("LABELLED");

    fun matches(session: Session, nowUtc: Long = System.currentTimeMillis()): Boolean = when (this) {
        ALL -> true
        TODAY -> session.startedAtUtc >= startOfTodayUtc()
        THIS_WEEK -> session.startedAtUtc >= (nowUtc - 7L * 86_400_000L)
        LABELLED -> !session.label.isNullOrBlank()
    }
}

internal fun matchesQuery(session: Session, query: String): Boolean {
    if (query.isBlank()) return true
    val needle = query.trim().lowercase(Locale.US)
    return session.id.lowercase(Locale.US).contains(needle) ||
        (session.label?.lowercase(Locale.US)?.contains(needle) == true) ||
        (session.vehicle?.lowercase(Locale.US)?.contains(needle) == true) ||
        (session.notes?.lowercase(Locale.US)?.contains(needle) == true)
}

/**
 * Speed-trace sparkline with customizable vertical gradient fill.
 */
@Composable
internal fun SpeedSparkline(
    speedsMps: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = PrimaryLime,
    maxMps: Float = speedsMps.maxOrNull() ?: 0f
) {
    val samples = remember(speedsMps) {
        if (speedsMps.size <= 160) speedsMps
        else {
            val stride = speedsMps.size / 160
            speedsMps.filterIndexed { i, _ -> i % stride == 0 } + speedsMps.last()
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Horizontal gridlines.
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            drawLine(
                color = HairlineBorder,
                start = androidx.compose.ui.geometry.Offset(0f, h * frac),
                end = androidx.compose.ui.geometry.Offset(w, h * frac),
                strokeWidth = 1f
            )
        }
        if (samples.size < 2 || maxMps <= 0f) {
            drawLine(
                color = color.copy(alpha = 0.35f),
                start = androidx.compose.ui.geometry.Offset(0f, h - 2f),
                end = androidx.compose.ui.geometry.Offset(w, h - 2f),
                strokeWidth = 2.dp.toPx()
            )
            return@Canvas
        }
        val stepX = w / (samples.size - 1)
        val line = Path()
        val area = Path()
        samples.forEachIndexed { i, s ->
            val x = i * stepX
            val y = h - (s / maxMps).coerceIn(0f, 1f) * (h - 4.dp.toPx()) - 2.dp.toPx()
            if (i == 0) {
                line.moveTo(x, y)
                area.moveTo(x, h)
                area.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                area.lineTo(x, y)
            }
        }
        area.lineTo(w, h)
        area.close()
        drawPath(
            area,
            brush = Brush.verticalGradient(
                listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.0f))
            )
        )
        drawPath(line, color, style = Stroke(width = 1.8.dp.toPx()))
    }
}

enum class LegendLayout { Inline, Stacked }

/**
 * Velocity heatmap legend supporting Inline (Detail) and Stacked (Inspector).
 */
@Composable
internal fun HeatmapLegend(
    minLabel: String,
    maxLabel: String,
    unitLabel: String,
    modifier: Modifier = Modifier,
    layout: LegendLayout = LegendLayout.Inline
) {
    Surface(
        modifier = modifier,
        color = ObsidianBase.copy(alpha = 0.9f),
        shape = RoundedCornerShape(VeloceRadius.Precision)
    ) {
        if (layout == LegendLayout.Inline) {
            Row(
                modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
            ) {
                Text(
                    text = "SPEED HEATMAP",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = minLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryCyan
                )
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(6.dp)
                        .background(
                            Brush.horizontalGradient(listOf(SecondaryCyan, PrimaryLime, CriticalRed)),
                            RoundedCornerShape(VeloceRadius.Pill)
                        )
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = maxLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CriticalRed
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SPEED HEATMAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryLime
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(
                            Brush.horizontalGradient(listOf(SecondaryCyan, PrimaryLime, CriticalRed)),
                            RoundedCornerShape(VeloceRadius.Pill)
                        )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = minLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryCyan
                    )
                    val minF = minLabel.toFloatOrNull() ?: 0f
                    val maxF = maxLabel.toFloatOrNull() ?: 0f
                    val midStr = if (maxF > minF) String.format(Locale.US, "%.0f", (minF + maxF) / 2f) else ""
                    if (midStr.isNotEmpty()) {
                        Text(
                            text = midStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryLime.copy(alpha = 0.7f)
                        )
                    }
                    Text(
                        text = maxLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CriticalRed
                    )
                }
            }
        }
    }
}
