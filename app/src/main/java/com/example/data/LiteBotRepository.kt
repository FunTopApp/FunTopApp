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
