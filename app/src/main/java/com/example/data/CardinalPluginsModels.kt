package com.example.data

import org.json.JSONObject
import java.util.UUID

enum class PluginCategory(val label: String) {
    ALL("Все"),
    TRADING("Трейдинг"),
    CHAT("Чат"),
    SALES("Продажи"),
    SECURITY("Защита"),
    CUSTOM("Свои")
}

enum class PluginOrigin(val badge: String) {
    CARDINAL_CORE("Cardinal"),
    CARDINAL_PY("Cardinal .py"),
    CUSTOM_JS("Свой плагин")
}

data class AutoResponseRule(
    val id: String = UUID.randomUUID().toString(),
    val trigger: String,
    val reply: String
)

data class AutoDeliveryLot(
    val id: String = UUID.randomUUID().toString(),
    val lotKeyword: String,
    val items: List<String>
)

data class ChatMacroItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val message: String
)

data class CardinalPlugin(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val category: PluginCategory,
    val origin: PluginOrigin = PluginOrigin.CARDINAL_CORE,
    val enabled: Boolean = false,
    val isBuiltIn: Boolean = true,
    val intervalSeconds: Int = 0,
    val actionCount: Int = 0,
    val customJsCode: String = "",
    val importedPythonSource: String = "",
    val settingsNote: String = ""
)

data class ParsedCardinalBundle(
    val plugin: CardinalPlugin,
    val extractedRules: List<AutoResponseRule> = emptyList()
)

data class PluginLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val pluginName: String,
    val level: String = "INFO",
    val message: String
)

data class CardinalConfigState(
    val plugins: List<CardinalPlugin> = emptyList(),
    val autoResponseRules: List<AutoResponseRule> = emptyList(),
    val autoDeliveryLots: List<AutoDeliveryLot> = emptyList(),
    val chatMacros: List<ChatMacroItem> = emptyList(),
    val commissionPercent: Double = 9.0,
    val logs: List<PluginLogEntry> = emptyList()
) {
    val activeCount: Int
        get() = plugins.count { it.enabled }
}

object CardinalPluginParser {

    fun parseImportedPlugin(fileName: String, content: String): CardinalPlugin =
        parseImportedBundle(fileName, content).plugin

