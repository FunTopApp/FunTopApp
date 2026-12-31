package com.example.cardinal

import android.content.Context
import android.content.Intent
import android.os.Build
import android.webkit.CookieManager
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.CardinalConfigState
import com.example.data.CardinalPluginsRepository
import com.example.data.PluginOrigin
import com.example.notifications.FunPayNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.cardinalEngineDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cardinal_engine_store"
)

object CardinalPythonRuntime {

    private object Keys {
        val MANUAL_GOLDEN_KEY = stringPreferencesKey("manual_golden_key")
        val TG_BOT_TOKEN = stringPreferencesKey("tg_bot_token")
        val TG_ADMIN_IDS = stringPreferencesKey("tg_admin_ids")
        val POLL_INTERVAL_SEC = intPreferencesKey("poll_interval_sec")

        val STARS_ENABLED = booleanPreferencesKey("stars_enabled")
        val STARS_KEYWORDS = stringPreferencesKey("stars_keywords")
        val STARS_API_URL = stringPreferencesKey("stars_api_url")
        val STARS_HTTP_METHOD = stringPreferencesKey("stars_http_method")
        val STARS_AUTH_HEADER = stringPreferencesKey("stars_auth_header")
        val STARS_BODY_TEMPLATE = stringPreferencesKey("stars_body_template")
        val STARS_ASK_FOR_USERNAME = booleanPreferencesKey("stars_ask_for_username")
        val STARS_ASK_REPLY = stringPreferencesKey("stars_ask_reply")
        val STARS_SUCCESS_REPLY = stringPreferencesKey("stars_success_reply")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    private val _status = MutableStateFlow(CardinalEngineStatus())
    val status: StateFlow<CardinalEngineStatus> = _status.asStateFlow()

    @Volatile
    private var hostModule: Any? = null

    fun engineConfigFlow(context: Context): Flow<CardinalEngineConfig> =
        context.applicationContext.cardinalEngineDataStore.data.map { prefs ->
            val defaults = StarsAutoDeliveryConfig()
            CardinalEngineConfig(
                manualGoldenKey = prefs[Keys.MANUAL_GOLDEN_KEY].orEmpty(),
                tgBotToken = prefs[Keys.TG_BOT_TOKEN].orEmpty(),
                tgAdminIds = prefs[Keys.TG_ADMIN_IDS].orEmpty(),
                pollIntervalSec = (prefs[Keys.POLL_INTERVAL_SEC] ?: 5).coerceIn(3, 60),
                starsConfig = StarsAutoDeliveryConfig(
                    enabled = prefs[Keys.STARS_ENABLED] ?: defaults.enabled,
                    keywords = prefs[Keys.STARS_KEYWORDS] ?: defaults.keywords,
                    apiUrl = prefs[Keys.STARS_API_URL] ?: defaults.apiUrl,
                    httpMethod = prefs[Keys.STARS_HTTP_METHOD] ?: defaults.httpMethod,
                    authHeader = prefs[Keys.STARS_AUTH_HEADER] ?: defaults.authHeader,
                    jsonBodyTemplate = prefs[Keys.STARS_BODY_TEMPLATE] ?: defaults.jsonBodyTemplate,
                    askForUsername = prefs[Keys.STARS_ASK_FOR_USERNAME] ?: defaults.askForUsername,
                    askReply = prefs[Keys.STARS_ASK_REPLY] ?: defaults.askReply,
                    successReply = prefs[Keys.STARS_SUCCESS_REPLY] ?: defaults.successReply
                )
            )
        }

