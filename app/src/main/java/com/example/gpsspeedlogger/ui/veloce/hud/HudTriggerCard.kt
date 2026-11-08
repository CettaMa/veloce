package com.example.gpsspeedlogger.ui.veloce.hud

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.gpsspeedlogger.theme.CriticalRed
import com.example.gpsspeedlogger.theme.HairlineBorder
import com.example.gpsspeedlogger.theme.OnPrimaryLime
import com.example.gpsspeedlogger.theme.OnSurfaceMuted
import com.example.gpsspeedlogger.theme.OnSurfaceText
import com.example.gpsspeedlogger.theme.PrimaryLime
import com.example.gpsspeedlogger.theme.SurfaceCard
import com.example.gpsspeedlogger.theme.VeloceRadius
import com.example.gpsspeedlogger.theme.VeloceSize
import com.example.gpsspeedlogger.theme.VeloceSpace

/**
 * (3) Primary Trigger button: 56dp height, 8dp radius, 12dp pip indicator,
 * 0.98x haptic press scale, headlineMedium typography, plus pause row while logging.
 */
@Composable
internal fun HudTrigger(
    isLogging: Boolean,
    isPaused: Boolean,
    autoPaused: Boolean,
    onToggleLogging: () -> Unit,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "pipPulseTrigger")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "triggerPipAlpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VeloceSpace.Sm)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = if (isPressed) 0.98f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onToggleLogging
                ),
            color = if (isLogging) CriticalRed else PrimaryLime,
            shape = RoundedCornerShape(VeloceRadius.Structural),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VeloceSize.Trigger)
                    .padding(horizontal = VeloceSpace.Lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .alpha(if (isLogging) pulseAlpha else 1f)
                        .background(
                            if (isLogging) OnSurfaceText else OnPrimaryLime,
                            CircleShape
                        ),
                )
                Spacer(modifier = Modifier.width(VeloceSpace.Md))
                Text(
                    text = if (isLogging) "STOP LOGGING" else "START RECORDING",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isLogging) OnSurfaceText else OnPrimaryLime,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (isLogging) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onTogglePause),
                color = SurfaceCard,
                shape = RoundedCornerShape(VeloceRadius.Precision),
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VeloceSpace.Md, vertical = VeloceSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isPaused) "RESUME" else "PAUSE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryLime,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = when {
                            isPaused -> "MANUALLY PAUSED"
                            autoPaused -> "AUTO-PAUSED · STATIONARY"
                            else -> "RECORDING · TAP TO PAUSE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceMuted,
                    )
                }
            }
        }
    }
}
