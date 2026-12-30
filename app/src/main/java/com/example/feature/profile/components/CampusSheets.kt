package com.example.feature.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.mock.AttendanceEventUi
import com.example.data.mock.EventKind
import com.example.data.mock.MealItemUi
import com.example.data.mock.MoskvenokTxUi
import com.example.data.mock.SchoolEventUi
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceSheet(
    items: List<AttendanceEventUi>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Посещаемость", style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
            Text("Журнал турникетов школы", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEachIndexed { idx, row ->
                    Surface(
                        shape = segmentedCardShape(idx, items.size, 22.dp, 6.dp),
                        color = colors.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(row.dateLabel, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                    if (row.isInsideNow) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(semantic.grade5Container)
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            Text("В школе", style = MaterialTheme.typography.labelSmall, color = semantic.grade5Content)
                                        }
                                    }
                                }
                                Text(row.checkpoint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Вход ${row.timeIn}",
                                    style = TabularTimerStyle,
                                    color = semantic.grade5Content,
                                )
                                Text(
                                    text = row.timeOut?.let { "Выход $it" } ?: "Выход —",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoskvenokSheet(
    balanceRub: Int,
    transactions: List<MoskvenokTxUi>,
    menu: List<MealItemUi>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    var tabIndex by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Карта «Москвёнок»",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$balanceRub ₽",
                        style = MaterialTheme.typography.displayMedium,
                        color = colors.onPrimaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tab toggle: Траты / Меню питания
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf("История трат", "Меню питания").forEachIndexed { idx, label ->
                        val selected = idx == tabIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) colors.primary else colors.surfaceContainerHigh)
                                .clickable { tabIndex = idx }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (tabIndex == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    transactions.forEachIndexed { idx, tx ->
                        val isTopUp = tx.amountRub > 0
                        Surface(
                            shape = segmentedCardShape(idx, transactions.size, 22.dp, 6.dp),
                            color = colors.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                    Text("${tx.dateLabel}, ${tx.timeLabel}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                Text(
                                    text = if (isTopUp) "+${tx.amountRub} ₽" else "${tx.amountRub} ₽",
                                    style = TabularTimerStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (isTopUp) semantic.grade5Content else colors.onSurface,
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    menu.forEachIndexed { idx, meal ->
                        Surface(
                            shape = segmentedCardShape(idx, menu.size, 22.dp, 6.dp),
                            color = colors.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restaurant,
                                        contentDescription = null,
                                        tint = colors.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(meal.category, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                                    Text(meal.title, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                                    Text("${meal.caloriesKcal} ккал", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Text(
                                    text = "${meal.priceRub} ₽",
                                    style = TabularTimerStyle,
                                    color = colors.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsCenterSheet(
    events: List<SchoolEventUi>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("Центр событий", style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
            Text("Новые оценки, замены и уведомления", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                events.forEachIndexed { idx, ev ->
                    val icon = when (ev.kind) {
                        EventKind.GRADE -> Icons.Rounded.Assessment
                        EventKind.SCHEDULE -> Icons.Rounded.CalendarToday
                        EventKind.HOMEWORK -> Icons.Rounded.MenuBook
                        EventKind.ATTENDANCE -> Icons.Rounded.Badge
                    }
                    Surface(
                        shape = segmentedCardShape(idx, events.size, 22.dp, 6.dp),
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
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (ev.isUnread) semantic.liveAccent.copy(alpha = 0.2f) else colors.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (ev.isUnread) semantic.liveAccent else colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            Text(ev.timeAgo, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
