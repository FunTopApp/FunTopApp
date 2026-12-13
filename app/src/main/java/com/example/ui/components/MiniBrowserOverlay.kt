package com.example.ui.components

import android.net.Uri
import android.webkit.ValueCallback
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.MiniBrowserMode
import com.example.data.MiniTabState
import com.example.data.UrlUtils
import com.example.ui.MiniWebCommand
import com.example.ui.theme.FestiveGold
import com.example.ui.theme.FrostCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PineEmerald
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun DiscordMiniBrowserOverlay(
    mode: MiniBrowserMode,
    tabs: List<MiniTabState>,
    activeTab: MiniTabState?,
    miniCommands: SharedFlow<MiniWebCommand>,
    webViewPool: MutableMap<String, WebView>,
    isBookmarked: (String) -> Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onNavigateUrl: (String) -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onMinimize: () -> Unit,
    onRestore: () -> Unit,
    onToggleExpanded: () -> Unit,
    onCloseAll: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onCopyLink: (String) -> Unit,
    onShareLink: (String) -> Unit,
    onOpenInExternalBrowser: (String) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onPageStarted: (tabId: String, url: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onError: (tabId: String, error: String?) -> Unit,
    onOpenNewMiniTabFromPopup: (String) -> Unit,
    onFileChooserRequest: (ValueCallback<Array<Uri>>) -> Unit,
    onLongPressLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val defaultMobileUa = remember(context) { WebSettings.getDefaultUserAgent(context) }

    // Command router for all open mini-browser tabs
    LaunchedEffect(miniCommands) {
        miniCommands.collect { cmd ->
            when (cmd) {
                is MiniWebCommand.LoadUrl -> webViewPool[cmd.tabId]?.loadUrl(cmd.url)
                is MiniWebCommand.Reload -> webViewPool[cmd.tabId]?.reload()
                is MiniWebCommand.StopLoading -> webViewPool[cmd.tabId]?.stopLoading()
                is MiniWebCommand.GoBack -> webViewPool[cmd.tabId]?.let {
                    if (it.canGoBack()) it.goBack()
                }
                is MiniWebCommand.GoForward -> webViewPool[cmd.tabId]?.let {
                    if (it.canGoForward()) it.goForward()
                }
            }
        }
    }

    // Dimmed Scrim behind sheet (Discord style)
    AnimatedVisibility(
        visible = mode == MiniBrowserMode.SHEET || mode == MiniBrowserMode.EXPANDED,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(onClick = onMinimize)
        )
    }

    // Main Discord-Style Sheet
    AnimatedVisibility(
        visible = mode == MiniBrowserMode.SHEET || mode == MiniBrowserMode.EXPANDED,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it }
        ),
        exit = slideOutVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            targetOffsetY = { it }
        ),
        modifier = modifier.fillMaxSize()
    ) {
        val isExpanded = mode == MiniBrowserMode.EXPANDED
        val heightFraction by animateFloatAsState(
            targetValue = if (isExpanded) 1.0f else 0.89f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "sheetHeightFraction"
        )
        var dragOffset by remember { mutableFloatStateOf(0f) }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val isWide = maxWidth >= 700.dp
            val cornerRadius = if (isExpanded && !isWide) 0.dp else 24.dp

            Surface(
                modifier = Modifier
                    .then(
                        if (isWide) Modifier.widthIn(max = 620.dp) else Modifier.fillMaxWidth()
                    )
                    .fillMaxHeight(heightFraction)
                    .then(
                        if (isExpanded) Modifier.statusBarsPadding() else Modifier.padding(top = 12.dp)
                    )
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 24.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Draggable Discord-style Header & Omnibox
                    MiniBrowserHeader(
                        activeTab = activeTab,
                        isExpanded = isExpanded,
                        onDragDelta = { delta -> dragOffset += delta },
                        onDragEnd = {
                            if (dragOffset > 140f) {
                                onMinimize()
                            } else if (dragOffset < -100f && !isExpanded) {
                                onToggleExpanded()
                            }
                            dragOffset = 0f
                        },
                        onClose = onCloseAll,
                        onMinimize = onMinimize,
                        onToggleExpanded = onToggleExpanded,
                        onNavigateUrl = onNavigateUrl,
                        onToggleDesktopMode = onToggleDesktopMode,
                        onCopyLink = { activeTab?.url?.let(onCopyLink) },
                        onShareLink = { activeTab?.url?.let(onShareLink) },
                        onOpenExternal = { activeTab?.url?.let(onOpenInExternalBrowser) }
                    )

                    // Multi-tab Strip
                    if (tabs.isNotEmpty()) {
                        MiniBrowserTabStrip(
                            tabs = tabs,
                            activeTabId = activeTab?.id,
                            onSelectTab = onSelectTab,
                            onCloseTab = onCloseTab,
                            onNewTab = onNewTab
                        )
                    }

                    // Progress indicator
                    if (activeTab?.isLoading == true) {
                        LinearProgressIndicator(
                            progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp),
                            color = FrostCyan,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    } else {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    // Active WebView Canvas
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (activeTab != null) {
                            key(activeTab.id) {
                                val currentTabId by rememberUpdatedState(activeTab.id)
                                val currentDesktopMode by rememberUpdatedState(activeTab.isDesktopMode)

                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        webViewPool[currentTabId] ?: createConfiguredWebView(
                                            context = ctx,
                                            initialUrl = activeTab.url,
                                            desktopMode = currentDesktopMode,
                                            callbacksProvider = {
                                                WebViewCallbacks(
                                                    onProgressChanged = { progress ->
                                                        onProgressChanged(currentTabId, progress)
                                                    },
                                                    onPageStarted = { url ->
                                                        onPageStarted(currentTabId, url)
                                                    },
                                                    onPageFinished = { url, title, canBack, canFwd ->
                                                        onPageFinished(
                                                            currentTabId,
                                                            url,
                                                            title,
                                                            canBack,
                                                            canFwd
                                                        )
                                                    },
                                                    onNavigationStateChanged = { _, _ -> },
                                                    onError = { err ->
                                                        onError(currentTabId, err)
                                                    },
                                                    onOpenExternalOrNewTab = onOpenNewMiniTabFromPopup,
                                                    shouldInterceptUrl = { false },
                                                    onFileChooserRequest = onFileChooserRequest,
                                                    onLongPressLink = onLongPressLink
                                                )
                                            }
                                        ).also { created ->
                                            webViewPool[currentTabId] = created
                                        }
                                    },
                                    update = { webView ->
                                        applyDesktopModeIfNeeded(
                                            webView = webView,
                                            desktopMode = currentDesktopMode,
                                            defaultMobileUa = defaultMobileUa
                                        )
                                    }
                                )
                            }

                            if (activeTab.hasError) {
                                MiniBrowserErrorOverlay(
                                    message = activeTab.errorMessage,
                                    onRetry = onReload
                                )
                            }
                        }
                    }

                    // Bottom Mini-Browser Toolbar
                    MiniBrowserBottomToolbar(
                        activeTab = activeTab,
                        isBookmarked = activeTab?.url?.let(isBookmarked) == true,
                        onGoBack = onGoBack,
                        onGoForward = onGoForward,
                        onReloadOrStop = {
                            if (activeTab?.isLoading == true) onStop() else onReload()
                        },
                        onToggleBookmark = {
                            activeTab?.let { onToggleBookmark(it.title, it.url) }
                        },
                        onOpenExternal = {
                            activeTab?.url?.let(onOpenInExternalBrowser)
                        }
                    )
                }
            }
        }
    }

    // Minimized Floating Pill (Discord/PiP style)
    AnimatedVisibility(
        visible = mode == MiniBrowserMode.MINIMIZED && activeTab != null,
        enter = scaleIn(initialScale = 0.85f) + fadeIn(),
        exit = scaleOut(targetScale = 0.85f) + fadeOut(),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 20.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomEnd
        ) {
            activeTab?.let { tab ->
                MinimizedBrowserPill(
                    tab = tab,
                    tabCount = tabs.size,
                    onRestore = onRestore,
                    onClose = onCloseAll
                )
            }
        }
    }
}

