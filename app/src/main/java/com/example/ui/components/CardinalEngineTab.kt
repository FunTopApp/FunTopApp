package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.cardinal.CardinalEngineConfig
import com.example.cardinal.CardinalEngineStatus
import com.example.cardinal.StarsAutoDeliveryConfig
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PineEmerald

@Composable
fun CardinalEngineTab(
    config: CardinalEngineConfig,
    status: CardinalEngineStatus,
    onSaveConfig: (CardinalEngineConfig) -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onReloadPlugins: () -> Unit,
    onRaiseLotsNow: () -> Unit,
    onTestTelegram: (token: String, adminIds: String) -> Unit,
    onTestStarsApi: (StarsAutoDeliveryConfig) -> Unit
) {
    var manualKey by remember(config.manualGoldenKey) { mutableStateOf(config.manualGoldenKey) }
    var tgToken by remember(config.tgBotToken) { mutableStateOf(config.tgBotToken) }
    var tgAdmins by remember(config.tgAdminIds) { mutableStateOf(config.tgAdminIds) }
    var starsEnabled by remember(config.starsConfig.enabled) { mutableStateOf(config.starsConfig.enabled) }
    var starsKeywords by remember(config.starsConfig.keywords) { mutableStateOf(config.starsConfig.keywords) }
    var starsApiUrl by remember(config.starsConfig.apiUrl) { mutableStateOf(config.starsConfig.apiUrl) }
    var starsMethod by remember(config.starsConfig.httpMethod) { mutableStateOf(config.starsConfig.httpMethod) }
    var starsAuth by remember(config.starsConfig.authHeader) { mutableStateOf(config.starsConfig.authHeader) }
    var starsBody by remember(config.starsConfig.jsonBodyTemplate) { mutableStateOf(config.starsConfig.jsonBodyTemplate) }
    var starsAsk by remember(config.starsConfig.askForUsername) { mutableStateOf(config.starsConfig.askForUsername) }
    var starsAskReply by remember(config.starsConfig.askReply) { mutableStateOf(config.starsConfig.askReply) }
    var starsSuccessReply by remember(config.starsConfig.successReply) { mutableStateOf(config.starsConfig.successReply) }

    fun currentConfig(): CardinalEngineConfig = config.copy(
        manualGoldenKey = manualKey.trim(),
        tgBotToken = tgToken.trim(),
        tgAdminIds = tgAdmins.trim(),
        starsConfig = StarsAutoDeliveryConfig(
            enabled = starsEnabled,
            keywords = starsKeywords.trim(),
            apiUrl = starsApiUrl.trim(),
            httpMethod = starsMethod.trim().uppercase().ifBlank { "POST" },
            authHeader = starsAuth.trim(),
            jsonBodyTemplate = starsBody.trim(),
            askForUsername = starsAsk,
            askReply = starsAskReply.trim(),
            successReply = starsSuccessReply.trim()
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Python 3.11 Cardinal Status Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                when {
                    status.isRunning -> PineEmerald.copy(alpha = 0.8f)
                    status.lastError.isNotBlank() -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                    else -> FrostCyan.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                if (status.isRunning) PineEmerald.copy(alpha = 0.14f) else Color.Transparent,
                                Color.Transparent
                            )
                        )
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    status.isRunning -> PineEmerald
                                    status.isStarting -> FestiveGold
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                    Text(
                        text = when {
                            status.isRunning -> "Cardinal Python ${status.pythonVersion} работает"
                            status.isStarting -> "Запуск Python ${status.pythonVersion}…"
                            else -> "Cardinal Python ${status.pythonVersion} остановлен"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (status.isStarting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }

                if (status.username.isNotBlank()) {
                    Text(
                        text = "Аккаунт: ${status.username} (ID ${status.userId}) • ${status.balanceText}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = FrostCyan
                    )
                } else {
                    Text(
                        text = if (status.hasGoldenKeyInWebView || manualKey.isNotBlank()) {
                            "golden_key найден — готов к запуску 24/7"
                        } else {
                            "Войдите в FunPay во вкладке браузера (или укажите golden_key ниже)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricPill("Плагины", "${status.loadedPlugins}", Modifier.weight(1f))
                    MetricPill("Хуки", "${status.activeHooks}", Modifier.weight(1f))
                    MetricPill("События", "${status.eventsProcessed}", Modifier.weight(1f))
                    MetricPill("TG Бот", if (status.tgBotActive) "ON" else "OFF", Modifier.weight(1f))
                }

                if (status.lastError.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = status.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveConfig(currentConfig())
                            if (status.isRunning || status.isStarting) onStopEngine() else onStartEngine()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (status.isRunning) MaterialTheme.colorScheme.error else PineEmerald,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cardinal_engine_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (status.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (status.isRunning) "Остановить" else "Запустить 24/7")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRaiseLotsNow,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Поднять лоты", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReloadPlugins,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Перезагрузить .py", maxLines = 1)
                    }
                }
            }
        }

        // 2. Loaded Python Plugins Diagnostics
        if (status.pluginStatuses.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Загруженные .py плагины (${status.pluginStatuses.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = FrostCyan
                    )
                    status.pluginStatuses.forEach { ps ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (ps.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (ps.ok) PineEmerald else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (ps.ok) "${ps.name} v${ps.version}" else "${ps.name}: ${ps.error}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ps.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // 3. Telegram Stars / External Supplier API Auto-Delivery
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, FestiveGold.copy(alpha = if (starsEnabled) 0.8f else 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = FestiveGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Автовыдача Stars / API-вебхук",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Сам вытаскивает @username и количество из заказа/чата и шлёт запрос в ваш HTTPS API поставщика.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = starsEnabled,
                        onCheckedChange = {
                            starsEnabled = it
                            onSaveConfig(currentConfig().copy(starsConfig = currentConfig().starsConfig.copy(enabled = it)))
                        }
                    )
                }

                OutlinedTextField(
                    value = starsKeywords,
                    onValueChange = { starsKeywords = it },
                    label = { Text("Ключевые слова лота") },
                    placeholder = { Text("stars, звезд, звёзд") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = starsApiUrl,
                    onValueChange = { starsApiUrl = it },
                    label = { Text("HTTPS URL API поставщика") },
                    placeholder = { Text("https://api.example.com/stars/send") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = starsMethod == "POST",
                        onClick = { starsMethod = "POST" },
                        label = { Text("POST") }
                    )
                    FilterChip(
                        selected = starsMethod == "GET",
                        onClick = { starsMethod = "GET" },
                        label = { Text("GET") }
                    )
                }
                OutlinedTextField(
                    value = starsAuth,
                    onValueChange = { starsAuth = it },
                    label = { Text("Токен / Заголовок авторизации") },
                    placeholder = { Text("API-токен или X-Api-Key: secret") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = starsBody,
                    onValueChange = { starsBody = it },
                    label = { Text("JSON шаблон запроса") },
                    supportingText = { Text("Плейсхолдеры: {username}, {quantity}, {order_id}, {buyer}, {price}") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Спрашивать @username, если не указан",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = starsAsk, onCheckedChange = { starsAsk = it })
                }
                if (starsAsk) {
                    OutlinedTextField(
                        value = starsAskReply,
                        onValueChange = { starsAskReply = it },
                        label = { Text("Сообщение запроса @username") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = starsSuccessReply,
                    onValueChange = { starsSuccessReply = it },
                    label = { Text("Сообщение после выдачи") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSaveConfig(currentConfig()) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сохранить")
                    }
                    OutlinedButton(
                        onClick = {
                            val cfg = currentConfig()
                            onSaveConfig(cfg)
                            onTestStarsApi(cfg.starsConfig)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Тест API")
                    }
                }
            }
        }

        // 4. Real Telegram Bot Control (pyTelegramBotAPI)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Send, contentDescription = null, tint = FrostCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Telegram-бот управления (telebot)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Настоящий бот на pyTelegramBotAPI: команды /status, /raise, /orders, /plugins и пуши о заказах.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tgToken,
                    onValueChange = { tgToken = it },
                    label = { Text("Bot Token (@BotFather)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tgAdmins,
                    onValueChange = { tgAdmins = it },
                    label = { Text("Ваш Telegram ID (через запятую)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSaveConfig(currentConfig()) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Сохранить")
                    }
                    OutlinedButton(
                        onClick = {
                            val cfg = currentConfig()
                            onSaveConfig(cfg)
                            onTestTelegram(cfg.tgBotToken, cfg.tgAdminIds)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Тест TG")
                    }
                }
            }
        }

        // 5. Optional manual golden_key override
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = FestiveGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "golden_key (автоматически из браузера)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                OutlinedTextField(
                    value = manualKey,
                    onValueChange = { manualKey = it },
                    label = { Text("Переопределить golden_key (необязательно)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveConfig(currentConfig()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сохранить ключ")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = FrostCyan
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
