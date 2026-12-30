package com.example.feature.profile.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.time.DateUtil
import com.example.data.local.AttendanceEventUi
import com.example.data.local.EventKind
import com.example.data.local.MealItemUi
import com.example.data.local.MoskvenokTxUi
import com.example.data.local.SchoolEventUi
import com.example.ui.components.EditorialIconOrb
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.segmentedCardShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceSheet(
    items: List<AttendanceEventUi>,
    isLoading: Boolean,
    statusNote: String?,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A0C14),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ТУРНИКЕТЫ МЭШ",
                        style = TabularTimerStyle.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                        color = colors.primary,
                    )
                    Text("Посещаемость", style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                    Text("Журнал входов и выходов за 14 дней", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = colors.primary)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading && items.isEmpty() -> SheetLoadingBox("Загружаем отметки турникетов…")
                items.isEmpty() -> SheetEmptyBox(
                    title = "Нет записей о входах и выходах",
                    subtitle = statusNote ?: "school.mos.ru не вернул проходов за последние 14 дней",
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items.forEachIndexed { idx, row ->
                        Surface(
                            shape = segmentedCardShape(idx, items.size, 22.dp, 6.dp),
                            color = colors.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (row.isInsideNow) semantic.grade5Content.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.05f),
                                    shape = segmentedCardShape(idx, items.size, 22.dp, 6.dp),
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoskvenokSheet(
    balanceRub: Int,
    balanceLoaded: Boolean,
    transactions: List<MoskvenokTxUi>,
    menu: List<MealItemUi>,
    initialTab: Int = 0,
    isLoading: Boolean,
    statusNote: String?,
    onRefresh: () -> Unit,
    onOpenQrPass: (() -> Unit)? = null,
    onOpenLiveBrowser: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    var tabIndex by remember(initialTab) { mutableIntStateOf(initialTab) }

    val todayIso = remember { DateUtil.todayIso() }
    val tomorrowIso = remember(todayIso) { DateUtil.addDays(todayIso, 1) }

    val groupedByDate = remember(menu, todayIso) {
        val grouped = menu.groupBy { it.dateIso.ifBlank { todayIso } }
        grouped.entries
            .sortedBy { it.key }
            .associate { it.key to it.value }
    }
    val dateKeys = remember(groupedByDate) { groupedByDate.keys.toList() }
    var selectedDateFilter by remember { mutableStateOf("AUTO") }
    LaunchedEffect(dateKeys) {
        if (selectedDateFilter == "AUTO" || (selectedDateFilter != "ALL" && selectedDateFilter !in dateKeys)) {
            selectedDateFilter = when {
                todayIso in dateKeys -> todayIso
                dateKeys.isNotEmpty() -> dateKeys.first()
                else -> "ALL"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A0C14),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            // Luxury virtual Moskvenok Black Card
            val cardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(Color(0xFF06070C))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                semantic.liveAccent.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.06f),
                            ),
                        ),
                        shape = cardShape,
                    ),
            ) {
                LocalArtworkBackdrop(
                    resId = R.drawable.img_widget_aurora_lime_1798625734691,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF06070C).copy(alpha = 0.68f), Color(0xFF06070C).copy(alpha = 0.20f)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "МОСКВЁНОК • BLACK",
                            style = TabularTimerStyle.copy(fontSize = 10.sp, letterSpacing = 1.5.sp),
                            color = semantic.liveAccent,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Contactless,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Баланс питания",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                            when {
                                balanceLoaded -> Text(
                                    text = "$balanceRub ₽",
                                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                                    color = Color.White,
                                )
                                isLoading -> Text(
                                    text = "Загрузка…",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                else -> {
                                    Text(
                                        text = "Нет данных",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White.copy(alpha = 0.88f),
                                    )
                                    statusNote?.let { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.56f),
                                            maxLines = 2,
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onRefresh) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = semantic.liveAccent,
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Обновить данные",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "KlawdE × МЭШ",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                            modifier = Modifier.weight(1f),
                        )
                        if (onOpenLiveBrowser != null && (!balanceLoaded || menu.isEmpty())) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenLiveBrowser)
                                    .testTag("moskvenok_live_browser_chip"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Language,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "school.mos.ru",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                        if (onOpenQrPass != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semantic.liveAccent.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, semantic.liveAccent.copy(alpha = 0.55f), RoundedCornerShape(50))
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenQrPass)
                                    .testTag("moskvenok_card_qr_button"),
                            ) {
                                Text(
                                    text = "QR-проход",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.liveAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tab toggle: История трат / Меню по дням
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50)),
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf("История трат", "Меню по дням").forEachIndexed { idx, label ->
                        val selected = idx == tabIndex
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) colors.primary else Color.Transparent,
                            label = "moskvenokTabBg",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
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
                when {
                    isLoading && transactions.isEmpty() -> SheetLoadingBox("Загружаем историю операций…")
                    transactions.isEmpty() -> SheetEmptyBox(
                        title = "Операции не найдены",
                        subtitle = statusNote ?: "За последние 30 дней school.mos.ru не вернул транзакций",
                        actionLabel = if (!balanceLoaded && onOpenLiveBrowser != null) "Открыть school.mos.ru" else null,
                        onAction = onOpenLiveBrowser,
                    )
                    else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        transactions.forEachIndexed { idx, tx ->
                            val isTopUp = tx.amountRub > 0
                            Surface(
                                shape = segmentedCardShape(idx, transactions.size, 22.dp, 6.dp),
                                color = colors.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.04f), segmentedCardShape(idx, transactions.size, 22.dp, 6.dp)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                        Text(
                                            "${tx.dateLabel}, ${tx.timeLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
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
                }
            } else {
                when {
                    isLoading && menu.isEmpty() -> SheetLoadingBox("Загружаем меню столовой по дням…")
                    menu.isEmpty() -> SheetEmptyBox(
                        title = "Меню столовой не загрузилось",
                        subtitle = statusNote ?: "Нажмите кнопку ниже — откроем school.mos.ru/nutrition и автоматически заберём меню по дням и баланс",
                        actionLabel = if (onOpenLiveBrowser != null) "Открыть меню school.mos.ru" else null,
                        onAction = onOpenLiveBrowser,
                    )
                    else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Summary row + quick site sync
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "СТОЛОВАЯ • ${dateKeys.size} ДН. • ${menu.size} БЛ.",
                                style = TabularTimerStyle.copy(fontSize = 10.sp, letterSpacing = 1.1.sp),
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (onOpenLiveBrowser != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = colors.surfaceContainerHigh,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onOpenLiveBrowser),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInBrowser,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Синхр. сайт",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        // Horizontal day selector strip
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(dateKeys, key = { it }) { dateKey ->
                                val selected = selectedDateFilter == dateKey
                                val count = groupedByDate[dateKey]?.size ?: 0
                                val label = when (dateKey) {
                                    todayIso -> "Сегодня • ${DateUtil.dayNumber(dateKey)}"
                                    tomorrowIso -> "Завтра • ${DateUtil.dayNumber(dateKey)}"
                                    else -> "${DateUtil.shortWeekday(dateKey)} • ${DateUtil.shortDateHeader(dateKey)}"
                                }
                                DayMenuChip(
                                    label = "$label ($count)",
                                    selected = selected,
                                    onClick = { selectedDateFilter = dateKey },
                                )
                            }
                            if (dateKeys.size > 1) {
                                item(key = "ALL_DAYS") {
                                    DayMenuChip(
                                        label = "Все дни (${menu.size})",
                                        selected = selectedDateFilter == "ALL",
                                        onClick = { selectedDateFilter = "ALL" },
                                    )
                                }
                            }
                        }

                        val visibleDayEntries = if (selectedDateFilter == "ALL") {
                            groupedByDate.entries.toList()
                        } else {
                            groupedByDate[selectedDateFilter]?.let { listOf(java.util.AbstractMap.SimpleEntry(selectedDateFilter, it)) }
                                ?: groupedByDate.entries.toList()
                        }

                        visibleDayEntries.forEach { (dateKey, dayMeals) ->
                            val dayHeading = when (dateKey) {
                                todayIso -> "Сегодня • ${DateUtil.fullWeekdayAndDate(dateKey)}"
                                tomorrowIso -> "Завтра • ${DateUtil.fullWeekdayAndDate(dateKey)}"
                                else -> DateUtil.fullWeekdayAndDate(dateKey)
                            }
                            if (selectedDateFilter == "ALL" || visibleDayEntries.size > 1) {
                                Text(
                                    text = dayHeading,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.liveAccent,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }

                            val byCategory = dayMeals.groupBy { it.category.ifBlank { "Меню дня" } }
                            byCategory.forEach { (category, dishes) ->
                                CanteenCategoryBlock(
                                    category = category,
                                    dishes = dishes,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayMenuChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) semantic.liveAccent else colors.surfaceContainerHigh,
        label = "dayMenuChipBg",
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) semantic.liveAccent else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) semantic.onLiveAccent else colors.onSurface,
        )
    }
}

