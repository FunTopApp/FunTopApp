package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.funPayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "funpay_mini_prefs"
)

class FunPayPreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_OPEN_EXTERNAL = booleanPreferencesKey("auto_open_external_in_mini")
        val MAIN_DESKTOP_MODE = booleanPreferencesKey("main_desktop_mode")
        val SHOW_BOTTOM_NAV = booleanPreferencesKey("show_bottom_nav")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val BOOKMARKS_INITIALIZED = booleanPreferencesKey("bookmarks_initialized")
        val LAST_MAIN_URL = stringPreferencesKey("last_main_url")
    }

    val settingsFlow: Flow<AppSettings> = context.funPayDataStore.data.map { prefs ->
        AppSettings(
            autoOpenExternalInMiniBrowser = prefs[Keys.AUTO_OPEN_EXTERNAL] ?: true,
            mainDesktopMode = prefs[Keys.MAIN_DESKTOP_MODE] ?: false,
            showBottomNav = prefs[Keys.SHOW_BOTTOM_NAV] ?: true
        )
    }

    val bookmarksFlow: Flow<List<BookmarkItem>> = context.funPayDataStore.data.map { prefs ->
        val initialized = prefs[Keys.BOOKMARKS_INITIALIZED] ?: false
        val raw = prefs[Keys.BOOKMARKS_JSON]
        if (!initialized && raw == null) {
            defaultFunPayShortcuts()
        } else {
            parseBookmarks(raw.orEmpty())
        }
    }

    val lastMainUrlFlow: Flow<String> = context.funPayDataStore.data.map { prefs ->
        prefs[Keys.LAST_MAIN_URL]?.takeIf { it.isNotBlank() } ?: UrlUtils.FUNPAY_HOME_URL
    }

    suspend fun setAutoOpenExternal(enabled: Boolean) {
        context.funPayDataStore.edit { it[Keys.AUTO_OPEN_EXTERNAL] = enabled }
    }

    suspend fun setMainDesktopMode(enabled: Boolean) {
        context.funPayDataStore.edit { it[Keys.MAIN_DESKTOP_MODE] = enabled }
    }

    suspend fun setShowBottomNav(enabled: Boolean) {
        context.funPayDataStore.edit { it[Keys.SHOW_BOTTOM_NAV] = enabled }
    }

    suspend fun saveLastMainUrl(url: String) {
        if (UrlUtils.isFunPayHost(url) && UrlUtils.isHttpOrHttps(url)) {
            context.funPayDataStore.edit { it[Keys.LAST_MAIN_URL] = url }
        }
    }

    suspend fun addBookmark(title: String, url: String, category: String = "Закладка") {
        val cleanUrl = UrlUtils.normalizeUrlOrSearch(url)
        val cleanTitle = title.trim().ifBlank { UrlUtils.extractDomain(cleanUrl) }
        context.funPayDataStore.edit { prefs ->
            val current = currentBookmarksFromPrefs(prefs).toMutableList()
            if (current.none { it.url.equals(cleanUrl, ignoreCase = true) }) {
                current.add(
                    0,
                    BookmarkItem(
                        id = UUID.randomUUID().toString(),
                        title = cleanTitle,
                        url = cleanUrl,
                        category = category
                    )
                )
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(current)
            prefs[Keys.BOOKMARKS_INITIALIZED] = true
        }
    }

    suspend fun removeBookmarkById(id: String) {
        context.funPayDataStore.edit { prefs ->
            val current = currentBookmarksFromPrefs(prefs).filterNot { it.id == id }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(current)
            prefs[Keys.BOOKMARKS_INITIALIZED] = true
        }
    }

    suspend fun removeBookmarkByUrl(url: String) {
        context.funPayDataStore.edit { prefs ->
            val current = currentBookmarksFromPrefs(prefs).filterNot {
                it.url.equals(url, ignoreCase = true)
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(current)
            prefs[Keys.BOOKMARKS_INITIALIZED] = true
        }
    }

    private fun currentBookmarksFromPrefs(prefs: Preferences): List<BookmarkItem> {
        val initialized = prefs[Keys.BOOKMARKS_INITIALIZED] ?: false
        val raw = prefs[Keys.BOOKMARKS_JSON]
        return if (!initialized && raw == null) {
            defaultFunPayShortcuts()
        } else {
            parseBookmarks(raw.orEmpty())
        }
    }

    private fun encodeBookmarks(items: List<BookmarkItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("url", item.url)
            obj.put("category", item.category)
            obj.put("createdAt", item.createdAt)
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseBookmarks(raw: String): List<BookmarkItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        BookmarkItem(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            title = obj.optString("title", "FunPay"),
                            url = obj.optString("url", UrlUtils.FUNPAY_HOME_URL),
                            category = obj.optString("category", "Закладка"),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun defaultFunPayShortcuts(): List<BookmarkItem> = listOf(
            BookmarkItem(
                id = "preset_balance",
                title = "Баланс и финансы",
                url = "https://funpay.com/account/balance",
                category = "FunPay"
            ),
            BookmarkItem(
                id = "preset_rules",
                title = "Правила FunPay",
                url = "https://funpay.com/trade/info",
                category = "FunPay"
            ),
            BookmarkItem(
                id = "preset_support",
                title = "Поддержка FunPay",
                url = "https://support.funpay.com/",
                category = "Поддержка"
            ),
            BookmarkItem(
                id = "preset_home",
                title = "Главная FunPay",
                url = "https://funpay.com/",
                category = "FunPay"
            )
        )
    }
}
