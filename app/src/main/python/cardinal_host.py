import json
import os
import queue
import re
import sys
import threading
import time
import traceback
from typing import Any, Dict, List, Optional

import requests

from FunPayAPI import Runner
from FunPayAPI.common.enums import MessageTypes, OrderStatuses
from FunPayAPI.common.utils import extract_quantity, extract_tg_username
from FunPayAPI.updater.events import (
    InitialChatEvent,
    InitialOrderEvent,
    LastChatMessageChangedEvent,
    NewMessageEvent,
    NewOrderEvent,
    OrderStatusChangedEvent,
    OrdersListChangedEvent,
)
from cardinal import Cardinal

_LOCK = threading.Lock()
_CARDINAL: Optional[Cardinal] = None
_WORKER_THREAD: Optional[threading.Thread] = None
_STOP_EVENT = threading.Event()
_LOG_QUEUE: "queue.Queue[dict]" = queue.Queue(maxsize=400)
_NOTIFY_QUEUE: "queue.Queue[dict]" = queue.Queue(maxsize=100)
_CONFIG: Dict[str, Any] = {}
_PENDING_STARS_ORDERS: Dict[Any, Dict[str, Any]] = {}
_DELIVERED_ORDER_IDS: set = set()
_LAST_RAISE_TS: float = 0.0
_LAST_ONLINE_TS: float = 0.0
_STATE: Dict[str, Any] = {
    "running": False,
    "starting": False,
    "username": "",
    "userId": 0,
    "balanceText": "",
    "activeSales": 0,
    "activePurchases": 0,
    "loadedPlugins": 0,
    "pluginErrors": 0,
    "activeHooks": 0,
    "eventsProcessed": 0,
    "tgBotActive": False,
    "lastError": "",
    "lastSyncMs": 0,
    "pythonVersion": sys.version.split()[0],
    "pluginStatuses": [],
}


def _push_log(plugin_name: str, level: str, message: str):
    item = {
        "pluginName": str(plugin_name)[:64],
        "level": str(level)[:16],
        "message": str(message)[:1000],
        "ts": int(time.time() * 1000),
    }
    try:
        _LOG_QUEUE.put_nowait(item)
    except queue.Full:
        try:
            _LOG_QUEUE.get_nowait()
            _LOG_QUEUE.put_nowait(item)
        except Exception:
            pass


def _push_notify(title: str, body: str, target_url: str = "https://funpay.com/orders/trade"):
    item = {
        "title": str(title)[:120],
        "body": str(body)[:350],
        "targetUrl": str(target_url)[:300],
        "ts": int(time.time() * 1000),
    }
    try:
        _NOTIFY_QUEUE.put_nowait(item)
    except queue.Full:
        try:
            _NOTIFY_QUEUE.get_nowait()
            _NOTIFY_QUEUE.put_nowait(item)
        except Exception:
            pass


def _parse_admin_ids(raw: str) -> List[int]:
    ids: List[int] = []
    for part in re.split(r"[,;\s]+", str(raw or "").strip()):
        if part.lstrip("-").isdigit():
            ids.append(int(part))
    return ids


def _stars_config() -> Dict[str, Any]:
    return _CONFIG.get("starsConfig") or {}


def _matches_keywords(text: str, keywords_csv: str) -> bool:
    lower = (text or "").lower()
    for kw in re.split(r"[,;\n]+", keywords_csv or ""):
        clean = kw.strip().lower()
        if clean and clean in lower:
            return True
    return False


def _render_stars_template(template: str, username: str, quantity: int, order_id: str, buyer: str, price: Any) -> str:
    clean_user = (username or "").lstrip("@")
    return (
        (template or "")
        .replace("{username}", clean_user)
        .replace("{at_username}", f"@{clean_user}" if clean_user else "")
        .replace("{quantity}", str(quantity))
        .replace("{amount}", str(quantity))
        .replace("{order_id}", str(order_id))
        .replace("{buyer}", str(buyer))
        .replace("{price}", str(price))
    )


