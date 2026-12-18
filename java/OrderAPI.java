import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * TODO (candidate): create exactly ONE order per idempotency key, even under retries and
 * simultaneous duplicates, and return the same response every time.
 *
 * Keep the class/method signature and the Response shape: tests and driver use them.
 * Requests: payload = Map with "merchant_id" (String), "item" (String), "qty" (Integer).
 *
 * Names (mirror the Python kwargs and methods):
 *   new OrderAPI(OrderStore store)
 *   Response createOrder(String idempotencyKey, Map<String, Object> payload)
 *   record Response(int status, Map<String, Object> body)              // Response.java
 *   OrderStore: getOrderByKey(key) -> order map or null; insertOrder(order); orderCount()
 *   Exceptions: DuplicateKey, CrashError (both unchecked)
 */
public class OrderAPI {
    private final OrderStore store;

    public OrderAPI(OrderStore store) {
        this.store = store;
    }

    public Response createOrder(String idempotencyKey, Map<String, Object> payload) {
        // Naive starter: every call creates a new order. This is the bug to fix.
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("order_id", UUID.randomUUID().toString());
        order.put("idempotency_key", UUID.randomUUID().toString());
        order.put("payload", payload);
        order.put("created_at", System.currentTimeMillis() / 1000.0);
        store.insertOrder(order);
        return new Response(201, Map.<String, Object>of(
                "order_id", order.get("order_id"), "status", "CREATED"));
    }
}
