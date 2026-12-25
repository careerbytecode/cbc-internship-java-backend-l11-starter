import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Answer cache (app/Cache.java, Level 10 Optimizer): the same input always gets the same answer, so the app keeps the
 *  last 256 answers in memory and skips the model for a repeat. Every caller gets its own copy, so nobody can change the
 *  cached answer. Check it: java -cp build Cache <set> (1000 calls). */
public class Cache {
    public static final int SIZE = 256;
    static long hits, misses;
    private static final Map<String, String> DATA = new LinkedHashMap<>(16, 0.75f, true) {   // true = least recently used first
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > SIZE; }
    };

    /** Core.predict with a memory: a copy of the saved answer for a repeat. */
    @SuppressWarnings("unchecked")
    public static synchronized Map<String, Object> predict(Map<String, Object> x) {
        String key = Json.str(new TreeMap<>(x)), saved = DATA.get(key);
        if (saved != null) hits++;
        else { misses++; saved = Json.str(Core.predict(x)); DATA.put(key, saved); }
        return (Map<String, Object>) Json.parse(saved);   // a fresh copy every time
    }

    public static synchronized int size() { return DATA.size(); }

    public static synchronized void clear() { DATA.clear(); hits = 0; misses = 0; }

    public static void main(String[] a) {
        int set = Integer.parseInt(a.length > 0 ? a[0] : "1");
        java.util.List<Map<String, Object>> xs = new java.util.ArrayList<>();
        for (int k = 0; xs.size() < 50 && k < 600; k++) {
            Map<String, Object> clean = new LinkedHashMap<>();
            if (Check.validate(Core.sample(set, k), Core.FIELDS, clean).isEmpty()) xs.add(clean);
        }
        clear();
        boolean same = true;
        for (int i = 0; i < 1000; i++) same &= Json.str(predict(xs.get(i % xs.size()))).equals(Json.str(Core.predict(xs.get(i % xs.size()))));
        long h = hits, m = misses;
        Map<String, Object> mine = predict(xs.get(0)); mine.put("label", "changed by a caller");
        boolean safe = Json.str(predict(xs.get(0))).equals(Json.str(Core.predict(xs.get(0))));
        System.out.println("hits=" + h); System.out.println("misses=" + m); System.out.println("size=" + size());
        System.out.println("same=" + (same && safe));
    }
}
