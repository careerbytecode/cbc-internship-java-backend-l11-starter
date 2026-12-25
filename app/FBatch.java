import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** F4 Batch: POST /api/batch with the API key and a JSON list of up to 20 inputs gives one answer (or the errors) for each. */
public class FBatch implements Feature {
    public static final int MAX_ITEMS = 20;

    public String method() { return "POST"; }
    public String path() { return "/api/batch"; }
    public boolean needKey() { return true; }
    public String does() { return "Up to 20 inputs in one call, one answer or the errors for each"; }

    public Web.Reply handle(Store store, Map<String, String> query, byte[] body) throws Exception {
        Object items;
        try {
            items = Json.parse(new String(body, java.nio.charset.StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            return Web.json(400, Map.of("error", "the body is not JSON"));
        }
        if (!(items instanceof List) || ((List<?>) items).isEmpty()) return Web.json(400, Map.of("error", "send a JSON list of inputs"));
        if (((List<?>) items).size() > MAX_ITEMS) return Web.json(400, Map.of("error", "at most " + MAX_ITEMS + " inputs in one batch"));
        List<Map<String, Object>> out = new ArrayList<>(); int done = 0;
        for (Object raw : (List<?>) items) {
            Map<String, Object> clean = new LinkedHashMap<>();
            List<String> errs = Check.validate(raw, Core.FIELDS, clean);
            if (!errs.isEmpty()) { out.add(V2.obj("ok", false, "errors", errs)); continue; }
            Map<String, Object> ans = new LinkedHashMap<>(Web.predictor.apply(clean));
            long id = store.add(clean, ans);
            ans.put("id", id); ans.put("ok", true); out.add(ans); done++;
        }
        return Web.json(200, V2.obj("done", done, "failed", out.size() - done, "results", out));
    }
}
