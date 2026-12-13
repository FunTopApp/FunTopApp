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
        val hasMsgHook = content.contains("BIND_TO_NEW_MESSAGE", ignoreCase = true) ||
            content.contains("new_message", ignoreCase = true)

        val autoActions = mutableListOf<String>()
        if (extractedRules.isNotEmpty()) {
            autoActions += "команд/ответов: ${extractedRules.size}"
        }
        if (hasRaise) {
            autoActions += "автоподнятие"
        }
        if (hasOrderHook) {
            autoActions += "хук заказов"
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
            if (hasRaise) {
                append("  if (window.__funTopRunAutoRaiseNow) { window.__funTopRunAutoRaiseNow(false); }\n")
            }
            if (extractedRules.isNotEmpty()) {
                append("  Cardinal.onChatMessage(function(msg) {\n")
                append("    if (msg.isOwn || !msg.text) return;\n")
                append("    var lower = msg.text.toLowerCase();\n")
                extractedRules.forEach { rule ->
                    val trig = escapeSingleQuote(rule.trigger.lowercase())
                    val rep = escapeSingleQuote(rule.reply)
                    append("    if (lower.indexOf('$trig') !== -1) {\n")
                    append("      var key = 'funtop_py_' + window.location.pathname + '_${trig.hashCode()}';\n")
                    append("      if (!sessionStorage.getItem(key)) {\n")
                    append("        sessionStorage.setItem(key, '1');\n")
                    append("        Cardinal.sendMessage('$rep'.replace(/\\{username\\}/g, msg.author || 'друг'));\n")
                    append("        Cardinal.log('$escapedName', 'Автоответ на «$trig»', 'SUCCESS');\n")
                    append("      }\n")
                    append("      return;\n")
                    append("    }\n")
                }
                append("  });\n")
            }
            append("}\n")
        }

        val note = if (autoActions.isNotEmpty()) {
            "Автоматически подключено: ${autoActions.joinToString(", ")}."
        } else {
            "Плагин подключён к движку FunTop."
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

        // Pattern 2: if "trigger" in ... followed within 220 chars by send_message(..., "reply")
        val ifReplyRegex = Regex(
            """(?s)if\s+["']([^"'\n]{2,50})["']\s+in\s+[^\n:]{1,80}:.{0,220}?send_message\([^,\n]+,\s*[fFrR]?["']([^"'\n]{2,300})["']"""
        )
        ifReplyRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1].trim()
            val value = match.groupValues[2].trim()
            if (key.isNotBlank() && value.isNotBlank()) {
                found.putIfAbsent(key, value)
            }
        }

        // Pattern 3: if ... == "!cmd" followed by send_message(..., "reply")
        val eqReplyRegex = Regex(
            """(?s)==\s*["']([^"'\n]{2,50})["']\s*:.{0,220}?send_message\([^,\n]+,\s*[fFrR]?["']([^"'\n]{2,300})["']"""
        )
        eqReplyRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1].trim()
            val value = match.groupValues[2].trim()
            if (key.isNotBlank() && value.isNotBlank()) {
                found.putIfAbsent(key, value)
            }
        }

        return found.entries.take(15).map { (trigger, reply) ->
            AutoResponseRule(trigger = trigger, reply = reply)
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
