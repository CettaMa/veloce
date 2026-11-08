package com.example.gpsspeedlogger.ui.veloce.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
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
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Analytics root tab: session dropdown selector, scrub slider,
 * VelocityDeck, ElevationGradeCard, ZoneDynamicsCard, BenchmarksCard,
 * and Raw CSV export card.
 */
@Composable
fun AnalyticsRoute(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
    onOpenDetail: (String) -> Unit
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle(emptyList())
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val sortedSessions = remember(sessions) { sessions.sortedByDescending { it.startedAtUtc } }

    var selectedSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeSessionId = selectedSessionId?.takeIf { id -> sortedSessions.any { it.id == id } }
        ?: sortedSessions.firstOrNull()?.id
    val activeSession = sortedSessions.firstOrNull { it.id == activeSessionId }

    val pointsFlow = remember(activeSessionId) {
        if (activeSessionId == null) flowOf(emptyList<LocationPoint>())
        else viewModel.getPointsForSession(activeSessionId)
    }
    val points: List<LocationPoint> by pointsFlow.collectAsStateWithLifecycle(emptyList())

    val analytics = remember(points) { SessionAnalytics.calculate(points) }

    var cursor by rememberSaveable(activeSessionId) { mutableStateOf(0) }
    val safeCursor = cursor.coerceIn(0, (points.size - 1).coerceAtLeast(0))

    var selectorExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val dateFmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = VeloceSpace.Gutter, vertical = VeloceSpace.Md),
        verticalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
    ) {
        // (1) Session selector card with subtitle line
        VeloceCard(
            contentPadding = VeloceSpace.Md,
            spacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.clickable { selectorExpanded = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = activeSession?.label?.takeIf { it.isNotBlank() }
                                    ?: activeSession?.let {
                                        "SESSION ${it.id.take(8).uppercase(Locale.US)}"
                                    } ?: "NO SESSIONS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            val dateStr = if (activeSession != null)
                                dateFmt.format(Date(activeSession.startedAtUtc)).uppercase(Locale.US)
                            else "--"
                            Text(
                                text = "$dateStr · ${points.size} PTS" +
                                    (if (analytics.excludedPointCount > 0)
                                        " · ${analytics.excludedPointCount} EXCL" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Select session",
                            tint = OnSurfaceMuted
                        )
                    }
                    DropdownMenu(
                        expanded = selectorExpanded,
                        onDismissRequest = { selectorExpanded = false }
                    ) {
                        sortedSessions.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = (s.label?.takeIf { it.isNotBlank() }
                                            ?: "SESSION ${s.id.take(8).uppercase(Locale.US)}") +
                                            " · " + dateFmt.format(Date(s.startedAtUtc)),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                onClick = {
                                    selectedSessionId = s.id
                                    cursor = 0
                                    selectorExpanded = false
                                }
                            )
                        }
                    }
                }
                if (activeSessionId != null) {
                    TextButton(onClick = { onOpenDetail(activeSessionId) }) {
                        Text(
                            text = "DETAIL",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryCyan
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = SecondaryCyan,
                            modifier = Modifier.padding(start = 4.dp).size(16.dp)
                        )
                    }
                }
            }
        }

        if (points.isEmpty()) {
            VeloceCard(contentPadding = VeloceSpace.Md) {
                Text(
                    text = if (activeSession == null) "NO RECORDED SESSIONS YET"
                    else "NO FIXES IN THIS SESSION",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceMuted
                )
            }
            return@Column
        }

        // (2) SESSION CURSOR scrubber
        val cursorRatio = if (points.size > 1) safeCursor.toFloat() / (points.size - 1) else 0f
        VeloceCard(
            contentPadding = VeloceSpace.Md,
            spacing = VeloceSpace.Sm
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SESSION CURSOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    color = SurfaceCardHighest,
                    shape = RoundedCornerShape(VeloceRadius.Chip)
                ) {
                    Text(
                        text = "${safeCursor + 1} / ${points.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceText,
                        modifier = Modifier.padding(horizontal = VeloceSpace.Xs, vertical = 2.dp)
                    )
                }
            }
            Slider(
                value = safeCursor.toFloat(),
                onValueChange = { cursor = it.toInt().coerceIn(0, points.size - 1) },
                valueRange = 0f..(points.size - 1).coerceAtLeast(1).toFloat(),
                steps = 0,
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryLime,
                    activeTrackColor = PrimaryLime,
                    inactiveTrackColor = SurfaceCardHigh
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = fmtClock(points.first().timestampUtc),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
                Text(
                    text = "${fmtClock(points[safeCursor].timestampUtc)} (${(cursorRatio * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryLime,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = fmtClock(points.last().timestampUtc),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )
            }
        }

        // (3) Velocity deck
        VelocityDeck(
            points = points,
            cursorIndex = safeCursor,
            analytics = analytics,
            unit = speedUnit
        )

        // (4) Elevation & Grade card
        ElevationGradeCard(
            points = points,
            analytics = analytics,
            unit = speedUnit
        )

        // (5) Zone Dynamics card
        ZoneDynamicsCard(analytics = analytics, unit = speedUnit)

        // (6) Benchmarks card
        BenchmarksCard(
            points = points,
            unit = speedUnit
        )

        // (7) RAW CSV export card
        VeloceCard(
            contentPadding = VeloceSpace.Md,
            spacing = 0.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(VeloceRadius.Precision))
                            .background(SurfaceCardHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableChart,
                            contentDescription = null,
                            tint = SecondaryCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "ORIGINAL TELEMETRY LOG",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = exportMessage ?: "RAW CSV · ${points.size} PTS SESSION DUMP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (exportMessage != null) PrimaryLime else OnSurfaceMuted,
                            maxLines = 2
                        )
                    }
                }
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Surface(
                    color = SurfaceCardHigh,
                    shape = RoundedCornerShape(VeloceRadius.Precision),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clickable {
                            val id = activeSessionId ?: return@clickable
                            exportMessage = "EXPORTING…"
                            viewModel.exportSession(context, id, ExportFormat.CSV) { path ->
                                exportMessage = if (path != null) "SAVED · ${path.substringAfterLast("/")}"
                                else "EXPORT FAILED"
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Xs),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "EXPORT CSV",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun fmtClock(epochMs: Long): String {
    val totalSec = (epochMs / 1000) % 86400
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
