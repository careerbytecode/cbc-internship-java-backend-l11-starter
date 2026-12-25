import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** The partner client (app/Partner.java): every call to the partner API goes through here. A timeout on every call, retries
 *  with backoff on 503 and network errors, waits when the partner says 429 (Retry-After), an Idempotency-Key so a retry never
 *  sends twice, and an ETag cache. */
public class Partner {
    public static final Duration TIMEOUT = Duration.ofSeconds(2);   // never wait forever for a partner
    public static final int TRIES = 4;                              // 1 call + 3 retries
    public static final long BASE_WAIT_MS = 50;                     // doubles each retry: 50, 100, 200 ms
    public static int retries = 0, waits = 0;
    static String etag = null;
    static Object cached = null;
    static final HttpClient C = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    record Answer(int status, HttpHeaders headers, String body) {}

    static Answer call(String method, String path, String body, Map<String, String> extra) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(Config.get("PARTNER_URL").replaceAll("/+$", "") + path)).timeout(TIMEOUT)
            .header("Authorization", "Bearer " + Config.get("PARTNER_TOKEN")).header("Content-Type", "application/json");
        for (Map.Entry<String, String> e : extra.entrySet()) b.header(e.getKey(), e.getValue());
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        HttpResponse<String> r = C.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Answer(r.statusCode(), r.headers(), r.body());
    }

    /** Send one notice. Returns the partner's id, or null after the last try. */
    public static String sendNotice(String text, String key) throws InterruptedException {
        for (int n = 0; n < TRIES; n++) {
            Answer a;
            try {
                a = call("POST", "/v1/notify", Json.str(Map.of("text", text)), key == null ? Map.of() : Map.of("Idempotency-Key", key));
            } catch (InterruptedException stop) {
                throw stop;
            } catch (Exception network) {
                a = new Answer(599, null, "");                       // a network error or a timeout counts like a 5xx
            }
            if (a.status() == 200) return String.valueOf(((Map<?, ?>) Json.parse(a.body())).get("id"));
            if (a.status() == 429) {
                waits++;
                Thread.sleep((long) (1000 * Double.parseDouble(a.headers().firstValue("Retry-After").orElse("1"))));
                continue;
            }
            if (a.status() >= 500 && n < TRIES - 1) {
                retries++;
                Thread.sleep(BASE_WAIT_MS << n);
                continue;
            }
            return null;                                              // 401, 404 ... never get better: no retry
        }
        return null;
    }

    /** GET /v1/rates with the ETag cache: an unchanged answer comes back as 304 and the cached copy is used.
     *  Returns {"rates": ..., "from": "partner" | "cache" | "error N"}. */
    public static Map<String, Object> getRates() throws Exception {
        Answer a = call("GET", "/v1/rates", null, etag == null ? Map.of() : Map.of("If-None-Match", etag));
        Map<String, Object> out = new LinkedHashMap<>();
        if (a.status() == 304) {
            out.put("rates", cached); out.put("from", "cache");
        } else if (a.status() == 200) {
            etag = a.headers().firstValue("ETag").orElse(null); cached = Json.parse(a.body());
            out.put("rates", cached); out.put("from", "partner");
        } else {
            out.put("rates", null); out.put("from", "error " + a.status());
        }
        return out;
    }

    /** Forget the cache and the counters (tests start clean). */
    public static void reset() { etag = null; cached = null; retries = 0; waits = 0; }
}
