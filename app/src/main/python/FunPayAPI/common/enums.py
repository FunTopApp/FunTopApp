from enum import Enum


class MessageTypes(Enum):
    NON_SYSTEM = 0
    ORDER_PURCHASED = 1
    ORDER_CONFIRMED = 2
    NEW_FEEDBACK = 3
    NEW_FEEDBACK_ANSWER = 4
    FEEDBACK_CHANGED = 5
    FEEDBACK_DELETED = 6
    REFUND = 7
    FEEDBACK_ANSWER_CHANGED = 8
    FEEDBACK_ANSWER_DELETED = 9
    ORDER_CONFIRMED_BY_ADMIN = 10
    PARTIAL_REFUND = 11
    ORDER_REOPENED = 12
    DEAR_VENDORS = 13


class OrderStatuses(Enum):
    PAID = 0
    CLOSED = 1
    REFUNDED = 2


class SubCategoryTypes(Enum):
    COMMON = 0
    CURRENCY = 1


class EventTypes(Enum):
    INITIAL_CHAT = 0
    CHATS_LIST_CHANGED = 1
    LAST_CHAT_MESSAGE_CHANGED = 2
    NEW_MESSAGE = 3
    INITIAL_ORDER = 4
    ORDERS_LIST_CHANGED = 5
    NEW_ORDER = 6
    ORDER_STATUS_CHANGED = 7


class Currency(Enum):
    RUB = "₽"
    USD = "$"
    EUR = "€"
    UNKNOWN = ""

    def __str__(self) -> str:
        return self.value


class Wallet(Enum):
    QIWI = 0
    YOO = 1
    BINANCE = 2
    TRC = 3
    CARD_RUB = 4
    CARD_USD = 5
    CARD_EUR = 6
    CARD_UAH = 7
    SBP = 8
    UNKNOWN = 99
