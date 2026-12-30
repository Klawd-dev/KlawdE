package com.example.feature.schedule.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.feature.schedule.GradeBadgeUi
import com.example.feature.schedule.LessonItemUi
import com.example.feature.schedule.LessonStatusUi
import com.example.feature.schedule.LessonTimingState
import com.example.feature.schedule.LiveLessonHeroUi
import com.example.ui.components.GlowingRadialRing
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularGradeBadgeStyle
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

/**
 * Pinterest 2026 Bento / Editorial Hero Card with ambient obsidian aurora art,
 * specular top hairline border, giant tabular countdown, glowing endpoint progress bar,
 * and next-lesson preview strip.
 */
@Composable
fun LiveLessonHeroCard(
    hero: LiveLessonHeroUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = hero.progress,
        animationSpec = KlawdEMotion.EffectsFloat,
        label = "heroProgress",
    )

    val pulseAlpha by if (hero.isLiveNow) {
        val transition = rememberInfiniteTransition(label = "liveDotPulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dotAlpha",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val shape = RoundedCornerShape(32.dp)
    val borderBrush = Brush.verticalGradient(
        colors = if (hero.isLiveNow) {
            listOf(
                semantic.liveAccent.copy(alpha = 0.55f),
                colors.primary.copy(alpha = 0.25f),
                Color.White.copy(alpha = 0.05f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.04f),
            )
        },
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF07080D))
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(onClick = onClick)
            .testTag("live_lesson_hero_card"),
    ) {
        // Bespoke liquid glass caustic lime artwork
        LocalArtworkBackdrop(
            resId = R.drawable.img_widget_aurora_lime_1798625734691,
            alpha = if (hero.isLiveNow) 0.96f else 0.72f,
            modifier = Modifier.matchParentSize(),
        )

        // Subtle scrim preserving left readability while letting glass light shine
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF06070C).copy(alpha = 0.62f),
                            Color(0xFF06070C).copy(alpha = 0.14f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
        ) {
            // Top bar: live status pill + time range pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (hero.isLiveNow) semantic.liveAccent else Color.White.copy(alpha = 0.12f),
                        )
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(if (hero.isLiveNow) semantic.onLiveAccent else colors.primary),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = hero.badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (hero.isLiveNow) semantic.onLiveAccent else Color.White,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.09f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = hero.timeRangeFormatted,
                        style = TabularTimerStyle.copy(fontSize = 11.5.sp),
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Main asymmetric Bento row: Subject/topic left + glowing radial countdown ring right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hero.subject,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 24.sp,
                            lineHeight = 29.sp,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hero.topic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = hero.topic,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (hero.isLiveNow) {
                    GlowingRadialRing(
                        progress = animatedProgress,
                        size = 86.dp,
                        strokeWidth = 6.dp,
                        startColor = colors.primary,
                        endColor = semantic.liveAccent,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = hero.countdownFormatted,
                                style = TabularTimerStyle.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = semantic.liveAccent,
                                maxLines = 1,
                            )
                            Text(
                                text = "${(animatedProgress * 100).toInt()}%",
                                style = TabularTimerStyle.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = hero.countdownFormatted,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = TabularTimerStyle.fontFamily,
                                fontFeatureSettings = "tnum",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.primary,
                        )
                        Text(
                            text = hero.countdownCaption,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.62f),
                        )
                    }
                }
            }

            if (hero.isLiveNow) {
                Spacer(modifier = Modifier.height(16.dp))
                GlowingLessonProgress(
                    progress = animatedProgress,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    fillStart = colors.primary,
                    fillEnd = semantic.liveAccent,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom glass chips: Room + Next Lesson preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaPill(
                    icon = Icons.Rounded.LocationOn,
                    text = if (hero.building.isNotBlank()) "Каб. ${hero.room} • ${hero.building}" else "Каб. ${hero.room}",
                    containerColor = Color.White.copy(alpha = 0.10f),
                    contentColor = Color.White.copy(alpha = 0.92f),
                )
                if (!hero.nextLessonHint.isNullOrBlank()) {
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = hero.nextLessonHint.removePrefix("Далее: ").removePrefix("Потом: "),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlowingLessonProgress(
    progress: Float,
    trackColor: Color,
    fillStart: Color,
    fillEnd: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp),
    ) {
        val clamped = progress.coerceIn(0f, 1f)
        val barHeight = 6.dp.toPx()
        val topY = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, topY),
            size = Size(size.width, barHeight),
            cornerRadius = radius,
        )

        val fillWidth = (size.width * clamped).coerceAtLeast(barHeight)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(fillStart, fillEnd)),
            topLeft = Offset(0f, topY),
            size = Size(width = fillWidth, height = barHeight),
            cornerRadius = radius,
        )

        // Glowing endpoint dot
        val dotX = fillWidth.coerceIn(5.dp.toPx(), size.width - 5.dp.toPx())
        drawCircle(
            color = fillEnd.copy(alpha = 0.35f),
            radius = 6.5.dp.toPx(),
            center = Offset(dotX, size.height / 2f),
        )
        drawCircle(
            color = fillEnd,
            radius = 3.6.dp.toPx(),
            center = Offset(dotX, size.height / 2f),
        )
    }
}

