package com.example.gpsspeedlogger.ui.veloce.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.gpsspeedlogger.domain.SessionAnalytics
import com.example.gpsspeedlogger.domain.SpeedBracketId
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import com.example.gpsspeedlogger.utils.SpeedUnit
import java.util.Locale

/**
 * Speed-zone dynamics: segmented bar + 2x2 legend from the real
 * [SessionAnalytics.speedBrackets] time fractions with dominant bracket highlight.
 */
@Composable
internal fun ZoneDynamicsCard(
    analytics: SessionAnalytics,
    unit: SpeedUnit,
    modifier: Modifier = Modifier
) {
    val brackets = analytics.speedBrackets
    if (brackets.isEmpty()) return

    val totalSec = brackets.sumOf { it.seconds }
    val totalLabel = formatDuration(totalSec)
    val maxPct = brackets.maxOfOrNull { it.percentage } ?: 0f

    VeloceCard(
        modifier = modifier,
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SPEED ZONE DYNAMICS",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "TOTAL $totalLabel",
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SurfaceCardHigh)
        ) {
            brackets.forEach { b ->
                val frac = b.percentage.coerceIn(0f, 1f)
                if (frac <= 0f) return@forEach
                Box(
                    modifier = Modifier
                        .weight(frac.coerceAtLeast(0.0001f))
                        .height(12.dp)
                        .background(zoneColor(b.id))
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)) {
            brackets.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                ) {
                    row.forEach { b ->
                        val isDominant = b.percentage == maxPct && b.percentage > 0f
                        ZoneCell(
                            label = "${b.label} ${unit.speedUnitLabel}",
                            percent = b.percentage,
                            seconds = b.seconds,
                            color = zoneColor(b.id),
                            highlight = isDominant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun zoneColor(id: SpeedBracketId): Color = when (id) {
    SpeedBracketId.B0_20 -> OnSurfaceMuted
    SpeedBracketId.B20_50 -> PrimaryLime
    SpeedBracketId.B50_80 -> SecondaryCyan
    SpeedBracketId.B80_PLUS -> CriticalRed
}

@Composable
private fun ZoneCell(
    label: String,
    percent: Float,
    seconds: Long,
    color: Color,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, HairlineBorder, RoundedCornerShape(VeloceRadius.Precision)),
        color = SurfaceCardHigh,
        shape = RoundedCornerShape(VeloceRadius.Precision)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VeloceSpace.Sm, vertical = VeloceSpace.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = "${(percent * 100).toInt()}% (${formatDuration(seconds)})",
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) PrimaryLime else OnSurfaceMuted,
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
