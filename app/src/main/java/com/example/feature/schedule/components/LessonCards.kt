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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularGradeBadgeStyle
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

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
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dotAlpha",
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    }

    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = if (hero.isLiveNow) {
                        listOf(
                            colors.primaryContainer,
                            colors.surfaceContainerHigh,
                        )
                    } else {
                        listOf(
                            colors.surfaceContainerHigh,
                            colors.surfaceContainer,
                        )
                    },
                ),
            )
            .border(
                width = 1.dp,
                color = if (hero.isLiveNow) {
                    colors.primary.copy(alpha = 0.45f)
                } else {
                    colors.outlineVariant.copy(alpha = 0.6f)
                },
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(20.dp)
            .testTag("live_lesson_hero_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top badge row + tabular countdown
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
                            if (hero.isLiveNow) semantic.liveAccent else colors.surfaceContainerHighest,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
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
                        color = if (hero.isLiveNow) semantic.onLiveAccent else colors.onSurface,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = hero.countdownFormatted,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = TabularTimerStyle.fontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (hero.isLiveNow) semantic.liveAccent else colors.primary,
                    )
                    Text(
                        text = hero.countdownCaption,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = hero.subject,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = hero.topic,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Room + time range metadata chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaPill(
                    icon = Icons.Rounded.LocationOn,
                    text = "Каб. ${hero.room} • ${hero.building}",
                    containerColor = colors.surface.copy(alpha = 0.45f),
                    contentColor = colors.onSurface,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = hero.timeRangeFormatted,
                    style = TabularTimerStyle.copy(fontSize = 12.5.sp),
                    color = colors.onSurfaceVariant,
                )
            }

            if (hero.isLiveNow) {
                Spacer(modifier = Modifier.height(14.dp))
                CapsuleLessonProgress(
                    progress = animatedProgress,
                    trackColor = colors.surface.copy(alpha = 0.5f),
                    fillColor = semantic.liveAccent,
                )
            }
        }
    }
}

@Composable
private fun CapsuleLessonProgress(
    progress: Float,
    trackColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius,
        )
        val fillWidth = (size.width * progress.coerceIn(0f, 1f)).coerceAtLeast(size.height)
        drawRoundRect(
            color = fillColor,
            size = Size(width = fillWidth, height = size.height),
            cornerRadius = radius,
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
                if (isLive) {
                    Modifier.border(1.2.dp, semantic.liveAccent.copy(alpha = 0.65f), shape)
                } else {
                    Modifier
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
                .alpha(if (isCancelled) 0.58f else if (isPast && !lesson.isExpanded) 0.78f else 1f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                // Time & order column (tabular numerals)
                Column(
                    modifier = Modifier.width(56.dp),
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
                            text = "${lesson.orderNumber}",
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

                    Spacer(modifier = Modifier.height(2.dp))

                    // Room + status chip line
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

                // Right grade badge(s) + expand chevron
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

            // Expandable detail section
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

                    // Teacher & building info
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

                    if (lesson.hasMeshLibraryMaterial) {
                        MetaPill(
                            icon = Icons.Rounded.AutoStories,
                            text = "Есть материал в Библиотеке МЭШ",
                            containerColor = colors.primaryContainer.copy(alpha = 0.55f),
                            contentColor = colors.onPrimaryContainer,
                        )
                    }

                    // Grade comments if present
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

                    // Homework preview card with local checkbox & copy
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
