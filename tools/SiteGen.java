// Portfolio site generator (Level 9 Pro): builds your portfolio website in docs/ (GitHub Pages serves that folder) from
// site/portfolio.json and your CHANGELOG.md. Plain Java, no libraries, no JavaScript on the site: fast, private and easy to read.
// Pages: index, about, resume, 404 and one case study per release (projects/v1-0.html ...), plus style.css, sitemap.xml,
// robots.txt and a share image. Every text is escaped. Usage: java tools/SiteGen.java [repo folder] [out folder]
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class SiteGen {
    /** One release from CHANGELOG.md: version, level title, its "- " lines. */
    record Release(String ver, String title, List<String> lines) {
        String first() {
            return lines.isEmpty() ? "" : lines.get(0);
        }
    }

    static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#x27;");
                default -> b.append(c);
            }
        }
        return b.toString();
    }

    /** Releases from CHANGELOG.md, oldest first. */
    static List<Release> releases(Path root) throws IOException {
        String text = Files.readString(root.resolve("CHANGELOG.md"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("^## v([0-9.]+)(?: \\(([^)]*)\\))?\\n(.*?)(?=^## |\\z)", Pattern.MULTILINE | Pattern.DOTALL).matcher(text);
        List<Release> out = new ArrayList<>();
        while (m.find()) {
            List<String> lines = new ArrayList<>();
            for (String l : m.group(3).split("\n")) {
                if (l.startsWith("- ")) {
                    lines.add(l.substring(2).strip());
                }
            }
            out.add(new Release(m.group(1), m.group(2) == null ? "Level 3 Maker" : m.group(2), lines));
        }
        Collections.reverse(out);
        return out;
    }

    // A tiny JSON reader: enough for site/portfolio.json (objects, lists, text, numbers, true/false/null).
    static final class Json {
        final String s;
        int i;

        Json(String s) {
            this.s = s;
        }

        void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        Object value() {
            ws();
            char c = s.charAt(i);
            if (c == '{') {
                Map<String, Object> o = new LinkedHashMap<>();
                i++;
                ws();
                if (s.charAt(i) == '}') {
                    i++;
                    return o;
                }
                while (true) {
                    ws();
                    String k = text();
                    ws();
                    i++;   // the colon
                    o.put(k, value());
                    ws();
                    if (s.charAt(i++) == '}') {
                        return o;
                    }
                }
            }
            if (c == '[') {
                List<Object> a = new ArrayList<>();
                i++;
                ws();
                if (s.charAt(i) == ']') {
                    i++;
                    return a;
                }
                while (true) {
                    a.add(value());
                    ws();
                    if (s.charAt(i++) == ']') {
                        return a;
                    }
                }
            }
            if (c == '"') {
                return text();
            }
            int j = i;
            while (i < s.length() && ",}] \n\r\t".indexOf(s.charAt(i)) < 0) {
                i++;
            }
            String w = s.substring(j, i);
            return switch (w) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "null" -> null;
                default -> Double.valueOf(w);
            };
        }

        String text() {
            StringBuilder b = new StringBuilder();
            i++;   // the opening quote
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\') {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n' -> b.append('\n');
                        case 't' -> b.append('\t');
                        case 'r' -> b.append('\r');
                        case 'b' -> b.append('\b');
                        case 'f' -> b.append('\f');
                        case 'u' -> {
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                        }
                        default -> b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> profile(Path root) throws IOException {
        return (Map<String, Object>) new Json(Files.readString(root.resolve("site/portfolio.json"), StandardCharsets.UTF_8)).value();
    }

    static String slug(String ver) {
        return "v" + ver.replace(".", "-");
    }

    static String page(Map<String, Object> p, String path, String title, String desc, String body) {
        String up = "../".repeat((int) path.chars().filter(c -> c == '/').count());
        String base = str(p, "base_url").replaceAll("/+$", "");
        String url = base + "/" + (path.equals("index.html") ? "" : path);
        StringBuilder nav = new StringBuilder();
        String[][] links = {{"index.html", "Home"}, {"about.html", "About"}, {"resume.html", "Resume"}};
        for (String[] l : links) {
            nav.append("<a href=\"").append(up).append(l[0]).append("\">").append(esc(l[1])).append("</a>");
        }
        return "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
            + "<title>" + esc(title) + "</title>\n<meta name=\"description\" content=\"" + esc(desc) + "\">\n<link rel=\"canonical\" href=\"" + esc(url) + "\">\n"
            + "<meta property=\"og:title\" content=\"" + esc(title) + "\">\n<meta property=\"og:description\" content=\"" + esc(desc) + "\">\n"
            + "<meta property=\"og:image\" content=\"" + esc(base + "/og.svg") + "\">\n<link rel=\"stylesheet\" href=\"" + up + "style.css\">\n</head>\n"
            + "<body>\n<header><nav>" + nav + "</nav></header>\n<main>\n" + body + "\n</main>\n"
            + "<footer><p>" + esc(str(p, "name")) + " · " + esc(str(p, "headline")) + " · <a href=\"mailto:" + esc(str(p, "email")) + "\">Email me</a> · No tracking, no cookies.</p></footer>\n</body>\n</html>\n";
    }

    static String str(Map<String, Object> p, String k) {
        return String.valueOf(p.get(k));
    }

    @SuppressWarnings("unchecked")
    static List<String> skills(Map<String, Object> p) {
        List<String> out = new ArrayList<>();
        for (Object o : (List<Object>) p.get("skills")) {
            out.add(String.valueOf(o));
        }
        return out;
    }

    static final String CSS = "body{margin:0;font-family:system-ui,sans-serif;line-height:1.6;color:#1f2937;background:#fff}header,main,footer{max-width:760px;margin:auto;padding:16px}"
        + "nav a{margin-right:16px;color:%1$s;font-weight:600}h1{color:%1$s}a{color:%1$s}.card{border:1px solid #e5e7eb;border-radius:12px;padding:16px;margin:12px 0}"
        + "footer{color:#6b7280;font-size:14px}@media(max-width:480px){h1{font-size:26px}}\n";

    static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) {
            return;
        }
        try (Stream<Path> w = Files.walk(p)) {
            for (Path x : w.sorted(Collections.reverseOrder()).toList()) {
                Files.delete(x);
            }
        }
    }

    static void write(Path f, String text) throws IOException {
        Files.writeString(f, text, StandardCharsets.UTF_8);
    }

    /** Writes the site. Returns the page paths (relative to the out folder), sorted. */
    static List<String> build(Path root, Path out) throws IOException {
        Map<String, Object> p = profile(root);
        List<Release> rs = releases(root);
        deleteTree(out);
        Files.createDirectories(out.resolve("projects"));
        Map<String, String[]> pages = new TreeMap<>();
        String name = str(p, "name"), head = str(p, "headline"), project = str(p, "project");
        StringBuilder cards = new StringBuilder(), proj = new StringBuilder(), sk = new StringBuilder();
        for (Release r : rs) {
            cards.append("<div class=\"card\"><h2><a href=\"projects/").append(slug(r.ver())).append(".html\">v").append(esc(r.ver())).append(": ")
                .append(esc(r.title())).append("</a></h2><p>").append(esc(r.first())).append("</p></div>");
            proj.append("<li>v").append(esc(r.ver())).append(" (").append(esc(r.title())).append("): ").append(esc(r.first())).append("</li>");
        }
        for (String s : skills(p)) {
            sk.append("<li>").append(esc(s)).append("</li>");
        }
        pages.put("index.html", new String[] {name + ": " + head, head + ". " + rs.size() + " releases of " + project + ", each with proof.",
            "<h1>" + esc(name) + "</h1>\n<p>" + esc(head) + "</p>\n<p>" + esc(str(p, "summary")) + "</p>\n<h2>" + esc(project) + ": " + rs.size() + " releases</h2>\n" + cards});
        pages.put("about.html", new String[] {"About " + name, "Who " + name + " is and how they work.",
            "<h1>About me</h1>\n<p>" + esc(str(p, "about")) + "</p>\n<p>Find me on <a href=\"" + esc(str(p, "github")) + "\">GitHub</a> and <a href=\"" + esc(str(p, "bytespace")) + "\">ByteSpace</a>.</p>"});
        pages.put("resume.html", new String[] {name + ": resume", "Skills and projects of " + name + ".",
            "<h1>Resume</h1>\n<h2>Skills</h2>\n<ul>" + sk + "</ul>\n<h2>Projects</h2>\n<ul>" + proj + "</ul>\n<p><a href=\"resume.txt\">Plain-text resume</a></p>"});
        pages.put("404.html", new String[] {"Page not found", "This page does not exist.", "<h1>Page not found</h1>\n<p><a href=\"index.html\">Go to the home page</a></p>"});
        for (Release r : rs) {
            StringBuilder items = new StringBuilder();
            for (String x : r.lines()) {
                items.append("<li>").append(esc(x)).append("</li>");
            }
            pages.put("projects/" + slug(r.ver()) + ".html", new String[] {"v" + r.ver() + ": " + r.title() + " - " + project,
                "Case study: what v" + r.ver() + " of " + project + " added and how it was proven.",
                "<h1>v" + esc(r.ver()) + ": " + esc(r.title()) + "</h1>\n<h2>The problem</h2>\n<p>" + esc(str(p, "problem")) + "</p>\n<h2>What I built</h2>\n<ul>" + items + "</ul>\n"
                    + "<h2>Proof</h2>\n<p>Every release passed its own checks before it shipped (see the repo: tests, CHANGELOG and the day scripts).</p>\n"
                    + "<h2>What I learned</h2>\n<p>" + esc(r.title()) + ": one level, one new way of working.</p>\n<p><a href=\"../index.html\">All releases</a></p>"});
        }
        for (Map.Entry<String, String[]> e : pages.entrySet()) {
            String[] v = e.getValue();
            write(out.resolve(e.getKey()), page(p, e.getKey(), v[0], v[1], v[2]));
        }
        String col = str(p, "color");
        write(out.resolve("style.css"), String.format(CSS, col));
        String base = str(p, "base_url").replaceAll("/+$", "");
        StringBuilder sm = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        for (String path : pages.keySet()) {
            if (!path.equals("404.html")) {
                sm.append("  <url><loc>").append(esc(base + "/" + (path.equals("index.html") ? "" : path))).append("</loc></url>\n");
            }
        }
        write(out.resolve("sitemap.xml"), sm + "</urlset>\n");
        write(out.resolve("robots.txt"), "User-agent: *\nAllow: /\nSitemap: " + base + "/sitemap.xml\n");
        write(out.resolve("og.svg"), "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1200\" height=\"630\"><rect width=\"1200\" height=\"630\" fill=\"" + esc(col) + "\"/>"
            + "<text x=\"60\" y=\"300\" font-size=\"64\" fill=\"#fff\" font-family=\"sans-serif\">" + esc(name) + "</text>"
            + "<text x=\"60\" y=\"380\" font-size=\"36\" fill=\"#fff\" font-family=\"sans-serif\">" + esc(head) + "</text></svg>\n");
        StringBuilder txt = new StringBuilder(name + "\n" + head + "\n" + str(p, "email") + "\n\nSKILLS\n");
        for (String s : skills(p)) {
            txt.append("- ").append(s).append("\n");
        }
        txt.append("\nPROJECTS\n");
        for (Release r : rs) {
            txt.append("- v").append(r.ver()).append(" (").append(r.title()).append("): ").append(r.first()).append("\n");
        }
        write(out.resolve("resume.txt"), txt.toString());
        write(out.resolve(".nojekyll"), "");
        return new ArrayList<>(pages.keySet());
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path out = args.length > 1 ? Path.of(args[1]).toAbsolutePath() : root.resolve("docs");
        List<String> ps = build(root, out);
        for (String x : ps) {
            System.out.println("page: " + x);
        }
        System.out.println("site: " + ps.size() + " pages in docs/ (" + String.join(", ", ps.subList(0, Math.min(4, ps.size()))) + " ...)");
    }
}