@Composable
fun SegmentedLessonCard(
    lesson: LessonItemUi,
    index: Int,
    totalCount: Int,
    onToggleExpand: () -> Unit,
    onToggleHomeworkDone: (homeworkId: String, done: Boolean) -> Unit,
    onCopyHomework: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val isLive = lesson.timingState == LessonTimingState.LIVE
    val isCancelled = lesson.status == LessonStatusUi.CANCELLED
    val isPast = lesson.timingState == LessonTimingState.PAST

    val containerColor by animateColorAsState(
        targetValue = when {
            isLive -> colors.surfaceContainerHigh
            lesson.isExpanded -> colors.surfaceContainerHigh
            else -> colors.surfaceContainer
        },
        label = "lessonContainerColor",
    )

    val shape = segmentedCardShape(
        index = index,
        count = totalCount,
        outerRadius = 26.dp,
        innerRadius = 6.dp,
    )

    val arrowRotation by animateFloatAsState(
        targetValue = if (lesson.isExpanded) 180f else 0f,
        animationSpec = KlawdEMotion.AccentFloat,
        label = "expandArrow",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                when {
                    isLive -> Modifier.border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                semantic.liveAccent.copy(alpha = 0.72f),
                                colors.primary.copy(alpha = 0.3f),
                            ),
                        ),
                        shape = shape,
                    )
                    lesson.isExpanded -> Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = shape,
                    )
                    else -> Modifier.border(
                        width = 0.6.dp,
                        color = Color.White.copy(alpha = 0.04f),
                        shape = shape,
                    )
                },
            )
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleExpand()
            }
            .testTag("lesson_card_${lesson.orderNumber}"),
        shape = shape,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isCancelled) 0.56f else if (isPast && !lesson.isExpanded) 0.76f else 1f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                // Swiss Editorial timeline node + hairline rail
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 4.dp, end = 10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isLive) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .then(
                                when {
                                    isLive -> Modifier
                                        .background(semantic.liveAccent)
                                        .border(2.dp, semantic.liveAccent.copy(alpha = 0.35f), CircleShape)
                                    isCancelled -> Modifier
                                        .background(semantic.cancelledContent.copy(alpha = 0.65f))
                                    isPast -> Modifier
                                        .background(colors.outlineVariant.copy(alpha = 0.9f))
                                    else -> Modifier
                                        .background(Color.Transparent)
                                        .border(1.5.dp, colors.primary.copy(alpha = 0.7f), CircleShape)
                                },
                            ),
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    isLive -> semantic.liveAccent.copy(alpha = 0.7f)
                                    isCancelled -> semantic.cancelledContent.copy(alpha = 0.35f)
                                    isPast -> colors.outlineVariant.copy(alpha = 0.5f)
                                    else -> colors.primary.copy(alpha = 0.25f)
                                },
                            ),
                    )
                }

                // Time & order column (tabular numerals)
                Column(
                    modifier = Modifier.width(52.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = lesson.startTimeFormatted,
                        style = TabularTimerStyle.copy(fontSize = 13.5.sp),
                        color = if (isLive) semantic.liveAccent else colors.onSurface,
                    )
                    Text(
                        text = lesson.endTimeFormatted,
                        style = TabularTimerStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isLive) semantic.liveAccent.copy(alpha = 0.2f)
                                else colors.surfaceContainerHighest,
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "#${lesson.orderNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) semantic.liveAccent else colors.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Main content column
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = lesson.shortSubject,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (lesson.isControlWork) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(semantic.cancelledContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "К/Р",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.cancelledContent,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "каб. ${lesson.room}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        when (lesson.status) {
                            LessonStatusUi.SUBSTITUTED -> StatusPill(
                                icon = Icons.Rounded.SwapHoriz,
                                text = stringResource(R.string.lesson_substituted),
                                containerColor = semantic.substitutedContainer,
                                contentColor = semantic.substitutedContent,
                            )
                            LessonStatusUi.CANCELLED -> StatusPill(
                                icon = Icons.Rounded.WarningAmber,
                                text = stringResource(R.string.lesson_cancelled),
                                containerColor = semantic.cancelledContainer,
                                contentColor = semantic.cancelledContent,
                            )
                            LessonStatusUi.NORMAL -> Unit
                        }
                        if (lesson.homework != null) {
                            val hw = lesson.homework
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (hw.isCompleted) semantic.grade5Container.copy(alpha = 0.7f)
                                        else colors.surfaceContainerHighest,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (hw.isCompleted) "ДЗ ✓" else "ДЗ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hw.isCompleted) semantic.grade5Content else colors.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (lesson.topic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = lesson.topic,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = if (lesson.isExpanded) 4 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (lesson.grades.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            lesson.grades.forEach { badge ->
                                GradeBadgePill(badge = badge)
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.cd_lesson_expanded),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(arrowRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = lesson.isExpanded,
                enter = expandVertically(KlawdEMotion.SpatialIntSize) + fadeIn(),
                exit = shrinkVertically(KlawdEMotion.SpatialIntSize) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.outlineVariant.copy(alpha = 0.65f)),
                    )

                    if (!lesson.statusNote.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCancelled) semantic.cancelledContainer else semantic.substitutedContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = lesson.statusNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCancelled) semantic.cancelledContent else semantic.substitutedContent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    if (lesson.teacher.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = lesson.teacher,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                            )
                        }
                    }

                    if (lesson.hasMeshLibraryMaterial) {
                        MetaPill(
                            icon = Icons.Rounded.AutoStories,
                            text = "Есть материал в Библиотеке МЭШ",
                            containerColor = colors.primaryContainer.copy(alpha = 0.55f),
                            contentColor = colors.onPrimaryContainer,
                        )
                    }

                    lesson.grades.filter { !it.teacherComment.isNullOrBlank() || it.workType.isNotBlank() }.forEach { g ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GradeBadgePill(badge = g)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${g.workType} • вес ×${g.weight}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface,
                                    )
                                    if (!g.teacherComment.isNullOrBlank()) {
                                        Text(
                                            text = g.teacherComment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    lesson.homework?.let { hw ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleHomeworkDone(hw.id, !hw.isCompleted)
                                        },
                                        modifier = Modifier.testTag("hw_toggle_${lesson.orderNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = if (hw.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = stringResource(R.string.cd_mark_done),
                                            tint = if (hw.isCompleted) semantic.grade5Content else colors.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    Text(
                                        text = "Домашнее задание",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCopyHomework(hw.description)
                                        },
                                        modifier = Modifier.testTag("hw_copy_${lesson.orderNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy_homework),
                                            tint = colors.primary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = hw.description,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (hw.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    color = if (hw.isCompleted) colors.onSurfaceVariant else colors.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                )
                                if (hw.attachmentsCount > 0) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AttachFile,
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Вложений: ${hw.attachmentsCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GradeBadgePill(
    badge: GradeBadgeUi,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalGradeColors.current
    val (bg, fg) = when (badge.value) {
        5 -> semantic.grade5Container to semantic.grade5Content
        4 -> semantic.grade4Container to semantic.grade4Content
        3 -> semantic.grade3Container to semantic.grade3Content
        else -> semantic.grade2Container to semantic.grade2Content
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = buildAnnotatedString {
                append(badge.value.toString())
                if (badge.weight > 1) {
                    withStyle(
                        SpanStyle(
                            fontSize = 9.5.sp,
                            baselineShift = BaselineShift.Superscript,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    ) {
                        append(badge.weight.toString())
                    }
                }
            },
            style = TabularGradeBadgeStyle,
            color = fg,
        )
    }
}

@Composable
private fun StatusPill(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(12.dp),
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

@Composable
private fun MetaPill(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
