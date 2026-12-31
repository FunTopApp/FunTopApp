import time
from typing import Any, Dict, Generator, List, Optional

from bs4 import BeautifulSoup

from ..common.enums import OrderStatuses
from ..common.utils import RegularExpressions, random_tag
from ..types import ChatShortcut, Message, OrderShortcut
from .events import (
    BaseEvent,
    InitialChatEvent,
    InitialOrderEvent,
    LastChatMessageChangedEvent,
    NewMessageEvent,
    NewOrderEvent,
    OrderStatusChangedEvent,
    OrdersListChangedEvent,
)


class Runner:
    def __init__(self, account, disable_message_requests: bool = False, disabled_order_requests: bool = False):
        self.account = account
        self.disable_message_requests = disable_message_requests
        self.disabled_order_requests = disabled_order_requests
        self.first_request = True
        self.last_order_event_tag = random_tag()
        self.last_msg_event_tag = random_tag()
        self.saved_orders: Dict[str, OrderShortcut] = {}
        self.saved_chats: Dict[Any, ChatShortcut] = {}
        self.last_msg_ids: Dict[Any, int] = {}
        self.account.runner = self

    def get_updates(self) -> dict:
        objects = [
            {
                "type": "orders_counters",
                "id": self.account.id,
                "tag": self.last_order_event_tag,
                "data": False,
            },
            {
                "type": "chat_bookmarks",
                "id": self.account.id,
                "tag": self.last_msg_event_tag,
                "data": False,
            },
        ]
        return self.account.runner_request(objects)

    def parse_chat_updates(self, html: str, runner_tag: str) -> List[BaseEvent]:
        events: List[BaseEvent] = []
        soup = BeautifulSoup(html or "", "html.parser")
        for a in soup.find_all("a", class_="contact-item"):
            raw_id = a.get("data-id")
            if raw_id is None:
                continue
            try:
                cid: Any = int(raw_id)
            except ValueError:
                cid = raw_id
            name_el = a.find("div", class_="media-user-name")
            name = name_el.get_text(strip=True) if name_el else str(cid)
            msg_el = a.find("div", class_="contact-item-message")
            last_text = msg_el.get_text(" ", strip=True) if msg_el else ""
            unread = "unread" in (a.get("class") or [])
            raw_mid = a.get("data-node-msg")
            last_mid = int(raw_mid) if raw_mid and str(raw_mid).isdigit() else 0

            cs = ChatShortcut(
                id=cid,
                name=name,
                last_message_text=last_text,
                unread=unread,
                html=str(a),
                last_message_id=last_mid,
                last_message_type=RegularExpressions.detect_message_type(last_text),
            )

            prev = self.saved_chats.get(cid)
            self.saved_chats[cid] = cs
            if self.first_request:
                events.append(InitialChatEvent(runner_tag, cs))
                self.last_msg_ids[cid] = last_mid
                continue

            if prev is None or prev.last_message_id != cs.last_message_id or prev.last_message_text != cs.last_message_text:
                events.append(LastChatMessageChangedEvent(runner_tag, cs))
                if not self.disable_message_requests:
                    prev_mid = self.last_msg_ids.get(cid, 0)
                    try:
                        msgs = self.account.get_chat_history(cid, interlocutor_username=name, from_id=prev_mid)
                        for m in msgs:
                            events.append(NewMessageEvent(runner_tag, m))
                            if m.id > self.last_msg_ids.get(cid, 0):
                                self.last_msg_ids[cid] = m.id
                    except Exception:
                        fallback_msg = Message(
                            id=last_mid,
                            text=last_text,
                            chat_id=cid,
                            chat_name=name,
                            author=name,
                            author_id=0,
                            type=cs.last_message_type,
                        )
                        events.append(NewMessageEvent(runner_tag, fallback_msg))
                self.last_msg_ids[cid] = max(self.last_msg_ids.get(cid, 0), last_mid)
        return events

    def parse_order_updates(self, runner_tag: str) -> List[BaseEvent]:
        events: List[BaseEvent] = []
        if self.disabled_order_requests:
            return events
        _, orders = self.account.get_sales(include_paid=True, include_closed=True, include_refunded=True)
        for o in orders:
            prev = self.saved_orders.get(o.id)
            self.saved_orders[o.id] = o
            if self.first_request:
                events.append(InitialOrderEvent(runner_tag, o))
            elif prev is None:
                events.append(NewOrderEvent(runner_tag, o))
            elif prev.status != o.status:
                events.append(OrderStatusChangedEvent(runner_tag, o))
        return events

    def get_new_events(self) -> List[BaseEvent]:
        data = self.get_updates()
        runner_tag = random_tag()
        events: List[BaseEvent] = []
        orders_changed = False
        chats_html = None

        for obj in data.get("objects") or []:
            otype = obj.get("type")
            tag = obj.get("tag")
            if otype == "orders_counters":
                if tag and tag != self.last_order_event_tag:
                    orders_changed = True
                if tag:
                    self.last_order_event_tag = tag
                odata = obj.get("data") or {}
                if orders_changed or self.first_request:
                    events.append(
                        OrdersListChangedEvent(
                            runner_tag,
                            int(odata.get("buyer") or 0),
                            int(odata.get("seller") or 0),
                        )
                    )
            elif otype == "chat_bookmarks":
                if tag and tag != self.last_msg_event_tag:
                    chats_html = (obj.get("data") or {}).get("html")
                elif self.first_request:
                    chats_html = (obj.get("data") or {}).get("html")
                if tag:
                    self.last_msg_event_tag = tag

        if chats_html is not None:
            events.extend(self.parse_chat_updates(chats_html, runner_tag))
        if orders_changed or self.first_request:
            events.extend(self.parse_order_updates(runner_tag))

        self.first_request = False
        return events

    def listen(self, requests_delay: float = 5.0, ignore_exceptions: bool = True) -> Generator[BaseEvent, None, None]:
        while True:
            try:
                for ev in self.get_new_events():
                    yield ev
            except Exception:
                if not ignore_exceptions:
                    raise
            time.sleep(max(2.0, requests_delay))
