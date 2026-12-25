package ch.privat.chartcraft.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Sizes {
    val touchTarget = 48.dp
    val primaryButton = 48.dp
    val row = 52.dp
    val navigationBar = 64.dp
    val fabListPadding = 88.dp
}

object Elevations {
    val flat = 0.dp
    val raised = 1.dp
    val overlay = 3.dp
}

internal val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)