    suspend fun saveEngineConfig(context: Context, cfg: CardinalEngineConfig) {
        context.applicationContext.cardinalEngineDataStore.edit { prefs ->
            prefs[Keys.MANUAL_GOLDEN_KEY] = cfg.manualGoldenKey.trim()
            prefs[Keys.TG_BOT_TOKEN] = cfg.tgBotToken.trim()
            prefs[Keys.TG_ADMIN_IDS] = cfg.tgAdminIds.trim()
            prefs[Keys.POLL_INTERVAL_SEC] = cfg.pollIntervalSec.coerceIn(3, 60)

            val sc = cfg.starsConfig
            prefs[Keys.STARS_ENABLED] = sc.enabled
            prefs[Keys.STARS_KEYWORDS] = sc.keywords.trim()
            prefs[Keys.STARS_API_URL] = sc.apiUrl.trim()
            prefs[Keys.STARS_HTTP_METHOD] = sc.httpMethod.trim().uppercase().ifBlank { "POST" }
            prefs[Keys.STARS_AUTH_HEADER] = sc.authHeader.trim()
            prefs[Keys.STARS_BODY_TEMPLATE] = sc.jsonBodyTemplate.trim()
            prefs[Keys.STARS_ASK_FOR_USERNAME] = sc.askForUsername
            prefs[Keys.STARS_ASK_REPLY] = sc.askReply.trim()
            prefs[Keys.STARS_SUCCESS_REPLY] = sc.successReply.trim()
        }
        // Hot-update running Python engine if active
        if (_status.value.isRunning) {
            pushLiveRuntimeConfig(context)
        }
    }

    fun getCardinalBaseDir(context: Context): File =
        File(context.filesDir, "cardinal").apply {
            mkdirs()
            File(this, "plugins").mkdirs()
            File(this, "configs").mkdirs()
            File(this, "storage/plugins").mkdirs()
            File(this, "storage/cache").mkdirs()
        }

    fun extractGoldenKeyFromWebView(): String {
        return runCatching {
            val raw = CookieManager.getInstance().getCookie("https://funpay.com")
                ?: CookieManager.getInstance().getCookie("https://funpay.com/")
                ?: return@runCatching ""
            raw.split(";")
                .map { it.trim() }
                .firstOrNull { it.startsWith("golden_key=") }
                ?.substringAfter("golden_key=")
                ?.trim()
                .orEmpty()
        }.getOrDefault("")
    }

    fun refreshWebViewKeyStatus() {
        val found = extractGoldenKeyFromWebView().isNotBlank()
        _status.update { it.copy(hasGoldenKeyInWebView = found) }
    }

    private fun ensurePythonStarted(context: Context): com.chaquo.python.PyObject? {
        return runCatching {
            val appCtx = context.applicationContext
            if (!com.chaquo.python.Python.isStarted()) {
                com.chaquo.python.Python.start(
                    com.chaquo.python.android.AndroidPlatform(appCtx)
                )
            }
            val py = com.chaquo.python.Python.getInstance()
            val mod = py.getModule("cardinal_host")
            hostModule = mod
            mod
        }.onFailure { err ->
            _status.update {
                it.copy(
                    available = false,
                    lastError = "Python runtime недоступен: ${err.localizedMessage ?: err.javaClass.simpleName}"
                )
            }
        }.getOrNull()
    }

    fun syncPythonPluginFiles(context: Context, cardinalConfig: CardinalConfigState): Map<String, Boolean> {
        val pluginsDir = File(getCardinalBaseDir(context), "plugins").apply { mkdirs() }
        val expectedFiles = mutableSetOf<String>()
        val enabledMap = mutableMapOf<String, Boolean>()

        cardinalConfig.plugins
            .filter { !it.isBuiltIn && it.origin == PluginOrigin.CARDINAL_PY && it.importedPythonSource.isNotBlank() }
            .forEach { plugin ->
                val safeId = sanitizePluginId(plugin.id)
                val fileName = "$safeId.py"
                expectedFiles.add(fileName)
                enabledMap[safeId] = plugin.enabled
                val target = File(pluginsDir, fileName)
                if (!target.exists() || target.readText(Charsets.UTF_8) != plugin.importedPythonSource) {
                    runCatching { target.writeText(plugin.importedPythonSource, Charsets.UTF_8) }
                }
            }

        pluginsDir.listFiles { f -> f.isFile && f.extension == "py" }?.forEach { existing ->
            if (existing.name !in expectedFiles) {
                runCatching { existing.delete() }
            }
        }
        return enabledMap
    }

    private fun sanitizePluginId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_]"), "_").ifBlank { "plugin" }

