package com.example.gpsspeedlogger.ui.veloce.sessions

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.map.SpeedMapController
import com.example.gpsspeedlogger.ui.map.SpeedMapView
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceDetailTopBar
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceIconButton
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceSectionHeader
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * Session detail route (session_overview_route mockup).
 * Top bar + meta bar + 320dp map + record card + 2x3 metrics grid + trace card + export CTA.
 */
@Composable
fun SessionDetailRoute(
    sessionId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenInspector: (String) -> Unit,
    onOpenAnalytics: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val session = remember(sessions, sessionId) { sessions.firstOrNull { it.id == sessionId } }
    val points by viewModel.getPointsForSession(sessionId).collectAsStateWithLifecycle(emptyList())
    val startTime by viewModel.getSessionStartTime(sessionId).collectAsStateWithLifecycle(null)
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val markers by viewModel.observeMarkers(sessionId).collectAsStateWithLifecycle(emptyList())
    var confirmDelete by remember { mutableStateOf(false) }

    val analytics = remember(session, points) {
        if (session != null) analyticsForSession(session, points)
        else if (points.isNotEmpty()) SessionAnalytics.calculate(points)
        else SessionAnalytics()
    }
    val speeds = remember(points) { points.map { speedOf(it) } }
    val maxSpeedKmh = remember(points) {
        (points.maxOfOrNull { speedOf(it) } ?: 0f) * 3.6f
    }
    val minLabel = remember(points, speedUnit) {
        speedUnit.formatSpeed(points.minOfOrNull { speedOf(it) } ?: 0f)
    }
    val maxLabel = remember(analytics, speedUnit) {
        speedUnit.formatSpeed(analytics.kpiMaxMps)
    }
    val meanAccuracy = remember(points) {
        if (points.isEmpty()) null
        else points.map { it.horizontalAccuracyMeters.toDouble() }.average().toFloat()
    }

    val controller = remember(context) { SpeedMapController(context) }
    LaunchedEffect(points, maxSpeedKmh) {
        if (points.size >= 2) {
            controller.setTrack(points, maxSpeedKmh)
            controller.fitBounds(points, 48)
        } else {
            controller.setTrack(emptyList(), 0f)
        }
    }

    Scaffold(
        containerColor = ObsidianBase,
        topBar = {
            VeloceDetailTopBar(
                title = "SESSION DETAIL",
                subtitle = "VELOCE TELEMETRY",
                onBack = onBack
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBase)
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
        ) {
            // (1) Session Meta & Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceCard)
                    .padding(horizontal = VeloceSpace.Gutter, vertical = VeloceSpace.Md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(PrimaryLime, CircleShape)
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (session != null) sessionTitle(session)
                        else "SESSION ${sessionId.take(8).uppercase(Locale.US)}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = OnSurfaceText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (startTime != null) formatSessionDateTime(startTime!!)
                        else session?.let { formatSessionDateTime(it.startedAtUtc) } ?: "UNKNOWN DATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    VeloceIconButton(
                        icon = Icons.Default.Share,
                        contentDescription = "Share session",
                        onClick = { viewModel.shareSession(context, sessionId) },
                        visualSize = 36.dp,
                        container = SurfaceCardHigh,
                        iconSize = 18.dp
                    )
                    VeloceIconButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = "Export CSV",
                        onClick = {
                            viewModel.exportSession(context, sessionId, ExportFormat.CSV) { path ->
                                Toast.makeText(
                                    context,
                                    if (path != null) "Saved: $path" else "Export failed (no points)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        visualSize = 36.dp,
                        container = SurfaceCardHigh,
                        iconSize = 18.dp
                    )
                    VeloceIconButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Delete session",
                        onClick = { confirmDelete = true },
                        visualSize = 36.dp,
                        container = SurfaceCardHigh,
                        tint = CriticalRed,
                        iconSize = 18.dp
                    )
                }
            }

            // (2) 320dp Route Map with floating chips
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) {
                SpeedMapView(controller = controller, modifier = Modifier.fillMaxSize())

                // Top-left: GNSS badge
                Surface(
                    color = ObsidianBase.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(VeloceRadius.Precision),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(VeloceSpace.Md)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(SecondaryCyan, CircleShape)
                        )
                        Text(
                            text = if (meanAccuracy != null) {
                                "${points.size} PTS • ±${String.format(Locale.US, "%.1f", meanAccuracy)} M"
                            } else {
                                "${session?.pointCount ?: points.size} PTS"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Top-right: Map floating controls
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(VeloceSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VeloceIconButton(
                        icon = Icons.Default.MyLocation,
                        contentDescription = "Recenter",
                        onClick = { controller.fitBounds(points, 48) },
                        visualSize = 36.dp,
                        container = ObsidianBase.copy(alpha = 0.9f),
                        iconSize = 18.dp
                    )
                    VeloceIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Zoom in",
                        onClick = { controller.zoomIn() },
                        visualSize = 36.dp,
                        container = ObsidianBase.copy(alpha = 0.9f),
                        iconSize = 18.dp
                    )
                    VeloceIconButton(
                        icon = Icons.Default.Remove,
                        contentDescription = "Zoom out",
                        onClick = { controller.zoomOut() },
                        visualSize = 36.dp,
                        container = ObsidianBase.copy(alpha = 0.9f),
                        iconSize = 18.dp
                    )
                    VeloceIconButton(
                        icon = Icons.Default.Fullscreen,
                        contentDescription = "Open inspector",
                        onClick = { onOpenInspector(sessionId) },
                        visualSize = 36.dp,
                        container = ObsidianBase.copy(alpha = 0.9f),
                        tint = PrimaryLime,
                        iconSize = 18.dp
                    )
                }

                // Bottom: Heatmap legend (Inline layout)
                HeatmapLegend(
                    minLabel = minLabel,
                    maxLabel = maxLabel,
                    unitLabel = speedUnit.speedUnitLabel,
                    layout = LegendLayout.Inline,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(VeloceSpace.Md)
                )
            }

            // (3) Detail contents column
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VeloceSpace.Gutter, vertical = VeloceSpace.Md),
                verticalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
            ) {
                // (3a) SESSION RECORD card
                VeloceSectionHeader(
                    title = "SESSION RECORD",
                    trailing = "${points.size} SAMPLES",
                    trailingColor = SecondaryCyan
                )
                VeloceCard(
                    contentPadding = VeloceSpace.Sm,
                    spacing = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VeloceSpace.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(VeloceRadius.Precision))
                                .background(SurfaceCardHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = PrimaryLime,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(VeloceSpace.Md))
                        Column(modifier = Modifier.weight(1f)) {
                            val liveCount = if (points.isNotEmpty()) points.size else session?.pointCount ?: 0
                            Text(
                                text = "LOG_${sessionId.take(8).uppercase(Locale.US)}.RAW",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnSurfaceText,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$liveCount SAMPLES" +
                                    (session?.let { " • ${it.segmentCount} SEG • ${it.unitAtCapture}" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = OnSurfaceMuted
                            )
                        }
                    }
                }

                // (3a.1) LANDMARK TAGS if any exist in this session
                if (markers.isNotEmpty()) {
                    VeloceSectionHeader(
                        title = "TAGGED LANDMARKS",
                        trailing = "${markers.size} TAGGED",
                        trailingColor = PrimaryLime
                    )
                    VeloceCard(
                        contentPadding = VeloceSpace.Sm,
                        spacing = VeloceSpace.Xs
                    ) {
                        markers.forEach { marker ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(VeloceRadius.Precision))
                                    .background(SurfaceCardHigh)
                                    .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(PrimaryLime, CircleShape)
                                    )
                                    Column {
                                        Text(
                                            text = marker.label ?: "LANDMARK",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = OnSurfaceText,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.5f, %.5f", marker.latitude, marker.longitude),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnSurfaceMuted
                                        )
                                    }
                                }
                                Text(
                                    text = formatClock(marker.timestampUtc),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryLime,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // (3b) PERFORMANCE METRICS 2x3 grid
                VeloceSectionHeader(title = "PERFORMANCE METRICS")
                DetailMetricsGrid(analytics = analytics, unit = speedUnit)

                // (3c) SPEED / DISTANCE TRACE card
                VeloceCard(
                    contentPadding = VeloceSpace.Lg,
                    spacing = VeloceSpace.Sm
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.QueryStats,
                            contentDescription = null,
                            tint = PrimaryLime,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                        Text(
                            text = "SPEED / DISTANCE TRACE",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnSurfaceText,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "CH1: VELOCITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .background(ObsidianBase, RoundedCornerShape(VeloceRadius.Precision))
                            .padding(VeloceSpace.Sm)
                    ) {
                        SpeedSparkline(
                            speedsMps = speeds,
                            modifier = Modifier.matchParentSize()
                        )
                    }

                    Surface(
                        color = SurfaceCardHigh,
                        shape = RoundedCornerShape(VeloceRadius.Precision),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .heightIn(min = 48.dp)
                            .clickable { onOpenAnalytics(sessionId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = null,
                                tint = PrimaryLime,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                            Text(
                                text = "VIEW FULL TELEMETRY",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnSurfaceText,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "SPEED ZONES · ELEVATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted
                            )
                            Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = OnSurfaceMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // (3d) Primary Export CTA button
                Button(
                    onClick = {
                        viewModel.exportSession(context, sessionId, ExportFormat.CSV) { path ->
                            Toast.makeText(
                                context,
                                if (path != null) "Saved: $path" else "Export failed (no points)",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryLime,
                        contentColor = OnPrimaryLime
                    ),
                    shape = RoundedCornerShape(VeloceRadius.Structural)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = OnPrimaryLime,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                    Text(
                        text = "EXPORT TELEMETRY DATA (.CSV)",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(VeloceSpace.Xs))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete session?", color = OnSurfaceText) },
            text = { Text("This session and its points will be removed.", color = OnSurfaceMuted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteSession(sessionId) { onBack() }
                }) { Text("DELETE", color = CriticalRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("CANCEL", color = OnSurfaceText) }
            },
            containerColor = SurfaceCard
        )
    }
}

@Composable
private fun DetailMetricsGrid(analytics: SessionAnalytics, unit: SpeedUnit) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            Box(modifier = Modifier.weight(1f)) {
                DetailMetricCell(
                    label = "MAX SPEED",
                    unitLabel = unit.speedUnitLabel,
                    value = unit.formatSpeed(analytics.kpiMaxMps),
                    sub = "PEAK ${unit.formatSpeed(analytics.maxGpsMps)}",
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accent = PrimaryLime
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                DetailMetricCell(
                    label = "AVG SPEED",
                    unitLabel = unit.speedUnitLabel,
                    value = unit.formatSpeed(analytics.avgMovingMps),
                    sub = "MOVING OVERALL",
                    icon = Icons.Default.DragHandle,
                    accent = OnSurfaceText
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            Box(modifier = Modifier.weight(1f)) {
                val d = unit.formatDistance(analytics.totalDistanceMeters)
                DetailMetricCell(
                    label = "DISTANCE",
                    unitLabel = d.second,
                    value = d.first,
                    sub = "TRACKED RUN",
                    icon = Icons.Default.Route,
                    accent = OnSurfaceText,
                    subColor = SecondaryCyan
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                DetailMetricCell(
                    label = "MOVING TIME",
                    unitLabel = "ACTIVE",
                    value = formatHms(analytics.movingDurationSeconds),
                    sub = "${analytics.movingDurationSeconds}s RUN",
                    icon = Icons.Default.Timer,
                    accent = OnSurfaceText
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            Box(modifier = Modifier.weight(1f)) {
                val gain = unit.formatAltitude(analytics.elevationGainMeters)
                val loss = unit.formatAltitude(analytics.elevationLossMeters)
                DetailMetricCell(
                    label = "ELEV GAIN",
                    unitLabel = gain.second,
                    value = "+${gain.first}",
                    sub = "-${loss.first} ${loss.second} LOSS",
                    icon = Icons.Default.South,
                    accent = OnSurfaceText
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                DetailMetricCell(
                    label = "TOTAL ELAPSED",
                    unitLabel = "TIME",
                    value = formatHms(analytics.totalDurationSeconds),
                    sub = "IDLE ${formatHms(analytics.idleDurationSeconds)}",
                    icon = Icons.Default.Pause,
                    accent = OnSurfaceText
                )
            }
        }
    }
}

@Composable
private fun DetailMetricCell(
    label: String,
    unitLabel: String,
    value: String,
    sub: String,
    icon: ImageVector,
    accent: Color,
    subColor: Color = OnSurfaceMuted
) {
    VeloceCard(
        contentPadding = 14.dp,
        spacing = VeloceSpace.Xs
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
            Text(text = unitLabel, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        }
        Text(text = value, style = MaterialTheme.typography.displaySmall, color = accent)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = subColor,
                modifier = Modifier.size(14.dp)
            )
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = subColor)
        }
    }
}
