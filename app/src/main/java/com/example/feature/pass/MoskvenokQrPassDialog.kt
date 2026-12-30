package com.example.feature.pass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.CampusSnapshot
import com.example.data.local.ProfileEntity
import com.example.data.repository.ScheduleRepository
import com.example.ui.components.EditorialIconOrb
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.theme.LocalGradeColors
import com.example.ui.theme.TabularTimerStyle
import kotlinx.coroutines.launch

object MoskvenokMyIdBridge {
    const val MY_ID_PACKAGE = "ru.mos.myid"
    private const val MY_ID_INFO_URL = "https://www.mos.ru/pgu/ru/app/dit/077201/"
    private const val MOSKVENOK_CABINET_URL = "https://www.mos.ru/pgu/ru/application/mosobr/newispp/"

    fun isMyIdInstalled(context: Context): Boolean =
        runCatching {
            context.packageManager.getLaunchIntentForPackage(MY_ID_PACKAGE) != null
        }.getOrDefault(false)

    /**
     * Launches the official «Мой id» app where DIT Moscow generates the live rotating Moskvenok QR code.
     * Returns true if «Мой id» was opened directly; false if fallback store/portal page was opened.
     */
    fun launchMyId(context: Context): Boolean {
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(MY_ID_PACKAGE)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                true
            } else {
                val marketOk = runCatching {
                    val marketIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=$MY_ID_PACKAGE"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(marketIntent)
                    true
                }.getOrDefault(false)
                if (!marketOk) {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(MY_ID_INFO_URL))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                false
            }
        }.getOrDefault(false)
    }

    fun openMoskvenokCabinet(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(MOSKVENOK_CABINET_URL))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/**
 * Glowing top-right Moskvenok Pass / QR button matching Liquid Obsidian × Swiss Editorial.
 * - Single tap: opens the Pass Hub OR launches «Мой id» directly if instant-launch is enabled.
 * - Long press: always opens the Pass Hub (live entry status, balance, instant-launch switch).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoskvenokQrTopButton(
    onClick: () -> Unit,
    onLongClick: () -> Unit = onClick,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        semantic.liveAccent.copy(alpha = 0.24f),
                        Color(0xFF141822).copy(alpha = 0.92f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        semantic.liveAccent.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.14f),
                    ),
                ),
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = semantic.liveAccent),
                role = Role.Button,
                onClickLabel = stringResource(R.string.cd_open_qr_pass),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .testTag("moskvenok_qr_top_button"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.QrCode2,
            contentDescription = stringResource(R.string.cd_open_qr_pass),
            tint = semantic.liveAccent,
            modifier = Modifier.size(21.dp),
        )
    }
}

/**
 * Fullscreen Liquid Obsidian Moskvenok Pass Hub:
 * - Fetches live turnstile entry/exit status, balance, and latest Moskvenok transactions.
 * - Explains clearly why a static screenshot cannot replace rotating «Мой id» codes.
 * - Provides 1-tap bridge into «Мой id» + optional Instant-Launch switch for zero-friction entry.
 */
