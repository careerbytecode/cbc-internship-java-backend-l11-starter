import com.sun.net.httpserver.HttpExchange;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Version 2 of the app (app/V2.java): the v1.1 app plus feature files app/F*.java, one route each (6 from v2.0, 2 from the team). A feature that is
 *  not built yet answers 501; its day replaces the file. Web.route() asks find() first, so every v1 route works as before. */
public class V2 {
    public static final List<Feature> FEATURES = List.of(new FExport(), new FSearch(), new FStatsFast(), new FBatch(), new FAnswer(), new FDocs(),
        new FRange(), new FVersion(),
        new FHook(), new FReady());   // v2.2: the partner webhook and the ready check   // v2.1: the team's 2 new routes (PR 1, pair session)
    /** The v1 routes (method, path, needs the key, what it does), for the API docs. */
    public static final String[][] V1 = {
        {"GET", "/", "no", "The page: a form and the last answers"}, {"GET", "/check", "no", "The form without JavaScript"},
        {"GET", "/health", "no", "Is the app up? (and its version)"}, {"GET", "/metrics", "no", "Requests, errors, slowest call"},
        {"GET", "/api/recent", "yes", "The 10 newest answers"}, {"POST", "/api/predict", "yes", "One answer for one JSON input"}};

    public static Feature find(String method, String path) {
        for (Feature f : FEATURES) if (f.method().equals(method) && f.path().equals(path)) return f;
        return null;
    }

    /** The same rules as v1 for every feature: the key (when needed), 30 calls a minute, a body of at most MAX_BODY bytes. */
    static Web.Reply serve(Feature f, HttpExchange ex, Store store, Auth.RateLimit rl, String keyHash) throws Exception {
        if (f.needKey()) {
            String key = ex.getRequestHeaders().getFirst("X-API-Key");
            if (!Auth.ok(key, keyHash)) return Web.json(401, Map.of("error", "send your key in the X-API-Key header"));
            if (!rl.allow(Auth.hash(key), System.currentTimeMillis())) return Web.json(429, Map.of("error", "too many calls: " + rl.limit() + " a minute"));
        }
        byte[] body = ex.getRequestBody().readNBytes(Web.MAX_BODY + 1);
        if (body.length > Web.MAX_BODY) return Web.json(413, Map.of("error", "the body is over " + Web.MAX_BODY + " bytes"));
        Map<String, String> headers = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);   // X-Signature = x-signature
        ex.getRequestHeaders().forEach((k, v) -> headers.put(k, v.isEmpty() ? "" : v.get(0)));
        return f.handle(store, query(ex.getRequestURI().getRawQuery()), headers, body);
    }

    /** ?a=1&b=two as a map (URL-decoded). */
    public static Map<String, String> query(String raw) {
        Map<String, String> q = new LinkedHashMap<>();
        for (String kv : raw == null ? new String[0] : raw.split("&")) {
            if (kv.isEmpty()) continue;
            String[] two = kv.split("=", 2);
            q.put(URLDecoder.decode(two[0], StandardCharsets.UTF_8), two.length > 1 ? URLDecoder.decode(two[1], StandardCharsets.UTF_8) : "");
        }
        return q;
    }

    /** A JSON object that keeps its key order: obj("a", 1, "b", 2). */
    public static Map<String, Object> obj(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