def _execute_stars_api(order_id: str, buyer: str, chat_id: Any, username: str, quantity: int, price: Any) -> bool:
    sc = _stars_config()
    url = str(sc.get("apiUrl") or "").strip()
    if not url:
        _push_log("Stars API", "WARN", f"Заказ #{order_id}: API URL не задан — укажите URL поставщика.")
        return False
    if not url.lower().startswith("https://"):
        _push_log("Stars API", "ERROR", "В целях безопасности поддерживается только HTTPS URL.")
        return False

    method = str(sc.get("httpMethod") or "POST").upper()
    auth_header = str(sc.get("authHeader") or "").strip()
    body_tpl = str(sc.get("jsonBodyTemplate") or '{"username":"{username}","quantity":{quantity},"order_id":"{order_id}"}')
    reply_tpl = str(sc.get("successReply") or "✅ Отправлено {quantity} звёзд на @{username}! Пожалуйста, подтвердите заказ #{order_id}.")

    headers = {"Content-Type": "application/json", "Accept": "application/json"}
    if auth_header:
        if ":" in auth_header:
            k, v = auth_header.split(":", 1)
            headers[k.strip()] = v.strip()
        else:
            headers["Authorization"] = f"Bearer {auth_header}"

    rendered_body = _render_stars_template(body_tpl, username, quantity, order_id, buyer, price)
    try:
        if method == "GET":
            resp = requests.get(url, headers=headers, timeout=20)
        else:
            try:
                json_payload = json.loads(rendered_body)
                resp = requests.request(method, url, headers=headers, json=json_payload, timeout=20)
            except json.JSONDecodeError:
                resp = requests.request(method, url, headers=headers, data=rendered_body.encode("utf-8"), timeout=20)

        if 200 <= resp.status_code < 300:
            _push_log("Stars API", "SUCCESS", f"#{order_id}: выдано {quantity} ⭐ на @{username} (HTTP {resp.status_code})")
            if _CARDINAL and chat_id:
                msg = _render_stars_template(reply_tpl, username, quantity, order_id, buyer, price)
                _CARDINAL.send_message(chat_id, msg)
                _CARDINAL.emit_notify(
                    f"Stars выданы · #{order_id}",
                    f"Отправлено {quantity} ⭐ пользователю @{username} (покупатель: {buyer})",
                    f"https://funpay.com/orders/{order_id}/",
                )
            return True
        else:
            _push_log("Stars API", "ERROR", f"#{order_id}: ошибка API HTTP {resp.status_code}: {resp.text[:200]}")
            return False
    except Exception as err:
        _push_log("Stars API", "ERROR", f"#{order_id}: исключение запроса API: {err}")
        return False


def _handle_stars_order(c: Cardinal, order):
    sc = _stars_config()
    if not sc.get("enabled"):
        return
    if order.id in _DELIVERED_ORDER_IDS:
        return
    keywords = str(sc.get("keywords") or "stars,звезд,звёзд")
    full_text = f"{order.description} {getattr(order, 'subcategory_name', '')}"
    if not _matches_keywords(full_text, keywords):
        return

    detailed_text = full_text
    chat_id = order.chat_id
    quantity = int(getattr(order, "amount", 1) or 1)
    try:
        full_order = c.account.get_order(order.id)
        detailed_text = f"{full_order.short_description or ''} {full_order.full_description or ''} {full_order.title or ''}"
        chat_id = full_order.chat_id or chat_id
        if full_order.amount and full_order.amount > quantity:
            quantity = full_order.amount
    except Exception:
        pass

    qty_from_text = extract_quantity(detailed_text, 0)
    if qty_from_text > 0 and quantity <= 1:
        quantity = qty_from_text
    elif quantity <= 0:
        quantity = 1

    # Also multiply if lot title states e.g. "100 Stars" and buyer ordered qty 2
    lot_pack = extract_quantity(full_text, 0)
    if lot_pack > 1 and quantity >= 1 and lot_pack != quantity and "за 1" not in full_text.lower():
        if quantity <= 20 and lot_pack >= 10:
            quantity = quantity * lot_pack

    tg_user = extract_tg_username(detailed_text)
    if tg_user:
        if _execute_stars_api(order.id, order.buyer_username, chat_id, tg_user, quantity, order.price):
            _DELIVERED_ORDER_IDS.add(order.id)
    else:
        _PENDING_STARS_ORDERS[str(chat_id)] = {
            "order_id": order.id,
            "buyer": order.buyer_username,
            "chat_id": chat_id,
            "quantity": quantity,
            "price": order.price,
            "ts": time.time(),
        }
        if sc.get("askForUsername", True) and chat_id:
            ask_text = str(
                sc.get("askReply")
                or "Спасибо за заказ #{order_id}! Пожалуйста, отправьте ваш @username в Telegram для автоматической выдачи {quantity} звёзд."
            )
            ask_rendered = _render_stars_template(ask_text, "", quantity, order.id, order.buyer_username, order.price)
            try:
                c.send_message(chat_id, ask_rendered)
                _push_log("Stars API", "INFO", f"#{order.id}: запрошен @username у {order.buyer_username} ({quantity} ⭐)")
            except Exception as err:
                _push_log("Stars API", "WARN", f"#{order.id}: не удалось запросить @username: {err}")


