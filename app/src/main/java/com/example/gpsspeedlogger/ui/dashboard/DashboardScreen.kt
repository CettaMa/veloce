package com.example.gpsspeedlogger.ui.dashboard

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.MainViewModel
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import java.util.Locale

/**
 * All-time trip dashboard (Phase 6 §9.5). Aggregates every session's cached
 * summary — never re-scans raw points — so it stays cheap even with a large
 * session history.
 */
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSessionDetail: (String) -> Unit
) {
    BackHandler { onBack() }

    val stats by viewModel.tripStats.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()

    val maxSpeedSession = stats.allTimeMaxSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
    val longestSession = stats.longestDistanceSessionId?.let { id -> sessions.firstOrNull { it.id == id } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                color = SurfaceCard.copy(alpha = 0.96f),
                shape = RoundedCornerShape(bottomStart = VeloceRadius.Structural, bottomEnd = VeloceRadius.Structural)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = OnSurfaceText)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = null,
                        tint = PrimaryLime,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(VeloceSpace.Sm))
                    Text(
                        text = "TRIP DASHBOARD",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (stats.sessionCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No recorded sessions yet.\nStart logging to build your all-time stats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceMuted,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                return@Column
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(VeloceSpace.Lg),
                verticalArrangement = Arrangement.spacedBy(VeloceSpace.Lg)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = "SESSIONS",
                        value = stats.sessionCount.toString(),
                        unit = "",
                        accentColor = OnSurfaceText,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "ALL-TIME MAX",
                        value = speedUnit.formatSpeed(stats.allTimeMaxMps),
                        unit = speedUnit.speedUnitLabel,
                        accentColor = PrimaryLime,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val (distVal, distUnit) = speedUnit.formatDistance(stats.totalDistanceMeters)
                    KpiCard(
                        title = "TOTAL DISTANCE",
                        value = distVal,
                        unit = distUnit,
                        accentColor = SecondaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "TOTAL TIME",
                        value = formatHms(stats.totalDurationSeconds),
                        unit = "ELAPSED",
                        accentColor = OnSurfaceText,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val (d7, u7) = speedUnit.formatDistance(stats.distanceLast7DaysMeters)
                    KpiCard(
                        title = "LAST 7 DAYS",
                        value = d7,
                        unit = u7,
                        accentColor = SecondaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    val (d30, u30) = speedUnit.formatDistance(stats.distanceLast30DaysMeters)
                    KpiCard(
                        title = "LAST 30 DAYS",
                        value = d30,
                        unit = u30,
                        accentColor = SecondaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                DashboardSection(title = "PERSONAL BESTS") {
                    if (maxSpeedSession != null) {
                        BestRow(
                            label = "Fastest speed",
                            value = "${speedUnit.formatSpeed(stats.allTimeMaxMps)} ${speedUnit.speedUnitLabel}",
                            sessionTitle = maxSpeedSession.label?.takeIf { it.isNotBlank() } ?: "Session ${maxSpeedSession.id.take(8)}",
                            onClick = { onOpenSessionDetail(maxSpeedSession.id) }
                        )
                    }
                    if (longestSession != null) {
                        val (v, u) = speedUnit.formatDistance(stats.longestDistanceMeters)
                        BestRow(
                            label = "Longest distance",
                            value = "$v $u",
                            sessionTitle = longestSession.label?.takeIf { it.isNotBlank() } ?: "Session ${longestSession.id.take(8)}",
                            onClick = { onOpenSessionDetail(longestSession.id) }
                        )
                    }
                    if (maxSpeedSession == null && longestSession == null) {
                        Text(
                            text = "Not enough data yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceMuted
                        )
                    }
                }

                if (stats.sessionsMissingSummary > 0) {
                    Text(
                        text = "${stats.sessionsMissingSummary} session(s) don't have a computed summary yet (e.g. the app was killed mid-run) and are excluded from these totals.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted
                    )
                }

                Spacer(modifier = Modifier.height(VeloceSpace.Sm))
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    unit: String,
    accentColor: Color,
    subLabel: String? = null,
    modifier: Modifier = Modifier
) {
    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Xs
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (unit.isNotEmpty()) {
                Surface(
                    color = SurfaceCardHigh,
                    shape = RoundedCornerShape(VeloceRadius.Chip)
                ) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unit == "ACTIVE") PrimaryLime else OnSurfaceMuted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = if (value.length > 5) DataMd else MaterialTheme.typography.displaySmall,
            color = accentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (subLabel != null) {
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DashboardSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = PrimaryLime,
            fontWeight = FontWeight.Bold
        )
        VeloceCard(
            contentPadding = VeloceSpace.Md,
            spacing = 10.dp
        ) {
            content()
        }
    }
}

@Composable
private fun BestRow(label: String, value: String, sessionTitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = OnSurfaceText, fontWeight = FontWeight.Bold)
            Text(sessionTitle.uppercase(), style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, color = PrimaryLime, fontWeight = FontWeight.Bold)
    }
}

private fun formatHms(totalSeconds: Long): String =
    String.format(Locale.US, "%02d:%02d:%02d", totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)
