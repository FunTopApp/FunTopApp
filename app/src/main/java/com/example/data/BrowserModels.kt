package com.example.data

import java.net.URI
import java.net.URLEncoder

enum class FunPaySection(val url: String, val label: String) {
    CATALOG("https://funpay.com/", "Каталог"),
    CHAT("https://funpay.com/chat/", "Чаты"),
    ORDERS("https://funpay.com/orders/", "Покупки"),
    SALES("https://funpay.com/orders/trade", "Продажи")
}

enum class MiniBrowserMode {
    HIDDEN,
    SHEET,
    EXPANDED,
    MINIMIZED
}

data class BookmarkItem(
    val id: String,
    val title: String,
    val url: String,
    val category: String = "Закладка",
    val createdAt: Long = System.currentTimeMillis()
)

data class MiniTabState(
    val id: String,
    val url: String,
    val title: String = "Загрузка…",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isSecure: Boolean = true,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val returnToMainOnFunPay: Boolean = false
)

data class AppSettings(
    val autoOpenExternalInMiniBrowser: Boolean = true,
    val mainDesktopMode: Boolean = false,
    val showBottomNav: Boolean = true
)

object UrlUtils {
    const val FUNPAY_HOME_URL = "https://funpay.com/"
    const val DEFAULT_MINI_BROWSER_URL = "https://funpay.com/lots/"

    private val PAYMENT_HOST_KEYWORDS = listOf(
        "yookassa", "yoomoney", "qiwi", "robokassa", "cloudpayments",
        "unitpay", "paymaster", "freekassa", "fkwallet", "cardlink",
        "lava.", "enot.", "cryptocloud", "wata.", "platega",
        "sberbank", "sberpay", "tinkoff", "tbank", "alfabank",
        "qr.nspk.ru", "nspk.ru", "stripe", "paypal", "payok",
        "aaio", "palych", "payselection", "heleket", "oplata",
        "checkout", "billing"
    )

    fun isFunPayHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == "funpay.com" || host.endsWith(".funpay.com")
    }

    fun isPaymentUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase().orEmpty()
        val path = parsed.path?.lowercase().orEmpty()
        val query = parsed.query?.lowercase().orEmpty()

        if (host.startsWith("pay.") || host.contains(".pay.") || host.startsWith("sbp.")) {
            return true
        }
        if (PAYMENT_HOST_KEYWORDS.any { host.contains(it) }) {
            return true
        }
        val paymentPath = path.startsWith("/pay") ||
            path.contains("/pay/") ||
            path.endsWith("/pay") ||
            path.contains("/payment") ||
            path.contains("/checkout") ||
            path.contains("/invoice")
        if (paymentPath) {
            if (isFunPayHost(url) && path.startsWith("/account")) return false
            return true
        }

        return query.contains("payment_id=") || query.contains("pay_id=")
    }

    fun shouldOpenInMiniBrowser(url: String?, openExternalInMiniBrowser: Boolean): Boolean {
        if (url.isNullOrBlank() || !isHttpOrHttps(url)) return false
        if (isPaymentUrl(url)) return true
        return openExternalInMiniBrowser && !isFunPayHost(url)
    }

    fun isHttpOrHttps(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
        return scheme == "http" || scheme == "https"
    }

    fun isSecureUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
        return scheme == "https"
    }

    fun extractDomain(url: String?): String {
        if (url.isNullOrBlank()) return "funpay.com"
        val host = runCatching { URI(url).host }.getOrNull()
        return host?.removePrefix("www.")?.ifBlank { url } ?: url
    }

    fun normalizeUrlOrSearch(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return FUNPAY_HOME_URL
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val looksLikeDomain = !trimmed.contains(" ") && trimmed.contains(".") && trimmed.length >= 4
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "https://www.google.com/search?q=$encoded"
        }
    }

    fun detectSection(url: String?): FunPaySection? {
        if (url.isNullOrBlank() || !isFunPayHost(url)) return null
        val path = runCatching { URI(url).path?.lowercase().orEmpty() }.getOrDefault("")
        return when {
            path.startsWith("/chat") -> FunPaySection.CHAT
            path.startsWith("/orders/trade") -> FunPaySection.SALES
            path.startsWith("/orders") -> FunPaySection.ORDERS
            path == "" || path == "/" || path.startsWith("/lots") || path.startsWith("/chips") || path.startsWith("/users") -> FunPaySection.CATALOG
            else -> null
        }
    }
}