def _handle_builtin_chat_rules(c: Cardinal, msg):
    if not msg or not msg.text:
        return
    if c.account and msg.author_id == c.account.id:
        return

    # 1. Check pending Stars order awaiting @username
    pending = _PENDING_STARS_ORDERS.get(str(msg.chat_id))
    if pending and pending["order_id"] not in _DELIVERED_ORDER_IDS:
        tg_user = extract_tg_username(msg.text)
        if tg_user:
            ok = _execute_stars_api(
                pending["order_id"],
                pending["buyer"],
                msg.chat_id,
                tg_user,
                pending["quantity"],
                pending["price"],
            )
            if ok:
                _DELIVERED_ORDER_IDS.add(pending["order_id"])
                _PENDING_STARS_ORDERS.pop(str(msg.chat_id), None)
            return

    # 2. Check Auto-Response rules
    if not _CONFIG.get("autoResponseEnabled", False):
        return
    rules = _CONFIG.get("autoResponseRules") or []
    lower_text = msg.text.lower()
    for rule in rules:
        trig = str(rule.get("trigger") or "").strip()
        rep = str(rule.get("reply") or "").strip()
        if trig and rep and trig.lower() in lower_text:
            rendered = rep.replace("{username}", msg.author or msg.chat_name or "друг")
            try:
                c.send_message(msg.chat_id, rendered)
                _push_log("Автоответчик", "SUCCESS", f"Команда «{trig}» → отправлен ответ {msg.author or ''}")
            except Exception as err:
                _push_log("Автоответчик", "ERROR", f"Ошибка отправки ответа: {err}")
            break


def _handle_builtin_stock_delivery(c: Cardinal, order):
    if not _CONFIG.get("autoDeliveryEnabled", False):
        return
    if order.id in _DELIVERED_ORDER_IDS:
        return
    lots = _CONFIG.get("autoDeliveryLots") or []
    desc_lower = (order.description or "").lower()
    for lot in lots:
        kw = str(lot.get("lotKeyword") or "").strip()
        items = lot.get("items") or []
        if kw and items and kw.lower() in desc_lower:
            delivered = str(items.pop(0))
            try:
                c.send_message(order.chat_id, delivered)
                _DELIVERED_ORDER_IDS.add(order.id)
                _push_log("Автовыдача", "SUCCESS", f"Заказ #{order.id}: выдан товар по ключу «{kw}»")
                c.emit_notify(
                    f"Автовыдача · #{order.id}",
                    f"Выдан товар по лоту «{kw}» покупателю {order.buyer_username}",
                    f"https://funpay.com/orders/{order.id}/",
                )
            except Exception as err:
                _push_log("Автовыдача", "ERROR", f"Заказ #{order.id}: ошибка отправки товара: {err}")
            break


