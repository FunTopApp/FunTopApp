package com.example.ui.components

import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.example.data.CardinalConfigState
import com.example.data.CardinalPluginsRepository
import com.example.data.UrlUtils
import org.json.JSONArray
import org.json.JSONObject

class FunTopJsBridge(
    private val webViewRef: () -> WebView?,
    private val onOpenPlugins: () -> Unit,
    private val onOpenLiteBot: () -> Unit,
    private val onCardinalLog: (pluginName: String, level: String, message: String) -> Unit,
    private val onPluginActionStat: (pluginId: String) -> Unit,
    private val onAutoDeliveryConsumed: (lotKeyword: String, deliveredLine: String) -> Unit,
    private val onLiteBotOrdersScanned: (String) -> Unit,
    private val onCopyToClipboard: (String) -> Unit,
    private val onShowToast: (String) -> Unit,
    private val onSiteNotification: (title: String, body: String, targetUrl: String, dedupKey: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private inline fun runIfFunPayMainThread(crossinline block: () -> Unit) {
        mainHandler.post {
            val currentUrl = webViewRef()?.url
            if (UrlUtils.isFunPayHost(currentUrl)) {
                block()
            }
        }
    }

    @JavascriptInterface
    fun openPlugins() {
        runIfFunPayMainThread {
            onOpenPlugins()
        }
    }

    @JavascriptInterface
    fun openLiteBot() {
        runIfFunPayMainThread {
            onOpenLiteBot()
        }
    }

    @JavascriptInterface
    fun reportLiteBotOrders(ordersJson: String?) {
        val safeJson = ordersJson?.take(200_000)?.trim().orEmpty()
        if (safeJson.isBlank()) return
        runIfFunPayMainThread {
            onLiteBotOrdersScanned(safeJson)
        }
    }

    @JavascriptInterface
    fun copyToClipboard(text: String?) {
        val safeText = text?.take(500)?.trim().orEmpty()
        if (safeText.isBlank()) return
        runIfFunPayMainThread {
            onCopyToClipboard(safeText)
        }
    }

    @JavascriptInterface
    fun log(pluginName: String?, level: String?, message: String?) {
        val safePlugin = pluginName?.take(64)?.ifBlank { "Cardinal" } ?: "Cardinal"
        val safeLevel = level?.take(16)?.ifBlank { "INFO" } ?: "INFO"
        val safeMsg = message?.take(500)?.trim().orEmpty()
        if (safeMsg.isBlank()) return
        runIfFunPayMainThread {
            onCardinalLog(safePlugin, safeLevel, safeMsg)
        }
    }

    @JavascriptInterface
    fun recordStat(pluginId: String?) {
        val safeId = pluginId?.take(64).orEmpty()
        if (safeId.isBlank()) return
        runIfFunPayMainThread {
            onPluginActionStat(safeId)
        }
    }

    @JavascriptInterface
    fun consumeAutoDelivery(lotKeyword: String?, deliveredLine: String?) {
        val safeKeyword = lotKeyword?.take(120)?.trim().orEmpty()
        val safeLine = deliveredLine?.take(500)?.trim().orEmpty()
        if (safeKeyword.isBlank() || safeLine.isBlank()) return
        runIfFunPayMainThread {
            onAutoDeliveryConsumed(safeKeyword, safeLine)
        }
    }

    @JavascriptInterface
    fun toast(message: String?) {
        val safeMsg = message?.take(200)?.trim().orEmpty()
        if (safeMsg.isBlank()) return
        runIfFunPayMainThread {
            onShowToast(safeMsg)
        }
    }

    @JavascriptInterface
    fun notifySiteEvent(title: String?, body: String?, targetUrl: String?, dedupKey: String?) {
        val safeTitle = title?.take(120)?.trim().orEmpty().ifBlank { "FunPay" }
        val safeBody = body?.take(300)?.trim().orEmpty().ifBlank { "Новое уведомление на сайте" }
        val safeUrl = targetUrl?.take(500)?.trim().orEmpty().ifBlank { UrlUtils.FUNPAY_HOME_URL }
        val safeKey = dedupKey?.take(160)?.trim().orEmpty()
        runIfFunPayMainThread {
            onSiteNotification(safeTitle, safeBody, safeUrl, safeKey)
        }
    }

    @JavascriptInterface
    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }
}

object CardinalJsEngine {

