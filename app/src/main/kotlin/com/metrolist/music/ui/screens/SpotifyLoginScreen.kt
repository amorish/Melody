/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Spotify login using an embedded WebView plus an sp_dc cookie fallback.
 * Loads Spotify's web login page, which captures the sp_dc cookie on redirect
 * to open.spotify.com and exchanges it for a Web Player access token via TOTP.
 *
 * Reference: https://github.com/sonic-liberation/spotube-plugin-spotify
 */

package com.metrolist.music.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.metrolist.music.R
import com.metrolist.music.constants.EnableSpotifyKey
import com.metrolist.music.constants.SpotifyAccessTokenKey
import com.metrolist.music.constants.SpotifyAvatarUrlKey
import com.metrolist.music.constants.SpotifySpDcKey
import com.metrolist.music.constants.SpotifySpKeyKey
import com.metrolist.music.constants.SpotifyTokenExpiryKey
import com.metrolist.music.constants.SpotifyUserIdKey
import com.metrolist.music.constants.SpotifyUsernameKey
import com.metrolist.music.constants.UseSpotifyHomeKey
import com.metrolist.music.constants.UseSpotifySearchKey
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.theme.SpotifyColors
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.BrokenLogin
import com.metrolist.music.utils.dataStore
import com.metrolist.spotify.Spotify
import com.metrolist.spotify.SpotifyAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

internal enum class WebAuthBlockReason {
    GOOGLE_DISALLOWED,
    SPOTIFY_ERROR,
}

private val CHROME_VERSION_REGEX = Regex("""Chrome/(\d+(?:\.\d+)*)""")
private val WEBVIEW_VERSION_TOKEN_REGEX = Regex("""\s*Version/\d+(?:\.\d+)*""")
private val MULTISPACE_REGEX = Regex("""\s{2,}""")

private val SPOTIFY_COOKIE_ORIGINS = listOf(
    "https://open.spotify.com",
    "https://accounts.spotify.com",
    "https://spotify.com",
)

private val KNOWN_SPOTIFY_COOKIE_NAMES = listOf(
    "sp_dc",
    "sp_key",
    "sp_t",
    "sp_landing",
    "csrf_token",
    "__Host-sp_csrf_sid",
    "sp_new",
    "sp_sso_csrf_token",
)

internal fun extractHost(url: String?): String? =
    url
        ?.trim()
        ?.substringAfter("://", missingDelimiterValue = "")
        ?.takeIf { it.isNotEmpty() }
        ?.substringBefore("/")
        ?.substringBefore("?")
        ?.substringBefore("#")
        ?.substringBefore(":")
        ?.lowercase()
        ?.takeIf { it.isNotEmpty() }

internal fun isSpotifyHost(host: String?): Boolean =
    host == "spotify.com" || host?.endsWith(".spotify.com") == true

/**
 * Prevents Android WebView from exposing the app's package name in `X-Requested-With` on
 * Spotify's `/login/code/send` endpoint (Meld 0.9.2.2 hotfix). Falls back from header allowlist
 * removal to document-start / page-start JS `XMLHttpRequest` override when unsupported.
 */
private fun installRequestedWithOverride(webView: WebView): String =
    when {
        WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST) -> {
            @Suppress("DEPRECATION")
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(webView.settings, emptySet())
            "removed"
        }

        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) -> {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                REQUESTED_WITH_OVERRIDE_JS,
                setOf("https://*.spotify.com"),
            )
            "documentStart"
        }

        else -> REQUESTED_WITH_ON_PAGE_STARTED
    }

private const val REQUESTED_WITH_ON_PAGE_STARTED = "pageStarted"

private const val REQUESTED_WITH_OVERRIDE_JS = """
(() => {
  if (window.__meldRequestedWith) return;
  window.__meldRequestedWith = true;
  const value = 'XMLHttpRequest';
  const sameOrigin = (url) => {
    try { return new URL(url, location.href).origin === location.origin; } catch (e) { return false; }
  };
  const originalFetch = window.fetch;
  window.fetch = function (input, init) {
    const request = new Request(input, init);
    if (!sameOrigin(request.url) || request.headers.has('X-Requested-With')) return originalFetch.call(this, request);
    const headers = new Headers(request.headers);
    headers.set('X-Requested-With', value);
    return originalFetch.call(this, new Request(request, { headers }));
  };
  const open = XMLHttpRequest.prototype.open;
  const send = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function (method, url) {
    this.__meldSameOrigin = sameOrigin(url);
    return open.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function () {
    if (this.__meldSameOrigin) {
      try { this.setRequestHeader('X-Requested-With', value); } catch (e) {}
    }
    return send.apply(this, arguments);
  };
})();
"""

