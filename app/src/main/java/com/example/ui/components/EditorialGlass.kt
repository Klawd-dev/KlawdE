package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed dark editorial atmospheric backdrop with subtle corner radial glows.
 */
@Composable
fun KlawdEAmbientBackdrop(
    accentTop: Color = MaterialTheme.colorScheme.primary,
    accentBottom: Color = LocalGradeColors.current.liveAccent,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentTop.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.02f),
                        radius = size.width * 0.95f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentBottom.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.28f),
                        radius = size.width * 0.8f,
                    ),
                )
                // Ultra-subtle Swiss editorial micro-grid
                val step = 28.dp.toPx()
                val dotRadius = 0.75.dp.toPx()
                val dotColor = Color.White.copy(alpha = 0.032f)
                var y = step
                val maxY = (size.height * 0.48f)
                while (y < maxY) {
                    var x = step * 0.5f
                    while (x < size.width) {
                        drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            },
        content = content,
    )
}

/**
 * Coil-backed async local raster image with inspection-mode safe preview fallback.
 */
@Composable
fun LocalArtworkBackdrop(
    @DrawableRes resId: Int,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = null,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier.alpha(alpha),
    )
}

/**
 * Liquid Obsidian glass card with diagonal specular hairline edge highlight.
 */
@Composable
fun SpecularGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f),
    highlightColor: Color = Color.White.copy(alpha = 0.18f),
    edgeColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.045f),
                        Color.Transparent,
                        Color.Transparent,
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(highlightColor, edgeColor, Color.White.copy(alpha = 0.03f)),
                ),
                shape = shape,
            ),
        content = content,
    )
}

/**
 * Swiss Editorial section header with monospace tracked kicker + bold title + optional right meta.
 */
@Composable
fun SwissSectionHeader(
    kicker: String,
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = kicker.uppercase(),
                style = TabularTimerStyle.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.primary.copy(alpha = 0.9f),
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface,
            )
        }
        if (!trailing.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceContainerHigh.copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = trailing,
                    style = TabularTimerStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Luminous circular radial progress ring with glowing endpoint orb.
 */
@Composable
fun GlowingRadialRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 66.dp,
    strokeWidth: Dp = 6.dp,
    trackColor: Color = Color.White.copy(alpha = 0.12f),
    startColor: Color = MaterialTheme.colorScheme.primary,
    endColor: Color = LocalGradeColors.current.liveAccent,
    centerContent: @Composable BoxScope.() -> Unit,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = KlawdEMotion.EffectsFloat,
        label = "radialProgress",
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            if (animated > 0.01f) {
                val sweep = 360f * animated
                drawArc(
                    brush = Brush.sweepGradient(listOf(startColor, endColor, startColor)),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                val angleRad = Math.toRadians((-90f + sweep).toDouble())
                val radius = arcSize.width / 2f
                val cx = center.x + (radius * cos(angleRad)).toFloat()
                val cy = center.y + (radius * sin(angleRad)).toFloat()
                drawCircle(
                    color = endColor.copy(alpha = 0.35f),
                    radius = strokePx * 1.15f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.45f,
                    center = Offset(cx, cy),
                )
            }
        }
        centerContent()
    }
}

/**
 * Translucent icon orb used inside Bento tiles and settings rows.
 */
@Composable
fun EditorialIconOrb(
    icon: ImageVector,
    tint: Color,
    containerColor: Color = tint.copy(alpha = 0.14f),
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, tint.copy(alpha = 0.24f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}