    fun buildMenuAndPluginsScript(
        config: CardinalConfigState,
        isLightTheme: Boolean = false
    ): String {
        val payload = encodeConfigJson(config)
        val escapedPayloadLiteral = JSONObject.quote(payload)
        val lightFlag = if (isLightTheme) "true" else "false"
        return """
            (function() {
                try {
                    var cfg = JSON.parse($escapedPayloadLiteral);
                    var isLightTheme = $lightFlag;
                    window.__funTopCardinalConfig = cfg;

                    // 1. Inject Cardinal Menu Item into FunPay Hamburger Menu (where Login / Help / etc. live)
                    function ensureCardinalMenuItem() {
                        var navLists = document.querySelectorAll('.navbar-collapse ul.navbar-nav, #navbar ul.navbar-nav, #header ul.navbar-nav');
                        if (!navLists || navLists.length === 0) return;

                        var targetUl = null;
                        for (var i = 0; i < navLists.length; i++) {
                            var ul = navLists[i];
                            var html = (ul.innerHTML || '').toLowerCase();
                            if (html.indexOf('login') !== -1 || html.indexOf('support') !== -1 ||
                                html.indexOf('помощь') !== -1 || html.indexOf('войти') !== -1 ||
                                html.indexOf('выход') !== -1 || html.indexOf('logout') !== -1) {
                                targetUl = ul;
                                break;
                            }
                        }
                        if (!targetUl) {
                            targetUl = navLists[navLists.length - 1];
                        }
                        if (!targetUl) return;

                        var existing = document.getElementById('funtop-plugins-nav-item');
                        var badgeText = cfg.activeCount > 0 ? ('Cardinal · ' + cfg.activeCount) : 'Cardinal';
                        if (existing) {
                            var badgeEl = existing.querySelector('.funtop-cardinal-badge');
                            if (badgeEl) badgeEl.textContent = badgeText;
                            if (existing.parentElement !== targetUl) {
                                targetUl.appendChild(existing);
                            }
                            return;
                        }

                        var li = document.createElement('li');
                        li.id = 'funtop-plugins-nav-item';
                        li.className = 'funtop-plugins-nav-item';
                        li.innerHTML = '<a href="javascript:void(0)" id="funtop-plugins-link" role="button">' +
                            '<span class="funtop-plugins-title">🧩 Плагины</span>' +
                            '<span class="funtop-cardinal-badge">' + badgeText + '</span>' +
                            '</a>';

                        var link = li.querySelector('#funtop-plugins-link');
                        link.addEventListener('click', function(e) {
                            e.preventDefault();
                            e.stopPropagation();
                            try {
                                var collapse = document.querySelector('.navbar-collapse.in, .navbar-collapse.show');
                                var toggleBtn = document.querySelector('.navbar-toggle');
                                if (collapse && toggleBtn) {
                                    toggleBtn.click();
                                }
                                if (collapse) {
                                    collapse.classList.remove('in');
                                    collapse.classList.remove('show');
                                }
                            } catch (err) {}
                            if (window.FunTopBridge && window.FunTopBridge.openPlugins) {
                                window.FunTopBridge.openPlugins();
                            }
                        });

                        var items = targetUl.children;
                        var inserted = false;
                        for (var j = 0; j < items.length; j++) {
                            var itemText = (items[j].textContent || '').toLowerCase();
                            if (itemText.indexOf('войти') !== -1 || itemText.indexOf('log in') !== -1 || itemText.indexOf('профиль') !== -1) {
                                targetUl.insertBefore(li, items[j]);
                                inserted = true;
                                break;
                            }
                        }
                        if (!inserted) {
                            targetUl.insertBefore(li, targetUl.firstChild);
                        }
                    }

                    // 2. Define window.Cardinal JS API for built-in & custom plugins
                    window.__funTopChatListeners = window.__funTopChatListeners || [];
                    window.__funTopOrderListeners = window.__funTopOrderListeners || [];
                    window.__funTopOrderStatusListeners = window.__funTopOrderStatusListeners || [];
                    window.__funTopPluginTimers = window.__funTopPluginTimers || [];
                    window.Cardinal = {
                        version: '2.1-funtop-lite',
                        log: function(pluginName, msg, level) {
                            if (window.FunTopBridge && window.FunTopBridge.log) {
                                window.FunTopBridge.log(pluginName || 'Cardinal', level || 'INFO', String(msg || ''));
                            }
                        },
                        notify: function(title, body) {
                            var safeTitle = String(title || 'Cardinal');
                            var safeBody = String(body || '');
                            if (window.FunTopBridge && window.FunTopBridge.log) {
                                window.FunTopBridge.log(safeTitle, 'INFO', safeBody);
                            }
                            if (window.FunTopBridge && window.FunTopBridge.notifySiteEvent) {
                                window.FunTopBridge.notifySiteEvent(safeTitle, safeBody, window.location.href, 'py_notify_' + safeTitle + '_' + safeBody.slice(0, 40));
                            }
                        },
                        toast: function(msg) {
                            if (window.FunTopBridge && window.FunTopBridge.toast) {
                                window.FunTopBridge.toast(String(msg || ''));
                            }
                        },
                        addStyle: function(id, cssText) {
                            var s = document.getElementById(id);
                            if (!s) {
                                s = document.createElement('style');
                                s.id = id;
                                (document.head || document.documentElement).appendChild(s);
                            }
                            s.textContent = cssText;
                        },
                        onChatMessage: function(cb) {
                            if (typeof cb === 'function') {
                                window.__funTopChatListeners.push(cb);
                            }
                        },
                        onNewOrder: function(cb) {
                            if (typeof cb === 'function') {
                                window.__funTopOrderListeners.push(cb);
                            }
                        },
                        onOrderConfirmed: function(cb) {
                            if (typeof cb === 'function') {
                                window.__funTopOrderStatusListeners.push(cb);
                            }
                        },
                        setInterval: function(cb, seconds) {
                            if (typeof cb !== 'function') return null;
                            var safeSec = Math.max(30, parseInt(seconds, 10) || 60);
                            var t = window.setInterval(function() {
                                try { cb(); } catch (err) {}
                            }, safeSec * 1000);
                            window.__funTopPluginTimers.push(t);
                            return t;
                        },
                        sendMessage: function(text) {
                            var box = document.querySelector('.chat-form textarea, textarea[name="content"], #chat-message-input');
                            var btn = document.querySelector('.chat-form button[type="submit"], button.chat-btn-send, .chat-form .btn-info, .chat-form .btn-primary');
                            if (!box) return false;
                            var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
                            if (setter) setter.call(box, text);
                            else box.value = text;
                            box.dispatchEvent(new Event('input', { bubbles: true }));
                            box.dispatchEvent(new Event('change', { bubbles: true }));
                            if (btn) {
                                setTimeout(function() { btn.click(); }, 120);
                            }
                            return true;
                        },
                        insertMessage: function(text) {
                            var box = document.querySelector('.chat-form textarea, textarea[name="content"], #chat-message-input');
                            if (!box) return false;
                            var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
                            if (setter) setter.call(box, text);
                            else box.value = text;
                            box.dispatchEvent(new Event('input', { bubbles: true }));
                            box.focus();
                            return true;
                        }
                    };

                    // Inject Cardinal UI styles once
                    window.Cardinal.addStyle('funtop-cardinal-style', `
                        #funtop-plugins-nav-item > a {
                            display: flex !important;
                            align-items: center !important;
                            justify-content: space-between !important;
                            gap: 10px !important;
                            background: ` + (isLightTheme ? '#FEF2F2' : 'linear-gradient(90deg, rgba(235, 17, 18, 0.18), rgba(56, 189, 248, 0.14))') + ` !important;
                            border: 1px solid ` + (isLightTheme ? '#FCA5A5' : 'rgba(56, 189, 248, 0.35)') + ` !important;
                            border-radius: 10px !important;
                            margin: 6px 10px !important;
                            padding: 9px 12px !important;
                            color: ` + (isLightTheme ? '#0F172A' : '#F8FAFC') + ` !important;
                            font-weight: 600 !important;
                        }
                        #funtop-plugins-nav-item > a:hover {
                            background: ` + (isLightTheme ? '#FEE2E2' : 'linear-gradient(90deg, rgba(235, 17, 18, 0.30), rgba(56, 189, 248, 0.25))') + ` !important;
                        }
                        .funtop-cardinal-badge {
                            display: inline-block !important;
                            padding: 2px 8px !important;
                            border-radius: 999px !important;
                            background: #EB1112 !important;
                            color: #FFFFFF !important;
                            font-size: 11px !important;
                            font-weight: 700 !important;
                            border: 1px solid #FBBF24 !important;
                        }
                        #funtop-macros-bar {
                            display: flex !important;
                            flex-wrap: nowrap !important;
                            overflow-x: auto !important;
                            scrollbar-width: none !important;
                            align-items: center !important;
                            gap: 6px !important;
                            padding: 2px 10px 6px 10px !important;
                            margin: 0 !important;
                            background: transparent !important;
                            background-color: transparent !important;
                            border: none !important;
                            border-radius: 0 !important;
                        }
                        #funtop-macros-bar::-webkit-scrollbar {
                            display: none !important;
                        }
                        .funtop-macro-chip {
                            background: ` + (isLightTheme ? '#FFFFFF' : 'rgba(43, 45, 49, 0.92)') + ` !important;
                            background-color: ` + (isLightTheme ? '#FFFFFF' : 'rgba(43, 45, 49, 0.92)') + ` !important;
                            background-image: none !important;
                            color: ` + (isLightTheme ? '#0F172A' : '#F2F3F5') + ` !important;
                            border: 1px solid ` + (isLightTheme ? '#CBD5E1' : 'rgba(255, 255, 255, 0.12)') + ` !important;
                            box-shadow: none !important;
                            border-radius: 999px !important;
                            padding: 6px 12px !important;
                            font-size: 12px !important;
                            font-weight: 600 !important;
                            white-space: nowrap !important;
                            flex: 0 0 auto !important;
                            cursor: pointer !important;
                        }
                        .funtop-macro-chip-delivery {
                            background: ` + (isLightTheme ? '#FEE2E2' : 'rgba(235, 17, 18, 0.22)') + ` !important;
                            background-color: ` + (isLightTheme ? '#FEE2E2' : 'rgba(235, 17, 18, 0.22)') + ` !important;
                            border-color: ` + (isLightTheme ? '#FCA5A5' : 'rgba(248, 113, 113, 0.55)') + ` !important;
                            color: ` + (isLightTheme ? '#991B1B' : '#FFFFFF') + ` !important;
                        }
                        .funtop-profit-hint {
                            margin-top: 6px !important;
                            padding: 6px 10px !important;
                            border-radius: 8px !important;
                            background: #132238 !important;
                            border: 1px solid #38BDF8 !important;
                            color: #BAE6FD !important;
                            font-size: 12px !important;
                            font-weight: 600 !important;
                        }
                        .funtop-scam-alert {
                            margin-top: 6px !important;
                            padding: 7px 10px !important;
                            border-radius: 8px !important;
                            background: rgba(185, 28, 28, 0.25) !important;
                            border: 1px solid #EF4444 !important;
                            color: #FECACA !important;
                            font-size: 12px !important;
                            font-weight: 600 !important;
                        }
                    `);

                    ensureCardinalMenuItem();

                    // Clear previous timers cleanly before re-applying settings
                    if (window.__funTopOnlineTimer) {
                        clearInterval(window.__funTopOnlineTimer);
                        window.__funTopOnlineTimer = null;
                    }
                    if (window.__funTopRaiseTimer) {
                        clearInterval(window.__funTopRaiseTimer);
                        window.__funTopRaiseTimer = null;
                    }
                    if (window.__funTopPushTimer) {
                        clearInterval(window.__funTopPushTimer);
                        window.__funTopPushTimer = null;
                    }

                    // 2.5 AndroidPushSystem Plugin (Forwards FunPay web alerts, badges, and new chat messages to Android notifications)
                    if (!window.__funTopNotifHooked) {
                        window.__funTopNotifHooked = true;
                        try {
                            var OrigNotif = window.Notification;
                            var WrappedNotif = function(title, options) {
                                var cfgNow = window.__funTopCardinalConfig || {};
                                var pushCfg = cfgNow.plugins && cfgNow.plugins['${CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM}'];
                                var opts = options || {};
                                if (pushCfg && pushCfg.enabled && window.FunTopBridge && window.FunTopBridge.notifySiteEvent) {
                                    var target = (opts.data && opts.data.url) ? String(opts.data.url) : window.location.href;
                                    window.FunTopBridge.notifySiteEvent(
                                        String(title || 'FunPay'),
                                        String(opts.body || 'Новое событие на сайте'),
                                        target,
                                        'webnotif_' + String(title || '') + '_' + String(opts.body || '').slice(0, 40)
                                    );
                                }
                                if (typeof OrigNotif === 'function') {
                                    try { return new OrigNotif(title, options); } catch (e) {}
                                }
                                this.title = title;
                                this.close = function() {};
                            };
                            WrappedNotif.permission = 'granted';
                            WrappedNotif.requestPermission = function(cb) {
                                if (typeof cb === 'function') { try { cb('granted'); } catch (e) {} }
                                return Promise.resolve('granted');
                            };
                            window.Notification = WrappedNotif;
                        } catch (e) {}
                    }

                    function runAndroidPushSystem() {
                        var pushPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM}'];
                        if (!pushPlugin || !pushPlugin.enabled) return;
                        if (!window.FunTopBridge || !window.FunTopBridge.notifySiteEvent) return;

                        var path = (window.location.pathname || '').toLowerCase();

                        var checkBadgeDelta = function(storageKey, selector, titleText, bodyPrefix, targetUrl) {
                            var el = document.querySelector(selector);
                            var count = 0;
                            if (el) {
                                var m = (el.textContent || '').trim().match(/\d+/);
                                if (m) count = parseInt(m[0], 10) || 0;
                            }
                            var prevRaw = sessionStorage.getItem(storageKey);
                            if (prevRaw === null) {
                                sessionStorage.setItem(storageKey, String(count));
                                return;
                            }
                            var prev = parseInt(prevRaw, 10) || 0;
                            if (count > prev) {
                                sessionStorage.setItem(storageKey, String(count));
                                window.FunTopBridge.notifySiteEvent(
                                    titleText,
                                    bodyPrefix + count,
                                    targetUrl,
                                    storageKey + '_' + count
                                );
                            } else if (count !== prev) {
                                sessionStorage.setItem(storageKey, String(count));
                            }
                        };

                        checkBadgeDelta(
                            'funtop_badge_chat',
                            'a[href*="/chat"] .badge, .badge-chat, .menu-item-chat .badge',
                            'Новое сообщение на FunPay',
                            'Непрочитанных диалогов: ',
                            'https://funpay.com/chat/'
                        );
                        checkBadgeDelta(
                            'funtop_badge_sales',
                            'a[href*="/orders/trade"] .badge, .badge-trade',
                            'Новое событие в продажах',
                            'Активных уведомлений в продажах: ',
                            'https://funpay.com/orders/trade'
                        );
                        checkBadgeDelta(
                            'funtop_badge_orders',
                            'a[href="/orders/"] .badge, a[href*="/orders"] .badge-orders',
                            'Обновление в заказах',
                            'Уведомлений по заказам: ',
                            'https://funpay.com/orders/'
                        );

                        // Title unread counter fallback e.g. "(1) FunPay"
                        var titleMatch = (document.title || '').match(/^\((\d+)\)/);
                        var titleCount = titleMatch ? (parseInt(titleMatch[1], 10) || 0) : 0;
                        var prevTitleRaw = sessionStorage.getItem('funtop_title_count');
                        if (prevTitleRaw === null) {
                            sessionStorage.setItem('funtop_title_count', String(titleCount));
                        } else {
                            var prevTitleCount = parseInt(prevTitleRaw, 10) || 0;
                            if (titleCount > prevTitleCount) {
                                sessionStorage.setItem('funtop_title_count', String(titleCount));
                                window.FunTopBridge.notifySiteEvent(
                                    'FunPay: новое уведомление',
                                    'Непрочитанных уведомлений: ' + titleCount,
                                    window.location.href,
                                    'title_' + titleCount
                                );
                            } else if (titleCount !== prevTitleCount) {
                                sessionStorage.setItem('funtop_title_count', String(titleCount));
                            }
                        }

                        // Active chat live incoming message detector (ignores initial history on page open)
                        if (path.indexOf('/chat') === 0) {
                            var chatKey = (window.location.pathname || '') + (window.location.search || '');
                            var initFlagKey = 'funtop_chat_notif_init_' + chatKey;
                            var chatMsgs = document.querySelectorAll('.chat-msg-item, .chat-message');
                            if (!sessionStorage.getItem(initFlagKey)) {
                                chatMsgs.forEach(function(m) { m.setAttribute('data-funtop-notif-seen', '1'); });
                                sessionStorage.setItem(initFlagKey, '1');
                            } else if (chatMsgs.length > 0) {
                                var myEl = document.querySelector('.user-link-name');
                                var myUser = myEl ? (myEl.textContent || '').trim().toLowerCase() : '';
                                var partnerEl = document.querySelector('.chat-header .media-heading a, .chat-head a[href*="/users/"]');
                                var partnerName = partnerEl ? (partnerEl.textContent || '').trim() : 'Покупатель';
                                chatMsgs.forEach(function(m) {
                                    if (m.getAttribute('data-funtop-notif-seen') === '1') return;
                                    m.setAttribute('data-funtop-notif-seen', '1');
                                    var authEl = m.querySelector('.chat-msg-author-link, .media-heading');
                                    var auth = authEl ? (authEl.textContent || '').trim().toLowerCase() : '';
                                    var isMine = m.classList.contains('chat-msg-author-me') ||
                                        m.classList.contains('own') ||
                                        (myUser && auth === myUser);
                                    if (!isMine) {
                                        var txtEl = m.querySelector('.chat-msg-text, .message-text') || m;
                                        var preview = (txtEl.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 140);
                                        if (preview) {
                                            window.FunTopBridge.notifySiteEvent(
                                                'Сообщение · ' + partnerName,
                                                preview,
                                                window.location.href,
                                                'msg_' + chatKey + '_' + preview.slice(0, 40)
                                            );
                                        }
                                    }
                                });
                            }
                        }
                    }

                    var pushPluginNow = cfg.plugins['${CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM}'];
                    if (pushPluginNow && pushPluginNow.enabled) {
                        window.__funTopPushTimer = setInterval(runAndroidPushSystem, 3000);
                    }

                    // 3. AlwaysOnline Plugin
                    var onlinePlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_ALWAYS_ONLINE}'];
                    if (onlinePlugin && onlinePlugin.enabled) {
                        var sec = Math.max(20, onlinePlugin.intervalSeconds || 60);
                        var pingOnline = function() {
                            fetch('/', { method: 'GET', credentials: 'include' })
                                .then(function(res) {
                                    if (res.ok && window.FunTopBridge) {
                                        window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_ALWAYS_ONLINE}');
                                    }
                                })
                                .catch(function() {});
                        };
                        window.__funTopOnlineTimer = setInterval(pingOnline, sec * 1000);
                    }

                    // 4. AutoRaise Plugin (both scheduled & manual trigger)
                    window.__funTopRunAutoRaiseNow = function(isManual) {
                        try {
                            var raiseButtons = document.querySelectorAll('.js-lot-raise');
                            if (raiseButtons && raiseButtons.length > 0) {
                                var count = 0;
                                raiseButtons.forEach(function(btn) {
                                    if (!btn.disabled) {
                                        btn.click();
                                        count++;
                                    }
                                });
                                if (count > 0) {
                                    Cardinal.log('Автоподнятие', 'Нажато кнопок поднятия лотов: ' + count, 'SUCCESS');
                                    if (window.FunTopBridge) window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_AUTO_RAISE}');
                                    if (isManual) Cardinal.toast('Лоты отправлены на поднятие (' + count + ')');
                                    return;
                                }
                            }
                            // Fallback: inspect user profile for lot raise nodes
                            var profileLink = document.querySelector('a[href*="/users/"].user-link-name, .user-link-name[href*="/users/"], #header a[href*="/users/"]');
                            if (!profileLink) {
                                if (isManual) {
                                    Cardinal.log('Автоподнятие', 'Откройте страницу «Мои лоты» или войдите в аккаунт FunPay.', 'WARN');
                                    Cardinal.toast('Войдите в аккаунт или откройте «Мои лоты»');
                                }
                                return;
                            }
                            fetch(profileLink.href, { credentials: 'include' })
                                .then(function(r) { return r.text(); })
                                .then(function(html) {
                                    var matches = html.match(/\/lots\/(\d+)\/trade/g);
                                    if (!matches || matches.length === 0) {
                                        Cardinal.log('Автоподнятие', 'Активные торговые категории не найдены.', 'INFO');
                                        if (isManual) Cardinal.toast('Активные лоты не найдены');
                                        return;
                                    }
                                    var unique = [];
                                    matches.forEach(function(m) { if (unique.indexOf(m) === -1) unique.push(m); });
                                    var raisedAny = false;
                                    unique.slice(0, 6).forEach(function(tradePath) {
                                        fetch(tradePath, { credentials: 'include' })
                                            .then(function(rt) { return rt.text(); })
                                            .then(function(tHtml) {
                                                var gameMatch = tHtml.match(/data-game="(\d+)"/);
                                                var nodeMatches = tHtml.match(/data-node="(\d+)"/g) || [];
                                                if (!gameMatch) return;
                                                var form = new URLSearchParams();
                                                form.append('game_id', gameMatch[1]);
                                                nodeMatches.forEach(function(nm) {
                                                    var id = nm.match(/\d+/)[0];
                                                    form.append('node_ids[]', id);
                                                });
                                                fetch('/lots/raise', {
                                                    method: 'POST',
                                                    credentials: 'include',
                                                    headers: {
                                                        'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
                                                        'X-Requested-With': 'XMLHttpRequest'
                                                    },
                                                    body: form.toString()
                                                })
                                                .then(function(rr) { return rr.json(); })
                                                .then(function(data) {
                                                    if (data && !data.error) {
                                                        raisedAny = true;
                                                        Cardinal.log('Автоподнятие', (data.msg || 'Лоты успешно подняты!').replace(/<[^>]*>/g, ''), 'SUCCESS');
                                                        if (window.FunTopBridge) window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_AUTO_RAISE}');
                                                        if (isManual) Cardinal.toast('Лоты подняты!');
                                                    } else if (data && data.msg) {
                                                        Cardinal.log('Автоподнятие', data.msg.replace(/<[^>]*>/g, ''), 'INFO');
                                                        if (isManual && !raisedAny) Cardinal.toast(data.msg.replace(/<[^>]*>/g, ''));
                                                    }
                                                })
                                                .catch(function() {});
                                            })
                                            .catch(function() {});
                                    });
                                })
                                .catch(function() {});
                        } catch (e) {}
                    };

                    var raisePlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_AUTO_RAISE}'];
                    if (raisePlugin && raisePlugin.enabled) {
                        var raiseSec = Math.max(60, raisePlugin.intervalSeconds || 14400);
                        window.__funTopRaiseTimer = setInterval(function() {
                            window.__funTopRunAutoRaiseNow(false);
                        }, raiseSec * 1000);
                    }

                    // 5. Chat Plugins (Macros, AutoResponse, AutoDelivery, OrderGuard)
                    function runChatPlugins() {
                        if (window.location.pathname.indexOf('/chat') === -1) return;
                        var chatForm = document.querySelector('.chat-form');
                        var macrosPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_CHAT_MACROS}'];
                        var deliveryPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_AUTO_DELIVERY}'];

                        if (chatForm && ((macrosPlugin && macrosPlugin.enabled) || (deliveryPlugin && deliveryPlugin.enabled))) {
                            var bar = document.getElementById('funtop-macros-bar');
                            var barSig = JSON.stringify({
                                m: (macrosPlugin && macrosPlugin.enabled) ? cfg.chatMacros : [],
                                d: (deliveryPlugin && deliveryPlugin.enabled) ? cfg.autoDeliveryLots : []
                            });
                            if (!bar || bar.getAttribute('data-funtop-bar-sig') !== barSig) {
                                if (!bar) {
                                    bar = document.createElement('div');
                                    bar.id = 'funtop-macros-bar';
                                    chatForm.parentNode.insertBefore(bar, chatForm);
                                }
                                bar.setAttribute('data-funtop-bar-sig', barSig);
                                bar.innerHTML = '';

                                if (macrosPlugin && macrosPlugin.enabled && cfg.chatMacros) {
                                    cfg.chatMacros.forEach(function(m) {
                                        var btn = document.createElement('button');
                                        btn.type = 'button';
                                        btn.className = 'funtop-macro-chip';
                                        btn.textContent = m.label;
                                        btn.addEventListener('click', function() {
                                            Cardinal.insertMessage(m.message);
                                            if (window.FunTopBridge) window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_CHAT_MACROS}');
                                        });
                                        bar.appendChild(btn);
                                    });
                                }

                                if (deliveryPlugin && deliveryPlugin.enabled && cfg.autoDeliveryLots) {
                                    cfg.autoDeliveryLots.forEach(function(lot) {
                                        if (!lot.items || lot.items.length === 0) return;
                                        var dBtn = document.createElement('button');
                                        dBtn.type = 'button';
                                        dBtn.className = 'funtop-macro-chip funtop-macro-chip-delivery';
                                        dBtn.textContent = '🎁 ' + lot.lotKeyword + ' (' + lot.items.length + ')';
                                        dBtn.addEventListener('click', function() {
                                            var nextItem = lot.items[0];
                                            if (!nextItem) return;
                                            Cardinal.sendMessage(nextItem);
                                            Cardinal.log('Автовыдача', 'Выдан товар по лоту «' + lot.lotKeyword + '»', 'SUCCESS');
                                            if (window.FunTopBridge) {
                                                window.FunTopBridge.consumeAutoDelivery(lot.lotKeyword, nextItem);
                                                window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_AUTO_DELIVERY}');
                                            }
                                            lot.items.shift();
                                            bar.removeAttribute('data-funtop-bar-sig');
                                            runChatPlugins();
                                        });
                                        bar.appendChild(dBtn);
                                    });
                                }
                                if (bar.children.length === 0) bar.remove();
                            }
                        }

                        var messages = document.querySelectorAll('.chat-msg-item, .chat-message');
                        var myUserEl = document.querySelector('.user-link-name');
                        var myName = myUserEl ? (myUserEl.textContent || '').trim().toLowerCase() : '';
                        var buyerEl = document.querySelector('.chat-header .media-heading a, .chat-head a[href*="/users/"]');
                        var buyerName = buyerEl ? (buyerEl.textContent || '').trim() : 'друг';

                        var guardPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_ORDER_GUARD}'];
                        var respPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_AUTO_RESPONSE}'];

                        messages.forEach(function(msgEl, idx) {
                            var textEl = msgEl.querySelector('.chat-msg-text, .message-text') || msgEl;
                            var msgText = (textEl.textContent || '').trim();
                            if (!msgText) return;

                            var authorEl = msgEl.querySelector('.chat-msg-author-link, .media-heading');
                            var authorName = authorEl ? (authorEl.textContent || '').trim().toLowerCase() : '';
                            var isOwn = msgEl.classList.contains('chat-msg-author-me') ||
                                msgEl.classList.contains('own') ||
                                (myName && authorName === myName);

                            // OrderGuard Scam Link Scanner
                            if (guardPlugin && guardPlugin.enabled && !isOwn && msgEl.getAttribute('data-funtop-guarded') !== '1') {
                                var lowerMsg = msgText.toLowerCase();
                                var hasExternalLink = /https?:\/\/(?!(?:[a-z0-9-]+\.)?funpay\.com\b)[^\s]+/i.test(msgText);
                                var hasScamWords = /(код из смс|проверка карт|служба поддержки.*перейди|администратор.*ссылк|tg:|t\.me\/)/i.test(lowerMsg);
                                if (hasExternalLink || hasScamWords) {
                                    msgEl.setAttribute('data-funtop-guarded', '1');
                                    var warn = document.createElement('div');
                                    warn.className = 'funtop-scam-alert';
                                    warn.textContent = '⚠️ Cardinal Защита: обнаружена внешняя ссылка или подозрительная фраза. Не передавайте коды и не переходите по сторонним сайтам!';
                                    msgEl.appendChild(warn);
                                    if (window.FunTopBridge) window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_ORDER_GUARD}');
                                }
                            }

                            // AutoResponse & imported plugin chat listeners on newest incoming message
                            if (!isOwn && idx === messages.length - 1) {
                                if (respPlugin && respPlugin.enabled && cfg.autoResponseRules) {
                                    var msgId = msgEl.getAttribute('data-id') || (window.location.pathname + ':' + msgText.slice(0, 60));
                                    var seenKey = 'funtop_ar_' + msgId;
                                    if (!sessionStorage.getItem(seenKey)) {
                                        var lower = msgText.toLowerCase();
                                        for (var r = 0; r < cfg.autoResponseRules.length; r++) {
                                            var rule = cfg.autoResponseRules[r];
                                            if (rule.trigger && lower.indexOf(rule.trigger.toLowerCase()) !== -1) {
                                                sessionStorage.setItem(seenKey, '1');
                                                var replyText = rule.reply.replace(/\{username\}/g, buyerName);
                                                Cardinal.sendMessage(replyText);
                                                Cardinal.log('Автоответчик', 'Триггер «' + rule.trigger + '» → отправлен ответ', 'SUCCESS');
                                                if (window.FunTopBridge) window.FunTopBridge.recordStat('${CardinalPluginsRepository.PLUGIN_AUTO_RESPONSE}');
                                                break;
                                            }
                                        }
                                    }
                                }

                                var cbSig = window.__funTopCustomSig || '0';
                                if (msgEl.getAttribute('data-funtop-cb-sig') !== cbSig) {
                                    msgEl.setAttribute('data-funtop-cb-sig', cbSig);
                                    var orderIdMatch = msgText.match(/#([A-Z0-9]{6,12})/i);
                                    var orderId = orderIdMatch ? ('#' + orderIdMatch[1].toUpperCase()) : '';
                                    var msgPayload = { text: msgText, author: buyerName, isOwn: false, orderId: orderId };
                                    if (window.__funTopChatListeners && window.__funTopChatListeners.length > 0) {
                                        window.__funTopChatListeners.forEach(function(cb) {
                                            try { cb(msgPayload); } catch (cbErr) {}
                                        });
                                    }
                                    var lowerEvt = msgText.toLowerCase();
                                    if (window.__funTopOrderListeners && window.__funTopOrderListeners.length > 0 &&
                                        (lowerEvt.indexOf('оплатил заказ') !== -1 || lowerEvt.indexOf('paid for order') !== -1)) {
                                        window.__funTopOrderListeners.forEach(function(cb) {
                                            try { cb(msgPayload); } catch (cbErr) {}
                                        });
                                    }
                                    if (window.__funTopOrderStatusListeners && window.__funTopOrderStatusListeners.length > 0 &&
                                        (lowerEvt.indexOf('подтвердил выполнение заказа') !== -1 || lowerEvt.indexOf('confirmed the order') !== -1)) {
                                        window.__funTopOrderStatusListeners.forEach(function(cb) {
                                            try { cb(msgPayload); } catch (cbErr) {}
                                        });
                                    }
                                }
                            }
                        });
                    }

                    // 6. ProfitCalc Plugin on lot offer edit pages
                    function runProfitCalc() {
                        var calcPlugin = cfg.plugins['${CardinalPluginsRepository.PLUGIN_PROFIT_CALC}'];
                        if (!calcPlugin || !calcPlugin.enabled) return;
                        var priceInput = document.querySelector('input[name="price"], input[name*="price"]');
                        if (!priceInput) return;
                        var hint = document.getElementById('funtop-profit-hint');
                        if (!hint) {
                            hint = document.createElement('div');
                            hint.id = 'funtop-profit-hint';
                            hint.className = 'funtop-profit-hint';
                            priceInput.parentNode.appendChild(hint);
                            var updateHint = function() {
                                var val = parseFloat((priceInput.value || '').replace(',', '.'));
                                var fee = cfg.commissionPercent || 9.0;
                                if (!isNaN(val) && val > 0) {
                                    var buyerPrice = (val * (1 + fee / 100)).toFixed(2);
                                    var netIfBuyer = (val * (1 - fee / 100)).toFixed(2);
                                    hint.textContent = '📊 Cardinal (~' + fee + '%): покупатель увидит ~' + buyerPrice + ' | чистыми от суммы ~' + netIfBuyer;
                                } else {
                                    hint.textContent = '📊 Cardinal Калькулятор комиссии активен (~' + fee + '%)';
                                }
                            };
                            priceInput.addEventListener('input', updateHint);
                            updateHint();
                        }
                    }

                    // 7. Auto-converted & Custom Cardinal Plugins
                    var customSig = window.location.href + '|' + JSON.stringify((cfg.customScripts || []).map(function(c) {
                        return c.id + ':' + (c.code ? c.code.length : 0);
                    }));
                    if (window.__funTopCustomSig !== customSig) {
                        window.__funTopCustomSig = customSig;
                        window.__funTopChatListeners = [];
                        window.__funTopOrderListeners = [];
                        window.__funTopOrderStatusListeners = [];
                        if (window.__funTopPluginTimers && window.__funTopPluginTimers.length > 0) {
                            window.__funTopPluginTimers.forEach(function(t) { try { clearInterval(t); } catch (te) {} });
                        }
                        window.__funTopPluginTimers = [];
                        if (cfg.customScripts && cfg.customScripts.length > 0) {
                            cfg.customScripts.forEach(function(cs) {
                                try {
                                    var fn = new Function('Cardinal', cs.code);
                                    fn(window.Cardinal);
                                    if (window.FunTopBridge) window.FunTopBridge.recordStat(cs.id);
                                } catch (err) {
                                    Cardinal.log(cs.name || 'Плагин', 'Ошибка: ' + (err && err.message ? err.message : err), 'ERROR');
                                }
                            });
                        }
                    }

                    runAndroidPushSystem();
                    runChatPlugins();
                    runProfitCalc();

                    if (!window.__funTopCardinalObserver && document.documentElement) {
                        var cardTimer = null;
                        window.__funTopCardinalObserver = new MutationObserver(function() {
                            if (cardTimer) return;
                            cardTimer = setTimeout(function() {
                                cardTimer = null;
                                ensureCardinalMenuItem();
                                runAndroidPushSystem();
                                runChatPlugins();
                                runProfitCalc();
                            }, 400);
                        });
                        window.__funTopCardinalObserver.observe(document.documentElement, {
                            childList: true,
                            subtree: true
                        });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    private fun encodeConfigJson(config: CardinalConfigState): String {
        val root = JSONObject()
        root.put("activeCount", config.activeCount)
        root.put("commissionPercent", config.commissionPercent)

        val pluginsMap = JSONObject()
        val customScripts = JSONArray()
        config.plugins.forEach { p ->
            pluginsMap.put(
                p.id,
                JSONObject().apply {
                    put("enabled", p.enabled)
                    put("intervalSeconds", p.intervalSeconds)
                }
            )
            if (!p.isBuiltIn && p.enabled && p.customJsCode.isNotBlank()) {
                customScripts.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("code", p.customJsCode)
                    }
                )
            }
        }
        root.put("plugins", pluginsMap)
        root.put("customScripts", customScripts)

        val rulesArr = JSONArray()
        config.autoResponseRules.forEach { r ->
            rulesArr.put(JSONObject().apply {
                put("trigger", r.trigger)
                put("reply", r.reply)
            })
        }
        root.put("autoResponseRules", rulesArr)

        val deliveryArr = JSONArray()
        config.autoDeliveryLots.forEach { lot ->
            val itemsArr = JSONArray()
            lot.items.forEach { itemsArr.put(it) }
            deliveryArr.put(JSONObject().apply {
                put("lotKeyword", lot.lotKeyword)
                put("items", itemsArr)
            })
        }
        root.put("autoDeliveryLots", deliveryArr)

        val macrosArr = JSONArray()
        config.chatMacros.forEach { m ->
            macrosArr.put(JSONObject().apply {
                put("label", m.label)
                put("message", m.message)
            })
        }
        root.put("chatMacros", macrosArr)

        return root.toString()
    }
}
