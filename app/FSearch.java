import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** F2 Search: GET /api/search?label=...&limit=... gives the newest answers, only one label if you ask (limit 1 to 100). */
public class FSearch implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/search"; }
    public boolean needKey() { return false; }
    public String does() { return "The newest answers, one label if you ask (limit 1 to 100)"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        int limit;
        try {
            limit = Integer.parseInt(query.getOrDefault("limit", "10"));
        } catch (NumberFormatException e) {
            return Web.json(400, Map.of("error", "limit must be a whole number"));
        }
        if (limit < 1 || limit > 100) return Web.json(400, Map.of("error", "limit must be between 1 and 100"));
        String label = query.get("label");                          // plain text: compared with equals(), never a pattern
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> r : store.recent(label, limit)) {   // v2.4: newest first, from the index: only these rows are parsed
            res.add(V2.obj("id", r.get("id"), "input", r.get("input"), "output", r.get("output")));
        }
        return Web.json(200, V2.obj("count", res.size(), "results", res));
    }
}
