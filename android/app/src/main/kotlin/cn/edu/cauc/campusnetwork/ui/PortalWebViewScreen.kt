package cn.edu.cauc.campusnetwork.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.edu.cauc.campusnetwork.core.AccountProfile
import cn.edu.cauc.campusnetwork.core.CampusEndpoints
import cn.edu.cauc.campusnetwork.core.PortalAutofillScript

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalWebViewScreen(
    portalUrl: String,
    profile: AccountProfile?,
    sessionToken: String,
    autofillStatus: String?,
    localIpv6: String? = null,
    onAutofillFeedback: (String) -> Unit,
    onManualRefill: () -> Unit,
    onClose: () -> Unit,
) {
    var currentUrl by remember(portalUrl) { mutableStateOf(portalUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var manualIpv6Hint by remember { mutableStateOf<String?>(null) }
    val latestProfile by rememberUpdatedState(profile)
    val latestSessionToken by rememberUpdatedState(sessionToken)
    val latestLocalIpv6 by rememberUpdatedState(localIpv6)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "关闭认证页",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "校园网认证",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = currentUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = {
                            manualIpv6Hint = "正在通过认证页访问 test6.ustc.edu.cn 激活 IPv6…"
                            webViewRef?.loadUrl(CampusEndpoints.IPV6_TRIGGER_URL)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.textButtonColors(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("IPv6 激活")
                    }
                    if (profile != null) {
                        TextButton(
                            onClick = {
                                manualIpv6Hint = null
                                onManualRefill()
                                val token = "${sessionToken}-${System.currentTimeMillis()}"
                                val js = PortalAutofillScript.buildScript(
                                    username = profile.username,
                                    password = profile.password,
                                    autoSubmit = profile.autoSubmitEnabled,
                                    sessionToken = token,
                                    localIpv6 = localIpv6,
                                )
                                webViewRef?.evaluateJavascript(js) { res ->
                                    onAutofillFeedback(res.orEmpty())
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.textButtonColors(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("重新填入")
                        }
                    }
                }

                val bannerText = manualIpv6Hint ?: autofillStatus
                AnimatedVisibility(visible = bannerText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = bannerText.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                    val webView = this
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webView, true)
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (!url.isNullOrBlank() && !url.startsWith("about:")) {
                                currentUrl = url
                            }
                            val activeProfile = latestProfile
                            if (activeProfile != null && activeProfile.autoFillEnabled &&
                                url != null && !url.startsWith("about:")
                            ) {
                                val js = PortalAutofillScript.buildScript(
                                    username = activeProfile.username,
                                    password = activeProfile.password,
                                    autoSubmit = activeProfile.autoSubmitEnabled,
                                    sessionToken = latestSessionToken,
                                    localIpv6 = latestLocalIpv6,
                                )
                                view.evaluateJavascript(js) { result ->
                                    onAutofillFeedback(result.orEmpty())
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                val html = """
                                    <!doctype html>
                                    <meta charset="utf-8">
                                    <meta name="color-scheme" content="light dark">
                                    <body style="font:15px/1.6 sans-serif;padding:28px;margin:0;">
                                    <style>@media (prefers-color-scheme: dark){body{background:#12151a;color:#e6e8ec;}a{color:#7cc4ff;}}</style>
                                    <h3>无法打开校园网认证页</h3>
                                    <p>请确认平板已连接 CAUC 校园 WLAN，并重试访问 <a href="$portalUrl">$portalUrl</a>。</p>
                                    </body>
                                """.trimIndent()
                                view.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                            }
                        }
                    }

                    loadUrl(portalUrl)
                    webViewRef = this
                }
            },
            update = { view ->
                webViewRef = view
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenIPv6TriggerWebView(
    triggerNonce: Long,
    profile: AccountProfile?,
    localIpv6: String?,
) {
    if (triggerNonce <= 0L) return

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedNonce by remember { mutableLongStateOf(0L) }
    val latestNonce by rememberUpdatedState(triggerNonce)
    val latestProfile by rememberUpdatedState(profile)
    val latestLocalIpv6 by rememberUpdatedState(localIpv6)

    AndroidView(
        modifier = Modifier
            .size(1.dp)
            .alpha(0f),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                val webView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, true)
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        val activeProfile = latestProfile
                        if (activeProfile != null && activeProfile.autoFillEnabled &&
                            url != null && !url.startsWith("about:")
                        ) {
                            val js = PortalAutofillScript.buildScript(
                                username = activeProfile.username,
                                password = activeProfile.password,
                                autoSubmit = activeProfile.autoSubmitEnabled,
                                sessionToken = "ipv6-$latestNonce",
                                localIpv6 = latestLocalIpv6,
                            )
                            view.evaluateJavascript(js, null)
                        }
                    }
                }
                webViewRef = this
            }
        },
        update = { view ->
            webViewRef = view
        },
    )

    LaunchedEffect(triggerNonce, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (triggerNonce > 0L && lastLoadedNonce != triggerNonce) {
            lastLoadedNonce = triggerNonce
            view.loadUrl("${CampusEndpoints.IPV6_TRIGGER_URL}?_t=$triggerNonce")
        }
    }
}
