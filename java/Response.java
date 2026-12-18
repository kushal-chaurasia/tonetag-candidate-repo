import java.util.Map;

/** API response: HTTP-like status plus a body map. Same shape as the Python Response dataclass. */
public record Response(int status, Map<String, Object> body) {
}
