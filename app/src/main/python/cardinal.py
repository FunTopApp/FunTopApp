import configparser
import importlib.util
import logging
import os
import sys
import threading
import time
import traceback
from dataclasses import dataclass, field
from typing import Any, Callable, Dict, List, Optional

from FunPayAPI import Account, Runner
from FunPayAPI.common.enums import OrderStatuses


@dataclass
class PluginData:
    name: str
    version: str
    desc: str
    credits: str
    uuid: str
    path: str
    plugin: Any
    settings_page: bool = False
    commands: Dict[str, str] = field(default_factory=dict)
    delete_handler: Optional[Callable] = None
    enabled: bool = True
    error: Optional[str] = None


class _TgWrapper:
    def __init__(self, cardinal: "Cardinal", token: str = "", admin_ids: Optional[List[int]] = None):
        self.cardinal = cardinal
        self.token = token.strip()
        self.admin_ids = set(admin_ids or [])
        self.bot = None
        self.authorized_users: Dict[int, Dict[str, Any]] = {
            uid: {"username": "admin"} for uid in self.admin_ids
        }
        self._thread: Optional[threading.Thread] = None
        self._running = False

    def start(self) -> bool:
        if not self.token:
            return False
        try:
            import telebot
        except Exception as e:
            self.cardinal.logger.warning(f"telebot unavailable: {e}")
            return False
        try:
            self.stop()
            self.bot = telebot.TeleBot(self.token, parse_mode="HTML")
            self._register_builtin_commands()
            self._running = True

            def _poll():
                self.cardinal.logger.info("Telegram-бот Cardinal запущен (long polling).")
                while self._running:
                    try:
                        self.bot.infinity_polling(timeout=20, long_polling_timeout=20, skip_pending=True)
                    except Exception as err:
                        if not self._running:
                            break
                        self.cardinal.logger.warning(f"TG polling retry: {err}")
                        time.sleep(5)

            self._thread = threading.Thread(target=_poll, name="CardinalTgBot", daemon=True)
            self._thread.start()
            return True
        except Exception as e:
            self.cardinal.logger.error(f"Ошибка запуска TG-бота: {e}")
            self.bot = None
            return False

    def stop(self):
        self._running = False
        if self.bot is not None:
            try:
                self.bot.stop_polling()
            except Exception:
                pass
        self.bot = None

    def _is_admin(self, chat_id: int) -> bool:
        return not self.admin_ids or int(chat_id) in self.admin_ids

    def _register_builtin_commands(self):
        bot = self.bot
        if bot is None:
            return

        @bot.message_handler(commands=["start", "help", "menu"])
        def _cmd_start(msg):
            if not self._is_admin(msg.chat.id):
                return
            c = self.cardinal
            acc_line = (
                f"{c.account.username} (ID {c.account.id}, {c.account.total_balance} {c.account.currency})"
                if c.account and c.account.is_initiated
                else "не подключён"
            )
            text = (
                "<b>FunPay Cardinal (Android Python 3.11)</b>\n"
                f"Аккаунт: <code>{acc_line}</code>\n"
                f"Плагинов загружено: <b>{len(c.plugins)}</b>\n"
                f"Событий обработано: <b>{c.events_processed}</b>\n\n"
                "Команды:\n"
                "/status — статус бота и баланса\n"
                "/raise — поднять все лоты\n"
                "/plugins — список плагинов\n"
                "/orders — последние активные заказы"
            )
            bot.reply_to(msg, text)

        @bot.message_handler(commands=["status"])
        def _cmd_status(msg):
            if not self._is_admin(msg.chat.id):
                return
            c = self.cardinal
            if c.account and c.account.is_initiated:
                try:
                    c.account.get(update_phpsessid=False)
                except Exception:
                    pass
                text = (
                    f"<b>Статус Cardinal</b>\n"
                    f"FunPay: {c.account.username}\n"
                    f"Баланс: {c.account.total_balance} {c.account.currency}\n"
                    f"Продажи: {c.account.active_sales} | Покупки: {c.account.active_purchases}\n"
                    f"Плагинов: {len(c.plugins)}"
                )
            else:
                text = "Аккаунт FunPay не авторизован (проверьте golden_key)."
            bot.reply_to(msg, text)

        @bot.message_handler(commands=["raise"])
        def _cmd_raise(msg):
            if not self._is_admin(msg.chat.id):
                return
            try:
                res = self.cardinal.account.raise_all_user_lots()
                bot.reply_to(msg, "\n".join(res) if res else "Активные категории не найдены.")
            except Exception as e:
                bot.reply_to(msg, f"Ошибка поднятия: {e}")

        @bot.message_handler(commands=["plugins"])
        def _cmd_plugins(msg):
            if not self._is_admin(msg.chat.id):
                return
            if not self.cardinal.plugins:
                bot.reply_to(msg, "Плагины не загружены.")
                return
            lines = []
            for p in self.cardinal.plugins.values():
                status = "✅" if (p.enabled and not p.error) else ("❌" if p.error else "⏸")
                lines.append(f"{status} <b>{p.name}</b> v{p.version} ({p.credits})")
            bot.reply_to(msg, "\n".join(lines))

        @bot.message_handler(commands=["orders"])
        def _cmd_orders(msg):
            if not self._is_admin(msg.chat.id):
                return
            try:
                _, orders = self.cardinal.account.get_sales(include_paid=True, include_closed=False, include_refunded=False)
                if not orders:
                    bot.reply_to(msg, "Активных оплаченных заказов нет.")
                    return
                lines = [f"• <code>#{o.id}</code> — {o.description[:40]} ({o.price}{o.currency}) от {o.buyer_username}" for o in orders[:10]]
                bot.reply_to(msg, "<b>Активные заказы:</b>\n" + "\n".join(lines))
            except Exception as e:
                bot.reply_to(msg, f"Ошибка: {e}")

    def send_notification(self, text: str, keyboard=None, notification_type=None, photo=None):
        if self.bot is None or not self.admin_ids:
            return
        for uid in list(self.admin_ids):
            try:
                if photo:
                    self.bot.send_photo(uid, photo, caption=text, reply_markup=keyboard)
                else:
                    self.bot.send_message(uid, text, reply_markup=keyboard, disable_web_page_preview=True)
            except Exception as e:
                self.cardinal.logger.warning(f"TG notify error ({uid}): {e}")

    def send_message(self, chat_id: int, text: str, **kwargs):
        if self.bot is None:
            return None
        return self.bot.send_message(chat_id, text, **kwargs)


