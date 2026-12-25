import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/** One web app (app/Web.java): every route in one place, with the JDK's own HTTP server. Spring Boot's @RestController
 *  does the same: GET /, GET /health, GET /metrics, POST /api/predict, GET /api/recent, and clear JSON for every error. */
public class Web {
    public static final int MAX_BODY = 4096;
    /** The core the app calls. Tests swap it to make a crash on purpose (Day 10 and report B8). */
    public static java.util.function.Function<Map<String, Object>, Map<String, Object>> predictor = Cache::predict;   // v2.4: repeats come from the cache

    record Reply(int status, String type, String body) {}

    public static HttpServer start(int port, String keyHash, int limitPerMinute, String dataDir) throws IOException {
        Store store = new Store(dataDir + "/answers.jsonl");
        Obs obs = new Obs(dataDir + "/app.log");
        Auth.RateLimit rl = new Auth.RateLimit(limitPerMinute, 60_000);
        HttpServer s = HttpServer.create(new InetSocketAddress(port), 0);
        s.createContext("/", ex -> handle(ex, store, obs, rl, keyHash));
        s.setExecutor(Executors.newFixedThreadPool(4));
        s.start();
        return s;
    }

    static void handle(HttpExchange ex, Store store, Obs obs, Auth.RateLimit rl, String keyHash) {
        long t0 = System.nanoTime(); Reply r;
        try {
            r = route(ex, store, obs, rl, keyHash);
        } catch (Exception e) {
            System.err.println("crash on " + ex.getRequestURI().getPath() + ": " + e);   // the details go to the server log
            r = json(500, Map.of("error", "server error, we logged it"));
        }
        obs.record(ex.getRequestMethod(), ex.getRequestURI().getPath(), r.status(), (System.nanoTime() - t0) / 1e6);
        try {
            byte[] b = Gzip.maybe(ex, r.body().getBytes(StandardCharsets.UTF_8));   // v2.4: big answers gzip-compressed
            ex.getResponseHeaders().set("Content-Type", r.type());
            ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            ex.sendResponseHeaders(r.status(), b.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        } catch (IOException e) {
            System.err.println("send failed: " + e.getMessage());
        } finally {
            ex.close();
        }
    }

    static Reply json(int status, Object o) { return new Reply(status, "application/json", Json.str(o)); }

    static Reply route(HttpExchange ex, Store store, Obs obs, Auth.RateLimit rl, String keyHash) throws Exception {
        String m = ex.getRequestMethod(), p = ex.getRequestURI().getPath();
        if (m.equals("GET") && p.equals("/")) return new Reply(200, "text/html; charset=utf-8", Page.html(Core.TITLE, Core.FIELDS, store.recent(10)));
        if (m.equals("GET") && p.equals("/health")) return json(200, Map.of("ok", true, "title", Core.TITLE, "version", Core.VERSION));
        if (m.equals("GET") && p.equals("/metrics")) {   // + rows_parsed (Level 10): stored rows read and parsed since the start
            Map<String, Object> mm = new LinkedHashMap<>(obs.metrics()); mm.put("rows_parsed", Store.parsed()); return json(200, mm);
        }
        Feature f = V2.find(m, p);   // v2.0: each feature file app/F*.java adds one route, every v1 route works as before
        if (f != null) return V2.serve(f, ex, store, rl, keyHash);
        if (m.equals("GET") && p.equals("/check")) {   // the form without JavaScript: GET /check?product=cake&qty=2&stock=10
            Map<String, Object> q = new LinkedHashMap<>();
            String raw = ex.getRequestURI().getRawQuery();
            for (String kv : raw == null ? new String[0] : raw.split("&")) {
                if (kv.isEmpty()) continue;
                String[] two = kv.split("=", 2);
                q.put(java.net.URLDecoder.decode(two[0], StandardCharsets.UTF_8), two.length > 1 ? java.net.URLDecoder.decode(two[1], StandardCharsets.UTF_8) : "");
            }
            Map<String, Object> clean = new LinkedHashMap<>();
            List<String> errs = Check.validate(q, Core.FIELDS, clean);
            if (!errs.isEmpty()) return new Reply(400, "text/html; charset=utf-8", Page.errors(errs));
            return new Reply(200, "text/html; charset=utf-8", "<!doctype html><p>" + Page.esc(predictor.apply(clean).get("label")) + "</p>");
        }
        if (p.startsWith("/api/")) {
            String key = ex.getRequestHeaders().getFirst("X-API-Key");
            if (!Auth.ok(key, keyHash)) return json(401, Map.of("error", "send your key in the X-API-Key header"));
            if (!rl.allow(Auth.hash(key), System.currentTimeMillis())) return json(429, Map.of("error", "too many calls: " + rl.limit() + " a minute"));
            if (m.equals("POST") && p.equals("/api/predict")) {
                byte[] body = ex.getRequestBody().readNBytes(MAX_BODY + 1);
                if (body.length > MAX_BODY) return json(413, Map.of("error", "the body is over " + MAX_BODY + " bytes"));
                Object raw;
                try {
                    raw = Json.parse(new String(body, StandardCharsets.UTF_8));
                } catch (IllegalArgumentException e) {
                    return json(400, Map.of("errors", List.of("send a JSON object")));
                }
                Map<String, Object> clean = new LinkedHashMap<>();
                List<String> errs = Check.validate(raw, Core.FIELDS, clean);
                if (!errs.isEmpty()) return json(400, Map.of("errors", errs));
                Map<String, Object> out = new LinkedHashMap<>(predictor.apply(clean));
                long id = store.add(clean, out);
                out.put("id", id);
                return json(200, out);
            }
            if (m.equals("GET") && p.equals("/api/recent")) return json(200, Map.of("recent", store.recent(10)));
        }
        return json(404, Map.of("error", "no such page"));
    }
}
