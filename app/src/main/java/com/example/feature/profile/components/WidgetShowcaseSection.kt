package com.example.feature.profile.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.feature.widget.KlawdECompactWidgetReceiver
import com.example.feature.widget.KlawdEDayScheduleWidgetReceiver
import com.example.feature.widget.KlawdENextLessonWidgetReceiver
import com.example.feature.widget.KlawdEStatsDashboardWidgetReceiver
import com.example.feature.widget.KlawdEWidgetSnapshot
import com.example.feature.widget.KlawdEWidgetUpdater
import com.example.feature.widget.WidgetDataLoader
import com.example.feature.widget.WidgetLessonState
import com.example.feature.widget.WidgetStyle
import com.example.feature.widget.WidgetThemePrefs
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.TabularTimerStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Widget Studio inside ProfileScreen:
 * - Live theme switcher (Аврора / Кобальт / Призма / AMOLED) persisted & pushed to all 4 Glance widgets
 * - Real-data preview gallery for all 4 widgets with one-tap pinning
 */
@Composable
fun WidgetShowcaseSection(
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    var snapshot by remember { mutableStateOf<KlawdEWidgetSnapshot?>(null) }
    var activeStyle by remember { mutableStateOf(WidgetThemePrefs.getStyle(context)) }

    LaunchedEffect(Unit) {
        snapshot = withContext(Dispatchers.IO) {
            runCatching { WidgetDataLoader.load(context) }.getOrNull()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwissSectionHeader(
                kicker = "Студия виджетов",
                title = "На рабочий стол",
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            KlawdEWidgetUpdater.refreshAllWidgets(context)
                            snapshot = runCatching { WidgetDataLoader.load(context) }.getOrNull()
                        }
                        onMessage("Все 4 виджета обновлены")
                    }
                },
                modifier = Modifier.testTag("refresh_widgets_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Обновить виджеты",
                    tint = colors.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live Widget Theme Switcher
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(WidgetStyle.entries, key = { it.id }) { style ->
                val selected = style == activeStyle
                val accent = Color(style.accentHex)
                val bg by animateColorAsState(
                    targetValue = if (selected) accent.copy(alpha = 0.20f) else colors.surfaceContainer.copy(alpha = 0.9f),
                    label = "widgetStyleBg",
                )
                val shape = RoundedCornerShape(50)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(shape)
                        .background(bg)
                        .border(
                            width = 1.dp,
                            color = if (selected) accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f),
                            shape = shape,
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeStyle = style
                            WidgetThemePrefs.setStyle(context, style)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    KlawdEWidgetUpdater.refreshAllWidgets(context)
                                }
                                onMessage("Стиль виджетов: ${style.label}")
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("widget_style_${style.id}"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent),
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (selected) accent else colors.onSurface,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Gallery of all 4 real-data Glance widgets
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "widget_bento_4x2") {
                WidgetGalleryCard(
                    title = "Bento-дашборд",
                    sizeLabel = "4×2",
                    style = activeStyle,
                    onPinClick = {
                        requestPinWidget(
                            context = context,
                            receiverClass = KlawdEStatsDashboardWidgetReceiver::class.java,
                            widgetTitle = "KlawdE • Bento",
                            onMessage = onMessage,
                        )
                    },
                    testTag = "pin_widget_bento",
                ) {
                    BentoWidgetPreview(snapshot, activeStyle)
                }
            }

            item(key = "widget_live_4x2") {
                WidgetGalleryCard(
                    title = "Сейчас на уроке",
                    sizeLabel = "4×2",
                    style = activeStyle,
                    onPinClick = {
                        requestPinWidget(
                            context = context,
                            receiverClass = KlawdENextLessonWidgetReceiver::class.java,
                            widgetTitle = "KlawdE • Сейчас",
                            onMessage = onMessage,
                        )
                    },
                    testTag = "pin_widget_live",
                ) {
                    LiveWidgetPreview(snapshot, activeStyle)
                }
            }

            item(key = "widget_day_4x3") {
                WidgetGalleryCard(
                    title = "Расписание дня",
                    sizeLabel = "4×3",
                    style = activeStyle,
                    onPinClick = {
                        requestPinWidget(
                            context = context,
                            receiverClass = KlawdEDayScheduleWidgetReceiver::class.java,
                            widgetTitle = "KlawdE • День",
                            onMessage = onMessage,
                        )
                    },
                    testTag = "pin_widget_day",
                ) {
                    DayWidgetPreview(snapshot, activeStyle)
                }
            }

            item(key = "widget_compact_2x2") {
                WidgetGalleryCard(
                    title = "Мини • Таймер",
                    sizeLabel = "2×2",
                    style = activeStyle,
                    cardWidthDp = 204,
                    onPinClick = {
                        requestPinWidget(
                            context = context,
                            receiverClass = KlawdECompactWidgetReceiver::class.java,
                            widgetTitle = "KlawdE • Мини",
                            onMessage = onMessage,
                        )
                    },
                    testTag = "pin_widget_compact",
                ) {
                    CompactWidgetPreview(snapshot, activeStyle)
                }
            }
        }
    }
}