/**
 * Builds a consistent User-Agent from Chromium WebView's real default User-Agent so HTTP
 * User-Agent matches Sec-CH-UA client hints, navigator.platform, and WebGL.
 *
 * Strips WebView tokens (`; wv`, `Version/4.0`) for normal pages (including accounts.spotify.com
 * and reCAPTCHA) and switches to a matching-version desktop Chrome User-Agent only on facebook.com
 * where m.facebook.com throws a JS error in Android WebView.
 */
internal fun buildSpotifyWebViewUserAgent(defaultUserAgent: String, targetUrl: String? = null): String {
    val host = extractHost(targetUrl)
    val chromeVersion = CHROME_VERSION_REGEX.find(defaultUserAgent)?.groupValues?.getOrNull(1) ?: "135.0.0.0"

    if (host == "facebook.com" || host?.endsWith(".facebook.com") == true) {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
    }

    return defaultUserAgent
        .replace("; wv)", ")")
        .replace("; wv;", ";")
        .replace(WEBVIEW_VERSION_TOKEN_REGEX, "")
        .replace(MULTISPACE_REGEX, " ")
        .trim()
}

/**
 * Parses either a raw `sp_dc` token value or a full `Cookie:` header / semicolon-delimited cookie
 * string into `(spDc, spKey)`.
 */
internal fun parseSpotifyCookieInput(rawInput: String): Pair<String, String> {
    val trimmed = rawInput.trim().trim('"', '\'')
    if (trimmed.isEmpty()) return "" to ""

    if ("=" !in trimmed && ";" !in trimmed) {
        return trimmed.filterNot(Char::isWhitespace) to ""
    }

    val normalizedHeader = trimmed.removePrefix("Cookie:").removePrefix("cookie:").trim()
    val parsed = normalizedHeader.split(";")
        .mapNotNull { part ->
            val kv = part.trim().split("=", limit = 2)
            if (kv.size == 2 && kv[0].trim().isNotEmpty()) {
                kv[0].trim() to kv[1].trim().trim('"', '\'')
            } else {
                null
            }
        }
        .toMap()

    val spDc = parsed["sp_dc"]?.filterNot(Char::isWhitespace).orEmpty()
    val spKey = parsed["sp_key"]?.filterNot(Char::isWhitespace).orEmpty()
    return spDc to spKey
}

internal fun detectWebViewAuthBlock(url: String?, pageText: String?): WebAuthBlockReason? {
    val host = extractHost(url) ?: return null
    val text = pageText?.lowercase() ?: return null

    return when {
        host == "accounts.google.com" && (
            "couldn't sign you in" in text ||
                "could not sign you in" in text ||
                "browser or app may not be secure" in text ||
                "disallowed_useragent" in text
            ) -> WebAuthBlockReason.GOOGLE_DISALLOWED

        host == "accounts.spotify.com" && (
            "oops! something went wrong" in text ||
                "please try again or check out our help area" in text
            ) -> WebAuthBlockReason.SPOTIFY_ERROR

        else -> null
    }
}

/**
 * Expires Spotify authentication cookies without wiping unrelated cookies (such as YouTube Music's
 * WebView session) or racing with an immediate `loadUrl`.
 */
