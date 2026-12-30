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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.feature.schedule.components.BellScheduleSheet
import com.example.feature.schedule.components.LiveLessonHeroCard
import com.example.feature.schedule.components.SegmentedLessonCard
import com.example.ui.theme.KlawdEMotion
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import kotlinx.coroutines.launch

@Composable
fun TodayScheduleScreen(
    viewModel: ScheduleViewModel,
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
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

            // Section Title
            if (state.lessons.isNotEmpty()) {
                item(key = "section_title", contentType = "section_title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Уроки • ${state.lessons.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "обновлено ${state.lastSyncTimeFormatted}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Segmented Grouped Lesson Cards
                itemsIndexed(
                    items = state.lessons,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "lesson_card" },
                ) { index, lesson ->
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
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = if (index == state.lessons.lastIndex) 0.dp else 4.dp),
                    )
                }
            } else {
                // Rest day / empty state
                item(key = "empty_day", contentType = "empty") {
                    RestDayEmptyState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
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
private fun RestDayEmptyState(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = colors.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.no_lessons_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.no_lessons_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
