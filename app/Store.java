import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Remember every answer (app/Store.java): one JSON line per answer in a file. The JDK has no database built in; at work
 *  the same three methods talk to PostgreSQL through JDBC or Spring Data, and the rest of the app does not change. */
public class Store {
    private final Path file;
    private long next;
    private final Index index = new Index();   // v2.4: the label index (Level 10)
    private static final java.util.concurrent.atomic.AtomicLong PARSED = new java.util.concurrent.atomic.AtomicLong();

    /** How many stored rows were read and parsed since the start (GET /metrics shows it as rows_parsed). */
    public static long parsed() { return PARSED.get(); }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parse(String line) {
        PARSED.incrementAndGet();
        return (Map<String, Object>) Json.parse(line);
    }

    public Store(String path) throws IOException {
        file = Path.of(path);
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        if (!Files.exists(file)) Files.createFile(file);
        List<String> all = Files.readAllLines(file, StandardCharsets.UTF_8);   // v2.4: read once into the index
        for (String l : all) index.add(l, parse(l));
        next = all.size() + 1;
    }

    /** The folder of this store (other files of the app, like the webhook events, live next to it). */
    public Path dir() { return file.toAbsolutePath().getParent(); }

    /** Save one answer: the checked input, the output and the time. Returns its id. */
    public synchronized long add(Map<String, Object> in, Map<String, Object> out) throws IOException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", next); row.put("at", System.currentTimeMillis()); row.put("input", in); row.put("output", out);
        row.put("label", String.valueOf(out.get("label")));
        String line = Json.str(row);
        Files.writeString(file, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        index.add(line, row);   // v2.4
        return next++;
    }

    /** The newest n answers, newest first. */
    @SuppressWarnings("unchecked")
    public synchronized List<Map<String, Object>> recent(int n) throws IOException { return recent(null, n); }

    /** v2.4: the newest n answers of one label (null = any), newest first, from the index: only those rows are parsed. */
    public synchronized List<Map<String, Object>> recent(String label, int n) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String l : index.newest(label, n)) out.add(parse(l));
        return out;
    }

    /** v2.4: the label index (running totals for /api/stats). */
    public Index index() { return index; }

    /** How many answers were saved (label null = all). */
    public synchronized long count(String label) throws IOException {
        if (label == null) return Files.readAllLines(file, StandardCharsets.UTF_8).size();
        long n = 0;
        for (Map<String, Object> r : recent(Integer.MAX_VALUE)) if (label.equals(r.get("label"))) n++;   // plain text: a label is never a pattern
        return n;
    }
}
