package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.liteBotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "funpay_lite_bot_store"
)

class LiteBotRepository(private val context: Context) {

    private val wallpaperFile: File
        get() = File(context.filesDir, "litebot_custom_wallpaper.jpg")

    private object Keys {
        val SELECTED_THEME = stringPreferencesKey("lite_selected_theme")
        val SNOWFALL_ENABLED = booleanPreferencesKey("lite_snowfall_enabled")
        val HIDE_BALANCE = booleanPreferencesKey("lite_hide_balance")
        val HIGHLIGHT_OWN_LOTS = booleanPreferencesKey("lite_highlight_own_lots")
        val SHOW_REAL_PRICES = booleanPreferencesKey("lite_show_real_prices")
        val COPY_ORDER_ID = booleanPreferencesKey("lite_copy_order_id")
        val EMOJI_BAR = booleanPreferencesKey("lite_emoji_bar")
        val WELCOME_ENABLED = booleanPreferencesKey("lite_welcome_enabled")
        val WELCOME_TEXT = stringPreferencesKey("lite_welcome_text")
        val AFTER_CONFIRM_ENABLED = booleanPreferencesKey("lite_after_confirm_enabled")
        val AFTER_CONFIRM_TEXT = stringPreferencesKey("lite_after_confirm_text")
        val REVIEW_REPLY_ENABLED = booleanPreferencesKey("lite_review_reply_enabled")
        val REVIEW_REPLY_TEXT = stringPreferencesKey("lite_review_reply_text")
        val COMMISSION_PERCENT = doublePreferencesKey("lite_commission_percent")
        val NICKNAME_EFFECT = stringPreferencesKey("lite_nickname_effect")
        val CUSTOM_BG_REVISION = intPreferencesKey("lite_custom_bg_revision")
        val BG_DIM_PERCENT = intPreferencesKey("lite_bg_dim_percent")
        val USE_WILL_PAY = booleanPreferencesKey("lite_use_will_pay")
        val SCANNED_ORDERS_JSON = stringPreferencesKey("lite_scanned_orders_json")
        val SHOW_PROMO_BADGES = booleanPreferencesKey("lite_show_promo_badges")
        val EXACT_PRICE_HELPER = booleanPreferencesKey("lite_exact_price_helper")
        val BUYER_LOT_LINK = booleanPreferencesKey("lite_buyer_lot_link")
        val FAVORITE_GAMES = booleanPreferencesKey("lite_favorite_games")
        val PROFILE_LOTS_PANEL = booleanPreferencesKey("lite_profile_lots_panel")
        val SHOW_CATEGORY_COMMISSION = booleanPreferencesKey("lite_show_category_commission")
        val WITHDRAW_FEE_PERCENT = doublePreferencesKey("lite_withdraw_fee_percent")
        val MESSAGE_REPLY_QUOTES = booleanPreferencesKey("lite_message_reply_quotes")
        val CHAT_TAGS = booleanPreferencesKey("lite_chat_tags")
        val CHAT_PINS = booleanPreferencesKey("lite_chat_pins")
        val MARK_ALL_READ = booleanPreferencesKey("lite_mark_all_read")
        val CHAT_DRAFTS = booleanPreferencesKey("lite_chat_drafts")
        val SLASH_QUICK_REPLIES = booleanPreferencesKey("lite_slash_quick_replies")
        val CHAT_FOLDERS = booleanPreferencesKey("lite_chat_folders")
        val BUYER_STATS_IN_CHAT = booleanPreferencesKey("lite_buyer_stats_in_chat")
        val AFK_MODE_ENABLED = booleanPreferencesKey("lite_afk_mode_enabled")
        val AFK_MODE_TEXT = stringPreferencesKey("lite_afk_mode_text")
        val REVIEW_CHAT_ENABLED = booleanPreferencesKey("lite_review_chat_enabled")
        val REVIEW_CHAT_TEXT = stringPreferencesKey("lite_review_chat_text")
        val COPY_UNCONFIRMED_IDS = booleanPreferencesKey("lite_copy_unconfirmed_ids")
        val CONFIRM_REMINDER_BTN = booleanPreferencesKey("lite_confirm_reminder_btn")
        val ORDERS_SUMMARY_BANNER = booleanPreferencesKey("lite_orders_summary_banner")
        val BALANCE_STATS = booleanPreferencesKey("lite_balance_stats")
    }

