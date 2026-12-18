import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Live failure-injection knobs. Re-read from chaos.json on EVERY call.
 * The interviewer edits ../chaos.json while the candidate's code is running.
 * Do not modify this file during the interview.
 *
 * chaos.json is flat JSON with dotted keys and number/boolean values only, so it is
 * parsed with a small regex (no libraries). Missing or unreadable file means "no keys".
 *
 * Default path: CHAOS_FILE env var, else ../chaos.json (relative to the working dir,
 * which is java/ when you run `make test` / `make run`).
 */
public class Chaos {
    private static final Object LOCK = new Object();
    private static final Pattern ENTRY = Pattern.compile(
            "\"([^\"]+)\"\\s*:\\s*(true|false|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)");

    private final Path path;

    public Chaos() {
        this(null);
    }

    public Chaos(String path) {
        String p = path;
        if (p == null || p.isEmpty()) {
            p = System.getenv("CHAOS_FILE");
        }
        if (p == null || p.isEmpty()) {
            p = "../chaos.json";
        }
        this.path = Paths.get(p);
    }

    /** Parses the whole file on each call (no caching). */
    private Map<String, Object> load() {
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            String s = Files.readString(path, StandardCharsets.UTF_8);
            Matcher mt = ENTRY.matcher(s);
            while (mt.find()) {
                String v = mt.group(2);
                Object val;
                if (v.equals("true")) {
                    val = Boolean.TRUE;
                } else if (v.equals("false")) {
                    val = Boolean.FALSE;
                } else {
                    val = Double.valueOf(v);
                }
                m.put(mt.group(1), val);
            }
        } catch (IOException e) {
            // missing or unreadable file -> empty, same as the Python starter
        }
        return m;
    }

    /** Numeric knob; returns def when the key is absent or not a number. */
    public double getNum(String key, double def) {
        Object v = load().get(key);
        return (v instanceof Number n) ? n.doubleValue() : def;
    }

    /** Boolean knob; returns def when the key is absent or not a boolean. */
    public boolean getBool(String key, boolean def) {
        Object v = load().get(key);
        return (v instanceof Boolean b) ? b : def;
    }

    /** Writes one key (value must be a Number or Boolean) atomically: temp file + move. */
    public void set(String key, Object value) {
        synchronized (LOCK) {
            Map<String, Object> data = load();
            data.put(key, value);
            StringBuilder sb = new StringBuilder("{\n");
            int i = 0;
            for (Map.Entry<String, Object> e : data.entrySet()) {
                sb.append("  \"").append(e.getKey()).append("\": ").append(e.getValue());
                i++;
                if (i < data.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            sb.append("}\n");
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            try {
                Files.writeString(tmp, sb.toString(), StandardCharsets.UTF_8);
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }
}
