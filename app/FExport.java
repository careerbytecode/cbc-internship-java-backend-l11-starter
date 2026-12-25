import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** F1 Export: GET /api/export.csv with the API key gives every answer as a CSV file (opens in any spreadsheet). */
public class FExport implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/export.csv"; }
    public boolean needKey() { return true; }
    public String does() { return "Every answer as a CSV file (opens in any spreadsheet)"; }

    /** A text cell that starts with = + - or @ could run as a formula in a spreadsheet: put a ' in front. Quotes keep commas safe. */
    static String cell(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return s.contains(",") || s.contains("\"") || s.contains("\n") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }

    @SuppressWarnings("unchecked")
    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        List<Map<String, Object>> rows = new ArrayList<>(store.recent(Integer.MAX_VALUE));
        Collections.reverse(rows);                                   // oldest first, like a ledger
        TreeSet<String> names = new TreeSet<>();
        for (Map<String, Object> r : rows) names.addAll(((Map<String, Object>) r.get("input")).keySet());
        StringBuilder b = new StringBuilder("id");
        for (String n : names) b.append(',').append(n);
        b.append(",label,score\n");
        for (Map<String, Object> r : rows) {
            Map<String, Object> in = (Map<String, Object>) r.get("input"), out = (Map<String, Object>) r.get("output");
            b.append(r.get("id"));
            for (String n : names) b.append(',').append(cell(in.get(n)));
            b.append(',').append(cell(out.get("label"))).append(',').append(cell(out.get("score"))).append('\n');
        }
        return new Web.Reply(200, "text/csv; charset=utf-8", b.toString());
    }
}
