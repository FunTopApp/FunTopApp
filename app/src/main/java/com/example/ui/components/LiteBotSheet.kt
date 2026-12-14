package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LiteBotConfigState
import com.example.data.LiteBotRepository
import com.example.data.LiteBotTheme
import com.example.data.NicknameEffect
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.PineEmerald
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiteBotSheet(
    config: LiteBotConfigState,
    onDismiss: () -> Unit,
    onSelectTheme: (LiteBotTheme) -> Unit,
    onSetSnowfall: (Boolean) -> Unit,
    onSetHideBalance: (Boolean) -> Unit,
    onSetHighlightOwnLots: (Boolean) -> Unit,
    onSetShowRealPrices: (Boolean) -> Unit,
    onSetCopyOrderId: (Boolean) -> Unit,
    onSetEmojiBar: (Boolean) -> Unit,
    onSetWelcomeMessage: (Boolean, String?) -> Unit,
    onSetAfterConfirmReply: (Boolean, String?) -> Unit,
    onSetReviewAutoReply: (Boolean, String?) -> Unit,
    onSetCommissionPercent: (Double) -> Unit,
    onSetNicknameEffect: (NicknameEffect) -> Unit,
    onSetBackgroundDim: (Int) -> Unit,
    onSetUseWillPay: (Boolean) -> Unit,
    onPickCustomWallpaper: (Uri) -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onNavigateMainUrl: (String) -> Unit,
    onClearScannedOrders: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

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
            // Browser Extension Top Window Header
            val headerGradient = if (config.selectedTheme.isLight) {
                listOf(Color(0xFFEFF6FF), Color(0xFFDBEAFE))
            } else {
                listOf(config.selectedTheme.composeSurface, config.selectedTheme.composeBg)
            }
            val headerTitleColor = if (config.selectedTheme.isLight) Color(0xFF0F172A) else Color.White

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(headerGradient))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = config.selectedTheme.composePrimary,
                    border = BorderStroke(1.dp, config.selectedTheme.composeSecondary),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FunPay Lite Bot",
                        style = MaterialTheme.typography.titleLarge,
                        color = headerTitleColor
                    )
                    Text(
                        text = "v1.1 • Тема: ${config.selectedTheme.title} • Модулей: ${config.activeFeaturesCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = config.selectedTheme.composeSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("litebot_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = headerTitleColor
                    )
                }
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = config.selectedTheme.composeSecondary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Темы") },
                    icon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Чат") },
                    icon = { Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Отчёты") },
                    icon = { Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> LiteBotThemesTab(
                    config = config,
                    onSelectTheme = onSelectTheme,
                    onSetSnowfall = onSetSnowfall,
                    onSetNicknameEffect = onSetNicknameEffect,
                    onSetBackgroundDim = onSetBackgroundDim,
                    onPickCustomWallpaper = onPickCustomWallpaper,
                    onClearCustomWallpaper = onClearCustomWallpaper,
                    onSetShowRealPrices = onSetShowRealPrices,
                    onSetCommissionPercent = onSetCommissionPercent,
                    onSetHighlightOwnLots = onSetHighlightOwnLots,
                    onSetHideBalance = onSetHideBalance,
                    onSetCopyOrderId = onSetCopyOrderId,
                    onSetUseWillPay = onSetUseWillPay
                )
                1 -> LiteBotChatTab(
                    config = config,
                    onSetEmojiBar = onSetEmojiBar,
                    onSetWelcomeMessage = onSetWelcomeMessage,
                    onSetAfterConfirmReply = onSetAfterConfirmReply,
                    onSetReviewAutoReply = onSetReviewAutoReply,
                    onShowMessage = onShowMessage
                )
                else -> LiteBotStatsTab(
                    config = config,
                    onScanSales = {
                        onDismiss()
                        onNavigateMainUrl("https://funpay.com/orders/trade")
                    },
                    onScanPurchases = {
                        onDismiss()
                        onNavigateMainUrl("https://funpay.com/orders/")
                    },
                    onClearScannedOrders = onClearScannedOrders,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiteBotThemesTab(
    config: LiteBotConfigState,
    onSelectTheme: (LiteBotTheme) -> Unit,
    onSetSnowfall: (Boolean) -> Unit,
    onSetNicknameEffect: (NicknameEffect) -> Unit,
    onSetBackgroundDim: (Int) -> Unit,
    onPickCustomWallpaper: (Uri) -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onSetShowRealPrices: (Boolean) -> Unit,
    onSetCommissionPercent: (Double) -> Unit,
    onSetHighlightOwnLots: (Boolean) -> Unit,
    onSetHideBalance: (Boolean) -> Unit,
    onSetCopyOrderId: (Boolean) -> Unit,
    onSetUseWillPay: (Boolean) -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickCustomWallpaper(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Темы оформления Lite Bot",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Firewatch, Red Moon, Новогодняя, Cyber Frost — с атмосферным фоном и эффектом жидкого стекла.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 2-column Visual Theme Gallery
        val rows = remember { LiteBotTheme.entries.chunked(2) }
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { theme ->
                    LiteBotVisualThemeCard(
                        theme = theme,
                        selected = config.selectedTheme == theme,
                        onClick = { onSelectTheme(theme) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        HorizontalDivider()

        // Custom Wallpaper Card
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
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = config.selectedTheme.composeSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Свой фон для FunPay",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (config.customBackgroundDataUri.isNotBlank()) {
                                "Установлена своя картинка с эффектом жидкого стекла"
                            } else {
                                "Поставьте любую картинку из галереи как обои сайта"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (config.customBackgroundDataUri.isNotBlank()) "Заменить фото" else "Выбрать фото")
                    }
                    if (config.customBackgroundDataUri.isNotBlank()) {
                        OutlinedButton(onClick = onClearCustomWallpaper) {
                            Text("Убрать")
                        }
                    }
                }
                AnimatedVisibility(visible = config.customBackgroundDataUri.isNotBlank()) {
                    Column {
                        Text(
                            text = "Затемнение фона: ${config.backgroundDimPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = config.backgroundDimPercent.toFloat(),
                            onValueChange = { onSetBackgroundDim(it.toInt()) },
                            valueRange = 10f..85f
                        )
                    }
                }
            }
        }

        // Nickname Gradient Effect (Signature Lite Bot feature)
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = config.selectedTheme.composeSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Стиль и подсветка никнейма",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NicknameEffect.entries.forEach { effect ->
                        FilterChip(
                            selected = config.nicknameEffect == effect,
                            onClick = { onSetNicknameEffect(effect) },
                            label = { Text(effect.label) }
                        )
                    }
                }
            }
        }

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.AcUnit,
            title = "Новогодний снегопад",
            subtitle = "Плавный падающий снег поверх интерфейса",
            checked = config.snowfallEnabled,
            onCheckedChange = onSetSnowfall
        )

        HorizontalDivider()

        Text(
            text = "Оформление лотов и интерфейса",
            style = MaterialTheme.typography.titleMedium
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
            icon = Icons.Rounded.SwapHoriz,
            title = "Использование функции «Заплачу»",
            subtitle = "Вводите сумму, которую хотите заплатить — нужное количество подставится автоматически",
            checked = config.useWillPayEnabled,
            onCheckedChange = onSetUseWillPay,
            switchTestTag = "litebot_will_pay_switch"
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.Highlight,
            title = "Подсветка своих лотов",
            subtitle = "Выделяет ваши предложения рамкой и меткой «Ваш лот»",
            checked = config.highlightOwnLots,
            onCheckedChange = onSetHighlightOwnLots
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.VisibilityOff,
            title = "Скрытие баланса (Стример)",
            subtitle = "Размывает баланс на сайте (нажатие временно открывает)",
            checked = config.hideBalance,
            onCheckedChange = onSetHideBalance
        )

        LiteBotExtensionSwitch(
            icon = Icons.Rounded.ContentCopy,
            title = "Копировать #ID заказа в 1 клик",
            subtitle = "Удобная кнопка копирования номера заказа в продажах и покупках",
            checked = config.copyOrderIdButton,
            onCheckedChange = onSetCopyOrderId
        )
    }
}