internal fun clearSpotifyCookies(cookieManager: CookieManager = CookieManager.getInstance()) {
    val discoveredNames = linkedSetOf<String>().apply {
        addAll(KNOWN_SPOTIFY_COOKIE_NAMES)
        SPOTIFY_COOKIE_ORIGINS.forEach { origin ->
            cookieManager.getCookie(origin)
                ?.split(";")
                ?.mapNotNull { entry -> entry.trim().substringBefore("=", "").trim().takeIf { it.isNotEmpty() } }
                ?.let(::addAll)
        }
    }

    SPOTIFY_COOKIE_ORIGINS.forEach { origin ->
        discoveredNames.forEach { name ->
            cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/")
            if (origin == "https://spotify.com") {
                cookieManager.setCookie(origin, "$name=; Domain=.spotify.com; Max-Age=0; Path=/")
            }
        }
    }
    cookieManager.flush()
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var hasError by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }
    var showCookieDialog by remember { mutableStateOf(false) }
    var authBlockReason by remember { mutableStateOf<WebAuthBlockReason?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var mainWebView by remember { mutableStateOf<WebView?>(null) }
    val tokenFetchStarted = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        onDispose {
            popupWebView?.destroy()
            popupWebView = null
            mainWebView?.destroy()
            mainWebView = null
        }
    }

    fun triggerReloadReset() {
        authBlockReason = null
        hasError = false
        isProcessing = false
        statusMessage = ""
        tokenFetchStarted.set(false)
        popupWebView?.destroy()
        popupWebView = null
        clearSpotifyCookies()
        retryCount++
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.spotify_login)) },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
                }
            },
            actions = {
                TextButton(
                    onClick = { showCookieDialog = true },
                    enabled = !isProcessing || hasError,
                ) {
                    Text(
                        text = stringResource(R.string.spotify_use_cookie),
                        color = SpotifyColors.Green,
                    )
                }
            },
        )

        if (isLoading || isProcessing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Box(modifier = Modifier.fillMaxSize()) {
            key(retryCount) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val bl = BrokenLogin.nextId("login")
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        clearSpotifyCookies(cookieManager)

                        createConfiguredSpotifyWebView(
                            ctx = ctx,
                            bl = bl,
                            initialUrl = SpotifyAuth.LOGIN_URL,
                            cookieManager = cookieManager,
                            isPopup = false,
                            onLoadingChanged = { isLoading = it },
                            onAuthBlockDetected = { reason ->
                                if (authBlockReason != reason) {
                                    BrokenLogin.w(bl, "auth.blocked", BrokenLogin.kv("reason" to reason.name))
                                    authBlockReason = reason
                                }
                            },
                            onOpenPopup = { createdPopup ->
                                popupWebView?.destroy()
                                popupWebView = createdPopup
                            },
                            onClosePopup = {
                                popupWebView?.destroy()
                                popupWebView = null
                            },
                            onOpenSpotifySuccess = { webView ->
                                authBlockReason = null
                                extractAndFetchToken(
                                    view = webView,
                                    context = context,
                                    scope = scope,
                                    navController = navController,
                                    setProcessing = { isProcessing = it },
                                    setStatus = { statusMessage = it },
                                    setError = { hasError = it },
                                    tokenFetchStarted = tokenFetchStarted,
                                )
                            },
                            tokenFetchStarted = tokenFetchStarted,
                        ).also {
                            mainWebView = it
                            it.loadUrl(SpotifyAuth.LOGIN_URL)
                        }
                    },
                )
            }

            popupWebView?.let { activePopup ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    key(activePopup) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { activePopup },
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            popupWebView?.destroy()
                            popupWebView = null
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                    ) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            }

            authBlockReason?.let { reason ->
                if (!isProcessing) {
                    AuthBlockedBanner(
                        reason = reason,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp),
                        onUseCookie = { showCookieDialog = true },
                        onReload = ::triggerReloadReset,
                        onDismiss = { authBlockReason = null },
                    )
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!hasError) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        Text(
                            text = statusMessage.ifEmpty {
                                stringResource(R.string.spotify_logging_in)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (hasError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        if (hasError) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TextButton(onClick = { triggerReloadReset() }) {
                                    Text(stringResource(R.string.retry))
                                }
                                TextButton(
                                    onClick = {
                                        hasError = false
                                        isProcessing = false
                                        tokenFetchStarted.set(false)
                                        showCookieDialog = true
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.spotify_use_cookie),
                                        color = SpotifyColors.Green,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BackHandler(enabled = popupWebView != null || (!isProcessing && mainWebView?.canGoBack() == true)) {
        val activePopup = popupWebView
        if (activePopup != null) {
            if (activePopup.canGoBack()) {
                activePopup.goBack()
            } else {
                activePopup.destroy()
                popupWebView = null
            }
        } else if (mainWebView?.canGoBack() == true) {
            authBlockReason = null
            mainWebView?.goBack()
        }
    }

    if (showCookieDialog) {
        SpotifyCookieLoginDialog(
            context = context,
            onDismiss = { showCookieDialog = false },
            onSubmit = { rawCookie ->
                val (spDc, spKey) = parseSpotifyCookieInput(rawCookie)
                if (spDc.isBlank()) {
                    return@SpotifyCookieLoginDialog false
                }
                showCookieDialog = false
                authBlockReason = null
                if (tokenFetchStarted.compareAndSet(false, true)) {
                    completeSpotifyLoginWithCookies(
                        spDc = spDc,
                        spKey = spKey,
                        bl = BrokenLogin.nextId("cookie"),
                        context = context,
                        scope = scope,
                        navController = navController,
                        stopWebView = {
                            popupWebView?.destroy()
                            popupWebView = null
                            mainWebView?.stopLoading()
                            mainWebView?.loadUrl("about:blank")
                        },
                        setProcessing = { isProcessing = it },
                        setStatus = { statusMessage = it },
                        setError = { hasError = it },
                        tokenFetchStarted = tokenFetchStarted,
                    )
                }
                true
            },
        )
    }
}

@Composable
private fun AuthBlockedBanner(
    reason: WebAuthBlockReason,
    modifier: Modifier = Modifier,
    onUseCookie: () -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SpotifyColors.SurfaceElevated),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = when (reason) {
                    WebAuthBlockReason.GOOGLE_DISALLOWED ->
                        stringResource(R.string.spotify_google_webview_blocked)
                    WebAuthBlockReason.SPOTIFY_ERROR ->
                        stringResource(R.string.spotify_webview_error_banner)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SpotifyColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel), color = SpotifyColors.TextSecondary)
                }
                if (reason == WebAuthBlockReason.SPOTIFY_ERROR) {
                    TextButton(onClick = onReload) {
                        Text(stringResource(R.string.spotify_reload), color = SpotifyColors.TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onUseCookie,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotifyColors.Green,
                        contentColor = SpotifyColors.Background,
                    ),
                ) {
                    Text(stringResource(R.string.spotify_use_cookie))
                }
            }
        }
    }
}

