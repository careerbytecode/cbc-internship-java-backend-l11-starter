import java.util.List;
import java.util.Map;

/** Ready check: GET /ready says 200 only when the store answers and every setting is there; else 503 with the missing names
 *  (never values). Hosts send traffic only to an app that is ready. */
public class FReady implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/ready"; }
    public boolean needKey() { return false; }
    public String does() { return "Can the app do its job? (store + every setting, names only)"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) {
        boolean db;
        try {
            store.recent(1); db = true;
        } catch (Exception broken) {
            db = false;
        }
        List<String> miss = Config.missing();
        boolean ok = db && miss.isEmpty();
        return Web.json(ok ? 200 : 503, V2.obj("ready", ok, "database", db, "missing", miss));
    }
}
