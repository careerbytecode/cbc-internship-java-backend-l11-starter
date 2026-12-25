import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Webhook: POST /hooks/partner receives events from the partner. Only a correct X-Signature (HMAC-SHA256 of the body with
 *  WEBHOOK_SECRET) is accepted; an event id seen before is ignored (no double work). */
public class FHook implements Feature {
    public String method() { return "POST"; }
    public String path() { return "/hooks/partner"; }
    public boolean needKey() { return false; }
    public String does() { return "Signed events from the partner (each event only once)"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) {
        return Web.json(401, Map.of("error", "bad signature"));
    }

    /** How the partner signs a webhook: hex HMAC-SHA256 of the raw body with the shared secret. */
    public static String sign(String secret, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        StringBuilder b = new StringBuilder();
        for (byte x : mac.doFinal(body)) b.append(String.format("%02x", x));
        return b.toString();
    }

    @Override
    public Web.Reply handle(Store store, Map<String, String> query, Map<String, String> headers, byte[] body) throws Exception {
        String secret = Config.get("WEBHOOK_SECRET"), sig = headers.getOrDefault("X-Signature", "");
        String good = secret.isEmpty() ? "" : sign(secret, body);
        if (secret.isEmpty() || !MessageDigest.isEqual(sig.getBytes(StandardCharsets.UTF_8), good.getBytes(StandardCharsets.UTF_8))) {
            return Web.json(401, Map.of("error", "bad signature"));
        }
        String eid, kind;
        try {
            Map<?, ?> ev = (Map<?, ?>) Json.parse(new String(body, StandardCharsets.UTF_8));
            if (ev.get("id") == null || ev.get("type") == null) throw new IllegalArgumentException("id and type");
            eid = String.valueOf(ev.get("id")); kind = String.valueOf(ev.get("type"));
        } catch (RuntimeException bad) {
            return Web.json(400, Map.of("error", "send JSON with id and type"));
        }
        Path f = store.dir().resolve("hooks.jsonl");
        synchronized (FHook.class) {
            boolean seen = false;
            if (Files.exists(f)) for (String l : Files.readAllLines(f, StandardCharsets.UTF_8)) if (!l.isBlank() && eid.equals(((Map<?, ?>) Json.parse(l)).get("eid"))) seen = true;
            if (!seen) Files.writeString(f, Json.str(V2.obj("eid", eid, "kind", kind)) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return Web.json(200, V2.obj("ok", true, "again", seen));
        }
    }
}