@Composable
private fun SpotifyCookieLoginDialog(
    context: Context,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean,
) {
    var cookieInput by remember { mutableStateOf("") }
    var showInvalidError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpotifyColors.SurfaceElevated,
        titleContentColor = SpotifyColors.TextPrimary,
        textContentColor = SpotifyColors.TextSecondary,
        title = { Text(stringResource(R.string.spotify_cookie_login_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.spotify_cookie_login_description),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(
                    onClick = { openUrlInExternalBrowser(context, SpotifyAuth.LOGIN_URL) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.spotify_cookie_open_browser))
                }
                OutlinedTextField(
                    value = cookieInput,
                    onValueChange = {
                        cookieInput = it
                        showInvalidError = false
                    },
                    label = { Text(stringResource(R.string.spotify_cookie_input_label)) },
                    placeholder = { Text(stringResource(R.string.spotify_cookie_input_hint)) },
                    isError = showInvalidError,
                    supportingText = if (showInvalidError) {
                        { Text(stringResource(R.string.spotify_cookie_invalid)) }
                    } else {
                        null
                    },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onSubmit(cookieInput)) {
                        showInvalidError = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpotifyColors.Green,
                    contentColor = SpotifyColors.Background,
                ),
            ) {
                Text(stringResource(R.string.spotify_cookie_connect))
            }
        },
    )
}

private fun openUrlInExternalBrowser(context: Context, url: String) {
    val uri = Uri.parse(url)
    runCatching {
        CustomTabsIntent.Builder().build().launchUrl(context, uri)
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { e ->
            Timber.w(e, "SpotifyLogin: failed to open external browser")
        }
    }
}