def _runner_loop(base_dir: str, config_snapshot: Dict[str, Any]):
    global _CARDINAL, _LAST_RAISE_TS, _LAST_ONLINE_TS
    golden_key = str(config_snapshot.get("goldenKey") or "").strip()
    tg_token = str(config_snapshot.get("tgToken") or "").strip()
    tg_admins = _parse_admin_ids(str(config_snapshot.get("tgAdminIds") or ""))
    enabled_map = config_snapshot.get("pluginEnabledMap") or {}

    _STATE["starting"] = True
    _STATE["lastError"] = ""
    try:
        c = Cardinal(
            base_dir=base_dir,
            golden_key=golden_key,
            tg_token=tg_token,
            tg_admin_ids=tg_admins,
            log_callback=_push_log,
            notify_callback=_push_notify,
        )
        _CARDINAL = c

        # Load real .py Cardinal plugins
        plugin_results = c.load_plugins(enabled_map=enabled_map if enabled_map else None)
        _STATE["pluginStatuses"] = plugin_results
        _STATE["loadedPlugins"] = sum(1 for r in plugin_results if r["ok"])
        _STATE["pluginErrors"] = sum(1 for r in plugin_results if not r["ok"])
        _STATE["activeHooks"] = c.total_hooks_count()

        # Run PRE_INIT hooks
        c.run_handlers(c.pre_init_handlers)

        # Authenticate FunPay account
        if not golden_key:
            raise RuntimeError("Не найден golden_key. Войдите в аккаунт FunPay во вкладке браузера или введите ключ вручную.")
        c.account.get()
        _STATE["username"] = c.account.username or ""
        _STATE["userId"] = c.account.id or 0
        _STATE["balanceText"] = f"{c.account.total_balance} {c.account.currency}".strip()
        _STATE["activeSales"] = c.account.active_sales
        _STATE["activePurchases"] = c.account.active_purchases
        _push_log(
            "Cardinal Core",
            "SUCCESS",
            f"Подключён FunPay: {c.account.username} (ID {c.account.id}, баланс {_STATE['balanceText']})",
        )

        # Start real Telegram Bot if configured
        tg_ok = False
        if tg_token:
            tg_ok = c.telegram.start()
        _STATE["tgBotActive"] = tg_ok

        c.runner = Runner(c.account)
        c.run_handlers(c.post_init_handlers)
        c.run_handlers(c.pre_start_handlers)
        c.running = True
        _STATE["running"] = True
        _STATE["starting"] = False
        _STATE["lastSyncMs"] = int(time.time() * 1000)
        c.run_handlers(c.post_start_handlers)

        _push_log(
            "Cardinal Core",
            "INFO",
            f"Запущен Python {sys.version.split()[0]} Runner • плагинов: {_STATE['loadedPlugins']} • хуков: {_STATE['activeHooks']}",
        )

        poll_delay = max(3.0, float(config_snapshot.get("pollIntervalSec") or 5.0))
        while not _STOP_EVENT.is_set():
            try:
                events = c.runner.get_new_events()
                _STATE["lastSyncMs"] = int(time.time() * 1000)
                for ev in events:
                    if isinstance(ev, (InitialChatEvent, InitialOrderEvent)):
                        continue
                    _STATE["eventsProcessed"] += 1
                    if isinstance(ev, OrdersListChangedEvent):
                        _STATE["activeSales"] = ev.sales
                        _STATE["activePurchases"] = ev.purchases
                        c.run_handlers(c.orders_list_changed_handlers, ev)
                    elif isinstance(ev, LastChatMessageChangedEvent):
                        c.run_handlers(c.last_chat_message_changed_handlers, ev)
                    elif isinstance(ev, NewMessageEvent):
                        msg = ev.message
                        if msg.author_id != c.account.id and msg.type == MessageTypes.NON_SYSTEM:
                            _push_log("Чат", "INFO", f"{msg.author or msg.chat_name}: {(msg.text or '')[:120]}")
                            _handle_builtin_chat_rules(c, msg)
                        c.run_handlers(c.new_message_handlers, ev)
                    elif isinstance(ev, NewOrderEvent):
                        order = ev.order
                        _push_log(
                            "Новый заказ",
                            "SUCCESS",
                            f"#{order.id} • {order.description[:60]} • {order.price}{order.currency} ({order.buyer_username})",
                        )
                        c.emit_notify(
                            f"Новый заказ #{order.id}",
                            f"{order.description[:80]} — {order.price}{order.currency} от {order.buyer_username}",
                            f"https://funpay.com/orders/{order.id}/",
                        )
                        _handle_stars_order(c, order)
                        _handle_builtin_stock_delivery(c, order)
                        c.run_handlers(c.new_order_handlers, ev)
                    elif isinstance(ev, OrderStatusChangedEvent):
                        order = ev.order
                        status_name = "Закрыт" if order.status == OrderStatuses.CLOSED else ("Возврат" if order.status == OrderStatuses.REFUNDED else "Оплачен")
                        _push_log("Статус заказа", "INFO", f"#{order.id} → {status_name}")
                        c.run_handlers(c.order_status_changed_handlers, ev)

                now = time.time()
                # Periodic auto-raise
                if _CONFIG.get("autoRaiseEnabled"):
                    raise_interval = max(120, int(_CONFIG.get("autoRaiseIntervalSec") or 3600))
                    if now - _LAST_RAISE_TS >= raise_interval:
                        _LAST_RAISE_TS = now
                        res = c.account.raise_all_user_lots()
                        for line in res:
                            _push_log("Автоподнятие", "INFO", line)

                # Periodic always-online ping
                if _CONFIG.get("alwaysOnlineEnabled"):
                    online_interval = max(30, int(_CONFIG.get("alwaysOnlineIntervalSec") or 60))
                    if now - _LAST_ONLINE_TS >= online_interval:
                        _LAST_ONLINE_TS = now
                        c.account.method("GET", "https://funpay.com/")

            except Exception as loop_err:
                _STATE["lastError"] = str(loop_err)
                _push_log("Runner", "WARN", f"Ошибка цикла: {loop_err}")
                time.sleep(3.0)

            _STOP_EVENT.wait(poll_delay)

    except Exception as fatal:
        tb = traceback.format_exc(limit=3)
        _STATE["lastError"] = str(fatal)
        _push_log("Cardinal Core", "ERROR", f"Сбой запуска Cardinal: {fatal}\n{tb}")
    finally:
        if _CARDINAL:
            try:
                _CARDINAL.run_handlers(_CARDINAL.pre_stop_handlers)
                _CARDINAL.telegram.stop()
                _CARDINAL.running = False
                _CARDINAL.run_handlers(_CARDINAL.post_stop_handlers)
            except Exception:
                pass
        _STATE["running"] = False
        _STATE["starting"] = False
        _STATE["tgBotActive"] = False
        _push_log("Cardinal Core", "INFO", "Движок Cardinal остановлен.")