private fun requestPinWidget(
    context: Context,
    receiverClass: Class<*>,
    widgetTitle: String,
    onMessage: (String) -> Unit,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = AppWidgetManager.getInstance(context)
        if (manager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(context, receiverClass)
            val ok = manager.requestPinAppWidget(provider, null, null)
            if (ok) {
                onMessage("Подтвердите добавление «$widgetTitle» на рабочем столе")
            } else {
                onMessage("Добавьте «$widgetTitle» вручную: долгий тап по экрану → Виджеты")
            }
        } else {
            onMessage("Лаунчер не поддерживает быструю установку — добавьте «$widgetTitle» через меню виджетов")
        }
    } else {
        onMessage("Добавьте «$widgetTitle»: долгий тап по рабочему столу → Виджеты")
    }
}

@Composable
private fun WidgetGalleryCard(
    title: String,
    sizeLabel: String,
    style: WidgetStyle,
    onPinClick: () -> Unit,
    testTag: String,
    cardWidthDp: Int = 290,
    preview: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val accent = Color(style.accentHex)
    val shape = RoundedCornerShape(28.dp)

    Surface(
        shape = shape,
        color = colors.surfaceContainer.copy(alpha = 0.90f),
        modifier = Modifier
            .width(cardWidthDp.dp)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.16f), accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.03f)),
                ),
                shape = shape,
            ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerHighest)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = sizeLabel,
                        style = TabularTimerStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real artwork preview frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF06070C))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (style.drawableRes != null) {
                    LocalArtworkBackdrop(
                        resId = style.drawableRes,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x9906070D)),
                    )
                }
                preview()
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPinClick()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.copy(alpha = 0.18f),
                    contentColor = accent,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                    .testTag(testTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddToHomeScreen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Добавить на экран",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun BentoWidgetPreview(data: KlawdEWidgetSnapshot?, style: WidgetStyle) {
    val accent = Color(style.accentHex)
    val softBg = Color(style.softAccentBgHex)
    val isLive = data?.state == WidgetLessonState.LIVE
    val pct = data?.progressPercent ?: 0

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xCC0D101B))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                .padding(11.dp),
        ) {
            PreviewPill(
                text = if (isLive) "● LIVE" else data?.statusPill ?: "МЭШ",
                bg = if (isLive) softBg else Color(0xFF191D2C),
                fg = if (isLive) accent else Color(0xFFB3BAD0),
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = data?.remainingBig ?: "—",
                style = TabularTimerStyle.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLive) accent else Color.White,
                ),
                maxLines = 1,
            )
            Text(
                text = data?.shortSubject ?: "KlawdE",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = data?.room?.ifBlank { data.remainingUnit } ?: "Синхронизация",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFFB3BAD0),
                maxLines = 1,
            )
            if (isLive || data?.state == WidgetLessonState.BREAK) {
                Spacer(modifier = Modifier.height(6.dp))
                PreviewSegmentedBar(filled = ((pct / 100f) * 8).toInt(), total = 8, accent = accent)
            }
        }

        Column(
            modifier = Modifier
                .width(92.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(softBg)
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "СРЕДНИЙ",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFFD1D7E8),
                )
                Text(
                    text = "★ ${data?.avgGrade ?: "—"}",
                    style = TabularTimerStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent),
                    maxLines = 1,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xCC0D101B))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = data?.balanceText ?: "—",
                    style = TabularTimerStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White),
                    maxLines = 1,
                )
                Text(
                    text = data?.hwCounterText ?: "ДЗ",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color(0xFFB3BAD0),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LiveWidgetPreview(data: KlawdEWidgetSnapshot?, style: WidgetStyle) {
    val accent = Color(style.accentHex)
    val softBg = Color(style.softAccentBgHex)
    val isLive = data?.state == WidgetLessonState.LIVE
    val pct = data?.progressPercent ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PreviewPill(
                text = data?.statusPill ?: "МЭШ",
                bg = if (isLive) softBg else Color(0xCC0D101B),
                fg = if (isLive) accent else Color(0xFF9FB2FF),
            )
            Spacer(modifier = Modifier.weight(1f))
            PreviewPill(
                text = data?.hwCounterText ?: "ДЗ",
                bg = Color(0xCC0D101B),
                fg = Color(0xFFB3BAD0),
            )
            Spacer(modifier = Modifier.width(4.dp))
            PreviewPill(
                text = "★ ${data?.avgGrade ?: "—"}",
                bg = softBg,
                fg = accent,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data?.shortSubject ?: "Загрузка…",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = data?.roomAndTime ?: "Синхронизация с МЭШ",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB3BAD0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = data?.remainingBig ?: "—",
                    style = TabularTimerStyle.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isLive) accent else Color.White,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = data?.remainingUnit ?: "сегодня",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color(0xFF8C95AE),
                )
            }
        }

        if (isLive || data?.state == WidgetLessonState.BREAK) {
            Spacer(modifier = Modifier.height(8.dp))
            PreviewSegmentedBar(filled = ((pct / 100f) * 12).toInt(), total = 12, accent = accent)
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = data?.nextLessonLine ?: "Откройте KlawdE",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = Color(0xFFB3BAD0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DayWidgetPreview(data: KlawdEWidgetSnapshot?, style: WidgetStyle) {
    val accent = Color(style.accentHex)
    val softBg = Color(style.softAccentBgHex)
    val rows = data?.rows.orEmpty().take(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = (data?.dayHeader ?: "СЕГОДНЯ").uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = Color.White,
            )
            Spacer(modifier = Modifier.width(6.dp))
            PreviewPill(
                text = data?.lessonCountText ?: "—",
                bg = Color(0xCC0D101B),
                fg = Color(0xFFB3BAD0),
            )
            Spacer(modifier = Modifier.weight(1f))
            PreviewPill(
                text = "★ ${data?.avgGrade ?: "—"}",
                bg = softBg,
                fg = accent,
            )
        }

        if (rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = data?.subject ?: "Нет уроков на сегодня",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB3BAD0),
                    maxLines = 1,
                )
            }
        } else {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (row.isCurrent) softBg else Color(0xCC0D101B))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = row.startTime,
                            style = TabularTimerStyle.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (row.isCurrent) accent else Color(0xFFB3BAD0),
                            ),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = row.subject,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (row.isCurrent) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (row.isCurrent) accent else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = row.room,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color(0xFF9AA3BC),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = data?.hwCounterText ?: "ДЗ",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = if (data?.state == WidgetLessonState.LIVE) accent else Color(0xFFB3BAD0),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Москвёнок: ${data?.balanceText ?: "—"}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFFB3BAD0),
            )
        }
    }
}

