package com.example.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.core.time.DateUtil
import com.example.data.local.MealItemUi
import com.example.data.local.MoskvenokTxUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Resolves live Moskvenok balance & school canteen daily menu via an authenticated
 * WebView session of school.mos.ru when direct OkHttp REST endpoints return 401/403/404 or empty.
 *
 * Forces a non-zero layout box on the WebView so Chromium hydrates React/Next.js SPAs and executes
 * all background fetch/XHR requests, intercepting JSON payloads + rendered DOM balance/menu.
 */
class MoskvenokWebResolver(
    private val context: Context,
) {
    data class WebResolveOutcome(
        val billing: MeshJsonParser.ParsedBilling? = null,
        val canteenMenu: List<MealItemUi> = emptyList(),
        val requiresReauth: Boolean = false,
        val diagnostic: String? = null,
    )

    private val mutex = Mutex()

    @Volatile
    private var lastAttemptAtMs: Long = 0L

    @Volatile
    private var lastOutcome: WebResolveOutcome? = null

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    suspend fun resolveBalance(
        targetIds: Set<String>,
        profileId: String,
        contingentGuid: String?,
        authToken: String?,
        rawCookies: String?,
    ): WebResolveOutcome = mutex.withLock {
        val now = System.currentTimeMillis()
        lastOutcome?.let { cached ->
            val fresh = (now - lastAttemptAtMs) < CACHE_TTL_MS
            if (fresh && cached.billing?.balanceRub != null && cached.canteenMenu.isNotEmpty()) {
                return@withLock cached
            }
        }

        val outcome = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
            runOffscreenWebView(
                targetIds = targetIds,
                profileId = profileId,
                contingentGuid = contingentGuid,
                authToken = authToken,
                rawCookies = rawCookies,
            )
        } ?: WebResolveOutcome(diagnostic = "WebView: таймаут загрузки school.mos.ru")

        lastAttemptAtMs = System.currentTimeMillis()
        if (outcome.billing?.balanceRub != null || outcome.canteenMenu.isNotEmpty() || outcome.requiresReauth) {
            lastOutcome = outcome
        }
        outcome
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private suspend fun runOffscreenWebView(
        targetIds: Set<String>,
        profileId: String,
        contingentGuid: String?,
        authToken: String?,
        rawCookies: String?,
    ): WebResolveOutcome {
        val deferred = CompletableDeferred<WebResolveOutcome>()
        val seenLogs = ArrayList<String>()
        val menuAccum = ArrayList<MealItemUi>()
        val txAccum = ArrayList<MoskvenokTxUi>()
        val clientIds = LinkedHashSet<String>()
        val contractIds = LinkedHashSet<String>()
        var capturedBalance: Int? = null
        var balanceSourceUrl: String? = null
        val lock = Any()

        val todayIso = DateUtil.todayIso()
        val weekDates = DateUtil.weekDatesAround(todayIso)

        fun snapshotOutcome(diagOverride: String? = null): WebResolveOutcome = synchronized(lock) {
            val billing = if (capturedBalance != null || txAccum.isNotEmpty() || clientIds.isNotEmpty() || contractIds.isNotEmpty()) {
                MeshJsonParser.ParsedBilling(
                    balanceRub = capturedBalance,
                    transactions = txAccum.distinctBy { it.id },
                    discoveredClientIds = clientIds.toList(),
                    discoveredContractIds = contractIds.toList(),
                    diagnosticNote = balanceSourceUrl,
                )
            } else {
                null
            }
            WebResolveOutcome(
                billing = billing,
                canteenMenu = menuAccum.distinctBy { "${it.dateIso}|${it.category}|${it.title}|${it.priceRub}" },
                diagnostic = diagOverride ?: balanceSourceUrl,
            )
        }

        return withContext(Dispatchers.Main) {
            coroutineScope {
                var webView: WebView? = null
                var fallbackJob: Job? = null
                var loginCheckJob: Job? = null
                try {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    if (!rawCookies.isNullOrBlank()) {
                        rawCookies.split(";").forEach { pair ->
                            val trimmed = pair.trim()
                            if (trimmed.contains("=")) {
                                cookieManager.setCookie(MeshApiConfig.BASE_URL, trimmed)
                            }
                        }
                    }
                    if (!authToken.isNullOrBlank()) {
                        cookieManager.setCookie(MeshApiConfig.BASE_URL, "aupd_token=$authToken; path=/")
                        cookieManager.setCookie(MeshApiConfig.DNEVNIK_BASE_URL, "aupd_token=$authToken; path=/")
                    }
                    cookieManager.flush()

                    val bridge = object {
                        @JavascriptInterface
                        fun onApiJson(url: String, body: String) {
                            if (deferred.isCompleted) return
                            val cleanUrl = url.substringAfter("mos.ru").substringBefore("?").take(48)
                            val parsedBilling = MeshJsonParser.parseBilling(
                                rawBody = body,
                                assumeKopecks = true,
                                targetIds = targetIds,
                            )
                            val fallbackDate = extractDateParam(url) ?: todayIso
                            val parsedMeals = if (looksLikeMealsResponse(url, body)) {
                                MeshJsonParser.parseMeals(body, fallbackDateIso = fallbackDate)
                            } else {
                                emptyList()
                            }

                            var readyToComplete = false
                            synchronized(lock) {
                                if (parsedBilling.balanceRub != null && (capturedBalance == null || (capturedBalance == 0 && parsedBilling.balanceRub != 0))) {
                                    capturedBalance = parsedBilling.balanceRub
                                    balanceSourceUrl = "resolved via $cleanUrl"
                                }
                                txAccum += parsedBilling.transactions
                                clientIds += parsedBilling.discoveredClientIds
                                contractIds += parsedBilling.discoveredContractIds
                                if (parsedMeals.isNotEmpty()) {
                                    menuAccum += parsedMeals
                                }
                                if (capturedBalance == null && (body.contains("balance", ignoreCase = true) || body.contains("client", ignoreCase = true))) {
                                    seenLogs += "$cleanUrl:${MeshJsonParser.summarizeJsonStructure(body)}"
                                }
                                readyToComplete = capturedBalance != null && menuAccum.isNotEmpty()
                            }
                            if (readyToComplete && !deferred.isCompleted) {
                                deferred.complete(snapshotOutcome())
                            }
                        }

                        @JavascriptInterface
                        fun onDomBalance(rawAmount: String) {
                            if (deferred.isCompleted) return
                            val normalized = rawAmount
                                .replace("\u00A0", "")
                                .replace(" ", "")
                                .replace(",", ".")
                            val rubles = normalized.toDoubleOrNull()?.roundToInt() ?: return
                            var readyToComplete = false
                            synchronized(lock) {
                                if (capturedBalance == null) {
                                    capturedBalance = rubles
                                    balanceSourceUrl = "resolved from DOM"
                                }
                                readyToComplete = capturedBalance != null && menuAccum.isNotEmpty()
                            }
                            if (readyToComplete && !deferred.isCompleted) {
                                deferred.complete(snapshotOutcome())
                            }
                        }
                    }

                    val wv = WebView(context.applicationContext).apply {
                        // Non-zero layout size ensures Chromium hydrates React SPA & runs timers/XHR
                        measure(
                            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                        )
                        layout(0, 0, 1080, 1920)
                    }
                    webView = wv
                    cookieManager.setAcceptThirdPartyCookies(wv, true)
                    wv.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = userAgentString
                            .replace("; wv", "")
                            .replace(Regex("Version/\\d+\\.\\d+\\s+"), "")
                    }
                    wv.addJavascriptInterface(bridge, "KlawdEBridge")

                    val hookJs = buildHookScript(
                        authToken = authToken,
                        profileId = profileId,
                        contingentGuid = contingentGuid,
                        fromIso = weekDates.first(),
                        toIso = weekDates.last(),
                        todayIso = todayIso,
                    )

                    var navStep = 0

                    wv.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val host = uri.host?.lowercase().orEmpty()
                            val allowed = host == "mos.ru" || host.endsWith(".mos.ru") ||
                                host == "gosuslugi.ru" || host.endsWith(".gosuslugi.ru")
                            return !allowed
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            val host = url?.let { runCatching { Uri.parse(it).host?.lowercase() }.getOrNull() }.orEmpty()
                            if (host.contains("login.mos.ru") || host.contains("esia")) {
                                // Allow silent SSO redirect for 2.8s; only fail if it truly stops on login form
                                loginCheckJob?.cancel()
                                loginCheckJob = launch {
                                    delay(2_800L)
                                    val stillOnLogin = view?.url?.let {
                                        it.contains("login.mos.ru") || it.contains("esia")
                                    } == true
                                    if (stillOnLogin && !deferred.isCompleted) {
                                        val partial = snapshotOutcome("Сессия МЭШ истекла — требуется вход")
                                        deferred.complete(partial.copy(requiresReauth = true))
                                    }
                                }
                                return
                            }
                            loginCheckJob?.cancel()
                            view?.evaluateJavascript(hookJs, null)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (deferred.isCompleted) return
                            val host = url?.let { runCatching { Uri.parse(it).host?.lowercase() }.getOrNull() }.orEmpty()
                            if (host.contains("login.mos.ru") || host.contains("esia")) return

                            view?.evaluateJavascript(hookJs, null)

                            fallbackJob?.cancel()
                            fallbackJob = launch {
                                delay(2_400L)
                                if (!deferred.isCompleted) {
                                    view?.evaluateJavascript(DOM_SCAN_SCRIPT, null)
                                }
                                delay(2_100L)
                                if (!deferred.isCompleted) {
                                    when (navStep++) {
                                        0 -> view?.loadUrl("${MeshApiConfig.BASE_URL}/nutrition")
                                        1 -> view?.loadUrl("${MeshApiConfig.BASE_URL}/meals")
                                        else -> {
                                            val trace = synchronized(seenLogs) { seenLogs.distinct().take(3).joinToString(",") }
                                            val diag = synchronized(lock) {
                                                when {
                                                    capturedBalance != null -> balanceSourceUrl
                                                    trace.isNotBlank() -> "web($trace)"
                                                    else -> "Баланс не обнаружен на school.mos.ru"
                                                }
                                            }
                                            deferred.complete(snapshotOutcome(diag))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    wv.loadUrl(MeshApiConfig.BASE_URL)
                    deferred.await()
                } finally {
                    fallbackJob?.cancel()
                    loginCheckJob?.cancel()
                    withContext(NonCancellable) {
                        webView?.let { wv ->
                            wv.stopLoading()
                            wv.removeJavascriptInterface("KlawdEBridge")
                            wv.destroy()
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val RESOLVE_TIMEOUT_MS = 16_000L
        private const val CACHE_TTL_MS = 45_000L

        fun extractDateParam(url: String): String? {
            val idx = url.indexOf("date=")
            if (idx >= 0 && idx + 15 <= url.length) {
                val candidate = url.substring(idx + 5, idx + 15)
                if (candidate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return candidate
            }
            return null
        }

        fun looksLikeMealsResponse(url: String, body: String): Boolean {
            val u = url.lowercase()
            if (u.contains("/meals") || u.contains("/menu") || u.contains("nutrition") || u.contains("complexes")) {
                return !u.contains("/clients")
            }
            val b = body.lowercase()
            return (b.contains("dish") || b.contains("calories") || b.contains("breakfast") || b.contains("lunch") || b.contains("\"meals\"")) &&
                !b.contains("\"balance_kopecks\"")
        }

        fun buildHookScript(
            authToken: String?,
            profileId: String,
            contingentGuid: String?,
            fromIso: String,
            toIso: String,
            todayIso: String,
        ): String {
            val safeToken = (authToken ?: "").replace("'", "")
            val safePid = profileId.replace("'", "")
            val safeGuid = (contingentGuid ?: "").replace("'", "")
            return """
                (function() {
                  try {
                    if ('$safeToken' && !window.localStorage.getItem('aupd_token')) {
                      window.localStorage.setItem('aupd_token', '$safeToken');
                    }
                  } catch(e) {}
                  if (window.__klawdEHooked) return;
                  window.__klawdEHooked = true;

                  var report = function(url, text) {
                    try {
                      if (!url || !text) return;
                      if (url.indexOf('mos.ru') === -1 && url.charAt(0) !== '/') return;
                      if (text.charAt(0) !== '{' && text.charAt(0) !== '[') return;
                      if (text.length > 450000) return;
                      window.KlawdEBridge.onApiJson(String(url), String(text));
                    } catch(e) {}
                  };

                  if (window.fetch) {
                    var origFetch = window.fetch;
                    window.fetch = function() {
                      var args = arguments;
                      return origFetch.apply(this, args).then(function(resp) {
                        try {
                          var reqUrl = (typeof args[0] === 'string') ? args[0] : (args[0] && args[0].url) || resp.url || '';
                          resp.clone().text().then(function(t) { report(reqUrl, t); }).catch(function(){});
                        } catch(e) {}
                        return resp;
                      });
                    };
                  }

                  if (window.XMLHttpRequest) {
                    var origOpen = XMLHttpRequest.prototype.open;
                    var origSend = XMLHttpRequest.prototype.send;
                    XMLHttpRequest.prototype.open = function(method, url) {
                      this.__klawdUrl = url;
                      return origOpen.apply(this, arguments);
                    };
                    XMLHttpRequest.prototype.send = function() {
                      this.addEventListener('load', function() {
                        try {
                          if (this.responseType === '' || this.responseType === 'text') {
                            report(this.__klawdUrl || this.responseURL || '', this.responseText || '');
                          }
                        } catch(e) {}
                      });
                      return origSend.apply(this, arguments);
                    };
                  }

                  // Probe official endpoints with full browser cookies + MЭШ SPA headers
                  try {
                    var tk = '$safeToken' || window.localStorage.getItem('aupd_token') || '';
                    var headers = {
                      'Accept': 'application/json',
                      'x-mes-subsystem': 'familyweb'
                    };
                    if (tk) {
                      headers['Auth-Token'] = tk;
                      headers['Authorization'] = 'Bearer ' + tk;
                    }
                    if ('$safePid') headers['Profile-Id'] = '$safePid';

                    var urls = [
                      '/api/meals/v1/clients' + ('$safeGuid' ? '?person_id=$safeGuid' : ''),
                      '/api/meals/v2/clients' + ('$safeGuid' ? '?person_id=$safeGuid' : ''),
                      '/api/meals/v1/clients?student_id=$safePid',
                      '/api/family/web/v1/status?student_id=$safePid',
                      '/api/family/web/v1/contracts?student_id=$safePid',
                      '/api/family/web/v1/meals?student_id=$safePid&date=$todayIso',
                      '/api/family/web/v1/meals?student_id=$safePid&from=$fromIso&to=$toIso',
                      '/api/family/web/v1/menu?student_id=$safePid&from=$fromIso&to=$toIso',
                      '/api/meals/v1/menu?date=$todayIso' + ('$safeGuid' ? '&person_id=$safeGuid' : ''),
                      '/api/meals/v1/menu?from=$fromIso&to=$toIso' + ('$safeGuid' ? '&person_id=$safeGuid' : '')
                    ];
                    urls.forEach(function(u) {
                      fetch(u, { credentials: 'include', headers: headers }).catch(function(){});
                    });
                  } catch(e) {}
                })();
            """.trimIndent()
        }

        val DOM_SCAN_SCRIPT = """
            (function() {
              try {
                var nextEl = document.getElementById('__NEXT_DATA__');
                if (nextEl && nextEl.textContent) {
                  window.KlawdEBridge.onApiJson('__NEXT_DATA__', nextEl.textContent);
                }
                var bodyText = (document.body && document.body.innerText) || '';
                var lines = bodyText.split(/\n+/).map(function(s){ return s.trim(); }).filter(Boolean);
                for (var i = 0; i < lines.length; i++) {
                  var line = lines[i];
                  var windowText = line + ' ' + (lines[i+1] || '') + ' ' + (lines[i+2] || '');
                  if (/москв[её]нок|питани|баланс|лицевой\s*сч[её]т/i.test(windowText)) {
                    var m = windowText.match(/(-?\d[\d\s\u00A0]*(?:[.,]\d{1,2})?)\s*(?:₽|руб\.?)/i);
                    if (m && m[1]) {
                      window.KlawdEBridge.onDomBalance(m[1]);
                      return;
                    }
                  }
                }
              } catch(e) {}
            })();
        """.trimIndent()
    }
}