private class AuthErrorBridge(
    private val currentUrlProvider: () -> String?,
    private val onBlockDetected: (WebAuthBlockReason) -> Unit,
) {
    @JavascriptInterface
    fun onAuthTextSample(sample: String?) {
        val reason = detectWebViewAuthBlock(currentUrlProvider(), sample) ?: return
        onBlockDetected(reason)
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredSpotifyWebView(
    ctx: Context,
    bl: String,
    initialUrl: String?,
    cookieManager: CookieManager,
    isPopup: Boolean,
    onLoadingChanged: (Boolean) -> Unit,
    onAuthBlockDetected: (WebAuthBlockReason) -> Unit,
    onOpenPopup: (WebView) -> Unit,
    onClosePopup: () -> Unit,
    onOpenSpotifySuccess: (WebView) -> Unit,
    tokenFetchStarted: AtomicBoolean,
): WebView {
    val defaultUserAgent = WebSettings.getDefaultUserAgent(ctx)
    return WebView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        cookieManager.setAcceptThirdPartyCookies(this, true)

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(true)
        settings.userAgentString = buildSpotifyWebViewUserAgent(defaultUserAgent, initialUrl)

        val requestedWithMode = installRequestedWithOverride(this)
        if (!isPopup) {
            BrokenLogin.i(bl, "requestedWith", BrokenLogin.kv("mode" to requestedWithMode))
        }

        val webViewRef = this
        addJavascriptInterface(
            AuthErrorBridge(
                currentUrlProvider = { webViewRef.url },
                onBlockDetected = { reason -> webViewRef.post { onAuthBlockDetected(reason) } },
            ),
            "MelodyAuthBridge",
        )

        if (!isPopup) {
            BrokenLogin.i(
                bl,
                "webview.create",
                BrokenLogin.kv(
                    "webViewPackage" to BrokenLogin.trap(bl, "webview.package") {
                        WebView.getCurrentWebViewPackage()?.let { "${it.packageName}/${it.versionName}" }
                    },
                    "userAgent" to BrokenLogin.shortUrl(settings.userAgentString, 110),
                    "javaScript" to settings.javaScriptEnabled,
                    "domStorage" to settings.domStorageEnabled,
                    "thirdPartyCookies" to cookieManager.acceptThirdPartyCookies(this),
                    "acceptCookie" to cookieManager.acceptCookie(),
                    "mixedContent" to settings.mixedContentMode,
                    "algorithmicDarkening" to BrokenLogin.trap(bl, "webview.darkening") {
                        if (android.os.Build.VERSION.SDK_INT >= 33) {
                            settings.isAlgorithmicDarkeningAllowed
                        } else {
                            "n/a<33"
                        }
                    },
                    "uiNightMode" to BrokenLogin.trap(bl, "webview.nightMode") {
                        ctx.resources.configuration.uiMode and
                            android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    },
                    "loginUrl" to BrokenLogin.shortUrl(SpotifyAuth.LOGIN_URL),
                ),
            )
        }

        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val popup = createConfiguredSpotifyWebView(
                    ctx = ctx,
                    bl = "$bl-popup",
                    initialUrl = view?.url,
                    cookieManager = cookieManager,
                    isPopup = true,
                    onLoadingChanged = onLoadingChanged,
                    onAuthBlockDetected = onAuthBlockDetected,
                    onOpenPopup = onOpenPopup,
                    onClosePopup = onClosePopup,
                    onOpenSpotifySuccess = { popupView ->
                        onClosePopup()
                        onOpenSpotifySuccess(popupView)
                    },
                    tokenFetchStarted = tokenFetchStarted,
                )
                onOpenPopup(popup)
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView?) {
                if (isPopup) {
                    onClosePopup()
                }
            }

            override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                if (message != null) {
                    val op = when (message.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> "console.error"
                        ConsoleMessage.MessageLevel.WARNING -> "console.warn"
                        else -> "console"
                    }
                    val details = BrokenLogin.kv(
                        "level" to message.messageLevel(),
                        "line" to message.lineNumber(),
                        "source" to BrokenLogin.shortUrl(message.sourceId(), 90),
                        "msg" to message.message(),
                    )
                    if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        BrokenLogin.e(bl, op, details)
                    } else {
                        BrokenLogin.d(bl, op, details)
                    }
                }
                return true
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress % 25 == 0) {
                    BrokenLogin.d(bl, "progress", BrokenLogin.kv("percent" to newProgress))
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                BrokenLogin.i(bl, "title", BrokenLogin.kv("title" to title))
            }
        }

        webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (requestedWithMode == REQUESTED_WITH_ON_PAGE_STARTED && isSpotifyHost(extractHost(url))) {
                    view?.evaluateJavascript(REQUESTED_WITH_OVERRIDE_JS, null)
                }
                onLoadingChanged(true)
                Timber.d("SpotifyLogin: page started: $url")
                BrokenLogin.i(bl, "page.started", BrokenLogin.kv("url" to BrokenLogin.shortUrl(url)))
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                val isMainFrame = request?.isForMainFrame == true
                val details = BrokenLogin.kv(
                    "mainFrame" to isMainFrame,
                    "code" to BrokenLogin.trap(bl, "error.code") { error?.errorCode },
                    "desc" to BrokenLogin.trap(bl, "error.desc") { error?.description?.toString() },
                    "method" to request?.method,
                    "url" to BrokenLogin.shortUrl(request?.url?.toString()),
                )
                if (isMainFrame) BrokenLogin.e(bl, "page.error", details)
                else BrokenLogin.w(bl, "resource.error", details)
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?,
            ) {
                val isMainFrame = request?.isForMainFrame == true
                val details = BrokenLogin.kv(
                    "mainFrame" to isMainFrame,
                    "status" to errorResponse?.statusCode,
                    "reason" to errorResponse?.reasonPhrase,
                    "mime" to errorResponse?.mimeType,
                    "url" to BrokenLogin.shortUrl(request?.url?.toString()),
                )
                if (isMainFrame) BrokenLogin.e(bl, "page.httpError", details)
                else BrokenLogin.w(bl, "resource.httpError", details)
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?,
            ) {
                BrokenLogin.e(
                    bl,
                    "page.sslError",
                    BrokenLogin.kv(
                        "primaryError" to error?.primaryError,
                        "url" to BrokenLogin.shortUrl(error?.url),
                    ),
                )
                super.onReceivedSslError(view, handler, error)
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?,
            ): Boolean {
                BrokenLogin.e(
                    bl,
                    "renderer.gone",
                    BrokenLogin.kv(
                        "didCrash" to detail?.didCrash(),
                        "rendererPriorityAtExit" to detail?.rendererPriorityAtExit(),
                    ),
                )
                BrokenLogin.trap(bl, "renderer.destroy") { view?.destroy() }
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                onLoadingChanged(false)
                Timber.d("SpotifyLogin: page finished: $url")
                BrokenLogin.i(
                    bl,
                    "page.finished",
                    BrokenLogin.kv(
                        "url" to BrokenLogin.shortUrl(url),
                        "progress" to BrokenLogin.trap(bl, "page.progress") { view?.progress },
                        "contentHeight" to BrokenLogin.trap(bl, "page.height") { view?.contentHeight },
                        "title" to BrokenLogin.trap(bl, "page.title") { view?.title },
                    ) + " " + BrokenLogin.describeCookies(
                        BrokenLogin.trap(bl, "page.cookies") {
                            CookieManager.getInstance().getCookie("https://open.spotify.com")
                        },
                    ),
                )

                val host = extractHost(url)
                if (host == "accounts.spotify.com") {
                    applyLoginLayoutFix(bl, view)
                    probeDom(bl, view)
                }
                if (host == "accounts.spotify.com" || host == "accounts.google.com") {
                    watchAuthErrors(view)
                }

                if (url?.startsWith("https://open.spotify.com") == true &&
                    tokenFetchStarted.compareAndSet(false, true)
                ) {
                    Timber.d("SpotifyLogin: extracting token from onPageFinished")
                    view?.let(onOpenSpotifySuccess)
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val requestUrl = request?.url?.toString() ?: return false
                Timber.d("SpotifyLogin: navigating to: $requestUrl")
                BrokenLogin.i(
                    bl,
                    "navigate",
                    BrokenLogin.kv(
                        "url" to BrokenLogin.shortUrl(requestUrl),
                        "mainFrame" to request.isForMainFrame,
                        "redirect" to request.isRedirect,
                    ),
                )

                if (view != null && request.isForMainFrame) {
                    val targetUa = buildSpotifyWebViewUserAgent(defaultUserAgent, requestUrl)
                    if (view.settings.userAgentString != targetUa) {
                        BrokenLogin.i(
                            bl,
                            "userAgent.switch",
                            BrokenLogin.kv(
                                "host" to request.url?.host,
                                "userAgent" to BrokenLogin.shortUrl(targetUa, 110),
                            ),
                        )
                        view.settings.userAgentString = targetUa
                        view.loadUrl(requestUrl)
                        return true
                    }
                }

                if (requestUrl.startsWith("https://open.spotify.com")) {
                    val spDc = extractSpDcCookie()
                    BrokenLogin.i(
                        bl,
                        "redirect.toOpenSpotify",
                        BrokenLogin.kv("spDc" to BrokenLogin.redact(spDc)),
                    )
                    if (spDc != null && tokenFetchStarted.compareAndSet(false, true)) {
                        Timber.d("SpotifyLogin: sp_dc available at redirect, processing immediately")
                        view?.let(onOpenSpotifySuccess)
                        return true
                    }
                    Timber.d("SpotifyLogin: sp_dc not ready at redirect, deferring to onPageFinished")
                    return false
                }

                return false
            }
        }
    }
}