@Composable
private fun LiteBotVisualThemeCard(
    theme: LiteBotTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) theme.composeSecondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("litebot_theme_${theme.id}")
    ) {
        Column {
            // Scenic miniature Canvas preview matching the actual theme art
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    when (theme) {
                        LiteBotTheme.FIREWATCH -> {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1E0E2F), Color(0xFFD4503B), Color(0xFFFCD17A))
                                )
                            )
                            drawCircle(
                                color = Color(0xFFFFF3C4),
                                radius = h * 0.16f,
                                center = Offset(w * 0.52f, h * 0.48f)
                            )
                            val ridge = Path().apply {
                                moveTo(0f, h * 0.68f)
                                lineTo(w * 0.3f, h * 0.50f)
                                lineTo(w * 0.6f, h * 0.64f)
                                lineTo(w * 0.85f, h * 0.46f)
                                lineTo(w, h * 0.62f)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            drawPath(ridge, Color(0xFF321126))
                        }
                        LiteBotTheme.RED_MOON -> {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF090307), Color(0xFF3F0B18), Color(0xFF1A050C))
                                )
                            )
                            drawCircle(
                                color = Color(0xFFEF4444).copy(alpha = 0.25f),
                                radius = h * 0.36f,
                                center = Offset(w * 0.5f, h * 0.42f)
                            )
                            drawCircle(
                                color = Color(0xFFDC2626),
                                radius = h * 0.22f,
                                center = Offset(w * 0.5f, h * 0.42f)
                            )
                            val ridge = Path().apply {
                                moveTo(0f, h * 0.72f)
                                lineTo(w * 0.28f, h * 0.56f)
                                lineTo(w * 0.58f, h * 0.70f)
                                lineTo(w * 0.84f, h * 0.54f)
                                lineTo(w, h * 0.68f)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            drawPath(ridge, Color(0xFF120408))
                        }
                        LiteBotTheme.NEW_YEAR -> {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF050B16), Color(0xFF0F2540), Color(0xFF1A3A5C))
                                )
                            )
                            drawCircle(Color(0xFFBAE6FD), radius = 2.5f, center = Offset(w * 0.2f, h * 0.25f))
                            drawCircle(Color(0xFFFDE68A), radius = 2.2f, center = Offset(w * 0.7f, h * 0.22f))
                            drawCircle(Color(0xFFFFFFFF), radius = 2.8f, center = Offset(w * 0.45f, h * 0.42f))
                            drawCircle(Color(0xFFE0F2FE), radius = 2.0f, center = Offset(w * 0.85f, h * 0.48f))
                            val ridge = Path().apply {
                                moveTo(0f, h * 0.74f)
                                lineTo(w * 0.35f, h * 0.54f)
                                lineTo(w * 0.7f, h * 0.68f)
                                lineTo(w, h * 0.52f)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            drawPath(ridge, Color(0xFF081424))
                        }
                        LiteBotTheme.CYBER_FROST -> {
                            drawRect(
                                Brush.linearGradient(
                                    listOf(Color(0xFF040B14), Color(0xFF0A243D), Color(0xFF18143B))
                                )
                            )
                            drawCircle(
                                color = Color(0xFF22D3EE).copy(alpha = 0.24f),
                                radius = h * 0.42f,
                                center = Offset(w * 0.5f, h * 0.48f)
                            )
                        }
                        LiteBotTheme.DARK -> {
                            drawRect(Color(0xFF11141A))
                            drawRect(
                                color = Color(0xFF1D232E),
                                topLeft = Offset(w * 0.1f, h * 0.22f),
                                size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.56f)
                            )
                        }
                        LiteBotTheme.LIGHT -> {
                            drawRect(Color(0xFFF3F6FA))
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(w * 0.1f, h * 0.22f),
                                size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.56f)
                            )
                            drawRect(
                                color = Color(0xFF2563EB),
                                topLeft = Offset(w * 0.1f, h * 0.22f),
                                size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.12f)
                            )
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Активна",
                        tint = theme.composeSecondary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = theme.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = theme.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiteBotChatTab(
    config: LiteBotConfigState,
    onSetEmojiBar: (Boolean) -> Unit,
    onSetWelcomeMessage: (Boolean, String?) -> Unit,
    onSetAfterConfirmReply: (Boolean, String?) -> Unit,
    onSetReviewAutoReply: (Boolean, String?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiteBotExtensionSwitch(
            icon = Icons.Rounded.AutoAwesome,
            title = "Панель эмодзи в чате",
            subtitle = "Добавляет быстрые смайлы над строкой ввода сообщения",
            checked = config.emojiBarEnabled,
            onCheckedChange = onSetEmojiBar
        )

        ExpandableChatTemplateCard(
            title = "Приветствие новым покупателям",
            subtitle = "Отправляется автоматически в новом диалоге",
            enabled = config.welcomeMessageEnabled,
            initialText = config.welcomeMessageText,
            label = "Текст приветствия",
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
            onToggle = { onSetAfterConfirmReply(it, null) },
            onSaveText = { newText ->
                onSetAfterConfirmReply(config.afterConfirmReplyEnabled, newText)
                onShowMessage("Текст автоответа сохранён")
            }
        )

        ExpandableChatTemplateCard(
            title = "Шаблон ответа на отзыв",
            subtitle = "Автоматически подставляется в поле ответа на отзыв",
            enabled = config.reviewAutoReplyEnabled,
            initialText = config.reviewAutoReplyText,
            label = "Ответ на отзыв",
            onToggle = { onSetReviewAutoReply(it, null) },
            onSaveText = { newText ->
                onSetReviewAutoReply(config.reviewAutoReplyEnabled, newText)
                onShowMessage("Шаблон отзыва сохранён")
            }
        )
    }
}

@Composable
private fun ExpandableChatTemplateCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    initialText: String,
    label: String,
    onToggle: (Boolean) -> Unit,
    onSaveText: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember(initialText) { mutableStateOf(initialText) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Редактировать")
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text(label) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveText(draft)
                            expanded = false
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Сохранить")
                    }
                }
            }
        }
    }
}

@Composable
private fun LiteBotStatsTab(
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

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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

            if (config.scannedOrders.isNotEmpty()) {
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

        HorizontalDivider()

        if (config.scannedOrders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Нажмите «Собрать продажи» или откройте заказы — Lite Bot автоматически построит статистику и подготовит отчёт для Excel.",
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
}

@Composable
private fun LiteBotExtensionSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
            )
        }
    }
}
