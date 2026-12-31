package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cardinal.CardinalEngineConfig
import com.example.cardinal.CardinalEngineStatus
import com.example.cardinal.CardinalPythonRuntime
import com.example.cardinal.StarsAutoDeliveryConfig
import com.example.data.AppSettings
import com.example.data.BookmarkItem
import com.example.data.CardinalConfigState
import com.example.data.CardinalPlugin
import com.example.data.CardinalPluginsRepository
import com.example.data.FunPayPreferencesRepository
import com.example.data.FunPaySection
import com.example.data.LiteBotConfigState
import com.example.data.LiteBotOrderRecord
import com.example.data.LiteBotRepository
import com.example.data.LiteBotTheme
import com.example.data.MiniBrowserMode
import com.example.data.MiniTabState
import com.example.data.NicknameEffect
import com.example.data.ParsedCardinalBundle
import com.example.data.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.util.UUID

sealed interface MainWebCommand {
    data class LoadUrl(val url: String) : MainWebCommand
    data object Reload : MainWebCommand
    data object StopLoading : MainWebCommand
    data object GoBack : MainWebCommand
    data object GoForward : MainWebCommand
    data class EvaluateJs(val script: String) : MainWebCommand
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
    val showPluginsSheet: Boolean = false,
    val showLiteBotSheet: Boolean = false,
    val cardinalConfig: CardinalConfigState = CardinalPluginsRepository.defaultConfigState(),
    val cardinalEngineConfig: CardinalEngineConfig = CardinalEngineConfig(),
    val cardinalEngineStatus: CardinalEngineStatus = CardinalEngineStatus(),
    val androidPushError: String? = null,
    val liteBotConfig: LiteBotConfigState = LiteBotConfigState(),
    val isInitialUrlLoaded: Boolean = false
) {
    val activeMiniTab: MiniTabState?
        get() = miniTabs.firstOrNull { it.id == activeMiniTabId } ?: miniTabs.lastOrNull()
}

class FunPayViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FunPayPreferencesRepository(application.applicationContext)
    private val cardinalRepository = CardinalPluginsRepository(application.applicationContext)
    private val liteBotRepository = LiteBotRepository(application.applicationContext)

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
        viewModelScope.launch {
            cardinalRepository.configFlow.collect { cardinalConfig ->
                _uiState.update { it.copy(cardinalConfig = cardinalConfig) }
            }
        }
        viewModelScope.launch {
            liteBotRepository.configFlow.collect { liteBotConfig ->
                _uiState.update { it.copy(liteBotConfig = liteBotConfig) }
            }
        }
        viewModelScope.launch {
            CardinalPythonRuntime.engineConfigFlow(getApplication()).collect { engineCfg ->
                _uiState.update { it.copy(cardinalEngineConfig = engineCfg) }
            }
        }
        viewModelScope.launch {
            CardinalPythonRuntime.status.collect { engineStatus ->
                _uiState.update { it.copy(cardinalEngineStatus = engineStatus) }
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

    fun saveMainUrlSnapshot(url: String?) {
        if (!url.isNullOrBlank()) {
            viewModelScope.launch {
                repository.saveLastMainUrl(url)
            }
        }
    }

    fun onMainUrlVisited(url: String) {
        _uiState.update {
            it.copy(
                mainUrl = url,
                activeSection = UrlUtils.detectSection(url)
            )
        }
        saveMainUrlSnapshot(url)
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
        runCatching { CookieManager.getInstance().flush() }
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
        runCatching { CookieManager.getInstance().flush() }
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
        runCatching { CookieManager.getInstance().flush() }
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

    // --- Cardinal Plugins Management ---

    fun setShowPluginsSheet(show: Boolean) {
        if (show) {
            CardinalPythonRuntime.refreshWebViewKeyStatus()
        }
        _uiState.update { it.copy(showPluginsSheet = show) }
    }

    fun saveCardinalEngineConfig(config: CardinalEngineConfig) {
        viewModelScope.launch {
            CardinalPythonRuntime.saveEngineConfig(getApplication(), config)
            cardinalRepository.appendLog("Cardinal Engine", "INFO", "Настройки движка сохранены")
        }
    }

    fun startCardinalEngine() {
        CardinalPythonRuntime.startService(getApplication())
    }

    fun stopCardinalEngine() {
        CardinalPythonRuntime.stopService(getApplication())
    }

    fun reloadCardinalPythonPlugins(onResult: (String) -> Unit) {
        CardinalPythonRuntime.reloadPlugins(getApplication()) { msg ->
            viewModelScope.launch(Dispatchers.Main) { onResult(msg) }
        }
    }

    fun raiseLotsViaCardinalEngine(onResult: (String) -> Unit) {
        CardinalPythonRuntime.triggerRaiseNow(getApplication()) { msg ->
            viewModelScope.launch(Dispatchers.Main) { onResult(msg) }
        }
    }

    fun testCardinalTelegramBot(token: String, adminIds: String, onResult: (String) -> Unit) {
        CardinalPythonRuntime.testTelegramBot(getApplication(), token, adminIds) { msg ->
            viewModelScope.launch(Dispatchers.Main) { onResult(msg) }
        }
    }

    fun testCardinalStarsApi(starsCfg: StarsAutoDeliveryConfig, onResult: (String) -> Unit) {
        CardinalPythonRuntime.testStarsApi(getApplication(), starsCfg) { msg ->
            viewModelScope.launch(Dispatchers.Main) { onResult(msg) }
        }
    }

    fun setAndroidPushError(error: String?) {
        _uiState.update { it.copy(androidPushError = error) }
    }

    fun toggleCardinalPlugin(pluginId: String, enabled: Boolean) {
        val pluginName = _uiState.value.cardinalConfig.plugins
            .firstOrNull { it.id == pluginId }?.name ?: pluginId
        viewModelScope.launch {
            cardinalRepository.togglePlugin(pluginId, enabled)
            cardinalRepository.appendLog(
                pluginName,
                "INFO",
                if (enabled) "Плагин включён" else "Плагин выключен"
            )
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun updateCardinalInterval(pluginId: String, seconds: Int) {
        viewModelScope.launch {
            cardinalRepository.updatePluginInterval(pluginId, seconds)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun triggerAutoRaiseNow() {
        _mainCommands.tryEmit(
            MainWebCommand.EvaluateJs("if (window.__funTopRunAutoRaiseNow) { window.__funTopRunAutoRaiseNow(true); }")
        )
    }

    fun addAutoResponseRule(trigger: String, reply: String) {
        viewModelScope.launch {
            cardinalRepository.addAutoResponseRule(trigger, reply)
            cardinalRepository.appendLog("Автоответчик", "INFO", "Добавлено правило: $trigger")
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun removeAutoResponseRule(ruleId: String) {
        viewModelScope.launch {
            cardinalRepository.removeAutoResponseRule(ruleId)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun addAutoDeliveryLot(keyword: String, rawItems: String) {
        viewModelScope.launch {
            cardinalRepository.addOrUpdateAutoDeliveryLot(keyword, rawItems)
            cardinalRepository.appendLog("Автовыдача", "INFO", "Обновлена база по ключу «$keyword»")
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun removeAutoDeliveryLot(lotId: String) {
        viewModelScope.launch {
            cardinalRepository.removeAutoDeliveryLot(lotId)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun consumeAutoDelivery(lotKeyword: String, deliveredLine: String) {
        viewModelScope.launch {
            cardinalRepository.consumeAutoDeliveryItem(lotKeyword, deliveredLine)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun addChatMacro(label: String, message: String) {
        viewModelScope.launch { cardinalRepository.addChatMacro(label, message) }
    }

    fun removeChatMacro(macroId: String) {
        viewModelScope.launch { cardinalRepository.removeChatMacro(macroId) }
    }

    fun setCommissionPercent(percent: Double) {
        viewModelScope.launch { cardinalRepository.setCommissionPercent(percent) }
    }

    fun updateCustomPluginJs(pluginId: String, jsCode: String) {
        viewModelScope.launch {
            cardinalRepository.updateCustomPluginJs(pluginId, jsCode)
            cardinalRepository.appendLog("JS Плагин", "INFO", "Код плагина обновлён")
        }
    }

    fun importCardinalBundle(bundle: ParsedCardinalBundle) {
        viewModelScope.launch {
            cardinalRepository.addCustomPlugin(bundle.plugin)
            val existingTriggers = _uiState.value.cardinalConfig.autoResponseRules
                .map { it.trigger.trim().lowercase() }
                .toMutableSet()
            var addedRules = 0
            bundle.extractedRules.forEach { rule ->
                val norm = rule.trigger.trim().lowercase()
                if (norm.isNotBlank() && existingTriggers.add(norm)) {
                    cardinalRepository.addAutoResponseRule(rule.trigger, rule.reply)
                    addedRules++
                }
            }
            val msg = if (addedRules > 0) {
                "Плагин автоматически встроен (+$addedRules правил в автоответчик)"
            } else {
                "Плагин установлен и автоматически встроен"
            }
            cardinalRepository.appendLog(bundle.plugin.name, "SUCCESS", msg)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun removeCustomPlugin(pluginId: String) {
        viewModelScope.launch {
            cardinalRepository.removeCustomPlugin(pluginId)
            CardinalPythonRuntime.pushLiveRuntimeConfig(getApplication())
        }
    }

    fun appendCardinalLog(pluginName: String, level: String, message: String) {
        viewModelScope.launch { cardinalRepository.appendLog(pluginName, level, message) }
    }

    fun recordCardinalStat(pluginId: String) {
        viewModelScope.launch { cardinalRepository.incrementPluginStat(pluginId) }
    }

    fun clearCardinalLogs() {
        viewModelScope.launch { cardinalRepository.clearLogs() }
    }

    // --- FunPay Lite Bot Management ---

    fun setShowLiteBotSheet(show: Boolean) {
        _uiState.update { it.copy(showLiteBotSheet = show) }
    }

    fun selectLiteBotTheme(theme: LiteBotTheme) {
        viewModelScope.launch {
            liteBotRepository.selectTheme(theme)
            cardinalRepository.appendLog("Lite Bot", "INFO", "Выбрана тема: ${theme.title}")
        }
    }

    fun setLiteBotSnowfall(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setSnowfallEnabled(enabled) }
    }

    fun setLiteBotHideBalance(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setHideBalance(enabled) }
    }

    fun setLiteBotHighlightOwnLots(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setHighlightOwnLots(enabled) }
    }

    fun setLiteBotShowRealPrices(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setShowRealPrices(enabled) }
    }

    fun setLiteBotCopyOrderId(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setCopyOrderId(enabled) }
    }

    fun setLiteBotEmojiBar(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setEmojiBar(enabled) }
    }

    fun setLiteBotWelcomeMessage(enabled: Boolean, text: String?) {
        viewModelScope.launch { liteBotRepository.setWelcomeMessage(enabled, text) }
    }

    fun setLiteBotAfterConfirmReply(enabled: Boolean, text: String?) {
        viewModelScope.launch { liteBotRepository.setAfterConfirmReply(enabled, text) }
    }

    fun setLiteBotReviewAutoReply(enabled: Boolean, text: String?) {
        viewModelScope.launch { liteBotRepository.setReviewAutoReply(enabled, text) }
    }

    fun setLiteBotCommissionPercent(percent: Double) {
        viewModelScope.launch { liteBotRepository.setCommissionPercent(percent) }
    }

    fun setLiteBotNicknameEffect(effect: NicknameEffect) {
        viewModelScope.launch { liteBotRepository.setNicknameEffect(effect) }
    }

    fun setLiteBotBackgroundDim(percent: Int) {
        viewModelScope.launch { liteBotRepository.setBackgroundDimPercent(percent) }
    }

    fun setLiteBotUseWillPay(enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setUseWillPay(enabled) }
    }

    fun setLiteBotWithdrawFeePercent(percent: Double) {
        viewModelScope.launch { liteBotRepository.setWithdrawFeePercent(percent) }
    }

    fun setLiteBotAfkMode(enabled: Boolean, text: String?) {
        viewModelScope.launch { liteBotRepository.setAfkMode(enabled, text) }
    }

    fun setLiteBotReviewChatAutoReply(enabled: Boolean, text: String?) {
        viewModelScope.launch { liteBotRepository.setReviewChatAutoReply(enabled, text) }
    }

    fun setLiteBotFeatureToggle(key: String, enabled: Boolean) {
        viewModelScope.launch { liteBotRepository.setFeatureToggle(key, enabled) }
    }

    fun setLiteBotCustomWallpaper(uri: Uri, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                val resolver = getApplication<Application>().contentResolver
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching false
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return@runCatching false
                val maxSide = 1280
                val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
                val scaled = if (scale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    decoded
                }
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                liteBotRepository.saveCustomWallpaperBytes(out.toByteArray())
                true
            }.getOrDefault(false)
            launch(Dispatchers.Main) {
                onComplete(saved)
            }
        }
    }

    fun clearLiteBotCustomWallpaper() {
        viewModelScope.launch { liteBotRepository.clearCustomWallpaper() }
    }

    fun onLiteBotOrdersScanned(rawJson: String) {
        viewModelScope.launch {
            val parsed = runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val orderId = o.optString("orderId", "").trim()
                        if (orderId.isNotBlank()) {
                            add(
                                LiteBotOrderRecord(
                                    orderId = orderId,
                                    title = o.optString("title", ""),
                                    counterparty = o.optString("counterparty", ""),
                                    amountText = o.optString("amountText", ""),
                                    amountNumeric = o.optDouble("amountNumeric", 0.0),
                                    status = o.optString("status", ""),
                                    dateText = o.optString("dateText", ""),
                                    isSale = o.optBoolean("isSale", true)
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) {
                liteBotRepository.mergeScannedOrders(parsed)
            }
        }
    }

    fun clearLiteBotScannedOrders() {
        viewModelScope.launch { liteBotRepository.clearScannedOrders() }
    }
}
