import json
import os
import time
from typing import Any, List


def load_cache(path: str, default: Any = None):
    if not os.path.exists(path):
        return default if default is not None else {}
    try:
        with open(path, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return default if default is not None else {}


def save_cache(path: str, data: Any):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)


def time_to_str(seconds: int) -> str:
    seconds = max(0, int(seconds))
    h = seconds // 3600
    m = (seconds % 3600) // 60
    s = seconds % 60
    if h:
        return f"{h}ч {m}м {s}с"
    if m:
        return f"{m}м {s}с"
    return f"{s}с"


def format_order_text(text: str, order) -> str:
    if not text:
        return ""
    return (
        text.replace("$full", str(getattr(order, "full_description", "") or getattr(order, "description", "")))
        .replace("$description", str(getattr(order, "description", "")))
        .replace("$order_id", str(getattr(order, "id", "")))
        .replace("$order_title", str(getattr(order, "description", "")))
        .replace("$order_amount", str(getattr(order, "amount", 1)))
        .replace("$order_price", str(getattr(order, "price", 0)))
        .replace("$username", str(getattr(order, "buyer_username", "")))
        .replace("$buyer", str(getattr(order, "buyer_username", "")))
        .replace("{order_id}", str(getattr(order, "id", "")))
        .replace("{username}", str(getattr(order, "buyer_username", "")))
    )


def format_msg_text(text: str, message) -> str:
    if not text:
        return ""
    return (
        text.replace("$username", str(getattr(message, "author", "") or getattr(message, "chat_name", "")))
        .replace("$message_text", str(getattr(message, "text", "")))
        .replace("$chat_id", str(getattr(message, "chat_id", "")))
        .replace("$chat_name", str(getattr(message, "chat_name", "")))
        .replace("$date_text", time.strftime("%d.%m.%Y"))
        .replace("$full_time", time.strftime("%H:%M:%S"))
        .replace("{username}", str(getattr(message, "author", "") or getattr(message, "chat_name", "")))
    )


def count_products(path: str) -> int:
    if not os.path.exists(path):
        return 0
    with open(path, "r", encoding="utf-8") as f:
        return sum(1 for line in f if line.strip())


def get_products(path: str, amount: int = 1) -> List[str]:
    if not os.path.exists(path):
        return []
    with open(path, "r", encoding="utf-8") as f:
        lines = [line.rstrip("\r\n") for line in f if line.strip()]
    taken = lines[:amount]
    remaining = lines[amount:]
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(remaining))
    return taken
