import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Label index (app/Index.java, Level 10 Optimizer): every stored line is kept in memory once, with the list of lines of
 *  each label and running totals, so the newest answers of one label are found without parsing every row. In a database
 *  the same idea is one line: CREATE INDEX idx_answers_label ON answers (label, id). */
public class Index {
    private final List<String> lines = new ArrayList<>();
    private final Map<String, List<Integer>> byLabel = new HashMap<>();
    private final Map<String, Long> labels = new TreeMap<>();
    private double sum; private long scored;

    /** Remember one stored line (row = the same line, already parsed). */
    @SuppressWarnings("unchecked")
    public synchronized void add(String line, Map<String, Object> row) {
        String label = String.valueOf(row.get("label"));
        byLabel.computeIfAbsent(label, k -> new ArrayList<>()).add(lines.size());
        lines.add(line);
        labels.merge(label, 1L, Long::sum);
        Object s = ((Map<String, Object>) row.get("output")).get("score");
        if (s instanceof Number) { sum += ((Number) s).doubleValue(); scored++; }
    }

    /** The newest n stored lines (label null = any label), newest first. Nothing is parsed here. */
    public synchronized List<String> newest(String label, int n) {
        List<String> out = new ArrayList<>();
        if (label == null) {
            for (int i = lines.size() - 1; i >= 0 && out.size() < n; i--) out.add(lines.get(i));
            return out;
        }
        List<Integer> at = byLabel.getOrDefault(label, List.of());
        for (int i = at.size() - 1; i >= 0 && out.size() < n; i--) out.add(lines.get(at.get(i)));
        return out;
    }

    public synchronized int size() { return lines.size(); }

    /** The /api/stats answer from the running totals: 0 rows parsed. Same rounding as before. */
    public synchronized Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", (long) lines.size()); m.put("labels", new TreeMap<>(labels));
        m.put("avg_score", scored == 0 ? null : Math.round(sum / scored * 10) / 10.0);
        return m;
    }
}
