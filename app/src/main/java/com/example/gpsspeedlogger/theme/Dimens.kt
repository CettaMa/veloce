package com.example.gpsspeedlogger.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object VeloceSpace {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Gutter = 12.dp
    val Margin = 16.dp
}

object VeloceRadius {
    val Chip = 2.dp
    val Precision = 4.dp
    val Structural = 8.dp
    val Pill = 12.dp
}

object VeloceSize {
    val TopBar = 64.dp
    val BottomNav = 64.dp
    val MinTouch = 48.dp
    val Trigger = 56.dp
}

val VeloceShapes = Shapes(
    extraSmall = RoundedCornerShape(VeloceRadius.Chip),
    small = RoundedCornerShape(VeloceRadius.Precision),
    medium = RoundedCornerShape(VeloceRadius.Structural),
    large = RoundedCornerShape(VeloceRadius.Structural),
    extraLarge = RoundedCornerShape(VeloceRadius.Pill)
)
