package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
    val onLongPressLink: (String) -> Unit
)

@SuppressLint("SetJavaScriptEnabled")
fun createConfiguredWebView(
    context: Context,
    initialUrl: String,
    desktopMode: Boolean,
    callbacksProvider: () -> WebViewCallbacks
): WebView {
    val webView = WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(Color.parseColor("#09121E"))
        isFocusable = true
        isFocusableInTouchMode = true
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
                return true
            }
            return false
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (!url.isNullOrBlank()) {
                callbacksProvider().onPageStarted(url)
                if (view != null && UrlUtils.isFunPayHost(url)) {
                    applyFunTopNewYearBranding(view)
                }
            }
            callbacksProvider().onNavigationStateChanged(
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false
            )
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            CookieManager.getInstance().flush()
            val finalUrl = url ?: view?.url.orEmpty()
            if (view != null && UrlUtils.isFunPayHost(finalUrl)) {
                applyFunTopNewYearBranding(view)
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
            if (view != null && UrlUtils.isFunPayHost(url)) {
                applyFunTopNewYearBranding(view)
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
            if (view != null && newProgress >= 20 && UrlUtils.isFunPayHost(view.url)) {
                applyFunTopNewYearBranding(view)
            }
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
            tempWebView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    v: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val popupUrl = request?.url?.toString()
                    if (!popupUrl.isNullOrBlank()) {
                        callbacksProvider().onOpenExternalOrNewTab(popupUrl)
                    }
                    tempWebView.destroy()
                    return true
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
    settings.userAgentString = if (desktopMode) {
        DESKTOP_USER_AGENT
    } else {
        defaultMobileUa.replace("; wv", "")
    }
}

private fun applyFunTopNewYearBranding(webView: WebView) {
    val js = """
        (function() {
            try {
                var style = document.getElementById('funtop-ny-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'funtop-ny-style';
                    style.textContent = `
                        :root {
                            color-scheme: dark !important;
                        }
                        html, body, .wrapper, .content-wrapper, .page-content, .page-content-full,
                        #content, .content-with-cd, .promo-cd, .promo-games, .promo-games-all,
                        .promo-game-list, .promo-game-list-header, .promo-games-filter,
                        .container, .container-fluid, .row, main, section, .bg-light, .bg-white {
                            background-color: #09121E !important;
                            color: #F1F5F9 !important;
                        }
                        #header, header, .navbar, .navbar-default, .navbar-header {
                            background: linear-gradient(90deg, #3D0A10 0%, #0F1D32 55%, #09121E 100%) !important;
                            border-bottom: none !important;
                            box-shadow: 0 3px 16px rgba(0, 0, 0, 0.45) !important;
                        }
                        .navbar-collapse, .navbar-default .navbar-collapse, .navbar-nav,
                        .navbar-nav > li, .navbar-nav > li > a,
                        .navbar-default .navbar-nav > .open > a,
                        .navbar-default .navbar-nav > .open > a:focus,
                        .navbar-default .navbar-nav > .open > a:hover,
                        .dropdown-menu, .dropdown-menu > li, .dropdown-menu > li > a,
                        .navbar-nav .open .dropdown-menu, .navbar-nav .open .dropdown-menu > li > a {
                            background-color: #101D30 !important;
                            border-color: #243B5C !important;
                            color: #F1F5F9 !important;
                        }
                        .dropdown-menu > li > a:hover, .navbar-nav > li > a:hover {
                            background-color: #192D4A !important;
                            color: #FFFFFF !important;
                        }
                        .tc, .tc-item, .offer-list, .panel, .panel-default, .panel-heading, .panel-body,
                        .card, .well, .modal-content, .modal-header, .modal-body, .modal-footer,
                        .list-group-item, .chat, .chat-message-list, .chat-form, .promo-game-item,
                        .table, .table > tbody > tr, .table > tbody > tr > td, .table > thead > tr > th,
                        .alert, .popover, .tooltip-inner, .breadcrumb {
                            background-color: #101D30 !important;
                            border-color: #243B5C !important;
                            color: #F1F5F9 !important;
                        }
                        .nav-tabs {
                            border-bottom: 1px solid #243B5C !important;
                        }
                        .nav-tabs > li > a, .nav-pills > li > a {
                            background-color: transparent !important;
                            border: none !important;
                            border-bottom: 2px solid transparent !important;
                            color: #9FB4CE !important;
                        }
                        .counter-item, a.counter-item, .counter-list a,
                        .pagination > li > a, .pagination > li > span {
                            background-color: #132238 !important;
                            border: 1px solid #2A4365 !important;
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
                            border-bottom: 2.5px solid #38BDF8 !important;
                            color: #FFFFFF !important;
                        }
                        .counter-item.active, a.counter-item.active,
                        .counter-item:hover, a.counter-item:hover,
                        .pagination > .active > a, .pagination > .active > span {
                            background-color: #EB1112 !important;
                            border-color: #FBBF24 !important;
                            color: #FFFFFF !important;
                        }
                        .counter-item.active *, a.counter-item.active * {
                            color: #FFFFFF !important;
                        }
                        .tc-item:hover, .list-group-item:hover, .table-hover > tbody > tr:hover {
                            background-color: #172A45 !important;
                        }
                        input, textarea, select, .form-control, .search-input, .input-group-addon {
                            background-color: #15253D !important;
                            color: #F8FAFC !important;
                            border-color: #2E4A70 !important;
                        }
                        input::placeholder, textarea::placeholder {
                            color: #8CA5C4 !important;
                        }
                        a, .game-title, .promo-game-item a {
                            color: #60A5FA !important;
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
                            border: 1px solid #1E3454 !important;
                            background-color: #101D30 !important;
                            margin-bottom: 8px !important;
                        }
                        h1, h2, h3, h4, .h1, .h2, .h3, .promo-header, .page-header, .text-bold, strong, b {
                            color: #F8FAFC !important;
                            background-color: transparent !important;
                            border-color: #243B5C !important;
                        }
                        label, .control-label, .form-group p, .help-block, .auth-form p,
                        .text-muted, .tc-server, .tc-side, .promo-game-links, small {
                            color: #CBD5E1 !important;
                        }
                        .btn-primary, .btn-info {
                            background: linear-gradient(135deg, #EB1112 0%, #B91C1C 100%) !important;
                            border-color: #FBBF24 !important;
                            color: #FFFFFF !important;
                        }
                        .btn-default, a.btn-default, button.btn-default {
                            background-color: #182B47 !important;
                            border-color: #2E4A70 !important;
                            color: #F8FAFC !important;
                        }
                        #header form, header form, .navbar-form, .navbar-form .form-group, .navbar-form .input-group {
                            background: transparent !important;
                            background-color: transparent !important;
                            border: none !important;
                            box-shadow: none !important;
                        }
                        #header input, header input, .navbar-form .form-control, .search-input {
                            background-color: rgba(16, 30, 52, 0.92) !important;
                            color: #F8FAFC !important;
                            border: 1px solid #3B5984 !important;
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
                        .navbar-toggle, .navbar-toggle:focus, .navbar-toggle:hover,
                        #header button.navbar-toggle {
                            background-color: #15253D !important;
                            border: 1px solid #3B5984 !important;
                            border-radius: 8px !important;
                            color: #FFFFFF !important;
                        }
                        .navbar-toggle .icon-bar,
                        .navbar-toggle span,
                        .hamburger-inner, .hamburger-inner::before, .hamburger-inner::after {
                            background-color: #FFFFFF !important;
                        }
                        .navbar-toggle svg, .navbar-toggle svg path,
                        #header button svg, #header button svg path,
                        header button svg, header button svg path {
                            fill: #FFFFFF !important;
                            stroke: #FFFFFF !important;
                            color: #FFFFFF !important;
                        }
                        footer, #footer, .footer {
                            background-color: #060D16 !important;
                            border-top: 1px solid #243B5C !important;
                            color: #9FB4CE !important;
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
                            background: #EB1112 !important;
                            color: #FFFFFF !important;
                            font-weight: 900 !important;
                            font-size: 15px !important;
                            box-shadow: 0 0 8px rgba(235, 17, 18, 0.55) !important;
                        }
                        .funtop-brand-top {
                            color: #38BDF8 !important;
                        }
                        .funtop-brand-snow {
                            color: #FBBF24 !important;
                            font-size: 14px !important;
                        }
                    `;
                }
                (document.body || document.head || document.documentElement).appendChild(style);

                function replaceBrandLogos() {
                    var candidates = document.querySelectorAll(
                        '.navbar-brand, a.logo, .logo, .header-logo, .navbar-header > a, #header a, header a'
                    );
                    candidates.forEach(function(el) {
                        if (el.getAttribute('data-funtop-branded') === '1') return;
                        if (el.closest('.dropdown-menu')) return;
                        var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                        if (rect && rect.top > 120) return;

                        var cls = (el.className || '').toString().toLowerCase();
                        if (cls.indexOf('toggle') !== -1 || cls.indexOf('btn') !== -1 || cls.indexOf('menu') !== -1 || cls.indexOf('search') !== -1) return;
                        if (el.hasAttribute('data-toggle') || el.hasAttribute('data-bs-toggle')) return;

                        var rawHref = (el.getAttribute('href') || '').trim().toLowerCase();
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
                            el.innerHTML = '<span class="funtop-brand-badge"><span class="funtop-brand-f">F</span><span>Fun<span class="funtop-brand-top">Top</span></span><span class="funtop-brand-snow">❄️</span></span>';
                        }
                    });
                }

                function darkenLightSurfaces() {
                    var nodes = document.querySelectorAll('div, section, nav, ul, li, main, aside, article, table, tr, td, th, form, h1, h2, h3, h4, p, span, label, a');
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        var cls = (el.className || '').toString().toLowerCase();
                        if (cls.indexOf('funtop-brand') !== -1 || cls.indexOf('btn-primary') !== -1 || cls.indexOf('btn-info') !== -1 || cls.indexOf('btn-success') !== -1 || cls.indexOf('btn-danger') !== -1 || cls.indexOf('badge') !== -1 || cls.indexOf('icon-bar') !== -1 || cls.indexOf('hamburger') !== -1) continue;
                        if (el.closest('button, .navbar-toggle, a[href*="t.me"], a[href*="telegram"], .promo-cd-tg, .tg-circle')) continue;
                        if (el.closest('header, #header, .navbar') && !el.closest('.navbar-collapse, .dropdown-menu')) continue;
                        var cs = window.getComputedStyle(el);
                        if (!cs) continue;
                        var bg = cs.backgroundColor;
                        if (bg && bg.indexOf('rgb') === 0) {
                            var nums = bg.match(/\d+/g);
                            if (nums && nums.length >= 3) {
                                var r = parseInt(nums[0], 10);
                                var g = parseInt(nums[1], 10);
                                var b = parseInt(nums[2], 10);
                                var a = nums.length >= 4 ? parseFloat(nums[3]) : 1;
                                if (a > 0.2 && r > 175 && g > 175 && b > 175) {
                                    var isPanel = el.tagName === 'A' || cls.indexOf('counter') !== -1 || cls.indexOf('btn') !== -1 || cls.indexOf('menu') !== -1 || cls.indexOf('collapse') !== -1 || cls.indexOf('panel') !== -1 || cls.indexOf('modal') !== -1 || cls.indexOf('tc') !== -1 || cls.indexOf('card') !== -1;
                                    el.style.setProperty('background-color', isPanel ? '#132238' : '#09121E', 'important');
                                    if (el.tagName === 'A' || cls.indexOf('counter') !== -1) {
                                        el.style.setProperty('color', '#F1F5F9', 'important');
                                        el.style.setProperty('border-color', '#2A4365', 'important');
                                    }
                                }
                            }
                        }
                        var fg = cs.color;
                        if (fg && fg.indexOf('rgb') === 0) {
                            var cnums = fg.match(/\d+/g);
                            if (cnums && cnums.length >= 3) {
                                var cr = parseInt(cnums[0], 10);
                                var cg = parseInt(cnums[1], 10);
                                var cb = parseInt(cnums[2], 10);
                                if (cr < 145 && cg < 145 && cb < 145) {
                                    el.style.setProperty('color', '#E2E8F0', 'important');
                                }
                            }
                        }
                    }
                }

                function applyAll() {
                    replaceBrandLogos();
                    darkenLightSurfaces();
                }

                applyAll();
                if (!window.__funTopObserver && document.documentElement) {
                    var scheduled = false;
                    var scheduleApply = function() {
                        if (scheduled) return;
                        scheduled = true;
                        window.requestAnimationFrame(function() {
                            scheduled = false;
                            applyAll();
                        });
                    };
                    window.__funTopObserver = new MutationObserver(scheduleApply);
                    window.__funTopObserver.observe(document.documentElement, {
                        childList: true,
                        subtree: true,
                        attributes: true,
                        attributeFilter: ['class', 'style']
                    });
                    document.addEventListener('click', scheduleApply, true);
                }
            } catch (e) {}
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}
