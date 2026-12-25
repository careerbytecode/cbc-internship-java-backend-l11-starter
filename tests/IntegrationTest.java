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

/** Integration tests for v2.2 (tests/IntegrationTest.java): the partner client and the webhook. Run: python day-12/tests.py */
public class IntegrationTest {
    static final HttpClient C = HttpClient.newHttpClient();
    static final String SECRET = String.join("-", "whsec", "test");   // a practice secret, only for this run
    static int set = 1;

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    /** A fresh practice partner and the settings that point to it. */
    static PartnerApi use(String mode) throws Exception {
        PartnerApi p = PartnerApi.start(mode);
        System.setProperty("PARTNER_URL", p.url); System.setProperty("PARTNER_TOKEN", PartnerApi.TOKEN); System.setProperty("WEBHOOK_SECRET", SECRET);
        Partner.reset();
        return p;
    }

    /** A fresh app (no answers) for this test. Returns its address. */
    static String app(String name) throws Exception {
        Path dir = Path.of("data", name);
        if (Files.exists(dir)) try (Stream<Path> w = Files.walk(dir)) { for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f); }
        return "http://127.0.0.1:" + Web.start(0, Auth.hash("integration-run"), 30, dir.toString()).getAddress().getPort();
    }

    static HttpResponse<String> send(String base, String method, String path, byte[] body, String sig) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path));
        if (sig != null) b.header("X-Signature", sig);
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
        return C.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    static void retryOn503() throws Exception {
        PartnerApi p = use("flaky");
        check(Partner.sendNotice("hello", null) != null && p.notices.size() == 1, "one notice through a flaky partner");
        p.stop();
    }

    static void waitOn429() throws Exception {
        PartnerApi p = use("limit"); int ok = 0;
        for (int i = 0; i < 5; i++) if (Partner.sendNotice("m" + i, null) != null) ok++;
        check(ok == 5 && p.notices.size() == 5, "5 of 5 through 429s");
        p.stop();
    }

    static void idempotencyKey() throws Exception {
        PartnerApi p = use("ok");
        String a = Partner.sendNotice("once", "k-1"), b = Partner.sendNotice("once", "k-1");
        check(a != null && a.equals(b) && p.notices.size() == 1, "same key = one notice");
        p.stop();
    }

    static void etagCache() throws Exception {
        PartnerApi p = use("ok");
        check(Partner.getRates().get("from").equals("partner") && Partner.getRates().get("from").equals("cache"), "2nd call from the cache");
        p.stop();
    }

    static void webhookSignature() throws Exception {
        PartnerApi p = use("ok"); String base = app("it5");
        byte[] ev = "{\"id\":\"e1\",\"type\":\"delivered\"}".getBytes(StandardCharsets.UTF_8);
        check(send(base, "POST", "/hooks/partner", ev, FHook.sign(SECRET, ev)).statusCode() == 200
              && send(base, "POST", "/hooks/partner", ev, "0".repeat(64)).statusCode() == 401, "signed 200, wrong 401");
        p.stop();
    }

    static void readyNeedsSettings() throws Exception {
        PartnerApi p = use("ok"); String base = app("it6");
        boolean first = send(base, "GET", "/ready", null, null).statusCode() == 200;
        System.setProperty("WEBHOOK_SECRET", "");
        HttpResponse<String> r = send(base, "GET", "/ready", null, null);
        System.setProperty("WEBHOOK_SECRET", SECRET);
        check(first && r.statusCode() == 503 && List.of("WEBHOOK_SECRET").equals(((Map<?, ?>) Json.parse(r.body())).get("missing")), "ready needs every setting");
        p.stop();
    }

    interface Test { void run() throws Exception; }

    public static void main(String[] a) throws Exception {
        set = Integer.parseInt(a[0]);
        Object[][] tests = {{"retry on 503", (Test) IntegrationTest::retryOn503}, {"wait on 429", (Test) IntegrationTest::waitOn429},
                            {"idempotency key", (Test) IntegrationTest::idempotencyKey}, {"etag cache", (Test) IntegrationTest::etagCache},
                            {"webhook signature", (Test) IntegrationTest::webhookSignature}, {"ready needs settings", (Test) IntegrationTest::readyNeedsSettings}};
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
