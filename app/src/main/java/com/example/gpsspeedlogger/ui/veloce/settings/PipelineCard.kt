package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.Settings
import com.example.gpsspeedlogger.export.ExportFormat
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace

/**
 * FLUSH & PIPELINE card: SyncAlt icon, 4 export format items with
 * VeloceRadius.Precision (4dp) and min 48dp touch bounds.
 */
@Composable
internal fun PipelineCard(
    settings: Settings,
    onExportFormat: (String) -> Unit,
) {
    val current = ExportFormat.fromString(settings.defaultExportFormat)
    SettingsCard(
        title = "FLUSH & PIPELINE",
        icon = Icons.Default.SyncAlt,
        iconTint = PrimaryLime,
        trailing = "EXPORT DEFAULT",
        trailingColor = SecondaryCyan
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)) {
            ExportFormat.entries.forEach { format ->
                val active = format == current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(VeloceRadius.Precision))
                        .background(if (active) PrimaryLime else SurfaceCardHigh)
                        .then(
                            if (!active) Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(VeloceRadius.Precision))
                            else Modifier
                        )
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clickable { onExportFormat(format.extension) }
                        .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = format.displayName.uppercase(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) OnPrimaryLime else OnSurfaceText,
                        )
                        Text(
                            text = ".${format.extension} · ${format.mimeType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) OnPrimaryLime.copy(alpha = 0.7f) else OnSurfaceMuted,
                        )
                    }
                    if (active) {
                        Text(
                            text = "DEFAULT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = OnPrimaryLime,
                            modifier = Modifier
                                .background(OnPrimaryLime.copy(alpha = 0.12f), RoundedCornerShape(VeloceRadius.Chip))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = "USED WHEN SHARING OR EXPORTING A SESSION. NO BACKGROUND " +
                "AUTO-EXPORT OR COMPRESSION RUNS ON DEVICE.",
            style = MaterialTheme.typography.labelSmall,
            color = OnSurfaceMuted,
        )
    }
}
