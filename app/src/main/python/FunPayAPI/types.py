from dataclasses import dataclass, field
from typing import Any, Dict, List, Optional
from .common.enums import Currency, MessageTypes, OrderStatuses, SubCategoryTypes


@dataclass
class Balance:
    total_rub: float = 0.0
    available_rub: float = 0.0
    total_usd: float = 0.0
    available_usd: float = 0.0
    total_eur: float = 0.0
    available_eur: float = 0.0


@dataclass
class Message:
    id: int
    text: Optional[str]
    chat_id: Any
    chat_name: Optional[str]
    author: Optional[str]
    author_id: int
    html: str = ""
    image_link: Optional[str] = None
    determine_msg_type: bool = True
    badge: Optional[str] = None
    by_bot: bool = False
    type: MessageTypes = MessageTypes.NON_SYSTEM
    interlocutor_id: Optional[int] = None

    def __str__(self) -> str:
        return self.text or ""


@dataclass
class ChatShortcut:
    id: Any
    name: str
    last_message_text: str
    unread: bool = False
    html: str = ""
    last_message_id: int = 0
    last_by_bot: bool = False
    determine_msg_type: bool = True
    last_message_type: MessageTypes = MessageTypes.NON_SYSTEM

    def __str__(self) -> str:
        return f"Chat({self.id}, {self.name})"


@dataclass
class Chat:
    id: Any
    name: str
    looking_link: Optional[str] = None
    looking_text: Optional[str] = None
    html: str = ""
    messages: List[Message] = field(default_factory=list)


@dataclass
class SubCategory:
    id: int
    type: SubCategoryTypes
    name: str
    category: Optional["Category"] = None


@dataclass
class Category:
    id: int
    name: str
    subcategories: List[SubCategory] = field(default_factory=list)


@dataclass
class OrderShortcut:
    id: str
    description: str
    price: float
    currency: Currency
    buyer_username: str
    buyer_id: int
    chat_id: Any
    status: OrderStatuses
    date: Any = None
    subcategory_name: str = ""
    subcategory: Optional[SubCategory] = None
    html: str = ""
    dont_search_amount: bool = False
    amount: int = 1


@dataclass
class Order:
    id: str
    status: OrderStatuses
    subcategory: Optional[SubCategory] = None
    lot_params: List[Any] = field(default_factory=list)
    short_description: Optional[str] = None
    full_description: Optional[str] = None
    sum: float = 0.0
    price: float = 0.0
    currency: Currency = Currency.RUB
    buyer_id: int = 0
    buyer_username: str = ""
    seller_id: int = 0
    seller_username: str = ""
    chat_id: Any = None
    html: str = ""
    review: Optional["Review"] = None
    order_secrets: List[str] = field(default_factory=list)
    amount: int = 1
    title: str = ""

    @property
    def description(self) -> str:
        return self.short_description or self.title or ""


@dataclass
class Review:
    stars: Optional[int]
    text: Optional[str]
    reply: Optional[str]
    anonymous: bool
    html: str = ""
    order_id: Optional[str] = None
    author: Optional[str] = None
    author_id: Optional[int] = None


@dataclass
class LotShortcut:
    id: Any
    server: Optional[str]
    description: Optional[str]
    price: float
    currency: Currency
    subcategory: Optional[SubCategory]
    my_lot: bool = False
    seller: Optional[Dict[str, Any]] = None
    html: str = ""
    auto: bool = False
    promo: bool = False
    amount: Optional[int] = None


@dataclass
class LotFields:
    lot_id: int
    fields: Dict[str, Any] = field(default_factory=dict)
    subcategory: Optional[SubCategory] = None
    currency: Currency = Currency.RUB
    calc_result: Any = None

    @property
    def title_ru(self) -> str:
        return str(self.fields.get("fields[summary][ru]", ""))

    @property
    def description_ru(self) -> str:
        return str(self.fields.get("fields[desc][ru]", ""))

    @property
    def price(self) -> float:
        try:
            return float(str(self.fields.get("price", 0)).replace(",", "."))
        except Exception:
            return 0.0

    @price.setter
    def price(self, value: float):
        self.fields["price"] = str(value)

    @property
    def amount(self) -> Optional[int]:
        raw = self.fields.get("amount")
        try:
            return int(raw) if raw not in (None, "") else None
        except Exception:
            return None

    @amount.setter
    def amount(self, value: int):
        self.fields["amount"] = str(value)

    @property
    def active(self) -> bool:
        return self.fields.get("active") == "on"

    @active.setter
    def active(self, value: bool):
        if value:
            self.fields["active"] = "on"
        else:
            self.fields.pop("active", None)


@dataclass
class UserProfile:
    id: int
    username: str
    profile_photo: str = ""
    online: bool = False
    banned: bool = False
    html: str = ""
    lots: List[LotShortcut] = field(default_factory=list)
