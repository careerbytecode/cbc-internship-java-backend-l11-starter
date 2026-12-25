import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Logs and metrics (app/Obs.java): one JSON line per request in the log, counts by status, the slowest request.
 *  Spring Boot Actuator gives /actuator/metrics; this is the same idea in 40 lines. */
public class Obs {
    private final Path log;
    private final Map<Integer, Long> byStatus = new TreeMap<>();
    private long requests; private double slowest; private String slowestPath = "";

    public Obs(String logFile) throws IOException {
        log = Path.of(logFile);
        if (log.getParent() != null) Files.createDirectories(log.getParent());
    }

    public synchronized void record(String method, String path, int status, double ms) {
        requests++; byStatus.merge(status, 1L, Long::sum);
        if (ms > slowest) { slowest = ms; slowestPath = path; }
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("at", System.currentTimeMillis()); line.put("method", method); line.put("path", path); line.put("status", status);
        line.put("ms", Math.round(ms * 10) / 10.0);
        try {
            Files.writeString(log, Json.str(line) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("log failed: " + e.getMessage());
        }
    }

    public synchronized Map<String, Object> metrics() {
        Map<String, Object> m = new LinkedHashMap<>(); Map<String, Long> st = new LinkedHashMap<>(); long errors = 0;
        for (Map.Entry<Integer, Long> e : byStatus.entrySet()) { st.put(String.valueOf(e.getKey()), e.getValue()); if (e.getKey() >= 500) errors += e.getValue(); /* errors = server errors (5xx) */ }
        m.put("requests", requests); m.put("by_status", st); m.put("errors", errors);
        m.put("slowest_ms", Math.round(slowest * 10) / 10.0); m.put("slowest_path", slowestPath);
        return m;
    }
}
