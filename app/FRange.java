import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Team feature (Asha's PR 1, fixed after review): GET /api/range?from=1&to=10 gives the answers with ids from..to (at most 50). */
public class FRange implements Feature {
    static final int MAX_ROWS = 50;
    public String method() { return "GET"; }
    public String path() { return "/api/range"; }
    public boolean needKey() { return false; }
    public String does() { return "The answers with ids from..to (at most 50 rows)"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        long a, b;
        try {
            a = Long.parseLong(query.getOrDefault("from", "1"));
            b = Long.parseLong(query.getOrDefault("to", "10"));
        } catch (NumberFormatException bad) {
            return Web.json(400, Map.of("error", "from and to must be whole numbers"));
        }
        if (a < 1 || b < a || b - a + 1 > MAX_ROWS) {
            return Web.json(400, Map.of("error", "from must be 1 or more, to at least from, at most " + MAX_ROWS + " rows"));
        }
        List<Map<String, Object>> all = store.recent(Integer.MAX_VALUE), res = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {     // recent() is newest first: walk it backwards for id order
            Map<String, Object> r = all.get(i);
            long id = ((Number) r.get("id")).longValue();
            if (id >= a && id <= b) res.add(V2.obj("id", id, "input", r.get("input"), "output", r.get("output")));
        }
        return Web.json(200, V2.obj("count", res.size(), "results", res));
    }
}
