import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny JSON for the app (app/Json.java): str() writes any Map, List, text, number or true/false; parse() reads JSON.
 *  Spring Boot gives you Jackson for this; here you see what it does. */
public class Json {
    public static String str(Object o) {
        if (o == null) return "null";
        if (o instanceof String) return quote((String) o);
        if (o instanceof Number || o instanceof Boolean) return o.toString();
        StringBuilder b = new StringBuilder();
        if (o instanceof Map) {
            b.append('{'); boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) b.append(',');
                first = false; b.append(quote(String.valueOf(e.getKey()))).append(':').append(str(e.getValue()));
            }
            return b.append('}').toString();
        }
        if (o instanceof Collection) {
            b.append('['); boolean first = true;
            for (Object x : (Collection<?>) o) { if (!first) b.append(','); first = false; b.append(str(x)); }
            return b.append(']').toString();
        }
        return quote(o.toString());
    }

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default: if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.append('"').toString();
    }

    private final String s; private int i;
    private Json(String s) { this.s = s; }

    /** Reads JSON text. Throws IllegalArgumentException with a short reason when it is not JSON. */
    public static Object parse(String text) {
        Json p = new Json(text.trim());
        Object v = p.value(); p.ws();
        if (p.i != p.s.length()) throw new IllegalArgumentException("extra text after the JSON");
        return v;
    }

    private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    private boolean peek(char c) { return i < s.length() && s.charAt(i) == c; }
    private void expect(char c) { if (!peek(c)) throw new IllegalArgumentException("expected " + c + " at " + i); i++; }

    private Object value() {
        ws();
        if (i >= s.length()) throw new IllegalArgumentException("empty");
        char c = s.charAt(i);
        if (c == '{') {
            i++; Map<String, Object> m = new LinkedHashMap<>(); ws();
            if (peek('}')) { i++; return m; }
            while (true) {
                ws(); String k = string(); ws(); expect(':'); m.put(k, value()); ws();
                if (peek(',')) { i++; continue; }
                expect('}'); return m;
            }
        }
        if (c == '[') {
            i++; List<Object> l = new ArrayList<>(); ws();
            if (peek(']')) { i++; return l; }
            while (true) {
                l.add(value()); ws();
                if (peek(',')) { i++; continue; }
                expect(']'); return l;
            }
        }
        if (c == '"') return string();
        if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
        if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
        if (s.startsWith("null", i)) { i += 4; return null; }
        int st = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (st == i) throw new IllegalArgumentException("not JSON at " + st);
        String num = s.substring(st, i);
        if (num.contains(".") || num.contains("e") || num.contains("E")) return Double.parseDouble(num);
        return Long.parseLong(num);
    }

    private String string() {
        expect('"'); StringBuilder b = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c == '\\') {
                if (i >= s.length()) break;
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': b.append('\n'); break;
                    case 't': b.append('\t'); break;
                    case 'r': b.append('\r'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw new IllegalArgumentException("bad \\u escape");
                        b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                    default: b.append(e);
                }
            } else b.append(c);
        }
        throw new IllegalArgumentException("unfinished text");
    }
}
