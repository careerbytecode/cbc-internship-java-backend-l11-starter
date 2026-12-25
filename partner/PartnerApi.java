import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A practice partner API (partner/PartnerApi.java), like an SMS or email provider, that runs on your laptop, so Level 7 needs no
 *  account and no money. It behaves like real partners do: it needs a Bearer token, sometimes fails (503), sometimes says slow
 *  down (429 + Retry-After), remembers Idempotency-Key values and answers GET /v1/rates with an ETag. */
public class PartnerApi {
    public static final String TOKEN = String.join("-", "partner", "dev", "token");   // the dev token; your app reads PARTNER_TOKEN
    static final Map<String, Object> RATES = new LinkedHashMap<>();
    static { RATES.put("notice", 0.1); RATES.put("currency", "INR"); RATES.put("per", "message"); }

    public final String mode;
    public int calls = 0;
    public final List<Map<String, Object>> notices = new ArrayList<>();
    final Map<String, String> keys = new HashMap<>();
    HttpServer server;
    public String url;

    PartnerApi(String mode) { this.mode = mode; }

    /** Start the practice partner on a free port: mode ok, flaky (every 3rd call 503) or limit (every 4th call 429). */
    public static PartnerApi start(String mode) throws IOException {
        PartnerApi p = new PartnerApi(mode);
        p.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        p.server.createContext("/", ex -> { try { p.handle(ex); } finally { ex.close(); } });
        p.server.start();
        p.url = "http://127.0.0.1:" + p.server.getAddress().getPort();
        return p;
    }

    public void stop() { server.stop(0); }

    static void send(HttpExchange ex, int status, Object body, String... headers) throws IOException {
        byte[] b = Json.str(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        for (int i = 0; i + 1 < headers.length; i += 2) ex.getResponseHeaders().set(headers[i], headers[i + 1]);
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
    }

    @SuppressWarnings("unchecked")
    synchronized void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath(), method = ex.getRequestMethod();
        if (!("Bearer " + TOKEN).equals(ex.getRequestHeaders().getFirst("Authorization"))) { send(ex, 401, Map.of("error", "bad token")); return; }
        if (method.equals("GET") && path.equals("/v1/rates")) {
            String etag = "\"" + hex(Json.str(RATES)).substring(0, 16) + "\"";
            if (etag.equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
                ex.getResponseHeaders().set("ETag", etag); ex.sendResponseHeaders(304, -1); return;
            }
            send(ex, 200, RATES, "ETag", etag); return;
        }
        if (method.equals("POST") && path.equals("/v1/notify")) {
            int n = ++calls;
            if (mode.equals("flaky") && n % 3 == 1) { send(ex, 503, Map.of("error", "busy, try again")); return; }
            if (mode.equals("limit") && n % 4 == 0) { send(ex, 429, Map.of("error", "slow down"), "Retry-After", "0.05"); return; }
            Object body = Json.parse(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
            if (key != null && keys.containsKey(key)) { send(ex, 200, Map.of("id", keys.get(key), "again", true)); return; }
            String id = "n" + (notices.size() + 1);
            Map<String, Object> saved = new LinkedHashMap<>((Map<String, Object>) body); saved.put("id", id); notices.add(saved);
            if (key != null) keys.put(key, id);
            send(ex, 200, Map.of("id", id)); return;
        }
        send(ex, 404, Map.of("error", "no such route"));
    }

    static String hex(String s) {
        try {
            StringBuilder b = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