private fun watchAuthErrors(view: WebView?) {
    if (view == null) return
    val js = """
        (function () {
          try {
            var notify = function () {
              if (!window.MelodyAuthBridge || !document.body) return;
              var text = (document.body.innerText || '').slice(0, 1200);
              window.MelodyAuthBridge.onAuthTextSample(text);
            };
            notify();
            if (!window.__melodyAuthWatcher && document.body && window.MutationObserver) {
              var timer = null;
              window.__melodyAuthWatcher = new MutationObserver(function () {
                if (timer) clearTimeout(timer);
                timer = setTimeout(notify, 250);
              });
              window.__melodyAuthWatcher.observe(document.body, {
                childList: true,
                subtree: true,
                characterData: true
              });
            }
          } catch (e) {}
        })();
    """.trimIndent()
    view.evaluateJavascript(js, null)
}

/**
 * Asks the loaded document what it actually contains (debug builds only via [BrokenLogin]).
 */
private fun probeDom(bl: String, view: WebView?) {
    if (!BrokenLogin.ENABLED || view == null) return

    BrokenLogin.i(
        bl,
        "viewState",
        BrokenLogin.kv(
            "width" to view.width,
            "height" to view.height,
            "alpha" to view.alpha,
            "visibility" to view.visibility,
            "isShown" to view.isShown,
            "attached" to view.isAttachedToWindow,
            "hwAccelerated" to view.isHardwareAccelerated,
            "layerType" to view.layerType,
            "scaleX" to view.scaleX,
            "scaleY" to view.scaleY,
            "translationY" to view.translationY,
            "parent" to (view.parent?.javaClass?.simpleName ?: "NONE"),
        ),
    )
    val js = """
        (function () {
          try {
            var b = document.body;
            var vis = 0, painted = 0, all = document.querySelectorAll('*');
            for (var i = 0; i < all.length; i++) {
              var el = all[i];
              var r = el.getBoundingClientRect();
              if (r.width > 0 && r.height > 0) {
                vis++;
                var cs = getComputedStyle(el);
                if (cs.visibility !== 'hidden' && cs.display !== 'none' && parseFloat(cs.opacity) > 0.01) painted++;
              }
            }
            var mid = document.elementFromPoint(window.innerWidth / 2, window.innerHeight / 2);
            var midDesc = mid ? (mid.tagName + (mid.id ? '#' + mid.id : '') +
                (mid.className && typeof mid.className === 'string'
                  ? '.' + mid.className.trim().split(/\s+/).slice(0, 2).join('.') : '')) : 'null';
            var inp = document.querySelector('input');
            var inpDesc = '-';
            if (inp) {
              var ir = inp.getBoundingClientRect();
              var ics = getComputedStyle(inp);
              inpDesc = Math.round(ir.x) + ',' + Math.round(ir.y) + ' ' +
                Math.round(ir.width) + 'x' + Math.round(ir.height) +
                ' vis=' + ics.visibility + ' op=' + ics.opacity + ' disp=' + ics.display;
            }
            return JSON.stringify({
              readyState: document.readyState,
              bodyChildren: b ? b.children.length : -1,
              textLen: b ? (b.innerText || '').trim().length : -1,
              elements: all.length,
              visibleElements: vis,
              paintedElements: painted,
              centreElement: midDesc,
              firstInput: inpDesc,
              inputs: document.querySelectorAll('input').length,
              buttons: document.querySelectorAll('button').length,
              innerW: window.innerWidth,
              innerH: window.innerHeight,
              bodyH: b ? b.scrollHeight : -1
            });
          } catch (e) {
            return JSON.stringify({ probeError: String(e) });
          }
        })();
    """.trimIndent()
    BrokenLogin.trap(bl, "dom.probe") {
        view.evaluateJavascript(js) { result ->
            BrokenLogin.i(bl, "dom", result?.trim('"')?.replace("\\\"", "\"") ?: "null")
        }
    }
}