def start_engine(base_dir: str, config_json: str) -> str:
    global _WORKER_THREAD, _CONFIG
    with _LOCK:
        try:
            _CONFIG = json.loads(config_json) if config_json else {}
        except Exception:
            _CONFIG = {}
        if _WORKER_THREAD and _WORKER_THREAD.is_alive():
            return json.dumps({"ok": True, "alreadyRunning": True, "status": _STATE}, ensure_ascii=False)
        _STOP_EVENT.clear()
        _STATE["eventsProcessed"] = 0
        _STATE["starting"] = True
        _STATE["lastError"] = ""
        _WORKER_THREAD = threading.Thread(
            target=_runner_loop,
            args=(base_dir, dict(_CONFIG)),
            name="CardinalPythonMain",
            daemon=True,
        )
        _WORKER_THREAD.start()
        return json.dumps({"ok": True, "started": True}, ensure_ascii=False)


def update_runtime_config(config_json: str) -> str:
    global _CONFIG
    try:
        new_cfg = json.loads(config_json) if config_json else {}
        _CONFIG.update(new_cfg)
        return json.dumps({"ok": True})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def stop_engine() -> str:
    global _WORKER_THREAD
    with _LOCK:
        _STOP_EVENT.set()
        if _CARDINAL:
            try:
                _CARDINAL.telegram.stop()
            except Exception:
                pass
        t = _WORKER_THREAD
    if t and t.is_alive():
        t.join(timeout=3.0)
    return json.dumps({"ok": True, "running": _STATE["running"]})


