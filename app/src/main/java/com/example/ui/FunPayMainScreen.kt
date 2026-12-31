package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CardinalPluginsRepository
import com.example.data.MiniBrowserMode
import com.example.data.UrlUtils
import com.example.notifications.FunPayNotificationHelper
import com.example.ui.components.CardinalJsEngine
import com.example.ui.components.CardinalPluginsSheet
import com.example.ui.components.DiscordMiniBrowserOverlay
import com.example.ui.components.FunTopJsBridge
import com.example.ui.components.LinkActionBottomSheet
import com.example.ui.components.LiteBotJsEngine
import com.example.ui.components.LiteBotSheet
import com.example.ui.components.NewYearSnowfallOverlay
import com.example.ui.components.WebViewCallbacks
import com.example.ui.components.applyDesktopModeIfNeeded
import com.example.ui.components.applyFunTopThemeCss
import com.example.ui.components.createConfiguredWebView
import kotlinx.coroutines.launch

@Composable
fun FunPayMainScreen(
    viewModel: FunPayViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val defaultMobileUa = remember(context) { WebSettings.getDefaultUserAgent(context) }

    var mainWebView by remember { mutableStateOf<WebView?>(null) }
    val miniWebViewPool = remember { mutableStateMapOf<String, WebView>() }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var longPressLinkUrl by remember { mutableStateOf<String?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(FunPayNotificationHelper.hasPermission(context))
    }
    var pendingEnableAndroidPush by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val grantedNow = FunPayNotificationHelper.hasPermission(context)
                    hasNotifPermission = grantedNow
                    if (grantedNow) {
                        viewModel.setAndroidPushError(null)
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    runCatching { CookieManager.getInstance().flush() }
                    viewModel.saveMainUrlSnapshot(mainWebView?.url)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val grantedNow = granted && FunPayNotificationHelper.hasPermission(context)
        hasNotifPermission = grantedNow
        if (pendingEnableAndroidPush) {
            pendingEnableAndroidPush = false
            if (grantedNow) {
                FunPayNotificationHelper.ensureChannel(context)
                viewModel.setAndroidPushError(null)
                viewModel.toggleCardinalPlugin(CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM, true)
            } else {
                val errText = "ошибка: не выдано разрешения"
                viewModel.toggleCardinalPlugin(CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM, false)
                viewModel.setAndroidPushError(errText)
                viewModel.appendCardinalLog("AndroidPushSystem", "ERROR", errText)
            }
        }
    }

    // Zero-permission SAF file chooser for FunPay chat screenshots
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    val requestFileChooser: (ValueCallback<Array<Uri>>) -> Unit = { callback ->
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = callback
        runCatching {
            fileChooserLauncher.launch(arrayOf("image/*", "*/*"))
        }.onFailure {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
        }
    }

    // Clean up closed mini-browser WebViews
    LaunchedEffect(uiState.miniTabs) {
        val activeIds = uiState.miniTabs.map { it.id }.toSet()
        val removedIds = miniWebViewPool.keys.filter { it !in activeIds }
        removedIds.forEach { id ->
            miniWebViewPool.remove(id)?.destroy()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            mainWebView?.destroy()
            miniWebViewPool.values.forEach { it.destroy() }
            miniWebViewPool.clear()
        }
    }

    // Execute Main WebView commands
    LaunchedEffect(viewModel.mainCommands, mainWebView) {
        viewModel.mainCommands.collect { command ->
            val wv = mainWebView ?: return@collect
            when (command) {
                is MainWebCommand.LoadUrl -> wv.loadUrl(command.url)
                is MainWebCommand.Reload -> wv.reload()
                is MainWebCommand.StopLoading -> wv.stopLoading()
                is MainWebCommand.GoBack -> if (wv.canGoBack()) wv.goBack()
                is MainWebCommand.GoForward -> if (wv.canGoForward()) wv.goForward()
                is MainWebCommand.EvaluateJs -> wv.evaluateJavascript(command.script, null)
            }
        }
    }

    val showToast: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val currentCardinalConfig by rememberUpdatedState(uiState.cardinalConfig)
    val currentLiteBotConfig by rememberUpdatedState(uiState.liteBotConfig)

    val cardinalRuntimeKey = remember(uiState.cardinalConfig) {
        uiState.cardinalConfig.copy(
            logs = emptyList(),
            plugins = uiState.cardinalConfig.plugins.map { it.copy(actionCount = 0) }
        )
    }

    val liteBotRuntimeKey = remember(uiState.liteBotConfig) {
        uiState.liteBotConfig.copy(scannedOrders = emptyList())
    }

    // Re-apply Cardinal plugins script only when functional plugin settings change (not on log/stat updates)
    LaunchedEffect(cardinalRuntimeKey, uiState.liteBotConfig.selectedTheme, uiState.liteBotConfig.customBackgroundDataUri, mainWebView) {
        val wv = mainWebView ?: return@LaunchedEffect
        if (UrlUtils.isFunPayHost(wv.url)) {
            val isLight = uiState.liteBotConfig.selectedTheme.isLight &&
                uiState.liteBotConfig.customBackgroundDataUri.isBlank()
            wv.evaluateJavascript(
                CardinalJsEngine.buildMenuAndPluginsScript(uiState.cardinalConfig, isLight),
                null
            )
        }
    }

    // Re-apply Lite Bot theme & features only when theme/feature settings change (not on order scan updates)
    LaunchedEffect(liteBotRuntimeKey, mainWebView) {
        val wv = mainWebView ?: return@LaunchedEffect
        if (UrlUtils.isFunPayHost(wv.url)) {
            applyFunTopThemeCss(wv, uiState.liteBotConfig)
            wv.evaluateJavascript(
                LiteBotJsEngine.buildLiteBotScript(uiState.liteBotConfig),
                null
            )
        }
    }

    val copyToClipboard: (String) -> Unit = { url ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
        showToast(context.getString(R.string.link_copied))
    }

    val funTopJsBridge = remember(viewModel) {
        FunTopJsBridge(
            webViewRef = { mainWebView },
            onOpenPlugins = { viewModel.setShowPluginsSheet(true) },
            onOpenLiteBot = { viewModel.setShowLiteBotSheet(true) },
            onCardinalLog = viewModel::appendCardinalLog,
            onPluginActionStat = viewModel::recordCardinalStat,
            onAutoDeliveryConsumed = viewModel::consumeAutoDelivery,
            onLiteBotOrdersScanned = viewModel::onLiteBotOrdersScanned,
            onCopyToClipboard = copyToClipboard,
            onShowToast = showToast,
            onSiteNotification = { title, body, targetUrl, dedupKey ->
                val isPushEnabled = currentCardinalConfig.plugins.firstOrNull {
                    it.id == CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM
                }?.enabled == true
                if (isPushEnabled) {
                    val sent = FunPayNotificationHelper.showSiteNotification(
                        context = context,
                        title = title,
                        body = body,
                        targetUrl = targetUrl,
                        dedupKey = dedupKey
                    )
                    if (sent) {
                        viewModel.recordCardinalStat(CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM)
                        viewModel.appendCardinalLog("AndroidPushSystem", "SUCCESS", "$title: $body")
                    }
                }
            }
        )
    }

    val shareLink: (String) -> Unit = { url ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, context.getString(R.string.mini_browser_share))
        )
    }

    val openExternalBrowser: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    // System Back Button navigation: Mini Browser history -> Close Mini Browser -> Main FunPay WebView history
    val isMiniBrowserOpen = uiState.miniBrowserMode == MiniBrowserMode.SHEET ||
        uiState.miniBrowserMode == MiniBrowserMode.EXPANDED

    BackHandler(
        enabled = longPressLinkUrl != null ||
            uiState.showPluginsSheet ||
            uiState.showLiteBotSheet ||
            isMiniBrowserOpen ||
            uiState.mainCanGoBack ||
            (mainWebView?.canGoBack() == true)
    ) {
        when {
            longPressLinkUrl != null -> longPressLinkUrl = null
            uiState.showPluginsSheet -> viewModel.setShowPluginsSheet(false)
            uiState.showLiteBotSheet -> viewModel.setShowLiteBotSheet(false)
            isMiniBrowserOpen -> {
                val activeTabId = uiState.activeMiniTab?.id
                val activeMiniWebView = activeTabId?.let { miniWebViewPool[it] }
                if (activeMiniWebView?.canGoBack() == true || uiState.activeMiniTab?.canGoBack == true) {
                    viewModel.goMiniBack()
                } else {
                    viewModel.closeMiniBrowserCompletely()
                }
            }
            mainWebView?.canGoBack() == true -> mainWebView?.goBack()
            uiState.mainCanGoBack -> viewModel.goMainBack()
        }
    }

    val currentAutoOpenExternal by rememberUpdatedState(uiState.settings.autoOpenExternalInMiniBrowser)
    val currentDesktopMode by rememberUpdatedState(uiState.settings.mainDesktopMode)

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Full-screen WebView (no top or bottom menus)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                if (uiState.isInitialUrlLoaded) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("main_funpay_webview"),
                        factory = { ctx ->
                            createConfiguredWebView(
                                context = ctx,
                                initialUrl = uiState.mainUrl,
                                desktopMode = currentDesktopMode,
                                callbacksProvider = {
                                    WebViewCallbacks(
                                        onProgressChanged = viewModel::onMainProgressChanged,
                                        onPageStarted = viewModel::onMainPageStarted,
                                        onPageFinished = viewModel::onMainPageFinished,
                                        onNavigationStateChanged = viewModel::onMainNavigationStateUpdate,
                                        onError = viewModel::onMainError,
                                        onOpenExternalOrNewTab = { popupUrl ->
                                            if (UrlUtils.isPaymentUrl(popupUrl) || !UrlUtils.isFunPayHost(popupUrl)) {
                                                viewModel.openInMiniBrowser(
                                                    rawUrl = popupUrl,
                                                    openAsNewTab = true,
                                                    returnToMainOnFunPay = true
                                                )
                                            } else {
                                                viewModel.loadMainUrl(popupUrl)
                                            }
                                        },
                                        shouldInterceptUrl = { targetUrl ->
                                            if (UrlUtils.isPaymentUrl(targetUrl) || !UrlUtils.isFunPayHost(targetUrl)) {
                                                viewModel.openInMiniBrowser(
                                                    rawUrl = targetUrl,
                                                    openAsNewTab = true,
                                                    returnToMainOnFunPay = true
                                                )
                                                true
                                            } else {
                                                false
                                            }
                                        },
                                        onFileChooserRequest = requestFileChooser,
                                        onLongPressLink = { url -> longPressLinkUrl = url },
                                        onUrlVisited = viewModel::onMainUrlVisited
                                    )
                                },
                                jsBridge = funTopJsBridge,
                                cardinalConfigProvider = { currentCardinalConfig },
                                liteBotConfigProvider = { currentLiteBotConfig }
                            ).also { wv -> mainWebView = wv }
                        },
                        update = { wv ->
                            applyDesktopModeIfNeeded(
                                webView = wv,
                                desktopMode = currentDesktopMode,
                                defaultMobileUa = defaultMobileUa
                            )
                        }
                    )
                }

                if (uiState.mainHasError) {
                    MainWebErrorOverlay(
                        errorText = uiState.mainErrorMessage,
                        onRetry = { viewModel.reloadMain() }
                    )
                }
            }

            // Touch-transparent New Year snowfall atmosphere (controlled by Lite Bot theme settings)
            if (uiState.liteBotConfig.snowfallEnabled) {
                NewYearSnowfallOverlay(
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Built-in Discord-Style Mini Browser for Payment Links & External URLs
            DiscordMiniBrowserOverlay(
                mode = uiState.miniBrowserMode,
                tabs = uiState.miniTabs,
                activeTab = uiState.activeMiniTab,
                miniCommands = viewModel.miniCommands,
                webViewPool = miniWebViewPool,
                isBookmarked = { url -> viewModel.isBookmarked(url) },
                onSelectTab = viewModel::selectMiniTab,
                onCloseTab = viewModel::closeMiniTab,
                onGoBack = viewModel::goMiniBack,
                onGoForward = viewModel::goMiniForward,
                onReload = viewModel::reloadActiveMiniTab,
                onStop = viewModel::stopActiveMiniTab,
                onMinimize = viewModel::minimizeMiniBrowser,
                onRestore = viewModel::openOrRestoreMiniBrowser,
                onToggleExpanded = viewModel::toggleMiniBrowserExpanded,
                onCloseAll = viewModel::closeMiniBrowserCompletely,
                onToggleDesktopMode = viewModel::toggleMiniTabDesktopMode,
                onToggleBookmark = { title, url ->
                    val added = viewModel.toggleBookmark(title, url)
                    showToast(
                        context.getString(
                            if (added) R.string.bookmark_added else R.string.bookmark_removed
                        )
                    )
                },
                onCopyLink = copyToClipboard,
                onShareLink = shareLink,
                onOpenInExternalBrowser = openExternalBrowser,
                onProgressChanged = viewModel::onMiniTabProgressChanged,
                onPageStarted = viewModel::onMiniTabPageStarted,
                onPageFinished = viewModel::onMiniTabPageFinished,
                onError = viewModel::onMiniTabError,
                onOpenNewMiniTabFromPopup = { url ->
                    viewModel.openInMiniBrowser(url, openAsNewTab = true)
                },
                onReturnToMainFunPay = { tabId, url ->
                    viewModel.completeMiniTabReturnToMain(tabId, url)
                },
                onFileChooserRequest = requestFileChooser,
                onLongPressLink = { url -> longPressLinkUrl = url }
            )

            // Long-Press Link Context Sheet (allows opening any link in the mini browser)
            longPressLinkUrl?.let { targetUrl ->
                LinkActionBottomSheet(
                    url = targetUrl,
                    onDismiss = { longPressLinkUrl = null },
                    onOpenInMiniBrowser = { url ->
                        viewModel.openInMiniBrowser(url, openAsNewTab = true)
                    },
                    onOpenInMain = { url -> viewModel.loadMainUrl(url) },
                    onAddBookmark = { url ->
                        viewModel.addCustomBookmark(UrlUtils.extractDomain(url), url)
                        showToast(context.getString(R.string.bookmark_added))
                    },
                    onCopyLink = copyToClipboard,
                    onOpenExternal = openExternalBrowser
                )
            }

            // Cardinal Plugins Manager (opened from FunPay hamburger menu alongside Login / Help)
            if (uiState.showPluginsSheet) {
                CardinalPluginsSheet(
                    config = uiState.cardinalConfig,
                    engineConfig = uiState.cardinalEngineConfig,
                    engineStatus = uiState.cardinalEngineStatus,
                    onSaveEngineConfig = { cfg ->
                        viewModel.saveCardinalEngineConfig(cfg)
                        showToast("Настройки Cardinal сохранены")
                    },
                    onStartEngine = viewModel::startCardinalEngine,
                    onStopEngine = viewModel::stopCardinalEngine,
                    onReloadPythonPlugins = {
                        viewModel.reloadCardinalPythonPlugins(showToast)
                    },
                    onRaiseLotsViaEngine = {
                        viewModel.raiseLotsViaCardinalEngine(showToast)
                    },
                    onTestTelegramBot = { token, admins ->
                        viewModel.testCardinalTelegramBot(token, admins, showToast)
                    },
                    onTestStarsApi = { sc ->
                        viewModel.testCardinalStarsApi(sc, showToast)
                    },
                    hasNotificationPermission = hasNotifPermission,
                    androidPushError = uiState.androidPushError,
                    onTestAndroidPush = {
                        val sent = FunPayNotificationHelper.showSiteNotification(
                            context = context,
                            title = "AndroidPushSystem",
                            body = "Уведомления FunPay подключены и работают!",
                            targetUrl = UrlUtils.FUNPAY_HOME_URL,
                            dedupKey = "test_push_${System.currentTimeMillis()}"
                        )
                        if (sent) {
                            viewModel.recordCardinalStat(CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM)
                            showToast("Тестовое уведомление отправлено")
                        } else {
                            val errText = "ошибка: не выдано разрешения"
                            viewModel.setAndroidPushError(errText)
                            showToast(errText)
                        }
                    },
                    onDismiss = { viewModel.setShowPluginsSheet(false) },
                    onOpenNotificationSettings = {
                        FunPayNotificationHelper.openNotificationSettings(context)
                    },
                    onTogglePlugin = { pluginId, enabled ->
                        if (pluginId == CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM) {
                            if (!enabled) {
                                pendingEnableAndroidPush = false
                                viewModel.setAndroidPushError(null)
                                viewModel.toggleCardinalPlugin(pluginId, false)
                            } else {
                                // Optimistically flip switch to ON
                                viewModel.toggleCardinalPlugin(pluginId, true)
                                val grantedNow = FunPayNotificationHelper.hasPermission(context)
                                hasNotifPermission = grantedNow
                                if (grantedNow) {
                                    FunPayNotificationHelper.ensureChannel(context)
                                    viewModel.setAndroidPushError(null)
                                    showToast("AndroidPushSystem включён")
                                    viewModel.appendCardinalLog("AndroidPushSystem", "SUCCESS", "Уведомления включены")
                                } else if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingEnableAndroidPush = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    // Permission not granted / disabled in settings -> Roll back switch to OFF
                                    viewModel.toggleCardinalPlugin(pluginId, false)
                                    val errText = "ошибка: не выдано разрешения"
                                    viewModel.setAndroidPushError(errText)
                                    viewModel.appendCardinalLog("AndroidPushSystem", "ERROR", errText)
                                    showToast(errText)
                                }
                            }
                        } else {
                            viewModel.toggleCardinalPlugin(pluginId, enabled)
                        }
                    },
                    onUpdateInterval = viewModel::updateCardinalInterval,
                    onTriggerAutoRaiseNow = viewModel::triggerAutoRaiseNow,
                    onAddAutoResponse = viewModel::addAutoResponseRule,
                    onRemoveAutoResponse = viewModel::removeAutoResponseRule,
                    onAddAutoDelivery = viewModel::addAutoDeliveryLot,
                    onRemoveAutoDelivery = viewModel::removeAutoDeliveryLot,
                    onAddChatMacro = viewModel::addChatMacro,
                    onRemoveChatMacro = viewModel::removeChatMacro,
                    onSetCommissionPercent = viewModel::setCommissionPercent,
                    onImportPluginBundle = viewModel::importCardinalBundle,
                    onDeleteCustomPlugin = viewModel::removeCustomPlugin,
                    onClearLogs = viewModel::clearCardinalLogs,
                    onShowMessage = showToast
                )
            }

            // FunPay Lite Bot Extension Panel (complete themes, lot visuals, chat & Excel reports)
            if (uiState.showLiteBotSheet) {
                LiteBotSheet(
                    config = uiState.liteBotConfig,
                    onDismiss = { viewModel.setShowLiteBotSheet(false) },
                    onSelectTheme = viewModel::selectLiteBotTheme,
                    onSetSnowfall = viewModel::setLiteBotSnowfall,
                    onSetHideBalance = viewModel::setLiteBotHideBalance,
                    onSetHighlightOwnLots = viewModel::setLiteBotHighlightOwnLots,
                    onSetShowRealPrices = viewModel::setLiteBotShowRealPrices,
                    onSetCopyOrderId = viewModel::setLiteBotCopyOrderId,
                    onSetEmojiBar = viewModel::setLiteBotEmojiBar,
                    onSetWelcomeMessage = viewModel::setLiteBotWelcomeMessage,
                    onSetAfterConfirmReply = viewModel::setLiteBotAfterConfirmReply,
                    onSetReviewAutoReply = viewModel::setLiteBotReviewAutoReply,
                    onSetCommissionPercent = viewModel::setLiteBotCommissionPercent,
                    onSetNicknameEffect = viewModel::setLiteBotNicknameEffect,
                    onSetBackgroundDim = viewModel::setLiteBotBackgroundDim,
                    onSetUseWillPay = viewModel::setLiteBotUseWillPay,
                    onSetWithdrawFeePercent = viewModel::setLiteBotWithdrawFeePercent,
                    onSetAfkMode = viewModel::setLiteBotAfkMode,
                    onSetReviewChatAutoReply = viewModel::setLiteBotReviewChatAutoReply,
                    onSetFeatureToggle = viewModel::setLiteBotFeatureToggle,
                    onPickCustomWallpaper = { uri ->
                        viewModel.setLiteBotCustomWallpaper(uri) { ok ->
                            showToast(if (ok) "Свой фон установлен" else "Не удалось загрузить картинку")
                        }
                    },
                    onClearCustomWallpaper = {
                        viewModel.clearLiteBotCustomWallpaper()
                        showToast("Свой фон удалён")
                    },
                    onNavigateMainUrl = viewModel::loadMainUrl,
                    onClearScannedOrders = viewModel::clearLiteBotScannedOrders,
                    onShowMessage = showToast
                )
            }
        }
    }
}

@Composable
private fun MainWebErrorOverlay(
    errorText: String?,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.offline_title),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = errorText?.takeIf { it.isNotBlank() } ?: stringResource(R.string.offline_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.testTag("main_retry_button")
        ) {
            Text(stringResource(R.string.retry))
        }
    }
}
