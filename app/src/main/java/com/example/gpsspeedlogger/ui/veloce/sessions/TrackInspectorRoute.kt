package com.example.gpsspeedlogger.ui.veloce.sessions

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.SurfaceCardHighest
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.map.SpeedMapController
import com.example.gpsspeedlogger.ui.map.SpeedMapView
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceIconButton
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Fullscreen track inspector (fullscreen_track_inspector mockup).
 * Floating top bar with session chip and recenter button, Stacked HeatmapLegend,
 * tooltip pill with downward triangle, zoom stack, docked bottom scrubber sheet
 * with custom 16x24 lime thumb, waypoints, 4-col metric grid, and footer utilities.
 */
@Composable
fun TrackInspectorRoute(
    sessionId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val points by viewModel.getPointsForSession(sessionId).collectAsStateWithLifecycle(emptyList())
    val startTime by viewModel.getSessionStartTime(sessionId).collectAsStateWithLifecycle(null)
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val scrubbed = selectedIndex?.let { if (it in points.indices) points[it] else null }

    val maxSpeedKmh = remember(points) {
        (points.maxOfOrNull { speedOf(it) } ?: 0f) * 3.6f
    }
    val minLabel = remember(points, speedUnit) {
        speedUnit.formatSpeed(points.minOfOrNull { speedOf(it) } ?: 0f)
    }
    val maxLabel = remember(points, speedUnit) {
        speedUnit.formatSpeed(points.maxOfOrNull { speedOf(it) } ?: 0f)
    }
    val peakLabel = remember(points, speedUnit) {
        if (points.size >= 2) {
            speedUnit.convertSpeed(points.maxOfOrNull { speedOf(it) })?.let {
                String.format(Locale.US, "PK %.1f", it)
            }
        } else null
    }

    val scrubSpeed = scrubbed?.let { speedUnit.formatSpeed(speedOf(it)) }
    val scrubAlt = scrubbed?.let { speedUnit.formatAltitude(it.altitudeMeters) }
    val scrubBearing = scrubbed?.bearingDegrees?.let { String.format(Locale.US, "%.0f°", it) } ?: "--"
    val scrubAccuracy = scrubbed?.let { String.format(Locale.US, "±%.1f M", it.horizontalAccuracyMeters) }
    val scrubCoords = scrubbed?.let { String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude) }
    val scrubOffset = if (scrubbed != null && startTime != null) {
        formatElapsedOffset((scrubbed.timestampUtc - startTime!!) / 1000)
    } else null
    val scrubClock = scrubbed?.let { formatClock(it.timestampUtc) }

    val controller = remember(context) { SpeedMapController(context) }
    LaunchedEffect(points, maxSpeedKmh) {
        if (points.size >= 2) {
            controller.setTrack(points, maxSpeedKmh)
            controller.fitBounds(points, 48)
        } else {
            controller.setTrack(emptyList(), 0f)
        }
    }
    LaunchedEffect(selectedIndex, points) {
        val idx = selectedIndex
        if (idx != null && idx in points.indices) {
            val pt = points[idx]
            controller.setScrubber(pt.latitude, pt.longitude)
        } else {
            controller.clearScrubber()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "inspectorDotPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "inspectorPipAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        SpeedMapView(controller = controller, modifier = Modifier.fillMaxSize())

        // (1) Floating top bar: Back button + Session Chip (left) & Recenter (right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = VeloceSpace.Md, end = VeloceSpace.Md, top = VeloceSpace.Lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VeloceIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    visualSize = 40.dp,
                    container = SurfaceCardHigh.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(VeloceRadius.Structural),
                    iconSize = 20.dp
                )
                Surface(
                    color = SurfaceCardHigh.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(VeloceRadius.Structural),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = VeloceSpace.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(pulseAlpha)
                                .background(PrimaryLime, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                        Column {
                            Text(
                                text = "TRACK INSPECTOR",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnSurfaceText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "SESSION ${sessionId.take(8).uppercase(Locale.US)} • ${points.size} PTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted
                            )
                        }
                    }
                }
            }
            VeloceIconButton(
                icon = Icons.Default.FilterCenterFocus,
                contentDescription = "Fit bounds",
                onClick = { controller.fitBounds(points, 48) },
                visualSize = 40.dp,
                container = SurfaceCardHigh.copy(alpha = 0.9f),
                tint = OnSurfaceText,
                shape = RoundedCornerShape(VeloceRadius.Structural),
                iconSize = 20.dp
            )
        }

        // (2) Speed heatmap legend (Stacked layout, top right)
        if (points.size >= 2) {
            HeatmapLegend(
                minLabel = minLabel,
                maxLabel = maxLabel,
                unitLabel = speedUnit.speedUnitLabel,
                layout = LegendLayout.Stacked,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 80.dp, end = VeloceSpace.Md)
                    .widthIn(min = 138.dp)
            )
        }

        // (3) Scrub tooltip pill with downward pointer
        if (scrubbed != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 220.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = SurfaceCardHighest.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(VeloceRadius.Precision),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = scrubSpeed ?: "--",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = PrimaryLime
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = speedUnit.speedUnitLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceMuted,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                            if (scrubCoords != null) {
                                Text(
                                    text = scrubCoords,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceMuted
                                )
                            }
                        }
                        if (scrubOffset != null) {
                            Spacer(modifier = Modifier.width(VeloceSpace.Md))
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(HairlineBorder)
                            )
                            Spacer(modifier = Modifier.width(VeloceSpace.Md))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "DELTA T",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryCyan
                                )
                                Text(
                                    text = scrubOffset,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnSurfaceText
                                )
                            }
                        }
                    }
                }
                // Downward triangle pointer
                Canvas(modifier = Modifier.size(width = 12.dp, height = 6.dp)) {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width / 2f, size.height)
                        close()
                    }
                    drawPath(path, SurfaceCardHighest.copy(alpha = 0.95f))
                }
            }
        }

        // (4) Zoom stack buttons
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = VeloceSpace.Md, bottom = 240.dp),
            verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
        ) {
            VeloceIconButton(
                icon = Icons.Default.Add,
                contentDescription = "Zoom in",
                onClick = { controller.zoomIn() },
                visualSize = 36.dp,
                container = SurfaceCardHigh.copy(alpha = 0.9f),
                iconSize = 19.dp
            )
            VeloceIconButton(
                icon = Icons.Default.Remove,
                contentDescription = "Zoom out",
                onClick = { controller.zoomOut() },
                visualSize = 36.dp,
                container = SurfaceCardHigh.copy(alpha = 0.9f),
                iconSize = 19.dp
            )
        }

        // (5) Docked bottom scrubber sheet
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .border(
                    1.dp,
                    HairlineBorder,
                    RoundedCornerShape(topStart = VeloceRadius.Structural, topEnd = VeloceRadius.Structural)
                ),
            color = SurfaceCard.copy(alpha = 0.95f),
            shape = RoundedCornerShape(topStart = VeloceRadius.Structural, topEnd = VeloceRadius.Structural)
        ) {
            Column(
                modifier = Modifier.padding(
                    start = VeloceSpace.Lg,
                    end = VeloceSpace.Lg,
                    top = 14.dp,
                    bottom = 20.dp
                )
            ) {
                // Sheet header: SCRUB TRACK TO INSPECT + timestamp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            tint = PrimaryLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SCRUB TRACK TO INSPECT",
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryLime,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = OnSurfaceMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = scrubClock ?: (startTime?.let { formatClock(it) } ?: "--"),
                            style = MaterialTheme.typography.labelMedium,
                            color = OnSurfaceMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Custom Inspector Scrubber
                val maxIdx = points.size - 1
                if (maxIdx >= 1) {
                    InspectorScrubber(
                        value = selectedIndex ?: 0,
                        max = maxIdx,
                        onChange = { selectedIndex = it }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Waypoints row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StartFinishTag(text = "START", color = SecondaryCyan, dotFirst = true)
                    Text(
                        text = if (selectedIndex != null) "INDEX ${selectedIndex!! + 1} / ${points.size} PTS"
                        else "${points.size} POINTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted
                    )
                    StartFinishTag(text = "FINISH", color = CriticalRed, dotFirst = false)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Metric 4-column grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    InspectorTile(
                        label = "VELOCITY",
                        unit = speedUnit.speedUnitLabel,
                        unitColor = SecondaryCyan,
                        value = scrubSpeed ?: "--",
                        valueColor = PrimaryLime,
                        sub = peakLabel,
                        subColor = OnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    InspectorTile(
                        label = "ELEVATION",
                        unit = scrubAlt?.second ?: speedUnit.altUnitLabel,
                        unitColor = OnSurfaceMuted,
                        value = scrubAlt?.first ?: "--",
                        valueColor = OnSurfaceText,
                        sub = if (scrubbed != null) "SEG ${scrubbed.segmentIndex}" else null,
                        subColor = SecondaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    InspectorTile(
                        label = "HEADING",
                        unit = "DEG",
                        unitColor = OnSurfaceMuted,
                        value = scrubBearing,
                        valueColor = OnSurfaceText,
                        sub = "BEARING",
                        subColor = OnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    InspectorTile(
                        label = "FIX ACC",
                        unit = "M",
                        unitColor = PrimaryLime,
                        value = scrubAccuracy ?: "--",
                        valueColor = OnSurfaceText,
                        sub = "GNSS",
                        subColor = PrimaryLime,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Footer utilities bar: EXPORT CSV · SHARE and status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable {
                                    viewModel.exportSession(context, sessionId, ExportFormat.CSV) { path ->
                                        Toast.makeText(
                                            context,
                                            if (path != null) "Saved: $path" else "Export failed (no points)",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                                .padding(4.dp)
                        ) {
                            Icon(
                                Icons.Default.FileDownload,
                                contentDescription = "Export session",
                                tint = OnSurfaceMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "EXPORT CSV",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { viewModel.shareSession(context, sessionId) }
                                .padding(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Share session",
                                tint = OnSurfaceMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "SHARE",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (scrubAccuracy != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Sensors,
                                contentDescription = null,
                                tint = PrimaryLime,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "FIX $scrubAccuracy",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryLime,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Custom interactive timeline scrubber matching the Stitch mockup spec. */
@Composable
private fun InspectorScrubber(
    value: Int,
    max: Int,
    onChange: (Int) -> Unit
) {
    var widthPx by remember { mutableStateOf(1f) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .testTag("inspector_scrubber")
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat())
                setProgress { target ->
                    onChange(target.roundToInt().coerceIn(0, max))
                    true
                }
            }
            .pointerInput(max) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onChange((fraction * max).roundToInt().coerceIn(0, max))
                }
            }
            .pointerInput(max) {
                detectHorizontalDragGestures { change, _ ->
                    val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onChange((fraction * max).roundToInt().coerceIn(0, max))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // 6dp background rail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(VeloceRadius.Pill))
                .background(SurfaceCardHighest)
        )

        // Active fraction
        val fraction = if (max > 0) (value.toFloat() / max.toFloat()).coerceIn(0f, 1f) else 0f

        // Active fill
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(VeloceRadius.Pill))
                .background(PrimaryLime)
        )

        // 16x24dp rectangular rounded thumb with center notch
        Box(
            modifier = Modifier
                .padding(start = ((fraction * 280f)).coerceAtLeast(0f).dp) // visual clamp
                .size(width = 16.dp, height = 24.dp)
                .clip(RoundedCornerShape(VeloceRadius.Precision))
                .background(PrimaryLime),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 2.dp, height = 12.dp)
                    .background(OnPrimaryLime)
            )
        }
    }
}

@Composable
private fun InspectorTile(
    label: String,
    unit: String,
    unitColor: Color,
    value: String,
    valueColor: Color,
    sub: String?,
    subColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceCardHigh,
        shape = RoundedCornerShape(VeloceRadius.Precision),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(VeloceSpace.Sm)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = unitColor
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = DataMd,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (sub != null) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StartFinishTag(text: String, color: Color, dotFirst: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dotFirst) {
            Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
        if (!dotFirst) {
            Spacer(modifier = Modifier.width(4.dp))
            Box(modifier = Modifier.size(6.dp).background(color, CircleShape))
        }
    }
}
