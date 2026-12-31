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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LiteBotConfigState
import com.example.data.LiteBotTheme
import com.example.data.NicknameEffect

private data class LiteBotSectionDef(
    val id: String,
    val title: String,
    val icon: ImageVector
)

private val LITE_BOT_SECTIONS = listOf(
    LiteBotSectionDef("themes", "Темы", Icons.Rounded.Palette),
    LiteBotSectionDef("lots", "Лоты", Icons.Rounded.Storefront),
    LiteBotSectionDef("finance", "Финансы", Icons.Rounded.AccountBalanceWallet),
    LiteBotSectionDef("profile", "Профиль", Icons.Rounded.Person),
    LiteBotSectionDef("chat", "Чат", Icons.Rounded.ChatBubbleOutline),
    LiteBotSectionDef("replies", "Ответы", Icons.Rounded.Forum),
    LiteBotSectionDef("orders", "Заказы", Icons.Rounded.ReceiptLong),
    LiteBotSectionDef("reports", "Отчёты", Icons.Rounded.Analytics),
    LiteBotSectionDef("info", "Инфо", Icons.Rounded.Info)
)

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
    onSetWithdrawFeePercent: (Double) -> Unit,
    onSetAfkMode: (Boolean, String?) -> Unit,
    onSetReviewChatAutoReply: (Boolean, String?) -> Unit,
    onSetFeatureToggle: (String, Boolean) -> Unit,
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
            // Top Extension Header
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "FunPay Lite Bot",
                            style = MaterialTheme.typography.titleLarge,
                            color = headerTitleColor
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = config.selectedTheme.composeSecondary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, config.selectedTheme.composeSecondary)
                        ) {
                            Text(
                                text = "v1.2",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = config.selectedTheme.composeSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Разделов: ${LITE_BOT_SECTIONS.size} • ${config.selectedTheme.title} • Модулей: ${config.activeFeaturesCount}",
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

            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = config.selectedTheme.composeSecondary
            ) {
                LITE_BOT_SECTIONS.forEachIndexed { index, section ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = section.title,
                                maxLines = 1
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("litebot_tab_${section.id}")
                    )
                }
            }

            val openUrlAndDismiss: (String) -> Unit = { url ->
                onDismiss()
                onNavigateMainUrl(url)
            }

            when (selectedTab) {
                0 -> LiteBotThemesTab(
                    config = config,
                    onSelectTheme = onSelectTheme,
                    onSetSnowfall = onSetSnowfall,
                    onSetNicknameEffect = onSetNicknameEffect,
                    onSetBackgroundDim = onSetBackgroundDim,
                    onPickCustomWallpaper = onPickCustomWallpaper,
                    onClearCustomWallpaper = onClearCustomWallpaper
                )
                1 -> LiteBotLotsTab(
                    config = config,
                    onSetShowRealPrices = onSetShowRealPrices,
                    onSetCommissionPercent = onSetCommissionPercent,
                    onSetUseWillPay = onSetUseWillPay,
                    onSetHighlightOwnLots = onSetHighlightOwnLots,
                    onSetFeatureToggle = onSetFeatureToggle
                )
                2 -> LiteBotFinanceTab(
                    config = config,
                    onSetHideBalance = onSetHideBalance,
                    onSetWithdrawFeePercent = onSetWithdrawFeePercent,
                    onSetFeatureToggle = onSetFeatureToggle,
                    onOpenUrl = openUrlAndDismiss
                )
                3 -> LiteBotProfileTab(
                    config = config,
                    onSetCopyOrderId = onSetCopyOrderId,
                    onSetFeatureToggle = onSetFeatureToggle,
                    onOpenUrl = openUrlAndDismiss
                )
                4 -> LiteBotChatTab(
                    config = config,
                    onSetEmojiBar = onSetEmojiBar,
                    onSetFeatureToggle = onSetFeatureToggle
                )
                5 -> LiteBotRepliesTab(
                    config = config,
                    onSetWelcomeMessage = onSetWelcomeMessage,
                    onSetAfterConfirmReply = onSetAfterConfirmReply,
                    onSetReviewAutoReply = onSetReviewAutoReply,
                    onSetAfkMode = onSetAfkMode,
                    onSetReviewChatAutoReply = onSetReviewChatAutoReply,
                    onShowMessage = onShowMessage
                )
                6 -> LiteBotOrdersTab(
                    config = config,
                    onOpenUrl = openUrlAndDismiss,
                    onSetFeatureToggle = onSetFeatureToggle
                )
                7 -> LiteBotReportsTab(
                    config = config,
                    onScanSales = { openUrlAndDismiss("https://funpay.com/orders/trade") },
                    onScanPurchases = { openUrlAndDismiss("https://funpay.com/orders/") },
                    onClearScannedOrders = onClearScannedOrders,
                    onShowMessage = onShowMessage
                )
                else -> LiteBotInfoTab(config = config)
            }
        }
    }
}

@Composable
private fun LiteBotThemesTab(
    config: LiteBotConfigState,
    onSelectTheme: (LiteBotTheme) -> Unit,
    onSetSnowfall: (Boolean) -> Unit,
    onSetNicknameEffect: (NicknameEffect) -> Unit,
    onSetBackgroundDim: (Int) -> Unit,
    onPickCustomWallpaper: (Uri) -> Unit,
    onClearCustomWallpaper: () -> Unit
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
internal fun ExpandableChatTemplateCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    initialText: String,
    label: String,
    icon: ImageVector? = null,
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
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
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
internal fun LiteBotExtensionSwitch(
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
