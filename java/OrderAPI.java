import java.util.Map;

/**
 * Candidate template: implement OrderAPI.createOrder.
 *
 * Goal: create exactly ONE order per idempotency key, even under retries and simultaneous
 * duplicates, and return the same response every time.
 *
 * Keep the class/method signature and the Response shape: tests and driver use them.
 *
 * Request
 *   Response createOrder(String idempotencyKey, Map<String, Object> payload)
 *   payload = Map with "merchant_id" (String), "item" (String), "qty" (Integer)
 *
 * Expected responses
 *   201 {"order_id": <String>, "status": "CREATED"}
 *       New order created, OR the same key + same payload seen again (replay).
 *       A replay must return the identical order_id/body as the first call.
 *   400 {"error": <String>}
 *       Validation failure: empty/null idempotency key, missing merchant_id or item,
 *       qty not a positive integer. Nothing must be written to the store.
 *   422 {"error": <String>}
 *       Same idempotency key reused with a DIFFERENT payload. Do not create or change anything.
 *   throw
 *       The store failed without a response (CrashError). A later retry with the same key must
 *       still result in exactly one order and a 201.
 *
 * Things to think about (see PROBLEM.md)
 *   - Simultaneous duplicates of the same key (threads / processes)
 *   - Process dying after the order was written but before responding
 *   - What if the store has no unique index? (chaos.json: store.unique_index = false)
 *
 * Store API (OrderStore): getOrderByKey(key) -> order map or null; insertOrder(order);
 *   orderCount(). Exceptions DuplicateKey, CrashError (both unchecked).
 *   Stored orders must include "idempotency_key" set to the real key.
 *   Response is a record: Response(int status, Map<String, Object> body)  // Response.java
 */
public class OrderAPI {
    private final OrderStore store;

    public OrderAPI(OrderStore store) {
        this.store = store;
    }

    public Response createOrder(String idempotencyKey, Map<String, Object> payload) {
        // TODO (candidate)
        throw new UnsupportedOperationException("not implemented");
    }
}
