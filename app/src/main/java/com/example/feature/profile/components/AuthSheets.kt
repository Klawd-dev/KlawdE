package com.example.feature.profile.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.MeshApiConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTokenSheet(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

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
            Text(
                text = "Ручной ввод токена",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Для отладки и ручной сессии. Значение шифруется через Android Keystore (AES-256-GCM) и хранится только локально.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                minLines = 3,
                maxLines = 5,
                placeholder = { Text("Вставьте Auth-Token / Bearer JWT...") },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_token_input"),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("manual_token_save"),
                ) {
                    Text("Сохранить в Keystore")
                }
            }
        }
    }
}

private val ALLOWED_AUTH_SUFFIXES = listOf(
    "mos.ru",
    "gosuslugi.ru",
    "emias.info",
    "yandex.ru",
    "yandex.net",
    "yastatic.net",
)

private fun isAllowedAuthHost(host: String): Boolean {
    val clean = host.lowercase()
    return ALLOWED_AUTH_SUFFIXES.any { suffix ->
        clean == suffix || clean.endsWith(".$suffix")
    }
}

/**
 * Full-screen WebView authorization dialog for school.mos.ru / login.mos.ru / ESIA (Gosuslugi).
 *
 * Key fixes over an embedded BottomSheet WebView:
 * - Full-screen Dialog prevents BottomSheet swipe gestures from hijacking page scrolling.
 * - Allows ESIA/Gosuslugi/captcha redirect chain instead of silently blocking to a blank page.
 * - Enables third-party cookies & DOM storage required by OAuth/SAML SSO between login.mos.ru and school.mos.ru.
 * - Strips the WebView "; wv" token from User-Agent to prevent blank responses from strict SSO portals.
 * - Shows live loading progress bar, Back/Reload controls, error banner, and Open-in-Browser fallback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MeshWebViewAuthSheet(
    onTokenCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
    onSessionCaptured: ((token: String, cookies: String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var currentHost by remember { mutableStateOf("school.mos.ru") }
    var canGoBack by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var tokenCaptured by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding(),
        ) {
            // Top bar with Back / Domain / Reload / Browser / Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLow)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) {
                            wv.goBack()
                        } else {
                            onDismiss()
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (canGoBack) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                        contentDescription = if (canGoBack) "Назад" else "Закрыть",
                        tint = colors.onSurface,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = "Вход в МЭШ",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = currentHost,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = {
                        errorMessage = null
                        webViewRef?.reload()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Обновить страницу",
                        tint = colors.onSurface,
                    )
                }

                IconButton(
                    onClick = {
                        runCatching {
                            val target = webViewRef?.url ?: MeshApiConfig.BASE_URL
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = "Открыть в браузере",
                        tint = colors.onSurface,
                    )
                }

                if (canGoBack) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = colors.secondary,
                    trackColor = colors.surfaceContainerHighest,
                )
            }

            // Error / diagnostic banner instead of silent blank page
            errorMessage?.let { msg ->
                Surface(
                    color = colors.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                errorMessage = null
                                webViewRef?.reload()
                            },
                        ) {
                            Text("Повторить", color = colors.onErrorContainer)
                        }
                    }
                }
            }

            // Full-height WebView
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color.White),
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(android.graphics.Color.WHITE)

                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                cacheMode = WebSettings.LOAD_DEFAULT
                                allowFileAccess = false
                                allowContentAccess = false
                                // Remove "; wv" marker so login.mos.ru / ESIA renders full web flow cleanly
                                userAgentString = userAgentString
                                    .replace("; wv", "")
                                    .replace(Regex("Version/\\d+\\.\\d+\\s+"), "")
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    if (scheme != "http" && scheme != "https") {
                                        // Gracefully hand off external app intents (e.g. Gosuslugi app) if installed
                                        runCatching {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                        return true
                                    }
                                    val host = uri.host.orEmpty()
                                    if (isAllowedAuthHost(host)) {
                                        return false // Load inside WebView
                                    }
                                    // Unknown third-party link: open externally instead of leaving a blank page
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    errorMessage = null
                                    currentHost = url?.let { Uri.parse(it).host } ?: currentHost
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    canGoBack = view?.canGoBack() == true
                                    val safeUrl = url ?: return
                                    currentHost = Uri.parse(safeUrl).host ?: currentHost
                                    cookieManager.flush()

                                    if (tokenCaptured) return
                                    if (!safeUrl.contains("school.mos.ru")) return

                                    // TODO: Сверить актуальное имя cookie/ключа токена после входа на school.mos.ru
                                    val cookies = cookieManager.getCookie(safeUrl).orEmpty()
                                    val tokenMatch = cookies.split(";")
                                        .map { it.trim() }
                                        .firstOrNull {
                                            it.startsWith("aupd_token=") ||
                                                it.startsWith("auth_token=") ||
                                                it.startsWith("LtpaToken2=")
                                        }
                                        ?.substringAfter("=")
                                        ?.takeIf { it.isNotBlank() }

                                    if (tokenMatch != null) {
                                        tokenCaptured = true
                                        if (onSessionCaptured != null) {
                                            onSessionCaptured(tokenMatch, cookies)
                                        } else {
                                            onTokenCaptured(tokenMatch)
                                        }
                                    } else {
                                        // Fallback: inspect localStorage for SPA auth token on school.mos.ru
                                        view?.evaluateJavascript(
                                            "(function(){try{return window.localStorage.getItem('aupd_token')||window.localStorage.getItem('auth_token')||window.localStorage.getItem('token')||'';}catch(e){return '';}})();",
                                        ) { raw ->
                                            val jsToken = raw?.trim()?.trim('"').orEmpty()
                                            if (!tokenCaptured && jsToken.length >= 16) {
                                                tokenCaptured = true
                                                if (onSessionCaptured != null) {
                                                    onSessionCaptured(jsToken, cookies)
                                                } else {
                                                    onTokenCaptured(jsToken)
                                                }
                                            }
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        errorMessage = "Не удалось загрузить страницу: ${error?.description ?: "ошибка сети"}"
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?,
                                ) {
                                    // Never bypass TLS errors; show clear guidance (Russian Ministry / Trusted CA hint)
                                    handler?.cancel()
                                    errorMessage = "Ошибка SSL-сертификата. Проверьте дату/время или откройте вход в браузере."
                                }
                            }

                            webViewRef = this
                            loadUrl(MeshApiConfig.BASE_URL)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
