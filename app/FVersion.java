import java.util.Map;

/** Pair feature (you drive, Asha navigates): GET /api/version says the app version and how many feature routes it has. */
public class FVersion implements Feature {
    public String method() { return "GET"; }
    public String path() { return "/api/version"; }
    public boolean needKey() { return false; }
    public String does() { return "The app version and how many feature routes it has"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) {
        return Web.json(200, V2.obj("version", Core.VERSION, "features", V2.FEATURES.size()));
    }
}
