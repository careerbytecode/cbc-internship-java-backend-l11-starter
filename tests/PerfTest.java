import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

/** Level 10 Optimizer: 4 tests for the speed work (index, stats, cache, gzip). Run: python tools/run_tests.py */
public class PerfTest {
    static final HttpClient C = HttpClient.newHttpClient();
    static final String KEY = String.join("-", "perf", "test", "only");   // a practice key, only for this run
    static int set = 1;
    static String base;

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static HttpResponse<byte[]> send(String method, String path, String body, boolean gzip) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).header("X-API-Key", KEY);
        if (gzip) b.header("Accept-Encoding", "gzip");
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return C.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> get(String path) throws Exception {
        return (Map<String, Object>) Json.parse(new String(send("GET", path, null, false).body(), StandardCharsets.UTF_8));
    }

    static long parsed() throws Exception { return ((Number) get("/metrics").get("rows_parsed")).longValue(); }

    /** One app with 60 answers for all 4 tests (they only read). */
    static void start() throws Exception {
        Path dir = Path.of("data", "perftest");
        if (Files.exists(dir)) try (Stream<Path> w = Files.walk(dir)) { for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); }
        base = "http://127.0.0.1:" + Web.start(0, Auth.hash(KEY), 100000, dir.toString()).getAddress().getPort();
        for (int k = 0, saved = 0; saved < 60 && k < 900; k++) if (send("POST", "/api/predict", Json.str(Core.sample(set, k)), false).statusCode() == 200) saved++;
    }

    @SuppressWarnings("unchecked")
    static void searchUsesTheIndex() throws Exception {
        Map<String, Object> first = ((List<Map<String, Object>>) get("/api/search?limit=1").get("results")).get(0);
        String label = String.valueOf(((Map<String, Object>) first.get("output")).get("label"));
        long a = parsed();
        Map<String, Object> r = get("/api/search?limit=5&label=" + java.net.URLEncoder.encode(label, StandardCharsets.UTF_8));
        long used = parsed() - a;
        check(((Number) r.get("count")).intValue() >= 1 && used == ((Number) r.get("count")).longValue(), "search by label reads only the rows it returns (read " + used + ")");
    }

    @SuppressWarnings("unchecked")
    static void statsMatchACount() throws Exception {
        long a = parsed(); Map<String, Object> s = get("/api/stats"); long used = parsed() - a;
        List<String> lines = Files.readAllLines(Path.of("data", "perftest", "answers.jsonl"));
        double sum = 0; int n = 0;
        for (String l : lines) {
            Object sc = ((Map<String, Object>) ((Map<String, Object>) Json.parse(l)).get("output")).get("score");
            if (sc instanceof Number) { sum += ((Number) sc).doubleValue(); n++; }
        }
        Object avg = n == 0 ? null : Math.round(sum / n * 10) / 10.0;
        check(used == 0 && ((Number) s.get("total")).intValue() == lines.size() && String.valueOf(avg).equals(String.valueOf(s.get("avg_score"))), "stats: same total and average, 0 rows parsed");
    }

    static void cacheGivesCopies() {
        Cache.clear();
        Map<String, Object> clean = new java.util.LinkedHashMap<>();
        for (int k = 0; k < 600; k++) { clean.clear(); if (Check.validate(Core.sample(set, k), Core.FIELDS, clean).isEmpty()) break; }
        Map<String, Object> a = Cache.predict(clean); a.put("label", "changed");
        Map<String, Object> b = Cache.predict(clean);
        check(Json.str(b).equals(Json.str(Core.predict(clean))) && Cache.hits == 1 && Cache.misses == 1, "a repeat comes from the cache, as a copy");
    }

    static void gzipOnlyWhenAskedAndBig() throws Exception {
        HttpResponse<byte[]> z = send("GET", "/api/search?limit=100", null, true), p = send("GET", "/api/search?limit=100", null, false);
        HttpResponse<byte[]> small = send("GET", "/api/stats", null, true);
        byte[] back = new GZIPInputStream(new ByteArrayInputStream(z.body())).readAllBytes();
        check("gzip".equals(z.headers().firstValue("Content-Encoding").orElse("")) && java.util.Arrays.equals(back, p.body()) && z.body().length < p.body().length
              && small.headers().firstValue("Content-Encoding").isEmpty() && p.headers().firstValue("Content-Encoding").isEmpty(), "gzip only for big answers when asked");
    }

    interface Test { void run() throws Exception; }

    public static void main(String[] a) throws Exception {
        set = Integer.parseInt(a[0]);
        start();
        Object[][] tests = {{"search by label uses the index", (Test) PerfTest::searchUsesTheIndex}, {"stats match a count", (Test) PerfTest::statsMatchACount},
                            {"cache gives copies", (Test) PerfTest::cacheGivesCopies}, {"gzip only when asked and big", (Test) PerfTest::gzipOnlyWhenAskedAndBig}};
        int passed = 0;
        for (Object[] t : tests) {
            boolean ok;
            String why = "";
            try { ((Test) t[1]).run(); ok = true; } catch (Throwable e) { ok = false; why = ": " + e.getMessage(); }
            if (ok) passed++;
            System.out.println((ok ? "PASS " : "FAIL ") + t[0] + why);
        }
        System.out.println("passed=" + passed);
        System.out.println("total=" + tests.length);
        System.exit(0);
    }
}