def reload_plugins(enabled_map_json: str = "") -> str:
    if not _CARDINAL:
        return json.dumps({"ok": False, "error": "Движок Cardinal не запущен"})
    try:
        emap = json.loads(enabled_map_json) if enabled_map_json else None
        res = _CARDINAL.load_plugins(enabled_map=emap)
        _CARDINAL.run_handlers(_CARDINAL.pre_init_handlers)
        _CARDINAL.run_handlers(_CARDINAL.post_init_handlers)
        _STATE["pluginStatuses"] = res
        _STATE["loadedPlugins"] = sum(1 for r in res if r["ok"])
        _STATE["pluginErrors"] = sum(1 for r in res if not r["ok"])
        _STATE["activeHooks"] = _CARDINAL.total_hooks_count()
        return json.dumps({"ok": True, "plugins": res}, ensure_ascii=False)
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)}, ensure_ascii=False)


def trigger_raise_now() -> str:
    if not _CARDINAL or not _CARDINAL.account or not _CARDINAL.account.is_initiated:
        return json.dumps({"ok": False, "error": "Сначала запустите Cardinal (аккаунт не подключён)."}, ensure_ascii=False)
    try:
        results = _CARDINAL.account.raise_all_user_lots()
        for line in results:
            _push_log("Автоподнятие", "SUCCESS" if "Поднята" in line else "INFO", line)
        return json.dumps({"ok": True, "results": results}, ensure_ascii=False)
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)}, ensure_ascii=False)


def test_telegram(token: str, admin_ids_raw: str) -> str:
    tok = (token or "").strip()
    if not tok:
        return json.dumps({"ok": False, "error": "Укажите токен Telegram-бота"}, ensure_ascii=False)
    try:
        import telebot
        bot = telebot.TeleBot(tok)
        me = bot.get_me()
        admins = _parse_admin_ids(admin_ids_raw)
        sent = 0
        for uid in admins:
            try:
                bot.send_message(uid, "✅ FunTop Cardinal (Python 3.11) успешно подключён к вашему Telegram-боту!")
                sent += 1
            except Exception:
                pass
        return json.dumps(
            {"ok": True, "botUsername": me.username, "notifiedAdmins": sent},
            ensure_ascii=False,
        )
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)}, ensure_ascii=False)


def test_stars_api(config_json: str) -> str:
    try:
        sc = json.loads(config_json) if config_json else {}
        url = str(sc.get("apiUrl") or "").strip()
        if not url.lower().startswith("https://"):
            return json.dumps({"ok": False, "error": "Укажите корректный HTTPS URL API поставщика."}, ensure_ascii=False)
        headers = {"Content-Type": "application/json", "Accept": "application/json"}
        auth_header = str(sc.get("authHeader") or "").strip()
        if auth_header:
            if ":" in auth_header:
                k, v = auth_header.split(":", 1)
                headers[k.strip()] = v.strip()
            else:
                headers["Authorization"] = f"Bearer {auth_header}"
        method = str(sc.get("httpMethod") or "POST").upper()
        body_tpl = str(sc.get("jsonBodyTemplate") or '{"username":"{username}","quantity":{quantity},"order_id":"{order_id}"}')
        rendered = _render_stars_template(body_tpl, "test_user", 50, "TEST001", "FunTopTest", 100)
        if method == "GET":
            r = requests.get(url, headers=headers, timeout=15)
        else:
            r = requests.request(method, url, headers=headers, data=rendered.encode("utf-8"), timeout=15)
        return json.dumps(
            {"ok": 200 <= r.status_code < 300, "statusCode": r.status_code, "preview": r.text[:250]},
            ensure_ascii=False,
        )
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)}, ensure_ascii=False)


def poll_state_json() -> str:
    logs = []
    for _ in range(40):
        try:
            logs.append(_LOG_QUEUE.get_nowait())
        except queue.Empty:
            break
    notifs = []
    for _ in range(15):
        try:
            notifs.append(_NOTIFY_QUEUE.get_nowait())
        except queue.Empty:
            break
    payload = dict(_STATE)
    payload["logs"] = logs
    payload["notifications"] = notifs
    return json.dumps(payload, ensure_ascii=False)


def get_diagnostics_json() -> str:
    mods = {}
    for name in ("requests", "bs4", "telebot", "yaml", "dotenv", "colorama", "FunPayAPI", "cardinal"):
        try:
            __import__(name)
            mods[name] = True
        except Exception:
            mods[name] = False
    return json.dumps(
        {
            "pythonVersion": sys.version,
            "modules": mods,
            "status": _STATE,
        },
        ensure_ascii=False,
    )
