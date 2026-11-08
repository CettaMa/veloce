package com.example.gpsspeedlogger.ui.compare

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.map.SpeedMapController
import com.example.gpsspeedlogger.ui.map.SpeedMapView
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * Overlays two sessions' speed traces (normalized to % of duration, since
 * durations differ) on one chart, shows a per-KPI delta table, and renders
 * each route on its own small map (Phase 6 §9.4).
 */
@Composable
fun SessionCompareScreen(
    sessionIdA: String,
    sessionIdB: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val pointsA by viewModel.getPointsForSession(sessionIdA).collectAsStateWithLifecycle(emptyList())
    val pointsB by viewModel.getPointsForSession(sessionIdB).collectAsStateWithLifecycle(emptyList())
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()

    val labelA = sessions.firstOrNull { it.id == sessionIdA }?.label?.takeIf { it.isNotBlank() } ?: "SESSION ${sessionIdA.take(8).uppercase()}"
    val labelB = sessions.firstOrNull { it.id == sessionIdB }?.label?.takeIf { it.isNotBlank() } ?: "SESSION ${sessionIdB.take(8).uppercase()}"

    val analyticsA = remember(pointsA) { SessionAnalytics.calculate(pointsA) }
    val analyticsB = remember(pointsB) { SessionAnalytics.calculate(pointsB) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBase)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                color = SurfaceCard.copy(alpha = 0.96f),
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.width(48.dp).height(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = OnSurfaceText)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = PrimaryLime, modifier = Modifier.width(22.dp).height(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SESSION COMPARE", style = MaterialTheme.typography.titleMedium, color = OnSurfaceText, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompareLegendChip(label = "A", title = labelA, color = PrimaryLime, modifier = Modifier.weight(1f))
                    CompareLegendChip(label = "B", title = labelB, color = SecondaryCyan, modifier = Modifier.weight(1f))
                }

                if (pointsA.size < 2 || pointsB.size < 2) {
                    Text(
                        text = "One or both sessions don't have enough points to compare yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceMuted
                    )
                } else {
                    DualSpeedChart(pointsA = pointsA, pointsB = pointsB, unit = speedUnit)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompareRouteMap(points = pointsA, tint = PrimaryLime, modifier = Modifier.weight(1f).height(180.dp))
                        CompareRouteMap(points = pointsB, tint = SecondaryCyan, modifier = Modifier.weight(1f).height(180.dp))
                    }

                    KpiDeltaTable(analyticsA = analyticsA, analyticsB = analyticsB, unit = speedUnit)
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CompareLegendChip(label: String, title: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
        color = SurfaceCard,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(10.dp).height(10.dp).background(color, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceText,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompareRouteMap(points: List<LocationPoint>, tint: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val controller = remember(context) { SpeedMapController(context) }
    val maxSpeed = remember(points) { points.maxOfOrNull { (it.gpsSpeedMps ?: it.calculatedSpeedMps ?: 0f) * 3.6f } ?: 0f }

    LaunchedEffect(points) {
        controller.setTrack(points, maxSpeed)
        controller.fitBounds(points, 24)
    }

    Surface(
        modifier = modifier.border(1.dp, HairlineBorder, RoundedCornerShape(12.dp)),
        color = ObsidianBase,
        shape = RoundedCornerShape(12.dp)
    ) {
        SpeedMapView(controller = controller, modifier = Modifier.fillMaxSize())
    }
}

/** Speed vs % of session duration, both sessions overlaid on a shared axis. */
@Composable
private fun DualSpeedChart(pointsA: List<LocationPoint>, pointsB: List<LocationPoint>, unit: SpeedUnit) {
    val maxSpeed = remember(pointsA, pointsB) {
        val a = pointsA.maxOfOrNull { unit.convertSpeed(it.gpsSpeedMps ?: it.calculatedSpeedMps) ?: 0f } ?: 0f
        val b = pointsB.maxOfOrNull { unit.convertSpeed(it.gpsSpeedMps ?: it.calculatedSpeedMps) ?: 0f } ?: 0f
        maxOf(a, b, 1f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, HairlineBorder, RoundedCornerShape(14.dp)),
        color = SurfaceCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "SPEED VS % OF DURATION",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                val w = size.width
                val h = size.height

                fun pathFor(points: List<LocationPoint>): Path {
                    val path = Path()
                    val start = points.first().timestampUtc
                    val end = points.last().timestampUtc
                    val totalMs = (end - start).coerceAtLeast(1L)
                    points.forEachIndexed { i, p ->
                        val progress = ((p.timestampUtc - start).toFloat() / totalMs).coerceIn(0f, 1f)
                        val speed = unit.convertSpeed(p.gpsSpeedMps ?: p.calculatedSpeedMps) ?: 0f
                        val x = progress * w
                        val y = h - (speed / maxSpeed) * h
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    return path
                }

                drawPath(pathFor(pointsA), color = PrimaryLime, style = Stroke(width = 3.dp.toPx()))
                drawPath(pathFor(pointsB), color = SecondaryCyan, style = Stroke(width = 3.dp.toPx()))

                // Baseline
                drawLine(
                    color = HairlineBorder,
                    start = Offset(0f, h),
                    end = Offset(w, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("START", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                Text(
                    text = String.format(Locale.US, "PEAK %.0f %s", maxSpeed, unit.speedUnitLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text("FINISH", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
            }
        }
    }
}

@Composable
private fun KpiDeltaTable(analyticsA: SessionAnalytics, analyticsB: SessionAnalytics, unit: SpeedUnit) {
    Surface(
        modifier = Modifier.fillMaxWidth().border(1.dp, HairlineBorder, RoundedCornerShape(14.dp)),
        color = SurfaceCard,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("DELTA (B − A)", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)

            val (distA, distUnit) = unit.formatDistance(analyticsA.totalDistanceMeters)
            val (distB, _) = unit.formatDistance(analyticsB.totalDistanceMeters)
            DeltaRow(
                label = "DISTANCE",
                valueA = "$distA $distUnit",
                valueB = "$distB $distUnit",
                delta = analyticsB.totalDistanceMeters - analyticsA.totalDistanceMeters,
                formatDelta = { d -> unit.formatDistance(kotlin.math.abs(d)).let { (v, u) -> "${if (d >= 0) "+" else "-"}$v $u" } }
            )
            DeltaRow(
                label = "MAX SPEED",
                valueA = "${unit.formatSpeed(analyticsA.kpiMaxMps)} ${unit.speedUnitLabel}",
                valueB = "${unit.formatSpeed(analyticsB.kpiMaxMps)} ${unit.speedUnitLabel}",
                delta = (analyticsB.kpiMaxMps - analyticsA.kpiMaxMps).toDouble(),
                formatDelta = { d ->
                    val kmh = unit.convertSpeed(kotlin.math.abs(d).toFloat()) ?: 0f
                    "${if (d >= 0) "+" else "-"}${String.format(Locale.US, "%.1f", kmh)} ${unit.speedUnitLabel}"
                }
            )
            DeltaRow(
                label = "AVG SPEED",
                valueA = "${unit.formatSpeed(analyticsA.avgOverallMps)} ${unit.speedUnitLabel}",
                valueB = "${unit.formatSpeed(analyticsB.avgOverallMps)} ${unit.speedUnitLabel}",
                delta = (analyticsB.avgOverallMps - analyticsA.avgOverallMps).toDouble(),
                formatDelta = { d ->
                    val kmh = unit.convertSpeed(kotlin.math.abs(d).toFloat()) ?: 0f
                    "${if (d >= 0) "+" else "-"}${String.format(Locale.US, "%.1f", kmh)} ${unit.speedUnitLabel}"
                }
            )
            DeltaRow(
                label = "DURATION",
                valueA = formatHms(analyticsA.totalDurationSeconds),
                valueB = formatHms(analyticsB.totalDurationSeconds),
                delta = (analyticsB.totalDurationSeconds - analyticsA.totalDurationSeconds).toDouble(),
                formatDelta = { d ->
                    val secs = kotlin.math.abs(d).toLong()
                    "${if (d >= 0) "+" else "-"}${formatHms(secs)}"
                }
            )
        }
    }
}

@Composable
private fun DeltaRow(label: String, valueA: String, valueB: String, delta: Double, formatDelta: (Double) -> String) {
    val deltaColor = when {
        delta > 0 -> SecondaryCyan
        delta < 0 -> CriticalRed
        else -> OnSurfaceMuted
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(valueA, style = MaterialTheme.typography.bodySmall, color = PrimaryLime, fontWeight = FontWeight.Bold)
            Text(formatDelta(delta), style = MaterialTheme.typography.labelSmall, color = deltaColor, fontWeight = FontWeight.Bold)
            Text(valueB, style = MaterialTheme.typography.bodySmall, color = SecondaryCyan, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatHms(totalSeconds: Long): String =
    String.format(Locale.US, "%02d:%02d:%02d", totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)