@Composable
private fun CanteenCategoryBlock(
    category: String,
    dishes: List<MealItemUi>,
) {
    val colors = MaterialTheme.colorScheme
    val catLower = category.lowercase()
    val catIcon = when {
        catLower.contains("завтрак") -> Icons.Rounded.FreeBreakfast
        catLower.contains("обед") -> Icons.Rounded.LunchDining
        catLower.contains("буфет") -> Icons.Rounded.BakeryDining
        catLower.contains("полдник") || catLower.contains("ужин") -> Icons.Rounded.LocalCafe
        else -> Icons.Rounded.Restaurant
    }
    val catTint = when {
        catLower.contains("завтрак") -> Color(0xFFFFC857)
        catLower.contains("обед") -> LocalGradeColors.current.liveAccent
        catLower.contains("буфет") -> Color(0xFF9FB2FF)
        else -> colors.primary
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        ) {
            Icon(
                imageVector = catIcon,
                contentDescription = null,
                tint = catTint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = category.uppercase(),
                style = TabularTimerStyle.copy(fontSize = 10.5.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold),
                color = catTint,
            )
        }

        dishes.forEachIndexed { idx, meal ->
            val shape = segmentedCardShape(idx, dishes.size, 22.dp, 6.dp)
            Surface(
                shape = shape,
                color = colors.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.05f), shape),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meal.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (meal.weightLabel.isNotBlank() || meal.caloriesKcal > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (meal.weightLabel.isNotBlank()) {
                                    Text(
                                        text = meal.weightLabel,
                                        style = TabularTimerStyle.copy(fontSize = 11.sp),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                if (meal.caloriesKcal > 0) {
                                    Text(
                                        text = "${meal.caloriesKcal} ккал",
                                        style = TabularTimerStyle.copy(fontSize = 11.sp),
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (meal.priceRub > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceContainerHighest)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${meal.priceRub} ₽",
                                style = TabularTimerStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                color = colors.onSurface,
                            )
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
    isLoading: Boolean,
    statusNote: String?,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A0C14),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Центр событий", style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                    Text("Оценки, замены и уведомления МЭШ", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = colors.primary)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading && events.isEmpty() -> SheetLoadingBox("Загружаем уведомления МЭШ…")
                events.isEmpty() -> SheetEmptyBox(
                    title = "Новых событий нет",
                    subtitle = statusNote ?: "school.mos.ru не вернул активных уведомлений",
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                if (ev.timeAgo.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(ev.timeAgo, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
private fun SheetLoadingBox(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SheetEmptyBox(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.liveAccent,
                        contentColor = semantic.onLiveAccent,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
