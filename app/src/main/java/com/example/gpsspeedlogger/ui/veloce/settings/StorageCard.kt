package com.example.gpsspeedlogger.ui.veloce.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.SurfaceCardHighest
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import java.util.Locale

/** Genuinely computed on-device footprint — StatFs + Room DB file size. */
internal data class StorageStats(
    val dbSizeBytes: Long,
    val freeBytes: Long,
    val totalBytes: Long,
    val sessionCount: Int,
)

internal fun formatGb(bytes: Long): String =
    String.format(Locale.US, "%.2f GB", bytes / (1024f * 1024f * 1024f))

internal fun formatMb(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))

/**
 * INTERNAL STORAGE UNIT card: multi-segment 12dp gauge bar, 2x2 legend grid,
 * and capacity readout matching Stitch mockup styling.
 */
@Composable
internal fun StorageCard(stats: StorageStats) {
    val usedBytes = (stats.totalBytes - stats.freeBytes).coerceAtLeast(0L)
    val usedNonDbBytes = (usedBytes - stats.dbSizeBytes).coerceAtLeast(0L)
    val capacityFraction = if (stats.totalBytes > 0) usedBytes.toFloat() / stats.totalBytes.toFloat() else 0f
    val dbFraction = if (stats.totalBytes > 0) stats.dbSizeBytes.toFloat() / stats.totalBytes.toFloat() else 0f
    val otherFraction = if (stats.totalBytes > 0) usedNonDbBytes.toFloat() / stats.totalBytes.toFloat() else 0f

    SettingsCard(
        title = "INTERNAL STORAGE UNIT",
        icon = Icons.Default.Storage,
        iconTint = SecondaryCyan,
        trailing = if (stats.totalBytes > 0) "${formatGb(stats.freeBytes)} FREE" else "NO STATS",
        trailingColor = PrimaryLime,
    ) {
        // Capacity row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (stats.totalBytes > 0) formatGb(usedBytes) else "—",
                    style = MaterialTheme.typography.displaySmall,
                    color = OnSurfaceText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (stats.totalBytes > 0) " / ${formatGb(stats.totalBytes)}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceMuted,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            Text(
                text = "%.1f%% CAPACITY".format(capacityFraction * 100f),
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
                fontWeight = FontWeight.Bold,
            )
        }

        // 12dp multi-segment progress gauge (Pill radius)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(VeloceRadius.Pill))
                .background(ObsidianBase)
        ) {
            if (dbFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(dbFraction.coerceAtLeast(0.01f))
                        .background(PrimaryLime)
                )
            }
            if (otherFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(otherFraction.coerceAtLeast(0.01f))
                        .background(OnSurfaceMuted.copy(alpha = 0.5f))
                )
            }
            val freeFraction = (1f - capacityFraction).coerceIn(0.01f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(freeFraction)
                    .background(SurfaceCardHigh)
            )
        }

        // 2x2 legend grid
        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
            ) {
                StorageLegendItem(
                    dot = PrimaryLime,
                    label = "VELOCE DB",
                    value = formatMb(stats.dbSizeBytes),
                    modifier = Modifier.weight(1f)
                )
                StorageLegendItem(
                    dot = OnSurfaceMuted,
                    label = "OTHER DATA",
                    value = formatGb(usedNonDbBytes),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
            ) {
                StorageLegendItem(
                    dot = SurfaceCardHighest,
                    label = "FREE",
                    value = if (stats.totalBytes > 0) formatGb(stats.freeBytes) else "—",
                    modifier = Modifier.weight(1f)
                )
                StorageLegendItem(
                    dot = SecondaryCyan,
                    label = "SESSIONS",
                    value = "${stats.sessionCount} RUNS",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Saturation logic disclosure
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(VeloceRadius.Precision))
                .background(ObsidianBase)
                .padding(VeloceSpace.Sm)
        ) {
            Text(
                text = "NO SATURATION POLICY ON DEVICE — APP NEVER AUTO-DELETES SESSIONS. " +
                    "FREE UP SPACE FROM SYSTEM STORAGE SCREEN.",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted,
            )
        }
    }
}

@Composable
private fun StorageLegendItem(
    dot: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceCardHigh,
        shape = RoundedCornerShape(VeloceRadius.Chip),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dot, CircleShape)
            )
            Text(
                text = "$label: ",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceText,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
