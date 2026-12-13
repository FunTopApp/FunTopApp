package com.example

import com.example.data.FunPaySection
import com.example.data.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `isFunPayHost recognizes funpay and subdomains`() {
        assertTrue(UrlUtils.isFunPayHost("https://funpay.com/"))
        assertTrue(UrlUtils.isFunPayHost("https://support.funpay.com/hc/ru"))
        assertFalse(UrlUtils.isFunPayHost("https://steamcommunity.com/id/test"))
        assertFalse(UrlUtils.isFunPayHost("https://notfunpay.com/"))
    }

    @Test
    fun `isPaymentUrl detects payment gateways and checkout links`() {
        assertTrue(UrlUtils.isPaymentUrl("https://yookassa.ru/checkout/payments/123"))
        assertTrue(UrlUtils.isPaymentUrl("https://qr.nspk.ru/AD1000"))
        assertTrue(UrlUtils.isPaymentUrl("https://pay.funpay.com/order/42"))
        assertTrue(UrlUtils.isPaymentUrl("https://funpay.com/orders/12345/pay"))
        assertFalse(UrlUtils.isPaymentUrl("https://funpay.com/lots/123/"))
        assertFalse(UrlUtils.isPaymentUrl("https://funpay.com/chat/"))
    }

    @Test
    fun `shouldOpenInMiniBrowser routes payment and external links`() {
        assertTrue(UrlUtils.shouldOpenInMiniBrowser("https://yoomoney.ru/checkout/1", openExternalInMiniBrowser = false))
        assertTrue(UrlUtils.shouldOpenInMiniBrowser("https://funpay.com/orders/99/pay", openExternalInMiniBrowser = true))
        assertTrue(UrlUtils.shouldOpenInMiniBrowser("https://discord.gg/invite", openExternalInMiniBrowser = true))
        assertFalse(UrlUtils.shouldOpenInMiniBrowser("https://funpay.com/lots/123/", openExternalInMiniBrowser = true))
    }

    @Test
    fun `normalizeUrlOrSearch handles domains urls and search queries`() {
        assertEquals("https://funpay.com/chat/", UrlUtils.normalizeUrlOrSearch("https://funpay.com/chat/"))
        assertEquals("https://discord.gg/test", UrlUtils.normalizeUrlOrSearch("discord.gg/test"))
        assertEquals(
            "https://www.google.com/search?q=funpay+roblox",
            UrlUtils.normalizeUrlOrSearch("funpay roblox")
        )
    }

    @Test
    fun `detectSection maps funpay paths to bottom nav sections`() {
        assertEquals(FunPaySection.CATALOG, UrlUtils.detectSection("https://funpay.com/lots/123/"))
        assertEquals(FunPaySection.CHAT, UrlUtils.detectSection("https://funpay.com/chat/?node=1"))
        assertEquals(FunPaySection.ORDERS, UrlUtils.detectSection("https://funpay.com/orders/"))
        assertEquals(FunPaySection.SALES, UrlUtils.detectSection("https://funpay.com/orders/trade"))
        assertNull(UrlUtils.detectSection("https://youtube.com/watch?v=123"))
    }
}
