import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** F6 API docs: GET /api/docs lists every route of the app (v1 and v2), whether it needs the key, and what it does. */
public class FDocs implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/docs"; }
    public boolean needKey() { return false; }
    public String does() { return "Every route of the app, whether it needs the key, what it does"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String[] r : V2.V1) rows.add(V2.obj("method", r[0], "path", r[1], "key", r[2].equals("yes"), "does", r[3]));
        for (Feature f : V2.FEATURES) rows.add(V2.obj("method", f.method(), "path", f.path(), "key", f.needKey(), "does", f.does()));   // docs from the code never go stale
        return Web.json(200, V2.obj("routes", rows, "count", rows.size()));
    }
}
