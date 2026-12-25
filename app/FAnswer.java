import java.util.Map;

/** F5 One answer: GET /api/answer?id=N gives one saved answer (400 for a bad id, 404 when there is no such answer). */
public class FAnswer implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/answer"; }
    public boolean needKey() { return false; }
    public String does() { return "One saved answer by its id (400 bad id, 404 no such answer)"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        long no;
        try {
            no = Long.parseLong(query.getOrDefault("id", ""));
        } catch (NumberFormatException e) {
            return Web.json(400, Map.of("error", "id must be a whole number"));
        }
        for (Map<String, Object> r : store.recent(Integer.MAX_VALUE)) {
            if (((Number) r.get("id")).longValue() == no) return Web.json(200, V2.obj("id", no, "input", r.get("input"), "output", r.get("output")));
        }
        return Web.json(404, Map.of("error", "no answer " + no));
    }
}
