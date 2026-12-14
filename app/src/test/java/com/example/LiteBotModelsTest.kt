package com.example

import com.example.data.LiteBotOrderRecord
import com.example.data.LiteBotRepository
import com.example.data.LiteBotTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteBotModelsTest {

    @Test
    fun defaultsToNewYearThemeWithPerformanceOptimizedSnowfall() {
        assertEquals(LiteBotTheme.NEW_YEAR, LiteBotTheme.fromId(null))
        assertEquals(LiteBotTheme.NEW_YEAR, LiteBotTheme.fromId("unknown"))
        assertFalse(LiteBotTheme.NEW_YEAR.defaultSnowfall)
        assertTrue(LiteBotTheme.FIREWATCH.hasScenicWallpaper)
        assertTrue(LiteBotTheme.RED_MOON.hasScenicWallpaper)
        assertFalse(LiteBotTheme.FIREWATCH.defaultSnowfall)
        assertEquals(LiteBotTheme.RED_MOON, LiteBotTheme.fromId("red_moon"))
        assertTrue(LiteBotTheme.LIGHT.isLight)
        assertEquals(
            com.example.data.NicknameEffect.FIREWATCH,
            com.example.data.NicknameEffect.fromId("firewatch")
        )
    }

    @Test
    fun buildsUtf8BomExcelCsv() {
        val orders = listOf(
            LiteBotOrderRecord(
                orderId = "#ABC123",
                title = "Robux 100 \"Gift\"",
                counterparty = "Buyer1",
                amountText = "150 ₽",
                amountNumeric = 150.0,
                status = "Закрыт",
                dateText = "13.12.2026",
                isSale = true
            )
        )
        val csv = LiteBotRepository.buildOrdersCsv(orders)
        assertTrue(csv.startsWith("\uFEFFID заказа;Тип;"))
        assertTrue(csv.contains("\"#ABC123\";\"Продажа\";\"Robux 100 \"\"Gift\"\"\""))
    }
}
