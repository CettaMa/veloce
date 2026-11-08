package com.example.gpsspeedlogger.ui.veloce.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.Settings
import com.example.gpsspeedlogger.domain.RecordingProfile
import com.example.gpsspeedlogger.theme.DataMd
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSpace
import com.example.gpsspeedlogger.ui.veloce.chrome.rateLabel

/**
 * GNSS SAMPLING card: 3-column profile rate grid matching Stitch mockup styling,
 * honest throughput stat row, and max fix error / segment break sliders.
 */
@Composable
internal fun SamplingCard(
    settings: Settings,
    onProfile: (RecordingProfile) -> Unit,
    onMaxAccuracy: (Float) -> Unit,
    onSegmentBreak: (Long) -> Unit,
) {
    SettingsCard(
        title = "GNSS SAMPLING",
        icon = Icons.Default.Memory,
        trailing = "PRECISION CLOCK"
    ) {
        // 3-column profile rate selector grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
        ) {
            RecordingProfile.entries.forEach { profile ->
                val active = settings.recordingProfile == profile
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(VeloceRadius.Precision))
                        .background(if (active) PrimaryLime else SurfaceCardHigh)
                        .then(
                            if (!active) Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(VeloceRadius.Precision))
                            else Modifier
                        )
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clickable { onProfile(profile) }
                        .padding(VeloceSpace.Sm),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = profile.rateLabel(),
                        style = DataMd,
                        color = if (active) OnPrimaryLime else OnSurfaceText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = profile.drainEstimateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) OnPrimaryLime else SecondaryCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = profile.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) OnPrimaryLime.copy(alpha = 0.85f) else OnSurfaceMuted,
                        maxLines = 1
                    )
                }
            }
        }

        HonestStatRow(
            leftLabel = "FIX PRIORITY",
            leftValue = if (settings.recordingProfile.highAccuracy) "HIGH ACCURACY" else "BALANCED",
            rightLabel = "WAIT-FOR-FIX",
            rightValue = if (settings.recordingProfile.waitForAccurateLocation) "ON" else "OFF",
            accentRight = SecondaryCyan,
        )

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("MAX FIX ERROR", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                Text(
                    "≤ ${settings.maxAccuracyMeters.toInt()} M",
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryLime,
                )
            }
            Slider(
                value = settings.maxAccuracyMeters,
                onValueChange = { onMaxAccuracy(it) },
                valueRange = 5f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryLime,
                    activeTrackColor = PrimaryLime,
                    inactiveTrackColor = SurfaceCardHigh,
                ),
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("SEGMENT BREAK", style = MaterialTheme.typography.labelSmall, color = OnSurfaceMuted)
                Text(
                    "${settings.segmentBreakSeconds} S GAP",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryCyan,
                )
            }
            Slider(
                value = settings.segmentBreakSeconds.toFloat(),
                onValueChange = { onSegmentBreak(it.toLong().coerceIn(5L, 300L)) },
                valueRange = 5f..300f,
                colors = SliderDefaults.colors(
                    thumbColor = SecondaryCyan,
                    activeTrackColor = SecondaryCyan,
                    inactiveTrackColor = SurfaceCardHigh,
                ),
            )
        }
    }
}