    val configFlow: Flow<LiteBotConfigState> = context.liteBotDataStore.data.map { prefs ->
        val theme = LiteBotTheme.fromId(prefs[Keys.SELECTED_THEME])
        val bgRev = prefs[Keys.CUSTOM_BG_REVISION] ?: 0
        val bgDataUri = if (bgRev > 0 && wallpaperFile.exists()) {
            runCatching {
                val bytes = wallpaperFile.readBytes()
                if (bytes.isNotEmpty()) {
                    "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                } else ""
            }.getOrDefault("")
        } else {
            ""
        }

        LiteBotConfigState(
            selectedTheme = theme,
            snowfallEnabled = prefs[Keys.SNOWFALL_ENABLED] ?: theme.defaultSnowfall,
            hideBalance = prefs[Keys.HIDE_BALANCE] ?: false,
            highlightOwnLots = prefs[Keys.HIGHLIGHT_OWN_LOTS] ?: true,
            showRealPrices = prefs[Keys.SHOW_REAL_PRICES] ?: true,
            copyOrderIdButton = prefs[Keys.COPY_ORDER_ID] ?: true,
            emojiBarEnabled = prefs[Keys.EMOJI_BAR] ?: true,
            welcomeMessageEnabled = prefs[Keys.WELCOME_ENABLED] ?: false,
            welcomeMessageText = prefs[Keys.WELCOME_TEXT]
                ?: "Привет! Спасибо за обращение, я на связи и скоро отвечу.",
            afterConfirmReplyEnabled = prefs[Keys.AFTER_CONFIRM_ENABLED] ?: false,
            afterConfirmReplyText = prefs[Keys.AFTER_CONFIRM_TEXT]
                ?: "Спасибо за подтверждение заказа! Буду рад вашему отзыву ⭐",
            reviewAutoReplyEnabled = prefs[Keys.REVIEW_REPLY_ENABLED] ?: false,
            reviewAutoReplyText = prefs[Keys.REVIEW_REPLY_TEXT]
                ?: "Спасибо за покупку и отзыв! Буду рад видеть вас снова!",
            commissionPercent = prefs[Keys.COMMISSION_PERCENT] ?: 9.0,
            nicknameEffect = NicknameEffect.fromId(prefs[Keys.NICKNAME_EFFECT]),
            customBackgroundDataUri = bgDataUri,
            backgroundDimPercent = (prefs[Keys.BG_DIM_PERCENT] ?: 45).coerceIn(10, 85),
            useWillPayEnabled = prefs[Keys.USE_WILL_PAY] ?: true,
            showPromoBadges = prefs[Keys.SHOW_PROMO_BADGES] ?: false,
            exactPriceHelper = prefs[Keys.EXACT_PRICE_HELPER] ?: true,
            buyerLotLink = prefs[Keys.BUYER_LOT_LINK] ?: true,
            favoriteGamesEnabled = prefs[Keys.FAVORITE_GAMES] ?: true,
            profileLotsPanel = prefs[Keys.PROFILE_LOTS_PANEL] ?: true,
            showCategoryCommission = prefs[Keys.SHOW_CATEGORY_COMMISSION] ?: true,
            withdrawFeePercent = prefs[Keys.WITHDRAW_FEE_PERCENT] ?: 6.0,
            messageReplyQuotes = prefs[Keys.MESSAGE_REPLY_QUOTES] ?: true,
            chatTagsEnabled = prefs[Keys.CHAT_TAGS] ?: true,
            chatPinsEnabled = prefs[Keys.CHAT_PINS] ?: true,
            markAllReadButton = prefs[Keys.MARK_ALL_READ] ?: true,
            chatDraftsEnabled = prefs[Keys.CHAT_DRAFTS] ?: true,
            slashQuickReplies = prefs[Keys.SLASH_QUICK_REPLIES] ?: true,
            chatFoldersEnabled = prefs[Keys.CHAT_FOLDERS] ?: true,
            buyerStatsInChat = prefs[Keys.BUYER_STATS_IN_CHAT] ?: true,
            afkModeEnabled = prefs[Keys.AFK_MODE_ENABLED] ?: false,
            afkModeText = prefs[Keys.AFK_MODE_TEXT]
                ?: "Сейчас я не на месте, но скоро вернусь и обязательно выполню ваш заказ!",
            reviewChatAutoReplyEnabled = prefs[Keys.REVIEW_CHAT_ENABLED] ?: false,
            reviewChatAutoReplyText = prefs[Keys.REVIEW_CHAT_TEXT]
                ?: "Большое спасибо за отзыв! Буду рад видеть вас снова!",
            copyUnconfirmedIds = prefs[Keys.COPY_UNCONFIRMED_IDS] ?: true,
            confirmReminderButton = prefs[Keys.CONFIRM_REMINDER_BTN] ?: true,
            ordersSummaryBanner = prefs[Keys.ORDERS_SUMMARY_BANNER] ?: true,
            balanceStatsEnabled = prefs[Keys.BALANCE_STATS] ?: true,
            scannedOrders = parseOrders(prefs[Keys.SCANNED_ORDERS_JSON].orEmpty())
        )
    }

    suspend fun selectTheme(theme: LiteBotTheme) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME] = theme.id
            prefs[Keys.SNOWFALL_ENABLED] = theme.defaultSnowfall
        }
    }

    suspend fun setSnowfallEnabled(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.SNOWFALL_ENABLED] = enabled }
    }

    suspend fun setHideBalance(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.HIDE_BALANCE] = enabled }
    }

    suspend fun setHighlightOwnLots(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.HIGHLIGHT_OWN_LOTS] = enabled }
    }

    suspend fun setShowRealPrices(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.SHOW_REAL_PRICES] = enabled }
    }

    suspend fun setCopyOrderId(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.COPY_ORDER_ID] = enabled }
    }

    suspend fun setEmojiBar(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.EMOJI_BAR] = enabled }
    }

    suspend fun setWelcomeMessage(enabled: Boolean, text: String? = null) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.WELCOME_ENABLED] = enabled
            if (text != null) prefs[Keys.WELCOME_TEXT] = text
        }
    }

    suspend fun setAfterConfirmReply(enabled: Boolean, text: String? = null) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.AFTER_CONFIRM_ENABLED] = enabled
            if (text != null) prefs[Keys.AFTER_CONFIRM_TEXT] = text
        }
    }

    suspend fun setReviewAutoReply(enabled: Boolean, text: String? = null) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.REVIEW_REPLY_ENABLED] = enabled
            if (text != null) prefs[Keys.REVIEW_REPLY_TEXT] = text
        }
    }

    suspend fun setCommissionPercent(percent: Double) {
        context.liteBotDataStore.edit {
            it[Keys.COMMISSION_PERCENT] = percent.coerceIn(0.0, 40.0)
        }
    }

    suspend fun setNicknameEffect(effect: NicknameEffect) {
        context.liteBotDataStore.edit {
            it[Keys.NICKNAME_EFFECT] = effect.id
        }
    }

    suspend fun saveCustomWallpaperBytes(jpegBytes: ByteArray) {
        wallpaperFile.writeBytes(jpegBytes)
        context.liteBotDataStore.edit { prefs ->
            val prev = prefs[Keys.CUSTOM_BG_REVISION] ?: 0
            prefs[Keys.CUSTOM_BG_REVISION] = prev + 1
        }
    }

    suspend fun clearCustomWallpaper() {
        if (wallpaperFile.exists()) {
            wallpaperFile.delete()
        }
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BG_REVISION] = 0
        }
    }

    suspend fun setBackgroundDimPercent(percent: Int) {
        context.liteBotDataStore.edit {
            it[Keys.BG_DIM_PERCENT] = percent.coerceIn(10, 85)
        }
    }

    suspend fun setUseWillPay(enabled: Boolean) {
        context.liteBotDataStore.edit { it[Keys.USE_WILL_PAY] = enabled }
    }

    suspend fun setWithdrawFeePercent(percent: Double) {
        context.liteBotDataStore.edit { it[Keys.WITHDRAW_FEE_PERCENT] = percent.coerceIn(0.0, 25.0) }
    }

    suspend fun setAfkMode(enabled: Boolean, text: String? = null) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.AFK_MODE_ENABLED] = enabled
            if (text != null) prefs[Keys.AFK_MODE_TEXT] = text
        }
    }

    suspend fun setReviewChatAutoReply(enabled: Boolean, text: String? = null) {
        context.liteBotDataStore.edit { prefs ->
            prefs[Keys.REVIEW_CHAT_ENABLED] = enabled
            if (text != null) prefs[Keys.REVIEW_CHAT_TEXT] = text
        }
    }

    suspend fun setFeatureToggle(key: String, enabled: Boolean) {
        val prefKey = when (key) {
            "showPromoBadges" -> Keys.SHOW_PROMO_BADGES
            "exactPriceHelper" -> Keys.EXACT_PRICE_HELPER
            "buyerLotLink" -> Keys.BUYER_LOT_LINK
            "favoriteGamesEnabled" -> Keys.FAVORITE_GAMES
            "profileLotsPanel" -> Keys.PROFILE_LOTS_PANEL
            "showCategoryCommission" -> Keys.SHOW_CATEGORY_COMMISSION
            "messageReplyQuotes" -> Keys.MESSAGE_REPLY_QUOTES
            "chatTagsEnabled" -> Keys.CHAT_TAGS
            "chatPinsEnabled" -> Keys.CHAT_PINS
            "markAllReadButton" -> Keys.MARK_ALL_READ
            "chatDraftsEnabled" -> Keys.CHAT_DRAFTS
            "slashQuickReplies" -> Keys.SLASH_QUICK_REPLIES
            "chatFoldersEnabled" -> Keys.CHAT_FOLDERS
            "buyerStatsInChat" -> Keys.BUYER_STATS_IN_CHAT
            "copyUnconfirmedIds" -> Keys.COPY_UNCONFIRMED_IDS
            "confirmReminderButton" -> Keys.CONFIRM_REMINDER_BTN
            "ordersSummaryBanner" -> Keys.ORDERS_SUMMARY_BANNER
            "balanceStatsEnabled" -> Keys.BALANCE_STATS
            else -> return
        }
        context.liteBotDataStore.edit { it[prefKey] = enabled }
    }

    suspend fun mergeScannedOrders(incoming: List<LiteBotOrderRecord>) {
        if (incoming.isEmpty()) return
        context.liteBotDataStore.edit { prefs ->
            val current = parseOrders(prefs[Keys.SCANNED_ORDERS_JSON].orEmpty())
            val byKey = LinkedHashMap<String, LiteBotOrderRecord>()
            incoming.forEach { record ->
                byKey["${record.isSale}_${record.orderId}"] = record
            }
            current.forEach { record ->
                val key = "${record.isSale}_${record.orderId}"
                if (!byKey.containsKey(key)) {
                    byKey[key] = record
                }
            }
            val merged = byKey.values.take(300)
            prefs[Keys.SCANNED_ORDERS_JSON] = encodeOrders(merged)
        }
    }

    suspend fun clearScannedOrders() {
        context.liteBotDataStore.edit { it[Keys.SCANNED_ORDERS_JSON] = "[]" }
    }

    private fun encodeOrders(orders: List<LiteBotOrderRecord>): String {
        val array = JSONArray()
        orders.forEach { o ->
            array.put(JSONObject().apply {
                put("orderId", o.orderId)
                put("title", o.title)
                put("counterparty", o.counterparty)
                put("amountText", o.amountText)
                put("amountNumeric", o.amountNumeric)
                put("status", o.status)
                put("dateText", o.dateText)
                put("isSale", o.isSale)
            })
        }
        return array.toString()
    }

    private fun parseOrders(raw: String): List<LiteBotOrderRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        LiteBotOrderRecord(
                            orderId = o.optString("orderId", ""),
                            title = o.optString("title", ""),
                            counterparty = o.optString("counterparty", ""),
                            amountText = o.optString("amountText", ""),
                            amountNumeric = o.optDouble("amountNumeric", 0.0),
                            status = o.optString("status", ""),
                            dateText = o.optString("dateText", ""),
                            isSale = o.optBoolean("isSale", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun buildOrdersCsv(orders: List<LiteBotOrderRecord>): String {
            fun csvCell(value: String): String {
                val escaped = value.replace("\"", "\"\"")
                return "\"$escaped\""
            }
            val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Microsoft Excel
            sb.append("ID заказа;Тип;Описание;Контрагент;Сумма;Статус;Дата\n")
            orders.forEach { order ->
                val type = if (order.isSale) "Продажа" else "Покупка"
                sb.append(
                    listOf(
                        csvCell(order.orderId),
                        csvCell(type),
                        csvCell(order.title),
                        csvCell(order.counterparty),
                        csvCell(order.amountText),
                        csvCell(order.status),
                        csvCell(order.dateText)
                    ).joinToString(";")
                ).append("\n")
            }
            return sb.toString()
        }
    }
}
