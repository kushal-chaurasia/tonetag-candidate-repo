"""Simulates weak-network devices resending the same order 2-3 times, concurrently.
  python3 driver.py [--orders 50]
Prints how many orders were created vs how many unique orders were sent."""
import argparse, random, threading, time
from chaos import Chaos
from store import OrderStore
from order_api import OrderAPI


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--orders", type=int, default=50)
    a = ap.parse_args()
    store = OrderStore()
    api = OrderAPI(store)
    resp, lock, threads = {}, threading.Lock(), []

    def send(key, payload):
        time.sleep(random.random() * 0.02)
        try:
            r = api.create_order(key, payload)
            out = (r.status, tuple(sorted(r.body.items())))
        except Exception as e:
            out = ("EXC", type(e).__name__)
        with lock:
            resp.setdefault(key, []).append(out)

    for i in range(a.orders):
        key, payload = f"dev1-{i}", {"merchant_id": "m1", "item": "rice", "qty": i + 1}
        for _ in range(random.choice([2, 3])):
            t = threading.Thread(target=send, args=(key, payload)); threads.append(t); t.start()
    for t in threads:
        t.join()
    inconsistent = sum(1 for v in resp.values() if len(set(v)) > 1)
    print(f"unique orders sent : {a.orders}")
    print(f"orders in store    : {store.order_count()}   (want {a.orders})")
    print(f"keys with differing responses: {inconsistent}   (want 0)")


if __name__ == "__main__":
    main()
