package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.BookmarkItem
import com.example.data.FunPayPreferencesRepository
import com.example.data.FunPaySection
import com.example.data.MiniBrowserMode
import com.example.data.MiniTabState
import com.example.data.UrlUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface MainWebCommand {
    data class LoadUrl(val url: String) : MainWebCommand
    data object Reload : MainWebCommand
    data object StopLoading : MainWebCommand
    data object GoBack : MainWebCommand
    data object GoForward : MainWebCommand
}

sealed interface MiniWebCommand {
    data class LoadUrl(val tabId: String, val url: String) : MiniWebCommand
    data class Reload(val tabId: String) : MiniWebCommand
    data class StopLoading(val tabId: String) : MiniWebCommand
    data class GoBack(val tabId: String) : MiniWebCommand
    data class GoForward(val tabId: String) : MiniWebCommand
}

data class MainUiState(
    val mainUrl: String = UrlUtils.FUNPAY_HOME_URL,
    val mainTitle: String = "FunPay",
    val mainProgress: Int = 0,
    val mainIsLoading: Boolean = false,
    val mainCanGoBack: Boolean = false,
    val mainCanGoForward: Boolean = false,
    val mainHasError: Boolean = false,
    val mainErrorMessage: String? = null,
    val activeSection: FunPaySection? = FunPaySection.CATALOG,
    val miniBrowserMode: MiniBrowserMode = MiniBrowserMode.HIDDEN,
    val miniTabs: List<MiniTabState> = emptyList(),
    val activeMiniTabId: String? = null,
    val settings: AppSettings = AppSettings(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val showHubSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val isInitialUrlLoaded: Boolean = false
) {
    val activeMiniTab: MiniTabState?
        get() = miniTabs.firstOrNull { it.id == activeMiniTabId } ?: miniTabs.lastOrNull()
}

class FunPayViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FunPayPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _mainCommands = MutableSharedFlow<MainWebCommand>(extraBufferCapacity = 16)
    val mainCommands: SharedFlow<MainWebCommand> = _mainCommands.asSharedFlow()

    private val _miniCommands = MutableSharedFlow<MiniWebCommand>(extraBufferCapacity = 16)
    val miniCommands: SharedFlow<MiniWebCommand> = _miniCommands.asSharedFlow()

    @Volatile
    private var pendingDeepLinkUrl: String? = null

    init {
        viewModelScope.launch {
            val savedUrl = repository.lastMainUrlFlow.first()
            _uiState.update { current ->
                val targetUrl = pendingDeepLinkUrl ?: savedUrl
                current.copy(
                    mainUrl = targetUrl,
                    activeSection = UrlUtils.detectSection(targetUrl),
                    isInitialUrlLoaded = true
                )
            }
        }
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repository.bookmarksFlow.collect { bookmarks ->
                _uiState.update { it.copy(bookmarks = bookmarks) }
            }
        }
    }

    fun handleIncomingAppLink(rawUrl: String) {
        if (!UrlUtils.isHttpOrHttps(rawUrl)) return
        if (UrlUtils.isPaymentUrl(rawUrl)) {
            _uiState.update { it.copy(isInitialUrlLoaded = true) }
            openInMiniBrowser(rawUrl, openAsNewTab = true)
            return
        }
        if (UrlUtils.isFunPayHost(rawUrl)) {
            pendingDeepLinkUrl = rawUrl
            val alreadyLoaded = _uiState.value.isInitialUrlLoaded
            _uiState.update {
                it.copy(
                    mainUrl = rawUrl,
                    mainHasError = false,
                    mainErrorMessage = null,
                    activeSection = UrlUtils.detectSection(rawUrl),
                    isInitialUrlLoaded = true
                )
            }
            if (alreadyLoaded) {
                _mainCommands.tryEmit(MainWebCommand.LoadUrl(rawUrl))
            }
        }
    }

    fun selectSection(section: FunPaySection) {
        _uiState.update {
            it.copy(
                activeSection = section,
                mainHasError = false,
                mainErrorMessage = null
            )
        }
        _mainCommands.tryEmit(MainWebCommand.LoadUrl(section.url))
    }

    fun loadMainUrl(rawUrl: String) {
        val url = UrlUtils.normalizeUrlOrSearch(rawUrl)
        _uiState.update {
            it.copy(
                mainHasError = false,
                mainErrorMessage = null,
                showHubSheet = false
            )
        }
        _mainCommands.tryEmit(MainWebCommand.LoadUrl(url))
    }

    fun reloadMain() {
        _uiState.update { it.copy(mainHasError = false, mainErrorMessage = null) }
        _mainCommands.tryEmit(MainWebCommand.Reload)
    }

    fun stopMainLoading() {
        _mainCommands.tryEmit(MainWebCommand.StopLoading)
    }

    fun goMainBack() {
        _mainCommands.tryEmit(MainWebCommand.GoBack)
    }

    fun goMainForward() {
        _mainCommands.tryEmit(MainWebCommand.GoForward)
    }

    fun onMainProgressChanged(progress: Int) {
        _uiState.update {
            it.copy(
                mainProgress = progress,
                mainIsLoading = progress in 1..99
            )
        }
    }

    fun onMainPageStarted(url: String) {
        _uiState.update {
            it.copy(
                mainUrl = url,
                mainIsLoading = true,
                mainHasError = false,
                mainErrorMessage = null,
                activeSection = UrlUtils.detectSection(url)
            )
        }
    }

    fun onMainPageFinished(
        url: String,
        title: String?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        _uiState.update {
            it.copy(
                mainUrl = url,
                mainTitle = title?.takeIf { t -> t.isNotBlank() } ?: "FunPay",
                mainIsLoading = false,
                mainProgress = 100,
                mainCanGoBack = canGoBack,
                mainCanGoForward = canGoForward,
                activeSection = UrlUtils.detectSection(url)
            )
        }
        viewModelScope.launch {
            repository.saveLastMainUrl(url)
        }
    }

    fun onMainNavigationStateUpdate(canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update {
            it.copy(mainCanGoBack = canGoBack, mainCanGoForward = canGoForward)
        }
    }

    fun onMainError(description: String?) {
        _uiState.update {
            it.copy(
                mainIsLoading = false,
                mainHasError = true,
                mainErrorMessage = description
            )
        }
    }

    // --- Discord-style Mini Browser Controls ---

    fun openInMiniBrowser(
        rawUrl: String,
        openAsNewTab: Boolean = true,
        expanded: Boolean = false,
        returnToMainOnFunPay: Boolean = !UrlUtils.isFunPayHost(rawUrl) || UrlUtils.isPaymentUrl(rawUrl)
    ) {
        val normalizedUrl = UrlUtils.normalizeUrlOrSearch(rawUrl)
        val currentState = _uiState.value
        val existing = currentState.activeMiniTab

        if (!openAsNewTab && existing != null) {
            _uiState.update { state ->
                state.copy(
                    miniTabs = state.miniTabs.map { tab ->
                        if (tab.id == existing.id) {
                            tab.copy(
                                url = normalizedUrl,
                                isSecure = UrlUtils.isSecureUrl(normalizedUrl),
                                hasError = false,
                                errorMessage = null,
                                returnToMainOnFunPay = returnToMainOnFunPay
                            )
                        } else tab
                    },
                    miniBrowserMode = if (expanded) MiniBrowserMode.EXPANDED else MiniBrowserMode.SHEET,
                    showHubSheet = false
                )
            }
            _miniCommands.tryEmit(MiniWebCommand.LoadUrl(existing.id, normalizedUrl))
            return
        }

        val newTab = MiniTabState(
            id = UUID.randomUUID().toString(),
            url = normalizedUrl,
            title = UrlUtils.extractDomain(normalizedUrl),
            isLoading = true,
            progress = 10,
            isSecure = UrlUtils.isSecureUrl(normalizedUrl),
            returnToMainOnFunPay = returnToMainOnFunPay
        )
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs + newTab,
                activeMiniTabId = newTab.id,
                miniBrowserMode = if (expanded) MiniBrowserMode.EXPANDED else MiniBrowserMode.SHEET,
                showHubSheet = false
            )
        }
    }

    fun completeMiniTabReturnToMain(tabId: String, funPayUrl: String) {
        closeMiniTab(tabId)
        loadMainUrl(funPayUrl)
    }

    fun openOrRestoreMiniBrowser() {
        val current = _uiState.value
        if (current.miniTabs.isEmpty()) {
            openInMiniBrowser(UrlUtils.DEFAULT_MINI_BROWSER_URL, openAsNewTab = true)
        } else {
            _uiState.update {
                it.copy(
                    miniBrowserMode = MiniBrowserMode.SHEET,
                    showHubSheet = false
                )
            }
        }
    }

    fun setMiniBrowserMode(mode: MiniBrowserMode) {
        _uiState.update { it.copy(miniBrowserMode = mode) }
    }

    fun toggleMiniBrowserExpanded() {
        _uiState.update { state ->
            val next = if (state.miniBrowserMode == MiniBrowserMode.EXPANDED) {
                MiniBrowserMode.SHEET
            } else {
                MiniBrowserMode.EXPANDED
            }
            state.copy(miniBrowserMode = next)
        }
    }

    fun minimizeMiniBrowser() {
        _uiState.update { it.copy(miniBrowserMode = MiniBrowserMode.MINIMIZED) }
    }

    fun closeMiniBrowserCompletely() {
        _uiState.update {
            it.copy(
                miniBrowserMode = MiniBrowserMode.HIDDEN,
                miniTabs = emptyList(),
                activeMiniTabId = null
            )
        }
    }

    fun selectMiniTab(tabId: String) {
        _uiState.update {
            it.copy(
                activeMiniTabId = tabId,
                miniBrowserMode = if (it.miniBrowserMode == MiniBrowserMode.MINIMIZED || it.miniBrowserMode == MiniBrowserMode.HIDDEN) {
                    MiniBrowserMode.SHEET
                } else it.miniBrowserMode
            )
        }
    }

    fun closeMiniTab(tabId: String) {
        _uiState.update { state ->
            val remaining = state.miniTabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                state.copy(
                    miniTabs = emptyList(),
                    activeMiniTabId = null,
                    miniBrowserMode = MiniBrowserMode.HIDDEN
                )
            } else {
                val nextActive = if (state.activeMiniTabId == tabId) {
                    remaining.last().id
                } else {
                    state.activeMiniTabId
                }
                state.copy(
                    miniTabs = remaining,
                    activeMiniTabId = nextActive
                )
            }
        }
    }

    fun navigateActiveMiniTab(rawInput: String) {
        val tabId = _uiState.value.activeMiniTabId ?: run {
            openInMiniBrowser(rawInput, openAsNewTab = true)
            return
        }
        val normalized = UrlUtils.normalizeUrlOrSearch(rawInput)
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = normalized,
                            hasError = false,
                            errorMessage = null,
                            isSecure = UrlUtils.isSecureUrl(normalized)
                        )
                    } else tab
                }
            )
        }
        _miniCommands.tryEmit(MiniWebCommand.LoadUrl(tabId, normalized))
    }

    fun reloadActiveMiniTab() {
        val tab = _uiState.value.activeMiniTab ?: return
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map {
                    if (it.id == tab.id) it.copy(hasError = false, errorMessage = null) else it
                }
            )
        }
        _miniCommands.tryEmit(MiniWebCommand.Reload(tab.id))
    }

    fun stopActiveMiniTab() {
        val tab = _uiState.value.activeMiniTab ?: return
        _miniCommands.tryEmit(MiniWebCommand.StopLoading(tab.id))
    }

    fun goMiniBack() {
        val tab = _uiState.value.activeMiniTab ?: return
        _miniCommands.tryEmit(MiniWebCommand.GoBack(tab.id))
    }

    fun goMiniForward() {
        val tab = _uiState.value.activeMiniTab ?: return
        _miniCommands.tryEmit(MiniWebCommand.GoForward(tab.id))
    }

    fun toggleMiniTabDesktopMode() {
        val tab = _uiState.value.activeMiniTab ?: return
        val nextDesktop = !tab.isDesktopMode
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map {
                    if (it.id == tab.id) it.copy(isDesktopMode = nextDesktop) else it
                }
            )
        }
        _miniCommands.tryEmit(MiniWebCommand.Reload(tab.id))
    }

    fun onMiniTabProgressChanged(tabId: String, progress: Int) {
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(progress = progress, isLoading = progress in 1..99)
                    } else tab
                }
            )
        }
    }

    fun onMiniTabPageStarted(tabId: String, url: String) {
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = url,
                            isLoading = true,
                            isSecure = UrlUtils.isSecureUrl(url),
                            hasError = false,
                            errorMessage = null
                        )
                    } else tab
                }
            )
        }
    }

    fun onMiniTabPageFinished(
        tabId: String,
        url: String,
        title: String?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            url = url,
                            title = title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractDomain(url),
                            progress = 100,
                            isLoading = false,
                            canGoBack = canGoBack,
                            canGoForward = canGoForward,
                            isSecure = UrlUtils.isSecureUrl(url)
                        )
                    } else tab
                }
            )
        }
    }

    fun onMiniTabError(tabId: String, error: String?) {
        _uiState.update { state ->
            state.copy(
                miniTabs = state.miniTabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            isLoading = false,
                            hasError = true,
                            errorMessage = error
                        )
                    } else tab
                }
            )
        }
    }

    // --- Bookmarks, Hub, & Settings ---

    fun setShowHubSheet(show: Boolean) {
        _uiState.update { it.copy(showHubSheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun isBookmarked(url: String): Boolean {
        return _uiState.value.bookmarks.any { it.url.equals(url, ignoreCase = true) }
    }

    fun toggleBookmark(title: String, url: String, category: String = "Закладка"): Boolean {
        val exists = isBookmarked(url)
        viewModelScope.launch {
            if (exists) {
                repository.removeBookmarkByUrl(url)
            } else {
                repository.addBookmark(title, url, category)
            }
        }
        return !exists
    }

    fun addCustomBookmark(title: String, url: String) {
        viewModelScope.launch {
            repository.addBookmark(title, url, "Своя")
        }
    }

    fun removeBookmark(id: String) {
        viewModelScope.launch {
            repository.removeBookmarkById(id)
        }
    }

    fun setAutoOpenExternal(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoOpenExternal(enabled) }
    }

    fun setMainDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMainDesktopMode(enabled)
            _mainCommands.tryEmit(MainWebCommand.Reload)
        }
    }

    fun setShowBottomNav(enabled: Boolean) {
        viewModelScope.launch { repository.setShowBottomNav(enabled) }
    }
}
