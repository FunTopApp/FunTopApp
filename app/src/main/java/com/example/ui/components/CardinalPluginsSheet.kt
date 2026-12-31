package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cardinal.CardinalEngineConfig
import com.example.cardinal.CardinalEngineStatus
import com.example.cardinal.StarsAutoDeliveryConfig
import com.example.data.CardinalConfigState
import com.example.data.CardinalPlugin
import com.example.data.CardinalPluginParser
import com.example.data.CardinalPluginsRepository
import com.example.data.ParsedCardinalBundle
import com.example.data.PluginCategory
import com.example.data.PluginLogEntry
import com.example.data.PluginOrigin
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PineEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardinalPluginsSheet(
    config: CardinalConfigState,
    engineConfig: CardinalEngineConfig,
    engineStatus: CardinalEngineStatus,
    onSaveEngineConfig: (CardinalEngineConfig) -> Unit,
    onStartEngine: () -> Unit,
    onStopEngine: () -> Unit,
    onReloadPythonPlugins: () -> Unit,
    onRaiseLotsViaEngine: () -> Unit,
    onTestTelegramBot: (String, String) -> Unit,
    onTestStarsApi: (StarsAutoDeliveryConfig) -> Unit,
    hasNotificationPermission: Boolean,
    androidPushError: String?,
    onTestAndroidPush: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismiss: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onUpdateInterval: (String, Int) -> Unit,
    onTriggerAutoRaiseNow: () -> Unit,
    onAddAutoResponse: (String, String) -> Unit,
    onRemoveAutoResponse: (String) -> Unit,
    onAddAutoDelivery: (String, String) -> Unit,
    onRemoveAutoDelivery: (String) -> Unit,
    onAddChatMacro: (String, String) -> Unit,
    onRemoveChatMacro: (String) -> Unit,
    onSetCommissionPercent: (Double) -> Unit,
    onImportPluginBundle: (ParsedCardinalBundle) -> Unit,
    onDeleteCustomPlugin: (String) -> Unit,
    onClearLogs: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var configuringPluginId by remember { mutableStateOf<String?>(null) }

    val configuringPlugin = remember(config.plugins, configuringPluginId) {
        config.plugins.firstOrNull { it.id == configuringPluginId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF3D0A10),
                                Color(0xFF101D30)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.dp, FestiveGold),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Плагины Cardinal",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFF9800).copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color(0xFFFFA726)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.testTag("cardinal_beta_badge")
                        ) {
                            Text(
                                text = "BETA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color(0xFFFFB74D),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Python ${engineStatus.pythonVersion} • Активно: ${config.activeCount} из ${config.plugins.size} • FunTop v1.2",
                        style = MaterialTheme.typography.labelMedium,
                        color = FrostCyan
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cardinal_plugins_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = Color.White
                    )
                }
            }

            // Tabs
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = FrostCyan
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Движок", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Плагины", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Логи", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Добавить", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> CardinalEngineTab(
                    config = engineConfig,
                    status = engineStatus,
                    onSaveConfig = onSaveEngineConfig,
                    onStartEngine = onStartEngine,
                    onStopEngine = onStopEngine,
                    onReloadPlugins = onReloadPythonPlugins,
                    onRaiseLotsNow = onRaiseLotsViaEngine,
                    onTestTelegram = onTestTelegramBot,
                    onTestStarsApi = onTestStarsApi
                )
                1 -> PluginsListTab(
                    plugins = config.plugins,
                    androidPushError = androidPushError,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onTogglePlugin = onTogglePlugin,
                    onOpenSettings = { configuringPluginId = it.id },
                    onDeleteCustom = onDeleteCustomPlugin
                )
                2 -> CardinalConsoleTab(
                    logs = config.logs,
                    onClearLogs = onClearLogs
                )
                else -> AddCardinalPluginTab(
                    onBundleImported = { bundle ->
                        onImportPluginBundle(bundle)
                        val rulesCount = bundle.extractedRules.size
                        val msg = if (rulesCount > 0) {
                            "Плагин «${bundle.plugin.name}» загружен в Python 3.11 (+$rulesCount правил)"
                        } else {
                            "Плагин «${bundle.plugin.name}» загружен в Cardinal Python 3.11"
                        }
                        onShowMessage(msg)
                        selectedTab = 1
                    },
                    onShowError = onShowMessage
                )
            }
        }
    }

    if (configuringPlugin != null) {
        CardinalPluginConfigDialog(
            plugin = configuringPlugin,
            config = config,
            hasNotificationPermission = hasNotificationPermission,
            androidPushError = androidPushError,
            onRequestAndroidPushEnable = {
                onTogglePlugin(CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM, true)
            },
            onTestAndroidPush = onTestAndroidPush,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onDismiss = { configuringPluginId = null },
            onUpdateInterval = onUpdateInterval,
            onTriggerAutoRaiseNow = onTriggerAutoRaiseNow,
            onAddAutoResponse = onAddAutoResponse,
            onRemoveAutoResponse = onRemoveAutoResponse,
            onAddAutoDelivery = onAddAutoDelivery,
            onRemoveAutoDelivery = onRemoveAutoDelivery,
            onAddChatMacro = onAddChatMacro,
            onRemoveChatMacro = onRemoveChatMacro,
            onSetCommissionPercent = onSetCommissionPercent,
            onDeleteCustomPlugin = onDeleteCustomPlugin
        )
    }
}

