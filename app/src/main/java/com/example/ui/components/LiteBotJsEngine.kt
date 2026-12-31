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
            put("useWillPayEnabled", config.useWillPayEnabled)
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
                            scrollbar-width: none !important;
                            align-items: center !important;
                            gap: 4px !important;
                            padding: 4px 8px !important;
                            margin: 0 10px 6px 10px !important;
                            background: ` + (lb.isLightTheme ? '#F1F5F9' : 'rgba(35, 36, 40, 0.90)') + ` !important;
                            border: 1px solid ` + (lb.isLightTheme ? '#CBD5E1' : 'rgba(255, 255, 255, 0.08)') + ` !important;
                            border-radius: 999px !important;
                        }
                        #funtop-lite-emoji-bar::-webkit-scrollbar {
                            display: none !important;
                        }
                        .funtop-lite-emoji-btn {
                            background: transparent !important;
                            background-color: transparent !important;
                            background-image: none !important;
                            border: none !important;
                            box-shadow: none !important;
                            border-radius: 50% !important;
                            width: 32px !important;
                            height: 32px !important;
                            min-width: 32px !important;
                            flex: 0 0 auto !important;
                            display: inline-flex !important;
                            align-items: center !important;
                            justify-content: center !important;
                            font-size: 18px !important;
                            padding: 0 !important;
                            cursor: pointer !important;
                        }
                        #funtop-lite-willpay-wrap {
                            margin-top: 10px !important;
                            margin-bottom: 12px !important;
                        }
                        .funtop-lite-willpay-lbl {
                            display: block !important;
                            font-size: 12px !important;
                            font-weight: 700 !important;
                            text-transform: uppercase !important;
                            color: ` + (lb.isLightTheme ? '#334155' : '#CBD5E1') + ` !important;
                            margin-bottom: 5px !important;
                        }
                        .funtop-lite-willpay-field {
                            display: flex !important;
                            align-items: center !important;
                            background: ` + (lb.isLightTheme ? '#FFFFFF' : 'rgba(9, 18, 30, 0.72)') + ` !important;
                            border: 1px solid ` + lb.borderHex + ` !important;
                            border-radius: 6px !important;
                            padding: 4px 10px !important;
                        }
                        .funtop-lite-willpay-input {
                            width: 100% !important;
                            min-width: 0 !important;
                            background: transparent !important;
                            border: none !important;
                            outline: none !important;
                            color: ` + (lb.isLightTheme ? '#0F172A' : '#F8FAFC') + ` !important;
                            font-size: 14px !important;
                            font-weight: 600 !important;
                            padding: 4px 0 !important;
                        }
                        .funtop-lite-willpay-unit {
                            font-size: 13px !important;
                            font-weight: 700 !important;
                            color: ` + (lb.isLightTheme ? '#334155' : '#E2E8F0') + ` !important;
                            margin-left: 8px !important;
                            white-space: nowrap !important;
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

                        // Will Pay ("ЗАПЛАЧУ" / "TO BE PAID" -> auto-calculates quantity into "ПОЛУЧУ" / "amount")
                        function setNativeInputValue(inputEl, valStr) {
                            if (!inputEl) return;
                            var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                            if (setter) setter.call(inputEl, valStr);
                            else inputEl.value = valStr;
                            inputEl.dispatchEvent(new Event('input', { bubbles: true }));
                            inputEl.dispatchEvent(new Event('change', { bubbles: true }));
                            inputEl.dispatchEvent(new Event('keyup', { bubbles: true }));
                        }

                        function detectNativePayInput(amountInput) {
                            var direct = document.querySelector('input[name="sum"], input[name="pay"], input[name="payment"], input.calc-sum, .js-calc-sum');
                            if (direct && direct !== amountInput && direct.type !== 'hidden') return direct;

                            var labels = document.querySelectorAll('label, .control-label, .form-label, .calc-label');
                            for (var i = 0; i < labels.length; i++) {
                                var txt = (labels[i].textContent || '').trim().toLowerCase();
                                if (txt.indexOf('заплачу') !== -1 || txt.indexOf('to be paid') !== -1 ||
                                    txt.indexOf('i will pay') !== -1 || txt.indexOf('you pay') !== -1 ||
                                    txt.indexOf('к оплате') !== -1) {
                                    var grp = labels[i].closest('.form-group, .calc-item, .calc-col, div') || labels[i].parentElement;
                                    var inp = grp ? grp.querySelector('input[type="text"], input[type="number"], input:not([type="hidden"])') : null;
                                    if (inp && inp !== amountInput) return inp;
                                }
                            }

                            if (amountInput) {
                                var rowContainer = amountInput.closest('.row, .calc-table, .calc-row, .form-group');
                                if (rowContainer) {
                                    var inputs = rowContainer.querySelectorAll('input[type="text"], input[type="number"], input:not([type="hidden"])');
                                    for (var j = 0; j < inputs.length; j++) {
                                        var cand = inputs[j];
                                        var candName = (cand.getAttribute('name') || '').toLowerCase();
                                        if (cand !== amountInput && cand.id !== 'funtop-willpay-pay' && candName.indexOf('field') === -1) {
                                            var nearTxt = (rowContainer.textContent || '').toLowerCase();
                                            if (nearTxt.indexOf('заплачу') !== -1 || nearTxt.indexOf('to be paid') !== -1 ||
                                                nearTxt.indexOf('i will pay') !== -1 || nearTxt.indexOf('⇄') !== -1) {
                                                return cand;
                                            }
                                        }
                                    }
                                }
                            }
                            return null;
                        }

                        function detectCurrency(orderForm) {
                            var scopeTxt = ((orderForm ? orderForm.textContent : '') || (document.body ? document.body.textContent : '') || '');
                            var m = scopeTxt.match(/(?:from|от)\s*\d+(?:[.,]\d+)?\s*([₽$€₴])/i) || scopeTxt.match(/\d+(?:[.,]\d+)?\s*([₽$€₴])/);
                            return m ? m[1] : '₽';
                        }

                        function detectUnitPrice(orderForm, amountInput) {
                            if (amountInput) {
                                var attrPrice = parseFloat((amountInput.getAttribute('data-price') || '').replace(',', '.'));
                                if (!isNaN(attrPrice) && attrPrice > 0) return attrPrice;
                            }
                            var qtyNow = amountInput ? (parseFloat((amountInput.value || '1').replace(',', '.')) || 1) : 1;

                            var hintEls = (orderForm || document).querySelectorAll('.form-control-static, .pull-right, .text-mini, .payment-value, .lot-offer-price, .offer-price, .js-calc-price, label, span, div');
                            var hintUnitPrice = 0;
                            for (var i = 0; i < hintEls.length; i++) {
                                var el = hintEls[i];
                                if (el.children && el.children.length > 3) continue;
                                var t = (el.textContent || '').trim();
                                if (t.length > 80) continue;
                                var hm = t.match(/(?:from|от)\s*[₽$€₴]?\s*(\d+(?:[\s.,]\d+)?)/i);
                                if (hm) {
                                    var parsedHint = parseFloat(hm[1].replace(/\s+/g, '').replace(',', '.'));
                                    if (!isNaN(parsedHint) && parsedHint > 0) {
                                        var grpEl = el.closest('.form-group') || el.parentElement;
                                        var parentTxt = (grpEl ? grpEl.textContent : '') || '';
                                        var divMatch = parentTxt.match(/(?:for|за)\s*(\d+)\s*(?:unit|шт|ед|[a-zа-я])/i);
                                        var divisor = divMatch ? (parseInt(divMatch[1], 10) || 1) : 1;
                                        hintUnitPrice = parsedHint / Math.max(divisor, 1);
                                        break;
                                    }
                                }
                            }

                            var methodOpt = orderForm ? orderForm.querySelector('select[name="method"] option:checked') : null;
                            if (methodOpt) {
                                var optAttr = parseFloat((methodOpt.getAttribute('data-price') || methodOpt.getAttribute('data-unit-price') || '').replace(',', '.'));
                                if (!isNaN(optAttr) && optAttr > 0) return optAttr;
                                var optTxt = (methodOpt.textContent || '').replace(/\s+/g, '').replace(',', '.');
                                var om = optTxt.match(/(\d+(?:\.\d+)?)[₽$€₴]?/);
                                if (om) {
                                    var optVal = parseFloat(om[1]);
                                    if (!isNaN(optVal) && optVal > 0) {
                                        if (hintUnitPrice > 0 && qtyNow >= 10 && optVal <= hintUnitPrice * 2.5) {
                                            return optVal;
                                        }
                                        return optVal / Math.max(qtyNow, 1);
                                    }
                                }
                            }

                            if (hintUnitPrice > 0) return hintUnitPrice;

                            var priceCandEl = document.querySelector('.lot-offer-price, .offer-price, .payment-value');
                            if (priceCandEl) {
                                var pm = (priceCandEl.textContent || '').replace(/\s+/g, '').replace(',', '.').match(/(\d+(?:\.\d+)?)/);
                                if (pm) {
                                    var pv = parseFloat(pm[1]);
                                    if (!isNaN(pv) && pv > 0) return pv / Math.max(qtyNow, 1);
                                }
                            }

                            var btnEl = orderForm ? orderForm.querySelector('button[type="submit"], .btn-primary, .btn-info') : null;
                            if (btnEl) {
                                var bm = (btnEl.textContent || '').replace(/\s+/g, '').replace(',', '.').match(/(\d+(?:\.\d+)?)/);
                                if (bm) {
                                    var bv = parseFloat(bm[1]);
                                    if (!isNaN(bv) && bv > 0) return bv / Math.max(qtyNow, 1);
                                }
                            }
                            return 0;
                        }

                        function formatCalculatedQty(budget, unitPrice, amountInput) {
                            if (isNaN(budget) || budget <= 0 || unitPrice <= 0) return '';
                            var stepAttr = ((amountInput ? amountInput.getAttribute('step') : '') || '').toLowerCase();
                            var allowDecimals = path.indexOf('/chips') !== -1 || stepAttr === 'any' || stepAttr.indexOf('.') !== -1;
                            if (allowDecimals) {
                                var q = budget / unitPrice;
                                return q > 0 ? String(parseFloat(q.toFixed(2))) : '';
                            }
                            return String(Math.max(1, Math.floor(budget / unitPrice)));
                        }

                        if (!lb.useWillPayEnabled) {
                            var oldWpWrap = document.getElementById('funtop-lite-willpay-wrap');
                            if (oldWpWrap) oldWpWrap.remove();
                        } else if (path.indexOf('/chips') !== -1 || path.indexOf('/lots') !== -1) {
                            var amountInput = document.querySelector('input[name="amount"], input.calc-amount, .js-calc-amount');
                            var nativePay = detectNativePayInput(amountInput);

                            if (nativePay && amountInput) {
                                var oldWrap = document.getElementById('funtop-lite-willpay-wrap');
                                if (oldWrap) oldWrap.remove();

                                nativePay.readOnly = false;
                                nativePay.disabled = false;
                                nativePay.removeAttribute('readonly');
                                nativePay.removeAttribute('disabled');

                                if (nativePay.getAttribute('data-funtop-wp-bound') !== '1') {
                                    nativePay.setAttribute('data-funtop-wp-bound', '1');
                                    var handleNativePayInput = function() {
                                        if (!window.__funTopLiteBotConfig || !window.__funTopLiteBotConfig.useWillPayEnabled) return;
                                        var typedRaw = nativePay.value || '';
                                        var budget = parseFloat(typedRaw.replace(',', '.'));
                                        if (isNaN(budget) || budget <= 0) return;
                                        var prevAmt = amountInput.value;
                                        setTimeout(function() {
                                            if (amountInput.value !== prevAmt) return;
                                            var orderForm = amountInput.closest('form') || document;
                                            var up = detectUnitPrice(orderForm, amountInput);
                                            if (up <= 0) return;
                                            var qtyStr = formatCalculatedQty(budget, up, amountInput);
                                            if (qtyStr) {
                                                setNativeInputValue(amountInput, qtyStr);
                                                if ((nativePay.value || '') !== typedRaw) {
                                                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                                                    if (setter) setter.call(nativePay, typedRaw);
                                                    else nativePay.value = typedRaw;
                                                }
                                            }
                                        }, 30);
                                    };
                                    nativePay.addEventListener('input', handleNativePayInput);
                                    nativePay.addEventListener('keyup', handleNativePayInput);
                                    nativePay.addEventListener('change', handleNativePayInput);
                                    var nativeForm = amountInput.closest('form') || document;
                                    var nativeMethodSel = nativeForm.querySelector('select[name="method"]');
                                    if (nativeMethodSel && nativeMethodSel.getAttribute('data-funtop-wp-msel') !== '1') {
                                        nativeMethodSel.setAttribute('data-funtop-wp-msel', '1');
                                        nativeMethodSel.addEventListener('change', function() {
                                            setTimeout(handleNativePayInput, 60);
                                        });
                                    }
                                }
                            } else if (amountInput) {
                                var orderForm = amountInput.closest('form') || amountInput.parentElement;
                                var unitPrice = detectUnitPrice(orderForm, amountInput);
                                var wrap = document.getElementById('funtop-lite-willpay-wrap');

                                if (unitPrice > 0) {
                                    if (!wrap) {
                                        var isEnglishPage = ((document.documentElement.lang || '').toLowerCase().indexOf('en') === 0) ||
                                            ((orderForm ? orderForm.textContent : '').toLowerCase().indexOf('to be received') !== -1) ||
                                            ((orderForm ? orderForm.textContent : '').toLowerCase().indexOf('payment method') !== -1);
                                        var payLabel = isEnglishPage ? 'TO BE PAID' : 'ЗАПЛАЧУ';
                                        var curUnit = detectCurrency(orderForm);

                                        wrap = document.createElement('div');
                                        wrap.id = 'funtop-lite-willpay-wrap';
                                        wrap.className = 'form-group';
                                        wrap.innerHTML =
                                            '<label class="funtop-lite-willpay-lbl" for="funtop-willpay-pay">' + payLabel + '</label>' +
                                            '<div class="funtop-lite-willpay-field">' +
                                                '<input id="funtop-willpay-pay" class="funtop-lite-willpay-input" type="number" step="0.01" min="0" inputmode="decimal" placeholder="0.00">' +
                                                '<span class="funtop-lite-willpay-unit">' + curUnit + '</span>' +
                                            '</div>';

                                        var anchorGrp = amountInput.closest('.form-group') || amountInput.closest('.input-group') || amountInput;
                                        anchorGrp.parentNode.insertBefore(wrap, anchorGrp.nextSibling);

                                        var payInp = wrap.querySelector('#funtop-willpay-pay');
                                        var syncPayFromAmount = function() {
                                            var up = parseFloat(wrap.getAttribute('data-unit-price') || String(unitPrice)) || unitPrice;
                                            var q = parseFloat((amountInput.value || '').replace(',', '.'));
                                            payInp.value = (!isNaN(q) && q > 0 && up > 0) ? (q * up).toFixed(2) : '';
                                        };
                                        syncPayFromAmount();

                                        payInp.addEventListener('input', function() {
                                            var up = parseFloat(wrap.getAttribute('data-unit-price') || String(unitPrice)) || unitPrice;
                                            var budget = parseFloat((payInp.value || '').replace(',', '.'));
                                            if (isNaN(budget) || budget <= 0 || up <= 0) return;
                                            var qtyStr = formatCalculatedQty(budget, up, amountInput);
                                            if (qtyStr) {
                                                setNativeInputValue(amountInput, qtyStr);
                                            }
                                        });

                                        amountInput.addEventListener('input', function() {
                                            if (document.activeElement !== payInp) {
                                                syncPayFromAmount();
                                            }
                                        });

                                        var methodSelect = orderForm ? orderForm.querySelector('select[name="method"]') : null;
                                        if (methodSelect) {
                                            methodSelect.addEventListener('change', function() {
                                                setTimeout(function() {
                                                    var nextPrice = detectUnitPrice(orderForm, amountInput);
                                                    if (nextPrice > 0) {
                                                        wrap.setAttribute('data-unit-price', String(nextPrice));
                                                        if (document.activeElement === payInp) {
                                                            payInp.dispatchEvent(new Event('input', { bubbles: true }));
                                                        } else {
                                                            syncPayFromAmount();
                                                        }
                                                    }
                                                }, 50);
                                            });
                                        }
                                    }
                                    wrap.setAttribute('data-unit-price', String(unitPrice));
                                }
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
        """.trimIndent() + "\n" + LiteBotExtrasJs.buildExtrasScript(config)
    }
}