    private fun buildRuntimeConfigJson(
        engineCfg: CardinalEngineConfig,
        cardinalCfg: CardinalConfigState,
        enabledMap: Map<String, Boolean>
    ): String {
        val effectiveGoldenKey = engineCfg.manualGoldenKey.ifBlank { extractGoldenKeyFromWebView() }
        val pluginsById = cardinalCfg.plugins.associateBy { it.id }

        val rulesArr = JSONArray()
        cardinalCfg.autoResponseRules.forEach { r ->
            rulesArr.put(JSONObject().apply {
                put("trigger", r.trigger)
                put("reply", r.reply)
            })
        }

        val lotsArr = JSONArray()
        cardinalCfg.autoDeliveryLots.forEach { lot ->
            val items = JSONArray()
            lot.items.forEach { items.put(it) }
            lotsArr.put(JSONObject().apply {
                put("lotKeyword", lot.lotKeyword)
                put("items", items)
            })
        }

        val sc = engineCfg.starsConfig
        val starsJson = JSONObject().apply {
            put("enabled", sc.enabled)
            put("keywords", sc.keywords)
            put("apiUrl", sc.apiUrl)
            put("httpMethod", sc.httpMethod)
            put("authHeader", sc.authHeader)
            put("jsonBodyTemplate", sc.jsonBodyTemplate)
            put("askForUsername", sc.askForUsername)
            put("askReply", sc.askReply)
            put("successReply", sc.successReply)
        }

        val emapJson = JSONObject()
        enabledMap.forEach { (k, v) -> emapJson.put(k, v) }

        return JSONObject().apply {
            put("goldenKey", effectiveGoldenKey)
            put("tgToken", engineCfg.tgBotToken)
            put("tgAdminIds", engineCfg.tgAdminIds)
            put("pollIntervalSec", engineCfg.pollIntervalSec)
            put("autoRaiseEnabled", pluginsById[CardinalPluginsRepository.PLUGIN_AUTO_RAISE]?.enabled ?: false)
            put("autoRaiseIntervalSec", pluginsById[CardinalPluginsRepository.PLUGIN_AUTO_RAISE]?.intervalSeconds ?: 3600)
            put("alwaysOnlineEnabled", pluginsById[CardinalPluginsRepository.PLUGIN_ALWAYS_ONLINE]?.enabled ?: false)
            put("alwaysOnlineIntervalSec", pluginsById[CardinalPluginsRepository.PLUGIN_ALWAYS_ONLINE]?.intervalSeconds ?: 60)
            put("autoResponseEnabled", pluginsById[CardinalPluginsRepository.PLUGIN_AUTO_RESPONSE]?.enabled ?: false)
            put("autoDeliveryEnabled", pluginsById[CardinalPluginsRepository.PLUGIN_AUTO_DELIVERY]?.enabled ?: false)
            put("autoResponseRules", rulesArr)
            put("autoDeliveryLots", lotsArr)
            put("starsConfig", starsJson)
            put("pluginEnabledMap", emapJson)
        }.toString()
    }

