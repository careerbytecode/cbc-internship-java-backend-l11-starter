import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Never trust input (app/Check.java): check the type, the range and the choices of every field, refuse unknown fields.
 *  Spring Boot does this with @Valid and annotations (your Level 2 Day 6); here you see every rule. */
public class Check {
    /** raw = what the user sent. Fills clean with the good values and returns the list of errors (empty = all good). */
    public static List<String> validate(Object raw, Map<String, Map<String, Object>> fields, Map<String, Object> clean) {
        List<String> errs = new ArrayList<>();
        if (!(raw instanceof Map)) { errs.add("send a JSON object"); return errs; }
        Map<?, ?> m = (Map<?, ?>) raw;
        for (Map.Entry<String, Map<String, Object>> e : fields.entrySet()) {
            String name = e.getKey(); Map<String, Object> f = e.getValue(); Object v = m.get(name); String type = (String) f.get("type");
            if (v == null || "".equals(v)) { errs.add(name + ": missing"); continue; }
            if (v instanceof List || v instanceof Map || v instanceof Boolean) { errs.add(name + ": must be a " + (type.equals("int") ? "whole number" : "text")); continue; }
            if (type.equals("int")) {
                long n;
                try {
                    if (v instanceof Double) { double d = (Double) v; if (d != Math.floor(d)) throw new NumberFormatException(); n = (long) d; }
                    else n = v instanceof Number ? ((Number) v).longValue() : Long.parseLong(v.toString().trim());
                } catch (NumberFormatException x) { errs.add(name + ": must be a whole number"); continue; }
                long min = ((Number) f.get("min")).longValue(), max = ((Number) f.get("max")).longValue();
                if (n < min || n > max) { errs.add(name + ": must be between " + min + " and " + max); continue; }
                clean.put(name, n);
            } else {
                String s = v.toString().trim();
                List<?> ch = (List<?>) f.get("choices");
                if (ch != null && !ch.contains(s)) { errs.add(name + ": must be one of " + String.join(", ", ch.stream().map(String::valueOf).toList())); continue; }
                clean.put(name, s);
            }
        }
        List<String> extra = new ArrayList<>();
        for (Object k : m.keySet()) if (!fields.containsKey(String.valueOf(k))) extra.add(String.valueOf(k));
        Collections.sort(extra);
        if (!extra.isEmpty()) errs.add("unknown field(s): " + String.join(", ", extra));
        return errs;
    }
}
