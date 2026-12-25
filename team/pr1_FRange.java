import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FRange implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/range"; }
    public boolean needKey() { return false; }
    public String does() { return "Answers by a range of ids"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        String a = query.getOrDefault("from", "1");
        String b = query.getOrDefault("to", "10");
        System.out.println("range called " + a + " " + b);
        List<Object> res = new ArrayList<>();
        try {
            for (Map<String, Object> r : store.recent(Integer.MAX_VALUE)) {
                if (String.valueOf(r.get("id")).matches("[" + a + "-" + b + "]")) res.add(r.get("id"));
            }
        } catch (Exception e) {
            return Web.json(500, Map.of("error", e.getMessage()));
        }
        return Web.json(200, res);
    }
}
