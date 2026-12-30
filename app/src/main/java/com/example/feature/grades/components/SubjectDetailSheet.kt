package com.example.feature.grades.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.feature.grades.SimulatedGrade
import com.example.feature.grades.SubjectSummaryUi
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularGradeBadgeStyle
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectDetailBottomSheet(
    subject: SubjectSummaryUi,
    selectedWeight: Int,
    simulatedGrades: List<SimulatedGrade>,
    simulatedWeightedFormatted: String,
    simulatedFinal: Int,
    simulatedGoalHint: String?,
    onSelectWeight: (Int) -> Unit,
    onAddSimGrade: (Int) -> Unit,
    onRemoveSimGrade: (Int) -> Unit,
    onResetSim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        modifier = Modifier.testTag("subject_detail_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject.subject,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onSurface,
                    )
                    Text(
                        text = "Средний ${subject.arithmeticFormatted} • Взвеш. ${subject.weightedFormatted}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                // Live simulated final mark badge
                val (finalBg, finalFg) = gradeColors(simulatedFinal, semantic)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = finalBg,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (simulatedFinal > 0) simulatedFinal.toString() else "—",
                            style = MaterialTheme.typography.headlineLarge,
                            color = finalFg,
                        )
                        Text(
                            text = simulatedWeightedFormatted,
                            style = TabularTimerStyle.copy(fontSize = 11.5.sp),
                            color = finalFg.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Target hint pill
            simulatedGoalHint?.let { hint ->
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Interactive "What-If" Calculator Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Калькулятор «что будет, если»",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                        )
                        if (simulatedGrades.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResetSim()
                                },
                                modifier = Modifier.testTag("sim_reset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Сбросить")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Weight selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Вес:",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        listOf(1, 2, 3).forEach { w ->
                            val selected = w == selectedWeight
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.primary else colors.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectWeight(w)
                                    }
                                    .testTag("sim_weight_$w"),
                            ) {
                                Text(
                                    text = "×$w",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.onPrimary else colors.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Grade add buttons 5 / 4 / 3 / 2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5, 4, 3, 2).forEach { mark ->
                            val (bg, fg) = gradeColors(mark, semantic)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAddSimGrade(mark)
                                    }
                                    .testTag("sim_add_$mark"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+$mark",
                                        style = TabularGradeBadgeStyle,
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }

                    if (simulatedGrades.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            simulatedGrades.forEach { sim ->
                                val (bg, fg) = gradeColors(sim.value, semantic)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(bg)
                                        .clickable { onRemoveSimGrade(sim.id) }
                                        .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                ) {
                                    Text(
                                        text = buildAnnotatedString {
                                            append(sim.value.toString())
                                            if (sim.weight > 1) {
                                                withStyle(
                                                    SpanStyle(
                                                        fontSize = 9.sp,
                                                        baselineShift = BaselineShift.Superscript,
                                                    ),
                                                ) { append(sim.weight.toString()) }
                                            }
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg,
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Убрать оценку",
                                        tint = fg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "История оценок • ${subject.grades.size}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                subject.grades.forEachIndexed { index, g ->
                    val (bg, fg) = gradeColors(g.value, semantic)
                    Surface(
                        shape = segmentedCardShape(index, subject.grades.size, outerRadius = 22.dp, innerRadius = 6.dp),
                        color = colors.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        append(g.value.toString())
                                        if (g.weight > 1) {
                                            withStyle(
                                                SpanStyle(
                                                    fontSize = 9.sp,
                                                    baselineShift = BaselineShift.Superscript,
                                                ),
                                            ) { append(g.weight.toString()) }
                                        }
                                    },
                                    style = TabularGradeBadgeStyle,
                                    color = fg,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = g.workType,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = "${g.dateFormatted} • вес ×${g.weight}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                                if (!g.teacherComment.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = g.teacherComment,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primary,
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

fun gradeColors(
    value: Int,
    semantic: com.example.ui.theme.SemanticGradeColors,
) = when (value) {
    5 -> semantic.grade5Container to semantic.grade5Content
    4 -> semantic.grade4Container to semantic.grade4Content
    3 -> semantic.grade3Container to semantic.grade3Content
    else -> semantic.grade2Container to semantic.grade2Content
}
