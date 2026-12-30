package com.example.feature.schedule

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.feature.pass.MoskvenokQrTopButton
import com.example.feature.schedule.components.BellScheduleSheet
import com.example.feature.schedule.components.LiveLessonHeroCard
import com.example.feature.schedule.components.SegmentedLessonCard
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.components.EditorialIconOrb
import com.example.ui.components.KlawdEAmbientBackdrop
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.components.SpecularGlassCard
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import kotlinx.coroutines.launch

@Composable
fun TodayScheduleScreen(
    viewModel: ScheduleViewModel,
    onOpenQrPass: () -> Unit = {},
    onLongClickQrPass: () -> Unit = onOpenQrPass,
    onOpenMoskvenok: () -> Unit = {},
    onOpenCanteen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ScheduleEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is ScheduleEffect.CopyToClipboard -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Домашнее задание", effect.text))
                }
            }
        }
    }

    KlawdEAmbientBackdrop(
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = 112.dp, // Clearance for floating dock + nav bar
            ),
        ) {
            // Top Expressive Header
            item(key = "header", contentType = "header") {
                ScheduleHeader(
                    state = state,
                    onJumpToToday = { viewModel.onIntent(ScheduleUiIntent.JumpToToday) },
                    onOpenBells = { viewModel.onIntent(ScheduleUiIntent.SetBellSheetVisible(true)) },
                    onRefresh = { viewModel.onIntent(ScheduleUiIntent.Refresh) },
                    onOpenQrPass = onOpenQrPass,
                    onLongClickQrPass = onLongClickQrPass,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }

            // Week Calendar Strip
            item(key = "week_strip", contentType = "week_strip") {
                WeekStripBar(
                    days = state.weekDays,
                    onSelectDate = { viewModel.onIntent(ScheduleUiIntent.SelectDate(it)) },
                    onShiftWeek = { viewModel.onIntent(ScheduleUiIntent.ShiftWeek(it)) },
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                )
            }

            // Offline notice if fallback active
            if (state.offlineBannerMessage != null) {
                item(key = "offline_banner", contentType = "banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Text(
                            text = state.offlineBannerMessage ?: stringResource(R.string.offline_saved_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // Live Lesson Hero Card
            state.liveHero?.let { hero ->
                item(key = "live_hero", contentType = "live_hero") {
                    LiveLessonHeroCard(
                        hero = hero,
                        onClick = {
                            viewModel.onIntent(ScheduleUiIntent.ToggleLessonExpanded(hero.lessonId))
                            val targetIdx = state.lessons.indexOfFirst { it.id == hero.lessonId }
                            if (targetIdx >= 0) {
                                scope.launch {
                                    // Scroll offset accounting for header + strip + hero + section title
                                    listState.animateScrollToItem(index = targetIdx + 4)
                                }
                            }
                        },
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 18.dp),
                    )
                }
            }

            // Bento quick stats strip (real day span + HW progress)
            if (state.lessons.isNotEmpty()) {
                item(key = "bento_stats", contentType = "bento_stats") {
                    BentoDayStatsStrip(
                        lessonsCount = state.lessons.size,
                        timeSpan = state.dayTimeSpanLabel,
                        hwDone = state.dayHomeworkDone,
                        hwTotal = state.dayHomeworkTotal,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp),
                    )
                }
            }

            // Bento Campus Quick Strip (Moskvenok Balance + Daily Canteen Menu)
            item(key = "campus_quick_strip", contentType = "campus_quick") {
                CampusBentoQuickRow(
                    balanceRub = state.campusBalanceRub,
                    balanceLoaded = state.campusBalanceLoaded,
                    menuCount = state.campusMenuCount,
                    menuDaysCount = state.campusMenuDaysCount,
                    onOpenMoskvenok = onOpenMoskvenok,
                    onOpenCanteen = onOpenCanteen,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                )
            }

            if (state.lessons.isNotEmpty()) {
                item(key = "section_title", contentType = "section_title") {
                    SwissSectionHeader(
                        kicker = "Таймлайн",
                        title = if (state.isTodaySelected) "Уроки сегодня" else "Расписание",
                        trailing = "${state.lessons.size} ур. • ${state.lastSyncTimeFormatted}",
                        modifier = Modifier
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 12.dp),
                    )
                }

                // Segmented Grouped Lesson Cards with break micro-dividers
                itemsIndexed(
                    items = state.lessons,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "lesson_card" },
                ) { index, lesson ->
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        SegmentedLessonCard(
                            lesson = lesson,
                            index = index,
                            totalCount = state.lessons.size,
                            onToggleExpand = {
                                viewModel.onIntent(ScheduleUiIntent.ToggleLessonExpanded(lesson.id))
                            },
                            onToggleHomeworkDone = { hwId, done ->
                                viewModel.onIntent(ScheduleUiIntent.ToggleHomeworkDone(hwId, done))
                            },
                            onCopyHomework = { text ->
                                viewModel.onIntent(ScheduleUiIntent.CopyHomeworkText(text))
                            },
                        )
                        val nextLesson = state.lessons.getOrNull(index + 1)
                        val breakMinutes = if (nextLesson != null) nextLesson.startMinutes - lesson.endMinutes else 0
                        if (breakMinutes in 10..45) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp, horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(0.8.dp)
                                        .background(Color.White.copy(alpha = 0.07f)),
                                )
                                Text(
                                    text = "ПЕРЕМЕНА • $breakMinutes МИН",
                                    style = TabularTimerStyle.copy(fontSize = 9.5.sp, letterSpacing = 1.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(0.8.dp)
                                        .background(Color.White.copy(alpha = 0.07f)),
                                )
                            }
                        } else if (index != state.lessons.lastIndex) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
            } else {
                // Rest day / empty state
                item(key = "empty_day", contentType = "empty") {
                    RestDayEmptyState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                }
            }
        }

        // Snackbar positioned above floating dock
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }

        if (state.showBellSheet) {
            BellScheduleSheet(
                slots = state.bellSlots,
                onDismiss = { viewModel.onIntent(ScheduleUiIntent.SetBellSheetVisible(false)) },
            )
        }
    }
}