@Composable
private fun PluginsListTab(
    plugins: List<CardinalPlugin>,
    androidPushError: String?,
    onOpenNotificationSettings: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onOpenSettings: (CardinalPlugin) -> Unit,
    onDeleteCustom: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PluginCategory.ALL) }

    val filtered = remember(plugins, searchQuery, selectedCategory) {
        plugins.filter { p ->
            val matchesCat = selectedCategory == PluginCategory.ALL || p.category == selectedCategory
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                p.name.contains(q, ignoreCase = true) ||
                p.description.contains(q, ignoreCase = true) ||
                p.author.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Поиск плагина…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PluginCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filtered, key = { it.id }) { plugin ->
                val isPushPlugin = plugin.id == CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM
                CardinalPluginCard(
                    plugin = plugin,
                    errorText = if (isPushPlugin) androidPushError else null,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onToggle = { enabled -> onTogglePlugin(plugin.id, enabled) },
                    onConfigure = { onOpenSettings(plugin) },
                    onDelete = { onDeleteCustom(plugin.id) }
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFF9800).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFFFFA726).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cardinal_beta_local_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFF9800).copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color(0xFFFFA726))
                        ) {
                            Text(
                                text = "BETA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color(0xFFFFB74D),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "Встроенный CPython 3.11 Cardinal работает прямо на вашем телефоне (включая фоновый режим 24/7, автовыдачу Stars/API и TG-бота).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFE0B2)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardinalPluginCard(
    plugin: CardinalPlugin,
    errorText: String?,
    onOpenNotificationSettings: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onConfigure: () -> Unit,
    onDelete: () -> Unit
) {
    val isPushPlugin = plugin.id == CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM
    val hasError = !errorText.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                hasError -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                plugin.enabled -> FrostCyan.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onConfigure)
            .testTag("cardinal_plugin_card_${plugin.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                hasError -> MaterialTheme.colorScheme.error
                                plugin.enabled -> PineEmerald
                                else -> MaterialTheme.colorScheme.outline
                            }
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = plugin.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (plugin.origin == PluginOrigin.CARDINAL_CORE) {
                        FrostCyan.copy(alpha = 0.16f)
                    } else {
                        FestiveGold.copy(alpha = 0.18f)
                    }
                ) {
                    Text(
                        text = "${plugin.origin.badge} v${plugin.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (plugin.origin == PluginOrigin.CARDINAL_CORE) FrostCyan else FestiveGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = plugin.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Plashka (Banner) for Permission Error
            if (hasError) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("android_push_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = errorText.orEmpty(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("android_push_error_text")
                            )
                            Text(
                                text = "Разрешите уведомления в настройках телефона",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("android_push_open_settings_button")
                        ) {
                            Text("Настройки", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (plugin.actionCount > 0) "Срабатываний: ${plugin.actionCount}" else plugin.author,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                if (!plugin.isBuiltIn) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить плагин",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onConfigure,
                    modifier = Modifier.testTag("cardinal_plugin_config_${plugin.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Настроить")
                }

                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = plugin.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("cardinal_plugin_switch_${plugin.id}")
                )
            }
        }
    }
}

@Composable
private fun CardinalConsoleTab(
    logs: List<PluginLogEntry>,
    onClearLogs: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Журнал событий Cardinal",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onClearLogs) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Очистить")
            }
        }
        HorizontalDivider()

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Консоль пуста. Включите нужные плагины и откройте FunPay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(logs, key = { it.id }) { entry ->
                    val levelColor = when (entry.level.uppercase()) {
                        "SUCCESS" -> PineEmerald
                        "ERROR", "WARN" -> MaterialTheme.colorScheme.error
                        else -> FrostCyan
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatter.format(Date(entry.timestamp)),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "[${entry.level}]",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = levelColor
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = entry.pluginName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FestiveGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCardinalPluginTab(
    onBundleImported: (ParsedCardinalBundle) -> Unit,
    onShowError: (String) -> Unit
) {
    val context = LocalContext.current

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val fileName = run {
                var resolved = "plugin.py"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) {
                        resolved = cursor.getString(idx) ?: resolved
                    }
                }
                resolved
            }
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Не удалось прочитать файл")
            val parsed = CardinalPluginParser.parseImportedBundle(fileName, content)
            onBundleImported(parsed)
        }.onFailure { err ->
            onShowError("Ошибка импорта: ${err.localizedMessage ?: "неизвестный формат"}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Авто-установка плагина Cardinal",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostCyan
                )
                Text(
                    text = "Выберите файл .py, .js или .json — FunTop сам извлечёт команды, автоответы и хуки и автоматически встроит их в работу без отображения кода.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cardinal_import_plugin_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выбрать файл (.py / .js / .json)")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Внутрь приложения встроен настоящий Python 3.11 (Chaquopy) с requests, BeautifulSoup4, pyTelegramBotAPI, PyYAML, python-dotenv и совместимым ядром FunPayAPI + Cardinal. Загружаемые .py-плагины сохраняются в память и выполняются напрямую в Python с полными хуками (BIND_TO_PRE_INIT, BIND_TO_NEW_ORDER, BIND_TO_NEW_MESSAGE, BIND_TO_ORDER_STATUS_CHANGED).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}
