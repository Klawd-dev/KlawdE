package com.example.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.MeshApiConfig
import com.example.feature.profile.components.ManualTokenSheet
import com.example.feature.profile.components.MeshWebViewAuthSheet
import com.example.ui.components.LocalArtworkBackdrop
import com.example.ui.theme.LocalGradeColors
import kotlinx.coroutines.launch

@Composable
fun AuthGateScreen(
    onTokenCaptured: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSessionCaptured: ((token: String, cookies: String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val semantic = LocalGradeColors.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showWebViewSheet by remember { mutableStateOf(false) }
    var showTokenSheet by remember { mutableStateOf(false) }
    var tokenDraft by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07080D)),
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
                            Color(0xFF06070C).copy(alpha = 0.28f),
                            Color(0xFF06070C).copy(alpha = 0.72f),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            // Brand emblem
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .border(
                        width = 1.dp,
                        color = colors.outlineVariant.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(30.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.klawde_icon_fg_1798620732720),
                    contentDescription = "Логотип KlawdE",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "KlawdE",
                style = MaterialTheme.typography.displayLarge,
                color = colors.onBackground,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Войдите в свой аккаунт МЭШ (school.mos.ru), чтобы загрузить реальное расписание, оценки и домашние задания.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Trust pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrustChip(Icons.Rounded.Lock, "Keystore", colors.surfaceContainerHigh, colors.onSurface)
                TrustChip(Icons.Rounded.Shield, "0 трекеров", colors.surfaceContainerHigh, colors.onSurface)
                TrustChip(Icons.Rounded.OfflineBolt, "Офлайн", colors.surfaceContainerHigh, colors.onSurface)
            }

            if (!MeshApiConfig.isRemoteConfigured) {
                Spacer(modifier = Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = semantic.substitutedContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "После входа потребуется заполнить маршруты API в MeshApiConfig.kt для загрузки данных с school.mos.ru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.substitutedContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1.2f))

            // Primary Login Button
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showWebViewSheet = true
                },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.liveAccent,
                    contentColor = semantic.onLiveAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("auth_gate_login_webview"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Login,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Войти через school.mos.ru",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Secondary Manual Token Button
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainerHigh,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showTokenSheet = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("auth_gate_manual_token"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Ввести токен вручную",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.inverseSurface,
                contentColor = colors.inverseOnSurface,
            )
        }

        if (showWebViewSheet) {
            MeshWebViewAuthSheet(
                onTokenCaptured = { token ->
                    showWebViewSheet = false
                    onTokenCaptured(token)
                },
                onSessionCaptured = { token, cookies ->
                    showWebViewSheet = false
                    if (onSessionCaptured != null) {
                        onSessionCaptured(token, cookies)
                    } else {
                        onTokenCaptured(token)
                    }
                },
                onDismiss = { showWebViewSheet = false },
            )
        }

        if (showTokenSheet) {
            ManualTokenSheet(
                draft = tokenDraft,
                onDraftChange = { tokenDraft = it },
                onSave = {
                    val cleaned = tokenDraft.trim()
                    if (cleaned.length < 10) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Токен слишком короткий")
                        }
                    } else {
                        showTokenSheet = false
                        tokenDraft = ""
                        onTokenCaptured(cleaned)
                    }
                },
                onDismiss = { showTokenSheet = false },
            )
        }
    }
}

@Composable
private fun TrustChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}
