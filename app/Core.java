import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** The core of the order check (app/Core.java): ship, check or hold an order, from what this shop's customers usually
 *  order (data/orders.csv of your Level 2 shop) and the stock the staff typed. No web code here. */
public class Core {
    public static final String TITLE = "Order check";
    public static final String VERSION = "2.4";
    public static final List<String> PRODUCTS = List.of("cake", "bread", "cookie", "juice", "coffee", "sandwich", "muffin", "tea");
    public static final Map<String, Map<String, Object>> FIELDS = new LinkedHashMap<>();
    static {
        FIELDS.put("product", Map.of("type", "choice", "choices", PRODUCTS));
        FIELDS.put("qty", Map.of("type", "int", "min", 1, "max", 1000));
        FIELDS.put("stock", Map.of("type", "int", "min", 0, "max", 100000));
    }
    private static Map<String, Double> avg;
    private static int kept, cancelled;

    /** Learn once: the average quantity per product of the orders that were not cancelled. */
    public static synchronized Map<String, Double> model() {
        if (avg != null) return avg;
        Map<String, int[]> sum = new HashMap<>();
        try {
            List<String> lines = Files.readAllLines(Path.of("data/orders.csv"));
            for (String l : lines.subList(1, lines.size())) {
                String[] c = l.split(",");
                if (c[5].equals("CANCELLED")) { cancelled++; continue; }
                kept++;
                int[] a = sum.computeIfAbsent(c[2], k -> new int[2]); a[0] += Integer.parseInt(c[3]); a[1]++;
            }
        } catch (IOException e) {
            throw new IllegalStateException("data/orders.csv is missing: run python day-02/run.py once", e);
        }
        Map<String, Double> m = new LinkedHashMap<>();
        for (String p : PRODUCTS) { int[] a = sum.getOrDefault(p, new int[]{0, 0}); m.put(p, a[1] == 0 ? 1.0 : (double) a[0] / a[1]); }
        avg = m;
        return m;
    }

    public static int kept() { model(); return kept; }
    public static int cancelled() { model(); return cancelled; }

    /** x = product, qty and stock (already checked). Returns label, score (0 to 100) and why. */
    public static Map<String, Object> predict(Map<String, Object> x) {
        String p = (String) x.get("product");
        long qty = ((Number) x.get("qty")).longValue(), stock = ((Number) x.get("stock")).longValue();
        double a = model().get(p);
        String label = qty > stock ? "hold" : qty > 3 * a ? "check" : "ship";
        List<String> why = new ArrayList<>();
        why.add(String.format(Locale.ROOT, "%s orders are usually about %.1f", p, a));
        why.add(qty + " asked, " + stock + " in stock");
        if (label.equals("hold")) why.add("wait for stock or ship part of it");
        if (label.equals("check")) why.add("much bigger than usual: call the customer first");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("label", label); out.put("score", (int) Math.min(100, 100 * qty / Math.max(1, stock))); out.put("why", why);
        return out;
    }

    /** A real-looking order for set s: a product, a quantity (now and then a big one) and the stock on the shelf. */
    public static Map<String, Object> sample(int s, int k) {
        Random r = new Random(5900L + 31L * s + k);
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("product", PRODUCTS.get(r.nextInt(PRODUCTS.size())));
        x.put("qty", (long) (1 + r.nextInt(6)) * (k % 5 == 4 ? 8 : 1));
        x.put("stock", (long) r.nextInt(41));
        return x;
    }

    /** 8 cases the shop manager checked: an empty shelf always holds, a giant order is always checked first. */
    public static final Object[][] CASES = {
        {Map.of("product", "cake", "qty", 1L, "stock", 50L), "ship"}, {Map.of("product", "tea", "qty", 2L, "stock", 30L), "ship"},
        {Map.of("product", "bread", "qty", 5L, "stock", 0L), "hold"}, {Map.of("product", "juice", "qty", 10L, "stock", 3L), "hold"},
        {Map.of("product", "coffee", "qty", 1L, "stock", 0L), "hold"}, {Map.of("product", "muffin", "qty", 40L, "stock", 100L), "check"},
        {Map.of("product", "sandwich", "qty", 60L, "stock", 200L), "check"}, {Map.of("product", "cookie", "qty", 100L, "stock", 500L), "check"},
    };
}