@Composable
fun MoskvenokQrPassDialog(
    profile: ProfileEntity?,
    scheduleRepository: ScheduleRepository,
    preferences: AppPreferences,
    instantLaunchEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current

    val myIdInstalled = remember(context) { MoskvenokMyIdBridge.isMyIdInstalled(context) }
    var campus by remember { mutableStateOf(CampusSnapshot()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var showLiveBrowser by remember { mutableStateOf(false) }
    var liveCredentials by remember { mutableStateOf<Pair<String?, String?>>(null to null) }

    val cachedCampus by remember(profile?.id) {
        val pid = profile?.id
        if (!pid.isNullOrBlank()) {
            scheduleRepository.observeCampusSnapshot(pid)
        } else {
            kotlinx.coroutines.flow.flowOf(CampusSnapshot())
        }
    }.collectAsState(initial = CampusSnapshot())

    LaunchedEffect(profile?.id, refreshNonce) {
        val pid = profile?.id
        if (!pid.isNullOrBlank() && pid != ScheduleRepository.PLACEHOLDER_PROFILE_ID) {
            isLoading = true
            runCatching {
                campus = scheduleRepository.fetchCampusData(pid)
            }
            isLoading = false
        }
    }

    LaunchedEffect(showLiveBrowser) {
        if (showLiveBrowser) {
            liveCredentials = runCatching { scheduleRepository.getAuthCredentials() }.getOrDefault(null to null)
        }
    }

    // Keep brightness crisp when displaying pass card / balance at school entrance
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val prevBrightness = window?.attributes?.screenBrightness
        window?.let { w ->
            w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            w.attributes = w.attributes.apply { screenBrightness = 0.95f }
        }
        onDispose {
            window?.let { w ->
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                w.attributes = w.attributes.apply {
                    screenBrightness = prevBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    val effectiveCampus = CampusSnapshot(
        balanceRub = cachedCampus.balanceRub ?: campus.balanceRub,
        attendance = cachedCampus.attendance.ifEmpty { campus.attendance },
        transactions = cachedCampus.transactions.ifEmpty { campus.transactions },
        canteenMenu = cachedCampus.canteenMenu.ifEmpty { campus.canteenMenu },
        events = cachedCampus.events.ifEmpty { campus.events },
        statusNote = cachedCampus.statusNote ?: campus.statusNote,
    )
    val latestVisit = effectiveCampus.attendance.firstOrNull()
    val billingSynced by remember(profile?.id) {
        val pid = profile?.id
        if (!pid.isNullOrBlank()) {
            scheduleRepository.observeBillingSynced(pid)
        } else {
            kotlinx.coroutines.flow.flowOf(false)
        }
    }.collectAsState(initial = false)
    val hasConfirmedBalance = effectiveCampus.balanceRub != null || billingSynced || (profile?.moskvenokBalanceRub ?: 0) != 0
    val effectiveBalance = effectiveCampus.balanceRub ?: profile?.moskvenokBalanceRub ?: 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05060B)),
        ) {
            LocalArtworkBackdrop(
                resId = R.drawable.img_widget_aurora_lime_1798625734691,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF05060B).copy(alpha = 0.62f),
                                Color(0xFF05060B).copy(alpha = 0.90f),
                                Color(0xFF040509).copy(alpha = 0.98f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EditorialIconOrb(
                        icon = Icons.Rounded.Contactless,
                        tint = semantic.liveAccent,
                        size = 42.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.qr_pass_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = if (myIdInstalled) "Мост с «Мой id» готов" else "Статус кампуса и проход",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.liveAccent.copy(alpha = 0.90f),
                        )
                    }
                    IconButton(
                        onClick = { refreshNonce++ },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f)),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = semantic.liveAccent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Обновить данные прохода",
                                tint = Color.White,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .testTag("qr_pass_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_sheet),
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Virtual Moskvenok Black Card with Live Turnstile Status
                val cardShape = RoundedCornerShape(30.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(Color(0xFF07090F))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    semantic.liveAccent.copy(alpha = 0.48f),
                                    Color.White.copy(alpha = 0.08f),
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
                                    listOf(
                                        Color(0xFF06070C).copy(alpha = 0.68f),
                                        Color(0xFF06070C).copy(alpha = 0.24f),
                                    ),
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
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (latestVisit?.isInsideNow == true) {
                                    semantic.liveAccent.copy(alpha = 0.20f)
                                } else {
                                    Color.White.copy(alpha = 0.10f)
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (latestVisit?.isInsideNow == true) Icons.Rounded.Login else Icons.Rounded.Logout,
                                        contentDescription = null,
                                        tint = if (latestVisit?.isInsideNow == true) semantic.liveAccent else Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = when {
                                            latestVisit == null -> "Нет отметок"
                                            latestVisit.isInsideNow -> "В школе с ${latestVisit.timeIn}"
                                            !latestVisit.timeOut.isNullOrBlank() -> "Вышел в ${latestVisit.timeOut}"
                                            else -> "Вход ${latestVisit.timeIn}"
                                        },
                                        style = TabularTimerStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (latestVisit?.isInsideNow == true) semantic.liveAccent else Color.White.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = profile?.fullName ?: "Аккаунт МЭШ",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(
                                profile?.className?.takeIf { it.isNotBlank() },
                                profile?.schoolName?.takeIf { it.isNotBlank() },
                            ).joinToString(" • ").ifBlank { "school.mos.ru" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isLoading) { refreshNonce++ },
                            ) {
                                Text(
                                    text = "Баланс питания",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.62f),
                                )
                                when {
                                    hasConfirmedBalance -> Text(
                                        text = "$effectiveBalance ₽",
                                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
                                        color = Color.White,
                                    )
                                    isLoading -> Text(
                                        text = "Обновляем…",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                    else -> {
                                        Text(
                                            text = "Нет данных",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White.copy(alpha = 0.88f),
                                        )
                                        Text(
                                            text = effectiveCampus.statusNote ?: "Нажмите, чтобы запросить баланс заново",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.56f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            latestVisit?.checkpoint?.takeIf { it.isNotBlank() }?.let { gate ->
                                Text(
                                    text = gate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.62f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Honest Dynamic-QR explanation card
                val infoShape = RoundedCornerShape(22.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(infoShape)
                        .background(Color(0xFF0E121C).copy(alpha = 0.90f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), infoShape)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    EditorialIconOrb(
                        icon = Icons.Rounded.Lock,
                        tint = colors.primary,
                        size = 36.dp,
                        iconSize = 17.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Динамический QR защищён ДИТ Москвы",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Код для турникета постоянно меняется и выпускается только сервером «Мой id» — статичная картинка на турникете не сработает. Открой живой QR в 1 тап прямо отсюда:",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Giant Lime CTA -> launch Мой id
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val launched = MoskvenokMyIdBridge.launchMyId(context)
                        if (!launched) {
                            feedbackBanner = "Приложение «Мой id» не установлено — открыта страница загрузки"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.liveAccent,
                        contentColor = Color(0xFF090B07),
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("qr_open_myid_button"),
                ) {
                    Icon(
                        imageVector = if (myIdInstalled) Icons.Rounded.QrCode2 else Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (myIdInstalled) {
                            stringResource(R.string.qr_pass_open_myid)
                        } else {
                            stringResource(R.string.qr_pass_install_myid)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }

                feedbackBanner?.let { note ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.liveAccent,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Instant 1-tap launch Switch Card
                val switchShape = RoundedCornerShape(22.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(switchShape)
                        .background(Color(0xFF0E121C).copy(alpha = 0.88f))
                        .border(
                            1.dp,
                            if (instantLaunchEnabled) semantic.liveAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                            switchShape,
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                preferences.setInstantLaunchMyId(!instantLaunchEnabled)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("qr_instant_launch_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EditorialIconOrb(
                        icon = Icons.Rounded.Bolt,
                        tint = if (instantLaunchEnabled) semantic.liveAccent else Color.White.copy(alpha = 0.72f),
                        size = 38.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Сразу открывать «Мой id»",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = "Нажатие на QR сверху сразу откроет «Мой id». Долгое нажатие — эта карточка.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                    Switch(
                        checked = instantLaunchEnabled,
                        onCheckedChange = { checked ->
                            scope.launch { preferences.setInstantLaunchMyId(checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF090B07),
                            checkedTrackColor = semantic.liveAccent,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Secondary actions: Live Web Sync on school.mos.ru + Moskvenok cabinet shortcut
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primary.copy(alpha = 0.16f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(1.dp, colors.primary.copy(alpha = 0.40f), RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showLiveBrowser = true }
                            .testTag("qr_live_web_sync_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Синхр. school.mos.ru",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { MoskvenokMyIdBridge.openMoskvenokCabinet(context) }
                            .testTag("qr_open_mos_cabinet_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Кабинет mos.ru",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Latest attendance + transactions + canteen preview when loaded
                if (effectiveCampus.attendance.isNotEmpty() || effectiveCampus.transactions.isNotEmpty() || effectiveCampus.canteenMenu.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "ПОСЛЕДНИЕ СОБЫТИЯ КАМПУСА",
                        style = TabularTimerStyle.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                        color = Color.White.copy(alpha = 0.56f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    effectiveCampus.attendance.take(2).forEach { visit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0E121C))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${visit.dateLabel} • ${visit.checkpoint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(visit.timeIn)
                                    if (!visit.timeOut.isNullOrBlank()) append(" – ${visit.timeOut}")
                                },
                                style = TabularTimerStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = semantic.liveAccent,
                            )
                        }
                    }

                    effectiveCampus.transactions.take(2).forEach { tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0E121C))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${tx.title} • ${tx.dateLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sign = if (tx.amountRub > 0) "+" else ""
                            Text(
                                text = "$sign${tx.amountRub} ₽",
                                style = TabularTimerStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = if (tx.amountRub > 0) semantic.grade5Content else Color.White,
                            )
                        }
                    }

                    effectiveCampus.canteenMenu.take(2).forEach { meal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF0E121C))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${meal.category} • ${meal.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (meal.priceRub > 0) {
                                Text(
                                    text = "${meal.priceRub} ₽",
                                    style = TabularTimerStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFFFC857),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showLiveBrowser && profile != null) {
        com.example.feature.profile.components.MoskvenokLiveBrowserSheet(
            profileId = profile.id,
            authToken = liveCredentials.first,
            rawCookies = liveCredentials.second,
            onCaptured = { bal, tx, menu ->
                showLiveBrowser = false
                scope.launch {
                    scheduleRepository.applyLiveWebCapture(profile.id, bal, tx, menu)
                    feedbackBanner = buildString {
                        append("Синхронизировано")
                        if (bal != null) append(" • баланс $bal ₽")
                        if (menu.isNotEmpty()) append(" • меню: ${menu.size} бл.")
                    }
                }
            },
            onDismiss = { showLiveBrowser = false },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
