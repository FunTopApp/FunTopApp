import random
import re
import string
from .enums import Currency, MessageTypes


def random_tag(length: int = 10) -> str:
    return "".join(random.choice(string.digits + string.ascii_lowercase) for _ in range(length))


def parse_currency(raw: str) -> Currency:
    s = (raw or "").strip()
    if "₽" in s or "RUB" in s.upper() or "руб" in s.lower():
        return Currency.RUB
    if "$" in s or "USD" in s.upper():
        return Currency.USD
    if "€" in s or "EUR" in s.upper():
        return Currency.EUR
    return Currency.UNKNOWN


def parse_amount(raw: str) -> float:
    if not raw:
        return 0.0
    cleaned = raw.replace("\xa0", "").replace(" ", "").replace(",", ".")
    match = re.search(r"-?\d+(?:\.\d+)?", cleaned)
    if not match:
        return 0.0
    try:
        return float(match.group(0))
    except ValueError:
        return 0.0


def extract_tg_username(text: str) -> str:
    if not text:
        return ""
    match = re.search(r"@([A-Za-z0-9_]{4,32})", text)
    if match:
        return match.group(1)
    match_link = re.search(r"t\.me/([A-Za-z0-9_]{4,32})", text, re.IGNORECASE)
    if match_link:
        return match_link.group(1)
    return ""


def extract_quantity(text: str, default: int = 1) -> int:
    if not text:
        return default
    # Match patterns like "500 stars", "100 звёзд", "x250", "50 шт."
    patterns = [
        r"(\d{1,6})\s*(?:шт|pcs|stars?|зв[её]зд[аы]?)",
        r"(?:кол-?во|количество|amount|qty)[:\s]*(\d{1,6})",
        r"x\s*(\d{1,6})",
    ]
    for pat in patterns:
        m = re.search(pat, text, re.IGNORECASE)
        if m:
            try:
                val = int(m.group(1))
                if val > 0:
                    return val
            except ValueError:
                pass
    return default


class RegularExpressions:
    ORDER_PURCHASED = re.compile(r"(?:оплатил заказ|paid for order)\s*#([A-Z0-9]{6,12})", re.IGNORECASE)
    ORDER_CONFIRMED = re.compile(r"(?:подтвердил выполнение заказа|confirmed the order)\s*#([A-Z0-9]{6,12})", re.IGNORECASE)
    ORDER_CONFIRMED_BY_ADMIN = re.compile(r"(?:администратор.*подтвердил|admin.*confirmed).*#([A-Z0-9]{6,12})", re.IGNORECASE)
    ORDER_REOPENED = re.compile(r"(?:повторно открыл|reopened).*#([A-Z0-9]{6,12})", re.IGNORECASE)
    REFUND = re.compile(r"(?:вернул деньги|refunded).*#([A-Z0-9]{6,12})", re.IGNORECASE)
    ORDER_ID = re.compile(r"#([A-Z0-9]{6,12})", re.IGNORECASE)
    FEEDBACK = re.compile(r"(?:написал отзыв к заказу|left a review for order)\s*#([A-Z0-9]{6,12})", re.IGNORECASE)

    @classmethod
    def detect_message_type(cls, text: str) -> MessageTypes:
        if not text:
            return MessageTypes.NON_SYSTEM
        if cls.ORDER_PURCHASED.search(text):
            return MessageTypes.ORDER_PURCHASED
        if cls.ORDER_CONFIRMED_BY_ADMIN.search(text):
            return MessageTypes.ORDER_CONFIRMED_BY_ADMIN
        if cls.ORDER_CONFIRMED.search(text):
            return MessageTypes.ORDER_CONFIRMED
        if cls.REFUND.search(text):
            return MessageTypes.REFUND
        if cls.ORDER_REOPENED.search(text):
            return MessageTypes.ORDER_REOPENED
        if cls.FEEDBACK.search(text):
            return MessageTypes.NEW_FEEDBACK
        return MessageTypes.NON_SYSTEM
