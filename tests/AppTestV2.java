import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/** Unit tests for v2.0 (tests/AppTestV2.java): 6 for the new features + 6 for v1 rules that must never break.
 *  JUnit does the same at work; here every test is one line you can read. Run: python day-12/tests.py */
public class AppTestV2 {
    static final HttpClient C = HttpClient.newHttpClient();
    static String base, key = "unit-test-key";

    static HttpResponse<String> call(String method, String path, String body, boolean withKey) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
            if (withKey) b.header("X-API-Key", key);
            b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            return C.send(b.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> json(HttpResponse<String> r) { return (Map<String, Object>) Json.parse(r.body()); }

    @SuppressWarnings("unchecked")
    public static void main(String[] a) throws Exception {
        int set = Integer.parseInt(a[0]);
        Path dir = Path.of("data", "t12v2");
        if (Files.exists(dir)) try (Stream<Path> w = Files.walk(dir)) { for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); }
        HttpServer s = Web.start(0, Auth.hash(key), 30, dir.toString()); base = "http://127.0.0.1:" + s.getAddress().getPort();
        String x = Json.str(Core.sample(set, 1));
        for (int k = 0; k < 3; k++) call("POST", "/api/predict", Json.str(Core.sample(set, 10 + k)), true);
        Object[][] tests = {
            {"export: 3 answers = 4 CSV lines", (BooleanSupplier) () -> call("GET", "/api/export.csv", null, true).body().split("\n").length == 4},
            {"export needs the key", (BooleanSupplier) () -> call("GET", "/api/export.csv", null, false).statusCode() == 401},
            {"search keeps its limit", (BooleanSupplier) () -> ((Number) json(call("GET", "/api/search?limit=2", null, false)).get("count")).intValue() == 2
                && call("GET", "/api/search?limit=101", null, false).statusCode() == 400},
            {"stats add up", (BooleanSupplier) () -> { Map<String, Object> m = json(call("GET", "/api/stats", null, false)); long n = 0;
                for (Object v : ((Map<String, Object>) m.get("labels")).values()) n += ((Number) v).longValue(); return n == ((Number) m.get("total")).longValue(); }},
            {"batch: 1 done, 1 refused", (BooleanSupplier) () -> { Map<String, Object> m = json(call("POST", "/api/batch", "[" + x + ",{\"nope\":1}]", true));
                return ((Number) m.get("done")).intValue() == 1 && ((Number) m.get("failed")).intValue() == 1; }},
            {"answer: 200, 404, 400", (BooleanSupplier) () -> List.of("1", "999", "x").stream().map(i -> call("GET", "/api/answer?id=" + i, null, false).statusCode()).toList().equals(List.of(200, 404, 400))},
            {"v1: health is 200", (BooleanSupplier) () -> call("GET", "/health", null, false).statusCode() == 200},
            {"v1: predict needs the key", (BooleanSupplier) () -> call("POST", "/api/predict", x, false).statusCode() == 401},
            {"v1: bad input is 400", (BooleanSupplier) () -> call("POST", "/api/predict", "{}", true).statusCode() == 400},
            {"v1: a body over the limit is 413", (BooleanSupplier) () -> call("POST", "/api/batch", "x".repeat(20000), true).statusCode() == 413},
            {"v1: the form page escapes", (BooleanSupplier) () -> !call("GET", "/check?product=cake&qty=2&stock=10&%3Cb%3Ex%3C%2Fb%3E=1", null, false).body().contains("<b>x</b>")},
            {"v1: metrics count requests", (BooleanSupplier) () -> { call("GET", "/api/stats", null, false); return ((Number) json(call("GET", "/metrics", null, false)).get("requests")).intValue() >= 4; }},
        };
        int passed = 0;
        for (Object[] t : tests) {
            boolean ok; try { ok = ((BooleanSupplier) t[1]).getAsBoolean(); } catch (RuntimeException e) { ok = false; }
            passed += ok ? 1 : 0; System.out.println((ok ? "PASS " : "FAIL ") + t[0]);
        }
        s.stop(0);
        System.out.println("passed=" + passed);
        System.out.println("total=" + tests.length);
        System.exit(0);
    }
}
