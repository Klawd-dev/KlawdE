package com.example.feature.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.notifications.KlawdENotifier
import com.example.feature.profile.components.AttendanceSheet
import com.example.feature.profile.components.EventsCenterSheet
import com.example.feature.profile.components.ManualTokenSheet
import com.example.feature.profile.components.MeshWebViewAuthSheet
import com.example.feature.profile.components.MoskvenokSheet
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.ThemePalette
import com.example.ui.theme.segmentedCardShape

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            KlawdENotifier.notifySyncUpdate(
                context = context,
                title = "Уведомления KlawdE включены",
                message = "Вы будете получать локальные сигналы о новых оценках и заменах",
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ProfileEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is ProfileEffect.ShareText -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, effect.title)
                        putExtra(Intent.EXTRA_TEXT, effect.payload)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, effect.title))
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
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "profile_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Профиль",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Аккаунты, кампус и оформление",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Active profile hero
            state.activeProfile?.let { profile ->
                item(key = "active_hero", contentType = "hero") {
                    ActiveProfileHeroCard(
                        profile = profile,
                        hasToken = state.hasStoredToken,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // Multi-profile switcher
            if (state.profiles.size > 1) {
                item(key = "profile_switcher", contentType = "switcher") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = state.profiles,
                            key = { it.id },
                            contentType = { "profile_chip" },
                        ) { p ->
                            ProfileSwitchChip(
                                profile = p,
                                onClick = { viewModel.onIntent(ProfileUiIntent.SwitchProfile(p.id)) },
                            )
                        }
                    }
                }
            }

            // Campus 2x2 quick action grid
            item(key = "campus_grid", contentType = "grid") {
                val insideToday = state.attendance.firstOrNull()?.isInsideNow == true
                val attendanceValue = when {
                    insideToday -> "В школе"
                    state.attendance.isNotEmpty() -> state.attendance.first().timeIn
                    state.isCampusLoading -> "Загрузка…"
                    else -> "Нет данных"
                }
                val menuValue = when {
                    state.canteenMenu.isNotEmpty() -> "${state.canteenMenu.size} поз."
                    state.isCampusLoading -> "Загрузка…"
                    else -> "—"
                }
                CampusQuickGrid(
                    balanceRub = state.activeProfile?.moskvenokBalanceRub ?: 0,
                    balanceLoaded = state.balanceLoadedFromServer,
                    attendanceValue = attendanceValue,
                    menuValue = menuValue,
                    unreadEvents = state.unreadEventsCount,
                    totalEvents = state.events.size,
                    onAttendance = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.ATTENDANCE)) },
                    onMoskvenok = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.MOSKVENOK)) },
                    onCanteen = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.CANTEEN)) },
                    onEvents = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.EVENTS)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Auth & Session section
            item(key = "auth_section", contentType = "section") {
                SectionTitle("Авторизация и данные", Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsActionRow(
                        index = 0,
                        count = 6,
                        icon = Icons.Rounded.Login,
                        title = "Вход через school.mos.ru",
                        subtitle = "WebView с проверкой домена *.mos.ru",
                        onClick = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.WEBVIEW_AUTH)) },
                        testTag = "auth_webview_row",
                    )
                    SettingsActionRow(
                        index = 1,
                        count = 6,
                        icon = Icons.Rounded.Key,
                        title = "Ручной ввод токена",
                        subtitle = if (state.hasStoredToken) "Токен сохранён в Android Keystore" else "Шифруется AES-256-GCM",
                        onClick = { viewModel.onIntent(ProfileUiIntent.OpenSheet(CampusSheetType.MANUAL_TOKEN)) },
                        testTag = "auth_manual_token_row",
                    )
                    SettingsActionRow(
                        index = 2,
                        count = 6,
                        icon = Icons.Rounded.Refresh,
                        title = "Обновить данные кампуса",
                        subtitle = if (state.isCampusLoading) "Запрашиваем school.mos.ru…" else "Москвёнок, питание, турникеты и события",
                        onClick = { viewModel.onIntent(ProfileUiIntent.RefreshCampus) },
                        testTag = "refresh_campus_row",
                    )
                    SettingsActionRow(
                        index = 3,
                        count = 6,
                        icon = Icons.Rounded.Notifications,
                        title = "Локальные уведомления",
                        subtitle = if (KlawdENotifier.hasPostPermission(context)) "Разрешены • фон WorkManager раз в 30 мин" else "Нажмите, чтобы разрешить (Android 13+)",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !KlawdENotifier.hasPostPermission(context)) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                KlawdENotifier.notifySyncUpdate(
                                    context = context,
                                    title = "Проверка уведомлений KlawdE",
                                    message = "Фоновая синхронизация работает каждые 30 минут",
                                )
                            }
                        },
                        testTag = "notifications_permission_row",
                    )
                    SettingsActionRow(
                        index = 4,
                        count = 6,
                        icon = Icons.Rounded.Backup,
                        title = "Экспорт настроек и отметок ДЗ",
                        subtitle = "Поделиться локальным JSON-бэкапом",
                        onClick = { viewModel.onIntent(ProfileUiIntent.ExportBackup) },
                        testTag = "export_backup_row",
                    )
                    SettingsActionRow(
                        index = 5,
                        count = 6,
                        icon = Icons.Rounded.Logout,
                        title = "Выйти из аккаунта",
                        subtitle = "Очистить токен из Keystore и локальный кэш",
                        onClick = { viewModel.onIntent(ProfileUiIntent.SignOut) },
                        testTag = "sign_out_row",
                    )
                }
            }

            // Appearance & Expressive Theme section
            item(key = "theme_section", contentType = "section") {
                SectionTitle("Оформление M3 Expressive", Modifier.padding(horizontal = 20.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsSwitchRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.Palette,
                        title = "AMOLED чёрный (#000000)",
                        subtitle = "Максимальный контраст и экономия батареи",
                        checked = state.amoledDark,
                        onCheckedChange = { viewModel.onIntent(ProfileUiIntent.SetAmoled(it)) },
                        testTag = "amoled_switch",
                    )
                    SettingsSwitchRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.Palette,
                        title = "Dynamic Color (Material You)",
                        subtitle = "Цвета системы на Android 12+",
                        checked = state.dynamicColor,
                        onCheckedChange = { viewModel.onIntent(ProfileUiIntent.SetDynamicColor(it)) },
                        testTag = "dynamic_color_switch",
                    )
                    Surface(
                        shape = segmentedCardShape(2, 3, 26.dp, 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = "Палитра акцентов",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ThemePalette.entries.forEach { pal ->
                                    val selected = pal == state.palette && !state.dynamicColor
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        label = "palBg",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(bg)
                                            .clickable { viewModel.onIntent(ProfileUiIntent.SetPalette(pal)) }
                                            .padding(vertical = 10.dp, horizontal = 6.dp)
                                            .testTag("palette_${pal.name.lowercase()}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = pal.displayName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Privacy footer
            item(key = "privacy_footer", contentType = "footer") {
                Text(
                    text = "KlawdE v1.0.0 • 0 трекеров, 0 аналитики • все данные на устройстве",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }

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

        // Modal sheets
        when (state.activeSheet) {
            CampusSheetType.ATTENDANCE -> AttendanceSheet(
                items = state.attendance,
                isLoading = state.isCampusLoading,
                statusNote = state.campusStatusNote,
                onRefresh = { viewModel.onIntent(ProfileUiIntent.RefreshCampus) },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.MOSKVENOK -> MoskvenokSheet(
                balanceRub = state.activeProfile?.moskvenokBalanceRub ?: 0,
                balanceLoaded = state.balanceLoadedFromServer,
                transactions = state.transactions,
                menu = state.canteenMenu,
                initialTab = 0,
                isLoading = state.isCampusLoading,
                statusNote = state.campusStatusNote,
                onRefresh = { viewModel.onIntent(ProfileUiIntent.RefreshCampus) },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.CANTEEN -> MoskvenokSheet(
                balanceRub = state.activeProfile?.moskvenokBalanceRub ?: 0,
                balanceLoaded = state.balanceLoadedFromServer,
                transactions = state.transactions,
                menu = state.canteenMenu,
                initialTab = 1,
                isLoading = state.isCampusLoading,
                statusNote = state.campusStatusNote,
                onRefresh = { viewModel.onIntent(ProfileUiIntent.RefreshCampus) },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.EVENTS -> EventsCenterSheet(
                events = state.events,
                isLoading = state.isCampusLoading,
                statusNote = state.campusStatusNote,
                onRefresh = { viewModel.onIntent(ProfileUiIntent.RefreshCampus) },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.MANUAL_TOKEN -> ManualTokenSheet(
                draft = state.tokenInputDraft,
                onDraftChange = { viewModel.onIntent(ProfileUiIntent.UpdateTokenDraft(it)) },
                onSave = { viewModel.onIntent(ProfileUiIntent.SaveManualToken) },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.WEBVIEW_AUTH -> MeshWebViewAuthSheet(
                onTokenCaptured = { viewModel.onIntent(ProfileUiIntent.OnWebViewTokenCaptured(it)) },
                onSessionCaptured = { token, cookies ->
                    viewModel.onIntent(ProfileUiIntent.OnWebViewTokenCaptured(token, cookies))
                },
                onDismiss = { viewModel.onIntent(ProfileUiIntent.DismissSheet) },
            )
            CampusSheetType.NONE -> Unit
        }
    }
}

@Composable
private fun ActiveProfileHeroCard(
    profile: ProfileCardUi,
    hasToken: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(
                brush = Brush.linearGradient(
                    listOf(colors.primaryContainer, colors.surfaceContainerHigh),
                ),
            )
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(semantic.liveAccent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = profile.shortName.take(1),
                    style = MaterialTheme.typography.headlineLarge,
                    color = semantic.onLiveAccent,
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.fullName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = profile.className,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer,
                )
                Text(
                    text = profile.schoolName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip("МЭШ ОНЛАЙН", semantic.liveAccent.copy(alpha = 0.2f), semantic.liveAccent)
                    StatusChip(
                        if (hasToken) "Keystore ✓" else "Без токена",
                        colors.surface.copy(alpha = 0.45f),
                        colors.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
private fun ProfileSwitchChip(
    profile: ProfileCardUi,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = if (profile.isActive) colors.primaryContainer else colors.surfaceContainer,
        modifier = Modifier
            .clip(shape)
            .then(
                if (profile.isActive) Modifier.border(1.dp, colors.primary.copy(alpha = 0.6f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick)
            .testTag("switch_profile_${profile.id}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = "${profile.shortName} • ${profile.roleLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = if (profile.isActive) colors.onPrimaryContainer else colors.onSurface,
            )
            Text(
                text = "${profile.className.substringBefore(" •")} • ★ ${profile.averageGradeFormatted}",
                style = TabularTimerStyle.copy(color = colors.onSurfaceVariant),
            )
        }
    }
}

@Composable
private fun CampusQuickGrid(
    balanceRub: Int,
    balanceLoaded: Boolean,
    attendanceValue: String,
    menuValue: String,
    unreadEvents: Int,
    totalEvents: Int,
    onAttendance: () -> Unit,
    onMoskvenok: () -> Unit,
    onCanteen: () -> Unit,
    onEvents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickTile(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Москвёнок",
                value = if (balanceLoaded) "$balanceRub ₽" else "—",
                onClick = onMoskvenok,
                testTag = "tile_moskvenok",
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                icon = Icons.Rounded.Badge,
                title = "Посещаемость",
                value = attendanceValue,
                onClick = onAttendance,
                testTag = "tile_attendance",
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickTile(
                icon = Icons.Rounded.Restaurant,
                title = "Меню питания",
                value = menuValue,
                onClick = onCanteen,
                testTag = "tile_canteen",
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                icon = Icons.Rounded.Notifications,
                title = "События",
                value = when {
                    unreadEvents > 0 -> "$unreadEvents новых"
                    totalEvents > 0 -> "$totalEvents всего"
                    else -> "Нет новых"
                },
                onClick = onEvents,
                testTag = "tile_events",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun SettingsActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = MaterialTheme.colorScheme
    val shape = segmentedCardShape(index, count, 26.dp, 6.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val colors = MaterialTheme.colorScheme
    val shape = segmentedCardShape(index, count, 26.dp, 6.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
