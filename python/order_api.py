"""TODO (candidate): create exactly ONE order per idempotency key, even under retries and
simultaneous duplicates, and return the same response every time.

Keep the class/method signature and the Response shape: tests and driver use them.
Requests: payload = {"merchant_id": str, "item": str, "qty": int}
"""
import time, uuid
from dataclasses import dataclass, field


@dataclass
class Response:
    status: int
    body: dict = field(default_factory=dict)


class OrderAPI:
    def __init__(self, store):
        self.store = store

    def create_order(self, idempotency_key, payload) -> Response:
        # Naive starter: every call creates a new order. This is the bug to fix.
        order = {"order_id": str(uuid.uuid4()), "idempotency_key": str(uuid.uuid4()),
                 "payload": payload, "created_at": time.time()}
        self.store.insert_order(order)
        return Response(201, {"order_id": order["order_id"], "status": "CREATED"})
