package com.example.gpsspeedlogger.ui.veloce.chrome

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.data.LocationPoint
import com.example.gpsspeedlogger.domain.RecordingProfile
import com.example.gpsspeedlogger.theme.CautionAmber
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.ObsidianBase
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SecondaryCyan
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.SurfaceCardHigh
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSize
import com.example.gpsspeedlogger.theme.VeloceSpace
import java.util.Locale

/** Standard instrument card container across all Veloce screens. */
@Composable
fun VeloceCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = VeloceSpace.Md,
    spacing: Dp = VeloceSpace.Sm,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(VeloceRadius.Structural),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content
        )
    }
}

/** Section header in label-caps with optional leading icon and trailing tag. */
@Composable
fun VeloceSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingColor: Color = OnSurfaceMuted,
    icon: ImageVector? = null,
    iconTint: Color = PrimaryLime
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = OnSurfaceMuted
            )
        }
        if (trailing != null) {
            Text(
                text = trailing.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = trailingColor
            )
        }
    }
}

/** Rate label helper for profiles and status lines. */
fun RecordingProfile.rateLabel(): String =
    if (intervalMs <= 1000L && intervalMs > 0L) "${1000L / intervalMs} HZ"
    else "${intervalMs / 1000L}S"

/** Format honest status line: rate + fix accuracy. */
fun statusLine(point: LocationPoint?, profile: RecordingProfile): String {
    val rate = profile.rateLabel()
    return if (point == null) "NO FIX · $rate"
    else String.format(Locale.US, "FIX ±%.1f M · %s", point.horizontalAccuracyMeters, rate)
}

/** Fixed root-tab header bar (HTML header h-16 px-gutter, bg surface/85). */
@Composable
fun VeloceTopBar(
    title: String,
    isLogging: Boolean,
    isPaused: Boolean,
    statusLine: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pipPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pipAlpha"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ObsidianBase.copy(alpha = 0.85f)
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VeloceSize.TopBar)
                    .padding(horizontal = VeloceSpace.Gutter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left brand block: dot + VELOCE + status line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(if (isLogging && !isPaused) pulseAlpha else 1f)
                            .background(PrimaryLime, CircleShape)
                    )
                    Column {
                        Text(
                            text = "VELOCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryLime,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = OnSurfaceMuted
                        )
                    }
                }

                // Right block: tab title + state tag
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = title.uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceText
                    )
                    val (stateText, stateColor) = when {
                        isLogging && isPaused -> "PAUSED" to CautionAmber
                        isLogging -> "RECORDING" to CriticalRed
                        else -> "STANDBY" to SecondaryCyan
                    }
                    Text(
                        text = stateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = stateColor
                    )
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(1.dp),
                color = HairlineBorder
            ) {}
        }
    }
}

/** Detail / sub-flow top bar with back navigation and optional action buttons. */
@Composable
fun VeloceDetailTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ObsidianBase.copy(alpha = 0.85f)
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VeloceSize.TopBar)
                    .padding(horizontal = VeloceSpace.Gutter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = OnSurfaceText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = title.uppercase(Locale.US),
                            style = MaterialTheme.typography.titleMedium,
                            color = OnSurfaceText
                        )
                        Text(
                            text = subtitle.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceMuted
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloceSpace.Xs),
                    content = actions
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(1.dp),
                color = HairlineBorder
            ) {}
        }
    }
}

/** Standard small visual button meeting minimum 48dp touch target bounds. */
@Composable
fun VeloceIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 36.dp,
    container: Color = SurfaceCardHigh,
    tint: Color = OnSurfaceText,
    iconSize: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(VeloceRadius.Precision)
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(visualSize)
            .clip(shape)
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}
