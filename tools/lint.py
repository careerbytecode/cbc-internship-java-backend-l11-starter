"""Lint stage (Level 8 Deployer): the same quick checks on every push, here and in CI.
Rules: the code compiles (javac, every warning that is an error), no tab indents, no spaces at line ends, no debug
stop left in, no line over 300 characters. The Python tools are checked too.
Usage: python tools/lint.py [folder ...]   (default: app tests partner tools). Exit 1 when a problem is found."""
import os
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = True   # this repo's app is Java (app/*.java)
EXT = ".java" if JAVA else ".dart"
STOP = ("printStack" + "Trace(") if JAVA else ("debug" + "ger(")   # written in two parts so this file does not flag itself
MAX = 300
FOLDERS = ("app", "tests", "partner", "tools") if JAVA else ("lib", "bin", "tests", "partner", "tools")


def check_text(path, src):
    """The text problems of one file as (path, line, rule) rows."""
    out = []
    if path.endswith(".py"):
        try:
            compile(src, path, "exec")
        except SyntaxError as e:
            out.append((path, e.lineno or 0, "does not compile"))
    for no, line in enumerate(src.splitlines(), 1):
        if re.match(r"^ *\t", line):
            out.append((path, no, "tab indent"))
        if line != line.rstrip():
            out.append((path, no, "space at line end"))
        if STOP in line and not line.lstrip().startswith(("//", "#", "*")):
            out.append((path, no, "debug stop left in"))
        if len(line) > MAX:
            out.append((path, no, f"line over {MAX} characters"))
    return out


def compiles(root=ROOT):
    """The compiler's errors as (path, line, 'does not compile') rows."""
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    if JAVA:
        files = sorted(os.path.join(d, n) for top in ("app", "partner", "tests") for d, _, ns in os.walk(os.path.join(root, top)) for n in ns if n.endswith(".java"))
        files += [os.path.join(root, n) for n in os.listdir(root) if n.endswith(".java")]
        out = tempfile.mkdtemp()
        try:
            r = subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-d", out] + files, capture_output=True, text=True, env=env)
        finally:
            shutil.rmtree(out, ignore_errors=True)
        rows = re.findall(r"^(.+?\.java):(\d+): error", r.stderr, re.M)
        if r.returncode and not rows:
            rows = [("app", "0")]
        return [(os.path.relpath(p, root), int(n), "does not compile") for p, n in rows]
    tops = [t for t in ("lib", "bin", "tests", "partner") if os.path.isdir(os.path.join(root, t))]
    tops += [n for n in os.listdir(root) if n.endswith(".dart")]
    r = subprocess.run([shutil.which("dart") or "dart", "analyze", "--format=machine"] + tops, cwd=root, capture_output=True, text=True, env=env)
    rows = []
    for line in (r.stdout + r.stderr).splitlines():
        f = line.split("|")
        if len(f) > 5 and f[0] == "ERROR":
            rows.append((os.path.relpath(f[3], root) if os.path.isabs(f[3]) else f[3], int(f[4]), "does not compile"))
    return rows


def lint(folders=FOLDERS, root=ROOT):
    files, problems = 0, []
    for top in folders:
        for d, dirs, names in os.walk(os.path.join(root, top)):
            dirs[:] = sorted(x for x in dirs if x != "__pycache__")
            for n in sorted(names):
                if n.endswith((EXT, ".py")):
                    p = os.path.join(d, n); files += 1
                    problems += check_text(os.path.relpath(p, root), open(p, encoding="utf-8").read())
    return files, problems + compiles(root)


if __name__ == "__main__":
    n, probs = lint(sys.argv[1:] or FOLDERS)
    for p, no, rule in probs:
        print(f"{p}:{no}: {rule}")
    print(f"lint: {n} files checked, {len(probs)} problems")
    sys.exit(1 if probs else 0)
