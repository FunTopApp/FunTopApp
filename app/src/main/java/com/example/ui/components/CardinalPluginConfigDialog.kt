package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CardinalConfigState
import com.example.data.CardinalPlugin
import com.example.data.CardinalPluginsRepository
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.PineEmerald
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardinalPluginConfigDialog(
    plugin: CardinalPlugin,
    config: CardinalConfigState,
    hasNotificationPermission: Boolean,
    androidPushError: String?,
    onRequestAndroidPushEnable: () -> Unit,
    onTestAndroidPush: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismiss: () -> Unit,
    onUpdateInterval: (String, Int) -> Unit,
    onTriggerAutoRaiseNow: () -> Unit,
    onAddAutoResponse: (String, String) -> Unit,
    onRemoveAutoResponse: (String) -> Unit,
    onAddAutoDelivery: (String, String) -> Unit,
    onRemoveAutoDelivery: (String) -> Unit,
    onAddChatMacro: (String, String) -> Unit,
    onRemoveChatMacro: (String) -> Unit,
    onSetCommissionPercent: (Double) -> Unit,
    onDeleteCustomPlugin: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column {
                Text(
                    text = plugin.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${plugin.origin.badge} • v${plugin.version}",
                    style = MaterialTheme.typography.labelMedium,
                    color = FrostCyan
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = plugin.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (plugin.id) {
                    CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "По умолчанию выключен. При включении запрашивает разрешение на уведомления Android и пересылает сообщения, заказы и продажи FunPay прямо на телефон.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        if (!androidPushError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = androidPushError,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        if (plugin.enabled && hasNotificationPermission) {
                            Button(
                                onClick = onTestAndroidPush,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Проверить уведомление")
                            }
                        } else {
                            Button(
                                onClick = onRequestAndroidPushEnable,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Включить и выдать разрешение")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Настройки уведомлений Android")
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_AUTO_RAISE -> {
                        Text(
                            text = "Интервал автоподнятия:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        val intervals = listOf(
                            3600 to "1 час",
                            7200 to "2 часа",
                            14400 to "4 часа"
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            intervals.forEach { (sec, label) ->
                                FilterChip(
                                    selected = plugin.intervalSeconds == sec,
                                    onClick = { onUpdateInterval(plugin.id, sec) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Button(
                            onClick = onTriggerAutoRaiseNow,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Поднять лоты сейчас")
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_ALWAYS_ONLINE -> {
                        Text(
                            text = "Частота поддержания статуса Онлайн:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        val intervals = listOf(
                            30 to "30 сек",
                            60 to "60 сек",
                            120 to "120 сек"
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            intervals.forEach { (sec, label) ->
                                FilterChip(
                                    selected = plugin.intervalSeconds == sec,
                                    onClick = { onUpdateInterval(plugin.id, sec) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_AUTO_RESPONSE -> {
                        var triggerInput by remember { mutableStateOf("") }
                        var replyInput by remember { mutableStateOf("") }

                        OutlinedTextField(
                            value = triggerInput,
                            onValueChange = { triggerInput = it },
                            label = { Text("Триггер / команда (напр. !прайс)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = replyInput,
                            onValueChange = { replyInput = it },
                            label = { Text("Ответ ({username} = имя покупателя)") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (triggerInput.isNotBlank() && replyInput.isNotBlank()) {
                                    onAddAutoResponse(triggerInput, replyInput)
                                    triggerInput = ""
                                    replyInput = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Добавить правило")
                        }

                        HorizontalDivider()
                        config.autoResponseRules.forEach { rule ->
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
                                            text = rule.trigger,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = FestiveGold
                                        )
                                        Text(
                                            text = rule.reply,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRemoveAutoResponse(rule.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                                    }
                                }
                            }
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_AUTO_DELIVERY -> {
                        var keywordInput by remember { mutableStateOf("") }
                        var itemsInput by remember { mutableStateOf("") }

                        OutlinedTextField(
                            value = keywordInput,
                            onValueChange = { keywordInput = it },
                            label = { Text("Название / ключ лота (напр. Robux 100)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = itemsInput,
                            onValueChange = { itemsInput = it },
                            label = { Text("Товары (каждая строка = 1 выдача)") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (keywordInput.isNotBlank() && itemsInput.isNotBlank()) {
                                    onAddAutoDelivery(keywordInput, itemsInput)
                                    keywordInput = ""
                                    itemsInput = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Добавить в автовыдачу")
                        }

                        HorizontalDivider()
                        if (config.autoDeliveryLots.isEmpty()) {
                            Text(
                                text = "Пока нет загруженных товаров для выдачи.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            config.autoDeliveryLots.forEach { lot ->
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
                                                text = lot.lotKeyword,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Остаток в базе: ${lot.items.size} шт.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (lot.items.isNotEmpty()) PineEmerald else MaterialTheme.colorScheme.error
                                            )
                                        }
                                        IconButton(onClick = { onRemoveAutoDelivery(lot.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_CHAT_MACROS -> {
                        var labelInput by remember { mutableStateOf("") }
                        var msgInput by remember { mutableStateOf("") }

                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it },
                            label = { Text("Текст на кнопке (напр. Бонус 🎁)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = msgInput,
                            onValueChange = { msgInput = it },
                            label = { Text("Шаблон сообщения") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (labelInput.isNotBlank() && msgInput.isNotBlank()) {
                                    onAddChatMacro(labelInput, msgInput)
                                    labelInput = ""
                                    msgInput = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Добавить быструю фразу")
                        }

                        HorizontalDivider()
                        config.chatMacros.forEach { macro ->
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
                                            text = macro.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = FrostCyan
                                        )
                                        Text(
                                            text = macro.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRemoveChatMacro(macro.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить")
                                    }
                                }
                            }
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_PROFIT_CALC -> {
                        var amountInput by remember { mutableStateOf("1000") }
                        val feePresets = listOf(5.0, 9.0, 12.0, 15.0)
                        Text(
                            text = "Комиссия категории (%):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            feePresets.forEach { pct ->
                                FilterChip(
                                    selected = config.commissionPercent == pct,
                                    onClick = { onSetCommissionPercent(pct) },
                                    label = { Text("${pct.toInt()}%") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            label = { Text("Сумма (₽)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val amount = amountInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val fee = config.commissionPercent
                        val buyerPays = amount * (1.0 + fee / 100.0)
                        val netIncome = amount * (1.0 - fee / 100.0)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Покупатель заплатит: %.2f ₽", buyerPays),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FrostCyan
                                )
                                Text(
                                    text = String.format(Locale.US, "Чистыми с %s ₽: %.2f ₽", amountInput.ifBlank { "0" }, netIncome),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PineEmerald
                                )
                            }
                        }
                    }

                    CardinalPluginsRepository.PLUGIN_ORDER_GUARD -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Фильтр автоматически проверяет входящие сообщения на странице чата и подсвечивает внешние ссылки и подозрительные слова.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    else -> {
                        if (plugin.settingsNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = plugin.settingsNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FestiveGold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Плагин автоматически встроен в FunTop и работает на страницах FunPay без ручной настройки кода.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDeleteCustomPlugin(plugin.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Удалить плагин")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Готово")
            }
        }
    )
}
