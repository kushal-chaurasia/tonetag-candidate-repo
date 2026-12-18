"""Mock order database. Behaviour is driven by chaos.json. Do not modify during the interview.

insert_order enforces a UNIQUE constraint on order["idempotency_key"] (like a DB unique index)
unless chaos "store.unique_index" is false.
If chaos "store.crash_after_write" is true, insert_order persists the row and then raises
CrashError, as if the process died before it could respond.
"""
import threading, time
from chaos import Chaos


class DuplicateKey(Exception):
    pass


class CrashError(Exception):
    pass


class OrderStore:
    def __init__(self, chaos=None):
        self.chaos = chaos or Chaos()
        self._orders = []
        self._lock = threading.Lock()

    def _latency(self):
        time.sleep(self.chaos.get("store.latency_ms", 10) / 1000.0)

    def get_order_by_key(self, key):
        self._latency()
        with self._lock:
            return next((o for o in self._orders if o["idempotency_key"] == key), None)

    def insert_order(self, order):
        self._latency()
        with self._lock:
            if self.chaos.get("store.unique_index", True):
                if any(o["idempotency_key"] == order["idempotency_key"] for o in self._orders):
                    raise DuplicateKey(order["idempotency_key"])
            self._orders.append(dict(order))
        if self.chaos.get("store.crash_after_write", False):
            raise CrashError("process died after write")

    def order_count(self):
        with self._lock:
            return len(self._orders)
