import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Dependency-free port of test_order_api.py. Run with: make test
 * Prints PASS/FAIL per test, exits non-zero if any test fails.
 */
public class Tests {

    static final String DEFAULTS = "{\n"
            + "  \"store.latency_ms\": 20,\n"
            + "  \"store.unique_index\": true,\n"
            + "  \"store.crash_after_write\": false\n"
            + "}\n";

    interface Body {
        void run() throws Exception;
    }

    record Case(String name, Body body) {
    }

    /** Per-test setUp: temp chaos file seeded with DEFAULTS, fresh store and API. */
    static final class Fixture {
        final Chaos chaos;
        final OrderStore store;
        final OrderAPI api;

        Fixture() throws Exception {
            Path path = Files.createTempFile("chaos", ".json");
            path.toFile().deleteOnExit();
            Files.writeString(path, DEFAULTS, StandardCharsets.UTF_8);
            this.chaos = new Chaos(path.toString());
            this.store = new OrderStore(chaos);
            this.api = new OrderAPI(store);
        }
    }

    static Map<String, Object> payload(int qty) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("merchant_id", "m1");
        p.put("item", "rice");
        p.put("qty", qty);
        return p;
    }

    /** Python P = {"merchant_id": "m1", "item": "rice", "qty": 2}. */
    static final Map<String, Object> P = payload(2);

    /** Port of blast(): n threads call createOrder at once; returns Responses or Throwables. */
    static List<Object> blast(OrderAPI api, String key, Map<String, Object> pl, int n)
            throws InterruptedException {
        List<Object> out = Collections.synchronizedList(new ArrayList<>());
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ts.add(new Thread(() -> {
                try {
                    out.add(api.createOrder(key, pl));
                } catch (Exception e) {
                    out.add(e);
                }
            }));
        }
        for (Thread t : ts) {
            t.start();
        }
        for (Thread t : ts) {
            t.join();
        }
        return out;
    }

    // ---- assertions ----

    static void assertEquals(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    static void assertTrue(boolean cond) {
        if (!cond) {
            throw new AssertionError("expected true");
        }
    }

    static void assertFalse(boolean cond) {
        if (cond) {
            throw new AssertionError("expected false");
        }
    }

    // ---- tests (names match test_order_api.py) ----

    static void test_creates_order() throws Exception {
        Fixture fx = new Fixture();
        Response r = fx.api.createOrder("k1", P);
        assertEquals(201, r.status());
        assertTrue(r.body().containsKey("order_id"));
        assertEquals(1, fx.store.orderCount());
    }

    static void test_sequential_retries_return_same_response() throws Exception {
        Fixture fx = new Fixture();
        List<Response> rs = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            rs.add(fx.api.createOrder("k1", P));
        }
        assertEquals(1, fx.store.orderCount());
        for (Response r : rs) {
            assertEquals(rs.get(0), r);
        }
    }

    static void test_concurrent_duplicates_create_one_order() throws Exception {
        Fixture fx = new Fixture();
        List<Object> rs = blast(fx.api, "k1", P, 30);
        assertEquals(1, fx.store.orderCount());
        assertTrue(rs.stream().noneMatch(o -> o instanceof Throwable));
        Object first = rs.get(0);
        for (Object o : rs) {
            assertEquals(first, o);
        }
    }

    static void test_distinct_keys_create_distinct_orders() throws Exception {
        Fixture fx = new Fixture();
        Response a = fx.api.createOrder("k1", P);
        Response b = fx.api.createOrder("k2", P);
        assertFalse(Objects.equals(a.body().get("order_id"), b.body().get("order_id")));
        assertEquals(2, fx.store.orderCount());
    }

    static void test_same_key_different_payload_rejected() throws Exception {
        Fixture fx = new Fixture();
        fx.api.createOrder("k1", P);
        Response r = fx.api.createOrder("k1", payload(99));
        assertEquals(422, r.status());
        assertEquals(1, fx.store.orderCount());
    }

    static void test_validation() throws Exception {
        Fixture fx = new Fixture();
        assertEquals(400, fx.api.createOrder("", P).status());
        assertEquals(400, fx.api.createOrder("k1", payload(0)).status());
        assertEquals(0, fx.store.orderCount());
    }

    static void test_crash_after_write_then_retry_is_still_one_order() throws Exception {
        Fixture fx = new Fixture();
        fx.chaos.set("store.crash_after_write", true);
        try {
            fx.api.createOrder("k1", P);
        } catch (Exception e) {
            // expected: process "died" after the write
        }
        fx.chaos.set("store.crash_after_write", false);
        Response r = fx.api.createOrder("k1", P);
        assertEquals(201, r.status());
        assertEquals(1, fx.store.orderCount());
    }

    static void test_concurrent_duplicates_without_unique_index() throws Exception {
        // Failure we introduce: the unique index was dropped in a migration.
        Fixture fx = new Fixture();
        fx.chaos.set("store.unique_index", false);
        List<Object> rs = blast(fx.api, "k1", P, 30);
        assertEquals(1, fx.store.orderCount());
        Object first = rs.get(0);
        for (Object o : rs) {
            assertEquals(first, o);
        }
    }

    static List<Case> cases() {
        return List.of(
                new Case("test_creates_order", Tests::test_creates_order),
                new Case("test_sequential_retries_return_same_response", Tests::test_sequential_retries_return_same_response),
                new Case("test_concurrent_duplicates_create_one_order", Tests::test_concurrent_duplicates_create_one_order),
                new Case("test_distinct_keys_create_distinct_orders", Tests::test_distinct_keys_create_distinct_orders),
                new Case("test_same_key_different_payload_rejected", Tests::test_same_key_different_payload_rejected),
                new Case("test_validation", Tests::test_validation),
                new Case("test_crash_after_write_then_retry_is_still_one_order", Tests::test_crash_after_write_then_retry_is_still_one_order),
                new Case("test_concurrent_duplicates_without_unique_index", Tests::test_concurrent_duplicates_without_unique_index));
    }

    public static void main(String[] args) {
        int failed = 0;
        for (Case c : cases()) {
            try {
                c.body().run();
                System.out.println("PASS " + c.name());
            } catch (Throwable t) {
                failed++;
                System.out.println("FAIL " + c.name() + ": " + t);
            }
        }
        System.out.println(failed == 0 ? "all tests passed" : failed + " test(s) failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
