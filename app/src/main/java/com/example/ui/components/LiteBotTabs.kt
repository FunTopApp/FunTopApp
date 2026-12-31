package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LiteBotConfigState
import com.example.data.LiteBotRepository
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.PineEmerald
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiteBotLotsTab(
    config: LiteBotConfigState,
    onSetShowRealPrices: (Boolean) -> Unit,
    onSetCommissionPercent: (Double) -> Unit,
    onSetUseWillPay: (Boolean) -> Unit,
    onSetHighlightOwnLots: (Boolean) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Цены и расчёты",
            subtitle = "Показывает реальную выплату и помогает точно выставлять стоимость лотов."
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = config.selectedTheme.composeSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Реальные цены без комиссии",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Показывает чистую выплату под ценой каждого лота",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = config.showRealPrices,
                        onCheckedChange = onSetShowRealPrices
                    )
                }
                AnimatedVisibility(visible = config.showRealPrices) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Комиссия категории:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5.0, 9.0, 12.0, 15.0).forEach { pct ->
                                FilterChip(
                                    selected = config.commissionPercent == pct,
                                    onClick = { onSetCommissionPercent(pct) },
                                    label = { Text("${pct.toInt()}%") }
                                )
                            }
                        }
                    }
                }
            }
        }

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.PriceChange,
            title = "Точная цена в редакторе лота",
            subtitle = "Поля «Цена для покупателя ↔ Чистая выплата» и расчёт прибыли",
            checked = config.exactPriceHelper,
            onCheckedChange = { onSetFeatureToggle("exactPriceHelper", it) },
            switchTestTag = "litebot_exact_price_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.SwapHoriz,
            title = "Использование функции «Заплачу»",
            subtitle = "Вводите сумму оплаты — нужное количество подставится автоматически",
            checked = config.useWillPayEnabled,
            onCheckedChange = onSetUseWillPay,
            switchTestTag = "litebot_will_pay_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Percent,
            title = "Комиссия категории",
            subtitle = "Отображает плашку комиссии выбранной категории над списком лотов",
            checked = config.showCategoryCommission,
            onCheckedChange = { onSetFeatureToggle("showCategoryCommission", it) }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        LiteBotSectionHeader(
            title = "Отображение и ссылки",
            subtitle = "Выделение ваших предложений и быстрые ссылки на витрину."
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Link,
            title = "Ссылка на лот для покупателя",
            subtitle = "Показывает прямую ссылку и кнопку копирования при редактировании лота",
            checked = config.buyerLotLink,
            onCheckedChange = { onSetFeatureToggle("buyerLotLink", it) },
            switchTestTag = "litebot_buyer_lot_link_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Highlight,
            title = "Подсветка своих лотов",
            subtitle = "Выделяет ваши предложения рамкой и меткой «Ваш лот»",
            checked = config.highlightOwnLots,
            onCheckedChange = onSetHighlightOwnLots
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Sell,
            title = "Отображать значки промо-лотов",
            subtitle = "Показывает значки промо-предложений в таблице, даже если они скрыты",
            checked = config.showPromoBadges,
            onCheckedChange = { onSetFeatureToggle("showPromoBadges", it) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiteBotFinanceTab(
    config: LiteBotConfigState,
    onSetHideBalance: (Boolean) -> Unit,
    onSetWithdrawFeePercent: (Double) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Финансы и баланс",
            subtitle = "Приватность баланса, статистика операций и учёт комиссии вывода."
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.VisibilityOff,
            title = "Скрытие баланса (Стример)",
            subtitle = "Размывает баланс на сайте (нажатие временно открывает)",
            checked = config.hideBalance,
            onCheckedChange = onSetHideBalance,
            switchTestTag = "litebot_hide_balance_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.AccountBalanceWallet,
            title = "Статистика баланса",
            subtitle = "Карточка поступлений, списаний и чистого потока на странице финансов",
            checked = config.balanceStatsEnabled,
            onCheckedChange = { onSetFeatureToggle("balanceStatsEnabled", it) },
            switchTestTag = "litebot_balance_stats_switch"
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Percent,
                        contentDescription = null,
                        tint = config.selectedTheme.composeSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Комиссия вывода",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Учитывается при расчёте чистой суммы на руки",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.0, 3.0, 6.0, 9.0).forEach { pct ->
                        FilterChip(
                            selected = config.withdrawFeePercent == pct,
                            onClick = { onSetWithdrawFeePercent(pct) },
                            label = { Text("${pct.toInt()}%") },
                            modifier = Modifier.testTag("litebot_withdraw_fee_${pct.toInt()}")
                        )
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Быстрые переходы",
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/account/balance") },
                label = { Text("Баланс FunPay") },
                leadingIcon = {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("litebot_finance_open_balance")
            )
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/orders/trade") },
                label = { Text("Продажи") },
                leadingIcon = {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/orders/") },
                label = { Text("Покупки") },
                leadingIcon = {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
        }
    }
}

@Composable
internal fun LiteBotProfileTab(
    config: LiteBotConfigState,
    onSetCopyOrderId: (Boolean) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Профиль и удобство",
            subtitle = "Избранные разделы, управление своими лотами и быстрые действия."
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Star,
            title = "Избранные игры",
            subtitle = "Панель быстрого перехода к нужным разделам и кнопка ⭐ на страницах игр",
            checked = config.favoriteGamesEnabled,
            onCheckedChange = { onSetFeatureToggle("favoriteGamesEnabled", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Storefront,
            title = "Панель лотов в профиле",
            subtitle = "Поиск по вашим предложениям и быстрая кнопка поднятия всех разделов",
            checked = config.profileLotsPanel,
            onCheckedChange = { onSetFeatureToggle("profileLotsPanel", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.ContentCopy,
            title = "Копировать #ID заказа в 1 клик",
            subtitle = "Удобная кнопка копирования номера заказа в продажах и покупках",
            checked = config.copyOrderIdButton,
            onCheckedChange = onSetCopyOrderId
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Быстрые переходы",
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/account/settings") },
                label = { Text("Настройки") },
                leadingIcon = {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/chat/") },
                label = { Text("Чаты") },
                leadingIcon = {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
        }
    }
}

@Composable
internal fun LiteBotChatTab(
    config: LiteBotConfigState,
    onSetEmojiBar: (Boolean) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Рабочее пространство чата",
            subtitle = "Папки, закрепы, цветные теги, черновики и быстрые инструменты переписки."
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.FolderCopy,
            title = "Папки диалогов",
            subtitle = "Фильтры: Все, Заказ, Арбитраж и Закреплённые",
            checked = config.chatFoldersEnabled,
            onCheckedChange = { onSetFeatureToggle("chatFoldersEnabled", it) },
            switchTestTag = "litebot_chat_folders_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.PushPin,
            title = "Закрепление чатов",
            subtitle = "Локально закрепляет важные диалоги вверху списка",
            checked = config.chatPinsEnabled,
            onCheckedChange = { onSetFeatureToggle("chatPinsEnabled", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Label,
            title = "Цветные теги диалогов",
            subtitle = "Метки VIP, Ждёт, Готово и Спор прямо в списке чатов",
            checked = config.chatTagsEnabled,
            onCheckedChange = { onSetFeatureToggle("chatTagsEnabled", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Drafts,
            title = "Черновики сообщений",
            subtitle = "Автоматически сохраняет недописанный текст по каждому диалогу",
            checked = config.chatDraftsEnabled,
            onCheckedChange = { onSetFeatureToggle("chatDraftsEnabled", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.FormatQuote,
            title = "Цитирование сообщений",
            subtitle = "Кнопка «↩» рядом с каждым сообщением для быстрого ответа с цитатой",
            checked = config.messageReplyQuotes,
            onCheckedChange = { onSetFeatureToggle("messageReplyQuotes", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Terminal,
            title = "Быстрые фразы по /",
            subtitle = "Введите «/» в чате, чтобы выбрать готовый шаблон ответа",
            checked = config.slashQuickReplies,
            onCheckedChange = { onSetFeatureToggle("slashQuickReplies", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.AutoAwesome,
            title = "Панель эмодзи в чате",
            subtitle = "Добавляет быстрые смайлы над строкой ввода сообщения",
            checked = config.emojiBarEnabled,
            onCheckedChange = onSetEmojiBar
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.DoneAll,
            title = "Кнопка «Прочитать всё»",
            subtitle = "Отмечает все непрочитанные диалоги просмотренными в один клик",
            checked = config.markAllReadButton,
            onCheckedChange = { onSetFeatureToggle("markAllReadButton", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.PersonSearch,
            title = "Счётчик заказов покупателя",
            subtitle = "Показывает количество сделок с собеседником в шапке чата",
            checked = config.buyerStatsInChat,
            onCheckedChange = { onSetFeatureToggle("buyerStatsInChat", it) }
        )
    }
}

@Composable
internal fun LiteBotRepliesTab(
    config: LiteBotConfigState,
    onSetWelcomeMessage: (Boolean, String?) -> Unit,
    onSetAfterConfirmReply: (Boolean, String?) -> Unit,
    onSetReviewAutoReply: (Boolean, String?) -> Unit,
    onSetAfkMode: (Boolean, String?) -> Unit,
    onSetReviewChatAutoReply: (Boolean, String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Автоответы и шаблоны",
            subtitle = "Настройте тексты приветствий, режима AFK и благодарностей за заказы и отзывы."
        )

        ExpandableChatTemplateCard(
            title = "Режим «Я не на месте» (AFK)",
            subtitle = "Отвечает клиентам, когда вы временно отошли",
            enabled = config.afkModeEnabled,
            initialText = config.afkModeText,
            label = "Текст AFK-ответа",
            icon = Icons.Rounded.Schedule,
            onToggle = { onSetAfkMode(it, null) },
            onSaveText = { newText ->
                onSetAfkMode(config.afkModeEnabled, newText)
                onShowMessage("Текст AFK сохранён")
            }
        )

        ExpandableChatTemplateCard(
            title = "Приветствие новым покупателям",
            subtitle = "Отправляется автоматически в новом диалоге",
            enabled = config.welcomeMessageEnabled,
            initialText = config.welcomeMessageText,
            label = "Текст приветствия",
            icon = Icons.Rounded.WavingHand,
            onToggle = { onSetWelcomeMessage(it, null) },
            onSaveText = { newText ->
                onSetWelcomeMessage(config.welcomeMessageEnabled, newText)
                onShowMessage("Приветствие сохранено")
            }
        )

        ExpandableChatTemplateCard(
            title = "Ответ после подтверждения заказа",
            subtitle = "Благодарит покупателя сразу после закрытия сделки",
            enabled = config.afterConfirmReplyEnabled,
            initialText = config.afterConfirmReplyText,
            label = "Сообщение после подтверждения",
            icon = Icons.Rounded.ReceiptLong,
            onToggle = { onSetAfterConfirmReply(it, null) },
            onSaveText = { newText ->
                onSetAfterConfirmReply(config.afterConfirmReplyEnabled, newText)
                onShowMessage("Текст автоответа сохранён")
            }
        )

        ExpandableChatTemplateCard(
            title = "Автоответ на отзыв в чате",
            subtitle = "Отправляет благодарность прямо в переписку после нового отзыва",
            enabled = config.reviewChatAutoReplyEnabled,
            initialText = config.reviewChatAutoReplyText,
            label = "Ответ в чате на отзыв",
            icon = Icons.Rounded.RateReview,
            onToggle = { onSetReviewChatAutoReply(it, null) },
            onSaveText = { newText ->
                onSetReviewChatAutoReply(config.reviewChatAutoReplyEnabled, newText)
                onShowMessage("Ответ на отзыв в чате сохранён")
            }
        )

        ExpandableChatTemplateCard(
            title = "Шаблон ответа на отзыв",
            subtitle = "Автоматически подставляется в поле ответа на отзыв",
            enabled = config.reviewAutoReplyEnabled,
            initialText = config.reviewAutoReplyText,
            label = "Ответ на отзыв",
            icon = Icons.Rounded.Star,
            onToggle = { onSetReviewAutoReply(it, null) },
            onSaveText = { newText ->
                onSetReviewAutoReply(config.reviewAutoReplyEnabled, newText)
                onShowMessage("Шаблон отзыва сохранён")
            }
        )
    }
}

@Composable
internal fun LiteBotOrdersTab(
    config: LiteBotConfigState,
    onOpenUrl: (String) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotSectionHeader(
            title = "Заказы и продажи",
            subtitle = "Помощники для контроля продаж и неподтверждённых сделок."
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Summarize,
            title = "Сводка оборота в заказах",
            subtitle = "Показывает общее число и сумму продаж над таблицей заказов",
            checked = config.ordersSummaryBanner,
            onCheckedChange = { onSetFeatureToggle("ordersSummaryBanner", it) },
            switchTestTag = "litebot_orders_summary_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.ContentCopy,
            title = "Копировать ID неподтверждённых",
            subtitle = "Кнопка для сбора всех номеров оплаченных, но ещё открытых заказов",
            checked = config.copyUnconfirmedIds,
            onCheckedChange = { onSetFeatureToggle("copyUnconfirmedIds", it) }
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.NotificationsActive,
            title = "Напоминание о подтверждении",
            subtitle = "Добавляет кнопку быстрой вежливой просьбы подтвердить заказ",
            checked = config.confirmReminderButton,
            onCheckedChange = { onSetFeatureToggle("confirmReminderButton", it) }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Открыть разделы FunPay",
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/orders/trade") },
                label = { Text("Продажи") },
                leadingIcon = {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/orders/") },
                label = { Text("Покупки") },
                leadingIcon = {
                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
            FilterChip(
                selected = false,
                onClick = { onOpenUrl("https://funpay.com/account/balance") },
                label = { Text("Финансы") },
                leadingIcon = {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.testTag("litebot_quick_balance")
            )
        }
    }
}

@Composable
internal fun LiteBotReportsTab(
    config: LiteBotConfigState,
    onScanSales: () -> Unit,
    onScanPurchases: () -> Unit,
    onClearScannedOrders: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val salesCount = config.scannedOrders.count { it.isSale }
    val purchasesCount = config.scannedOrders.count { !it.isSale }
    val totalTurnover = (config.totalSalesSum + config.totalPurchasesSum).coerceAtLeast(1.0)
    val salesRatio = (config.totalSalesSum / totalTurnover).toFloat().coerceIn(0f, 1f)

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val csv = LiteBotRepository.buildOrdersCsv(config.scannedOrders)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("Не удалось открыть файл")
            onShowMessage("Таблица экспортирована (${config.scannedOrders.size} записей)")
        }.onFailure { err ->
            onShowMessage("Ошибка экспорта: ${err.localizedMessage ?: "ошибка записи"}")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Продажи ($salesCount)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "%.2f ₽", config.totalSalesSum),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PineEmerald
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Покупки ($purchasesCount)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "%.2f ₽", config.totalPurchasesSum),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = FrostCyan
                        )
                    }
                }
            }
        }

        if (config.scannedOrders.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FrostCyan.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(salesRatio)
                            .background(PineEmerald)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onScanSales,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Собрать продажи")
                }
                OutlinedButton(
                    onClick = onScanPurchases,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Собрать покупки")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (config.scannedOrders.isEmpty()) {
                            onShowMessage("Сначала откройте Продажи или Покупки для сбора данных")
                        } else {
                            exportCsvLauncher.launch("funpay_orders_litebot.csv")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Экспорт в Excel (.csv)")
                }
                if (config.scannedOrders.isNotEmpty()) {
                    IconButton(onClick = onClearScannedOrders) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Очистить")
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Собранные заказы (${config.scannedOrders.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (config.scannedOrders.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Нажмите «Собрать продажи» или откройте заказы — Lite Bot автоматически построит статистику и подготовит отчёт для Excel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(config.scannedOrders, key = { "${it.isSale}_${it.orderId}" }) { order ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${order.orderId} • ${if (order.isSale) "Продажа" else "Покупка"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (order.isSale) PineEmerald else FrostCyan
                            )
                            Text(
                                text = order.title.ifBlank { "Заказ FunPay" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${order.counterparty} • ${order.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = order.amountText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = FestiveGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiteBotInfoTab(
    config: LiteBotConfigState
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = config.selectedTheme.composePrimary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, config.selectedTheme.composeSecondary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NewReleases,
                        contentDescription = null,
                        tint = config.selectedTheme.composeSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "FunTop v1.2 • Крупное обновление",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Активных модулей Lite Bot: ${config.activeFeaturesCount} • Тема: ${config.selectedTheme.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LiteBotChangelogCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "Настоящий встроенный Cardinal (Python 3.11)",
            accent = FestiveGold,
            bullets = listOf(
                "Полноценное выполнение оригинальных .py и .zip плагинов прямо на телефоне",
                "Совместимые FunPayAPI, Cardinal, Utils и tg_bot.CBT",
                "Фоновая служба, управление Telegram-ботом и модулем автовыдачи"
            )
        )

        LiteBotChangelogCard(
            icon = Icons.Rounded.FolderCopy,
            title = "FunPay Lite Bot разделён на 9 разделов",
            accent = FrostCyan,
            bullets = listOf(
                "Темы, Лоты, Финансы, Профиль, Чат, Ответы, Заказы, Отчёты и Инфо",
                "Отдельная вкладка «Финансы» со скрытием баланса, статистикой и комиссией вывода"
            )
        )

        LiteBotChangelogCard(
            icon = Icons.Rounded.PriceChange,
            title = "Лоты, профиль и заказы",
            accent = PineEmerald,
            bullets = listOf(
                "Точная цена (покупатель ↔ выплата), расчёт прибыли и ссылка для покупателя",
                "Комиссия категории и вывода, избранные игры, поиск и поднятие лотов в профиле",
                "Сводка оборота, копирование ID неподтверждённых заказов, напоминание о подтверждении и статистика баланса"
            )
        )

        LiteBotChangelogCard(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = "Расширенный чат и автоответы",
            accent = config.selectedTheme.composeSecondary,
            bullets = listOf(
                "Папки диалогов, закрепы, цветные теги и автосохранение черновиков",
                "Цитирование сообщений (↩), быстрые фразы по /, «Прочитать всё» и счётчик заказов покупателя",
                "Режим «Я не на месте» (AFK) и автоответ на отзыв прямо в чате"
            )
        )

        LiteBotChangelogCard(
            icon = Icons.Rounded.Analytics,
            title = "Интерфейс и исправления",
            accent = MaterialTheme.colorScheme.primary,
            bullets = listOf(
                "Обновлённое окно чатов, поиска и Discord-стиль мини-браузер",
                "Тёмная тема страницы лутереи, фиксы текстур и подсветки подкатегорий/чисел",
                "Версия приложения в системе обновлена до 1.2"
            )
        )
    }
}

@Composable
private fun LiteBotSectionHeader(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LiteBotChangelogCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    bullets: List<String>
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            bullets.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
