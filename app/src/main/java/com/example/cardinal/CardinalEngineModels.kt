package com.example.cardinal

data class StarsAutoDeliveryConfig(
    val enabled: Boolean = false,
    val keywords: String = "stars, звезд, звёзд",
    val apiUrl: String = "",
    val httpMethod: String = "POST",
    val authHeader: String = "",
    val jsonBodyTemplate: String = """{"username":"{username}","quantity":{quantity},"order_id":"{order_id}"}""",
    val askForUsername: Boolean = true,
    val askReply: String = "Спасибо за заказ #{order_id}! Пожалуйста, отправьте ваш @username в Telegram для автоматической выдачи {quantity} звёзд.",
    val successReply: String = "✅ Отправлено {quantity} звёзд на @{username}! Пожалуйста, проверьте и подтвердите заказ #{order_id}."
)

data class CardinalEngineConfig(
    val manualGoldenKey: String = "",
    val tgBotToken: String = "",
    val tgAdminIds: String = "",
    val pollIntervalSec: Int = 5,
    val starsConfig: StarsAutoDeliveryConfig = StarsAutoDeliveryConfig()
)

data class CardinalPythonPluginStatus(
    val id: String,
    val name: String,
    val version: String,
    val ok: Boolean,
    val error: String = ""
)

data class CardinalEngineStatus(
    val available: Boolean = true,
    val isRunning: Boolean = false,
    val isStarting: Boolean = false,
    val pythonVersion: String = "3.11",
    val username: String = "",
    val userId: Int = 0,
    val balanceText: String = "",
    val activeSales: Int = 0,
    val activePurchases: Int = 0,
    val loadedPlugins: Int = 0,
    val pluginErrors: Int = 0,
    val activeHooks: Int = 0,
    val eventsProcessed: Int = 0,
    val tgBotActive: Boolean = false,
    val hasGoldenKeyInWebView: Boolean = false,
    val lastError: String = "",
    val lastSyncMs: Long = 0L,
    val pluginStatuses: List<CardinalPythonPluginStatus> = emptyList()
)
