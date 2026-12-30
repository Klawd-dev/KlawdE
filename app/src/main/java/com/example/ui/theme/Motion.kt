package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Material 3 Expressive spring physics presets.
 * Accent springs carry a subtle tactile bounce; list springs stay cleanly damped.
 */
object KlawdEMotion {
    val AccentFloat = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 380f,
    )

    val AccentDp = spring<Dp>(
        dampingRatio = 0.66f,
        stiffness = 400f,
    )

    val SpatialIntSize = spring<IntSize>(
        dampingRatio = 0.84f,
        stiffness = 420f,
    )

    val SpatialIntOffset = spring<IntOffset>(
        dampingRatio = 0.82f,
        stiffness = 420f,
    )

    val EffectsFloat = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 650f,
    )
}
