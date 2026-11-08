package com.example.gpsspeedlogger.ui.veloce.sessions

import android.content.Context
import android.os.StatFs
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.gpsspeedlogger.data.AppDatabase
import com.example.gpsspeedlogger.export.ExportFormat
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
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceIconButton
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceSectionHeader
import java.io.File

/**
 * Sessions ledger route (session_history_exports mockup).
 * Filter chips, aggregate telemetry card, session ledger list, storage & batch export footer.
 */
@Composable
fun SessionsRoute(
    viewModel: MainViewModel,
    contentPadding: PaddingValues,
    onOpenDetail: (String) -> Unit,
    onOpenDashboard: () -> Unit
) {
    val context = LocalContext.current
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val tripStats by viewModel.tripStats.collectAsStateWithLifecycle()
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SessionFilter.ALL) }
    var selectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val visible = remember(sessions, query, filter) {
        sessions.filter { filter.matches(it) && matchesQuery(it, query) }
    }
    val knownIds = remember(sessions) { sessions.map { it.id }.toSet() }
    val effectiveSelected = remember(selectedIds, knownIds) { selectedIds.intersect(knownIds) }

    val totalPoints = remember(sessions) { sessions.sumOf { it.pointCount } }
    val dbBytes = remember(sessions) { databaseSizeBytes(context) }
    val storageFraction = remember(dbBytes) {
        val free = try { StatFs(context.filesDir.path).availableBytes } catch (_: Exception) { 1L }
        (dbBytes.toFloat() / (dbBytes + free).toFloat()).coerceIn(0.01f, 1f)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase),
        contentPadding = PaddingValues(
            start = VeloceSpace.Gutter,
            end = VeloceSpace.Gutter,
            top = contentPadding.calculateTopPadding() + VeloceSpace.Md,
            bottom = contentPadding.calculateBottomPadding() + VeloceSpace.Xl
        ),
        verticalArrangement = Arrangement.spacedBy(VeloceSpace.Md)
    ) {
        // (1) Search bar
        item(key = "search") {
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                placeholder = {
                    Text(
                        "Search session ID, label, vehicle…",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = OnSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = OnSurfaceMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(VeloceRadius.Structural),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCard,
                    unfocusedContainerColor = SurfaceCard,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = OnSurfaceText,
                    unfocusedTextColor = OnSurfaceText,
                    cursorColor = PrimaryLime
                )
            )
        }

        // (2) Horizontal filter chips
        item(key = "filter-chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SessionFilter.entries.forEach { entry ->
                    val active = filter == entry
                    val count = remember(sessions, entry) { sessions.count { entry.matches(it) } }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { filter = entry },
                        color = if (active) PrimaryLime else SurfaceCardHigh,
                        shape = RoundedCornerShape(VeloceRadius.Pill)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = VeloceSpace.Md, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                        ) {
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(OnPrimaryLime, CircleShape)
                                )
                            }
                            Text(
                                text = "${entry.title} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) OnPrimaryLime else OnSurfaceMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // (3) Aggregate telemetry log card
        item(key = "aggregate") {
            VeloceCard(
                contentPadding = VeloceSpace.Md,
                spacing = VeloceSpace.Sm
            ) {
                VeloceSectionHeader(
                    title = "AGGREGATE TELEMETRY LOG",
                    trailing = "${tripStats.sessionCount} SESSIONS",
                    trailingColor = SecondaryCyan,
                    icon = Icons.Default.Analytics,
                    iconTint = PrimaryLime
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                ) {
                    val dist = speedUnit.formatDistance(tripStats.totalDistanceMeters)
                    AggregateCell(
                        label = "TOTAL DISTANCE",
                        value = dist.first,
                        unit = dist.second,
                        valueColor = OnSurfaceText,
                        unitColor = OnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    AggregateCell(
                        label = "SESSION TIME",
                        value = formatHms(tripStats.totalDurationSeconds),
                        unit = "H:M:S",
                        valueColor = OnSurfaceText,
                        unitColor = OnSurfaceMuted,
                        modifier = Modifier.weight(1f)
                    )
                    AggregateCell(
                        label = "RECORD PEAK",
                        value = speedUnit.formatSpeed(tripStats.allTimeMaxMps),
                        unit = speedUnit.speedUnitLabel,
                        valueColor = PrimaryLime,
                        unitColor = PrimaryLime,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (tripStats.sessionsMissingSummary > 0) {
                    Text(
                        text = "${tripStats.sessionsMissingSummary} SESSION(S) WITHOUT SUMMARY EXCLUDED",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted
                    )
                }
            }
        }

        // (4) Session ledger header
        item(key = "ledger-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SESSION LEDGER",
                    style = MaterialTheme.typography.titleMedium,
                    color = OnSurfaceText,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                Surface(
                    color = SurfaceCardHighest,
                    shape = RoundedCornerShape(VeloceRadius.Chip)
                ) {
                    Text(
                        text = "${visible.size} SHOWN",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                VeloceIconButton(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = "All-time dashboard",
                    onClick = onOpenDashboard,
                    container = Color.Transparent,
                    tint = OnSurfaceMuted,
                    iconSize = 18.dp
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            selectMode = !selectMode
                            if (!selectMode) selectedIds = emptySet()
                        }
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Checklist,
                        contentDescription = null,
                        tint = if (selectMode) PrimaryLime else SecondaryCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                    Text(
                        text = if (selectMode) "DONE (${effectiveSelected.size})" else "MULTI-SELECT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectMode) PrimaryLime else SecondaryCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (sessions.isEmpty()) "NO SESSIONS YET — START LOGGING FROM THE HUD"
                    else "NO SESSIONS MATCH THIS FILTER",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceMuted,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        }

        items(visible, key = { it.id }) { session ->
            SessionLedgerCard(
                session = session,
                viewModel = viewModel,
                selectMode = selectMode,
                selected = effectiveSelected.contains(session.id),
                onToggleSelect = {
                    selectedIds = if (effectiveSelected.contains(session.id)) {
                        effectiveSelected - session.id
                    } else {
                        effectiveSelected + session.id
                    }
                },
                onOpenDetail = onOpenDetail
            )
        }

        // (5) Storage usage & batch export card
        item(key = "storage") {
            VeloceCard(
                contentPadding = VeloceSpace.Md,
                spacing = VeloceSpace.Sm
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = OnSurfaceMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(VeloceSpace.Xs))
                    Text(
                        text = "LOCAL STORAGE USAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${formatBytes(dbBytes)} / $totalPoints PTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceText
                    )
                }

                // 6dp progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(VeloceRadius.Pill))
                        .background(SurfaceCardHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = storageFraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(VeloceRadius.Pill))
                            .background(PrimaryLime)
                    )
                }

                Text(
                    text = if (effectiveSelected.isEmpty()) "BATCH SOURCE: ${visible.size} SHOWN SESSION(S)"
                    else "BATCH SOURCE: ${effectiveSelected.size} SELECTED SESSION(S)",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceMuted
                )

                // 4-column batch action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    BatchActionButton(
                        label = "CSV",
                        icon = Icons.Default.FileDownload,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            batchExport(
                                context, viewModel, batchIds(visible, effectiveSelected),
                                ExportFormat.CSV
                            )
                        }
                    )
                    BatchActionButton(
                        label = "GPX",
                        icon = Icons.Default.Route,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            batchExport(
                                context, viewModel, batchIds(visible, effectiveSelected),
                                ExportFormat.GPX
                            )
                        }
                    )
                    BatchActionButton(
                        label = "JSON",
                        icon = Icons.Default.DataObject,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            batchExport(
                                context, viewModel, batchIds(visible, effectiveSelected),
                                ExportFormat.GEOJSON
                            )
                        }
                    )
                    BatchActionButton(
                        label = "KML",
                        icon = Icons.Default.Layers,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            batchExport(
                                context, viewModel, batchIds(visible, effectiveSelected),
                                ExportFormat.KML
                            )
                        }
                    )
                }
            }
        }
    }
}