@Composable
private fun CompactWidgetPreview(data: KlawdEWidgetSnapshot?, style: WidgetStyle) {
    val accent = Color(style.accentHex)
    val softBg = Color(style.softAccentBgHex)
    val isLive = data?.state == WidgetLessonState.LIVE
    val pct = data?.progressPercent ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
    ) {
        PreviewPill(
            text = when (data?.state) {
                WidgetLessonState.LIVE -> "LIVE"
                WidgetLessonState.BREAK -> "ПЕРЕМ."
                WidgetLessonState.UPCOMING -> "ДАЛЕЕ"
                WidgetLessonState.DONE -> "ИТОГ"
                else -> "МЭШ"
            },
            bg = if (isLive) softBg else Color(0xCC0D101B),
            fg = if (isLive) accent else Color(0xFFB3BAD0),
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = data?.remainingCompact ?: "—",
            style = TabularTimerStyle.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = if (isLive) accent else Color.White,
            ),
            maxLines = 1,
        )
        Text(
            text = data?.shortSubject ?: "KlawdE",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isLive || data?.state == WidgetLessonState.BREAK) {
            Spacer(modifier = Modifier.height(6.dp))
            PreviewSegmentedBar(
                filled = ((pct / 100f) * 7).toInt(),
                total = 7,
                accent = accent,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "★ ${data?.avgGrade ?: "—"}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = (data?.balanceText ?: "—").replace(" ", ""),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color(0xFFB3BAD0),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PreviewPill(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun PreviewSegmentedBar(filled: Int, total: Int, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (i in 0 until total) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i < filled) accent else Color(0x55FFFFFF)),
            )
        }
    }
}
