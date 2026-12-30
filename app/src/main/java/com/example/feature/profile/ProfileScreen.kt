package com.example.feature.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.notifications.KlawdENotifier
import com.example.feature.profile.components.AttendanceSheet
import com.example.feature.profile.components.EventsCenterSheet
import com.example.feature.profile.components.ManualTokenSheet
import com.example.feature.profile.components.MeshWebViewAuthSheet
import com.example.feature.profile.components.MoskvenokLiveBrowserSheet
import com.example.feature.pass.MoskvenokQrTopButton
import com.example.feature.profile.components.MoskvenokSheet
import com.example.feature.profile.components.WidgetShowcaseSection
import com.example.ui.components.EditorialIconOrb
import com.example.ui.components.KlawdEAmbientBackdrop
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.components.SwissSectionHeader
import kotlinx.coroutines.launch
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import com.example.ui.theme.ThemePalette
import com.example.ui.theme.segmentedCardShape

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenQrPass: () -> Unit = {},
    onLongClickQrPass: () -> Unit = onOpenQrPass,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val context = LocalContext.current
    var liveBrowserCredentials by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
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

    LaunchedEffect(state.activeSheet) {
        if (state.activeSheet == CampusSheetType.LIVE_SYNC_BROWSER) {
            liveBrowserCredentials = runCatching { viewModel.getAuthCredentials() }.getOrDefault(null to null)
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

    KlawdEAmbientBackdrop(
        accentTop = Color(0xFF3B66FF),
        modifier = modifier,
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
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
                    MoskvenokQrTopButton(
                        onClick = onOpenQrPass,
                        onLongClick = onLongClickQrPass,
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
                val menuDaysCount = remember(state.canteenMenu) {
                    state.canteenMenu.map { it.dateIso }.filter { it.isNotBlank() }.distinct().size
                }
                val menuValue = when {
                    state.canteenMenu.isNotEmpty() && menuDaysCount > 1 ->
                        "$menuDaysCount дн. • ${state.canteenMenu.size} бл."
                    state.canteenMenu.isNotEmpty() -> "${state.canteenMenu.size} блюд"
                    state.isCampusLoading -> "Загрузка…"
                    else -> "Открыть"
                }
                CampusQuickGrid(
                    balanceRub = state.activeProfile?.moskvenokBalanceRub ?: 0,
                    balanceLoaded = state.balanceLoadedFromServer,
                    isCampusLoading = state.isCampusLoading,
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

            // Home-screen Bento widgets carousel with one-tap pinning
            item(key = "widgets_showcase", contentType = "widgets") {
                WidgetShowcaseSection(
                    onMessage = { msg ->
                        snackbarScope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                )
            }

            // Auth & Session section
            item(key = "auth_section", contentType = "section") {
                SwissSectionHeader(
                    kicker = "Сессия",
                    title = "Авторизация и данные",
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                SwissSectionHeader(
                    kicker = "Стиль",
                    title = "Оформление",
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                onOpenQrPass = {
                    viewModel.onIntent(ProfileUiIntent.DismissSheet)
                    onOpenQrPass()
                },
                onOpenLiveBrowser = {
                    viewModel.onIntent(ProfileUiIntent.OpenLiveBrowser(CampusSheetType.MOSKVENOK))
                },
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
                onOpenQrPass = {
                    viewModel.onIntent(ProfileUiIntent.DismissSheet)
                    onOpenQrPass()
                },
                onOpenLiveBrowser = {
                    viewModel.onIntent(ProfileUiIntent.OpenLiveBrowser(CampusSheetType.CANTEEN))
                },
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
            CampusSheetType.LIVE_SYNC_BROWSER -> MoskvenokLiveBrowserSheet(
                profileId = state.activeProfile?.id.orEmpty(),
                authToken = liveBrowserCredentials.first,
                rawCookies = liveBrowserCredentials.second,
                onCaptured = { bal, tx, menu ->
                    viewModel.onIntent(ProfileUiIntent.OnLiveBrowserCaptured(bal, tx, menu))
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
    val semantic = LocalGradeColors.current

    val heroShape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(heroShape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.26f),
                        semantic.liveAccent.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.04f),
                    ),
                ),
                shape = heroShape,
            ),
    ) {
        LocalArtworkBackdrop(
            resId = R.drawable.img_grades_cobalt_wave_1798625733516,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF06080E).copy(alpha = 0.72f),
                            Color(0xFF06080E).copy(alpha = 0.28f),
                        ),
                    ),
                ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(semantic.liveAccent)
                    .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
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
                    color = Color(0xFFF3F4FA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = profile.className,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD5DBEC),
                )
                Text(
                    text = profile.schoolName,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9EA5BA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip("★ ${profile.averageGradeFormatted}", semantic.liveAccent.copy(alpha = 0.24f), semantic.liveAccent)
                    StatusChip(
                        if (hasToken) "Keystore ✓" else "Без токена",
                        Color.White.copy(alpha = 0.14f),
                        Color(0xFFF3F4FA),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = TabularTimerStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = fg,
        )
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
                else Modifier.border(1.dp, Color.White.copy(alpha = 0.06f), shape),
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
    isCampusLoading: Boolean,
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
    val semantic = LocalGradeColors.current
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Москвёнок",
                subtitle = "Карта и траты",
                value = when {
                    balanceLoaded -> "$balanceRub ₽"
                    isCampusLoading -> "Загрузка…"
                    else -> "Нет данных"
                },
                accent = semantic.liveAccent,
                onClick = onMoskvenok,
                testTag = "tile_moskvenok",
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                icon = Icons.Rounded.Badge,
                title = "Посещаемость",
                subtitle = "Турникеты",
                value = attendanceValue,
                accent = colors.primary,
                onClick = onAttendance,
                testTag = "tile_attendance",
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(
                icon = Icons.Rounded.Restaurant,
                title = "Столовая",
                subtitle = "Меню по дням",
                value = menuValue,
                accent = Color(0xFFFFC857),
                onClick = onCanteen,
                testTag = "tile_canteen",
                modifier = Modifier.weight(1f),
            )
            QuickTile(
                icon = Icons.Rounded.Notifications,
                title = "События",
                subtitle = "Лента МЭШ",
                value = when {
                    unreadEvents > 0 -> "$unreadEvents новых"
                    totalEvents > 0 -> "$totalEvents всего"
                    else -> "Нет новых"
                },
                accent = Color(0xFFA78BFA),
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
    subtitle: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(26.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainer.copy(alpha = 0.92f),
        modifier = modifier
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.05f),
                    ),
                ),
                shape = shape,
            )
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EditorialIconOrb(
                    icon = icon,
                    tint = accent,
                    size = 38.dp,
                    iconSize = 19.dp,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = TabularTimerStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            .border(1.dp, Color.White.copy(alpha = 0.04f), shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorialIconOrb(
                icon = icon,
                tint = colors.primary,
                size = 36.dp,
                iconSize = 18.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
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