private fun batchIds(
    visible: List<com.example.gpsspeedlogger.data.Session>,
    selected: Set<String>
): Set<String> =
    if (selected.isEmpty()) visible.map { it.id }.toSet() else selected

private fun batchExport(
    context: Context,
    viewModel: MainViewModel,
    ids: Set<String>,
    format: ExportFormat
) {
    if (ids.isEmpty()) {
        Toast.makeText(context, "Nothing to export", Toast.LENGTH_SHORT).show()
        return
    }
    viewModel.exportBatch(context, ids, format) { path ->
        Toast.makeText(
            context,
            if (path != null) "Batch saved: $path" else "Batch export failed (no points)",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun databaseSizeBytes(context: Context): Long {
    return try {
        val base = context.getDatabasePath(AppDatabase.NAME)
        var total = if (base.exists()) base.length() else 0L
        listOf("-wal", "-shm").forEach { suffix ->
            val sidecar = File(base.path + suffix)
            if (sidecar.exists()) total += sidecar.length()
        }
        total
    } catch (_: Exception) {
        0L
    }
}

@Composable
private fun AggregateCell(
    label: String,
    value: String,
    unit: String,
    valueColor: Color,
    unitColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OnSurfaceMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = valueColor
            )
            Spacer(modifier = Modifier.width(VeloceSpace.Xs))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = unitColor,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun BatchActionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceCardHigh,
        shape = RoundedCornerShape(VeloceRadius.Precision),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = VeloceSpace.Sm, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SecondaryCyan,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceText,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
