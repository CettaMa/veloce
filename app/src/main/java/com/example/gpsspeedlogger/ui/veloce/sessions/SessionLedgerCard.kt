package com.example.gpsspeedlogger.ui.veloce.sessions

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.data.Session
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.DataMd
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
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceIconButton

/**
 * One ledger row: title/date/point-count + vehicle tag + 40dp Canvas sparkline +
 * horizontal DIST / V-MAX + CSV / GPX / share / delete actions.
 */
@Composable
internal fun SessionLedgerCard(
    session: Session,
    viewModel: MainViewModel,
    selectMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val points by viewModel.getPointsForSession(session.id).collectAsStateWithLifecycle(emptyList())
    var confirmDelete by remember { mutableStateOf(false) }

    val analytics = remember(session.summaryJson, points) {
        analyticsForSession(session, points)
    }
    val speeds = remember(points) { points.map { speedOf(it) } }
    val maxMps = remember(points, analytics) {
        points.maxOfOrNull { speedOf(it) }?.takeIf { it > 0f }
            ?: analytics.kpiMaxMps
    }
    val dist = remember(analytics, speedUnit) { analytics.formattedDistance(speedUnit) }

    VeloceCard(
        modifier = modifier.clickable {
            if (selectMode) onToggleSelect() else onOpenDetail(session.id)
        },
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        // Top row: Title + tag + export / delete actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectMode) {
                Icon(
                    imageVector = if (selected) Icons.Default.CheckCircle
                    else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) PrimaryLime else OnSurfaceMuted,
                    modifier = Modifier
                        .padding(end = VeloceSpace.Sm)
                        .clickable(onClick = onToggleSelect)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    Text(
                        text = sessionTitle(session),
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (!session.vehicle.isNullOrBlank()) {
                        Surface(
                            color = SurfaceCardHigh,
                            shape = RoundedCornerShape(VeloceRadius.Chip)
                        ) {
                            Text(
                                text = session.vehicle.trim().uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val liveCount = if (points.isNotEmpty()) points.size else session.pointCount
                Text(
                    text = "${formatSessionDateTime(session.startedAtUtc)} • $liveCount pts recorded",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceMuted
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            viewModel.exportSession(context, session.id, ExportFormat.CSV) { path ->
                                Toast.makeText(
                                    context,
                                    if (path != null) "Saved: $path" else "Export failed (no points)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                    color = SurfaceCardHighest.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(VeloceRadius.Precision)
                ) {
                    Text(
                        text = "CSV",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            viewModel.exportSession(context, session.id, ExportFormat.GPX) { path ->
                                Toast.makeText(
                                    context,
                                    if (path != null) "Saved: $path" else "Export failed (no points)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                    color = SurfaceCardHighest.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(VeloceRadius.Precision)
                ) {
                    Text(
                        text = "GPX",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                VeloceIconButton(
                    icon = Icons.Default.Share,
                    contentDescription = "Share session",
                    onClick = { viewModel.shareSession(context, session.id) },
                    container = androidx.compose.ui.graphics.Color.Transparent,
                    tint = OnSurfaceText.copy(alpha = 0.6f),
                    iconSize = 18.dp
                )
                VeloceIconButton(
                    icon = Icons.Default.Delete,
                    contentDescription = "Delete session",
                    onClick = { confirmDelete = true },
                    container = androidx.compose.ui.graphics.Color.Transparent,
                    tint = OnSurfaceText.copy(alpha = 0.6f),
                    iconSize = 18.dp
                )
            }
        }

        // Bottom row: 40dp sparkline (7 cols) + DIST & V-MAX side-by-side (5 cols)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
        ) {
            Box(
                modifier = Modifier
                    .weight(7f)
                    .height(40.dp)
                    .background(ObsidianBase, RoundedCornerShape(VeloceRadius.Chip))
                    .padding(VeloceSpace.Xs)
            ) {
                SpeedSparkline(
                    speedsMps = speeds,
                    maxMps = maxMps,
                    modifier = Modifier.matchParentSize()
                )
                Text(
                    text = "SPEED TRACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 2.dp, top = 2.dp)
                )
            }

            Row(
                modifier = Modifier.weight(5f),
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Md, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "DIST", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = dist.first,
                            style = DataMd,
                            color = OnSurfaceText,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = dist.second,
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceMuted
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "V-MAX", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = speedUnit.formatSpeed(analytics.kpiMaxMps),
                            style = DataMd,
                            color = SecondaryCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = speedUnit.speedUnitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceMuted
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete session?", color = OnSurfaceText) },
            text = {
                Text(
                    "${sessionTitle(session)} and its points will be removed from this device.",
                    color = OnSurfaceMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteSession(session.id)
                }) { Text("DELETE", color = CriticalRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("CANCEL", color = OnSurfaceText)
                }
            },
            containerColor = SurfaceCard
        )
    }
}
