import time
from ..common.enums import EventTypes
from ..types import ChatShortcut, Message, OrderShortcut


class BaseEvent:
    def __init__(self, runner_tag: str, event_type: EventTypes, event_time=None):
        self.runner_tag = runner_tag
        self.type = event_type
        self.time = event_time if event_time is not None else time.time()


class InitialChatEvent(BaseEvent):
    def __init__(self, runner_tag: str, chat_obj: ChatShortcut):
        super().__init__(runner_tag, EventTypes.INITIAL_CHAT)
        self.chat = chat_obj


class ChatsListChangedEvent(BaseEvent):
    def __init__(self, runner_tag: str):
        super().__init__(runner_tag, EventTypes.CHATS_LIST_CHANGED)


class LastChatMessageChangedEvent(BaseEvent):
    def __init__(self, runner_tag: str, chat_obj: ChatShortcut):
        super().__init__(runner_tag, EventTypes.LAST_CHAT_MESSAGE_CHANGED)
        self.chat = chat_obj


class NewMessageEvent(BaseEvent):
    def __init__(self, runner_tag: str, message_obj: Message, stack=None):
        super().__init__(runner_tag, EventTypes.NEW_MESSAGE)
        self.message = message_obj
        self.stack = stack


class InitialOrderEvent(BaseEvent):
    def __init__(self, runner_tag: str, order_obj: OrderShortcut):
        super().__init__(runner_tag, EventTypes.INITIAL_ORDER)
        self.order = order_obj


class OrdersListChangedEvent(BaseEvent):
    def __init__(self, runner_tag: str, purchases: int, sales: int):
        super().__init__(runner_tag, EventTypes.ORDERS_LIST_CHANGED)
        self.purchases = purchases
        self.sales = sales


class NewOrderEvent(BaseEvent):
    def __init__(self, runner_tag: str, order_obj: OrderShortcut):
        super().__init__(runner_tag, EventTypes.NEW_ORDER)
        self.order = order_obj


class OrderStatusChangedEvent(BaseEvent):
    def __init__(self, runner_tag: str, order_obj: OrderShortcut):
        super().__init__(runner_tag, EventTypes.ORDER_STATUS_CHANGED)
        self.order = order_obj
