/** Thrown by OrderStore.insertOrder when the unique index rejects an idempotency key. */
public class DuplicateKey extends RuntimeException {
    public DuplicateKey(String key) {
        super(key);
    }
}
