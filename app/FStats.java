import java.util.Map;
import java.util.TreeMap;

/** F3 Stats: GET /api/stats gives how many answers there are, how many of each label, and the average score. */
public class FStats implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/stats"; }
    public boolean needKey() { return false; }
    public String does() { return "How many answers, how many of each label, the average score"; }

    @SuppressWarnings("unchecked")
    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        Map<String, Long> labels = new TreeMap<>(); double sum = 0; int n = 0; long total = 0;
        for (Map<String, Object> r : store.recent(Integer.MAX_VALUE)) {
            total++;
            labels.merge(String.valueOf(r.get("label")), 1L, Long::sum);
            Object s = ((Map<String, Object>) r.get("output")).get("score");
            if (s instanceof Number) { sum += ((Number) s).doubleValue(); n++; }
        }
        Object avg = n == 0 ? null : Math.round(sum / n * 10) / 10.0;   // an empty store is not an error
        return Web.json(200, V2.obj("total", total, "labels", labels, "avg_score", avg));
    }
}