@Composable
private fun MiniBrowserHeader(
    activeTab: MiniTabState?,
    isExpanded: Boolean,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleExpanded: () -> Unit,
    onNavigateUrl: (String) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var isEditingUrl by remember { mutableStateOf(false) }
    var urlInput by remember(activeTab?.id, activeTab?.url) {
        mutableStateOf(activeTab?.url.orEmpty())
    }
    var showOverflowMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                ) { _, dragAmount ->
                    onDragDelta(dragAmount)
                }
            }
            .padding(top = 8.dp, bottom = 8.dp, start = 6.dp, end = 6.dp)
    ) {
        // Drag handle pill
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 6.dp)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.mini_browser_close),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_minimize_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.mini_browser_minimize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Center URL / Title Pill or Omnibox
            if (isEditingUrl) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        FrostCyan
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(FrostCyan),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    onNavigateUrl(urlInput)
                                    isEditingUrl = false
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mini_browser_url_input"),
                            decorationBox = { inner ->
                                if (urlInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.mini_browser_search_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        )
                        IconButton(
                            onClick = { isEditingUrl = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.mini_browser_close),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            urlInput = activeTab?.url.orEmpty()
                            isEditingUrl = true
                        }
                        .testTag("mini_browser_address_pill"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (activeTab?.isSecure != false) {
                                Icons.Rounded.Lock
                            } else {
                                Icons.Rounded.LockOpen
                            },
                            contentDescription = null,
                            tint = if (activeTab?.isSecure != false) {
                                PineEmerald
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTab?.title ?: stringResource(R.string.mini_browser_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = UrlUtils.extractDomain(activeTab?.url),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_expand_button")
            ) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Rounded.CloseFullscreen
                    } else {
                        Icons.Rounded.OpenInFull
                    },
                    contentDescription = stringResource(
                        if (isExpanded) R.string.mini_browser_collapse else R.string.mini_browser_expand
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_browser_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (activeTab?.isDesktopMode == true) {
                                    "✓ ${stringResource(R.string.mini_browser_desktop_mode)}"
                                } else {
                                    stringResource(R.string.mini_browser_desktop_mode)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.DesktopWindows, contentDescription = null)
                        },
                        onClick = {
                            showOverflowMenu = false
                            onToggleDesktopMode()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mini_browser_copy_link)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        },
                        onClick = {
                            showOverflowMenu = false
                            onCopyLink()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mini_browser_share)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                        },
                        onClick = {
                            showOverflowMenu = false
                            onShareLink()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mini_browser_open_external)) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        },
                        onClick = {
                            showOverflowMenu = false
                            onOpenExternal()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniBrowserTabStrip(
    tabs: List<MiniTabState>,
    activeTabId: String?,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.id == activeTabId
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    FrostCyan.copy(alpha = 0.22f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (selected) FrostCyan else Color.Transparent
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTab(tab.id) }
                    .testTag("mini_tab_chip_${tab.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = if (selected) FrostCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.title.ifBlank { UrlUtils.extractDomain(tab.url) },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 120.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { onCloseTab(tab.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.mini_browser_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onNewTab)
                .testTag("mini_browser_new_tab_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.mini_browser_new_tab),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Вкладка",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MiniBrowserBottomToolbar(
    activeTab: MiniTabState?,
    isBookmarked: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onGoBack,
                enabled = activeTab?.canGoBack == true,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.mini_browser_back)
                )
            }

            IconButton(
                onClick = onGoForward,
                enabled = activeTab?.canGoForward == true,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_forward_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.mini_browser_forward)
                )
            }

            IconButton(
                onClick = onReloadOrStop,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_reload_button")
            ) {
                Icon(
                    imageVector = if (activeTab?.isLoading == true) {
                        Icons.Rounded.Close
                    } else {
                        Icons.Rounded.Refresh
                    },
                    contentDescription = stringResource(
                        if (activeTab?.isLoading == true) R.string.mini_browser_stop else R.string.mini_browser_refresh
                    )
                )
            }

            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_bookmark_button")
            ) {
                Icon(
                    imageVector = if (isBookmarked) {
                        Icons.Rounded.Bookmark
                    } else {
                        Icons.Rounded.BookmarkBorder
                    },
                    contentDescription = stringResource(
                        if (isBookmarked) R.string.mini_browser_unpin_bookmark else R.string.mini_browser_pin_bookmark
                    ),
                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onOpenExternal,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_browser_external_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.mini_browser_open_external)
                )
            }
        }
    }
}

@Composable
private fun MinimizedBrowserPill(
    tab: MiniTabState,
    tabCount: Int,
    onRestore: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 12.dp,
        tonalElevation = 8.dp,
        modifier = Modifier
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(FrostCyan, FestiveGold)
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onRestore)
            .testTag("mini_browser_floating_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(FrostCyan),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tabCount.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF042236)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.widthIn(max = 170.dp)) {
                Text(
                    text = tab.title.ifBlank { stringResource(R.string.mini_browser_title) },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = UrlUtils.extractDomain(tab.url),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("mini_browser_pill_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.mini_browser_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniBrowserErrorOverlay(
    message: String?,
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
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.offline_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.offline_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRetry) {
            Text(stringResource(R.string.retry))
        }
    }
}
