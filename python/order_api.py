"""Candidate template: implement OrderAPI.create_order.

Goal: create exactly ONE order per idempotency key, even under retries and simultaneous
duplicates, and return the same response every time.

Keep the class/method signature and the Response shape: tests and driver use them.

Request
    create_order(idempotency_key: str, payload: dict) -> Response
    payload = {"merchant_id": str, "item": str, "qty": int}

Expected responses
    201  {"order_id": <str>, "status": "CREATED"}
         New order created, OR the same key + same payload seen again (replay).
         A replay must return the identical order_id/body as the first call.
    400  {"error": <str>}
         Validation failure: empty/missing idempotency key, missing merchant_id or item,
         qty not a positive integer. Nothing must be written to the store.
    422  {"error": <str>}
         Same idempotency key reused with a DIFFERENT payload. Do not create or change anything.
    raise
         If the store fails without a response (e.g. CrashError), let the call fail. A later
         retry with the same key must still result in exactly one order and a 201.

Things to think about (see PROBLEM.md)
    - Simultaneous duplicates of the same key (threads / processes)
    - Process dying after the order was written but before responding
    - What if the store has no unique index? (chaos.json: store.unique_index = false)
    - Store API: get_order_by_key(key), insert_order(order), raises DuplicateKey / CrashError.
      Orders stored must include "idempotency_key" set to the real key.
"""
from dataclasses import dataclass, field


@dataclass
class Response:
    status: int
    body: dict = field(default_factory=dict)


class OrderAPI:
    def __init__(self, store):
        self.store = store

    def create_order(self, idempotency_key, payload) -> Response:
        # TODO (candidate)
        raise NotImplementedError
