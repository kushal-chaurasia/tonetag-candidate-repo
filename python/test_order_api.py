import json, os, tempfile, threading, unittest
from chaos import Chaos
from store import OrderStore
from order_api import OrderAPI

DEFAULTS = {"store.latency_ms": 20, "store.unique_index": True, "store.crash_after_write": False}
P = {"merchant_id": "m1", "item": "rice", "qty": 2}


class T(unittest.TestCase):
    def setUp(self):
        fd, path = tempfile.mkstemp(suffix=".json")
        with os.fdopen(fd, "w") as f:
            json.dump(DEFAULTS, f)
        self.addCleanup(os.remove, path)
        self.chaos = Chaos(path)
        self.store = OrderStore(self.chaos)
        self.api = OrderAPI(self.store)

    def blast(self, key, payload, n=30):
        out, ts = [], []
        lock = threading.Lock()

        def go():
            try:
                r = self.api.create_order(key, payload)
                with lock:
                    out.append(r)
            except Exception as e:
                with lock:
                    out.append(e)
        for _ in range(n):
            ts.append(threading.Thread(target=go))
        [t.start() for t in ts]
        [t.join() for t in ts]
        return out

    def test_creates_order(self):
        r = self.api.create_order("k1", P)
        self.assertEqual(r.status, 201)
        self.assertIn("order_id", r.body)
        self.assertEqual(self.store.order_count(), 1)

    def test_sequential_retries_return_same_response(self):
        rs = [self.api.create_order("k1", P) for _ in range(3)]
        self.assertEqual(self.store.order_count(), 1)
        self.assertTrue(all(r == rs[0] for r in rs))

    def test_concurrent_duplicates_create_one_order(self):
        rs = self.blast("k1", P)
        self.assertEqual(self.store.order_count(), 1)
        self.assertTrue(all(not isinstance(r, Exception) for r in rs), rs[:3])
        self.assertTrue(all(r == rs[0] for r in rs))

    def test_distinct_keys_create_distinct_orders(self):
        a, b = self.api.create_order("k1", P), self.api.create_order("k2", P)
        self.assertNotEqual(a.body["order_id"], b.body["order_id"])
        self.assertEqual(self.store.order_count(), 2)

    def test_same_key_different_payload_rejected(self):
        self.api.create_order("k1", P)
        r = self.api.create_order("k1", {**P, "qty": 99})
        self.assertEqual(r.status, 422)
        self.assertEqual(self.store.order_count(), 1)

    def test_validation(self):
        self.assertEqual(self.api.create_order("", P).status, 400)
        self.assertEqual(self.api.create_order("k1", {**P, "qty": 0}).status, 400)
        self.assertEqual(self.store.order_count(), 0)

    def test_crash_after_write_then_retry_is_still_one_order(self):
        self.chaos.set("store.crash_after_write", True)
        try:
            self.api.create_order("k1", P)
        except Exception:
            pass
        self.chaos.set("store.crash_after_write", False)
        r = self.api.create_order("k1", P)
        self.assertEqual(r.status, 201)
        self.assertEqual(self.store.order_count(), 1)

    def test_concurrent_duplicates_without_unique_index(self):
        """Failure we introduce: the unique index was dropped in a migration."""
        self.chaos.set("store.unique_index", False)
        rs = self.blast("k1", P)
        self.assertEqual(self.store.order_count(), 1)
        self.assertTrue(all(r == rs[0] for r in rs))


if __name__ == "__main__":
    unittest.main()
