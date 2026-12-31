class FunPayAPIError(Exception):
    pass


class AccountNotInitiatedError(FunPayAPIError):
    def __init__(self):
        super().__init__("Account is not initiated. Call account.get() first.")


class RequestFailedError(FunPayAPIError):
    def __init__(self, response=None, message: str = ""):
        self.response = response
        self.status_code = getattr(response, "status_code", None)
        self.url = getattr(response, "url", "")
        super().__init__(message or f"Request failed: {self.status_code} {self.url}")


class UnauthorizedError(RequestFailedError):
    def __init__(self, response=None):
        super().__init__(response, "Unauthorized: invalid or expired golden_key")


class WithdrawError(RequestFailedError):
    def __init__(self, response=None, error_message: str = ""):
        self.error_message = error_message
        super().__init__(response, error_message or "Withdraw failed")


class RaiseError(RequestFailedError):
    def __init__(self, response=None, category=None, error_message: str = "", wait_time=None):
        self.category = category
        self.error_message = error_message
        self.wait_time = wait_time
        super().__init__(response, error_message or "Raise lots failed")


class ImageUploadError(RequestFailedError):
    def __init__(self, response=None, error_message: str = ""):
        self.error_message = error_message
        super().__init__(response, error_message or "Image upload failed")


class MessageNotDeliveredError(RequestFailedError):
    def __init__(self, response=None, error_message: str = "", chat_id=None):
        self.error_message = error_message
        self.chat_id = chat_id
        super().__init__(response, error_message or f"Message not delivered to {chat_id}")


class FeedbackEditingError(RequestFailedError):
    pass


class LotParsingError(RequestFailedError):
    pass


class LotSavingError(RequestFailedError):
    pass


class RefundError(RequestFailedError):
    pass


class OrderNotFoundError(FunPayAPIError):
    pass
