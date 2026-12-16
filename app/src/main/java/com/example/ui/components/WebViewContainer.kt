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
                    .wrapper, .content-wrapper, .page-content, .page-content-full,
                    #content, .content-with-cd, .promo-cd, .promo-games, .promo-games-all,
                    .promo-game-list, .promo-game-list-header, .promo-games-filter,
                    .showcase, .showcase-header, .showcase-body, .showcase-top, .showcase-controls,
                    .content-showcase, .cd-showcase, .lot-showcase,
                    .showcase-filters, .showcase-filters-form, .showcase-filters-wrap,
                    .showcase-filters-inner, .lot-fields, .filter-block, .filter-box,
                    .filters, .filters-form, .filters-wrap, .cd-filters, .tc-filters,
                    .container, .container-fluid, .row, main, section, .bg-light, .bg-white {
                        background: $outerBgRule !important;
                        background-color: $outerBgRule !important;
                        color: #F1F5F9 !important;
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
                    .list-group-item, .chat, .chat-message-list, .chat-form, .promo-game-item,
                    .table, .table > tbody > tr, .table > tbody > tr > td, .table > thead > tr > th,
                    .alert, .popover, .tooltip-inner, .breadcrumb {
                        background-color: $cardBgRule !important;
                        $backdropRule
                        border-color: $borderHex !important;
                        color: #F1F5F9 !important;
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
                    .btn-primary, .btn-info,
                    .btn-group .btn.active, .showcase-filters .btn.active,
                    .showcase-filters label.btn.active, .btn-default.active {
                        background: linear-gradient(135deg, $accentHex 0%, $headerStartHex 100%) !important;
                        border-color: $accentBorderHex !important;
                        color: #FFFFFF !important;
                    }
                    .btn-default, a.btn-default, button.btn-default,
                    .btn-white, .btn-light, .btn-gray, .btn-grey, .btn-secondary,
                    .btn-group .btn:not(.active):not(.btn-primary):not(.btn-info):not(.btn-success):not(.btn-danger):not(.btn-warning),
                    .showcase-filters .btn:not(.active):not(.btn-primary):not(.btn-info):not(.btn-success):not(.btn-danger):not(.btn-warning),
                    .showcase-filters label.btn:not(.active),
                    .showcase-filters .checkbox, .showcase-filters .switch,
                    .lot-field-checkbox, .lot-field-switch, .filter-switch, .form-switch {
                        background-color: $panelHex !important;
                        background-image: none !important;
                        border-color: $borderHex !important;
                        color: #F1F5F9 !important;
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
                        background-color: $panelHex !important;
                        color: #F8FAFC !important;
                        border: 1px solid $borderHex !important;
                        border-radius: 10px !important;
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

                function fixLightSurfaces() {
                    try {
                        var isDocReady = document.readyState === 'complete';
                        var targets = document.querySelectorAll(
                            '.wrapper > div, #content, #content > div, #content > div > div, ' +
                            '.content-with-cd, .content-with-cd > div, .content-with-cd > div > div, ' +
                            '.container > div, .row > div, .row > div > div, ' +
                            '[class*="showcase"], [class*="showcase"] div, ' +
                            '[class*="filter"], [class*="filter"] div, ' +
                            '[class*="lot"], ' +
                            '#content form, #content form div, ' +
                            '.showcase-filters label, .showcase-filters a, .showcase-filters button, ' +
                            '.btn:not(.btn-primary):not(.btn-info):not(.btn-danger):not(.btn-success):not(.btn-warning):not(.funtop-macro-chip)'
                        );
                        var vw = window.innerWidth || 360;
                        for (var i = 0; i < targets.length; i++) {
                            var el = targets[i];
                            if (el.getAttribute('data-funtop-surface') === '1') continue;
                            if (el.closest('#header, header, .funtop-opaque-banner, .tc-item, .promo-game-item')) continue;
                            if (el.classList.contains('active') || el.classList.contains('funtop-brand-f')) continue;

                            var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                            if (!rect || rect.width < 44 || rect.height < 22) continue;

                            var bg = window.getComputedStyle ? window.getComputedStyle(el).backgroundColor : '';
                            var m = bg && bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/i);
                            if (m) {
                                var r = parseInt(m[1], 10);
                                var g = parseInt(m[2], 10);
                                var b = parseInt(m[3], 10);
                                var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
                                if (a > 0.35 && r > 175 && g > 175 && b > 175) {
                                    var isLargeWrapper = el.classList.contains('showcase-filters') ||
                                        el.tagName === 'FORM' ||
                                        (rect.width >= vw * 0.85 && rect.height >= 100);
                                    if (isLargeWrapper) {
                                        el.style.setProperty('background-color', 'transparent', 'important');
                                        el.style.setProperty('background-image', 'none', 'important');
                                    } else {
                                        el.style.setProperty('background-color', '$panelHex', 'important');
                                        el.style.setProperty('background-image', 'none', 'important');
                                        el.style.setProperty('border-color', '$borderHex', 'important');
                                        el.style.setProperty('color', '#F1F5F9', 'important');
                                    }
                                    el.setAttribute('data-funtop-surface', '1');
                                    continue;
                                }
                            }
                            if (isDocReady) {
                                el.setAttribute('data-funtop-surface', '1');
                            }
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

