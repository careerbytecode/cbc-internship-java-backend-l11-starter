// Portfolio audit (Level 9 Pro): checks every page in docs/ like a reviewer, a search engine and a screen reader would.
// 8 rules: lang on <html>, one <title>, a meta description, a viewport, exactly one <h1>, alt text on every image, every
// internal link works, and the page stays under the 30 KB budget with no scripts.
// Usage: java tools/Audit.java [folder] [--json]   (--json prints every page's rules and links for the day scripts)
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class Audit {
    static final int BUDGET = 30 * 1024;
    static final String[] RULES = {"lang", "title", "description", "viewport", "one h1", "img alt", "links work", "budget, no scripts"};
    static final Pattern TAG = Pattern.compile("<([a-zA-Z][a-zA-Z0-9]*)((?:\\s[^>]*)?)/?>");
    static final Pattern ATTR = Pattern.compile("([a-zA-Z_:][-a-zA-Z0-9_:.]*)(?:\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+)))?");

    /** What one page holds: the counts the 8 rules need and every link. */
    static final class Page {
        boolean lang, desc, vp;
        int titles, h1, noalt, scripts;
        List<String> links = new ArrayList<>();

        Page(String src) {
            Matcher m = TAG.matcher(src);
            while (m.find()) {
                String tag = m.group(1).toLowerCase();
                Map<String, String> a = attrs(m.group(2));
                switch (tag) {
                    case "html" -> lang |= !a.getOrDefault("lang", "").isEmpty();
                    case "title" -> titles++;
                    case "meta" -> {
                        if ("description".equals(a.get("name")) && !a.getOrDefault("content", "").isEmpty()) {
                            desc = true;
                        } else if ("viewport".equals(a.get("name"))) {
                            vp = true;
                        }
                    }
                    case "h1" -> h1++;
                    case "img" -> noalt += a.getOrDefault("alt", "").isEmpty() ? 1 : 0;
                    case "a" -> {
                        if (!a.getOrDefault("href", "").isEmpty()) {
                            links.add(a.get("href"));
                        }
                    }
                    case "script" -> scripts++;
                    default -> { }
                }
            }
        }
    }

    static String unescape(String s) {
        return s.replace("&quot;", "\"").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    static Map<String, String> attrs(String s) {
        Map<String, String> a = new HashMap<>();
        Matcher m = ATTR.matcher(s);
        while (m.find()) {
            String v = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4) != null ? m.group(4) : "";
            a.putIfAbsent(m.group(1).toLowerCase(), unescape(v));
        }
        return a;
    }

    static boolean internal(String href) {
        return !(href.startsWith("http://") || href.startsWith("https://") || href.startsWith("mailto:") || href.startsWith("#"));
    }

    /** The 8 rules for one page (path relative to folder), in RULES order. */
    static boolean[] check(Path folder, String rel, Page p) throws IOException {
        Path full = folder.resolve(rel);
        byte[] raw = Files.readAllBytes(full);
        boolean linksOk = true;
        for (String h : p.links) {
            if (internal(h) && !Files.exists(full.getParent().resolve(h.split("#")[0]).normalize())) {
                linksOk = false;
            }
        }
        return new boolean[] {p.lang, p.titles == 1, p.desc, p.vp, p.h1 == 1, p.noalt == 0, linksOk, raw.length <= BUDGET && p.scripts == 0};
    }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < 32) {
                b.append(String.format("\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }

    public static void main(String[] args) throws IOException {
        boolean json = false;
        Path folder = Path.of("docs");
        for (String x : args) {
            if (x.equals("--json")) {
                json = true;
            } else {
                folder = Path.of(x);
            }
        }
        List<String> rels;
        final Path f = folder.toAbsolutePath().normalize();
        try (Stream<Path> w = Files.walk(f)) {
            rels = w.filter(x -> x.toString().endsWith(".html")).map(x -> f.relativize(x).toString().replace('\\', '/')).sorted().toList();
        }
        Map<String, boolean[]> res = new LinkedHashMap<>();
        Map<String, Page> pages = new LinkedHashMap<>();
        for (String rel : rels) {
            Page p = new Page(Files.readString(f.resolve(rel), StandardCharsets.UTF_8));
            pages.put(rel, p);
            res.put(rel, check(f, rel, p));
        }
        if (json) {
            List<String> rows = new ArrayList<>();
            for (String rel : rels) {
                List<String> rs = new ArrayList<>(), ls = new ArrayList<>();
                boolean[] ok = res.get(rel);
                for (int i = 0; i < RULES.length; i++) {
                    rs.add("[" + q(RULES[i]) + ", " + ok[i] + "]");
                }
                for (String l : pages.get(rel).links) {
                    ls.add(q(l));
                }
                rows.add(q(rel) + ": {\"rules\": [" + String.join(", ", rs) + "], \"links\": [" + String.join(", ", ls) + "]}");
            }
            System.out.println("{" + String.join(", ", rows) + "}");
            return;
        }
        int good = 0;
        for (String rel : rels) {
            List<String> bad = new ArrayList<>();
            boolean[] ok = res.get(rel);
            for (int i = 0; i < RULES.length; i++) {
                if (!ok[i]) {
                    bad.add(RULES[i]);
                }
            }
            good += bad.isEmpty() ? 1 : 0;
            System.out.println((bad.isEmpty() ? "OK   " : "FIX  ") + rel + (bad.isEmpty() ? "" : ": " + String.join(", ", bad)));
        }
        System.out.println("audit: " + good + " of " + rels.size() + " pages pass all " + RULES.length + " rules");
        System.exit(good == rels.size() ? 0 : 1);
    }
}
