package com.example.ui.components

import com.example.data.LiteBotConfigState
import org.json.JSONObject

object LiteBotJsEngine {

    fun buildLiteBotScript(config: LiteBotConfigState): String {
        val payload = JSONObject().apply {
            put("themeId", config.selectedTheme.id)
            put("themeTitle", config.selectedTheme.title)
            put("isLightTheme", config.selectedTheme.isLight && config.customBackgroundDataUri.isBlank())
            put("accentHex", config.selectedTheme.accentHex)
            put("accentBorderHex", config.selectedTheme.accentBorderHex)
            put("panelHex", config.selectedTheme.panelHex)
            put("borderHex", config.selectedTheme.borderHex)
            put("linkHex", config.selectedTheme.linkHex)
            put("nickGradient", config.nicknameEffect.cssGradient)
            put("nickGlow", config.nicknameEffect.glowHex)
            put("hideBalance", config.hideBalance)
            put("highlightOwnLots", config.highlightOwnLots)
            put("showRealPrices", config.showRealPrices)
            put("copyOrderIdButton", config.copyOrderIdButton)
            put("emojiBarEnabled", config.emojiBarEnabled)
            put("welcomeMessageEnabled", config.welcomeMessageEnabled)
            put("welcomeMessageText", config.welcomeMessageText)
            put("afterConfirmReplyEnabled", config.afterConfirmReplyEnabled)
            put("afterConfirmReplyText", config.afterConfirmReplyText)
            put("reviewAutoReplyEnabled", config.reviewAutoReplyEnabled)
            put("reviewAutoReplyText", config.reviewAutoReplyText)
            put("commissionPercent", config.commissionPercent)
        }.toString()

        val quotedPayload = JSONObject.quote(payload)

        return """
            (function() {
                try {
                    var lb = JSON.parse($quotedPayload);
                    window.__funTopLiteBotConfig = lb;

                    // 1. Inject "Lite Bot" menu item right alongside Plugins / Login / Help
                    function ensureLiteBotMenuItem() {
                        var navLists = document.querySelectorAll('.navbar-collapse ul.navbar-nav, #navbar ul.navbar-nav, #header ul.navbar-nav');
                        if (!navLists || navLists.length === 0) return;

                        var targetUl = null;
                        for (var i = 0; i < navLists.length; i++) {
                            var ul = navLists[i];
                            var html = (ul.innerHTML || '').toLowerCase();
                            if (html.indexOf('login') !== -1 || html.indexOf('support') !== -1 ||
                                html.indexOf('помощь') !== -1 || html.indexOf('войти') !== -1 ||
                                html.indexOf('выход') !== -1 || html.indexOf('logout') !== -1 ||
                                html.indexOf('funtop-plugins-nav-item') !== -1) {
                                targetUl = ul;
                                break;
                            }
                        }
                        if (!targetUl) targetUl = navLists[navLists.length - 1];
                        if (!targetUl) return;

                        var existing = document.getElementById('funtop-litebot-nav-item');
                        if (existing) {
                            var themeBadge = existing.querySelector('.funtop-lite-badge');
                            if (themeBadge) themeBadge.textContent = lb.themeTitle;
                            if (existing.parentElement !== targetUl) {
                                targetUl.appendChild(existing);
                            }
                            return;
                        }

                        var li = document.createElement('li');
                        li.id = 'funtop-litebot-nav-item';
                        li.className = 'funtop-litebot-nav-item';
                        li.innerHTML = '<a href="javascript:void(0)" id="funtop-litebot-link" role="button">' +
                            '<span class="funtop-lite-title">⚡ Lite Bot</span>' +
                            '<span class="funtop-lite-badge">' + lb.themeTitle + '</span>' +
                            '</a>';

                        li.querySelector('#funtop-litebot-link').addEventListener('click', function(e) {
                            e.preventDefault();
                            e.stopPropagation();
                            try {
                                var collapse = document.querySelector('.navbar-collapse.in, .navbar-collapse.show');
                                var toggleBtn = document.querySelector('.navbar-toggle');
                                if (collapse && toggleBtn) toggleBtn.click();
                                if (collapse) {
                                    collapse.classList.remove('in');
                                    collapse.classList.remove('show');
                                }
                            } catch (err) {}
                            if (window.FunTopBridge && window.FunTopBridge.openLiteBot) {
                                window.FunTopBridge.openLiteBot();
                            }
                        });

                        var cardinalItem = document.getElementById('funtop-plugins-nav-item');
                        if (cardinalItem && cardinalItem.parentElement === targetUl) {
                            cardinalItem.insertAdjacentElement('afterend', li);
                        } else {
                            targetUl.insertBefore(li, targetUl.firstChild);
                        }
                    }

                    // 2. Lite Bot Dynamic Styles
                    var lbStyle = document.getElementById('funtop-litebot-style');
                    if (!lbStyle) {
                        lbStyle = document.createElement('style');
                        lbStyle.id = 'funtop-litebot-style';
                        (document.head || document.documentElement).appendChild(lbStyle);
                    }
                    lbStyle.textContent = `
                        #funtop-litebot-nav-item > a {
                            display: flex !important;
                            align-items: center !important;
                            justify-content: space-between !important;
                            gap: 10px !important;
                            background: ` + (lb.isLightTheme ? '#EFF6FF' : 'linear-gradient(90deg, rgba(56, 189, 248, 0.16), rgba(251, 191, 36, 0.12))') + ` !important;
                            border: 1px solid ` + (lb.isLightTheme ? '#93C5FD' : 'rgba(56, 189, 248, 0.35)') + ` !important;
                            border-radius: 10px !important;
                            margin: 4px 10px 8px 10px !important;
                            padding: 9px 12px !important;
                            color: ` + (lb.isLightTheme ? '#0F172A' : '#F8FAFC') + ` !important;
                            font-weight: 600 !important;
                        }
                        .funtop-lite-badge {
                            display: inline-block !important;
                            padding: 2px 8px !important;
                            border-radius: 999px !important;
                            background: ` + lb.panelHex + ` !important;
                            color: ` + lb.linkHex + ` !important;
                            font-size: 11px !important;
                            font-weight: 700 !important;
                            border: 1px solid ` + lb.linkHex + ` !important;
                        }
                        ` + (lb.nickGradient ? `
                        .funtop-lite-nick-fx {
                            background: ` + lb.nickGradient + ` !important;
                            -webkit-background-clip: text !important;
                            background-clip: text !important;
                            color: transparent !important;
                            -webkit-text-fill-color: transparent !important;
                            font-weight: 800 !important;
                            text-shadow: 0 0 12px ` + lb.nickGlow + `55 !important;
                        }
                        ` : '') + `
                        .funtop-lite-own-lot {
                            border: 1.5px solid ` + lb.accentBorderHex + ` !important;
                            box-shadow: inset 3px 0 0 ` + lb.accentHex + ` !important;
                        }
                        .funtop-lite-own-badge {
                            display: inline-block !important;
                            margin-left: 6px !important;
                            padding: 1px 6px !important;
                            border-radius: 6px !important;
                            background: ` + lb.accentHex + ` !important;
                            color: #FFFFFF !important;
                            font-size: 10px !important;
                            font-weight: 700 !important;
                        }
                        .funtop-lite-real-price {
                            display: block !important;
                            font-size: 11px !important;
                            line-height: 1.25 !important;
                            color: #34D399 !important;
                            font-weight: 600 !important;
                            margin-top: 4px !important;
                        }
                        .funtop-lite-copy-id {
                            display: inline-flex !important;
                            align-items: center !important;
                            gap: 4px !important;
                            margin-left: 6px !important;
                            padding: 1px 7px !important;
                            border-radius: 6px !important;
                            background: ` + lb.panelHex + ` !important;
                            border: 1px solid ` + lb.borderHex + ` !important;
                            color: ` + lb.linkHex + ` !important;
                            font-size: 11px !important;
                            cursor: pointer !important;
                        }
                        #funtop-lite-emoji-bar {
                            display: flex !important;
                            flex-wrap: nowrap !important;
                            overflow-x: auto !important;
                            gap: 6px !important;
                            padding: 6px 8px !important;
                            margin-bottom: 6px !important;
                            background: ` + lb.panelHex + ` !important;
                            border: 1px solid ` + lb.borderHex + ` !important;
                            border-radius: 10px !important;
                        }
                        .funtop-lite-emoji-btn {
                            background: transparent !important;
                            border: none !important;
                            font-size: 18px !important;
                            padding: 2px 5px !important;
                            cursor: pointer !important;
                        }
                        ` + (lb.hideBalance ? `
                        .badge-balance, .balances-value, .user-balance, a[href*="/account/balance"] .badge {
                            filter: blur(5px) !important;
                            transition: filter 0.2s ease !important;
                        }
                        .badge-balance:active, .balances-value:active {
                            filter: none !important;
                        }
                        ` : '') + `
                    `;

                    // 3. Apply Lite Bot Page Enhancements
                    function applyLiteBotEnhancements() {
                        ensureLiteBotMenuItem();

                        var path = (window.location.pathname || '').toLowerCase();

                        // Detect current logged-in user link & apply Lite Bot Nickname Gradient
                        var myProfileLink = document.querySelector('a.user-link-name[href*="/users/"], #header a[href*="/users/"]');
                        var myUserPath = '';
                        if (myProfileLink) {
                            try {
                                myUserPath = new URL(myProfileLink.href, window.location.origin).pathname.toLowerCase();
                            } catch (e) {}
                        }
                        document.querySelectorAll('.user-link-name, .profile-header h1, h1.page-header').forEach(function(el) {
                            if (lb.nickGradient) {
                                if (el === myProfileLink || (myUserPath && window.location.pathname.toLowerCase().indexOf(myUserPath) === 0)) {
                                    el.classList.add('funtop-lite-nick-fx');
                                }
                            } else {
                                el.classList.remove('funtop-lite-nick-fx');
                            }
                        });

                        // Highlight Own Lots & Show Real Prices (only process unstyled rows)
                        var lbRowSig = (lb.highlightOwnLots ? '1' : '0') + '_' + (lb.showRealPrices ? String(lb.commissionPercent || 9) : 'off');
                        if (lb.highlightOwnLots || lb.showRealPrices) {
                            var tcItems = document.querySelectorAll('.tc-item:not([data-funtop-lb-sig="' + lbRowSig + '"])');
                            tcItems.forEach(function(row) {
                                row.setAttribute('data-funtop-lb-sig', lbRowSig);
                                if (lb.highlightOwnLots && myUserPath && row.getAttribute('data-funtop-own-checked') !== '1') {
                                    row.setAttribute('data-funtop-own-checked', '1');
                                    var sellerLink = row.querySelector('a[href*="/users/"]');
                                    if (sellerLink) {
                                        try {
                                            var sellerPath = new URL(sellerLink.href, window.location.origin).pathname.toLowerCase();
                                            if (sellerPath === myUserPath) {
                                                row.classList.add('funtop-lite-own-lot');
                                                var desc = row.querySelector('.tc-desc-text, .tc-desc');
                                                if (desc && !desc.querySelector('.funtop-lite-own-badge')) {
                                                    var badge = document.createElement('span');
                                                    badge.className = 'funtop-lite-own-badge';
                                                    badge.textContent = 'Ваш лот';
                                                    desc.appendChild(badge);
                                                }
                                            }
                                        } catch (e) {}
                                    }
                                }

                                if (path.indexOf('/orders') === -1) {
                                    row.querySelectorAll('.funtop-lite-real-price').forEach(function(oldEl) { oldEl.remove(); });
                                    if (lb.showRealPrices) {
                                        var priceEl = row.querySelector('.tc-price');
                                        if (priceEl) {
                                            var rawPrice = (priceEl.textContent || '').replace(/\s+/g, '').replace(',', '.');
                                            var numMatch = rawPrice.match(/(\d+(?:\.\d+)?)/);
                                            if (numMatch) {
                                                var val = parseFloat(numMatch[1]);
                                                if (!isNaN(val) && val > 0) {
                                                    var net = (val * (1 - (lb.commissionPercent || 9) / 100)).toFixed(2);
                                                    var curMatch = (priceEl.textContent || '').match(/[₽$€₴]/);
                                                    var cur = curMatch ? (' ' + curMatch[0]) : '';
                                                    var span = document.createElement('span');
                                                    span.className = 'funtop-lite-real-price';
                                                    span.textContent = '≈ ' + net + cur + ' чистыми';
                                                    var descBox = row.querySelector('.tc-desc') || priceEl;
                                                    descBox.appendChild(span);
                                                }
                                            }
                                        }
                                    }
                                }
                            });
                        }

                        // Orders & Sales: Copy #ID + Live Statistics Scanner
                        if (path.indexOf('/orders') === 0) {
                            var isSalePage = path.indexOf('/orders/trade') === 0;
                            var scanned = [];

                            document.querySelectorAll('.tc-item').forEach(function(row) {
                                var idEl = row.querySelector('.tc-order');
                                var rawId = idEl ? (idEl.textContent || '').trim() : '';
                                var cleanId = rawId.replace(/[^A-Za-z0-9#]/g, '');

                                if (lb.copyOrderIdButton && idEl && cleanId && !row.querySelector('.funtop-lite-copy-id')) {
                                    var copyBtn = document.createElement('span');
                                    copyBtn.className = 'funtop-lite-copy-id';
                                    copyBtn.textContent = '📋 ' + cleanId;
                                    copyBtn.addEventListener('click', function(ev) {
                                        ev.preventDefault();
                                        ev.stopPropagation();
                                        if (window.FunTopBridge && window.FunTopBridge.copyToClipboard) {
                                            window.FunTopBridge.copyToClipboard(cleanId.replace('#', ''));
                                        }
                                    });
                                    idEl.appendChild(copyBtn);
                                }

                                if (cleanId) {
                                    var titleEl = row.querySelector('.order-desc, .tc-desc');
                                    var userEl = row.querySelector('.tc-user .media-user-name, .tc-user a');
                                    var priceEl = row.querySelector('.tc-price');
                                    var statusEl = row.querySelector('.tc-status');
                                    var dateEl = row.querySelector('.tc-date-time, .tc-date');

                                    var priceTxt = priceEl ? (priceEl.textContent || '').trim() : '';
                                    var numStr = priceTxt.replace(/\s+/g, '').replace(',', '.').match(/(\d+(?:\.\d+)?)/);
                                    var numVal = numStr ? parseFloat(numStr[1]) : 0;

                                    scanned.push({
                                        orderId: cleanId,
                                        title: titleEl ? (titleEl.textContent || '').trim().slice(0, 120) : '',
                                        counterparty: userEl ? (userEl.textContent || '').trim() : '',
                                        amountText: priceTxt,
                                        amountNumeric: isNaN(numVal) ? 0 : numVal,
                                        status: statusEl ? (statusEl.textContent || '').trim() : '',
                                        dateText: dateEl ? (dateEl.textContent || '').trim() : '',
                                        isSale: isSalePage
                                    });
                                }
                            });

                            var scanKey = path + ':' + scanned.length;
                            if (scanned.length > 0 && window.__funTopLastScannedKey !== scanKey) {
                                window.__funTopLastScannedKey = scanKey;
                                if (window.FunTopBridge && window.FunTopBridge.reportLiteBotOrders) {
                                    window.FunTopBridge.reportLiteBotOrders(JSON.stringify(scanned));
                                }
                            }
                        }

                        // Chat: Emoji Bar, Welcome Message, After-Confirm Auto-Reply
                        if (path.indexOf('/chat') === 0) {
                            var chatForm = document.querySelector('.chat-form');
                            if (chatForm && lb.emojiBarEnabled) {
                                if (!document.getElementById('funtop-lite-emoji-bar')) {
                                    var emojiBar = document.createElement('div');
                                    emojiBar.id = 'funtop-lite-emoji-bar';
                                    var emojis = ['🔥', '✅', '⚡', '💎', '🎁', '⭐', '❤️', '👍', '🎮', '🏆', '❄️', '🙏'];
                                    emojis.forEach(function(em) {
                                        var b = document.createElement('button');
                                        b.type = 'button';
                                        b.className = 'funtop-lite-emoji-btn';
                                        b.textContent = em;
                                        b.addEventListener('click', function() {
                                            var box = document.querySelector('.chat-form textarea, textarea[name="content"]');
                                            if (!box) return;
                                            var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
                                            var nextVal = (box.value || '') + em;
                                            if (setter) setter.call(box, nextVal);
                                            else box.value = nextVal;
                                            box.dispatchEvent(new Event('input', { bubbles: true }));
                                            box.focus();
                                        });
                                        emojiBar.appendChild(b);
                                    });
                                    chatForm.parentNode.insertBefore(emojiBar, chatForm);
                                }
                            } else {
                                var oldEmoji = document.getElementById('funtop-lite-emoji-bar');
                                if (oldEmoji) oldEmoji.remove();
                            }

                            var msgs = document.querySelectorAll('.chat-msg-item, .chat-message');
                            if (msgs.length > 0 && window.Cardinal && window.Cardinal.sendMessage) {
                                var myNameEl = document.querySelector('.user-link-name');
                                var myName = myNameEl ? (myNameEl.textContent || '').trim().toLowerCase() : '';
                                var hasOwnMsg = false;
                                msgs.forEach(function(m) {
                                    var a = m.querySelector('.chat-msg-author-link, .media-heading');
                                    var aName = a ? (a.textContent || '').trim().toLowerCase() : '';
                                    if (m.classList.contains('chat-msg-author-me') || m.classList.contains('own') || (myName && aName === myName)) {
                                        hasOwnMsg = true;
                                    }
                                });

                                var chatNodeId = (window.location.search || window.location.pathname || 'chat');

                                // Welcome message if buyer wrote and we haven't replied yet
                                if (lb.welcomeMessageEnabled && lb.welcomeMessageText && !hasOwnMsg) {
                                    var welcomeKey = 'funtop_lb_welcome_' + chatNodeId;
                                    if (!sessionStorage.getItem(welcomeKey)) {
                                        sessionStorage.setItem(welcomeKey, '1');
                                        window.Cardinal.sendMessage(lb.welcomeMessageText);
                                        if (window.FunTopBridge && window.FunTopBridge.log) {
                                            window.FunTopBridge.log('Lite Bot', 'SUCCESS', 'Отправлено приветствие новому покупателю');
                                        }
                                    }
                                }

                                // After-confirmation reply
                                if (lb.afterConfirmReplyEnabled && lb.afterConfirmReplyText) {
                                    var lastMsg = msgs[msgs.length - 1];
                                    var lastTxt = (lastMsg.textContent || '').toLowerCase();
                                    if (lastTxt.indexOf('подтвердил выполнение заказа') !== -1 || lastTxt.indexOf('confirmed the order') !== -1) {
                                        var confirmKey = 'funtop_lb_confirm_' + chatNodeId + '_' + msgs.length;
                                        if (!sessionStorage.getItem(confirmKey)) {
                                            sessionStorage.setItem(confirmKey, '1');
                                            window.Cardinal.sendMessage(lb.afterConfirmReplyText);
                                            if (window.FunTopBridge && window.FunTopBridge.log) {
                                                window.FunTopBridge.log('Lite Bot', 'SUCCESS', 'Отправлен автоответ после подтверждения заказа');
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Review Auto-Reply helper on order page
                        if (lb.reviewAutoReplyEnabled && lb.reviewAutoReplyText && path.indexOf('/orders/') === 0) {
                            var reviewTextarea = document.querySelector('.review-form textarea, .feedback-form textarea, form[action*="review"] textarea');
                            if (reviewTextarea && !reviewTextarea.value && reviewTextarea.getAttribute('data-funtop-review-filled') !== '1') {
                                reviewTextarea.setAttribute('data-funtop-review-filled', '1');
                                var setter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
                                if (setter) setter.call(reviewTextarea, lb.reviewAutoReplyText);
                                else reviewTextarea.value = lb.reviewAutoReplyText;
                                reviewTextarea.dispatchEvent(new Event('input', { bubbles: true }));
                            }
                        }
                    }

                    applyLiteBotEnhancements();

                    if (!window.__funTopLiteBotObserver && document.documentElement) {
                        var lbTimer = null;
                        window.__funTopLiteBotObserver = new MutationObserver(function() {
                            if (lbTimer) return;
                            lbTimer = setTimeout(function() {
                                lbTimer = null;
                                applyLiteBotEnhancements();
                            }, 400);
                        });
                        window.__funTopLiteBotObserver.observe(document.documentElement, {
                            childList: true,
                            subtree: true
                        });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }
}
