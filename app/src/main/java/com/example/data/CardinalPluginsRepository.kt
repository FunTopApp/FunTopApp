package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.cardinalDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cardinal_plugins_store"
)

class CardinalPluginsRepository(private val context: Context) {

    private object Keys {
        val INITIALIZED = booleanPreferencesKey("cardinal_initialized")
        val PLUGINS_JSON = stringPreferencesKey("cardinal_plugins_json")
        val AUTO_RESPONSES_JSON = stringPreferencesKey("cardinal_auto_responses_json")
        val AUTO_DELIVERY_JSON = stringPreferencesKey("cardinal_auto_delivery_json")
        val CHAT_MACROS_JSON = stringPreferencesKey("cardinal_chat_macros_json")
        val COMMISSION_PERCENT = doublePreferencesKey("cardinal_commission_percent")
        val LOGS_JSON = stringPreferencesKey("cardinal_logs_json")
    }

    val configFlow: Flow<CardinalConfigState> = context.cardinalDataStore.data.map { prefs ->
        val initialized = prefs[Keys.INITIALIZED] ?: false
        if (!initialized && prefs[Keys.PLUGINS_JSON] == null) {
            defaultConfigState()
        } else {
            val savedPlugins = parsePlugins(prefs[Keys.PLUGINS_JSON].orEmpty())
            val mergedPlugins = mergeBuiltInDefaults(savedPlugins)
            CardinalConfigState(
                plugins = mergedPlugins,
                autoResponseRules = parseAutoResponses(prefs[Keys.AUTO_RESPONSES_JSON]),
                autoDeliveryLots = parseAutoDelivery(prefs[Keys.AUTO_DELIVERY_JSON]),
                chatMacros = parseChatMacros(prefs[Keys.CHAT_MACROS_JSON]),
                commissionPercent = prefs[Keys.COMMISSION_PERCENT] ?: 9.0,
                logs = parseLogs(prefs[Keys.LOGS_JSON].orEmpty())
            )
        }
    }