    fun parseImportedBundle(fileName: String, content: String): ParsedCardinalBundle {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".json") -> ParsedCardinalBundle(parseJsonManifest(fileName, content))
            lower.endsWith(".py") -> parseCardinalPython(fileName, content)
            else -> ParsedCardinalBundle(parseJsPlugin(fileName, content))
        }
    }

    private fun parseCardinalPython(fileName: String, content: String): ParsedCardinalBundle {
        fun extractPyVar(varName: String): String? {
            val regex = Regex("""(?m)^$varName\s*=\s*["']([^"'\n]+)["']""")
            return regex.find(content)?.groupValues?.getOrNull(1)?.trim()
        }

        val baseName = fileName.substringBeforeLast(".")
        val name = extractPyVar("NAME")?.ifBlank { null } ?: baseName
        val version = extractPyVar("VERSION")?.ifBlank { null } ?: "1.0"
        val author = extractPyVar("CREDITS")?.ifBlank { null } ?: "Cardinal Community"
        val description = extractPyVar("DESCRIPTION")?.ifBlank { null }
            ?: "Плагин Cardinal автоматически адаптирован для работы в FunTop."

        val extractedRules = extractPythonAutoResponses(content)
        val hasRaise = content.contains("raise_lots", ignoreCase = true) ||
            content.contains("lots/raise", ignoreCase = true)
        val hasOrderHook = content.contains("BIND_TO_NEW_ORDER", ignoreCase = true) ||
            content.contains("new_order", ignoreCase = true)
        val hasOrderStatusHook = content.contains("BIND_TO_ORDER_STATUS_CHANGED", ignoreCase = true) ||
            content.contains("order_status_changed", ignoreCase = true)
        val hasMsgHook = content.contains("BIND_TO_NEW_MESSAGE", ignoreCase = true) ||
            content.contains("new_message", ignoreCase = true)
        val orderReply = if (hasOrderHook) extractHookReply(content, listOf("new_order", "on_new_order", "order_handler")) else null
        val confirmReply = if (hasOrderStatusHook) extractHookReply(content, listOf("order_status", "on_order_status", "confirm", "status_changed")) else null
        val logMessages = extractPythonLogs(content)
        val tgNotifications = extractTelegramNotifications(content)
        val loopIntervalSec = extractLoopIntervalSeconds(content)

        val autoActions = mutableListOf<String>()
        if (extractedRules.isNotEmpty()) {
            autoActions += "команд/ответов: ${extractedRules.size}"
        }
        if (hasRaise) {
            autoActions += "автоподнятие"
        }
        if (hasOrderHook) {
            autoActions += if (orderReply != null) "автоответ на новый заказ" else "хук заказов"
        }
        if (hasOrderStatusHook) {
            autoActions += if (confirmReply != null) "автоответ после подтверждения" else "хук статусов заказа"
        }
        if (loopIntervalSec != null) {
            autoActions += "таймер каждые ${loopIntervalSec}с"
        }
        if (tgNotifications.isNotEmpty()) {
            autoActions += "уведомлений: ${tgNotifications.size}"
        }
        if (hasMsgHook && extractedRules.isEmpty()) {
            autoActions += "хук чата"
        }

        val jsAdapter = buildString {
            append("if (window.Cardinal) {\n")
            val escapedName = escapeSingleQuote(name)
            val summary = if (autoActions.isNotEmpty()) {
                "Активирован ($escapedName v$version: ${autoActions.joinToString(", ")})"
            } else {
                "Активирован ($escapedName v$version)"
            }
            append("  Cardinal.log('$escapedName', '${escapeSingleQuote(summary)}', 'SUCCESS');\n")
            logMessages.forEach { lm ->
                append("  Cardinal.log('$escapedName', '${escapeSingleQuote(lm)}', 'INFO');\n")
            }
            tgNotifications.forEach { notif ->
                append("  Cardinal.notify('$escapedName', '${escapeSingleQuote(notif)}');\n")
            }
            if (hasRaise) {
                append("  if (window.__funTopRunAutoRaiseNow) { window.__funTopRunAutoRaiseNow(false); }\n")
            }
            if (loopIntervalSec != null) {
                append("  Cardinal.setInterval(function() {\n")
                if (hasRaise) {
                    append("    if (window.__funTopRunAutoRaiseNow) { window.__funTopRunAutoRaiseNow(false); }\n")
                }
                append("    Cardinal.log('$escapedName', 'Выполнен цикл таймера (${loopIntervalSec}с)', 'INFO');\n")
                append("  }, $loopIntervalSec);\n")
            }
            if (extractedRules.isNotEmpty()) {
                append("  Cardinal.onChatMessage(function(msg) {\n")
                append("    if (msg.isOwn || !msg.text) return;\n")
                append("    var lower = msg.text.toLowerCase();\n")
                extractedRules.forEach { rule ->
                    val trig = escapeSingleQuote(rule.trigger.lowercase())
                    val rep = escapeSingleQuote(normalizePlaceholders(rule.reply))
                    append("    if (lower.indexOf('$trig') !== -1) {\n")
                    append("      var key = 'funtop_py_' + window.location.pathname + '_${trig.hashCode()}';\n")
                    append("      if (!sessionStorage.getItem(key)) {\n")
                    append("        sessionStorage.setItem(key, '1');\n")
                    append("        Cardinal.sendMessage('$rep'.replace(/\\{username\\}/g, msg.author || 'друг').replace(/\\{order_id\\}/g, msg.orderId || ''));\n")
                    append("        Cardinal.log('$escapedName', 'Автоответ на «$trig»', 'SUCCESS');\n")
                    append("      }\n")
                    append("      return;\n")
                    append("    }\n")
                }
                append("  });\n")
            }
            if (orderReply != null) {
                val safeOrderReply = escapeSingleQuote(normalizePlaceholders(orderReply))
                append("  Cardinal.onNewOrder(function(evt) {\n")
                append("    var key = 'funtop_py_ord_' + (evt.orderId || window.location.pathname);\n")
                append("    if (sessionStorage.getItem(key)) return;\n")
                append("    sessionStorage.setItem(key, '1');\n")
                append("    var text = '$safeOrderReply'.replace(/\\{username\\}/g, evt.author || 'друг').replace(/\\{order_id\\}/g, evt.orderId || '');\n")
                append("    Cardinal.sendMessage(text);\n")
                append("    Cardinal.notify('$escapedName', 'Новый заказ ' + (evt.orderId || '') + ' — отправлен автоответ');\n")
                append("  });\n")
            }
            if (confirmReply != null) {
                val safeConfirmReply = escapeSingleQuote(normalizePlaceholders(confirmReply))
                append("  Cardinal.onOrderConfirmed(function(evt) {\n")
                append("    var key = 'funtop_py_cfm_' + (evt.orderId || window.location.pathname);\n")
                append("    if (sessionStorage.getItem(key)) return;\n")
                append("    sessionStorage.setItem(key, '1');\n")
                append("    var text = '$safeConfirmReply'.replace(/\\{username\\}/g, evt.author || 'друг').replace(/\\{order_id\\}/g, evt.orderId || '');\n")
                append("    Cardinal.sendMessage(text);\n")
                append("    Cardinal.notify('$escapedName', 'Заказ подтверждён ' + (evt.orderId || '') + ' — отправлен ответ');\n")
                append("  });\n")
            }
            append("}\n")
        }

        val note = if (autoActions.isNotEmpty()) {
            "Лёгкий рантайм FunTop подключил: ${autoActions.joinToString(", ")}."
        } else {
            "Плагин подключён к лёгкому рантайму FunTop."
        }

        val plugin = CardinalPlugin(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name,
            version = version,
            author = author,
            description = description,
            category = PluginCategory.CUSTOM,
            origin = PluginOrigin.CARDINAL_PY,
            enabled = true,
            isBuiltIn = false,
            customJsCode = jsAdapter,
            importedPythonSource = content,
            settingsNote = note
        )
        return ParsedCardinalBundle(plugin = plugin, extractedRules = extractedRules)
    }

    private fun normalizePlaceholders(raw: String): String = raw
        .replace(Regex("""\{(?:message\.author|e\.message\.author|author|buyer)\}"""), "{username}")
        .replace(Regex("""\{(?:order\.id|e\.order\.id|orderId)\}"""), "{order_id}")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")

    private fun extractHookReply(content: String, fnHints: List<String>): String? {
        for (hint in fnHints) {
            val fnRegex = Regex("""(?is)def\s+[^\n]*$hint[^\n]*:\s*(.*?)(?=\ndef\s|\Z)""")
            val block = fnRegex.find(content)?.groupValues?.getOrNull(1) ?: continue
            val triple = Regex("""(?s)send_message\([^,\n]+,\s*[fFrR]?(?:\"{3}(.*?)\"{3}|'{3}(.*?)'{3})""").find(block)
            if (triple != null) {
                val text = (triple.groupValues[1].ifBlank { triple.groupValues[2] }).trim()
                if (text.isNotBlank()) return text
            }
            val single = Regex("""send_message\([^,\n]+,\s*[fFrR]?["']([^"'\n]{2,300})["']""").find(block)
            if (single != null) {
                val text = single.groupValues[1].trim()
                if (text.isNotBlank()) return text
            }
        }
        return null
    }

    private fun extractPythonLogs(content: String): List<String> {
        val logRegex = Regex("""(?:logger\.(?:info|warning|debug|error)|print)\(\s*[fFrR]?["']([^"'\n]{3,160})["']""")
        return logRegex.findAll(content)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
            .toList()
    }

    private fun extractTelegramNotifications(content: String): List<String> {
        val tgRegex = Regex("""bot\.send_message\([^,\n]+,\s*[fFrR]?["']([^"'\n]{3,200})["']""")
        return tgRegex.findAll(content)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
            .toList()
    }

    private fun extractLoopIntervalSeconds(content: String): Int? {
        if (!content.contains("while", ignoreCase = true) && !content.contains("Thread", ignoreCase = true)) {
            return null
        }
        val multMatch = Regex("""sleep\(\s*(\d+)\s*\*\s*(\d+)\s*\)""").find(content)
        if (multMatch != null) {
            val a = multMatch.groupValues[1].toIntOrNull() ?: return null
            val b = multMatch.groupValues[2].toIntOrNull() ?: return null
            return (a * b).coerceIn(30, 86_400)
        }
        val singleMatch = Regex("""sleep\(\s*(\d+)\s*\)""").find(content) ?: return null
        return singleMatch.groupValues[1].toIntOrNull()?.coerceIn(30, 86_400)
    }

    private fun extractPythonAutoResponses(content: String): List<AutoResponseRule> {
        val found = LinkedHashMap<String, String>()

        // Pattern 1: dict/map entries like "!команда": "ответ"
        val dictRegex = Regex("""["']([^"'\n]{2,40})["']\s*:\s*["']([^"'\n]{2,300})["']""")
        dictRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1].trim()
            val value = match.groupValues[2].trim()
            if ((key.startsWith("!") || key.startsWith("/")) && value.isNotBlank()) {
                found.putIfAbsent(key, value)
            }
        }

        // Pattern 2: if "trigger" in ... followed within 240 chars by send_message(..., "reply" or """reply""")
        val ifReplyRegex = Regex(
            """(?s)if\s+["']([^"'\n]{2,50})["']\s+in\s+[^\n:]{1,80}:.{0,240}?send_message\([^,\n]+,\s*[fFrR]?(?:\"{3}(.*?)\"{3}|'{3}(.*?)'{3}|"([^"\n]{2,300})"|'([^'\n]{2,300})')"""
        )
        ifReplyRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1].trim()
            val value = listOf(2, 3, 4, 5).firstNotNullOfOrNull { idx ->
                match.groupValues.getOrNull(idx)?.trim()?.takeIf { it.isNotBlank() }
            }
            if (key.isNotBlank() && !value.isNullOrBlank()) {
                found.putIfAbsent(key, value)
            }
        }

        // Pattern 3: if ... == "!cmd" or .startswith("!cmd") followed by send_message(..., "reply")
        val eqOrStartsRegex = Regex(
            """(?s)(?:==\s*["']([^"'\n]{2,50})["']|\.startswith\(\s*["']([^"'\n]{2,50})["']\s*\))\s*:.{0,240}?send_message\([^,\n]+,\s*[fFrR]?(?:\"{3}(.*?)\"{3}|'{3}(.*?)'{3}|"([^"\n]{2,300})"|'([^'\n]{2,300})')"""
        )
        eqOrStartsRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            val value = listOf(3, 4, 5, 6).firstNotNullOfOrNull { idx ->
                match.groupValues.getOrNull(idx)?.trim()?.takeIf { it.isNotBlank() }
            }
            if (key.isNotBlank() && !value.isNullOrBlank()) {
                found.putIfAbsent(key, value)
            }
        }

        return found.entries.take(15).map { (trigger, reply) ->
            AutoResponseRule(trigger = trigger, reply = normalizePlaceholders(reply))
        }
    }

    private fun parseJsonManifest(fileName: String, content: String): CardinalPlugin {
        val baseName = fileName.substringBeforeLast(".")
        val extracted = runCatching {
            val obj = JSONObject(content)
            listOf(
                obj.optString("name").ifBlank { null },
                obj.optString("version").ifBlank { null },
                obj.optString("author").ifBlank { null } ?: obj.optString("credits").ifBlank { null },
                obj.optString("description").ifBlank { null },
                obj.optString("js").ifBlank { null } ?: obj.optString("script").ifBlank { null }
            )
        }.getOrElse {
            fun extractJsonField(key: String): String? {
                val regex = Regex("""(?s)"$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
                return regex.find(content)?.groupValues?.getOrNull(1)
                    ?.replace("\\\"", "\"")
                    ?.replace("\\n", "\n")
                    ?.replace("\\\\", "\\")
                    ?.ifBlank { null }
            }
            listOf(
                extractJsonField("name"),
                extractJsonField("version"),
                extractJsonField("author") ?: extractJsonField("credits"),
                extractJsonField("description"),
                extractJsonField("js") ?: extractJsonField("script")
            )
        }

        val name = extracted[0] ?: baseName
        val version = extracted[1] ?: "1.0"
        val author = extracted[2] ?: "Cardinal"
        val description = extracted[3] ?: "Плагин Cardinal для FunTop"
        val code = extracted[4] ?: ""

        return CardinalPlugin(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name,
            version = version,
            author = author,
            description = description,
            category = PluginCategory.CUSTOM,
            origin = PluginOrigin.CUSTOM_JS,
            enabled = true,
            isBuiltIn = false,
            customJsCode = code,
            settingsNote = "Плагин автоматически подключён."
        )
    }

    private fun parseJsPlugin(fileName: String, content: String): CardinalPlugin {
        fun extractMeta(tag: String): String? {
            val regex = Regex("""(?im)^\s*(?://|/\*|\*)\s*@$tag[:\s]+(.+)$""")
            return regex.find(content)?.groupValues?.getOrNull(1)?.trim()
        }

        val baseName = fileName.substringBeforeLast(".")
        val name = extractMeta("name")?.ifBlank { null } ?: baseName
        val version = extractMeta("version")?.ifBlank { null } ?: "1.0"
        val author = extractMeta("author")?.ifBlank { null } ?: "Пользователь"
        val description = extractMeta("description")?.ifBlank { null }
            ?: "Пользовательский плагин для FunTop"

        return CardinalPlugin(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name,
            version = version,
            author = author,
            description = description,
            category = PluginCategory.CUSTOM,
            origin = PluginOrigin.CUSTOM_JS,
            enabled = true,
            isBuiltIn = false,
            customJsCode = content,
            settingsNote = "Плагин автоматически подключён."
        )
    }

    private fun escapeSingleQuote(input: String): String =
        input.replace("\\", "\\\\").replace("'", "\\'")
}