@Composable
private fun ScheduleHeader(
    state: ScheduleUiState,
    onJumpToToday: () -> Unit,
    onOpenBells: () -> Unit,
    onRefresh: () -> Unit,
    onOpenQrPass: () -> Unit,
    onLongClickQrPass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current

    val refreshRotation by if (state.isSyncing) {
        val transition = rememberInfiniteTransition(label = "syncSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spinAngle",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Brand + profile pill
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.testTag("profile_badge_pill"),
            ) {
                Text(
                    text = "KlawdE • ${state.classLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            if (!state.isTodaySelected) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = semantic.liveAccent.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, semantic.liveAccent.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .clickable(onClick = onJumpToToday)
                        .testTag("jump_today_pill"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = null,
                            tint = semantic.liveAccent,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "К сегодня",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.liveAccent,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Average grade badge (tabular)
            Surface(
                shape = RoundedCornerShape(50),
                color = semantic.grade5Container,
            ) {
                Text(
                    text = "★ ${state.averageGradeFormatted}",
                    style = TabularTimerStyle.copy(fontWeight = FontWeight.Bold),
                    color = semantic.grade5Content,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            MoskvenokQrTopButton(
                onClick = onOpenQrPass,
                onLongClick = onLongClickQrPass,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onJumpToToday),
            ) {
                Text(
                    text = state.headerTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.onBackground,
                )
                Text(
                    text = state.headerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenBells()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .testTag("bell_schedule_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = stringResource(R.string.cd_bell_schedule),
                    tint = colors.onSurface,
                    modifier = Modifier.size(21.dp),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefresh()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .testTag("refresh_schedule_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh_schedule),
                    tint = colors.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(refreshRotation),
                )
            }
        }
    }
}

@Composable
private fun WeekStripBar(
    days: List<DayChipUi>,
    onSelectDate: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    val capsuleShape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(capsuleShape)
            .background(colors.surfaceContainer.copy(alpha = 0.80f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.03f)),
                ),
                shape = capsuleShape,
            )
            .padding(horizontal = 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShiftWeek(-1)
            },
            modifier = Modifier.testTag("prev_week_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Предыдущая неделя",
                tint = colors.onSurfaceVariant,
            )
        }

        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(
                items = days,
                key = { it.dateIso },
                contentType = { "day_chip" },
            ) { chip ->
                DayPill(
                    chip = chip,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDate(chip.dateIso)
                    },
                )
            }
        }

        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShiftWeek(1)
            },
            modifier = Modifier.testTag("next_week_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Следующая неделя",
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DayPill(
    chip: DayChipUi,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val bgColor by animateColorAsState(
        targetValue = when {
            chip.isSelected -> colors.primary
            chip.isToday -> colors.surfaceContainerHighest
            else -> colors.surfaceContainer
        },
        label = "dayBg",
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            chip.isSelected -> colors.onPrimary
            chip.isWeekend -> colors.onSurfaceVariant.copy(alpha = 0.7f)
            else -> colors.onSurface
        },
        label = "dayFg",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (chip.isSelected) 22.dp else 16.dp,
        animationSpec = KlawdEMotion.AccentDp,
        label = "dayCorner",
    )

    Column(
        modifier = Modifier
            .width(48.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag("day_chip_${chip.weekdayShort}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = chip.weekdayShort,
            style = MaterialTheme.typography.labelSmall,
            color = fgColor.copy(alpha = if (chip.isSelected) 0.9f else 0.75f),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = chip.dayNumber,
            style = TabularTimerStyle.copy(fontWeight = FontWeight.Bold),
            color = fgColor,
        )
        Spacer(modifier = Modifier.height(4.dp))
        AnimatedVisibility(
            visible = chip.isToday,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (chip.isSelected) colors.onPrimary else colors.secondary),
            )
        }
        if (!chip.isToday) {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}

@Composable
private fun BentoDayStatsStrip(
    lessonsCount: Int,
    timeSpan: String,
    hwDone: Int,
    hwTotal: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val hwFraction = if (hwTotal == 0) 1f else (hwDone.toFloat() / hwTotal.toFloat()).coerceIn(0f, 1f)
    val hwAccent = if (hwTotal > 0 && hwDone == hwTotal) semantic.grade5Content else semantic.liveAccent

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SpecularGlassCard(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorialIconOrb(
                        icon = Icons.Rounded.Schedule,
                        tint = colors.primary,
                        size = 32.dp,
                        iconSize = 16.dp,
                    )
                    Text(
                        text = "ГРАФИК",
                        style = TabularTimerStyle.copy(fontSize = 10.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = timeSpan,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "$lessonsCount ур. по расписанию",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val bars = lessonsCount.coerceIn(1, 8)
                    for (i in 0 until bars) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(colors.primary.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        }
        SpecularGlassCard(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            highlightColor = if (hwTotal > 0 && hwDone == hwTotal) semantic.grade5Content.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorialIconOrb(
                        icon = if (hwTotal == 0 || hwDone == hwTotal) Icons.Rounded.AutoAwesome else Icons.Rounded.TaskAlt,
                        tint = hwAccent,
                        size = 32.dp,
                        iconSize = 16.dp,
                    )
                    Text(
                        text = "ЗАДАНИЯ",
                        style = TabularTimerStyle.copy(fontSize = 10.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (hwTotal == 0) "Чисто!" else "$hwDone из $hwTotal",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (hwTotal > 0 && hwDone == hwTotal) semantic.grade5Content else colors.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = if (hwTotal == 0) "На сегодня ДЗ нет" else "Осталось: ${(hwTotal - hwDone).coerceAtLeast(0)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hwFraction)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(hwAccent),
                    )
                }
            }
        }
    }
}

@Composable
private fun CampusBentoQuickRow(
    balanceRub: Int,
    balanceLoaded: Boolean,
    menuCount: Int,
    menuDaysCount: Int,
    onOpenMoskvenok: () -> Unit,
    onOpenCanteen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val canteenAmber = Color(0xFFFFC857)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SpecularGlassCard(
            shape = RoundedCornerShape(22.dp),
            highlightColor = semantic.liveAccent.copy(alpha = 0.28f),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMoskvenok()
                }
                .testTag("today_moskvenok_card"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditorialIconOrb(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    tint = semantic.liveAccent,
                    size = 34.dp,
                    iconSize = 17.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "МОСКВЁНОК",
                        style = TabularTimerStyle.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = if (balanceLoaded) "$balanceRub ₽" else "Проверить",
                        style = TabularTimerStyle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                        color = if (balanceLoaded) semantic.liveAccent else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        SpecularGlassCard(
            shape = RoundedCornerShape(22.dp),
            highlightColor = canteenAmber.copy(alpha = 0.28f),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenCanteen()
                }
                .testTag("today_canteen_card"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditorialIconOrb(
                    icon = Icons.Rounded.Restaurant,
                    tint = canteenAmber,
                    size = 34.dp,
                    iconSize = 17.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "СТОЛОВАЯ",
                        style = TabularTimerStyle.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                        color = colors.onSurfaceVariant,
                    )
                    val canteenLabel = when {
                        menuCount > 0 && menuDaysCount > 1 -> "$menuDaysCount дн. • $menuCount бл."
                        menuCount > 0 -> "$menuCount блюд"
                        else -> "Меню по дням"
                    }
                    Text(
                        text = canteenLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = if (menuCount > 0) canteenAmber else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RestDayEmptyState(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF07080D))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)),
                ),
                shape = shape,
            ),
    ) {
        LocalArtworkBackdrop(
            resId = R.drawable.img_homework_prism_1798625733551,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.no_lessons_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.no_lessons_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