    suspend fun togglePlugin(pluginId: String, enabled: Boolean) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).map {
                if (it.id == pluginId) it.copy(enabled = enabled) else it
            }
            savePlugins(prefs, current)
        }
    }

    suspend fun updatePluginInterval(pluginId: String, seconds: Int) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).map {
                if (it.id == pluginId) it.copy(intervalSeconds = seconds.coerceAtLeast(15)) else it
            }
            savePlugins(prefs, current)
        }
    }

    suspend fun updateCustomPluginJs(pluginId: String, jsCode: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).map {
                if (it.id == pluginId) it.copy(customJsCode = jsCode) else it
            }
            savePlugins(prefs, current)
        }
    }

    suspend fun incrementPluginStat(pluginId: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).map {
                if (it.id == pluginId) it.copy(actionCount = it.actionCount + 1) else it
            }
            savePlugins(prefs, current)
        }
    }

    suspend fun addCustomPlugin(plugin: CardinalPlugin) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).toMutableList()
            current.add(0, plugin)
            savePlugins(prefs, current)
        }
    }

    suspend fun removeCustomPlugin(pluginId: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = getCurrentPlugins(prefs).filterNot { it.id == pluginId && !it.isBuiltIn }
            savePlugins(prefs, current)
        }
    }

    suspend fun addAutoResponseRule(trigger: String, reply: String) {
        val cleanTrigger = trigger.trim()
        val cleanReply = reply.trim()
        if (cleanTrigger.isBlank() || cleanReply.isBlank()) return
        context.cardinalDataStore.edit { prefs ->
            val current = parseAutoResponses(prefs[Keys.AUTO_RESPONSES_JSON]).toMutableList()
            current.add(
                0,
                AutoResponseRule(trigger = cleanTrigger, reply = cleanReply)
            )
            prefs[Keys.AUTO_RESPONSES_JSON] = encodeAutoResponses(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun removeAutoResponseRule(ruleId: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = parseAutoResponses(prefs[Keys.AUTO_RESPONSES_JSON])
                .filterNot { it.id == ruleId }
            prefs[Keys.AUTO_RESPONSES_JSON] = encodeAutoResponses(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun addOrUpdateAutoDeliveryLot(lotKeyword: String, rawItems: String) {
        val keyword = lotKeyword.trim()
        val items = rawItems.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (keyword.isBlank() || items.isEmpty()) return
        context.cardinalDataStore.edit { prefs ->
            val current = parseAutoDelivery(prefs[Keys.AUTO_DELIVERY_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.lotKeyword.equals(keyword, ignoreCase = true) }
            if (idx >= 0) {
                current[idx] = current[idx].copy(items = current[idx].items + items)
            } else {
                current.add(0, AutoDeliveryLot(lotKeyword = keyword, items = items))
            }
            prefs[Keys.AUTO_DELIVERY_JSON] = encodeAutoDelivery(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun consumeAutoDeliveryItem(lotKeyword: String, deliveredItem: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = parseAutoDelivery(prefs[Keys.AUTO_DELIVERY_JSON]).map { lot ->
                if (lot.lotKeyword.equals(lotKeyword, ignoreCase = true)) {
                    val mutable = lot.items.toMutableList()
                    val removeIdx = mutable.indexOfFirst { it == deliveredItem }
                    if (removeIdx >= 0) {
                        mutable.removeAt(removeIdx)
                    } else if (mutable.isNotEmpty()) {
                        mutable.removeAt(0)
                    }
                    lot.copy(items = mutable)
                } else {
                    lot
                }
            }
            prefs[Keys.AUTO_DELIVERY_JSON] = encodeAutoDelivery(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun removeAutoDeliveryLot(lotId: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = parseAutoDelivery(prefs[Keys.AUTO_DELIVERY_JSON])
                .filterNot { it.id == lotId }
            prefs[Keys.AUTO_DELIVERY_JSON] = encodeAutoDelivery(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun addChatMacro(label: String, message: String) {
        val cleanLabel = label.trim()
        val cleanMessage = message.trim()
        if (cleanLabel.isBlank() || cleanMessage.isBlank()) return
        context.cardinalDataStore.edit { prefs ->
            val current = parseChatMacros(prefs[Keys.CHAT_MACROS_JSON]).toMutableList()
            current.add(ChatMacroItem(label = cleanLabel, message = cleanMessage))
            prefs[Keys.CHAT_MACROS_JSON] = encodeChatMacros(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun removeChatMacro(macroId: String) {
        context.cardinalDataStore.edit { prefs ->
            val current = parseChatMacros(prefs[Keys.CHAT_MACROS_JSON])
                .filterNot { it.id == macroId }
            prefs[Keys.CHAT_MACROS_JSON] = encodeChatMacros(current)
            prefs[Keys.INITIALIZED] = true
        }
    }

    suspend fun setCommissionPercent(percent: Double) {
        context.cardinalDataStore.edit {
            it[Keys.COMMISSION_PERCENT] = percent.coerceIn(0.0, 40.0)
            it[Keys.INITIALIZED] = true
        }
    }

    suspend fun appendLog(pluginName: String, level: String, message: String) {
        val cleanMsg = message.trim()
        if (cleanMsg.isBlank()) return
        context.cardinalDataStore.edit { prefs ->
            val current = parseLogs(prefs[Keys.LOGS_JSON].orEmpty()).toMutableList()
            current.add(
                0,
                PluginLogEntry(
                    pluginName = pluginName,
                    level = level,
                    message = cleanMsg
                )
            )
            val trimmed = current.take(80)
            prefs[Keys.LOGS_JSON] = encodeLogs(trimmed)
        }
    }

    suspend fun clearLogs() {
        context.cardinalDataStore.edit { prefs ->
            prefs[Keys.LOGS_JSON] = "[]"
        }
    }

    private fun getCurrentPlugins(prefs: Preferences): List<CardinalPlugin> {
        val initialized = prefs[Keys.INITIALIZED] ?: false
        val raw = prefs[Keys.PLUGINS_JSON]
        return if (!initialized && raw == null) {
            defaultBuiltInPlugins()
        } else {
            mergeBuiltInDefaults(parsePlugins(raw.orEmpty()))
        }
    }

    private fun savePlugins(prefs: androidx.datastore.preferences.core.MutablePreferences, plugins: List<CardinalPlugin>) {
        prefs[Keys.PLUGINS_JSON] = encodePlugins(plugins)
        prefs[Keys.INITIALIZED] = true
    }

    private fun mergeBuiltInDefaults(saved: List<CardinalPlugin>): List<CardinalPlugin> {
        val defaults = defaultBuiltInPlugins()
        if (saved.isEmpty()) return defaults
        val savedById = saved.associateBy { it.id }
        val hasPermissionNow = com.example.notifications.FunPayNotificationHelper.hasPermission(context)
        val mergedBuiltIns = defaults.map { def ->
            savedById[def.id]?.let { existing ->
                val safeEnabled = if (def.id == PLUGIN_ANDROID_PUSH_SYSTEM && !hasPermissionNow) {
                    false
                } else {
                    existing.enabled
                }
                def.copy(
                    enabled = safeEnabled,
                    intervalSeconds = existing.intervalSeconds.takeIf { it > 0 } ?: def.intervalSeconds,
                    actionCount = existing.actionCount
                )
            } ?: def
        }
        val customOnly = saved.filter { !it.isBuiltIn }
        return customOnly + mergedBuiltIns
    }

    private fun encodePlugins(plugins: List<CardinalPlugin>): String {
        val array = JSONArray()
        plugins.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("version", p.version)
                    put("author", p.author)
                    put("description", p.description)
                    put("category", p.category.name)
                    put("origin", p.origin.name)
                    put("enabled", p.enabled)
                    put("isBuiltIn", p.isBuiltIn)
                    put("intervalSeconds", p.intervalSeconds)
                    put("actionCount", p.actionCount)
                    put("customJsCode", p.customJsCode)
                    put("importedPythonSource", p.importedPythonSource)
                    put("settingsNote", p.settingsNote)
                }
            )
        }
        return array.toString()
    }

    private fun parsePlugins(raw: String): List<CardinalPlugin> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val cat = runCatching {
                        PluginCategory.valueOf(o.optString("category", PluginCategory.CUSTOM.name))
                    }.getOrDefault(PluginCategory.CUSTOM)
                    val orig = runCatching {
                        PluginOrigin.valueOf(o.optString("origin", PluginOrigin.CUSTOM_JS.name))
                    }.getOrDefault(PluginOrigin.CUSTOM_JS)
                    add(
                        CardinalPlugin(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", "Plugin"),
                            version = o.optString("version", "1.0"),
                            author = o.optString("author", "Cardinal"),
                            description = o.optString("description", ""),
                            category = cat,
                            origin = orig,
                            enabled = o.optBoolean("enabled", false),
                            isBuiltIn = o.optBoolean("isBuiltIn", false),
                            intervalSeconds = o.optInt("intervalSeconds", 0),
                            actionCount = o.optInt("actionCount", 0),
                            customJsCode = o.optString("customJsCode", ""),
                            importedPythonSource = o.optString("importedPythonSource", ""),
                            settingsNote = o.optString("settingsNote", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeAutoResponses(items: List<AutoResponseRule>): String {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("trigger", it.trigger)
                put("reply", it.reply)
            })
        }
        return array.toString()
    }

    private fun parseAutoResponses(raw: String?): List<AutoResponseRule> {
        if (raw == null) return defaultAutoResponseRules()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        AutoResponseRule(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            trigger = o.optString("trigger", ""),
                            reply = o.optString("reply", "")
                        )
                    )
                }
            }
        }.getOrDefault(defaultAutoResponseRules())
    }

    private fun encodeAutoDelivery(items: List<AutoDeliveryLot>): String {
        val array = JSONArray()
        items.forEach { lot ->
            val itemsArr = JSONArray()
            lot.items.forEach { itemsArr.put(it) }
            array.put(JSONObject().apply {
                put("id", lot.id)
                put("lotKeyword", lot.lotKeyword)
                put("items", itemsArr)
            })
        }
        return array.toString()
    }

    private fun parseAutoDelivery(raw: String?): List<AutoDeliveryLot> {
        if (raw == null) return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val itemsArr = o.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            add(itemsArr.optString(j))
                        }
                    }
                    add(
                        AutoDeliveryLot(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            lotKeyword = o.optString("lotKeyword", ""),
                            items = items
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeChatMacros(items: List<ChatMacroItem>): String {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("label", it.label)
                put("message", it.message)
            })
        }
        return array.toString()
    }

    private fun parseChatMacros(raw: String?): List<ChatMacroItem> {
        if (raw == null) return defaultChatMacros()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        ChatMacroItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            label = o.optString("label", ""),
                            message = o.optString("message", "")
                        )
                    )
                }
            }
        }.getOrDefault(defaultChatMacros())
    }

    private fun encodeLogs(items: List<PluginLogEntry>): String {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("timestamp", it.timestamp)
                put("pluginName", it.pluginName)
                put("level", it.level)
                put("message", it.message)
            })
        }
        return array.toString()
    }

    private fun parseLogs(raw: String): List<PluginLogEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        PluginLogEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            timestamp = o.optLong("timestamp", 0L),
                            pluginName = o.optString("pluginName", "Cardinal"),
                            level = o.optString("level", "INFO"),
                            message = o.optString("message", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val PLUGIN_AUTO_RAISE = "cardinal_auto_raise"
        const val PLUGIN_ALWAYS_ONLINE = "cardinal_always_online"
        const val PLUGIN_ANDROID_PUSH_SYSTEM = "cardinal_android_push_system"
        const val PLUGIN_AUTO_RESPONSE = "cardinal_auto_response"
        const val PLUGIN_AUTO_DELIVERY = "cardinal_auto_delivery"
        const val PLUGIN_CHAT_MACROS = "cardinal_chat_macros"
        const val PLUGIN_PROFIT_CALC = "cardinal_profit_calc"
        const val PLUGIN_ORDER_GUARD = "cardinal_order_guard"

        fun defaultConfigState(): CardinalConfigState = CardinalConfigState(
            plugins = defaultBuiltInPlugins(),
            autoResponseRules = defaultAutoResponseRules(),
            autoDeliveryLots = emptyList(),
            chatMacros = defaultChatMacros(),
            commissionPercent = 9.0,
            logs = listOf(
                PluginLogEntry(
                    pluginName = "Cardinal Engine",
                    level = "INFO",
                    message = "Движок плагинов Cardinal готов к работе на FunPay."
                )
            )
        )

        fun defaultBuiltInPlugins(): List<CardinalPlugin> = listOf(
            CardinalPlugin(
                id = PLUGIN_ANDROID_PUSH_SYSTEM,
                name = "AndroidPushSystem",
                version = "1.1",
                author = "FunTop System",
                description = "Отправляет уведомления с сайта FunPay (новые сообщения, заказы, продажи) прямо в шторку Android.",
                category = PluginCategory.CHAT,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = false,
                isBuiltIn = true
            ),
            CardinalPlugin(
                id = PLUGIN_AUTO_RAISE,
                name = "Автоподнятие лотов",
                version = "2.1",
                author = "Cardinal Core",
                description = "Автоматически поднимает ваши предложения в топ по таймеру или по кнопке прямо из FunTop.",
                category = PluginCategory.TRADING,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = false,
                isBuiltIn = true,
                intervalSeconds = 14400
            ),
            CardinalPlugin(
                id = PLUGIN_ALWAYS_ONLINE,
                name = "Вечный онлайн",
                version = "1.8",
                author = "Cardinal Core",
                description = "Поддерживает статус «Онлайн» на FunPay фоновыми запросами, пока открыт FunTop.",
                category = PluginCategory.TRADING,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = false,
                isBuiltIn = true,
                intervalSeconds = 60
            ),
            CardinalPlugin(
                id = PLUGIN_AUTO_RESPONSE,
                name = "Автоответчик команд",
                version = "2.4",
                author = "Cardinal Core",
                description = "Отвечает покупателям в чате по командам (!привет, !время и вашим правилам) с поддержкой {username}.",
                category = PluginCategory.CHAT,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = false,
                isBuiltIn = true
            ),
            CardinalPlugin(
                id = PLUGIN_AUTO_DELIVERY,
                name = "Автовыдача товаров",
                version = "2.5",
                author = "Cardinal Core",
                description = "Выдаёт ключи, коды или строки по ключевому слову заказа из вашей базы остатков без повторов.",
                category = PluginCategory.SALES,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = false,
                isBuiltIn = true
            ),
            CardinalPlugin(
                id = PLUGIN_CHAT_MACROS,
                name = "Быстрые фразы в чате",
                version = "1.4",
                author = "Cardinal UX",
                description = "Добавляет панель быстрых кнопок Cardinal над полем ввода сообщений на странице чата.",
                category = PluginCategory.CHAT,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = true,
                isBuiltIn = true
            ),
            CardinalPlugin(
                id = PLUGIN_PROFIT_CALC,
                name = "Калькулятор комиссии",
                version = "1.3",
                author = "Cardinal Helper",
                description = "Показывает чистую выплату на страницах лотов и включает встроенный расчёт комиссии FunPay.",
                category = PluginCategory.TRADING,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = true,
                isBuiltIn = true
            ),
            CardinalPlugin(
                id = PLUGIN_ORDER_GUARD,
                name = "Анти-скам фильтр",
                version = "1.2",
                author = "Cardinal Security",
                description = "Подсвечивает подозрительные внешние ссылки и фишинг-фразы («поддержка», «проверка карты») в чате.",
                category = PluginCategory.SECURITY,
                origin = PluginOrigin.CARDINAL_CORE,
                enabled = true,
                isBuiltIn = true
            )
        )

        fun defaultAutoResponseRules(): List<AutoResponseRule> = listOf(
            AutoResponseRule(
                id = "rule_hello",
                trigger = "!привет",
                reply = "Привет, {username}! На месте и готов помочь с заказом."
            ),
            AutoResponseRule(
                id = "rule_time",
                trigger = "!время",
                reply = "Обычно выдача занимает 1–5 минут после оплаты."
            ),
            AutoResponseRule(
                id = "rule_help",
                trigger = "!помощь",
                reply = "Доступные команды: !привет, !время. Напишите ваш вопрос в чат!"
            )
        )

        fun defaultChatMacros(): List<ChatMacroItem> = listOf(
            ChatMacroItem(
                id = "macro_sent",
                label = "Выдано ✅",
                message = "Товар выдан! Пожалуйста, проверьте и подтвердите выполнение заказа."
            ),
            ChatMacroItem(
                id = "macro_wait",
                label = "Секунду ⏳",
                message = "Здравствуйте! Минуту, уже проверяю ваш заказ."
            ),
            ChatMacroItem(
                id = "macro_review",
                label = "Отзыв ⭐",
                message = "Спасибо за покупку! Буду благодарен за отзыв после подтверждения заказа."
            )
        )
    }
}
