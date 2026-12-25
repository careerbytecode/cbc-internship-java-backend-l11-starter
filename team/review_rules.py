"""The 5 review rules your team agreed (CONTRIBUTING.md), for Java files. review(text) gives one line per problem:
(rule, line number, the line). review_tests(text) does the same for a test file. Plain Python 3: it reads the code as text."""
import re

RULES = [
    ("R1 every feature class has a /** comment */ right above it that says what it does", None),
    ("R2 no System.out.println in app code (the app logs instead)", re.compile(r"System\.(out|err)\.print")),
    ("R3 no user text used as a pattern (no .matches( or Pattern.compile( with it)", re.compile(r"\.matches\(|Pattern\.compile\(")),
    ("R4 no error text sent to users (no e.getMessage() in a reply)", re.compile(r"getMessage\(\)|\"\s*\+\s*e\)")),
    ("R5 every number from the user is checked and capped", None),
]


def review(text):
    lines = text.splitlines(); out = []
    cls = next((i for i, l in enumerate(lines) if re.match(r"public class \w+", l)), 0)
    prev = next((lines[j] for j in range(cls - 1, -1, -1) if lines[j].strip()), "")
    if not prev.strip().endswith("*/"):
        out.append((RULES[0][0], cls + 1, lines[cls].strip() if lines else ""))
    for rule, rx in RULES[1:4]:
        for i, l in enumerate(lines, 1):
            if rx.search(l):
                out.append((rule, i, l.strip()))
    reads = [i for i, l in enumerate(lines, 1) if "query.get" in l]
    if reads and not re.search(r"(Long\.parseLong|Integer\.parseInt)\(", text):
        out.append((RULES[4][0], reads[0], lines[reads[0] - 1].strip()))
    elif reads and not re.search(r"MAX_\w+", text):
        out.append((RULES[4][0], reads[0], "no cap on the numbers"))
    return out


TEST_RULES = [
    ("T1 every test checks something (check(...))", None),
    ("T2 no test that always passes (check(true, ...))", re.compile(r"check\(true\b")),
    ("T3 no sleep in tests (slow and flaky)", re.compile(r"Thread\.sleep\(")),
    ("T4 no shared app made when the class loads (tests must not depend on each other)", re.compile(r"^\s*static (final )?\w+ \w+ = fresh\(")),
]


def review_tests(text):
    out = []; lines = text.splitlines()
    heads = list(re.finditer(r"static void (\w+)\(\) throws Exception \{", text))
    for k, m in enumerate(heads):
        end = heads[k + 1].start() if k + 1 < len(heads) else len(text)
        nxt = text.find("\n    static ", m.end()); end = min(end, nxt) if nxt != -1 else end
        if "check(" not in text[m.end():end]:
            out.append((TEST_RULES[0][0], text[:m.start()].count("\n") + 1, "static void " + m.group(1) + "()"))
    for rule, rx in TEST_RULES[1:]:
        for i, l in enumerate(lines, 1):
            if rx.search(l):
                out.append((rule, i, l.strip()))
    return out