    fun startService(context: Context) {
        val intent = Intent(context.applicationContext, CardinalForegroundService::class.java).apply {
            action = CardinalForegroundService.ACTION_START
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            } else {
                context.applicationContext.startService(intent)
            }
        }
    }

    fun stopService(context: Context) {
        val intent = Intent(context.applicationContext, CardinalForegroundService::class.java).apply {
            action = CardinalForegroundService.ACTION_STOP
        }
        runCatching {
            context.applicationContext.startService(intent)
        }
        stopEngineInternal()
    }

    fun startEngineInternal(context: Context) {
        scope.launch {
            _status.update { it.copy(isStarting = true, lastError = "") }
            val mod = ensurePythonStarted(context) ?: run {
                _status.update { it.copy(isStarting = false) }
                return@launch
            }
            val engineCfg = engineConfigFlow(context).first()
            val cardinalRepo = CardinalPluginsRepository(context.applicationContext)
            val cardinalCfg = cardinalRepo.configFlow.first()
            val enabledMap = syncPythonPluginFiles(context, cardinalCfg)
            val baseDir = getCardinalBaseDir(context).absolutePath
            val json = buildRuntimeConfigJson(engineCfg, cardinalCfg, enabledMap)

            runCatching {
                mod.callAttr("start_engine", baseDir, json)
            }.onFailure { err ->
                _status.update {
                    it.copy(
                        isStarting = false,
                        isRunning = false,
                        lastError = err.localizedMessage ?: "Ошибка старта Python-движка"
                    )
                }
            }
            startPolling(context.applicationContext, cardinalRepo)
        }
    }

    fun stopEngineInternal() {
        scope.launch {
            val mod = hostModule as? com.chaquo.python.PyObject
            runCatching { mod?.callAttr("stop_engine") }
            pollJob?.cancel()
            pollJob = null
            _status.update {
                it.copy(
                    isRunning = false,
                    isStarting = false,
                    tgBotActive = false
                )
            }
        }
    }

    fun pushLiveRuntimeConfig(context: Context) {
        scope.launch {
            val mod = hostModule as? com.chaquo.python.PyObject ?: return@launch
            val engineCfg = engineConfigFlow(context).first()
            val cardinalCfg = CardinalPluginsRepository(context.applicationContext).configFlow.first()
            val enabledMap = syncPythonPluginFiles(context, cardinalCfg)
            val json = buildRuntimeConfigJson(engineCfg, cardinalCfg, enabledMap)
            runCatching { mod.callAttr("update_runtime_config", json) }
        }
    }

    fun reloadPlugins(context: Context, onResult: (String) -> Unit) {
        scope.launch {
            val mod = hostModule as? com.chaquo.python.PyObject
            if (mod == null) {
                onResult("Сначала запустите Cardinal Python 3.11")
                return@launch
            }
            val cardinalCfg = CardinalPluginsRepository(context.applicationContext).configFlow.first()
            val enabledMap = syncPythonPluginFiles(context, cardinalCfg)
            val emapJson = JSONObject().apply { enabledMap.forEach { (k, v) -> put(k, v) } }.toString()
            val res = runCatching {
                val raw = mod.callAttr("reload_plugins", emapJson).toString()
                val obj = JSONObject(raw)
                if (obj.optBoolean("ok")) {
                    val count = obj.optJSONArray("plugins")?.length() ?: 0
                    "Плагины перезагружены: $count"
                } else {
                    obj.optString("error", "Ошибка перезагрузки")
                }
            }.getOrElse { "Ошибка: ${it.localizedMessage}" }
            onResult(res)
        }
    }

    fun triggerRaiseNow(context: Context, onResult: (String) -> Unit) {
        scope.launch {
            val mod = hostModule as? com.chaquo.python.PyObject
            if (mod == null || !_status.value.isRunning) {
                onResult("Движок Cardinal не запущен")
                return@launch
            }
            val msg = runCatching {
                val raw = mod.callAttr("trigger_raise_now").toString()
                val obj = JSONObject(raw)
                if (obj.optBoolean("ok")) {
                    val arr = obj.optJSONArray("results")
                    if (arr != null && arr.length() > 0) arr.optString(0) else "Запрос поднятия отправлен"
                } else {
                    obj.optString("error", "Ошибка поднятия")
                }
            }.getOrElse { "Ошибка: ${it.localizedMessage}" }
            onResult(msg)
        }
    }

    fun testTelegramBot(context: Context, token: String, adminIds: String, onResult: (String) -> Unit) {
        scope.launch {
            val mod = ensurePythonStarted(context)
            if (mod == null) {
                onResult("Python-движок недоступен")
                return@launch
            }
            val msg = runCatching {
                val raw = mod.callAttr("test_telegram", token, adminIds).toString()
                val obj = JSONObject(raw)
                if (obj.optBoolean("ok")) {
                    val user = obj.optString("botUsername")
                    val sent = obj.optInt("notifiedAdmins")
                    "✅ Бот @$user подключён (тест отправлен: $sent)"
                } else {
                    "Ошибка TG: ${obj.optString("error")}"
                }
            }.getOrElse { "Ошибка: ${it.localizedMessage}" }
            onResult(msg)
        }
    }

    fun testStarsApi(context: Context, starsCfg: StarsAutoDeliveryConfig, onResult: (String) -> Unit) {
        scope.launch {
            val mod = ensurePythonStarted(context)
            if (mod == null) {
                onResult("Python-движок недоступен")
                return@launch
            }
            val json = JSONObject().apply {
                put("apiUrl", starsCfg.apiUrl)
                put("httpMethod", starsCfg.httpMethod)
                put("authHeader", starsCfg.authHeader)
                put("jsonBodyTemplate", starsCfg.jsonBodyTemplate)
            }.toString()
            val msg = runCatching {
                val raw = mod.callAttr("test_stars_api", json).toString()
                val obj = JSONObject(raw)
                val code = obj.optInt("statusCode", 0)
                if (obj.optBoolean("ok")) {
                    "✅ API ответил HTTP $code"
                } else {
                    val err = obj.optString("error").ifBlank { "HTTP $code: ${obj.optString("preview")}" }
                    "Ошибка API: $err"
                }
            }.getOrElse { "Ошибка: ${it.localizedMessage}" }
            onResult(msg)
        }
    }

    private fun startPolling(appContext: Context, repo: CardinalPluginsRepository) {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                val mod = hostModule as? com.chaquo.python.PyObject ?: break
                runCatching {
                    val raw = mod.callAttr("poll_state_json").toString()
                    val obj = JSONObject(raw)
                    val pStatuses = mutableListOf<CardinalPythonPluginStatus>()
                    val pArr = obj.optJSONArray("pluginStatuses")
                    if (pArr != null) {
                        for (i in 0 until pArr.length()) {
                            val po = pArr.getJSONObject(i)
                            pStatuses.add(
                                CardinalPythonPluginStatus(
                                    id = po.optString("id"),
                                    name = po.optString("name"),
                                    version = po.optString("version"),
                                    ok = po.optBoolean("ok"),
                                    error = po.optString("error")
                                )
                            )
                        }
                    }
                    _status.update {
                        it.copy(
                            available = true,
                            isRunning = obj.optBoolean("running"),
                            isStarting = obj.optBoolean("starting"),
                            pythonVersion = obj.optString("pythonVersion", it.pythonVersion),
                            username = obj.optString("username"),
                            userId = obj.optInt("userId"),
                            balanceText = obj.optString("balanceText"),
                            activeSales = obj.optInt("activeSales"),
                            activePurchases = obj.optInt("activePurchases"),
                            loadedPlugins = obj.optInt("loadedPlugins"),
                            pluginErrors = obj.optInt("pluginErrors"),
                            activeHooks = obj.optInt("activeHooks"),
                            eventsProcessed = obj.optInt("eventsProcessed"),
                            tgBotActive = obj.optBoolean("tgBotActive"),
                            hasGoldenKeyInWebView = extractGoldenKeyFromWebView().isNotBlank(),
                            lastError = obj.optString("lastError"),
                            lastSyncMs = obj.optLong("lastSyncMs"),
                            pluginStatuses = pStatuses
                        )
                    }

                    val logsArr = obj.optJSONArray("logs")
                    if (logsArr != null) {
                        for (i in 0 until logsArr.length()) {
                            val lo = logsArr.getJSONObject(i)
                            repo.appendLog(
                                pluginName = lo.optString("pluginName", "Cardinal"),
                                level = lo.optString("level", "INFO"),
                                message = lo.optString("message", "")
                            )
                        }
                    }

                    val notifArr = obj.optJSONArray("notifications")
                    if (notifArr != null) {
                        for (i in 0 until notifArr.length()) {
                            val no = notifArr.getJSONObject(i)
                            FunPayNotificationHelper.showSiteNotification(
                                context = appContext,
                                title = no.optString("title", "Cardinal"),
                                body = no.optString("body", ""),
                                targetUrl = no.optString("targetUrl", "https://funpay.com/orders/trade"),
                                dedupKey = "cardinal_py_${no.optLong("ts")}_${no.optString("title")}"
                            )
                        }
                    }
                }
                delay(1500L)
            }
        }
    }
}