/**
 * Undoes the collapsed `<main>` height chain on accounts.spotify.com only when `<main>` actually
 * collapsed below 100px, avoiding touching non-collapsed containers or reCAPTCHA overlays.
 */
private fun applyLoginLayoutFix(bl: String, view: WebView?) {
    if (view == null) return
    val js = """
        (function () {
          try {
            var m = document.querySelector('main');
            if (!m) return JSON.stringify({ skipped: 'no-main' });
            var rect = m.getBoundingClientRect();
            var before = getComputedStyle(m).height;
            if (rect.height >= 100) {
              return JSON.stringify({ mainBefore: before, rectH: rect.height, applied: false });
            }
            var id = 'meld-login-layout-fix';
            if (!document.getElementById(id)) {
              var st = document.createElement('style');
              st.id = id;
              st.textContent =
                'html, body { height: auto !important; min-height: 100% !important; overflow: visible !important; }' +
                'main { position: static !important; height: auto !important;' +
                '       min-height: 100dvh !important; max-height: none !important;' +
                '       overflow: visible !important; }';
              document.head.appendChild(st);
            }
            return JSON.stringify({
              mainBefore: before,
              mainAfter: getComputedStyle(m).height,
              applied: !!document.getElementById(id)
            });
          } catch (e) {
            return JSON.stringify({ probeError: String(e) });
          }
        })();
    """.trimIndent()
    BrokenLogin.trap(bl, "layoutFix") {
        view.evaluateJavascript(js) { result ->
            BrokenLogin.i(bl, "layoutFix", result?.trim('"')?.replace("\\\"", "\"") ?: "null")
        }
    }
}

private fun extractSpDcCookie(): String? {
    val allCookies = CookieManager.getInstance().getCookie("https://open.spotify.com")
    if (allCookies.isNullOrBlank()) return null

    return allCookies.split(";")
        .mapNotNull { cookie ->
            val parts = cookie.trim().split("=", limit = 2)
            if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
        }
        .firstOrNull { it.first == "sp_dc" && it.second.isNotBlank() }
        ?.second
}

private fun extractAndFetchToken(
    view: WebView?,
    context: Context,
    scope: CoroutineScope,
    navController: NavController,
    setProcessing: (Boolean) -> Unit,
    setStatus: (String) -> Unit,
    setError: (Boolean) -> Unit,
    tokenFetchStarted: AtomicBoolean,
) {
    val bl = BrokenLogin.nextId("token")
    val cookieManager = CookieManager.getInstance()
    val allCookies = cookieManager.getCookie("https://open.spotify.com")
    Timber.d("SpotifyLogin: cookies present: ${!allCookies.isNullOrBlank()}")
    BrokenLogin.i(bl, "token.begin", BrokenLogin.describeCookies(allCookies))

    val cookieMap = allCookies?.split(";")
        ?.mapNotNull { cookie ->
            val parts = cookie.trim().split("=", limit = 2)
            if (parts.size == 2 && parts[0].trim().isNotEmpty()) {
                parts[0].trim() to parts[1].trim()
            } else {
                null
            }
        }?.toMap() ?: emptyMap()

    val spDc = cookieMap["sp_dc"]
    if (spDc.isNullOrBlank()) {
        Timber.w("SpotifyLogin: sp_dc not found in cookies (keys: ${cookieMap.keys})")
        BrokenLogin.e(
            bl,
            "token.noCookie",
            BrokenLogin.kv("cookieNames" to cookieMap.keys.joinToString(",").ifEmpty { "NONE" }),
        )
        setProcessing(true)
        setStatus(context.getString(R.string.spotify_login_error_no_cookie))
        setError(true)
        tokenFetchStarted.set(false)
        return
    }

    val spKey = cookieMap["sp_key"] ?: ""
    completeSpotifyLoginWithCookies(
        spDc = spDc,
        spKey = spKey,
        bl = bl,
        context = context,
        scope = scope,
        navController = navController,
        stopWebView = {
            view?.stopLoading()
            view?.loadUrl("about:blank")
        },
        setProcessing = setProcessing,
        setStatus = setStatus,
        setError = setError,
        tokenFetchStarted = tokenFetchStarted,
    )
}

