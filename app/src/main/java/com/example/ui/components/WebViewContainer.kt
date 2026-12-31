package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.CardinalConfigState
import com.example.data.LiteBotConfigState
import com.example.data.LiteBotTheme
import com.example.data.UrlUtils

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

class WebViewCallbacks(
    val onProgressChanged: (Int) -> Unit,
    val onPageStarted: (String) -> Unit,
    val onPageFinished: (url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    val onNavigationStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    val onError: (String?) -> Unit,
    val onOpenExternalOrNewTab: (String) -> Unit,
    val shouldInterceptUrl: (String) -> Boolean,
    val onFileChooserRequest: (ValueCallback<Array<Uri>>) -> Unit,
    val onLongPressLink: (String) -> Unit,
    val onUrlVisited: (String) -> Unit = {}
)

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
fun createConfiguredWebView(
    context: Context,
    initialUrl: String,
    desktopMode: Boolean,
    callbacksProvider: () -> WebViewCallbacks,
    jsBridge: FunTopJsBridge? = null,
    cardinalConfigProvider: (() -> CardinalConfigState)? = null,
    liteBotConfigProvider: (() -> LiteBotConfigState)? = null
): WebView {
    val webView = WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(Color.parseColor("#09121E"))
        isFocusable = true
        isFocusableInTouchMode = true
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        isVerticalScrollBarEnabled = true
    }

    if (jsBridge != null) {
        webView.addJavascriptInterface(jsBridge, "FunTopBridge")
    }

    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    configureWebSettings(
        webView.settings,
        desktopMode,
        defaultMobileUa = WebSettings.getDefaultUserAgent(context)
    )

    webView.setOnLongClickListener { view ->
        val result = (view as WebView).hitTestResult
        val url = result.extra
        if ((result.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                result.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) &&
            !url.isNullOrBlank() &&
            UrlUtils.isHttpOrHttps(url)
        ) {
            callbacksProvider().onLongPressLink(url)
            true
        } else {
            false
        }
    }

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            val targetUrl = request?.url?.toString() ?: return false
            if (!UrlUtils.isHttpOrHttps(targetUrl)) {
                if (targetUrl.startsWith("intent://", ignoreCase = true)) {
                    val launched = runCatching {
                        val intent = Intent.parseUri(targetUrl, Intent.URI_INTENT_SCHEME).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        if (intent.resolveActivity(context.packageManager) != null) {
                            context.startActivity(intent)
                            true
                        } else {
                            val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                            if (!fallbackUrl.isNullOrBlank()) {
                                view?.loadUrl(fallbackUrl)
                            }
                            true
                        }
                    }.getOrDefault(false)
                    if (launched) return true
                }
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return true
            }
            if (request.isForMainFrame && callbacksProvider().shouldInterceptUrl(targetUrl)) {
                runCatching { CookieManager.getInstance().flush() }
                return true
            }
            return false
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            runCatching { CookieManager.getInstance().flush() }
            if (!url.isNullOrBlank()) {
                view?.tag = url
                callbacksProvider().onPageStarted(url)
                if (view != null && UrlUtils.isFunPayHost(url)) {
                    val liteCfg = liteBotConfigProvider?.invoke() ?: LiteBotConfigState()
                    applyFunTopThemeCss(view, liteCfg)
                }
            }
            callbacksProvider().onNavigationStateChanged(
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false
            )
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            runCatching { CookieManager.getInstance().flush() }
            val finalUrl = url ?: view?.url.orEmpty()
            if (view != null && UrlUtils.isFunPayHost(finalUrl)) {
                view.tag = finalUrl
                val liteCfg = liteBotConfigProvider?.invoke() ?: LiteBotConfigState()
                applyFunTopThemeCss(view, liteCfg)
                cardinalConfigProvider?.invoke()?.let { cfg ->
                    val isLight = liteCfg.selectedTheme.isLight && liteCfg.customBackgroundDataUri.isBlank()
                    view.evaluateJavascript(CardinalJsEngine.buildMenuAndPluginsScript(cfg, isLight), null)
                }
                view.evaluateJavascript(LiteBotJsEngine.buildLiteBotScript(liteCfg), null)
            }
            callbacksProvider().onPageFinished(
                finalUrl,
                view?.title,
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false
            )
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            super.doUpdateVisitedHistory(view, url, isReload)
            if (view != null && !url.isNullOrBlank() && view.tag != url && UrlUtils.isFunPayHost(url)) {
                view.tag = url
                runCatching { CookieManager.getInstance().flush() }
                callbacksProvider().onUrlVisited(url)
                val liteCfg = liteBotConfigProvider?.invoke() ?: LiteBotConfigState()
                applyFunTopThemeCss(view, liteCfg)
                cardinalConfigProvider?.invoke()?.let { cfg ->
                    val isLight = liteCfg.selectedTheme.isLight && liteCfg.customBackgroundDataUri.isBlank()
                    view.evaluateJavascript(CardinalJsEngine.buildMenuAndPluginsScript(cfg, isLight), null)
                }
                view.evaluateJavascript(LiteBotJsEngine.buildLiteBotScript(liteCfg), null)
            }
            callbacksProvider().onNavigationStateChanged(
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false
            )
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
                callbacksProvider().onError(error?.description?.toString())
            }
        }
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            callbacksProvider().onProgressChanged(newProgress)
            callbacksProvider().onNavigationStateChanged(
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false
            )
        }

        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?
        ): Boolean {
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val tempWebView = WebView(context)
            var handled = false
            fun dispatchPopup(popupUrl: String?) {
                if (handled || popupUrl.isNullOrBlank()) return
                handled = true
                callbacksProvider().onOpenExternalOrNewTab(popupUrl)
                tempWebView.post {
                    runCatching {
                        tempWebView.stopLoading()
                        tempWebView.destroy()
                    }
                }
            }
            tempWebView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    v: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    dispatchPopup(request?.url?.toString())
                    return true
                }

                override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                    dispatchPopup(url)
                }
            }
            transport.webView = tempWebView
            resultMsg.sendToTarget()
            return true
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            if (filePathCallback == null) return false
            callbacksProvider().onFileChooserRequest(filePathCallback)
            return true
        }
    }

    webView.loadUrl(initialUrl)
    return webView
}

@SuppressLint("SetJavaScriptEnabled")
fun applyDesktopModeIfNeeded(
    webView: WebView,
    desktopMode: Boolean,
    defaultMobileUa: String
) {
    val targetUa = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
        defaultMobileUa.replace("; wv", "")
    }
    val settings = webView.settings
    if (settings.userAgentString != targetUa || settings.useWideViewPort != true) {
        settings.userAgentString = targetUa
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureWebSettings(
    settings: WebSettings,
    desktopMode: Boolean,
    defaultMobileUa: String
) {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.databaseEnabled = true
    settings.loadsImagesAutomatically = true
    settings.useWideViewPort = true
    settings.loadWithOverviewMode = true
    settings.setSupportZoom(true)
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    settings.setSupportMultipleWindows(true)
    settings.javaScriptCanOpenWindowsAutomatically = true
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    settings.allowFileAccess = false
    settings.allowContentAccess = true
    settings.cacheMode = WebSettings.LOAD_DEFAULT
    settings.offscreenPreRaster = true
    settings.userAgentString = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
        defaultMobileUa.replace("; wv", "")
    }
}

private fun buildScenicWallpaperDataUri(theme: LiteBotTheme): String? {
    val svg = when (theme) {
        LiteBotTheme.FIREWATCH -> """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1080 1920" preserveAspectRatio="xMidYMid slice">
              <defs>
                <linearGradient id="fwSky" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#1E0E2F"/>
                  <stop offset="28%" stop-color="#6B2542"/>
                  <stop offset="56%" stop-color="#D4503B"/>
                  <stop offset="82%" stop-color="#F59E42"/>
                  <stop offset="100%" stop-color="#FCD17A"/>
                </linearGradient>
                <radialGradient id="fwSun" cx="50%" cy="46%" r="36%">
                  <stop offset="0%" stop-color="#FFF2B8" stop-opacity="0.95"/>
                  <stop offset="45%" stop-color="#FDB462" stop-opacity="0.45"/>
                  <stop offset="100%" stop-color="#D4503B" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect width="1080" height="1920" fill="url(#fwSky)"/>
              <circle cx="540" cy="860" r="360" fill="url(#fwSun)"/>
              <circle cx="540" cy="860" r="108" fill="#FFF3C4" opacity="0.9"/>
              <path d="M0 1080 L190 960 L380 1050 L620 920 L840 1030 L1080 940 L1080 1920 L0 1920 Z" fill="#8C2F39" opacity="0.72"/>
              <path d="M0 1240 L220 1120 L470 1210 L710 1090 L930 1190 L1080 1130 L1080 1920 L0 1920 Z" fill="#571B32" opacity="0.88"/>
              <path d="M0 1420 L180 1330 L420 1410 L690 1300 L910 1390 L1080 1320 L1080 1920 L0 1920 Z" fill="#321126"/>
              <path d="M0 1620 L80 1560 L120 1610 L170 1510 L215 1605 L280 1545 L335 1615 L410 1525 L465 1610 L540 1550 L600 1615 L680 1515 L740 1605 L825 1540 L890 1610 L965 1530 L1020 1600 L1080 1560 L1080 1920 L0 1920 Z" fill="#180918"/>
            </svg>
        """.trimIndent()

        LiteBotTheme.RED_MOON -> """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1080 1920" preserveAspectRatio="xMidYMid slice">
              <defs>
                <linearGradient id="rmSky" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#090307"/>
                  <stop offset="45%" stop-color="#220710"/>
                  <stop offset="85%" stop-color="#4A0D1C"/>
                  <stop offset="100%" stop-color="#280710"/>
                </linearGradient>
                <radialGradient id="rmGlow" cx="50%" cy="35%" r="38%">
                  <stop offset="0%" stop-color="#FF3B4E" stop-opacity="0.72"/>
                  <stop offset="50%" stop-color="#B91C1C" stop-opacity="0.28"/>
                  <stop offset="100%" stop-color="#19050B" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect width="1080" height="1920" fill="url(#rmSky)"/>
              <circle cx="540" cy="650" r="420" fill="url(#rmGlow)"/>
              <circle cx="540" cy="650" r="165" fill="#DC2626"/>
              <circle cx="505" cy="615" r="145" fill="#EF4444" opacity="0.55"/>
              <circle cx="180" cy="240" r="2.2" fill="#FDA4AF" opacity="0.7"/>
              <circle cx="340" cy="170" r="1.8" fill="#FECDD3" opacity="0.6"/>
              <circle cx="830" cy="220" r="2.4" fill="#FDA4AF" opacity="0.75"/>
              <circle cx="910" cy="390" r="1.6" fill="#FECDD3" opacity="0.55"/>
              <circle cx="140" cy="480" r="1.9" fill="#FECDD3" opacity="0.55"/>
              <path d="M0 1220 L210 1090 L430 1190 L690 1060 L920 1170 L1080 1100 L1080 1920 L0 1920 Z" fill="#3B0B16" opacity="0.82"/>
              <path d="M0 1410 L260 1290 L520 1395 L790 1280 L1080 1380 L1080 1920 L0 1920 Z" fill="#21060D"/>
              <path d="M0 1600 L70 1525 L125 1595 L185 1495 L235 1590 L310 1530 L370 1600 L440 1510 L500 1595 L580 1535 L645 1600 L725 1500 L790 1590 L870 1525 L930 1595 L1010 1515 L1080 1580 L1080 1920 L0 1920 Z" fill="#0D0306"/>
            </svg>
        """.trimIndent()

        LiteBotTheme.NEW_YEAR -> """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1080 1920" preserveAspectRatio="xMidYMid slice">
              <defs>
                <linearGradient id="nySky" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#050B16"/>
                  <stop offset="45%" stop-color="#0B192E"/>
                  <stop offset="100%" stop-color="#132A47"/>
                </linearGradient>
                <radialGradient id="nyAurora" cx="55%" cy="32%" r="48%">
                  <stop offset="0%" stop-color="#38BDF8" stop-opacity="0.22"/>
                  <stop offset="55%" stop-color="#22D3EE" stop-opacity="0.09"/>
                  <stop offset="100%" stop-color="#050B16" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect width="1080" height="1920" fill="url(#nySky)"/>
              <ellipse cx="560" cy="600" rx="540" ry="380" fill="url(#nyAurora)"/>
              <circle cx="170" cy="220" r="2.2" fill="#E0F2FE" opacity="0.75"/>
              <circle cx="420" cy="140" r="1.8" fill="#FDE68A" opacity="0.7"/>
              <circle cx="760" cy="260" r="2.4" fill="#BAE6FD" opacity="0.8"/>
              <circle cx="920" cy="180" r="1.7" fill="#E0F2FE" opacity="0.65"/>
              <circle cx="290" cy="430" r="1.8" fill="#BAE6FD" opacity="0.5"/>
              <path d="M0 1340 L240 1200 L480 1320 L760 1170 L1080 1300 L1080 1920 L0 1920 Z" fill="#0F233C" opacity="0.85"/>
              <path d="M0 1560 L110 1470 L185 1550 L270 1445 L350 1545 L460 1465 L540 1555 L640 1440 L730 1550 L840 1460 L920 1545 L1010 1470 L1080 1530 L1080 1920 L0 1920 Z" fill="#071220"/>
            </svg>
        """.trimIndent()

        LiteBotTheme.CYBER_FROST -> """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1080 1920" preserveAspectRatio="xMidYMid slice">
              <defs>
                <linearGradient id="cfBg" x1="0" y1="0" x2="1" y2="1">
                  <stop offset="0%" stop-color="#040B14"/>
                  <stop offset="50%" stop-color="#0A1E33"/>
                  <stop offset="100%" stop-color="#081124"/>
                </linearGradient>
                <radialGradient id="cfGlow" cx="50%" cy="40%" r="45%">
                  <stop offset="0%" stop-color="#06B6D4" stop-opacity="0.28"/>
                  <stop offset="60%" stop-color="#8B5CF6" stop-opacity="0.12"/>
                  <stop offset="100%" stop-color="#040B14" stop-opacity="0"/>
                </radialGradient>
              </defs>
              <rect width="1080" height="1920" fill="url(#cfBg)"/>
              <circle cx="540" cy="760" r="520" fill="url(#cfGlow)"/>
              <path d="M0 1460 Q270 1360 540 1460 T1080 1440 L1080 1920 L0 1920 Z" fill="#091D2E" opacity="0.85"/>
            </svg>
        """.trimIndent()

        else -> null
    } ?: return null

    val encoded = android.util.Base64.encodeToString(
        svg.toByteArray(Charsets.UTF_8),
        android.util.Base64.NO_WRAP
    )
    return "data:image/svg+xml;base64,$encoded"
}

