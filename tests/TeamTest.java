import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Team tests for v2.1 (Ravi's PR 2, fixed after review): /api/range and /api/version. Run: python day-12/tests.py */
public class TeamTest {
    static final HttpClient C = HttpClient.newHttpClient();
    static final String KEY = String.join("-", "team", "test", "only");   // a practice key, only for this run
    static int set = 1;

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static HttpResponse<String> send(String base, String method, String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).header("X-API-Key", KEY);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return C.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    static int status(String base, String path) throws Exception { return send(base, "GET", path, null).statusCode(); }

    @SuppressWarnings("unchecked")
    static Map<String, Object> get(String base, String path) throws Exception {
        HttpResponse<String> r = send(base, "GET", path, null);
        return r.statusCode() == 200 ? (Map<String, Object>) Json.parse(r.body()) : Map.of();
    }

    /** A fresh app with 5 answers for every test: no test depends on another. Returns its address. */
    static String fresh(String name) throws Exception {
        Path dir = Path.of("data", name);
        if (Files.exists(dir)) try (Stream<Path> w = Files.walk(dir)) { for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); }
        String base = "http://127.0.0.1:" + Web.start(0, Auth.hash(KEY), 30, dir.toString()).getAddress().getPort();
        int saved = 0;
        for (int k = 0; saved < 5 && k < 200; k++) {
            if (send(base, "POST", "/api/predict", Json.str(Core.sample(set, 20 + k))).statusCode() == 200) saved++;
        }
        return base;
    }

    static void rangeGivesIdsInOrder() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (Object x : (List<?>) get(fresh("tt1"), "/api/range?from=2&to=4").getOrDefault("results", List.of())) ids.add(((Number) ((Map<?, ?>) x).get("id")).longValue());
        check(ids.equals(List.of(2L, 3L, 4L)), "ids 2, 3, 4 in order");
    }

    static void rangeCapsRows() throws Exception {
        check(status(fresh("tt2"), "/api/range?from=1&to=51") == 400, "51 rows get 400");
    }

    static void rangeBadNumbers() throws Exception {
        String b = fresh("tt3");
        check(status(b, "/api/range?from=x&to=3") == 400 && status(b, "/api/range?from=4&to=2") == 400, "bad numbers get 400");
    }

    static void versionRoute() throws Exception {
        Map<String, Object> r = get(fresh("tt4"), "/api/version");
        check(Core.VERSION.equals(r.get("version")) && ((Number) r.getOrDefault("features", 0)).intValue() >= 8, "the version and 8 feature routes");
    }

    interface Test { void run() throws Exception; }

    public static void main(String[] a) throws Exception {
        set = Integer.parseInt(a[0]);
        Object[][] tests = {{"range gives ids in order", (Test) TeamTest::rangeGivesIdsInOrder}, {"range caps the rows", (Test) TeamTest::rangeCapsRows},
                            {"range refuses bad numbers", (Test) TeamTest::rangeBadNumbers}, {"version route", (Test) TeamTest::versionRoute}};
        int passed = 0;
        for (Object[] t : tests) {
            boolean ok;
            try { ((Test) t[1]).run(); ok = true; } catch (Throwable e) { ok = false; }
            if (ok) passed++;
            System.out.println((ok ? "PASS " : "FAIL ") + t[0]);
        }
        System.out.println("passed=" + passed);
        System.out.println("total=" + tests.length);
        System.exit(0);
    }
}