private fun completeSpotifyLoginWithCookies(
    spDc: String,
    spKey: String,
    bl: String,
    context: Context,
    scope: CoroutineScope,
    navController: NavController,
    stopWebView: () -> Unit,
    setProcessing: (Boolean) -> Unit,
    setStatus: (String) -> Unit,
    setError: (Boolean) -> Unit,
    tokenFetchStarted: AtomicBoolean,
) {
    Timber.d("SpotifyLogin: sp_dc found (${spDc.take(8)}...), starting token fetch")

    setProcessing(true)
    setError(false)
    setStatus(context.getString(R.string.spotify_status_verifying))
    stopWebView()

    scope.launch(Dispatchers.IO) {
        try {
            context.dataStore.edit { prefs ->
                prefs[SpotifySpDcKey] = spDc
                prefs[SpotifySpKeyKey] = spKey
            }

            withContext(Dispatchers.Main) {
                setStatus(context.getString(R.string.spotify_status_connecting))
            }
            Timber.d("SpotifyLogin: fetching access token via SpotifyAuth (with TOTP)...")

            val tokenResult = SpotifyAuth.fetchAccessToken(spDc, spKey)
            tokenResult.onFailure { BrokenLogin.fail(bl, "token.fetch", it) }
            val token = tokenResult.getOrThrow()
            Timber.d("SpotifyLogin: token obtained (anonymous=${token.isAnonymous})")
            BrokenLogin.i(
                bl,
                "token.ok",
                BrokenLogin.kv(
                    "anonymous" to token.isAnonymous,
                    "accessToken" to BrokenLogin.redact(token.accessToken),
                    "expiresAt" to token.accessTokenExpirationTimestampMs,
                ),
            )
            Spotify.accessToken = token.accessToken

            withContext(Dispatchers.Main) {
                setStatus(context.getString(R.string.spotify_status_loading_profile))
            }
            Timber.d("SpotifyLogin: fetching user profile...")

            var profileAvatarUrl = ""
            Spotify.me().onSuccess { user ->
                Timber.d("SpotifyLogin: logged in as ${user.displayName} (${user.id})")
                profileAvatarUrl =
                    user.images.maxByOrNull { it.width ?: 0 }?.url
                        ?: user.images.firstOrNull()?.url
                        ?: ""
                context.dataStore.edit { prefs ->
                    prefs[SpotifyUsernameKey] = user.displayName ?: user.id
                    prefs[SpotifyUserIdKey] = user.id
                    prefs[SpotifyAvatarUrlKey] = profileAvatarUrl
                }
            }.onFailure { e ->
                Timber.w(e, "SpotifyLogin: could not fetch profile (non-fatal)")
            }

            context.dataStore.edit { prefs ->
                prefs[SpotifyAccessTokenKey] = token.accessToken
                prefs[SpotifyTokenExpiryKey] = token.accessTokenExpirationTimestampMs
                prefs[EnableSpotifyKey] = true
                if (UseSpotifyHomeKey !in prefs) prefs[UseSpotifyHomeKey] = true
                if (UseSpotifySearchKey !in prefs) prefs[UseSpotifySearchKey] = true
            }

            withContext(Dispatchers.Main) {
                setStatus(context.getString(R.string.spotify_login_success))
            }
            Timber.d("SpotifyLogin: login complete, navigating back")

            delay(300)

            withContext(Dispatchers.Main) {
                navController.navigateUp()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "SpotifyLogin: login failed — ${e.message}")
            BrokenLogin.fail(bl, "login.failed", e)
            val errorMsg = classifyLoginError(context, e)
            withContext(Dispatchers.Main) {
                setStatus(errorMsg)
                setError(true)
            }
            tokenFetchStarted.set(false)
        }
    }
}

private fun classifyLoginError(context: Context, e: Exception): String {
    val msg = e.message.orEmpty()
    return when {
        "anonymous" in msg || "expired" in msg ->
            context.getString(R.string.spotify_login_error_expired)
        "HTTP 403" in msg || "HTTP 401" in msg ->
            context.getString(R.string.spotify_login_error_rejected)
        "gist" in msg.lowercase() || "nuance" in msg.lowercase() ->
            context.getString(R.string.spotify_login_error_network)
        "UnknownHostException" in msg || "timeout" in msg.lowercase() ||
            "SocketTimeoutException" in e.javaClass.simpleName ->
            context.getString(R.string.spotify_login_error_network)
        else ->
            context.getString(R.string.spotify_login_error)
    }
}
