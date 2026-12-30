package com.example.feature.grades

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.feature.grades.components.GradesTrendChartCard
import com.example.feature.grades.components.SubjectDetailBottomSheet
import com.example.feature.grades.components.gradeColors
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularGradeBadgeStyle
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape
import java.util.Locale

@Composable
fun GradesScreen(
    viewModel: GradesViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp),
        ) {
            item(key = "grades_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Оценки",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Нажмите на предмет, чтобы открыть калькулятор",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Period selector strip
            item(key = "grades_periods", contentType = "periods") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                ) {
                    items(
                        items = GradesPeriod.entries,
                        key = { it.id },
                        contentType = { "period_pill" },
                    ) { period ->
                        val selected = period == state.selectedPeriod
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            label = "periodBg",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "periodFg",
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(bg)
                                .clickable { viewModel.onIntent(GradesUiIntent.SelectPeriod(period)) }
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                .testTag("period_pill_${period.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                            )
                        }
                    }
                }
            }

            // Summary hero card
            item(key = "grades_hero", contentType = "hero") {
                GradesSummaryHeroCard(
                    state = state,
                    onSelectThreshold = { viewModel.onIntent(GradesUiIntent.SelectThreshold(it)) },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 14.dp),
                )
            }

            // Trend chart card
            if (state.trendPoints.size >= 2) {
                item(key = "grades_chart", contentType = "chart") {
                    GradesTrendChartCard(
                        points = state.trendPoints,
                        threshold = state.roundingThreshold,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 18.dp),
                    )
                }
            }

            if (state.subjects.isEmpty()) {
                item(key = "grades_empty", contentType = "empty") {
                    EmptyPeriodCard(
                        periodLabel = state.selectedPeriod.label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            } else {
                item(key = "subjects_header", contentType = "section_title") {
                    Text(
                        text = "Предметы • ${state.subjects.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp),
                    )
                }

                itemsIndexed(
                    items = state.subjects,
                    key = { _, item -> "${state.selectedPeriod.id}_${item.subject}" },
                    contentType = { _, _ -> "subject_card" },
                ) { index, subj ->
                    SubjectSummaryCard(
                        subject = subj,
                        index = index,
                        totalCount = state.subjects.size,
                        onClick = { viewModel.onIntent(GradesUiIntent.OpenSubject(subj)) },
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = if (index == state.subjects.lastIndex) 0.dp else 4.dp),
                    )
                }
            }
        }

        state.selectedSubject?.let { subject ->
            SubjectDetailBottomSheet(
                subject = subject,
                selectedWeight = state.selectedWeight,
                simulatedGrades = state.simulatedGrades,
                simulatedWeightedFormatted = state.simulatedWeightedFormatted,
                simulatedFinal = state.simulatedFinal,
                simulatedGoalHint = state.simulatedGoalHint,
                onSelectWeight = { viewModel.onIntent(GradesUiIntent.SelectSimWeight(it)) },
                onAddSimGrade = { viewModel.onIntent(GradesUiIntent.AddSimGrade(it)) },
                onRemoveSimGrade = { viewModel.onIntent(GradesUiIntent.RemoveSimGrade(it)) },
                onResetSim = { viewModel.onIntent(GradesUiIntent.ResetSim) },
                onDismiss = { viewModel.onIntent(GradesUiIntent.DismissSubject) },
            )
        }
    }
}

@Composable
private fun GradesSummaryHeroCard(
    state: GradesUiState,
    onSelectThreshold: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val dist = state.distribution

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(colors.primaryContainer, colors.surfaceContainerHigh),
                ),
            )
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "Взвешенный балл",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Text(
                        text = state.overallWeightedFormatted,
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.onSurface,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Средний: ${state.overallArithmeticFormatted}",
                        style = TabularTimerStyle.copy(fontSize = 12.5.sp),
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = "Всего оценок: ${dist.total}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // Distribution bar
            if (dist.total > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                ) {
                    val gap = 4.dp.toPx()
                    val segments = listOf(
                        dist.count5 to semantic.grade5Content,
                        dist.count4 to semantic.grade4Content,
                        dist.count3 to semantic.grade3Content,
                        dist.count2 to semantic.grade2Content,
                    ).filter { it.first > 0 }
                    val usableWidth = size.width - gap * (segments.size - 1).coerceAtLeast(0)
                    var startX = 0f
                    segments.forEach { (count, color) ->
                        val segW = (usableWidth * count / dist.total.toFloat()).coerceAtLeast(8.dp.toPx())
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(startX, 0f),
                            size = Size(segW, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                        startX += segW + gap
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DistLegend("5", dist.count5, semantic.grade5Content)
                    DistLegend("4", dist.count4, semantic.grade4Content)
                    DistLegend("3", dist.count3, semantic.grade3Content)
                    DistLegend("2", dist.count2, semantic.grade2Content)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rounding threshold selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Порог:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                listOf(4.5f, 4.6f, 4.65f).forEach { value ->
                    val selected = kotlin.math.abs(state.roundingThreshold - value) < 0.01f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) semantic.liveAccent else colors.surface.copy(alpha = 0.4f))
                            .clickable { onSelectThreshold(value) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("threshold_${(value * 100).toInt()}"),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f", value),
                            style = TabularTimerStyle.copy(fontSize = 11.5.sp),
                            color = if (selected) semantic.onLiveAccent else colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DistLegend(label: String, count: Int, dotColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SubjectSummaryCard(
    subject: SubjectSummaryUi,
    index: Int,
    totalCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val shape = segmentedCardShape(index, totalCount, outerRadius = 26.dp, innerRadius = 6.dp)
    val (finalBg, finalFg) = gradeColors(subject.predictedFinal, semantic)

    Surface(
        shape = shape,
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag("subject_card_${subject.subject}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject.subject,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Взвеш. ${subject.weightedFormatted} • Сред. ${subject.arithmeticFormatted}",
                        style = TabularTimerStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.onSurfaceVariant,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(finalBg)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = subject.predictedFinal.toString(),
                        style = TabularGradeBadgeStyle.copy(fontSize = 17.sp),
                        color = finalFg,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Horizontal strip of weighted grade badges
            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                items(
                    items = subject.grades,
                    key = { it.id },
                    contentType = { "mini_grade" },
                ) { g ->
                    val (bg, fg) = gradeColors(g.value, semantic)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                append(g.value.toString())
                                if (g.weight > 1) {
                                    withStyle(
                                        SpanStyle(
                                            fontSize = 8.5.sp,
                                            baselineShift = BaselineShift.Superscript,
                                        ),
                                    ) { append(g.weight.toString()) }
                                }
                            },
                            style = TabularGradeBadgeStyle.copy(fontSize = 13.sp),
                            color = fg,
                        )
                    }
                }
            }

            // Hint line when close to next mark
            if (subject.nextTargetGrade != null && subject.fivesNeededW2ForNext != null && subject.fivesNeededW2ForNext in 1..4) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "До «${subject.nextTargetGrade}» осталось ${subject.fivesNeededW2ForNext}×5 (вес 2)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                )
            }
        }
    }
}

@Composable
private fun EmptyPeriodCard(
    periodLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Assessment,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "В периоде «$periodLabel» пока нет оценок",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Новые отметки появятся сразу после синхронизации с МЭШ",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
