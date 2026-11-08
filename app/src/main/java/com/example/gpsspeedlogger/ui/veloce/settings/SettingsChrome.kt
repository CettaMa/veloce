package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.VeloceCard
import java.util.Locale

/** Shared settings card built on VeloceCard with Material Symbols vector header. */
@Composable
internal fun SettingsCard(
    title: String,
    icon: ImageVector,
    trailing: String,
    iconTint: Color = SecondaryCyan,
    trailingColor: Color = OnSurfaceMuted,
    content: @Composable ColumnScope.() -> Unit,
) {
    VeloceCard(
        contentPadding = VeloceSpace.Md,
        spacing = VeloceSpace.Sm
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title.uppercase(Locale.US),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnSurfaceText,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = trailing.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = trailingColor
            )
        }
        content()
    }
}

@Composable
internal fun SettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    locked: Boolean = false,
    badge: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VeloceRadius.Precision))
            .background(SurfaceCardHigh)
            .heightIn(min = 48.dp)
            .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = VeloceSpace.Sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = OnSurfaceText,
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryCyan,
                        modifier = Modifier
                            .background(
                                SecondaryCyan.copy(alpha = 0.12f),
                                RoundedCornerShape(VeloceRadius.Chip),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
        }
        if (locked) {
            Text(
                text = "LOCKED",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = PrimaryLime,
            )
        } else {
            Switch(
                checked = checked,
                onCheckedChange = onChecked,
                modifier = Modifier.minimumInteractiveComponentSize(),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnPrimaryLime,
                    checkedTrackColor = PrimaryLime,
                    uncheckedThumbColor = OnSurfaceMuted,
                    uncheckedTrackColor = SurfaceCard,
                ),
            )
        }
    }
}

@Composable
internal fun HonestStatRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    accentRight: Color = SecondaryCyan,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VeloceRadius.Precision))
            .background(ObsidianBase)
            .padding(VeloceSpace.Sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = leftLabel, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
            Text(
                text = leftValue,
                style = DataMd,
                color = OnSurfaceText,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(24.dp)
                .background(HairlineBorder),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(text = rightLabel, style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
            Text(
                text = rightValue,
                style = DataMd,
                color = accentRight,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