fun applyFunTopThemeCss(
    webView: WebView,
    config: LiteBotConfigState = LiteBotConfigState()
) {
    val theme = config.selectedTheme
    val hasCustomBg = config.customBackgroundDataUri.isNotBlank()
    val useLightMode = theme.isLight && !hasCustomBg

    if (useLightMode) {
        val resetJs = """
            (function() {
                try {
                    var oldStyle = document.getElementById('funtop-ny-style');
                    if (oldStyle) oldStyle.remove();
                    var oldBg = document.getElementById('funtop-bg-layer');
                    if (oldBg) oldBg.remove();
                    document.querySelectorAll('[data-funtop-surface]').forEach(function(el) {
                        el.removeAttribute('data-funtop-surface');
                        el.style.removeProperty('background-color');
                        el.style.removeProperty('background-image');
                        el.style.removeProperty('border-color');
                        el.style.removeProperty('color');
                    });
                    document.querySelectorAll('[data-funtop-fg]').forEach(function(el) {
                        el.removeAttribute('data-funtop-fg');
                        el.style.removeProperty('color');
                    });
                    var lightBrand = document.getElementById('funtop-light-brand-style');
                    if (!lightBrand) {
                        lightBrand = document.createElement('style');
                        lightBrand.id = 'funtop-light-brand-style';
                        (document.head || document.documentElement).appendChild(lightBrand);
                    }
                    lightBrand.textContent = `
                        #header .navbar-toggle, header .navbar-toggle, .navbar-default .navbar-toggle {
                            position: relative !important;
                            z-index: 40 !important;
                            float: right !important;
                            margin: 8px 8px 8px 4px !important;
                            flex-shrink: 0 !important;
                        }
                        #header .navbar-toggle.funtop-toggle-user,
                        header .navbar-toggle.funtop-toggle-user {
                            display: inline-flex !important;
                            align-items: center !important;
                            justify-content: center !important;
                            gap: 5px !important;
                            padding: 4px 8px !important;
                            min-height: 36px !important;
                        }
                        .navbar-toggle .user-link-photo,
                        .navbar-toggle .user-link-photo img,
                        .navbar-toggle img {
                            background-color: transparent !important;
                            border-radius: 50% !important;
                            display: inline-block !important;
                            vertical-align: middle !important;
                        }
                        .navbar-toggle .caret {
                            background-color: transparent !important;
                            width: 0 !important;
                            height: 0 !important;
                            display: inline-block !important;
                            vertical-align: middle !important;
                            border-top: 5px solid currentColor !important;
                            border-right: 4px solid transparent !important;
                            border-left: 4px solid transparent !important;
                        }
                        @media (max-width: 767px) {
                            #header .navbar-brand, header .navbar-brand {
                                padding: 12px 4px 12px 8px !important;
                                margin-right: 2px !important;
                                max-width: 112px !important;
                                overflow: hidden !important;
                            }
                            .funtop-brand-badge {
                                font-size: 14px !important;
                                gap: 4px !important;
                                padding: 0 !important;
                            }
                            .funtop-brand-f {
                                width: 19px !important;
                                height: 19px !important;
                                font-size: 11px !important;
                                border-radius: 6px !important;
                            }
                            .funtop-brand-snow { font-size: 11px !important; }
                        }
                        .funtop-brand-badge {
                            display: inline-flex !important; align-items: center !important; gap: 6px !important;
                            font-family: system-ui, -apple-system, sans-serif !important;
                            font-weight: 800 !important; font-size: 18px !important; color: #0F172A !important;
                            text-decoration: none !important;
                        }
                        .funtop-brand-f {
                            display: inline-flex !important; align-items: center !important; justify-content: center !important;
                            width: 24px !important; height: 24px !important; border-radius: 7px !important;
                            background: #2563EB !important; color: #FFFFFF !important; font-weight: 900 !important;
                        }
                        .funtop-brand-top { color: #2563EB !important; }
                        .funtop-brand-snow { color: #0284C7 !important; font-size: 14px !important; }
                    `;
                    function styleLightNavbarToggle() {
                        try {
                            document.querySelectorAll('#header .navbar-toggle, header .navbar-toggle').forEach(function(btn) {
                                if (btn.querySelector('img, .user-link-photo')) {
                                    btn.classList.add('funtop-toggle-user');
                                } else {
                                    btn.classList.remove('funtop-toggle-user');
                                }
                            });
                            document.querySelectorAll('#header input[placeholder], header input[placeholder], .navbar-form input[placeholder], input.search-input[placeholder]').forEach(function(inp) {
                                var ph = (inp.getAttribute('placeholder') || '').trim();
                                var low = ph.toLowerCase();
                                if (low.indexOf('поиск по') === 0) {
                                    inp.setAttribute('placeholder', 'Поиск');
                                } else if (low.indexOf('search among') === 0 || low.indexOf('search by') === 0 || low.indexOf('search in') === 0) {
                                    inp.setAttribute('placeholder', 'Search');
                                }
                            });
                        } catch (e) {}
                    }
                    function fixLightHeaderOverlap() {
                        try {
                            styleLightNavbarToggle();
                            var header = document.getElementById('header') || document.querySelector('header, .navbar');
                            if (!header) return;
                            var toggle = header.querySelector('.navbar-toggle');
                            if (!toggle || !toggle.getBoundingClientRect) return;
                            var tRect = toggle.getBoundingClientRect();
                            if (tRect.width <= 0 || tRect.height <= 0) return;
                            var vw = window.innerWidth || document.documentElement.clientWidth || 360;
                            var rawItems = Array.prototype.slice.call(header.querySelectorAll(
                                '.navbar-brand, .navbar-header > a, .navbar-header > div, .navbar-header > span, ' +
                                '.navbar-header > button, .user-link, .user-link-photo, a[href*="/chat"], ' +
                                'a[href*="/users/"], a[href*="/orders"], .menu-item-chat, .menu-item-notifications'
                            ));
                            var items = rawItems.filter(function(el) {
                                if (el === toggle || el.contains(toggle) || toggle.contains(el)) return false;
                                if (el.closest('.navbar-collapse, .dropdown-menu')) return false;
                                var r = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                                return r && r.width > 0 && r.height > 0 && r.width < vw * 0.7;
                            }).sort(function(a, b) {
                                return b.getBoundingClientRect().right - a.getBoundingClientRect().right;
                            });
                            var safeRightLimit = tRect.left - 6;
                            for (var i = 0; i < items.length; i++) {
                                var el = items[i];
                                var r = el.getBoundingClientRect();
                                var sameRow = Math.abs((r.top + r.height / 2) - (tRect.top + tRect.height / 2)) < 28;
                                if (sameRow && r.right > safeRightLimit && r.left < tRect.right + 4) {
                                    var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                                    if (cs && cs.position === 'absolute') {
                                        var nextRight = Math.max(54, Math.ceil(vw - safeRightLimit));
                                        el.style.setProperty('right', nextRight + 'px', 'important');
                                        safeRightLimit = Math.min(safeRightLimit, vw - nextRight - r.width - 6);
                                    } else if (el.classList.contains('navbar-brand')) {
                                        var maxW = Math.max(68, Math.floor(safeRightLimit - r.left - 6));
                                        el.style.setProperty('max-width', maxW + 'px', 'important');
                                        el.style.setProperty('overflow', 'hidden', 'important');
                                    } else {
                                        var shift = Math.ceil(r.right - safeRightLimit);
                                        if (shift > 0 && shift < 140) {
                                            el.style.setProperty('transform', 'translateX(-' + shift + 'px)', 'important');
                                            safeRightLimit = Math.min(safeRightLimit, r.left - shift - 6);
                                        }
                                    }
                                }
                            }
                        } catch (e) {}
                    }
                    fixLightHeaderOverlap();
                    if (!window.__funTopLightResizeHooked) {
                        window.__funTopLightResizeHooked = true;
                        window.addEventListener('resize', function() {
                            setTimeout(fixLightHeaderOverlap, 100);
                        });
                    }
                    if (!window.__funTopCookieHooked) {
                        window.__funTopCookieHooked = true;
                        document.addEventListener('submit', function() {
                            setTimeout(function() {
                                if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                            }, 350);
                        }, true);
                        if (window.fetch) {
                            var origFetch = window.fetch;
                            window.fetch = function(input) {
                                var urlStr = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
                                var p = origFetch.apply(this, arguments);
                                if (urlStr && (urlStr.indexOf('/account') !== -1 || urlStr.indexOf('/login') !== -1 ||
                                    urlStr.indexOf('/register') !== -1 || urlStr.indexOf('/lots') !== -1)) {
                                    p.then(function() {
                                        if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                                    }).catch(function() {});
                                }
                                return p;
                            };
                        }
                        if (window.XMLHttpRequest && window.XMLHttpRequest.prototype) {
                            var origSend = window.XMLHttpRequest.prototype.send;
                            window.XMLHttpRequest.prototype.send = function() {
                                this.addEventListener('loadend', function() {
                                    var rUrl = this.responseURL || '';
                                    if (rUrl.indexOf('/account') !== -1 || rUrl.indexOf('/login') !== -1 ||
                                        rUrl.indexOf('/register') !== -1 || rUrl.indexOf('/lots') !== -1) {
                                        if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                                    }
                                });
                                return origSend.apply(this, arguments);
                            };
                        }
                    }
                } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(resetJs, null)
        return
    }

    val bgHex = theme.bgHex
    val surfaceHex = theme.surfaceHex
    val panelHex = theme.panelHex
    val glassBgCss = theme.glassBgCss
    val borderHex = theme.borderHex
    val headerStartHex = theme.headerStartHex
    val headerMidHex = theme.headerMidHex
    val accentHex = theme.accentHex
    val accentBorderHex = theme.accentBorderHex
    val linkHex = theme.linkHex
    val brandIcon = if (theme == LiteBotTheme.NEW_YEAR) "❄️" else "⚡"

    val wallpaperUri = if (hasCustomBg) {
        config.customBackgroundDataUri
    } else {
        buildScenicWallpaperDataUri(theme).orEmpty()
    }
    val hasWallpaper = wallpaperUri.isNotBlank()
    val dimAlpha = if (hasCustomBg) {
        String.format(java.util.Locale.US, "%.2f", config.backgroundDimPercent / 100.0)
    } else {
        "0.12"
    }
    val outerBgRule = if (hasWallpaper) "transparent" else bgHex
    val cardBgRule = if (hasWallpaper) glassBgCss else surfaceHex
    val panelBgRule = if (hasWallpaper) glassBgCss else panelHex
    // Never use backdrop-filter: blur() on hundreds of scrollable cards; it causes severe GPU/compositor lag in Android WebView.
    val backdropRule = ""
    val bgLayerImageRule = if (hasWallpaper) {
        "background-color: $bgHex !important; background-image: linear-gradient(rgba(8, 10, 16, $dimAlpha), rgba(8, 10, 16, $dimAlpha)), url(\"$wallpaperUri\") !important; background-size: cover !important; background-position: center center !important; background-repeat: no-repeat !important;"
    } else {
        "background-color: $bgHex !important; background-image: none !important;"
    }

    val js = """
        (function() {
            try {
                var oldLight = document.getElementById('funtop-light-brand-style');
                if (oldLight) oldLight.remove();
                if (document.body) {
                    var bgLayer = document.getElementById('funtop-bg-layer');
                    if (!bgLayer) {
                        bgLayer = document.createElement('div');
                        bgLayer.id = 'funtop-bg-layer';
                        document.body.insertBefore(bgLayer, document.body.firstChild);
                    }
                }
                var style = document.getElementById('funtop-ny-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'funtop-ny-style';
                }
                var nextCss = `
                    :root {
                        color-scheme: dark !important;
                    }
                    html {
                        background-color: $bgHex !important;
                    }
                    body {
                        background: transparent !important;
                        background-color: transparent !important;
                        color: #F1F5F9 !important;
                        min-height: 100vh !important;
                        position: relative !important;
                        z-index: 0 !important;
                        line-height: 1.45 !important;
                        -webkit-font-smoothing: antialiased !important;
                    }
                    #funtop-bg-layer {
                        position: fixed !important;
                        top: 0 !important;
                        left: 0 !important;
                        width: 100vw !important;
                        height: 100vh !important;
                        z-index: -1 !important;
                        pointer-events: none !important;
                        transform: translate3d(0, 0, 0) !important;
                        $bgLayerImageRule
                    }
                    p, span, div, a, li, td, th {
                        line-height: inherit;
                    }
                    .wrapper, .content-wrapper, .page-content, .page-content-full, .content-full,
                    #content, .content-with-cd, .promo-cd, .promo-games, .promo-games-all,
                    .promo-game-list, .promo-game-list-header, .promo-games-filter,
                    .showcase, .showcase-header, .showcase-body, .showcase-top, .showcase-controls,
                    .content-showcase, .cd-showcase, .lot-showcase,
                    .showcase-filters, .showcase-filters-form, .showcase-filters-wrap,
                    .showcase-filters-inner, .lot-fields, .filter-block, .filter-box,
                    .filters, .filters-form, .filters-wrap, .cd-filters, .tc-filters,
                    .chat-full, .chat-float, .chat-container, .chat-wrap, .chat-wrapper,
                    .chat-contacts, .chat-contacts-wrap, .chat-contacts-header, .chat-contacts-body,
                    .chat-detail, .chat-detail-wrap, .chat-panel, .chat-panel-header, .chat-panel-body,
                    .contact-list, .contact-list-wrap, .contact-list-empty, .chat-bookmarks,
                    article, .article, .content-block, .content-body, .content-text, .content-desc,
                    .content-info, .content-inner, .content-seo, .content-footer,
                    .seo, .seo-text, .seo-block, .seo-content, .promo-text, .promo-seo, .promo-desc,
                    .game-desc, .game-description, .showcase-desc, .showcase-description,
                    .showcase-text, .showcase-seo, .lot-desc, .page-desc, .page-text,
                    .text-block, .text-content, .info-block, .description-block,
                    .wrapper-content, .wrapper-footer, .footer-text, .footer-seo, .footer-top,
                    .cd-seo, .cd-text, .cd-desc, .cd-block,
                    [class*="seo"], [class*="description"], [class*="content-block"],
                    [class*="content-body"], [class*="text-block"],
                    .container, .container-fluid, .row, main, section, .bg-light, .bg-white {
                        background: $outerBgRule !important;
                        background-color: $outerBgRule !important;
                        background-image: none !important;
                        color: #F1F5F9 !important;
                    }
                    article p, article li, article ol, article ul,
                    .content-block p, .content-block li, .content-body p, .content-body li,
                    .content-text p, .content-text li, .seo-text p, .seo-text li,
                    [class*="seo"] p, [class*="seo"] li, [class*="description"] p, [class*="description"] li,
                    .footer-text p, .footer-seo p, .text-block p, .text-block li {
                        color: #CBD5E1 !important;
                    }
                    /* FunPay Lootery / Lottery dark theme adaptation */
                    html.funtop-lootery-page,
                    html.funtop-lootery-page body,
                    html.funtop-lootery-page .wrapper,
                    html.funtop-lootery-page .content-wrapper,
                    html.funtop-lootery-page #content,
                    html.funtop-lootery-page main,
                    html.funtop-lootery-page section,
                    html.funtop-lootery-page [class*="lootery"]:not(img):not(svg):not(button):not(a),
                    html.funtop-lootery-page [class*="lottery"]:not(img):not(svg):not(button):not(a),
                    html.funtop-lootery-page [class*="raffle"]:not(img):not(svg):not(button):not(a) {
                        background-color: transparent !important;
                        color: #F1F5F9 !important;
                    }
                    html.funtop-lootery-page .funtop-lootery-card {
                        background: $cardBgRule !important;
                        background-color: $cardBgRule !important;
                        background-image: none !important;
                        border: 1px solid $borderHex !important;
                        border-radius: 16px !important;
                        color: #F1F5F9 !important;
                    }
                    html.funtop-lootery-page .funtop-lootery-bg-img {
                        filter: brightness(0.16) saturate(0.75) !important;
                        opacity: 0.55 !important;
                    }
                    html.funtop-lootery-page .funtop-dark-overlay::before,
                    html.funtop-lootery-page .funtop-dark-overlay::after {
                        background: transparent !important;
                        background-color: transparent !important;
                        background-image: none !important;
                    }
                    html.funtop-lootery-page h1,
                    html.funtop-lootery-page h2,
                    html.funtop-lootery-page h3,
                    html.funtop-lootery-page h4,
                    html.funtop-lootery-page [class*="title"],
                    html.funtop-lootery-page [class*="heading"] {
                        color: #F8FAFC !important;
                        text-shadow: 0 2px 10px rgba(0, 0, 0, 0.72) !important;
                    }
                    html.funtop-lootery-page p,
                    html.funtop-lootery-page li,
                    html.funtop-lootery-page [class*="subtitle"],
                    html.funtop-lootery-page [class*="text"] {
                        color: #E2E8F0 !important;
                        text-shadow: 0 1px 6px rgba(0, 0, 0, 0.55) !important;
                    }
                    html.funtop-lootery-page #content a.btn,
                    html.funtop-lootery-page #content button:not(.funtop-lite-emoji-btn):not(.funtop-macro-chip):not(.navbar-toggle),
                    html.funtop-lootery-page .funtop-lootery-cta {
                        background: linear-gradient(135deg, $accentHex 0%, $headerStartHex 100%) !important;
                        background-color: $accentHex !important;
                        background-image: linear-gradient(135deg, $accentHex 0%, $headerStartHex 100%) !important;
                        border: 1.5px solid $accentBorderHex !important;
                        color: #FFFFFF !important;
                        text-shadow: none !important;
                        font-weight: 800 !important;
                    }
                    /* Rock-solid, completely opaque Cookie Consent & Modal Shield (overrides .container/.row transparency) */
                    .cookie-warning, .cookie-banner, .cookies-warning,
                    [class*="cookie-warning"], [class*="cookie-banner"],
                    div[id*="cookie-warning"], div[id*="cookie-banner"],
                    .modal-cookie, .cookies-policy, .cookie-popup,
                    [class*="cookie-consent"], [class*="consent-banner"],
                    div[class*="cookie"]:not(.wrapper):not(.content-wrapper),
                    section[class*="cookie"]:not(.wrapper),
                    div[id*="cookie"]:not(#content),
                    div[class*="consent"]:not(.wrapper),
                    .cc-window, .fc-consent-root,
                    .modal-dialog .modal-content, [role="dialog"],
                    .funtop-opaque-banner {
                        background: $panelHex !important;
                        background-color: $panelHex !important;
                        border: 1.5px solid $borderHex !important;
                        border-radius: 16px !important;
                        box-shadow: 0 20px 60px rgba(0, 0, 0, 0.96) !important;
                        color: #F8FAFC !important;
                        z-index: 2147483647 !important;
                        opacity: 1 !important;
                    }
                    [class*="cookie"] .container, [class*="cookie"] .container-fluid, [class*="cookie"] .row,
                    [id*="cookie"] .container, [id*="cookie"] .container-fluid, [id*="cookie"] .row,
                    [class*="consent"] .container, [class*="consent"] .container-fluid, [class*="consent"] .row,
                    [id*="consent"] .container, [id*="consent"] .container-fluid, [id*="consent"] .row,
                    .modal-content .container, .modal-content .row,
                    [role="dialog"] .container, [role="dialog"] .row,
                    .funtop-opaque-banner .container, .funtop-opaque-banner .container-fluid, .funtop-opaque-banner .row {
                        background: $panelHex !important;
                        background-color: $panelHex !important;
                    }
                    .cookie-warning p, .cookie-banner p, .cookies-warning p,
                    div[class*="cookie"] p, div[class*="consent"] p,
                    .funtop-opaque-banner p {
                        color: #F8FAFC !important;
                    }
                    .cookie-warning a, .cookie-banner a, div[class*="cookie"] a:not(.btn), div[class*="consent"] a:not(.btn), .funtop-opaque-banner a:not(.btn) {
                        color: $linkHex !important;
                    }
                    .cookie-warning .btn, .cookie-banner .btn,
                    div[class*="cookie"] .btn, div[class*="consent"] .btn,
                    .funtop-opaque-banner .btn, .funtop-opaque-banner button {
                        font-weight: 700 !important;
                        border-radius: 10px !important;
                    }
                    #header, header, .navbar, .navbar-default, .navbar-header {
                        background: linear-gradient(90deg, $headerStartHex 0%, $headerMidHex 55%, $bgHex 100%) !important;
                        border-bottom: none !important;
                        box-shadow: 0 3px 18px rgba(0, 0, 0, 0.48) !important;
                    }
                    .navbar-collapse, .navbar-default .navbar-collapse,
                    .navbar-collapse .navbar-nav,
                    .navbar-collapse .navbar-nav > li, .navbar-collapse .navbar-nav > li > a,
                    .navbar-default .navbar-nav > .open > a,
                    .navbar-default .navbar-nav > .open > a:focus,
                    .navbar-default .navbar-nav > .open > a:hover,
                    .dropdown-menu, .dropdown-menu > li, .dropdown-menu > li > a,
                    .navbar-nav .open .dropdown-menu, .navbar-nav .open .dropdown-menu > li > a {
                        background-color: $cardBgRule !important;
                        $backdropRule
                        border-color: $borderHex !important;
                        color: #F1F5F9 !important;
                    }
                    .navbar-collapse .navbar-nav > li > a *:not(.funtop-cardinal-badge):not(.funtop-lite-badge):not(.funtop-lite-nick-fx):not(.badge),
                    .dropdown-menu > li > a *:not(.funtop-cardinal-badge):not(.funtop-lite-badge):not(.funtop-lite-nick-fx):not(.badge) {
                        color: #F1F5F9 !important;
                    }
                    .user-link-name:not(.funtop-lite-nick-fx),
                    .media-user-name:not(.funtop-lite-nick-fx),
                    .user-link-name:not(.funtop-lite-nick-fx) * {
                        color: #F8FAFC !important;
                    }
                    .user-link-desc {
                        color: #CBD5E1 !important;
                    }
                    #header .navbar-header > a, #header .navbar-header > div > a {
                        background-color: transparent !important;
                        border-color: transparent !important;
                    }
                    .dropdown-menu > li > a:hover, .navbar-nav > li > a:hover {
                        background-color: $panelBgRule !important;
                        color: #FFFFFF !important;
                    }
                    .tc, .tc-item, .offer-list, .panel, .panel-default, .panel-heading, .panel-body,
                    .card, .well, .modal-content, .modal-header, .modal-body, .modal-footer,
                    .list-group-item, .chat, .chat-header, .chat-form, .chat-empty, .chat-not-available,
                    .contact-item, a.contact-item, .promo-game-item,
                    .table, .table > tbody > tr, .table > tbody > tr > td, .table > thead > tr > th,
                    .alert, .popover, .tooltip-inner, .breadcrumb {
                        background-color: $cardBgRule !important;
                        $backdropRule
                        border-color: $borderHex !important;
                        color: #F1F5F9 !important;
                    }
                    .contact-list {
                        border-color: rgba(255, 255, 255, 0.06) !important;
                        padding: 4px 0 !important;
                    }
                    .contact-item, a.contact-item {
                        background-color: transparent !important;
                        border: none !important;
                        border-bottom: none !important;
                        border-radius: 12px !important;
                        margin: 2px 8px !important;
                        padding: 10px 10px !important;
                        transition: background-color 0.15s ease !important;
                    }
                    .contact-item:hover, a.contact-item:hover,
                    .contact-item.active, a.contact-item.active,
                    .contact-item.unread, a.contact-item.unread {
                        background-color: rgba(43, 45, 49, 0.85) !important;
                    }
                    .contact-item.active, a.contact-item.active {
                        background-color: rgba(64, 66, 73, 0.90) !important;
                        box-shadow: inset 3px 0 0 $accentHex !important;
                    }
                    .contact-item-name:not(.funtop-lite-nick-fx),
                    .contact-item-name:not(.funtop-lite-nick-fx) * {
                        color: #F2F3F5 !important;
                        font-weight: 700 !important;
                    }
                    .contact-item-message {
                        color: #949BA4 !important;
                    }
                    .contact-item.unread .contact-item-message {
                        color: #F2F3F5 !important;
                        font-weight: 600 !important;
                    }
                    .contact-item-time {
                        color: #949BA4 !important;
                        font-size: 11px !important;
                    }
                    .contact-item-photo, .contact-item-photo img {
                        background-color: transparent !important;
                        border-radius: 50% !important;
                    }
                    /* Discord-style Chat Window */
                    .chat {
                        background-color: rgba(24, 25, 30, 0.82) !important;
                        border-color: rgba(255, 255, 255, 0.07) !important;
                        border-radius: 16px !important;
                        overflow: hidden !important;
                    }
                    .chat-header {
                        background-color: rgba(28, 29, 34, 0.95) !important;
                        border-bottom: 1px solid rgba(255, 255, 255, 0.08) !important;
                        padding: 8px 10px !important;
                    }
                    .chat-header .btn, .chat-header button,
                    .chat-header a.btn {
                        background: rgba(255, 255, 255, 0.08) !important;
                        background-color: rgba(255, 255, 255, 0.08) !important;
                        background-image: none !important;
                        border: none !important;
                        box-shadow: none !important;
                        border-radius: 999px !important;
                        color: #DBDEE1 !important;
                        min-width: 36px !important;
                        min-height: 36px !important;
                    }
                    .chat-header .btn.btn-primary, .chat-header .btn.btn-info,
                    .chat-header .btn.btn-success {
                        background: rgba(88, 101, 242, 0.25) !important;
                        background-color: rgba(88, 101, 242, 0.25) !important;
                        color: #FFFFFF !important;
                    }
                    .chat-header .media-left img,
                    .chat-header .avatar-photo,
                    .chat-header .avatar-photo img {
                        border-radius: 50% !important;
                    }
                    .chat-message-container, .chat-message-list, .chat-msg-list,
                    .chat-msg-item, .chat-message, .chat-msg-body, .chat-date-block {
                        background-color: transparent !important;
                        border-color: rgba(255, 255, 255, 0.08) !important;
                        color: #DBDEE1 !important;
                    }
                    .chat-msg-item, .chat-message {
                        padding: 5px 12px !important;
                        border-radius: 10px !important;
                    }
                    .chat-msg-item .media-left img,
                    .chat-msg-item .avatar-photo,
                    .chat-msg-item .avatar-photo img {
                        border-radius: 50% !important;
                    }
                    .chat-msg-text {
                        color: #DBDEE1 !important;
                        line-height: 1.42 !important;
                        font-size: 14px !important;
                    }
                    .chat-msg-item.chat-msg-system .chat-msg-body,
                    .chat-message-item-system .chat-msg-body {
                        background-color: rgba(35, 36, 40, 0.90) !important;
                        border: 1px solid rgba(255, 255, 255, 0.08) !important;
                        border-radius: 14px !important;
                        padding: 9px 12px !important;
                        margin: 2px 0 !important;
                    }
                    .chat-msg-date, .chat-date, .chat-date-block {
                        color: #949BA4 !important;
                        font-size: 11px !important;
                        font-weight: 500 !important;
                    }
                    .chat-msg-list hr, .chat-message-list hr, .chat hr {
                        border: none !important;
                        border-top: 1px solid rgba(255, 255, 255, 0.10) !important;
                        background-color: transparent !important;
                    }
                    .chat-date, .chat-date-block, .chat-date-title, .chat-date-separator,
                    .chat-message-date, .chat-msg-date-block, .chat-msg-date-title,
                    .chat-msg-group-date, .chat-group-date, .chat-divider,
                    [class*="chat-date"], [class*="chat-message-date"], [class*="msg-group-date"],
                    [class*="date-divider"], [class*="date-separator"] {
                        background: transparent !important;
                        background-color: transparent !important;
                        border-color: rgba(255, 255, 255, 0.10) !important;
                        color: #949BA4 !important;
                        font-size: 12px !important;
                        font-weight: 600 !important;
                    }
                    .chat-date > span, .chat-date-block > span, .chat-date-title > span,
                    .chat-date-separator > span, .chat-message-date > span,
                    .chat-msg-date-block > span, .chat-msg-date-title > span,
                    .chat-msg-group-date > span, .chat-group-date > span, .chat-divider > span,
                    [class*="chat-date"] > span, [class*="chat-message-date"] > span,
                    [class*="msg-group-date"] > span, [class*="date-divider"] > span,
                    [class*="date-separator"] > span,
                    .chat-date-block > div, .chat-message-date > div, .chat-msg-date-title {
                        background: #18191E !important;
                        background-color: #18191E !important;
                        border: none !important;
                        border-radius: 999px !important;
                        color: #949BA4 !important;
                        font-size: 12px !important;
                        font-weight: 600 !important;
                        padding: 2px 10px !important;
                    }
                    .chat-date::before, .chat-date::after,
                    .chat-date-block::before, .chat-date-block::after,
                    .chat-date-title::before, .chat-date-title::after,
                    .chat-message-date::before, .chat-message-date::after,
                    .chat-msg-date-block::before, .chat-msg-date-block::after,
                    .chat-msg-date-title::before, .chat-msg-date-title::after,
                    .chat-msg-group-date::before, .chat-msg-group-date::after,
                    [class*="chat-date"]::before, [class*="chat-date"]::after,
                    [class*="chat-message-date"]::before, [class*="chat-message-date"]::after,
                    [class*="date-divider"]::before, [class*="date-divider"]::after,
                    [class*="date-separator"]::before, [class*="date-separator"]::after,
                    .funtop-dark-divider::before, .funtop-dark-divider::after {
                        background-color: rgba(255, 255, 255, 0.12) !important;
                        border-color: rgba(255, 255, 255, 0.12) !important;
                    }
                    /* Discord-style Floating Pill Composer */
                    .chat-form {
                        background: transparent !important;
                        background-color: transparent !important;
                        border: none !important;
                        border-top: 1px solid rgba(255, 255, 255, 0.06) !important;
                        padding: 6px 10px 10px 10px !important;
                    }
                    .chat-form form,
                    .chat-form-input,
                    .chat-form .input-group {
                        display: flex !important;
                        align-items: center !important;
                        gap: 6px !important;
                        background: rgba(43, 45, 49, 0.94) !important;
                        background-color: rgba(43, 45, 49, 0.94) !important;
                        border: 1px solid rgba(255, 255, 255, 0.09) !important;
                        border-radius: 26px !important;
                        padding: 4px 6px !important;
                        box-shadow: 0 2px 12px rgba(0, 0, 0, 0.35) !important;
                        width: 100% !important;
                        box-sizing: border-box !important;
                    }
                    .chat-form .chat-form-input,
                    .chat-form form .chat-form-input,
                    .chat-form form .form-group,
                    .chat-form .chat-form-btn {
                        margin: 0 !important;
                        border: none !important;
                        background: transparent !important;
                        background-color: transparent !important;
                        box-shadow: none !important;
                    }
                    .chat-form .form-group,
                    .chat-form .chat-form-input {
                        flex: 1 1 auto !important;
                        min-width: 0 !important;
                        padding: 0 !important;
                    }
                    .chat-form textarea,
                    .chat-form input[type="text"],
                    .chat-form .form-control {
                        background: transparent !important;
                        background-color: transparent !important;
                        border: none !important;
                        box-shadow: none !important;
                        outline: none !important;
                        color: #F2F3F5 !important;
                        font-size: 14px !important;
                        padding: 8px 8px !important;
                        margin: 0 !important;
                        min-height: 36px !important;
                        resize: none !important;
                        width: 100% !important;
                    }
                    .chat-form textarea::placeholder,
                    .chat-form input::placeholder {
                        color: #949BA4 !important;
                    }
                    .chat-form button,
                    .chat-form .btn,
                    .chat-form label.btn,
                    .chat-form .chat-btn-image,
                    .chat-form .chat-btn-send {
                        width: 36px !important;
                        height: 36px !important;
                        min-width: 36px !important;
                        min-height: 36px !important;
                        padding: 0 !important;
                        margin: 0 !important;
                        border-radius: 50% !important;
                        border: none !important;
                        box-shadow: none !important;
                        background: rgba(255, 255, 255, 0.09) !important;
                        background-color: rgba(255, 255, 255, 0.09) !important;
                        background-image: none !important;
                        color: #DBDEE1 !important;
                        display: inline-flex !important;
                        align-items: center !important;
                        justify-content: center !important;
                        flex-shrink: 0 !important;
                    }
                    .chat-form button[type="submit"],
                    .chat-form .chat-btn-send,
                    .chat-form .btn-primary,
                    .chat-form .btn-info {
                        background: $accentHex !important;
                        background-color: $accentHex !important;
                        background-image: none !important;
                        color: #FFFFFF !important;
                    }
                    .chat-msg-author:not(.funtop-lite-nick-fx),
                    .chat-header .media-user-name:not(.funtop-lite-nick-fx) {
                        color: #F2F3F5 !important;
                        font-weight: 700 !important;
                    }
                    .chat-header .media-user-status {
                        color: #CBD5E1 !important;
                    }
                    .profile-header, .user-header, .user-profile-header, .cd-s, .page-header {
                        background-color: $cardBgRule !important;
                        $backdropRule
                        border: 1px solid $borderHex !important;
                        border-radius: 14px !important;
                        padding: 12px 14px !important;
                    }
                    .nav-tabs {
                        border-bottom: 1px solid $borderHex !important;
                    }
                    .nav-tabs > li > a, .nav-pills > li > a {
                        background-color: transparent !important;
                        border: none !important;
                        border-bottom: 2px solid transparent !important;
                        color: #CBD5E1 !important;
                    }
                    .counter-item, a.counter-item, .counter-list a,
                    .pagination > li > a, .pagination > li > span {
                        background-color: $panelBgRule !important;
                        $backdropRule
                        border: 1px solid $borderHex !important;
                        color: #F1F5F9 !important;
                    }
                    .counter-item *, a.counter-item * {
                        color: #F1F5F9 !important;
                    }
                    .counter-item .counter-param, a.counter-item .counter-param,
                    .counter-item .counter-value, a.counter-item .counter-value {
                        color: #9FB4CE !important;
                    }
                    .nav-tabs > li.active > a, .nav-tabs > li.active > a:focus, .nav-tabs > li.active > a:hover,
                    .nav-pills > li.active > a, .nav-pills > li.active > a:focus {
                        background-color: transparent !important;
                        border: none !important;
                        border-bottom: 2.5px solid $linkHex !important;
                        color: #FFFFFF !important;
                    }
                    .counter-item.active, a.counter-item.active,
                    .counter-item:hover, a.counter-item:hover,
                    .pagination > .active > a, .pagination > .active > span {
                        background-color: $accentHex !important;
                        border-color: $accentBorderHex !important;
                        color: #FFFFFF !important;
                    }
                    .counter-item.active *, a.counter-item.active * {
                        color: #FFFFFF !important;
                    }
                    .tc-item:hover, .list-group-item:hover, .table-hover > tbody > tr:hover {
                        background-color: $panelBgRule !important;
                    }
                    input, textarea, select, .form-control, .search-input, .input-group-addon {
                        background-color: $panelHex !important;
                        color: #F8FAFC !important;
                        border-color: $borderHex !important;
                    }
                    input::placeholder, textarea::placeholder {
                        color: #94A3B8 !important;
                    }
                    a, .game-title, .promo-game-item a {
                        color: $linkHex !important;
                    }
                    a[href*="t.me"], a[href*="telegram"], a[href*="t.me"] *, a[href*="telegram"] *,
                    .promo-cd a:not(.counter-item), .promo-cd a:not(.counter-item) *,
                    [class*="promo-cd"] a:not(.counter-item), [class*="promo-cd"] a:not(.counter-item) *,
                    .promo-cd-tg, .promo-cd-tg *, .tg-circle, .tg-circle * {
                        color: #FFFFFF !important;
                    }
                    .promo-game-item {
                        border-radius: 14px !important;
                        overflow: hidden !important;
                        padding: 10px 12px !important;
                        border: 1px solid $borderHex !important;
                        background-color: $cardBgRule !important;
                        $backdropRule
                        margin-bottom: 8px !important;
                    }
                    h1, h2, h3, h4, .h1, .h2, .h3, .promo-header, .text-bold, strong, b {
                        color: #F8FAFC !important;
                        background-color: transparent !important;
                        border-color: $borderHex !important;
                    }
                    label, .control-label, .form-group p, .help-block, .auth-form p,
                    .text-muted, .tc-server, .tc-side, .promo-game-links, small {
                        color: #CBD5E1 !important;
                    }
                    /* Active button & filter chip styles are declared after .btn-default below so they always win */
                    .showcase-filters, .showcase-filters-form, .showcase-filters-wrap,
                    .showcase-filters-inner {
                        max-width: 100% !important;
                        width: 100% !important;
                        box-sizing: border-box !important;
                        overflow-x: visible !important;
                    }
                    .showcase-filters .row, .showcase-filters .form-group {
                        margin-left: 0 !important;
                        margin-right: 0 !important;
                        padding-left: 0 !important;
                        padding-right: 0 !important;
                        max-width: 100% !important;
                        width: 100% !important;
                        box-sizing: border-box !important;
                    }
                    .showcase-filters .btn-group,
                    .showcase-filters [data-toggle="buttons"],
                    .showcase-filters .lot-field-radio,
                    .showcase-filters .inline-block-list,
                    .showcase-filters .showcase-filter-buttons {
                        display: flex !important;
                        flex-wrap: nowrap !important;
                        align-items: center !important;
                        gap: 6px !important;
                        width: 100% !important;
                        max-width: 100% !important;
                        box-sizing: border-box !important;
                        overflow-x: auto !important;
                        overflow-y: hidden !important;
                        -webkit-overflow-scrolling: touch !important;
                        scrollbar-width: none !important;
                        padding: 2px 2px 4px 2px !important;
                    }
                    .showcase-filters .btn-group::-webkit-scrollbar,
                    .showcase-filters [data-toggle="buttons"]::-webkit-scrollbar,
                    .showcase-filters .lot-field-radio::-webkit-scrollbar,
                    .showcase-filters .inline-block-list::-webkit-scrollbar,
                    .showcase-filters .showcase-filter-buttons::-webkit-scrollbar {
                        display: none !important;
                    }
                    .showcase-filters .btn-group > .btn,
                    .showcase-filters [data-toggle="buttons"] > .btn,
                    .showcase-filters .lot-field-radio > .btn,
                    .showcase-filters .lot-field-radio label.btn,
                    .showcase-filters .inline-block-list > a,
                    .showcase-filters .inline-block-list > button,
                    .showcase-filters .inline-block-list > label {
                        flex: 0 0 auto !important;
                        white-space: nowrap !important;
                        margin: 0 !important;
                        border-radius: 7px !important;
                        box-sizing: border-box !important;
                    }
                    .btn-default:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active):not([aria-pressed="true"]):not([aria-selected="true"]),
                    a.btn-default:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active),
                    button.btn-default:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active),
                    .btn-white:not(.active):not(.selected),
                    .btn-light:not(.active):not(.selected),
                    .btn-gray:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active),
                    .btn-grey:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active),
                    .btn-secondary:not(.active):not(.selected),
                    .btn-group .btn:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active):not([aria-pressed="true"]):not(.btn-primary):not(.btn-info):not(.btn-success):not(.btn-danger):not(.btn-warning):not(.btn-dark):not(.btn-black),
                    .showcase-filters .btn:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active):not([aria-pressed="true"]):not(.btn-primary):not(.btn-info):not(.btn-success):not(.btn-danger):not(.btn-warning):not(.btn-dark):not(.btn-black),
                    .showcase-filters label.btn:not(.active):not(.selected):not(.is-active):not(.funtop-chip-active),
                    .showcase-filters .lot-field-radio label:not(.active):not(.selected):not(.funtop-chip-active),
                    .showcase-filters .checkbox:not(.checkbox-switch), .showcase-filters .switch,
                    .lot-field-checkbox, .lot-field-switch, .filter-switch, .form-switch {
                        background-color: $panelHex !important;
                        background-image: none !important;
                        border-color: $borderHex !important;
                        color: #F1F5F9 !important;
                    }
                    .btn-primary, .btn-info, .btn-dark, .btn-black,
                    .btn-default.active, .btn-gray.active, .btn-grey.active,
                    .btn-group .btn.active, .btn-group .btn.selected, .btn-group > label.active,
                    .btn-group > .btn:has(input:checked),
                    .showcase-filters .btn.active, .showcase-filters .btn.selected,
                    .showcase-filters .btn.is-active, .showcase-filters .btn.checked,
                    .showcase-filters .btn[aria-pressed="true"], .showcase-filters .btn[aria-selected="true"],
                    .showcase-filters .btn[data-active="1"],
                    .showcase-filters a.active, .showcase-filters button.active,
                    .showcase-filters label.btn.active, .showcase-filters label.active,
                    .showcase-filters .btn:has(input[type="radio"]:checked),
                    .showcase-filters label:not(.switch):has(input[type="radio"]:checked),
                    .showcase-filters input[type="radio"]:checked + label,
                    .showcase-filters input[type="radio"]:checked + .btn,
                    .showcase-filters input[type="radio"]:checked + span,
                    .showcase-filters .lot-field-radio .active,
                    .showcase-filters .lot-field-radio .selected,
                    .showcase-filters .funtop-chip-active,
                    .funtop-chip-active {
                        background: linear-gradient(135deg, $accentHex 0%, $headerStartHex 100%) !important;
                        background-color: $accentHex !important;
                        border-color: $accentBorderHex !important;
                        color: #FFFFFF !important;
                        font-weight: 700 !important;
                        box-shadow: 0 0 10px rgba(0, 0, 0, 0.35), inset 0 0 0 1px $accentBorderHex !important;
                    }
                    .showcase-filters .funtop-chip-active *,
                    .showcase-filters .btn.active *,
                    .showcase-filters .btn.selected *,
                    .showcase-filters label.active *,
                    .showcase-filters label:not(.switch):has(input[type="radio"]:checked) * {
                        color: #FFFFFF !important;
                    }
                    .showcase-filters .form-control-box.switch,
                    .showcase-filters label.switch,
                    .showcase-filters .switch {
                        display: flex !important;
                        align-items: center !important;
                        justify-content: space-between !important;
                        gap: 12px !important;
                        width: 100% !important;
                        max-width: 100% !important;
                        box-sizing: border-box !important;
                        padding: 8px 12px !important;
                        border: 1px solid $borderHex !important;
                        border-radius: 8px !important;
                        overflow: hidden !important;
                    }
                    .showcase-filters .form-control-box.switch > span:first-child,
                    .showcase-filters label.switch > span:first-child {
                        flex: 1 1 auto !important;
                        min-width: 0 !important;
                        margin: 0 !important;
                        padding: 0 !important;
                        background: transparent !important;
                        border: none !important;
                        overflow: hidden !important;
                        text-overflow: ellipsis !important;
                        white-space: nowrap !important;
                    }
                    .showcase-filters .checkbox-switch,
                    .form-control-box.switch .checkbox-switch {
                        background: transparent !important;
                        background-color: transparent !important;
                        border: none !important;
                        padding: 0 !important;
                        margin: 0 0 0 12px !important;
                        float: none !important;
                        flex-shrink: 0 !important;
                        position: relative !important;
                        right: auto !important;
                        display: inline-flex !important;
                        align-items: center !important;
                    }
                    .checkbox-switch input[type="checkbox"] + i,
                    .showcase-filters .checkbox-switch i {
                        background-color: #334155 !important;
                        border-color: $borderHex !important;
                        margin: 0 !important;
                    }
                    .checkbox-switch input[type="checkbox"]:checked + i,
                    .showcase-filters .checkbox-switch input[type="checkbox"]:checked + i {
                        background-color: $accentHex !important;
                        border-color: $accentBorderHex !important;
                    }
                    .showcase-filters label, .showcase-filters .control-label,
                    .showcase-filters .checkbox label, .showcase-filters .switch span {
                        color: #E2E8F0 !important;
                    }
                    #header form, header form, .navbar-form, .navbar-form .form-group, .navbar-form .input-group {
                        background: transparent !important;
                        background-color: transparent !important;
                        border: none !important;
                        box-shadow: none !important;
                    }
                    #header input, header input, .navbar-form .form-control, .search-input {
                        background-color: rgba(15, 18, 25, 0.85) !important;
                        color: #F2F3F5 !important;
                        border: 1px solid rgba(255, 255, 255, 0.10) !important;
                        border-radius: 999px !important;
                        padding-left: 14px !important;
                        padding-right: 30px !important;
                        height: 36px !important;
                        box-shadow: none !important;
                    }
                    #header button[type="submit"], header button[type="submit"],
                    .navbar-form button, .navbar-form .btn {
                        background: transparent !important;
                        background-color: transparent !important;
                        border: none !important;
                        box-shadow: none !important;
                        color: #E2E8F0 !important;
                    }
                    #header .navbar-toggle, header .navbar-toggle, .navbar-default .navbar-toggle,
                    .navbar-toggle, .navbar-toggle:focus, .navbar-toggle:hover,
                    #header button.navbar-toggle {
                        background-color: $panelHex !important;
                        border: 1px solid $borderHex !important;
                        border-radius: 8px !important;
                        color: #FFFFFF !important;
                        position: relative !important;
                        z-index: 40 !important;
                        float: right !important;
                        margin: 8px 8px 8px 4px !important;
                        flex-shrink: 0 !important;
                    }
                    #header .navbar-toggle.funtop-toggle-user,
                    header .navbar-toggle.funtop-toggle-user {
                        display: inline-flex !important;
                        align-items: center !important;
                        justify-content: center !important;
                        gap: 5px !important;
                        padding: 4px 8px !important;
                        min-height: 36px !important;
                    }
                    .navbar-toggle .icon-bar,
                    .hamburger-inner, .hamburger-inner::before, .hamburger-inner::after {
                        background-color: #FFFFFF !important;
                    }
                    .navbar-toggle .user-link-photo,
                    .navbar-toggle .user-link-photo img,
                    .navbar-toggle img {
                        background-color: transparent !important;
                        border-radius: 50% !important;
                        display: inline-block !important;
                        vertical-align: middle !important;
                    }
                    .navbar-toggle .caret {
                        background-color: transparent !important;
                        width: 0 !important;
                        height: 0 !important;
                        display: inline-block !important;
                        vertical-align: middle !important;
                        border-top: 5px solid #FFFFFF !important;
                        border-right: 4px solid transparent !important;
                        border-left: 4px solid transparent !important;
                    }
                    #header .navbar-header a:not(.navbar-brand),
                    header .navbar-header a:not(.navbar-brand) {
                        color: #E2E8F0 !important;
                        background-color: transparent !important;
                    }
                    #header svg path[fill="none"], header svg path[fill="none"] {
                        fill: none !important;
                    }
                    #header button svg, header button svg,
                    #header .navbar-header a svg, header .navbar-header a svg {
                        color: #E2E8F0 !important;
                    }
                    #header svg [fill]:not([fill="none"]):not([fill="white"]):not([fill="#fff"]):not([fill="#ffffff" i]),
                    header svg [fill]:not([fill="none"]):not([fill="white"]):not([fill="#fff"]):not([fill="#ffffff" i]) {
                        fill: #E2E8F0 !important;
                    }
                    #header svg [stroke]:not([stroke="none"]):not([stroke="white"]):not([stroke="#fff"]):not([stroke="#ffffff" i]),
                    header svg [stroke]:not([stroke="none"]):not([stroke="white"]):not([stroke="#fff"]):not([stroke="#ffffff" i]) {
                        stroke: #E2E8F0 !important;
                    }
                    footer, #footer, .footer {
                        background-color: $cardBgRule !important;
                        $backdropRule
                        border-top: 1px solid $borderHex !important;
                        color: #CBD5E1 !important;
                    }
                    .funtop-brand-badge {
                        display: inline-flex !important;
                        align-items: center !important;
                        gap: 7px !important;
                        font-family: system-ui, -apple-system, sans-serif !important;
                        font-weight: 800 !important;
                        font-size: 19px !important;
                        letter-spacing: -0.3px !important;
                        color: #FFFFFF !important;
                        text-decoration: none !important;
                        line-height: 1 !important;
                        background: none !important;
                        background-image: none !important;
                        width: auto !important;
                        height: auto !important;
                        padding: 2px 4px !important;
                    }
                    .funtop-brand-f {
                        display: inline-flex !important;
                        align-items: center !important;
                        justify-content: center !important;
                        width: 24px !important;
                        height: 24px !important;
                        border-radius: 7px !important;
                        background: $accentHex !important;
                        color: #FFFFFF !important;
                        font-weight: 900 !important;
                        font-size: 15px !important;
                        box-shadow: 0 0 8px rgba(0, 0, 0, 0.45) !important;
                    }
                    .funtop-brand-top {
                        color: $linkHex !important;
                    }
                    .funtop-brand-snow {
                        color: $accentBorderHex !important;
                        font-size: 14px !important;
                    }
                    @media (max-width: 767px) {
                        #header .navbar-brand, header .navbar-brand {
                            padding: 12px 4px 12px 8px !important;
                            margin-right: 2px !important;
                            max-width: 112px !important;
                            overflow: hidden !important;
                        }
                        #header .navbar-form input, #header input.search-input {
                            padding-left: 8px !important;
                            padding-right: 26px !important;
                            font-size: 13px !important;
                        }
                        .funtop-brand-badge {
                            font-size: 14px !important;
                            gap: 4px !important;
                            padding: 0 !important;
                        }
                        .funtop-brand-f {
                            width: 19px !important;
                            height: 19px !important;
                            font-size: 11px !important;
                            border-radius: 6px !important;
                        }
                        .funtop-brand-snow {
                            font-size: 11px !important;
                        }
                    }
                `;
                if (style.textContent !== nextCss) {
                    style.textContent = nextCss;
                }
                if (!style.parentElement) {
                    (document.head || document.body || document.documentElement).appendChild(style);
                }

                function replaceBrandLogos() {
                    var candidates = document.querySelectorAll(
                        '.navbar-brand, a.logo, .logo, .header-logo, .navbar-header > a.navbar-brand'
                    );
                    candidates.forEach(function(el) {
                        var snowEl = el.querySelector('.funtop-brand-snow');
                        if (el.getAttribute('data-funtop-branded') === '1') {
                            if (snowEl && snowEl.textContent !== '$brandIcon') snowEl.textContent = '$brandIcon';
                            return;
                        }
                        if (el.closest('.dropdown-menu')) return;
                        var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                        if (rect && rect.top > 120) return;

                        var cls = (el.className || '').toString().toLowerCase();
                        if (cls.indexOf('toggle') !== -1 || cls.indexOf('btn') !== -1 ||
                            cls.indexOf('menu') !== -1 || cls.indexOf('search') !== -1 ||
                            cls.indexOf('user') !== -1 || cls.indexOf('avatar') !== -1 ||
                            cls.indexOf('badge') !== -1) return;
                        if (el.hasAttribute('data-toggle') || el.hasAttribute('data-bs-toggle')) return;

                        var rawHref = (el.getAttribute('href') || '').trim().toLowerCase();
                        if (rawHref.indexOf('/users/') !== -1 || rawHref.indexOf('/chat') !== -1 ||
                            rawHref.indexOf('/orders') !== -1 || rawHref.indexOf('/account') !== -1) return;

                        var normalizedPath = '';
                        try {
                            normalizedPath = new URL(el.href, window.location.origin).pathname.toLowerCase();
                        } catch (e) {}

                        var txt = (el.textContent || '').replace(/\s+/g, ' ').trim();
                        var hasLogoMedia = !!el.querySelector('img[src*="logo" i], img[alt*="funpay" i], .logo-color');
                        var isHomeHref = rawHref === '/' || rawHref === '/en/' || rawHref === '/ru/' ||
                            normalizedPath === '/' || normalizedPath === '/en/' || normalizedPath === '/ru/';

                        var isBrand = cls.indexOf('brand') !== -1 ||
                            cls.indexOf('logo') !== -1 ||
                            hasLogoMedia ||
                            /^fun\s*pay$/i.test(txt) ||
                            (isHomeHref && (el.querySelector('svg, img') !== null || /fun\s*pay/i.test(txt)));

                        if (isBrand) {
                            el.setAttribute('data-funtop-branded', '1');
                            el.innerHTML = '<span class="funtop-brand-badge"><span class="funtop-brand-f">F</span><span>Fun<span class="funtop-brand-top">Top</span></span><span class="funtop-brand-snow">$brandIcon</span></span>';
                        }
                    });
                }

                function styleNavbarToggle() {
                    try {
                        document.querySelectorAll('#header .navbar-toggle, header .navbar-toggle').forEach(function(btn) {
                            if (btn.querySelector('img, .user-link-photo')) {
                                btn.classList.add('funtop-toggle-user');
                            } else {
                                btn.classList.remove('funtop-toggle-user');
                            }
                        });
                        document.querySelectorAll('#header input[placeholder], header input[placeholder], .navbar-form input[placeholder], input.search-input[placeholder]').forEach(function(inp) {
                            var ph = (inp.getAttribute('placeholder') || '').trim();
                            var low = ph.toLowerCase();
                            if (low.indexOf('поиск по') === 0) {
                                inp.setAttribute('placeholder', 'Поиск');
                            } else if (low.indexOf('search among') === 0 || low.indexOf('search by') === 0 || low.indexOf('search in') === 0) {
                                inp.setAttribute('placeholder', 'Search');
                            }
                        });
                    } catch (e) {}
                }

                function fixHeaderOverlap() {
                    try {
                        styleNavbarToggle();
                        var header = document.getElementById('header') || document.querySelector('header, .navbar');
                        if (!header) return;
                        var toggle = header.querySelector('.navbar-toggle');
                        if (!toggle || !toggle.getBoundingClientRect) return;
                        var tRect = toggle.getBoundingClientRect();
                        if (tRect.width <= 0 || tRect.height <= 0) return;
                        var vw = window.innerWidth || document.documentElement.clientWidth || 360;

                        var rawItems = Array.prototype.slice.call(header.querySelectorAll(
                            '.navbar-brand, .navbar-header > a, .navbar-header > div, .navbar-header > span, ' +
                            '.navbar-header > button, .user-link, .user-link-photo, a[href*="/chat"], ' +
                            'a[href*="/users/"], a[href*="/orders"], .menu-item-chat, .menu-item-notifications'
                        ));
                        var items = rawItems.filter(function(el) {
                            if (el === toggle || el.contains(toggle) || toggle.contains(el)) return false;
                            if (el.closest('.navbar-collapse, .dropdown-menu')) return false;
                            var r = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                            return r && r.width > 0 && r.height > 0 && r.width < vw * 0.7;
                        }).sort(function(a, b) {
                            return b.getBoundingClientRect().right - a.getBoundingClientRect().right;
                        });

                        var safeRightLimit = tRect.left - 6;
                        for (var i = 0; i < items.length; i++) {
                            var el = items[i];
                            var r = el.getBoundingClientRect();
                            var sameRow = Math.abs((r.top + r.height / 2) - (tRect.top + tRect.height / 2)) < 28;
                            if (sameRow && r.right > safeRightLimit && r.left < tRect.right + 4) {
                                var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                                if (cs && cs.position === 'absolute') {
                                    var nextRight = Math.max(54, Math.ceil(vw - safeRightLimit));
                                    el.style.setProperty('right', nextRight + 'px', 'important');
                                    safeRightLimit = Math.min(safeRightLimit, vw - nextRight - r.width - 6);
                                } else if (el.classList.contains('navbar-brand')) {
                                    var maxW = Math.max(68, Math.floor(safeRightLimit - r.left - 6));
                                    el.style.setProperty('max-width', maxW + 'px', 'important');
                                    el.style.setProperty('overflow', 'hidden', 'important');
                                } else {
                                    var shift = Math.ceil(r.right - safeRightLimit);
                                    if (shift > 0 && shift < 140) {
                                        el.style.setProperty('transform', 'translateX(-' + shift + 'px)', 'important');
                                        safeRightLimit = Math.min(safeRightLimit, r.left - shift - 6);
                                    }
                                }
                            }
                        }
                    } catch (e) {}
                }

                function dismissCookieWarning() {
                    try {
                        var buttons = document.querySelectorAll('button, .btn, input[type="button"], input[type="submit"]');
                        for (var i = 0; i < buttons.length; i++) {
                            var btn = buttons[i];
                            var bText = (btn.textContent || btn.value || '').replace(/\s+/g, ' ').trim().toLowerCase();
                            if (bText === 'принять все' || bText === 'accept all' || bText === 'принять' || bText === 'согласен') {
                                var p = btn.parentElement;
                                var cookieContainer = null;
                                for (var depth = 0; depth < 6 && p && p !== document.body && p !== document.documentElement; depth++) {
                                    var pTxt = (p.textContent || '').toLowerCase();
                                    if (pTxt.length < 1800 && (pTxt.indexOf('cookie') !== -1 || pTxt.indexOf('куки') !== -1)) {
                                        cookieContainer = p;
                                    }
                                    p = p.parentElement;
                                }
                                if (cookieContainer) {
                                    cookieContainer.classList.add('funtop-opaque-banner');
                                    try { btn.click(); } catch (e) {}
                                    try { cookieContainer.style.setProperty('display', 'none', 'important'); } catch (e) {}
                                }
                            }
                        }

                        var selectors = [
                            '.cookie-warning', '.cookie-banner', '.cookies-warning',
                            '[class*="cookie-warning"]', '[class*="cookie-banner"]',
                            'div[id*="cookie-warning"]', 'div[id*="cookie-banner"]',
                            '.modal-cookie', '.cookies-policy', '.cookie-popup',
                            '[class*="cookie-consent"]', '[class*="consent-banner"]',
                            '.cc-window', '.fc-consent-root'
                        ];
                        for (var s = 0; s < selectors.length; s++) {
                            var banners = document.querySelectorAll(selectors[s]);
                            for (var b = 0; b < banners.length; b++) {
                                var banner = banners[b];
                                banner.classList.add('funtop-opaque-banner');
                                var innerBtns = banner.querySelectorAll('button, .btn');
                                for (var j = 0; j < innerBtns.length; j++) {
                                    var ib = innerBtns[j];
                                    var txt = (ib.textContent || '').toLowerCase();
                                    if (txt.indexOf('принять') !== -1 || txt.indexOf('accept') !== -1 ||
                                        txt.indexOf('соглас') !== -1 || txt.indexOf('понятно') !== -1) {
                                        try { ib.click(); } catch (e) {}
                                        try { banner.style.setProperty('display', 'none', 'important'); } catch (e) {}
                                        break;
                                    }
                                }
                            }
                        }
                    } catch (err) {}
                }

                function isLightColorStr(col) {
                    if (!col) return false;
                    var m = col.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/i);
                    if (!m) return false;
                    var r = parseInt(m[1], 10);
                    var g = parseInt(m[2], 10);
                    var b = parseInt(m[3], 10);
                    var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
                    return a > 0.35 && r > 170 && g > 170 && b > 170;
                }

                function fixChatLightElements() {
                    try {
                        var chatEls = document.querySelectorAll('.chat span, .chat div, .chat p, .chat hr, .chat-msg-list *, .chat-message-list *');
                        var vw = window.innerWidth || 360;
                        for (var i = 0; i < chatEls.length; i++) {
                            var el = chatEls[i];
                            if (el.getAttribute('data-funtop-chatfix') === '1') continue;
                            if (el.closest('#funtop-lite-emoji-bar, #funtop-macros-bar, .btn, button, .avatar, .media-left, .contact-item-photo')) continue;
                            var tag = el.tagName;
                            if (tag === 'IMG' || tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || tag === 'SVG' || tag === 'PATH') continue;
                            if (tag === 'HR') {
                                el.style.setProperty('border-top-color', '$borderHex', 'important');
                                el.style.setProperty('background-color', 'transparent', 'important');
                                el.setAttribute('data-funtop-chatfix', '1');
                                continue;
                            }
                            var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                            if (!cs) continue;
                            var fixed = false;
                            if (isLightColorStr(cs.backgroundColor)) {
                                var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                                var isWideWrap = rect && rect.width >= vw * 0.72 && rect.height >= 48;
                                if (isWideWrap) {
                                    el.style.setProperty('background-color', 'transparent', 'important');
                                } else {
                                    el.style.setProperty('background-color', '$panelHex', 'important');
                                    el.style.setProperty('border-color', '$borderHex', 'important');
                                    el.style.setProperty('color', '#CBD5E1', 'important');
                                }
                                fixed = true;
                            }
                            if (isLightColorStr(cs.borderTopColor)) {
                                el.style.setProperty('border-top-color', '$borderHex', 'important');
                                fixed = true;
                            }
                            if (isLightColorStr(cs.borderBottomColor)) {
                                el.style.setProperty('border-bottom-color', '$borderHex', 'important');
                                fixed = true;
                            }
                            try {
                                var beforeCs = window.getComputedStyle(el, '::before');
                                var afterCs = window.getComputedStyle(el, '::after');
                                if ((beforeCs && (isLightColorStr(beforeCs.backgroundColor) || isLightColorStr(beforeCs.borderTopColor) || isLightColorStr(beforeCs.borderBottomColor))) ||
                                    (afterCs && (isLightColorStr(afterCs.backgroundColor) || isLightColorStr(afterCs.borderTopColor) || isLightColorStr(afterCs.borderBottomColor)))) {
                                    el.classList.add('funtop-dark-divider');
                                    fixed = true;
                                }
                            } catch (pe) {}
                            if (fixed || document.readyState === 'complete') {
                                el.setAttribute('data-funtop-chatfix', '1');
                            }
                        }
                    } catch (err) {}
                }

                function fixLightSurfaces() {
                    try {
                        var isDocReady = document.readyState === 'complete';
                        var targets = document.querySelectorAll(
                            '.wrapper > div, .wrapper > div > div, .wrapper > div > div > div, ' +
                            '#content, #content > div, #content > div > div, ' +
                            '.content-full, .content-full > div, ' +
                            '.content-with-cd, .content-with-cd > div, .content-with-cd > div > div, ' +
                            '.page-content > div, .page-content > div > div, ' +
                            '.wrapper-content, .wrapper-content > div, .footer-top, ' +
                            'article, [class*="seo"], [class*="desc"], [class*="content-"], [class*="text-block"], [class*="info-block"], ' +
                            '.container > div, .row > div, .row > div > div, ' +
                            '[class*="showcase"], [class*="showcase"] div, ' +
                            '[class*="filter"], [class*="filter"] div, ' +
                            '[class*="chat"], [class*="chat"] > div, ' +
                            '[class*="contact"], [class*="message"], ' +
                            '[class*="lot"], ' +
                            '#content form, #content form div, ' +
                            '.btn:not(.btn-primary):not(.btn-info):not(.btn-danger):not(.btn-success):not(.btn-warning):not(.btn-dark):not(.btn-black):not(.active):not(.selected):not(.funtop-macro-chip)'
                        );
                        var vw = window.innerWidth || 360;
                        for (var i = 0; i < targets.length; i++) {
                            var el = targets[i];
                            if (el.getAttribute('data-funtop-surface') === '1') continue;
                            if (el.closest('#header, header, .funtop-opaque-banner, .tc-item, .promo-game-item, .contact-item, .chat-msg-item, .checkbox-switch, .showcase-filters .btn-group, .showcase-filters .lot-field-radio, .showcase-filters [data-toggle="buttons"], .showcase-filters .showcase-filter-buttons')) continue;
                            if (el.closest('.showcase-filters') && (el.tagName === 'BUTTON' || el.tagName === 'A' || el.tagName === 'LABEL' || el.classList.contains('btn'))) continue;
                            if (el.classList.contains('active') || el.classList.contains('selected') || el.classList.contains('is-active') || el.classList.contains('funtop-chip-active') || el.classList.contains('funtop-brand-f') || el.tagName === 'I') continue;
                            if (el.hasAttribute('aria-pressed') && el.getAttribute('aria-pressed') === 'true') continue;

                            var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                            if (!rect || rect.width < 44 || rect.height < 22) continue;

                            var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                            var bg = cs ? cs.backgroundColor : '';
                            var bgImg = cs ? cs.backgroundImage : '';
                            var isLightImg = bgImg && bgImg !== 'none' && bgImg.indexOf('url(') === -1 &&
                                (bgImg.indexOf('255, 255, 255') !== -1 || bgImg.indexOf('245, 245, 245') !== -1 || bgImg.indexOf('248, 249, 250') !== -1);
                            if (isLightColorStr(bg) || isLightImg) {
                                var isLargeWrapper = el.classList.contains('showcase-filters') ||
                                    el.tagName === 'FORM' ||
                                    el.tagName === 'ARTICLE' ||
                                    (rect.width >= vw * 0.85 && rect.height >= 100);
                                if (isLargeWrapper) {
                                    el.style.setProperty('background-color', 'transparent', 'important');
                                    el.style.setProperty('background-image', 'none', 'important');
                                    el.style.setProperty('color', '#E2E8F0', 'important');
                                } else {
                                    el.style.setProperty('background-color', '$panelHex', 'important');
                                    el.style.setProperty('background-image', 'none', 'important');
                                    el.style.setProperty('border-color', '$borderHex', 'important');
                                    el.style.setProperty('color', '#F1F5F9', 'important');
                                }
                                el.setAttribute('data-funtop-surface', '1');
                                continue;
                            }
                            if (isDocReady) {
                                el.setAttribute('data-funtop-surface', '1');
                            }
                        }
                    } catch (err) {}
                }

                function syncShowcaseFilterChips() {
                    try {
                        var containers = document.querySelectorAll('.showcase-filters, .showcase-filters-form, .lot-fields');
                        if (!containers || containers.length === 0) return;

                        for (var c = 0; c < containers.length; c++) {
                            var root = containers[c];

                            // Remove any stale inline surface overrides from filter buttons/labels so CSS active state always works
                            var chips = root.querySelectorAll('a, button, label:not(.switch), .btn');
                            for (var k = 0; k < chips.length; k++) {
                                var ch = chips[k];
                                if (ch.closest('.checkbox-switch')) continue;
                                if (ch.getAttribute('data-funtop-surface') === '1') {
                                    ch.style.removeProperty('background-color');
                                    ch.style.removeProperty('background-image');
                                    ch.style.removeProperty('border-color');
                                    ch.style.removeProperty('color');
                                    ch.removeAttribute('data-funtop-surface');
                                }
                                ch.classList.remove('funtop-chip-active');
                            }

                            // Sync radio inputs with their corresponding label/button chip
                            var radios = root.querySelectorAll('input[type="radio"]');
                            for (var r = 0; r < radios.length; r++) {
                                var radio = radios[r];
                                if (!radio.checked) continue;
                                var lbl = radio.closest('label, .btn');
                                if (!lbl && radio.id) {
                                    lbl = root.querySelector('label[for="' + radio.id + '"]');
                                }
                                if (!lbl && radio.nextElementSibling &&
                                    (radio.nextElementSibling.tagName === 'LABEL' || radio.nextElementSibling.tagName === 'SPAN' || radio.nextElementSibling.classList.contains('btn'))) {
                                    lbl = radio.nextElementSibling;
                                }
                                if (lbl && !lbl.classList.contains('switch')) {
                                    lbl.classList.add('funtop-chip-active');
                                }
                            }

                            // Fallback: check computed Bootstrap/FunPay active classes or aria attributes
                            var btnGroups = root.querySelectorAll('.btn-group, [data-toggle="buttons"], .lot-field-radio, .inline-block-list, .showcase-filter-buttons');
                            for (var g = 0; g < btnGroups.length; g++) {
                                var grp = btnGroups[g];
                                var grpBtns = grp.querySelectorAll('.btn, button, a, label');
                                var hasActive = false;
                                for (var b = 0; b < grpBtns.length; b++) {
                                    var gb = grpBtns[b];
                                    if (gb.classList.contains('active') || gb.classList.contains('selected') ||
                                        gb.classList.contains('is-active') || gb.classList.contains('funtop-chip-active') ||
                                        gb.classList.contains('btn-primary') || gb.classList.contains('btn-info') ||
                                        gb.classList.contains('btn-dark') || gb.classList.contains('btn-black') ||
                                        gb.getAttribute('aria-pressed') === 'true' ||
                                        gb.getAttribute('aria-selected') === 'true' ||
                                        gb.getAttribute('data-active') === '1') {
                                        gb.classList.add('funtop-chip-active');
                                        hasActive = true;
                                    }
                                }
                                // If no explicit class was set yet, inspect URL params or highlight matching active style
                                if (!hasActive && grpBtns.length > 1) {
                                    var checkedInput = grp.querySelector('input[type="radio"]:checked, input[type="checkbox"]:checked');
                                    if (checkedInput) {
                                        var targetLbl = checkedInput.closest('label, .btn') || checkedInput.nextElementSibling;
                                        if (targetLbl) targetLbl.classList.add('funtop-chip-active');
                                    }
                                }
                            }
                        }

                        if (!window.__funTopFilterHooked) {
                            window.__funTopFilterHooked = true;
                            document.addEventListener('click', function(ev) {
                                if (ev.target && ev.target.closest && ev.target.closest('.showcase-filters')) {
                                    setTimeout(syncShowcaseFilterChips, 0);
                                    setTimeout(syncShowcaseFilterChips, 90);
                                }
                            }, true);
                            document.addEventListener('change', function(ev) {
                                if (ev.target && ev.target.closest && ev.target.closest('.showcase-filters')) {
                                    setTimeout(syncShowcaseFilterChips, 0);
                                    setTimeout(syncShowcaseFilterChips, 90);
                                }
                            }, true);
                        }
                    } catch (err) {}
                }

                function isLightGradientStr(img) {
                    if (!img || img === 'none') return false;
                    var low = img.toLowerCase();
                    if (low.indexOf('gradient') === -1) return false;
                    return low.indexOf('255, 255, 255') !== -1 ||
                        low.indexOf('255,255,255') !== -1 ||
                        low.indexOf('240, 24') !== -1 ||
                        low.indexOf('245, 24') !== -1 ||
                        low.indexOf('248, 24') !== -1 ||
                        low.indexOf('242, 24') !== -1 ||
                        low.indexOf('235, 24') !== -1 ||
                        low.indexOf('230, 24') !== -1 ||
                        low.indexOf('225, 24') !== -1 ||
                        low.indexOf('#fff') !== -1 ||
                        low.indexOf('#f0') !== -1 ||
                        low.indexOf('#f5') !== -1 ||
                        low.indexOf('#f8') !== -1 ||
                        low.indexOf('#ee') !== -1 ||
                        low.indexOf('#e0') !== -1 ||
                        low.indexOf('#e5') !== -1 ||
                        low.indexOf('#d') !== -1 && low.indexOf('white') !== -1 ||
                        low.indexOf('white') !== -1;
                }

                function fixLooteryTheme() {
                    try {
                        var path = (window.location.pathname || '').toLowerCase();
                        var title = (document.title || '').toLowerCase();
                        var isLootery = path.indexOf('/lootery') !== -1 ||
                            path.indexOf('/lottery') !== -1 ||
                            path.indexOf('/raffle') !== -1 ||
                            title.indexOf('lootery') !== -1 ||
                            title.indexOf('лутерея') !== -1;
                        if (!isLootery) {
                            document.documentElement.classList.remove('funtop-lootery-page');
                            return;
                        }
                        document.documentElement.classList.add('funtop-lootery-page');

                        var vw = window.innerWidth || 360;
                        // Darken light background images / gradients & icy white cards on Lootery
                        var nodes = document.querySelectorAll('body div, body section, body main, body article, body a, body button, body img');
                        for (var i = 0; i < nodes.length; i++) {
                            var el = nodes[i];
                            if (el.id === 'funtop-bg-layer' || el.closest('#header, header, footer, #footer, .funtop-opaque-banner, .navbar-collapse, .dropdown-menu')) continue;
                            var tag = el.tagName;

                            if (tag === 'IMG') {
                                var src = (el.getAttribute('src') || '').toLowerCase();
                                var cls = (el.className || '').toString().toLowerCase();
                                var alt = (el.getAttribute('alt') || '').toLowerCase();
                                var imgCs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                                var isAbsBg = imgCs && (imgCs.position === 'absolute' || imgCs.position === 'fixed') &&
                                    (parseInt(imgCs.zIndex, 10) <= 0 || cls.indexOf('bg') !== -1 || cls.indexOf('back') !== -1);
                                var isSnowOrBg = src.indexOf('bg') !== -1 || src.indexOf('snow') !== -1 || src.indexOf('ice') !== -1 ||
                                    src.indexOf('frost') !== -1 || src.indexOf('pattern') !== -1 || src.indexOf('noise') !== -1 ||
                                    src.indexOf('white') !== -1 || cls.indexOf('snow') !== -1 || cls.indexOf('bg') !== -1 ||
                                    alt.indexOf('background') !== -1;
                                if (isAbsBg && isSnowOrBg) {
                                    el.classList.add('funtop-lootery-bg-img');
                                }
                                continue;
                            }

                            var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                            if (!rect || rect.width < 40 || rect.height < 24) continue;

                            if (tag === 'A' || tag === 'BUTTON') {
                                var btnTxt = (el.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                                if (btnTxt === 'join' || btnTxt === 'участвовать' || btnTxt === 'присоединиться' ||
                                    btnTxt.indexOf('join') === 0 || btnTxt.indexOf('участв') === 0 ||
                                    btnTxt.indexOf('get ticket') !== -1 || btnTxt.indexOf('получить билет') !== -1) {
                                    el.classList.add('funtop-lootery-cta');
                                    continue;
                                }
                                var bCs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                                if (bCs && (isLightColorStr(bCs.backgroundColor) || isLightGradientStr(bCs.backgroundImage))) {
                                    el.classList.add('funtop-lootery-cta');
                                }
                                continue;
                            }

                            var cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                            if (!cs) continue;

                            var bgImg = cs.backgroundImage || '';
                            var hasLightGrad = isLightGradientStr(bgImg);
                            var hasLightBg = isLightColorStr(cs.backgroundColor);
                            var bgLow = bgImg.toLowerCase();
                            var hasLightUrlBg = bgLow.indexOf('url(') !== -1 && (
                                bgLow.indexOf('snow') !== -1 || bgLow.indexOf('ice') !== -1 ||
                                bgLow.indexOf('bg') !== -1 || bgLow.indexOf('frost') !== -1 ||
                                bgLow.indexOf('light') !== -1 || bgLow.indexOf('white') !== -1 ||
                                bgLow.indexOf('pattern') !== -1
                            );

                            if (hasLightBg || hasLightGrad || hasLightUrlBg) {
                                var isFullWidth = rect.width >= vw * 0.92;
                                if (isFullWidth && (hasLightUrlBg || el.tagName === 'MAIN' || el.tagName === 'SECTION')) {
                                    el.style.setProperty('background', 'transparent', 'important');
                                    el.style.setProperty('background-color', 'transparent', 'important');
                                    el.style.setProperty('background-image', 'none', 'important');
                                } else {
                                    // Avoid wiping out the main chest hero banner photo
                                    var isHeroPhoto = bgLow.indexOf('url(') !== -1 && !hasLightUrlBg;
                                    if (!isHeroPhoto) {
                                        el.classList.add('funtop-lootery-card');
                                    }
                                }
                            }

                            // Also neutralize white icy ::before / ::after pseudo-element backdrops
                            try {
                                var bef = window.getComputedStyle(el, '::before');
                                var aft = window.getComputedStyle(el, '::after');
                                if ((bef && (isLightColorStr(bef.backgroundColor) || isLightGradientStr(bef.backgroundImage))) ||
                                    (aft && (isLightColorStr(aft.backgroundColor) || isLightGradientStr(aft.backgroundImage)))) {
                                    el.classList.add('funtop-dark-overlay');
                                }
                            } catch (pe) {}
                        }
                    } catch (err) {}
                }

                function applyAll() {
                    if (document.body && !document.getElementById('funtop-bg-layer')) {
                        var bgLayer = document.createElement('div');
                        bgLayer.id = 'funtop-bg-layer';
                        document.body.insertBefore(bgLayer, document.body.firstChild);
                    }
                    replaceBrandLogos();
                    fixHeaderOverlap();
                    dismissCookieWarning();
                    fixLightSurfaces();
                    fixChatLightElements();
                    syncShowcaseFilterChips();
                    fixLooteryTheme();
                }

                applyAll();

                if (!window.__funTopCookieHooked) {
                    window.__funTopCookieHooked = true;
                    document.addEventListener('submit', function() {
                        setTimeout(function() {
                            if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                        }, 350);
                    }, true);
                    if (window.fetch) {
                        var origFetch = window.fetch;
                        window.fetch = function(input) {
                            var urlStr = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
                            var p = origFetch.apply(this, arguments);
                            if (urlStr && (urlStr.indexOf('/account') !== -1 || urlStr.indexOf('/login') !== -1 ||
                                urlStr.indexOf('/register') !== -1 || urlStr.indexOf('/lots') !== -1)) {
                                p.then(function() {
                                    if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                                }).catch(function() {});
                            }
                            return p;
                        };
                    }
                    if (window.XMLHttpRequest && window.XMLHttpRequest.prototype) {
                        var origSend = window.XMLHttpRequest.prototype.send;
                        window.XMLHttpRequest.prototype.send = function() {
                            this.addEventListener('loadend', function() {
                                var rUrl = this.responseURL || '';
                                if (rUrl.indexOf('/account') !== -1 || rUrl.indexOf('/login') !== -1 ||
                                    rUrl.indexOf('/register') !== -1 || rUrl.indexOf('/lots') !== -1) {
                                    if (window.FunTopBridge && window.FunTopBridge.flushCookies) window.FunTopBridge.flushCookies();
                                }
                            });
                            return origSend.apply(this, arguments);
                        };
                    }
                }

                if (!window.__funTopLoadHooked) {
                    window.__funTopLoadHooked = true;
                    window.addEventListener('load', function() {
                        setTimeout(applyAll, 120);
                    });
                    window.addEventListener('resize', function() {
                        setTimeout(fixHeaderOverlap, 100);
                    });
                }

                if (!window.__funTopObserver && document.documentElement) {
                    var scheduledTimer = null;
                    var scheduleApply = function() {
                        if (scheduledTimer) return;
                        scheduledTimer = setTimeout(function() {
                            scheduledTimer = null;
                            applyAll();
                        }, 450);
                    };
                    window.__funTopObserver = new MutationObserver(scheduleApply);
                    window.__funTopObserver.observe(document.documentElement, {
                        childList: true,
                        subtree: true
                    });
                }
            } catch (e) {}
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}

