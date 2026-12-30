package com.example.feature.grades.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.feature.grades.TrendPointUi
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle

@Composable
fun GradesTrendChartCard(
    points: List<TrendPointUi>,
    threshold: Float,
    modifier: Modifier = Modifier,
) {
    if (points.size < 2) return
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val lineColor = semantic.liveAccent

    val chartShape = RoundedCornerShape(28.dp)
    Surface(
        shape = chartShape,
        color = colors.surfaceContainer.copy(alpha = 0.90f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.03f)),
                ),
                shape = chartShape,
            ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            val delta = points.last().average - points.first().average
            val deltaSign = if (delta >= 0f) "+" else ""
            val deltaColor = if (delta >= 0f) semantic.grade5Content else semantic.grade3Content

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Динамика среднего балла",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(deltaColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "$deltaSign${String.format(java.util.Locale.US, "%.2f", delta)}",
                            style = TabularTimerStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor,
                            ),
                        )
                    }
                    Text(
                        text = "порог ${String.format(java.util.Locale.US, "%.2f", threshold)}",
                        style = TabularTimerStyle.copy(color = colors.onSurfaceVariant),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val minVal = (points.minOf { it.average } - 0.15f).coerceAtLeast(2.5f)
            val maxVal = (maxOf(points.maxOf { it.average }, threshold) + 0.12f).coerceAtMost(5.05f)
            val range = (maxVal - minVal).coerceAtLeast(0.4f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                val padH = 8.dp.toPx()
                val padV = 10.dp.toPx()
                val w = size.width - padH * 2
                val h = size.height - padV * 2

                fun yFor(value: Float): Float {
                    val norm = ((value - minVal) / range).coerceIn(0f, 1f)
                    return padV + h * (1f - norm)
                }

                // Dashed threshold line
                val thresholdY = yFor(threshold)
                drawLine(
                    color = colors.primary.copy(alpha = 0.45f),
                    start = Offset(padH, thresholdY),
                    end = Offset(size.width - padH, thresholdY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
                )

                // Compute coords
                val coords = points.mapIndexed { idx, pt ->
                    val x = padH + (w * idx / (points.size - 1).coerceAtLeast(1))
                    Offset(x, yFor(pt.average))
                }

                // Smooth cubic bezier line
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, size.height - padV)
                    lineTo(coords.first().x, size.height - padV)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.28f),
                            lineColor.copy(alpha = 0.0f),
                        ),
                        startY = 0f,
                        endY = size.height,
                    ),
                )

                drawPath(
                    path = linePath,
                    color = lineColor.copy(alpha = 0.22f),
                    style = Stroke(
                        width = 8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Draw dots (highlight last dot)
                coords.forEachIndexed { idx, pt ->
                    val isLast = idx == coords.lastIndex
                    drawCircle(
                        color = colors.surfaceContainer,
                        radius = if (isLast) 6.5.dp.toPx() else 4.dp.toPx(),
                        center = pt,
                    )
                    drawCircle(
                        color = lineColor,
                        radius = if (isLast) 4.2.dp.toPx() else 2.5.dp.toPx(),
                        center = pt,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "%.2f", points.first().average),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = "Сейчас: ${String.format(java.util.Locale.US, "%.2f", points.last().average)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = lineColor,
                )
            }
        }
    }
}
