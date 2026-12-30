package com.example.feature.schedule.components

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.time.DateUtil
import com.example.feature.schedule.BellSlotUi
import com.example.ui.components.EditorialIconOrb
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BellScheduleSheet(
    slots: List<BellSlotUi>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    val nowMinutes = remember { DateUtil.currentSecondsOfDay() / 60 }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A0C14),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        modifier = Modifier.testTag("bell_schedule_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                EditorialIconOrb(
                    icon = Icons.Rounded.NotificationsActive,
                    tint = semantic.liveAccent,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "РАСПИСАНИЕ",
                        style = TabularTimerStyle.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
                        color = colors.primary,
                    )
                    Text(
                        text = stringResource(R.string.bell_schedule_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "Стандартный учебный день • 45 мин",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                slots.forEachIndexed { index, slot ->
                    val rangeParts = slot.timeRangeFormatted.split("–", "-")
                    val startMin = parseHhMm(rangeParts.getOrNull(0))
                    val endMin = parseHhMm(rangeParts.getOrNull(1))
                    val isNow = startMin != null && endMin != null && nowMinutes in startMin until endMin
                    val isPast = endMin != null && nowMinutes >= endMin
                    val shape = segmentedCardShape(index, slots.size, outerRadius = 24.dp, innerRadius = 6.dp)

                    Surface(
                        shape = shape,
                        color = if (isNow) Color(0xFF1A2604) else colors.surfaceContainer.copy(alpha = if (isPast) 0.55f else 0.90f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                brush = if (isNow) {
                                    Brush.horizontalGradient(
                                        listOf(semantic.liveAccent.copy(alpha = 0.72f), colors.primary.copy(alpha = 0.28f)),
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.02f)),
                                    )
                                },
                                shape = shape,
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isNow) semantic.liveAccent else colors.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = slot.orderNumber.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isNow) semantic.onLiveAccent else colors.primary,
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${slot.orderNumber}-й урок",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isNow) semantic.liveAccent else colors.onSurface,
                                    )
                                    if (isNow) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(semantic.liveAccent.copy(alpha = 0.20f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "СЕЙЧАС",
                                                style = TabularTimerStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                color = semantic.liveAccent,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = slot.breakCaption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = slot.timeRangeFormatted,
                                    style = TabularTimerStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (isNow) semantic.liveAccent else colors.onSurface,
                                )
                                if (isNow && endMin != null) {
                                    Text(
                                        text = "ещё ${(endMin - nowMinutes).coerceAtLeast(1)} мин",
                                        style = TabularTimerStyle.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.72f),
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

private fun parseHhMm(raw: String?): Int? {
    val clean = raw?.trim() ?: return null
    val parts = clean.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
    return h * 60 + m
}
