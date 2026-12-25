import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

/** The 6 feature requests for v2.0 (Requests.java), each with its acceptance check (true = the feature works as the
 *  customer asked). Run them with  python requests_v2.py  (all) or  python requests_v2.py F3  (one).
 *  java -cp build Requests <set> --list  prints id | feature file | what the customer asked. */
public class Requests {
    record Req(String id, String file, String said, Callable<Boolean> check) {}

    static int SET = 1;
    static final String KEY = "requests-key-for-tests-only";
    static final HttpClient HTTP = HttpClient.newHttpClient();

    /** The first n inputs of your set that pass the input check. */
    static List<Map<String, Object>> good(int n) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int k = 0; out.size() < n && k < 300; k++) {
            Map<String, Object> x = Core.sample(SET, k);
            if (Check.validate(x, Core.FIELDS, new LinkedHashMap<>()).isEmpty()) out.add(x);
        }
        return out;
    }

    /** A fresh app with n answers saved through the real API. */
    static HttpServer withAnswers(int n) throws Exception {
        Path p = Path.of("data", "req");
        if (Files.exists(p)) try (Stream<Path> w = Files.walk(p)) { for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); }
        HttpServer s = Web.start(0, Auth.hash(KEY), 30, p.toString());
        for (Map<String, Object> x : good(n)) call(s, "POST", "/api/predict", Json.str(x), KEY);
        return s;
    }

    static HttpResponse<String> call(HttpServer s, String method, String path, String body, String key) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + s.getAddress().getPort() + path));
        if (key != null) b.header("X-API-Key", key);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> json(HttpResponse<String> r) { return (Map<String, Object>) Json.parse(r.body()); }

    static boolean export() throws Exception {      // F1: every answer as CSV, only with the key
        HttpServer s = withAnswers(3);
        try {
            HttpResponse<String> r = call(s, "GET", "/api/export.csv", null, KEY);
            String[] lines = r.body().split("\n");
            return r.statusCode() == 200 && lines.length == 4 && lines[0].startsWith("id,") && call(s, "GET", "/api/export.csv", null, null).statusCode() == 401;
        } finally { s.stop(0); }
    }

    @SuppressWarnings("unchecked")
    static boolean search() throws Exception {      // F2: newest first, a label filter, a safe limit
        HttpServer s = withAnswers(5);
        try {
            HttpResponse<String> r = call(s, "GET", "/api/search?limit=2", null, null);
            if (r.statusCode() != 200) return false;
            List<Map<String, Object>> res = (List<Map<String, Object>>) json(r).get("results");
            String lab = String.valueOf(((Map<String, Object>) res.get(0).get("output")).get("label"));
            List<Map<String, Object>> same = (List<Map<String, Object>>) json(call(s, "GET", "/api/search?limit=100&label=" + URLEncoder.encode(lab, StandardCharsets.UTF_8), null, null)).get("results");
            boolean allSame = same.stream().allMatch(x -> lab.equals(((Map<String, Object>) x.get("output")).get("label")));
            return res.size() == 2 && ((Number) res.get(0).get("id")).longValue() > ((Number) res.get(1).get("id")).longValue() && allSame
                && call(s, "GET", "/api/search?limit=0", null, null).statusCode() == 400 && call(s, "GET", "/api/search?limit=abc", null, null).statusCode() == 400;
        } finally { s.stop(0); }
    }

    @SuppressWarnings("unchecked")
    static boolean stats() throws Exception {       // F3: totals that add up
        HttpServer s = withAnswers(4);
        try {
            HttpResponse<String> r = call(s, "GET", "/api/stats", null, null);
            if (r.statusCode() != 200) return false;
            Map<String, Object> m = json(r); long sum = 0;
            for (Object v : ((Map<String, Object>) m.get("labels")).values()) sum += ((Number) v).longValue();
            return ((Number) m.get("total")).longValue() == 4 && sum == 4;
        } finally { s.stop(0); }
    }

    @SuppressWarnings("unchecked")
    static boolean batch() throws Exception {       // F4: up to 20 at once, each with its own answer or errors
        HttpServer s = withAnswers(0);
        try {
            HttpResponse<String> r = call(s, "POST", "/api/batch", Json.str(List.of(good(1).get(0), Map.of())), KEY);
            if (r.statusCode() != 200) return false;
            Map<String, Object> m = json(r); List<Map<String, Object>> res = (List<Map<String, Object>>) m.get("results");
            List<Object> many = new ArrayList<>(); for (int i = 0; i < 21; i++) many.add(good(1).get(0));
            return Boolean.TRUE.equals(res.get(0).get("ok")) && Boolean.FALSE.equals(res.get(1).get("ok")) && ((Number) m.get("done")).longValue() == 1
                && call(s, "POST", "/api/batch", Json.str(many), KEY).statusCode() == 400
                && call(s, "POST", "/api/batch", Json.str(good(1)), null).statusCode() == 401;
        } finally { s.stop(0); }
    }

    static boolean answer() throws Exception {      // F5: one answer by id, clear errors
        HttpServer s = withAnswers(2);
        try {
            HttpResponse<String> r = call(s, "GET", "/api/answer?id=1", null, null);
            return r.statusCode() == 200 && ((Number) json(r).get("id")).longValue() == 1
                && call(s, "GET", "/api/answer?id=999", null, null).statusCode() == 404 && call(s, "GET", "/api/answer?id=x", null, null).statusCode() == 400;
        } finally { s.stop(0); }
    }

    @SuppressWarnings("unchecked")
    static boolean docs() throws Exception {        // F6: every route is listed
        HttpServer s = withAnswers(0);
        try {
            HttpResponse<String> r = call(s, "GET", "/api/docs", null, null);
            if (r.statusCode() != 200) return false;
            Set<String> paths = new java.util.HashSet<>();
            for (Object x : (List<Object>) json(r).get("routes")) paths.add(String.valueOf(((Map<String, Object>) x).get("path")));
            return paths.containsAll(Set.of("/api/predict", "/api/export.csv", "/api/search", "/api/stats", "/api/batch", "/api/answer", "/api/docs"));
        } finally { s.stop(0); }
    }

    static final List<Req> REQUESTS = List.of(
        new Req("F1", "app/FExport.java", "Can I download all answers for a spreadsheet?", Requests::export),
        new Req("F2", "app/FSearch.java", "Can I search the answers by label, newest first?", Requests::search),
        new Req("F3", "app/FStats.java", "How many answers of each kind do we have?", Requests::stats),
        new Req("F4", "app/FBatch.java", "Can I send 20 inputs in one call?", Requests::batch),
        new Req("F5", "app/FAnswer.java", "Can I open one answer by its number?", Requests::answer),
        new Req("F6", "app/FDocs.java", "Which routes does the API have?", Requests::docs));

    public static void main(String[] a) {
        SET = Integer.parseInt(a[0]);
        List<String> ids = new ArrayList<>(List.of(a).subList(1, a.length));
        if (ids.equals(List.of("--list"))) {
            for (Req r : REQUESTS) System.out.println(r.id() + " | " + r.file() + " | " + r.said());
            System.exit(0);
        }
        if (ids.isEmpty()) for (Req r : REQUESTS) ids.add(r.id());
        boolean all = true;
        for (String id : ids) {
            Req r = REQUESTS.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
            if (r == null) { System.out.println("no request " + id); System.exit(2); }
            boolean ok;
            try { ok = r.check().call(); } catch (Exception e) { ok = false; }
            all &= ok;
            System.out.println((ok ? "DONE " : "TODO ") + id);
        }
        System.exit(all ? 0 : 1);
    }
}
