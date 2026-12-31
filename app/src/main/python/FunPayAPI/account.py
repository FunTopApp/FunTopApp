import json
import re
import time
from typing import Any, Dict, List, Optional, Tuple
from urllib.parse import urljoin

import requests
from bs4 import BeautifulSoup

from .common.enums import Currency, MessageTypes, OrderStatuses, SubCategoryTypes
from .common.exceptions import (
    AccountNotInitiatedError,
    MessageNotDeliveredError,
    OrderNotFoundError,
    RaiseError,
    RefundError,
    RequestFailedError,
    UnauthorizedError,
)
from .common.utils import RegularExpressions, extract_quantity, parse_amount, parse_currency, random_tag
from .types import (
    Balance,
    ChatShortcut,
    LotFields,
    LotShortcut,
    Message,
    Order,
    OrderShortcut,
    Review,
    SubCategory,
    UserProfile,
)

BASE_URL = "https://funpay.com"
DEFAULT_UA = (
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
)


class Account:
    def __init__(
        self,
        golden_key: str,
        user_agent: Optional[str] = None,
        requests_timeout: int = 15,
        proxy: Optional[dict] = None,
        locale: str = "ru",
    ):
        self.golden_key = (golden_key or "").strip()
        self.user_agent = user_agent or DEFAULT_UA
        self.requests_timeout = requests_timeout
        self.proxy = proxy
        self.locale = locale

        self.html: Optional[str] = None
        self.app_data: Optional[dict] = None
        self.id: Optional[int] = None
        self.username: Optional[str] = None
        self.active_sales: int = 0
        self.active_purchases: int = 0
        self.csrf_token: Optional[str] = None
        self.phpsessid: Optional[str] = None
        self.last_update: Optional[int] = None
        self.currency: Currency = Currency.RUB
        self.total_balance: float = 0.0
        self.balance: Balance = Balance()
        self.is_initiated: bool = False
        self.runner: Any = None
        self.__saved_chats: Dict[Any, ChatShortcut] = {}
        self.__raise_category_cache: Dict[int, List[int]] = {}

        self.session = requests.Session()
        self.session.headers.update({
            "User-Agent": self.user_agent,
            "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language": "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7",
        })
        if self.golden_key:
            self.session.cookies.set("golden_key", self.golden_key, domain="funpay.com")
        if self.proxy:
            self.session.proxies.update(self.proxy)

    def method(
        self,
        request_method: str,
        api_method: str,
        headers: Optional[dict] = None,
        payload: Any = None,
        exclude_phpsessid: bool = False,
        raise_not_200: bool = False,
    ) -> requests.Response:
        url = api_method if api_method.startswith("http") else urljoin(BASE_URL + "/", api_method.lstrip("/"))
        req_headers = dict(self.session.headers)
        if headers:
            req_headers.update(headers)
        cookies = None
        if exclude_phpsessid:
            cookies = {"golden_key": self.golden_key}
        if request_method.upper() == "GET":
            resp = self.session.get(
                url,
                headers=req_headers,
                params=payload if isinstance(payload, dict) else None,
                timeout=self.requests_timeout,
                cookies=cookies,
            )
        else:
            resp = self.session.post(
                url,
                headers=req_headers,
                data=payload,
                timeout=self.requests_timeout,
                cookies=cookies,
            )
        if resp.status_code == 403 or "golden_key" in resp.text and "/account/login" in resp.url:
            raise UnauthorizedError(resp)
        if raise_not_200 and resp.status_code != 200:
            raise RequestFailedError(resp)
        return resp

    def request(self, method: str, url: str, headers: Optional[dict] = None, payload: Any = None, raise_not_200: bool = False) -> requests.Response:
        return self.method(method, url, headers=headers, payload=payload, raise_not_200=raise_not_200)

    def get(self, update_phpsessid: bool = True) -> "Account":
        if not self.golden_key:
            raise UnauthorizedError(None)
        self.session.cookies.set("golden_key", self.golden_key, domain="funpay.com")
        resp = self.method("GET", BASE_URL + "/", raise_not_200=True)
        self.html = resp.text
        soup = BeautifulSoup(resp.text, "html.parser")
        body = soup.find("body")
        app_data_raw = body.get("data-app-data") if body else None
        if app_data_raw:
            try:
                self.app_data = json.loads(app_data_raw)
            except Exception:
                self.app_data = {}
        else:
            self.app_data = {}

        uid = self.app_data.get("userId")
        if not uid:
            raise UnauthorizedError(resp)
        self.id = int(uid)
        self.csrf_token = self.app_data.get("csrf-token")
        if update_phpsessid:
            self.phpsessid = self.session.cookies.get("PHPSESSID")

        user_link = soup.find("div", class_="user-link-name") or soup.find("a", class_="user-link-name")
        if user_link:
            self.username = user_link.get_text(strip=True)

        badge_sales = soup.find("a", href=re.compile(r"/orders/trade"))
        if badge_sales:
            b = badge_sales.find("span", class_="badge")
            if b:
                m = re.search(r"\d+", b.get_text(strip=True))
                self.active_sales = int(m.group(0)) if m else 0

        badge_purchases = soup.find("a", href=re.compile(r"^https?://funpay\.com/orders/?$|^/orders/?$"))
        if badge_purchases:
            b = badge_purchases.find("span", class_="badge")
            if b:
                m = re.search(r"\d+", b.get_text(strip=True))
                self.active_purchases = int(m.group(0)) if m else 0

        bal_el = soup.find("span", class_="badge-balance")
        if bal_el:
            bal_text = bal_el.get_text(" ", strip=True)
            self.currency = parse_currency(bal_text)
            self.total_balance = parse_amount(bal_text)
            if self.currency == Currency.USD:
                self.balance.total_usd = self.total_balance
                self.balance.available_usd = self.total_balance
            elif self.currency == Currency.EUR:
                self.balance.total_eur = self.total_balance
                self.balance.available_eur = self.total_balance
            else:
                self.balance.total_rub = self.total_balance
                self.balance.available_rub = self.total_balance

        self.last_update = int(time.time())
        self.is_initiated = True
        return self

    def _ensure_init(self):
        if not self.is_initiated:
            raise AccountNotInitiatedError()

    def runner_request(self, objects: List[dict], request_action: Optional[dict] = None) -> dict:
        self._ensure_init()
        payload: Dict[str, Any] = {
            "objects": json.dumps(objects),
            "request": json.dumps(request_action) if request_action else "false",
            "csrf_token": self.csrf_token or "",
        }
        headers = {
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "X-Requested-With": "XMLHttpRequest",
            "Origin": BASE_URL,
            "Referer": BASE_URL + "/chat/",
        }
        resp = self.method("POST", f"{BASE_URL}/runner/", headers=headers, payload=payload, raise_not_200=True)
        try:
            return resp.json()
        except Exception:
            raise RequestFailedError(resp, f"Invalid JSON from /runner/: {resp.text[:200]}")

    def send_message(
        self,
        chat_id: Any,
        text: Optional[str],
        chat_name: Optional[str] = None,
        intertwine: bool = True,
        add_to_ignore_list: bool = True,
        update_last_saved_message: bool = False,
        leave_as_unread: bool = False,
        image_id: Optional[int] = None,
    ) -> Message:
        self._ensure_init()
        if not text and not image_id:
            raise MessageNotDeliveredError(None, "Empty message", chat_id)

        request_payload: Dict[str, Any] = {
            "action": "chat_message",
            "data": {
                "node": chat_id,
                "last_message": -1,
                "content": str(text or ""),
            },
        }
        if image_id:
            request_payload["data"]["image_id"] = image_id

        objects = [
            {
                "type": "chat_node",
                "id": chat_id,
                "tag": "00000000",
                "data": {"node": chat_id, "last_message": -1, "content": ""},
            }
        ]
        data = self.runner_request(objects, request_action=request_payload)
        resp_obj = data.get("response") or {}
        if isinstance(resp_obj, dict) and resp_obj.get("error"):
            raise MessageNotDeliveredError(None, str(resp_obj.get("error")), chat_id)

        msg_id = 0
        for obj in data.get("objects") or []:
            if obj.get("type") == "chat_node" and obj.get("data") and obj["data"].get("messages"):
                msgs = obj["data"]["messages"]
                if msgs:
                    msg_id = int(msgs[-1].get("id") or 0)
        return Message(
            id=msg_id,
            text=text,
            chat_id=chat_id,
            chat_name=chat_name,
            author=self.username,
            author_id=self.id or 0,
            by_bot=True,
        )

    def get_chats(self, update: bool = False) -> Dict[Any, ChatShortcut]:
        self._ensure_init()
        if self.__saved_chats and not update:
            return self.__saved_chats
        objects = [
            {
                "type": "chat_bookmarks",
                "id": self.id,
                "tag": random_tag(),
                "data": False,
            }
        ]
        data = self.runner_request(objects)
        chats: Dict[Any, ChatShortcut] = {}
        for obj in data.get("objects") or []:
            if obj.get("type") != "chat_bookmarks":
                continue
            html = (obj.get("data") or {}).get("html") or ""
            soup = BeautifulSoup(html, "html.parser")
            for a in soup.find_all("a", class_="contact-item"):
                raw_id = a.get("data-id")
                try:
                    cid: Any = int(raw_id) if raw_id is not None else ""
                except ValueError:
                    cid = raw_id
                name_el = a.find("div", class_="media-user-name")
                name = name_el.get_text(strip=True) if name_el else str(cid)
                msg_el = a.find("div", class_="contact-item-message")
                last_text = msg_el.get_text(" ", strip=True) if msg_el else ""
                unread = "unread" in (a.get("class") or [])
                last_msg_id = 0
                raw_mid = a.get("data-node-msg")
                if raw_mid and str(raw_mid).isdigit():
                    last_msg_id = int(raw_mid)
                cs = ChatShortcut(
                    id=cid,
                    name=name,
                    last_message_text=last_text,
                    unread=unread,
                    html=str(a),
                    last_message_id=last_msg_id,
                    last_message_type=RegularExpressions.detect_message_type(last_text),
                )
                chats[cid] = cs
        self.__saved_chats = chats
        return chats

    def get_chat_history(
        self,
        chat_id: Any,
        last_message_id: int = 999999999999,
        interlocutor_username: Optional[str] = None,
        from_id: int = 0,
    ) -> List[Message]:
        self._ensure_init()
        headers = {"X-Requested-With": "XMLHttpRequest", "Referer": f"{BASE_URL}/chat/"}
        resp = self.method(
            "GET",
            f"{BASE_URL}/chat/history",
            headers=headers,
            payload={"node": chat_id, "last_message": last_message_id},
            raise_not_200=True,
        )
        data = resp.json()
        raw_msgs = data.get("chat", {}).get("messages", []) or []
        messages: List[Message] = []
        for m in raw_msgs:
            mid = int(m.get("id") or 0)
            if mid <= from_id:
                continue
            html = m.get("html") or ""
            soup = BeautifulSoup(html, "html.parser")
            text_el = soup.find("div", class_="chat-msg-text")
            text = text_el.get_text("\n", strip=True) if text_el else soup.get_text(" ", strip=True)
            auth_el = soup.find("a", class_="chat-msg-author-link") or soup.find("div", class_="media-user-name")
            author = auth_el.get_text(strip=True) if auth_el else interlocutor_username
            author_id = int(m.get("author") or 0)
            messages.append(
                Message(
                    id=mid,
                    text=text,
                    chat_id=chat_id,
                    chat_name=interlocutor_username,
                    author=author,
                    author_id=author_id,
                    html=html,
                    type=RegularExpressions.detect_message_type(text),
                )
            )
        return messages

    def get_sales(
        self,
        start_from: Optional[str] = None,
        include_paid: bool = True,
        include_closed: bool = True,
        include_refunded: bool = True,
        state: Optional[str] = None,
        id: Optional[str] = None,
        buyer: Optional[str] = None,
        game: Optional[int] = None,
        section: Optional[str] = None,
        locale: Optional[str] = None,
    ) -> Tuple[Optional[str], List[OrderShortcut]]:
        self._ensure_init()
        params: Dict[str, Any] = {}
        if start_from:
            params["continue"] = start_from
        if state:
            params["state"] = state
        if id:
            params["id"] = id
        if buyer:
            params["buyer"] = buyer
        if game:
            params["game"] = game
        if section:
            params["section"] = section

        resp = self.method("GET", f"{BASE_URL}/orders/trade", payload=params, raise_not_200=True)
        soup = BeautifulSoup(resp.text, "html.parser")
        orders: List[OrderShortcut] = []
        for row in soup.find_all("a", class_="tc-item"):
            classes = row.get("class") or []
            if "warning" in classes:
                status = OrderStatuses.REFUNDED
            elif "info" in classes:
                status = OrderStatuses.PAID
            else:
                status = OrderStatuses.CLOSED

            if status == OrderStatuses.PAID and not include_paid:
                continue
            if status == OrderStatuses.CLOSED and not include_closed:
                continue
            if status == OrderStatuses.REFUNDED and not include_refunded:
                continue

            oid_el = row.find("div", class_="tc-order")
            oid = (oid_el.get_text(strip=True) if oid_el else "").lstrip("#").upper()
            if not oid:
                continue
            desc_el = row.find("div", class_="order-desc")
            desc_text = ""
            subcat_name = ""
            if desc_el:
                d_div = desc_el.find("div")
                sub_div = desc_el.find("div", class_="text-muted")
                subcat_name = sub_div.get_text(strip=True) if sub_div else ""
                desc_text = d_div.get_text(" ", strip=True) if d_div else desc_el.get_text(" ", strip=True)

            buyer_el = row.find("div", class_="media-user-name")
            buyer_name = buyer_el.get_text(strip=True) if buyer_el else ""
            buyer_id = 0
            avatar_el = row.find("div", class_="avatar-photo")
            if avatar_el and avatar_el.get("data-href"):
                m = re.search(r"/users/(\d+)/", avatar_el["data-href"])
                if m:
                    buyer_id = int(m.group(1))

            price_el = row.find("div", class_="tc-price")
            price_raw = price_el.get_text(" ", strip=True) if price_el else ""
            price = parse_amount(price_raw)
            currency = parse_currency(price_raw)

            chat_id = None
            if self.id and buyer_id:
                ids = sorted([int(self.id), int(buyer_id)])
                chat_id = f"users-{ids[0]}-{ids[1]}"

            orders.append(
                OrderShortcut(
                    id=oid,
                    description=desc_text,
                    price=price,
                    currency=currency,
                    buyer_username=buyer_name,
                    buyer_id=buyer_id,
                    chat_id=chat_id,
                    status=status,
                    subcategory_name=subcat_name,
                    html=str(row),
                    amount=extract_quantity(desc_text, 1),
                )
            )

        next_input = soup.find("input", {"name": "continue"})
        next_id = next_input.get("value") if next_input else None
        return next_id, orders

    def get_order(self, order_id: str) -> Order:
        self._ensure_init()
        oid = str(order_id).lstrip("#").upper()
        resp = self.method("GET", f"{BASE_URL}/orders/{oid}/", raise_not_200=True)
        if "/orders/" not in resp.url:
            raise OrderNotFoundError(f"Order #{oid} not found")
        soup = BeautifulSoup(resp.text, "html.parser")

        status = OrderStatuses.PAID
        status_el = soup.find("span", class_="text-success")
        if status_el and "закрыт" in status_el.get_text(strip=True).lower():
            status = OrderStatuses.CLOSED
        warn_el = soup.find("span", class_="text-warning")
        if warn_el and "возврат" in warn_el.get_text(strip=True).lower():
            status = OrderStatuses.REFUNDED

        short_desc = ""
        full_desc = ""
        amount = 1
        sum_val = 0.0
        currency = Currency.RUB
        buyer_name = ""
        buyer_id = 0
        chat_id = None

        for pg in soup.find_all("div", class_="param-item"):
            h = pg.find("h5")
            label = h.get_text(strip=True).lower() if h else ""
            val_div = pg.find("div")
            val_text = val_div.get_text("\n", strip=True) if val_div else ""
            if "краткое описание" in label or "short description" in label:
                short_desc = val_text
            elif "подробное описание" in label or "detailed description" in label:
                full_desc = val_text
            elif "количество" in label or "amount" in label:
                amount = int(parse_amount(val_text) or 1)
            elif "сумма" in label or "total" in label:
                sum_val = parse_amount(val_text)
                currency = parse_currency(val_text)

        chat_el = soup.find("div", class_="chat")
        if chat_el and chat_el.get("data-id"):
            chat_id = chat_el.get("data-id")
            if str(chat_id).isdigit():
                chat_id = int(chat_id)
        if chat_el and chat_el.get("data-name"):
            chat_id = chat_el.get("data-name")

        user_link = soup.find("div", class_="chat-header")
        if user_link:
            a = user_link.find("a", href=re.compile(r"/users/\d+/"))
            if a:
                buyer_name = a.get_text(strip=True)
                m = re.search(r"/users/(\d+)/", a.get("href") or "")
                if m:
                    buyer_id = int(m.group(1))

        if not amount or amount <= 1:
            amount = extract_quantity(short_desc + " " + full_desc, 1)

        return Order(
            id=oid,
            status=status,
            short_description=short_desc,
            full_description=full_desc,
            sum=sum_val,
            price=sum_val,
            currency=currency,
            buyer_id=buyer_id,
            buyer_username=buyer_name,
            seller_id=self.id or 0,
            seller_username=self.username or "",
            chat_id=chat_id,
            html=resp.text,
            amount=amount,
            title=short_desc,
        )

    def refund(self, order_id: str) -> None:
        self._ensure_init()
        oid = str(order_id).lstrip("#").upper()
        headers = {
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "X-Requested-With": "XMLHttpRequest",
            "Referer": f"{BASE_URL}/orders/{oid}/",
        }
        payload = {"id": oid, "csrf_token": self.csrf_token or ""}
        resp = self.method("POST", f"{BASE_URL}/orders/refund", headers=headers, payload=payload)
        try:
            data = resp.json()
            if data.get("error"):
                raise RefundError(resp, str(data.get("msg") or data.get("error")))
        except RefundError:
            raise
        except Exception:
            if resp.status_code != 200:
                raise RefundError(resp, f"Refund HTTP {resp.status_code}")

    def raise_lots(self, category_id: int, subcategories: Optional[List[int]] = None, exclude: Optional[List[int]] = None) -> bool:
        self._ensure_init()
        node_ids = list(subcategories or self.__raise_category_cache.get(category_id) or [])
        if exclude:
            node_ids = [n for n in node_ids if n not in exclude]
        payload: List[Tuple[str, Any]] = [("game_id", str(category_id))]
        for nid in node_ids:
            payload.append(("node_ids[]", str(nid)))
        headers = {
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "X-Requested-With": "XMLHttpRequest",
        }
        resp = self.method("POST", f"{BASE_URL}/lots/raise", headers=headers, payload=payload)
        try:
            data = resp.json()
        except Exception:
            raise RaiseError(resp, category_id, f"Raise HTTP {resp.status_code}")
        if data.get("error"):
            raise RaiseError(resp, category_id, str(data.get("msg") or "Wait before raising again"))
        return True

    def raise_all_user_lots(self) -> List[str]:
        self._ensure_init()
        if not self.id:
            return []
        resp = self.method("GET", f"{BASE_URL}/users/{self.id}/", raise_not_200=True)
        matches = sorted(set(re.findall(r"/lots/(\d+)/trade", resp.text)))
        results: List[str] = []
        for node_id in matches[:8]:
            try:
                t_resp = self.method("GET", f"{BASE_URL}/lots/{node_id}/trade", raise_not_200=True)
                game_m = re.search(r'data-game="(\d+)"', t_resp.text)
                if not game_m:
                    continue
                game_id = int(game_m.group(1))
                node_ids = [int(x) for x in set(re.findall(r'data-node="(\d+)"', t_resp.text))]
                if not node_ids:
                    node_ids = [int(node_id)]
                self.__raise_category_cache[game_id] = node_ids
                self.raise_lots(game_id, node_ids)
                results.append(f"Поднята категория #{game_id} ({len(node_ids)} разд.)")
            except RaiseError as e:
                clean = re.sub(r"<[^>]*>", "", e.error_message)
                results.append(f"Категория {node_id}: {clean}")
            except Exception as e:
                results.append(f"Категория {node_id}: ошибка ({e})")
        return results

    def get_user(self, user_id: int) -> UserProfile:
        self._ensure_init()
        resp = self.method("GET", f"{BASE_URL}/users/{user_id}/", raise_not_200=True)
        soup = BeautifulSoup(resp.text, "html.parser")
        name_el = soup.find("span", class_="mr4")
        username = name_el.get_text(strip=True) if name_el else str(user_id)
        return UserProfile(id=user_id, username=username, html=resp.text)

    def get_balance(self, lot_id: int = 0) -> Balance:
        self.get(update_phpsessid=False)
        return self.balance

    def get_lot_fields(self, lot_id: int) -> LotFields:
        self._ensure_init()
        resp = self.method("GET", f"{BASE_URL}/lots/offerEdit?offer={lot_id}", raise_not_200=True)
        soup = BeautifulSoup(resp.text, "html.parser")
        form = soup.find("form", class_="form-offer-editor")
        fields: Dict[str, Any] = {"offer_id": str(lot_id)}
        if form:
            for inp in form.find_all(["input", "textarea", "select"]):
                name = inp.get("name")
                if not name:
                    continue
                if inp.name == "textarea":
                    fields[name] = inp.get_text()
                elif inp.name == "select":
                    sel = inp.find("option", selected=True)
                    fields[name] = sel.get("value") if sel else ""
                elif inp.get("type") == "checkbox":
                    if inp.has_attr("checked"):
                        fields[name] = inp.get("value") or "on"
                else:
                    fields[name] = inp.get("value") or ""
        return LotFields(lot_id=lot_id, fields=fields)

    def save_lot(self, lot_fields: LotFields) -> None:
        self._ensure_init()
        payload = dict(lot_fields.fields)
        payload["csrf_token"] = self.csrf_token or ""
        headers = {
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "X-Requested-With": "XMLHttpRequest",
        }
        resp = self.method("POST", f"{BASE_URL}/lots/offerSave", headers=headers, payload=payload, raise_not_200=True)
        data = resp.json()
        if data.get("error"):
            raise RequestFailedError(resp, str(data.get("error")))

    def delete_lot(self, lot_id: int) -> None:
        self._ensure_init()
        payload = {"offer_id": str(lot_id), "deleted": "1", "csrf_token": self.csrf_token or ""}
        headers = {
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
            "X-Requested-With": "XMLHttpRequest",
        }
        self.method("POST", f"{BASE_URL}/lots/offerSave", headers=headers, payload=payload, raise_not_200=True)
