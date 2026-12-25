"""Site kit (Level 9 Pro): lets the day scripts and the tests call your tools/SiteGen.java generator and tools/Audit.java audit,
like a CI script calls them. The generator and the audit are plain Java (JDK only, no libraries); this file only runs them and reads their answers.
Usage: python tools/sitekit.py (builds docs/ and prints the site line) or python tools/sitekit.py audit"""
import json
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = True
BUDGET = 30 * 1024
RULES = ("lang", "title", "description", "viewport", "one h1", "img alt", "links work", "budget, no scripts")


def cmd(tool):
    """The command that runs tools/<tool> (site or audit) in this repo's language."""
    if JAVA:
        return ["java", os.path.join(ROOT, "tools", "SiteGen.java" if tool == "site" else "Audit.java")]
    return [shutil.which("dart") or "dart", os.path.join(ROOT, "tools", tool + ".dart")]


def run(tool, *args):
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    r = subprocess.run(cmd(tool) + list(args), cwd=ROOT, capture_output=True, text=True, env=env)
    return r.returncode, r.stdout, r.stderr


def build(root=ROOT, out=None):
    """Writes the site with the generator. Returns the page paths (relative to docs/)."""
    code, o, e = run("site", root, out or os.path.join(root, "docs"))
    if code:
        sys.exit("site: the generator stopped:\n" + (e or o)[-1500:])
    return [l[6:] for l in o.splitlines() if l.startswith("page: ")]


def report(folder=None):
    """{page: {"rules": [[rule, ok]], "links": [...]}} from the audit."""
    code, o, e = run("audit", folder or os.path.join(ROOT, "docs"), "--json")
    if code:
        sys.exit("audit: stopped:\n" + (e or o)[-1500:])
    return json.loads(o)


def audit(folder=None):
    """{page: [(rule, ok)]} for every .html page."""
    return {p: [(r, ok) for r, ok in v["rules"]] for p, v in report(folder).items()}


def links(folder=None):
    """{page: [href]} for every .html page."""
    return {p: v["links"] for p, v in report(folder).items()}


def internal(href):
    return not href.startswith(("http://", "https://", "mailto:", "#"))


def releases(root=ROOT):
    """[(version, level title)] from CHANGELOG.md, oldest first (the same rule as the generator)."""
    text = open(os.path.join(root, "CHANGELOG.md"), encoding="utf-8").read()
    return [(v, t or "Level 3 Maker") for v, t in re.findall(r"^## v([0-9.]+)(?: \(([^)]*)\))?", text, re.M)][::-1]


if __name__ == "__main__":
    tool = "audit" if sys.argv[1:2] == ["audit"] else "site"
    code, o, e = run(tool, *sys.argv[2:])
    print(o.rstrip()); print(e.rstrip(), file=sys.stderr) if code else None
    sys.exit(code)
