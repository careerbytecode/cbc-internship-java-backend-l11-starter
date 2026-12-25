"""Your speed changes as small, repeatable edits (Level 10 Optimizer). Each one checks first, so running it twice changes
nothing, and a fresh copy of your repo gets every change again. Usage: python tools/optimize.py (applies all 4)."""
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def _edit(rel, test, old, new):
    p = os.path.join(ROOT, rel); s = open(p, encoding="utf-8").read()
    if test in s:
        return False
    assert old in s, f"{rel}: the line to change was not found"
    open(p, "w", encoding="utf-8").write(s.replace(old, new, 1))
    return True


def index():
    """Day 4: the label index (app/Index.java): Store keeps every line once, search by label reads only its rows."""
    a = _edit("app/Store.java", "private final Index index", "    private long next;\n",
              "    private long next;\n    private final Index index = new Index();   // v2.4: the label index (Level 10)\n")
    b = _edit("app/Store.java", "index.add(l, parse(l))", "        next = Files.readAllLines(file, StandardCharsets.UTF_8).size() + 1;\n",
              "        List<String> all = Files.readAllLines(file, StandardCharsets.UTF_8);   // v2.4: read once into the index\n"
              "        for (String l : all) index.add(l, parse(l));\n        next = all.size() + 1;\n")
    c = _edit("app/Store.java", "index.add(line, row)", "        Files.writeString(file, Json.str(row) + \"\\n\", StandardCharsets.UTF_8, StandardOpenOption.APPEND);\n",
              "        String line = Json.str(row);\n        Files.writeString(file, line + \"\\n\", StandardCharsets.UTF_8, StandardOpenOption.APPEND);\n"
              "        index.add(line, row);   // v2.4\n")
    d = _edit("app/Store.java", "public Index index()", OLD_RECENT, NEW_RECENT)
    e = _edit("app/FSearch.java", "store.recent(label, limit)", OLD_SEARCH, NEW_SEARCH)
    return any((a, b, c, d, e))


OLD_RECENT = '''    public synchronized List<Map<String, Object>> recent(int n) throws IOException {
        List<String> l = Files.readAllLines(file, StandardCharsets.UTF_8); List<Map<String, Object>> out = new ArrayList<>();
        for (int i = l.size() - 1; i >= 0 && out.size() < n; i--) out.add(parse(l.get(i)));
        return out;
    }
'''
NEW_RECENT = '''    public synchronized List<Map<String, Object>> recent(int n) throws IOException { return recent(null, n); }

    /** v2.4: the newest n answers of one label (null = any), newest first, from the index: only those rows are parsed. */
    public synchronized List<Map<String, Object>> recent(String label, int n) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String l : index.newest(label, n)) out.add(parse(l));
        return out;
    }

    /** v2.4: the label index (running totals for /api/stats). */
    public Index index() { return index; }
'''
OLD_SEARCH = '''        for (Map<String, Object> r : store.recent(Integer.MAX_VALUE)) {   // newest first
            if (res.size() == limit) break;
            if (label == null || label.equals(r.get("label"))) res.add(V2.obj("id", r.get("id"), "input", r.get("input"), "output", r.get("output")));
        }
'''
NEW_SEARCH = '''        for (Map<String, Object> r : store.recent(label, limit)) {   // v2.4: newest first, from the index: only these rows are parsed
            res.add(V2.obj("id", r.get("id"), "input", r.get("input"), "output", r.get("output")));
        }
'''


def stats():
    """Day 5: /api/stats from the index's running totals (app/FStatsFast.java in place of FStats)."""
    index()
    return _edit("app/V2.java", "new FStatsFast()", "new FStats(),", "new FStatsFast(),")


def cache():
    """Day 6: the app answers repeats from app/Cache.java."""
    return _edit("app/Web.java", "Cache::predict", "predictor = Core::predict;", "predictor = Cache::predict;   // v2.4: repeats come from the cache")


def gzip():
    """Day 7: the real server sends big answers gzip-compressed (app/Gzip.java)."""
    return _edit("app/Web.java", "Gzip.maybe", "            byte[] b = r.body().getBytes(StandardCharsets.UTF_8);\n",
                 "            byte[] b = Gzip.maybe(ex, r.body().getBytes(StandardCharsets.UTF_8));   // v2.4: big answers gzip-compressed\n")


STEPS = {"index": index, "stats": stats, "cache": cache, "gzip": gzip}


def apply(*names):
    """Applies the named changes (all if none). Returns the names that changed a file now."""
    return [n for n in (names or STEPS) if STEPS[n]()]


if __name__ == "__main__":
    done = apply()
    print("changed now:", ", ".join(done) or "nothing (all 4 were already in)")
    print(f"optimize: {len(STEPS)} of {len(STEPS)} speed changes in")
