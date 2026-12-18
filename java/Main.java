import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulates weak-network devices resending the same order 2-3 times, concurrently.
 *   java -cp out Main [--orders 50]
 *   make run ARGS="--orders 50"
 * Prints how many orders were created vs how many unique orders were sent.
 */
public class Main {

    static void send(OrderAPI api, Map<String, List<String>> resp, Object lock,
                     String key, Map<String, Object> payload) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(20));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        String out;
        try {
            Response r = api.createOrder(key, payload);
            out = r.status() + " " + new TreeMap<>(r.body());
        } catch (Exception e) {
            out = "EXC " + e.getClass().getSimpleName();
        }
        synchronized (lock) {
            resp.computeIfAbsent(key, k -> new ArrayList<>()).add(out);
        }
    }

    public static void main(String[] args) throws InterruptedException {
        int orders = 50;
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--orders")) {
                orders = Integer.parseInt(args[i + 1]);
            }
        }

        OrderStore store = new OrderStore();
        OrderAPI api = new OrderAPI(store);
        Map<String, List<String>> resp = new HashMap<>();
        Object lock = new Object();
        List<Thread> threads = new ArrayList<>();

        for (int i = 0; i < orders; i++) {
            String key = "dev1-" + i;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("merchant_id", "m1");
            payload.put("item", "rice");
            payload.put("qty", i + 1);
            int copies = 2 + ThreadLocalRandom.current().nextInt(2); // random.choice([2, 3])
            for (int c = 0; c < copies; c++) {
                Thread t = new Thread(() -> send(api, resp, lock, key, payload));
                threads.add(t);
                t.start();
            }
        }
        for (Thread t : threads) {
            t.join();
        }

        int inconsistent = 0;
        synchronized (lock) {
            for (List<String> v : resp.values()) {
                if (new HashSet<>(v).size() > 1) {
                    inconsistent++;
                }
            }
        }
        System.out.println("unique orders sent : " + orders);
        System.out.println("orders in store    : " + store.orderCount() + "   (want " + orders + ")");
        System.out.println("keys with differing responses: " + inconsistent + "   (want 0)");
    }
}