class Cardinal:
    _instance: Optional["Cardinal"] = None

    def __init__(
        self,
        base_dir: str,
        golden_key: str = "",
        tg_token: str = "",
        tg_admin_ids: Optional[List[int]] = None,
        log_callback: Optional[Callable[[str, str, str], None]] = None,
        notify_callback: Optional[Callable[[str, str, str], None]] = None,
    ):
        self.base_dir = base_dir
        self.plugins_dir = os.path.join(base_dir, "plugins")
        self.configs_dir = os.path.join(base_dir, "configs")
        self.storage_dir = os.path.join(base_dir, "storage")
        os.makedirs(self.plugins_dir, exist_ok=True)
        os.makedirs(self.configs_dir, exist_ok=True)
        os.makedirs(os.path.join(self.storage_dir, "plugins"), exist_ok=True)
        os.makedirs(os.path.join(self.storage_dir, "cache"), exist_ok=True)

        self._log_callback = log_callback
        self._notify_callback = notify_callback
        self.logger = self._create_logger()

        self.MAIN_CFG = configparser.ConfigParser()
        self.AR_CFG = configparser.ConfigParser()
        self.AD_CFG = configparser.ConfigParser()
        self.RAW_AR_CFG = self.AR_CFG

        self.account = Account(golden_key=golden_key)
        self.runner: Optional[Runner] = None
        self.telegram = _TgWrapper(self, token=tg_token, admin_ids=tg_admin_ids)
        self.tg = self.telegram

        self.plugins: Dict[str, PluginData] = {}
        self.events_processed: int = 0
        self.last_error: str = ""
        self.running: bool = False

        # Hook lists compatible with FunPayCardinal
        self.pre_init_handlers: List[Callable] = []
        self.post_init_handlers: List[Callable] = []
        self.pre_start_handlers: List[Callable] = []
        self.post_start_handlers: List[Callable] = []
        self.pre_stop_handlers: List[Callable] = []
        self.post_stop_handlers: List[Callable] = []
        self.new_message_handlers: List[Callable] = []
        self.last_chat_message_changed_handlers: List[Callable] = []
        self.new_order_handlers: List[Callable] = []
        self.order_status_changed_handlers: List[Callable] = []
        self.orders_list_changed_handlers: List[Callable] = []

        self.VERSION = "0.1.16-android"
        self.INSTANCE_ID = 1
        self.balance = None
        self.profile = None
        Cardinal._instance = self

    @classmethod
    def get_current(cls) -> Optional["Cardinal"]:
        return cls._instance

    def _create_logger(self) -> logging.Logger:
        logger = logging.getLogger("FunPayCardinal")
        logger.setLevel(logging.DEBUG)
        logger.handlers.clear()
        cardinal_ref = self

        class _BridgeHandler(logging.Handler):
            def emit(self, record: logging.LogRecord):
                lvl = record.levelname
                if lvl == "WARNING":
                    lvl = "WARN"
                msg = self.format(record)
                if cardinal_ref._log_callback:
                    try:
                        cardinal_ref._log_callback("Cardinal", lvl, msg)
                    except Exception:
                        pass

        h = _BridgeHandler()
        h.setFormatter(logging.Formatter("%(message)s"))
        logger.addHandler(h)
        return logger

    def emit_log(self, source: str, level: str, message: str):
        if self._log_callback:
            try:
                self._log_callback(source, level, message)
            except Exception:
                pass

    def emit_notify(self, title: str, body: str, target_url: str = "https://funpay.com/orders/trade"):
        if self._notify_callback:
            try:
                self._notify_callback(title, body, target_url)
            except Exception:
                pass
        if self.telegram and self.telegram.bot:
            self.telegram.send_notification(f"<b>{title}</b>\n{body}")

    def send_message(self, chat_id: Any, message_text: str, chat_name: Optional[str] = None, **kwargs):
        return self.account.send_message(chat_id, message_text, chat_name=chat_name, **kwargs)

    def send_notification(self, text: str, keyboard=None, notification_type=None, photo=None):
        self.emit_notify("Cardinal", str(text))

    def _clear_hooks(self):
        self.pre_init_handlers.clear()
        self.post_init_handlers.clear()
        self.pre_start_handlers.clear()
        self.post_start_handlers.clear()
        self.pre_stop_handlers.clear()
        self.post_stop_handlers.clear()
        self.new_message_handlers.clear()
        self.last_chat_message_changed_handlers.clear()
        self.new_order_handlers.clear()
        self.order_status_changed_handlers.clear()
        self.orders_list_changed_handlers.clear()

    def load_plugins(self, enabled_map: Optional[Dict[str, bool]] = None) -> List[Dict[str, Any]]:
        self._clear_hooks()
        self.plugins.clear()
        if self.plugins_dir not in sys.path:
            sys.path.insert(0, self.plugins_dir)

        results: List[Dict[str, Any]] = []
        files = sorted(f for f in os.listdir(self.plugins_dir) if f.endswith(".py"))
        for fname in files:
            path = os.path.join(self.plugins_dir, fname)
            plugin_id = fname[:-3]
            if enabled_map is not None and not enabled_map.get(plugin_id, True):
                continue
            mod_name = f"fp_cardinal_plugin_{plugin_id}"
            try:
                spec = importlib.util.spec_from_file_location(mod_name, path)
                if spec is None or spec.loader is None:
                    raise ImportError(f"Cannot load spec for {fname}")
                module = importlib.util.module_from_spec(spec)
                sys.modules[mod_name] = module
                spec.loader.exec_module(module)

                name = str(getattr(module, "NAME", plugin_id))
                version = str(getattr(module, "VERSION", "1.0"))
                desc = str(getattr(module, "DESCRIPTION", ""))
                credits = str(getattr(module, "CREDITS", "Cardinal"))
                uuid = str(getattr(module, "UUID", plugin_id))

                pdata = PluginData(
                    name=name,
                    version=version,
                    desc=desc,
                    credits=credits,
                    uuid=uuid,
                    path=path,
                    plugin=module,
                    settings_page=bool(getattr(module, "SETTINGS_PAGE", False)),
                    delete_handler=getattr(module, "BIND_TO_DELETE", None),
                    enabled=True,
                )
                self.plugins[uuid] = pdata

                def _extend(attr: str, target: List[Callable]):
                    handlers = getattr(module, attr, None)
                    if isinstance(handlers, (list, tuple)):
                        for h in handlers:
                            if callable(h):
                                target.append(h)

                _extend("BIND_TO_PRE_INIT", self.pre_init_handlers)
                _extend("BIND_TO_POST_INIT", self.post_init_handlers)
                _extend("BIND_TO_PRE_START", self.pre_start_handlers)
                _extend("BIND_TO_POST_START", self.post_start_handlers)
                _extend("BIND_TO_PRE_STOP", self.pre_stop_handlers)
                _extend("BIND_TO_POST_STOP", self.post_stop_handlers)
                _extend("BIND_TO_NEW_MESSAGE", self.new_message_handlers)
                _extend("BIND_TO_LAST_CHAT_MESSAGE_CHANGED", self.last_chat_message_changed_handlers)
                _extend("BIND_TO_NEW_ORDER", self.new_order_handlers)
                _extend("BIND_TO_ORDER_STATUS_CHANGED", self.order_status_changed_handlers)
                _extend("BIND_TO_ORDERS_LIST_CHANGED", self.orders_list_changed_handlers)

                self.emit_log(name, "SUCCESS", f"Загружен реальный Python-плагин {fname} (v{version})")
                results.append({"id": plugin_id, "name": name, "version": version, "ok": True, "error": ""})
            except Exception as err:
                tb = traceback.format_exc(limit=4)
                self.emit_log(plugin_id, "ERROR", f"Ошибка загрузки {fname}: {err}\n{tb}")
                self.plugins[plugin_id] = PluginData(
                    name=plugin_id,
                    version="?",
                    desc="",
                    credits="",
                    uuid=plugin_id,
                    path=path,
                    plugin=None,
                    enabled=False,
                    error=str(err),
                )
                results.append({"id": plugin_id, "name": plugin_id, "version": "?", "ok": False, "error": str(err)})
        return results

    def run_handlers(self, handlers: List[Callable], *args):
        for h in list(handlers):
            try:
                h(self, *args)
            except TypeError:
                try:
                    h(*args)
                except Exception as err:
                    self.emit_log("Cardinal", "ERROR", f"Ошибка обработчика {getattr(h, '__name__', h)}: {err}")
            except Exception as err:
                self.emit_log("Cardinal", "ERROR", f"Ошибка обработчика {getattr(h, '__name__', h)}: {err}")

    def total_hooks_count(self) -> int:
        return (
            len(self.pre_init_handlers)
            + len(self.post_init_handlers)
            + len(self.new_message_handlers)
            + len(self.new_order_handlers)
            + len(self.order_status_changed_handlers)
            + len(self.last_chat_message_changed_handlers)
            + len(self.orders_list_changed_handlers)
        )
