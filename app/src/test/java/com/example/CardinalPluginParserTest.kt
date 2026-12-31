package com.example

import com.example.data.CardinalPluginParser
import com.example.data.PluginOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardinalPluginParserTest {

    @Test
    fun parsesCardinalPythonMetadata() {
        val pySource = """
            NAME = "AutoStar"
            VERSION = "1.4"
            DESCRIPTION = "Автоматически отвечает на отзывы"
            CREDITS = "@sidor0912"
            UUID = "8c2a54b1-1111-4444-9999-abcdef123456"
        """.trimIndent()

        val plugin = CardinalPluginParser.parseImportedPlugin("autostar.py", pySource)
        assertEquals("AutoStar", plugin.name)
        assertEquals("1.4", plugin.version)
        assertEquals("Автоматически отвечает на отзывы", plugin.description)
        assertEquals("@sidor0912", plugin.author)
        assertEquals(PluginOrigin.CARDINAL_PY, plugin.origin)
        assertTrue(plugin.customJsCode.contains("AutoStar"))
    }

    @Test
    fun parsesJsPluginHeaders() {
        val jsSource = """
            // @name Highlight VIP
            // @version 2.0
            // @author FunTopUser
            // @description Подсвечивает VIP покупателей
            Cardinal.log('Highlight VIP', 'Loaded');
        """.trimIndent()

        val plugin = CardinalPluginParser.parseImportedPlugin("vip.js", jsSource)
        assertEquals("Highlight VIP", plugin.name)
        assertEquals("2.0", plugin.version)
        assertEquals("FunTopUser", plugin.author)
        assertEquals("Подсвечивает VIP покупателей", plugin.description)
        assertEquals(PluginOrigin.CUSTOM_JS, plugin.origin)
    }

    @Test
    fun parsesJsonPluginManifest() {
        val jsonSource = """
            {
              "name": "QuickDiscount",
              "version": "1.1",
              "credits": "Cardinal Team",
              "description": "Быстрая скидка в чате",
              "js": "Cardinal.toast('Discount ready');"
            }
        """.trimIndent()

        val plugin = CardinalPluginParser.parseImportedPlugin("discount.json", jsonSource)
        assertEquals("QuickDiscount", plugin.name)
        assertEquals("1.1", plugin.version)
        assertEquals("Cardinal Team", plugin.author)
        assertEquals("Cardinal.toast('Discount ready');", plugin.customJsCode)
    }

    @Test
    fun parsesAndAutoConvertsPythonBundle() {
        val pySource = """
            NAME = "AutoShopHelper"
            VERSION = "2.2"
            DESCRIPTION = "Автоответ на команды и поднятие"
            CREDITS = "@cardinal_dev"
            BIND_TO_NEW_MESSAGE = True

            COMMANDS = {
                "!прайс": "Прайс от 100 руб!",
                "!связь": "Пишите прямо сюда в чат."
            }

            def message_hook(cardinal, e):
                if "!бонус" in e.message.text:
                    cardinal.send_message(e.message.chat_id, "Бонус активирован!")
                cardinal.account.raise_lots(123)
        """.trimIndent()

        val bundle = CardinalPluginParser.parseImportedBundle("autoshop.py", pySource)
        assertEquals("AutoShopHelper", bundle.plugin.name)
        assertEquals(PluginOrigin.CARDINAL_PY, bundle.plugin.origin)
        assertEquals(3, bundle.extractedRules.size)
        assertTrue(bundle.extractedRules.any { it.trigger == "!прайс" && it.reply == "Прайс от 100 руб!" })
        assertTrue(bundle.extractedRules.any { it.trigger == "!связь" })
        assertTrue(bundle.extractedRules.any { it.trigger == "!бонус" && it.reply == "Бонус активирован!" })
        assertTrue(bundle.plugin.customJsCode.contains("Cardinal.onChatMessage"))
        assertTrue(bundle.plugin.customJsCode.contains("__funTopRunAutoRaiseNow"))
    }

    @Test
    fun androidPushSystemIsBuiltInAndDisabledByDefault() {
        val defaults = com.example.data.CardinalPluginsRepository.defaultBuiltInPlugins()
        val pushPlugin = defaults.firstOrNull {
            it.id == com.example.data.CardinalPluginsRepository.PLUGIN_ANDROID_PUSH_SYSTEM
        }
        assertTrue(pushPlugin != null)
        assertEquals("AndroidPushSystem", pushPlugin!!.name)
        assertEquals(false, pushPlugin.enabled)
        assertEquals(true, pushPlugin.isBuiltIn)
        assertEquals("1.1", pushPlugin.version)
    }

    @Test
    fun parsesExtendedPythonHooksAndTimers() {
        val pySource = """
            NAME = "MiniRuntimePro"
            VERSION = "3.0"
            DESCRIPTION = "Полная поддержка хуков Cardinal"
            BIND_TO_NEW_ORDER = True
            BIND_TO_ORDER_STATUS_CHANGED = True

            def on_new_order(cardinal, e):
                cardinal.send_message(e.order.chat_id, "Спасибо за заказ {order.id}, {buyer}!")

            def on_order_status_changed(cardinal, e):
                cardinal.send_message(e.order.chat_id, "Будем рады отзыву!")

            def msg_handler(cardinal, e):
                if e.message.text.startswith("!инфо"):
                    cardinal.send_message(e.message.chat_id, "Магазин работает 24/7")

            def loop_worker():
                while True:
                    bot.send_message(12345, "Проверка лотов выполнена")
                    time.sleep(60 * 5)
        """.trimIndent()

        val bundle = CardinalPluginParser.parseImportedBundle("pro.py", pySource)
        assertEquals("MiniRuntimePro", bundle.plugin.name)
        assertTrue(bundle.extractedRules.any { it.trigger == "!инфо" && it.reply == "Магазин работает 24/7" })
        assertTrue(bundle.plugin.customJsCode.contains("Cardinal.onNewOrder"))
        assertTrue(bundle.plugin.customJsCode.contains("Cardinal.onOrderConfirmed"))
        assertTrue(bundle.plugin.customJsCode.contains("Cardinal.setInterval"))
        assertTrue(bundle.plugin.customJsCode.contains("300"))
        assertTrue(bundle.plugin.customJsCode.contains("Cardinal.notify"))
        assertTrue(bundle.plugin.customJsCode.contains("{username}"))
        assertTrue(bundle.plugin.customJsCode.contains("{order_id}"))
    }
}
