package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MiniBrowserMode
import com.example.data.UrlUtils
import com.example.ui.components.DiscordMiniBrowserOverlay
import com.example.ui.components.LinkActionBottomSheet
import com.example.ui.components.NewYearSnowfallOverlay
import com.example.ui.components.WebViewCallbacks
import com.example.ui.components.applyDesktopModeIfNeeded
import com.example.ui.components.createConfiguredWebView
import com.example.ui.theme.FestiveGold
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
        fileChooserLauncher.launch(arrayOf("image/*", "*/*"))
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
            }
        }
    }

    val showToast: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val copyToClipboard: (String) -> Unit = { url ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("URL", url))
        showToast(context.getString(R.string.link_copied))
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
            isMiniBrowserOpen ||
            uiState.mainCanGoBack ||
            (mainWebView?.canGoBack() == true)
    ) {
        when {
            longPressLinkUrl != null -> longPressLinkUrl = null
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
                                            when {
                                                UrlUtils.isPaymentUrl(popupUrl) -> {
                                                    viewModel.openInMiniBrowser(popupUrl, openAsNewTab = true)
                                                }
                                                !UrlUtils.isFunPayHost(popupUrl) -> {
                                                    openExternalBrowser(popupUrl)
                                                }
                                                else -> viewModel.loadMainUrl(popupUrl)
                                            }
                                        },
                                        shouldInterceptUrl = { targetUrl ->
                                            when {
                                                UrlUtils.isPaymentUrl(targetUrl) -> {
                                                    viewModel.openInMiniBrowser(targetUrl, openAsNewTab = true)
                                                    true
                                                }
                                                !UrlUtils.isFunPayHost(targetUrl) -> {
                                                    openExternalBrowser(targetUrl)
                                                    true
                                                }
                                                else -> false
                                            }
                                        },
                                        onFileChooserRequest = requestFileChooser,
                                        onLongPressLink = { url -> longPressLinkUrl = url }
                                    )
                                }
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

                if (uiState.mainIsLoading) {
                    LinearProgressIndicator(
                        progress = { (uiState.mainProgress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.TopCenter),
                        color = FestiveGold,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                }

                if (uiState.mainHasError) {
                    MainWebErrorOverlay(
                        errorText = uiState.mainErrorMessage,
                        onRetry = { viewModel.reloadMain() }
                    )
                }
            }

            // Touch-transparent New Year snowfall atmosphere
            NewYearSnowfallOverlay(
                modifier = Modifier.fillMaxSize()
            )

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
                onNewTab = {
                    viewModel.openInMiniBrowser(UrlUtils.FUNPAY_HOME_URL, openAsNewTab = true)
                },
                onNavigateUrl = viewModel::navigateActiveMiniTab,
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
