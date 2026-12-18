import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Mock order database. Behaviour is driven by chaos.json. Do not modify during the interview.
 *
 * insertOrder enforces a UNIQUE constraint on order.get("idempotency_key") (like a DB unique
 * index) unless chaos "store.unique_index" is false.
 * If chaos "store.crash_after_write" is true, insertOrder persists the row and then throws
 * CrashError, as if the process died before it could respond.
 *
 * Orders are maps with keys: order_id, idempotency_key, payload, created_at (plus anything
 * the candidate adds, e.g. fingerprint).
 */
public class OrderStore {
    private final Chaos chaos;
    private final List<Map<String, Object>> orders = new ArrayList<>();
    private final Object lock = new Object();

    public OrderStore() {
        this(new Chaos());
    }

    public OrderStore(Chaos chaos) {
        this.chaos = chaos;
    }

    private void latency() {
        long ms = (long) chaos.getNum("store.latency_ms", 10);
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Returns the stored order with this idempotency key, or null if none. */
    public Map<String, Object> getOrderByKey(String key) {
        latency();
        synchronized (lock) {
            for (Map<String, Object> o : orders) {
                if (Objects.equals(o.get("idempotency_key"), key)) {
                    return o;
                }
            }
            return null;
        }
    }

    /** Inserts a copy of the order. Throws DuplicateKey or CrashError as configured. */
    public void insertOrder(Map<String, Object> order) {
        latency();
        synchronized (lock) {
            if (chaos.getBool("store.unique_index", true)) {
                for (Map<String, Object> o : orders) {
                    if (Objects.equals(o.get("idempotency_key"), order.get("idempotency_key"))) {
                        throw new DuplicateKey(String.valueOf(order.get("idempotency_key")));
                    }
                }
            }
            orders.add(new LinkedHashMap<>(order));
        }
        if (chaos.getBool("store.crash_after_write", false)) {
            throw new CrashError("process died after write");
        }
    }

    public int orderCount() {
        synchronized (lock) {
            return orders.size();
        }
    }
}
