/** Thrown by OrderStore.insertOrder after the row is persisted, simulating a crash before the reply. */
public class CrashError extends RuntimeException {
    public CrashError(String message) {
        super(message);
    }
}
