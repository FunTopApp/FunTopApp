package com.example.ui.components

import com.example.data.LiteBotConfigState
import org.json.JSONObject

object LiteBotExtrasJs {

    fun buildExtrasScript(config: LiteBotConfigState): String {
        val payload = JSONObject().apply {
            put("isLightTheme", config.selectedTheme.isLight && config.customBackgroundDataUri.isBlank())
            put("accentHex", config.selectedTheme.accentHex)
            put("panelHex", config.selectedTheme.panelHex)
            put("borderHex", config.selectedTheme.borderHex)
            put("linkHex", config.selectedTheme.linkHex)
            put("commissionPercent", config.commissionPercent)
            put("withdrawFeePercent", config.withdrawFeePercent)
            put("showPromoBadges", config.showPromoBadges)
            put("exactPriceHelper", config.exactPriceHelper)
            put("buyerLotLink", config.buyerLotLink)
            put("favoriteGamesEnabled", config.favoriteGamesEnabled)
            put("profileLotsPanel", config.profileLotsPanel)
            put("showCategoryCommission", config.showCategoryCommission)
            put("messageReplyQuotes", config.messageReplyQuotes)
            put("chatTagsEnabled", config.chatTagsEnabled)
            put("chatPinsEnabled", config.chatPinsEnabled)
            put("markAllReadButton", config.markAllReadButton)
            put("chatDraftsEnabled", config.chatDraftsEnabled)
            put("slashQuickReplies", config.slashQuickReplies)
            put("chatFoldersEnabled", config.chatFoldersEnabled)
            put("buyerStatsInChat", config.buyerStatsInChat)
            put("afkModeEnabled", config.afkModeEnabled)
            put("afkModeText", config.afkModeText)
            put("reviewChatAutoReplyEnabled", config.reviewChatAutoReplyEnabled)
            put("reviewChatAutoReplyText", config.reviewChatAutoReplyText)
            put("copyUnconfirmedIds", config.copyUnconfirmedIds)
            put("confirmReminderButton", config.confirmReminderButton)
            put("ordersSummaryBanner", config.ordersSummaryBanner)
            put("balanceStatsEnabled", config.balanceStatsEnabled)
        }.toString()

        val quoted = JSONObject.quote(payload)

        return """
            (function() {
                try {
                    var ex = JSON.parse($quoted);
                    window.__funTopLiteExtras = ex;

                    var style = document.getElementById('funtop-lb-extras-style');
                    if (!style) {
                        style = document.createElement('style');
                        style.id = 'funtop-lb-extras-style';
                        (document.head || document.documentElement).appendChild(style);
                    }
                    var surface = ex.isLightTheme ? '#FFFFFF' : 'rgba(30, 31, 36, 0.92)';
                    var textCol = ex.isLightTheme ? '#0F172A' : '#F2F3F5';
                    var mutedCol = ex.isLightTheme ? '#64748B' : '#949BA4';
                    var borderCol = ex.isLightTheme ? '#CBD5E1' : 'rgba(255,255,255,0.12)';
                    style.textContent = `
                        .ft-ext-bar {
                            display: flex !important;
                            flex-wrap: nowrap !important;
                            overflow-x: auto !important;
                            scrollbar-width: none !important;
                            gap: 6px !important;
                            padding: 6px 10px !important;
                            align-items: center !important;
                        }
                        .ft-ext-bar::-webkit-scrollbar { display: none !important; }
                        .ft-ext-pill {
                            background: ` + surface + ` !important;
                            color: ` + textCol + ` !important;
                            border: 1px solid ` + borderCol + ` !important;
                            border-radius: 999px !important;
                            padding: 5px 11px !important;
                            font-size: 12px !important;
                            font-weight: 600 !important;
                            white-space: nowrap !important;
                            flex: 0 0 auto !important;
                            cursor: pointer !important;
                        }
                        .ft-ext-pill.ft-active {
                            background: ` + ex.accentHex + ` !important;
                            border-color: ` + ex.linkHex + ` !important;
                            color: #FFFFFF !important;
                        }
                        .ft-ext-card {
                            margin: 8px 10px !important;
                            padding: 10px 12px !important;
                            border-radius: 12px !important;
                            background: ` + surface + ` !important;
                            border: 1px solid ` + borderCol + ` !important;
                            color: ` + textCol + ` !important;
                        }
                        .ft-ext-row {
                            display: flex !important;
                            flex-wrap: wrap !important;
                            gap: 8px !important;
                            align-items: center !important;
                        }
                        .ft-ext-input {
                            background: ` + (ex.isLightTheme ? '#F8FAFC' : 'rgba(15,23,42,0.75)') + ` !important;
                            color: ` + textCol + ` !important;
                            border: 1px solid ` + borderCol + ` !important;
                            border-radius: 8px !important;
                            padding: 6px 10px !important;
                            font-size: 13px !important;
                            flex: 1 1 130px !important;
                            min-width: 0 !important;
                        }
                        .ft-chat-action {
                            background: transparent !important;
                            border: none !important;
                            color: ` + mutedCol + ` !important;
                            font-size: 13px !important;
                            padding: 2px 6px !important;
                            cursor: pointer !important;
                        }
                        .ft-tag-dot {
                            display: inline-block !important;
                            padding: 1px 6px !important;
                            border-radius: 999px !important;
                            font-size: 10px !important;
                            font-weight: 700 !important;
                            margin-left: 4px !important;
                            color: #FFFFFF !important;
                        }
                        .ft-draft-preview {
                            color: #FB923C !important;
                            font-weight: 600 !important;
                        }
                        #ft-slash-popup {
                            position: relative !important;
                            margin: 0 10px 6px 10px !important;
                            background: ` + surface + ` !important;
                            border: 1px solid ` + ex.linkHex + ` !important;
                            border-radius: 12px !important;
                            padding: 6px !important;
                            display: flex !important;
                            flex-direction: column !important;
                            gap: 4px !important;
                        }
                        .ft-slash-item {
                            text-align: left !important;
                            background: transparent !important;
                            border: none !important;
                            color: ` + textCol + ` !important;
                            padding: 6px 8px !important;
                            border-radius: 8px !important;
                            font-size: 12px !important;
                            cursor: pointer !important;
                        }
                        .ft-slash-item:active { background: rgba(56,189,248,0.18) !important; }
                        ` + (ex.showPromoBadges ? `
                        .promo-offer, .tc-item[data-offer] .promo-badge, .offer-promo {
                            display: inline-flex !important;
                            opacity: 1 !important;
                            visibility: visible !important;
                        }
                        .tc-item[data-f="promo"], .tc-item.offer-promoted {
                            box-shadow: inset 3px 0 0 #F59E0B !important;
                        }
                        ` : '') + `
                    `;

                    function lsGet(k, def) {
                        try {
                            var v = localStorage.getItem(k);
                            return v ? JSON.parse(v) : def;
                        } catch (e) { return def; }
                    }
                    function lsSet(k, v) {
                        try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {}
                    }
                    function setTextareaVal(box, val) {
                        var s = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value').set;
                        if (s) s.call(box, val); else box.value = val;
                        box.dispatchEvent(new Event('input', { bubbles: true }));
                        box.focus();
                    }
                    function copyText(t, toastMsg) {
                        if (window.FunTopBridge && window.FunTopBridge.copyToClipboard) {
                            window.FunTopBridge.copyToClipboard(String(t || ''));
                        }
                        if (toastMsg && window.FunTopBridge && window.FunTopBridge.toast) {
                            window.FunTopBridge.toast(toastMsg);
                        }
                    }

                    function runExtras() {
                        var path = (window.location.pathname || '').toLowerCase();

                        // A. Favorite Games (★ on lot/chip pages + quick bar in header)
                        if (ex.favoriteGamesEnabled) {
                            var favs = lsGet('ft_fav_games', []);
                            if (path.indexOf('/lots/') === 0 || path.indexOf('/chips/') === 0) {
                                var h1 = document.querySelector('h1, .page-header');
                                if (h1 && !document.getElementById('ft-fav-star-btn')) {
                                    var star = document.createElement('button');
                                    star.id = 'ft-fav-star-btn';
                                    star.type = 'button';
                                    star.className = 'ft-ext-pill';
                                    star.style.marginLeft = '8px';
                                    var pageUrl = window.location.pathname;
                                    var pageTitle = (h1.textContent || document.title || 'Раздел').trim().slice(0, 32);
                                    var isFav = favs.some(function(f) { return f.url === pageUrl; });
                                    star.textContent = isFav ? '★ В избранном' : '☆ В избранное';
                                    if (isFav) star.classList.add('ft-active');
                                    star.addEventListener('click', function() {
                                        var list = lsGet('ft_fav_games', []);
                                        var idx = list.findIndex(function(f) { return f.url === pageUrl; });
                                        if (idx >= 0) {
                                            list.splice(idx, 1);
                                            star.textContent = '☆ В избранное';
                                            star.classList.remove('ft-active');
                                        } else {
                                            list.unshift({ title: pageTitle, url: pageUrl });
                                            list = list.slice(0, 12);
                                            star.textContent = '★ В избранном';
                                            star.classList.add('ft-active');
                                        }
                                        lsSet('ft_fav_games', list);
                                    });
                                    h1.appendChild(star);
                                }
                            }
                            if (favs.length > 0 && !document.getElementById('ft-fav-games-bar')) {
                                var content = document.getElementById('content') || document.querySelector('.content-with-cd');
                                if (content && content.parentNode) {
                                    var fbar = document.createElement('div');
                                    fbar.id = 'ft-fav-games-bar';
                                    fbar.className = 'ft-ext-bar';
                                    var lbl = document.createElement('span');
                                    lbl.style.fontSize = '11px';
                                    lbl.style.color = '#FBBF24';
                                    lbl.style.fontWeight = '700';
                                    lbl.textContent = '★ Избранное:';
                                    fbar.appendChild(lbl);
                                    favs.slice(0, 8).forEach(function(fg) {
                                        var a = document.createElement('a');
                                        a.href = fg.url;
                                        a.className = 'ft-ext-pill';
                                        a.textContent = fg.title;
                                        fbar.appendChild(a);
                                    });
                                    content.parentNode.insertBefore(fbar, content);
                                }
                            }
                        }

                        // B. Category Commission Badge on /lots/*/trade
                        if (ex.showCategoryCommission && /\/lots\/\d+\/trade/.test(path)) {
                            var heading = document.querySelector('h1, .page-header');
                            if (heading && !document.getElementById('ft-cat-comm-badge')) {
                                var cb = document.createElement('span');
                                cb.id = 'ft-cat-comm-badge';
                                cb.className = 'ft-ext-pill';
                                cb.style.marginLeft = '8px';
                                cb.textContent = 'Комиссия ~' + (ex.commissionPercent || 9) + '% • вывод ' + (ex.withdrawFeePercent || 6) + '%';
                                heading.appendChild(cb);
                            }
                        }

                        // C. Lot Edit Page: Exact Price (Buyer <-> Seller), Buyer Link, Cost/Net Profit
                        if (path.indexOf('/lots/offeredit') === 0) {
                            var priceInp = document.querySelector('input[name="price"]');
                            var form = document.querySelector('form.form-offer-editor') || (priceInp ? priceInp.closest('form') : null);
                            if (ex.buyerLotLink && !document.getElementById('ft-buyer-link-card')) {
                                var oidMatch = (window.location.search || '').match(/offer=(\d+)/);
                                if (oidMatch && form) {
                                    var buyerUrl = window.location.origin + '/lots/offer?id=' + oidMatch[1];
                                    var linkCard = document.createElement('div');
                                    linkCard.id = 'ft-buyer-link-card';
                                    linkCard.className = 'ft-ext-card';
                                    linkCard.innerHTML = '<div style="font-size:11px;font-weight:700;margin-bottom:4px;color:' + ex.linkHex + ';">Ссылка на лот для покупателя</div>' +
                                        '<div class="ft-ext-row">' +
                                        '<input class="ft-ext-input" readonly value="' + buyerUrl + '">' +
                                        '<button type="button" class="ft-ext-pill ft-active" id="ft-copy-lot-link">Копировать</button>' +
                                        '</div>';
                                    linkCard.querySelector('#ft-copy-lot-link').addEventListener('click', function() {
                                        copyText(buyerUrl, 'Ссылка на лот скопирована');
                                    });
                                    form.parentNode.insertBefore(linkCard, form);
                                }
                            }
                            if (ex.exactPriceHelper && priceInp && !document.getElementById('ft-exact-price-card')) {
                                var fee = parseFloat(ex.commissionPercent || 9) / 100;
                                var wFee = parseFloat(ex.withdrawFeePercent || 6) / 100;
                                var epCard = document.createElement('div');
                                epCard.id = 'ft-exact-price-card';
                                epCard.className = 'ft-ext-card';
                                epCard.innerHTML = '<div style="font-size:11px;font-weight:700;margin-bottom:6px;color:#34D399;">Точная цена (Продавец ⇄ Покупатель)</div>' +
                                    '<div class="ft-ext-row">' +
                                    '<input id="ft-ep-buyer" class="ft-ext-input" type="number" step="0.01" placeholder="Видит покупатель">' +
                                    '<input id="ft-ep-cost" class="ft-ext-input" type="number" step="0.01" placeholder="Себестоимость">' +
                                    '</div>' +
                                    '<div id="ft-ep-net" style="font-size:12px;margin-top:6px;font-weight:600;color:#34D399;"></div>';
                                priceInp.parentNode.appendChild(epCard);
                                var bInp = epCard.querySelector('#ft-ep-buyer');
                                var cInp = epCard.querySelector('#ft-ep-cost');
                                var netEl = epCard.querySelector('#ft-ep-net');
                                var refreshEp = function() {
                                    var seller = parseFloat((priceInp.value || '').replace(',', '.')) || 0;
                                    var cost = parseFloat((cInp.value || '').replace(',', '.')) || 0;
                                    var afterWithdraw = seller * (1 - wFee);
                                    var profit = afterWithdraw - cost;
                                    netEl.textContent = seller > 0
                                        ? ('К выводу (-' + (ex.withdrawFeePercent || 6) + '%): ' + afterWithdraw.toFixed(2) + (cost > 0 ? ' | Чистая прибыль: ' + profit.toFixed(2) : ''))
                                        : 'Введите цену лота для расчёта прибыли';
                                };
                                if (priceInp.value) {
                                    var sv = parseFloat(priceInp.value.replace(',', '.'));
                                    if (!isNaN(sv) && sv > 0) bInp.value = (sv * (1 + fee)).toFixed(2);
                                }
                                refreshEp();
                                priceInp.addEventListener('input', function() {
                                    var sv2 = parseFloat((priceInp.value || '').replace(',', '.'));
                                    if (!isNaN(sv2) && sv2 > 0 && document.activeElement !== bInp) {
                                        bInp.value = (sv2 * (1 + fee)).toFixed(2);
                                    }
                                    refreshEp();
                                });
                                bInp.addEventListener('input', function() {
                                    var bv = parseFloat((bInp.value || '').replace(',', '.'));
                                    if (!isNaN(bv) && bv > 0) {
                                        var calcSeller = (bv / (1 + fee)).toFixed(2);
                                        var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                                        if (setter) setter.call(priceInp, calcSeller); else priceInp.value = calcSeller;
                                        priceInp.dispatchEvent(new Event('input', { bubbles: true }));
                                        refreshEp();
                                    }
                                });
                                cInp.addEventListener('input', refreshEp);
                            }
                        }

                        // D. Profile Lots Control Panel (search + Raise All)
                        if (ex.profileLotsPanel && path.indexOf('/users/') === 0) {
                            var lotTables = document.querySelectorAll('.offer, .tc-table, .mb20');
                            if (lotTables.length > 0 && !document.getElementById('ft-profile-panel')) {
                                var pPanel = document.createElement('div');
                                pPanel.id = 'ft-profile-panel';
                                pPanel.className = 'ft-ext-card';
                                pPanel.innerHTML = '<div class="ft-ext-row">' +
                                    '<input id="ft-profile-search" class="ft-ext-input" placeholder="Поиск лота в профиле…">' +
                                    '<button type="button" id="ft-profile-raise" class="ft-ext-pill ft-active">⚡ Поднять все</button>' +
                                    '</div>';
                                lotTables[0].parentNode.insertBefore(pPanel, lotTables[0]);
                                pPanel.querySelector('#ft-profile-search').addEventListener('input', function(ev) {
                                    var q = (ev.target.value || '').trim().toLowerCase();
                                    document.querySelectorAll('.tc-item').forEach(function(row) {
                                        var txt = (row.textContent || '').toLowerCase();
                                        row.style.display = (!q || txt.indexOf(q) !== -1) ? '' : 'none';
                                    });
                                });
                                pPanel.querySelector('#ft-profile-raise').addEventListener('click', function() {
                                    if (window.__funTopRunAutoRaiseNow) {
                                        window.__funTopRunAutoRaiseNow(true);
                                    }
                                });
                            }
                        }

                        // E. Chat Enhancements (Folders, Pins, Tags, Mark Read All, Drafts, Reply Quotes, Slash Menu, Buyer Stats, AFK)
                        if (path.indexOf('/chat') === 0) {
                            var contactList = document.querySelector('.contact-list');
                            var chatItems = document.querySelectorAll('.contact-item');
                            var pins = lsGet('ft_chat_pins', {});
                            var tags = lsGet('ft_chat_tags', {});
                            var drafts = lsGet('ft_chat_drafts', {});
                            var activeFolder = window.__ftChatFolder || 'all';
                            var tagPalette = [
                                { name: '', color: '' },
                                { name: 'VIP', color: '#F59E0B' },
                                { name: 'Ждёт', color: '#3B82F6' },
                                { name: 'Готово', color: '#10B981' },
                                { name: 'Спор', color: '#EF4444' }
                            ];

                            if (contactList && (ex.chatFoldersEnabled || ex.markAllReadButton) && !document.getElementById('ft-chat-toolbar')) {
                                var tb = document.createElement('div');
                                tb.id = 'ft-chat-toolbar';
                                tb.className = 'ft-ext-bar';
                                if (ex.chatFoldersEnabled) {
                                    [
                                        { id: 'all', lbl: 'Все' },
                                        { id: 'order', lbl: 'Заказ' },
                                        { id: 'arb', lbl: 'Арбитраж' },
                                        { id: 'pin', lbl: '📌 Закрепы' }
                                    ].forEach(function(f) {
                                        var b = document.createElement('button');
                                        b.type = 'button';
                                        b.className = 'ft-ext-pill' + (activeFolder === f.id ? ' ft-active' : '');
                                        b.textContent = f.lbl;
                                        b.setAttribute('data-ft-folder', f.id);
                                        b.addEventListener('click', function() {
                                            window.__ftChatFolder = f.id;
                                            tb.querySelectorAll('[data-ft-folder]').forEach(function(x) {
                                                x.classList.toggle('ft-active', x.getAttribute('data-ft-folder') === f.id);
                                            });
                                            runExtras();
                                        });
                                        tb.appendChild(b);
                                    });
                                }
                                if (ex.markAllReadButton) {
                                    var mr = document.createElement('button');
                                    mr.type = 'button';
                                    mr.className = 'ft-ext-pill';
                                    mr.textContent = '✓ Прочитать все';
                                    mr.addEventListener('click', function() {
                                        document.querySelectorAll('.contact-item.unread').forEach(function(el) {
                                            el.classList.remove('unread');
                                        });
                                        document.querySelectorAll('a[href*="/chat"] .badge, .badge-chat').forEach(function(b) {
                                            b.textContent = '';
                                        });
                                        if (window.FunTopBridge && window.FunTopBridge.toast) {
                                            window.FunTopBridge.toast('Чаты отмечены прочитанными');
                                        }
                                    });
                                    tb.appendChild(mr);
                                }
                                contactList.parentNode.insertBefore(tb, contactList);
                            }

                            if (contactList && chatItems.length > 0) {
                                var pinnedNodes = [];
                                chatItems.forEach(function(item) {
                                    var cid = item.getAttribute('data-id') || item.getAttribute('href') || '';
                                    var txt = (item.textContent || '').toLowerCase();
                                    var isOrder = txt.indexOf('оплатил заказ') !== -1 || txt.indexOf('новый заказ') !== -1;
                                    var isArb = txt.indexOf('арбитраж') !== -1 || txt.indexOf('спор') !== -1 || txt.indexOf('поддержк') !== -1;
                                    var isPin = !!pins[cid];
                                    if (isPin) pinnedNodes.push(item);

                                    var show = true;
                                    if (activeFolder === 'order') show = isOrder;
                                    else if (activeFolder === 'arb') show = isArb;
                                    else if (activeFolder === 'pin') show = isPin;
                                    item.style.display = show ? '' : 'none';

                                    // Draft preview in list
                                    if (ex.chatDraftsEnabled && drafts[cid]) {
                                        var preview = item.querySelector('.contact-item-message');
                                        if (preview && preview.getAttribute('data-ft-draft-shown') !== drafts[cid]) {
                                            preview.setAttribute('data-ft-draft-shown', drafts[cid]);
                                            preview.innerHTML = '<span class="ft-draft-preview">Черновик: ' + String(drafts[cid]).slice(0, 32) + '</span>';
                                        }
                                    }

                                    // Pin & Tag controls
                                    var nameEl = item.querySelector('.media-user-name');
                                    if (nameEl && (ex.chatPinsEnabled || ex.chatTagsEnabled) && item.getAttribute('data-ft-ctls') !== '1') {
                                        item.setAttribute('data-ft-ctls', '1');
                                        if (ex.chatTagsEnabled && tags[cid]) {
                                            var tObj = tagPalette.find(function(x) { return x.name === tags[cid]; });
                                            if (tObj && tObj.color) {
                                                var tbSpan = document.createElement('span');
                                                tbSpan.className = 'ft-tag-dot';
                                                tbSpan.style.background = tObj.color;
                                                tbSpan.textContent = tObj.name;
                                                nameEl.appendChild(tbSpan);
                                            }
                                        }
                                        if (ex.chatPinsEnabled) {
                                            var pBtn = document.createElement('button');
                                            pBtn.type = 'button';
                                            pBtn.className = 'ft-chat-action';
                                            pBtn.textContent = isPin ? '📌' : '📍';
                                            pBtn.addEventListener('click', function(e) {
                                                e.preventDefault();
                                                e.stopPropagation();
                                                var cur = lsGet('ft_chat_pins', {});
                                                if (cur[cid]) delete cur[cid]; else cur[cid] = true;
                                                lsSet('ft_chat_pins', cur);
                                                pBtn.textContent = cur[cid] ? '📌' : '📍';
                                                runExtras();
                                            });
                                            nameEl.appendChild(pBtn);
                                        }
                                        if (ex.chatTagsEnabled) {
                                            var tagBtn = document.createElement('button');
                                            tagBtn.type = 'button';
                                            tagBtn.className = 'ft-chat-action';
                                            tagBtn.textContent = '🏷';
                                            tagBtn.addEventListener('click', function(e) {
                                                e.preventDefault();
                                                e.stopPropagation();
                                                var curT = lsGet('ft_chat_tags', {});
                                                var curIdx = tagPalette.findIndex(function(x) { return x.name === (curT[cid] || ''); });
                                                var nextT = tagPalette[(curIdx + 1) % tagPalette.length];
                                                if (nextT.name) curT[cid] = nextT.name; else delete curT[cid];
                                                lsSet('ft_chat_tags', curT);
                                                item.removeAttribute('data-ft-ctls');
                                                var oldDot = nameEl.querySelector('.ft-tag-dot');
                                                if (oldDot) oldDot.remove();
                                                runExtras();
                                            });
                                            nameEl.appendChild(tagBtn);
                                        }
                                    }
                                });
                                if (ex.chatPinsEnabled && pinnedNodes.length > 0) {
                                    pinnedNodes.reverse().forEach(function(pn) {
                                        if (pn.parentNode === contactList && contactList.firstChild !== pn) {
                                            contactList.insertBefore(pn, contactList.firstChild);
                                        }
                                    });
                                }
                            }

                            // Active Chat Composer Drafts + Slash Quick Replies
                            var chatBox = document.querySelector('.chat-form textarea, textarea[name="content"]');
                            var currentChatId = (new URLSearchParams(window.location.search)).get('node') || window.location.pathname;
                            if (chatBox && ex.chatDraftsEnabled && chatBox.getAttribute('data-ft-draft-bound') !== currentChatId) {
                                chatBox.setAttribute('data-ft-draft-bound', currentChatId);
                                var savedDraft = lsGet('ft_chat_drafts', {})[currentChatId];
                                if (savedDraft && !chatBox.value) {
                                    setTextareaVal(chatBox, savedDraft);
                                }
                                chatBox.addEventListener('input', function() {
                                    var d = lsGet('ft_chat_drafts', {});
                                    if ((chatBox.value || '').trim()) d[currentChatId] = chatBox.value;
                                    else delete d[currentChatId];
                                    lsSet('ft_chat_drafts', d);
                                });
                                var cForm = chatBox.closest('form');
                                if (cForm) {
                                    cForm.addEventListener('submit', function() {
                                        var d2 = lsGet('ft_chat_drafts', {});
                                        delete d2[currentChatId];
                                        lsSet('ft_chat_drafts', d2);
                                    });
                                }
                            }

                            if (chatBox && ex.slashQuickReplies && chatBox.getAttribute('data-ft-slash-bound') !== '1') {
                                chatBox.setAttribute('data-ft-slash-bound', '1');
                                chatBox.addEventListener('input', function() {
                                    var val = chatBox.value || '';
                                    var oldPop = document.getElementById('ft-slash-popup');
                                    if (val.indexOf('/') === 0 && val.length <= 20) {
                                        var macros = (window.__funTopCardinalConfig && window.__funTopCardinalConfig.chatMacros) || [
                                            { label: 'Выдано', message: 'Товар выдан! Пожалуйста, подтвердите заказ.' },
                                            { label: 'Секунду', message: 'Здравствуйте! Минутку, проверяю ваш заказ.' },
                                            { label: 'Отзыв', message: 'Спасибо за покупку! Буду рад отзыву.' }
                                        ];
                                        if (!oldPop) {
                                            oldPop = document.createElement('div');
                                            oldPop.id = 'ft-slash-popup';
                                            var cf = chatBox.closest('.chat-form') || chatBox.parentNode;
                                            cf.parentNode.insertBefore(oldPop, cf);
                                        }
                                        oldPop.innerHTML = '';
                                        macros.forEach(function(mc) {
                                            var btn = document.createElement('button');
                                            btn.type = 'button';
                                            btn.className = 'ft-slash-item';
                                            btn.textContent = '/' + mc.label + ' — ' + String(mc.message).slice(0, 48);
                                            btn.addEventListener('click', function() {
                                                setTextareaVal(chatBox, mc.message);
                                                oldPop.remove();
                                            });
                                            oldPop.appendChild(btn);
                                        });
                                    } else if (oldPop) {
                                        oldPop.remove();
                                    }
                                });
                            }

                            // Buyer Stats Badge in Chat Header
                            if (ex.buyerStatsInChat) {
                                var chatHead = document.querySelector('.chat-header, .chat-head');
                                if (chatHead && !document.getElementById('ft-buyer-stats-badge')) {
                                    var paidCount = 0;
                                    document.querySelectorAll('.chat-msg-text').forEach(function(t) {
                                        var low = (t.textContent || '').toLowerCase();
                                        if (low.indexOf('оплатил заказ') !== -1 || low.indexOf('paid for order') !== -1) paidCount++;
                                    });
                                    if (paidCount > 0) {
                                        var bs = document.createElement('span');
                                        bs.id = 'ft-buyer-stats-badge';
                                        bs.className = 'ft-ext-pill';
                                        bs.style.marginLeft = '8px';
                                        bs.textContent = '🛒 Заказов в чате: ' + paidCount;
                                        chatHead.appendChild(bs);
                                    }
                                }
                            }

                            // Reply Quote button on each message
                            if (ex.messageReplyQuotes && chatBox) {
                                document.querySelectorAll('.chat-msg-item:not([data-ft-reply-btn="1"])').forEach(function(m) {
                                    m.setAttribute('data-ft-reply-btn', '1');
                                    var head = m.querySelector('.chat-msg-author-link, .media-heading') || m;
                                    var txtEl = m.querySelector('.chat-msg-text');
                                    if (!txtEl) return;
                                    var rb = document.createElement('button');
                                    rb.type = 'button';
                                    rb.className = 'ft-chat-action';
                                    rb.textContent = '↩';
                                    rb.addEventListener('click', function() {
                                        var author = (head.textContent || '').trim();
                                        var quote = (txtEl.textContent || '').trim().slice(0, 120);
                                        setTextareaVal(chatBox, '> ' + author + ': ' + quote + '\n\n');
                                    });
                                    if (head.parentNode) head.parentNode.appendChild(rb);
                                });
                            }

                            // AFK Mode & Review Chat Auto-Reply
                            var allMsgs = document.querySelectorAll('.chat-msg-item, .chat-message');
                            if (allMsgs.length > 0 && window.Cardinal && window.Cardinal.sendMessage) {
                                var last = allMsgs[allMsgs.length - 1];
                                var lastLow = (last.textContent || '').toLowerCase();
                                if (ex.afkModeEnabled && ex.afkModeText && !last.classList.contains('own')) {
                                    var afkKey = 'ft_afk_sent_' + currentChatId;
                                    if (!sessionStorage.getItem(afkKey)) {
                                        sessionStorage.setItem(afkKey, '1');
                                        window.Cardinal.sendMessage(ex.afkModeText);
                                    }
                                }
                                if (ex.reviewChatAutoReplyEnabled && ex.reviewChatAutoReplyText &&
                                    (lastLow.indexOf('написал отзыв') !== -1 || lastLow.indexOf('left a review') !== -1)) {
                                    var revKey = 'ft_revchat_sent_' + currentChatId + '_' + allMsgs.length;
                                    if (!sessionStorage.getItem(revKey)) {
                                        sessionStorage.setItem(revKey, '1');
                                        window.Cardinal.sendMessage(ex.reviewChatAutoReplyText);
                                    }
                                }
                            }
                        }

                        // F. Sales & Purchases: Copy Unconfirmed IDs + Summary Banner
                        if (path.indexOf('/orders') === 0) {
                            var orderRows = document.querySelectorAll('.tc-item');
                            var tableTop = document.querySelector('.tc-table, .orders-table');
                            if (tableTop && orderRows.length > 0 && (ex.copyUnconfirmedIds || ex.ordersSummaryBanner) && !document.getElementById('ft-orders-panel')) {
                                var unconfirmed = [];
                                var totalSum = 0;
                                var curSym = '₽';
                                orderRows.forEach(function(r) {
                                    var priceEl = r.querySelector('.tc-price');
                                    var pt = priceEl ? (priceEl.textContent || '').trim() : '';
                                    var cm = pt.match(/[₽$€₴]/);
                                    if (cm) curSym = cm[0];
                                    var nm = pt.replace(/\s+/g, '').replace(',', '.').match(/(\d+(?:\.\d+)?)/);
                                    if (nm) totalSum += parseFloat(nm[1]) || 0;
                                    var st = (r.querySelector('.tc-status') ? r.querySelector('.tc-status').textContent : '').toLowerCase();
                                    if (r.classList.contains('info') || st.indexOf('оплачен') !== -1) {
                                        var oidEl = r.querySelector('.tc-order');
                                        var clean = oidEl ? (oidEl.textContent || '').match(/#?[A-Z0-9]{6,12}/i) : null;
                                        if (clean) unconfirmed.push(clean[0]);
                                    }
                                });
                                var op = document.createElement('div');
                                op.id = 'ft-orders-panel';
                                op.className = 'ft-ext-card';
                                var rowHtml = '<div class="ft-ext-row">';
                                if (ex.ordersSummaryBanner) {
                                    rowHtml += '<span style="font-size:12px;font-weight:700;color:#34D399;">Всего на странице: ' + orderRows.length + ' • ~' + totalSum.toFixed(2) + ' ' + curSym + '</span>';
                                }
                                if (ex.copyUnconfirmedIds && unconfirmed.length > 0) {
                                    rowHtml += '<button type="button" id="ft-copy-unconf" class="ft-ext-pill ft-active">Копировать неподтвержд. (' + unconfirmed.length + ')</button>';
                                }
                                rowHtml += '</div>';
                                op.innerHTML = rowHtml;
                                var btnUn = op.querySelector('#ft-copy-unconf');
                                if (btnUn) {
                                    btnUn.addEventListener('click', function() {
                                        copyText(unconfirmed.join(', '), 'Скопировано ID: ' + unconfirmed.length);
                                    });
                                }
                                tableTop.parentNode.insertBefore(op, tableTop);
                            }

                            // Order detail page: Confirm Reminder button
                            if (ex.confirmReminderButton && /\/orders\/[A-Z0-9]{6,12}/i.test(path)) {
                                var chatFormOrd = document.querySelector('.chat-form');
                                if (chatFormOrd && !document.getElementById('ft-confirm-reminder-btn')) {
                                    var remBtn = document.createElement('button');
                                    remBtn.id = 'ft-confirm-reminder-btn';
                                    remBtn.type = 'button';
                                    remBtn.className = 'ft-ext-pill ft-active';
                                    remBtn.style.margin = '6px 10px';
                                    remBtn.textContent = '⭐ Напомнить подтвердить заказ';
                                    remBtn.addEventListener('click', function() {
                                        var txt = 'Здравствуйте! Если вы уже проверили заказ и всё хорошо, пожалуйста, подтвердите его выполнение и оставьте отзыв ⭐';
                                        if (window.Cardinal && window.Cardinal.insertMessage) {
                                            window.Cardinal.insertMessage(txt);
                                        }
                                    });
                                    chatFormOrd.parentNode.insertBefore(remBtn, chatFormOrd);
                                }
                            }
                        }

                        // G. Finance Balance Stats & CSV Export on /account/balance
                        if (ex.balanceStatsEnabled && path.indexOf('/account/balance') === 0) {
                            var balTable = document.querySelector('.tc-table, .table');
                            if (balTable && !document.getElementById('ft-balance-stats')) {
                                var incoming = 0, outgoing = 0;
                                var rows = balTable.querySelectorAll('tbody tr, .tc-item');
                                rows.forEach(function(tr) {
                                    var cells = tr.querySelectorAll('td, .tc-price');
                                    for (var i = 0; i < cells.length; i++) {
                                        var s = (cells[i].textContent || '').replace(/\s+/g, '').replace(',', '.');
                                        var m = s.match(/([+-]?\d+(?:\.\d+)?)[₽$€₴]/);
                                        if (m) {
                                            var v = parseFloat(m[1]);
                                            if (v > 0) incoming += v;
                                            else if (v < 0) outgoing += Math.abs(v);
                                            break;
                                        }
                                    }
                                });
                                var net = incoming - outgoing;
                                var bsCard = document.createElement('div');
                                bsCard.id = 'ft-balance-stats';
                                bsCard.className = 'ft-ext-card';
                                bsCard.innerHTML = '<div style="font-size:12px;font-weight:700;margin-bottom:6px;color:' + ex.linkHex + ';">Статистика баланса (Lite Bot)</div>' +
                                    '<div class="ft-ext-row">' +
                                    '<span class="ft-ext-pill" style="color:#34D399;">+' + incoming.toFixed(2) + '</span>' +
                                    '<span class="ft-ext-pill" style="color:#F87171;">-' + outgoing.toFixed(2) + '</span>' +
                                    '<span class="ft-ext-pill">Чистый: ' + net.toFixed(2) + '</span>' +
                                    '<span class="ft-ext-pill">Комиссия вывода: ' + (ex.withdrawFeePercent || 6) + '%</span>' +
                                    '</div>';
                                balTable.parentNode.insertBefore(bsCard, balTable);
                            }
                        }
                    }

                    runExtras();
                    if (!window.__funTopExtrasObs && document.documentElement) {
                        var t = null;
                        window.__funTopExtrasObs = new MutationObserver(function() {
                            if (t) return;
                            t = setTimeout(function() { t = null; runExtras(); }, 500);
                        });
                        window.__funTopExtrasObs.observe(document.documentElement, { childList: true, subtree: true });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }
}
