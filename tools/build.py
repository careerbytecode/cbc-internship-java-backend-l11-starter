"""Build stage (Level 8 Deployer): build ONCE, deploy the same build everywhere. Compiles the server (javac into classes/),
adds only the deploy files and writes MANIFEST.json with a SHA-256 for every file, so anyone can prove the build was not changed.
Usage: python tools/build.py. No sources of tests, no data, no .env go into a build."""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = True   # this repo's app is Java (app/*.java)
SRC = ("app",) if JAVA else ("lib", "bin")
EXTRA = ("Dockerfile", ".dockerignore", "render.yaml", ".env.example", "openapi.json", "CHANGELOG.md")


def version(root=ROOT):
    f = os.path.join(root, "app", "Core.java") if JAVA else os.path.join(root, "lib", "core.dart")
    return re.search(r"VERSION = \"([^\"]+)\"" if JAVA else r"version = '([^']+)'", open(f, encoding="utf-8").read())[1]


def sha(path):
    return hashlib.sha256(open(path, "rb").read()).hexdigest()


def pick(root=ROOT):
    """The source files a build is made from (relative paths, sorted): the server code, the data helper and the deploy files."""
    out = []
    for top in SRC:
        for d, dirs, names in os.walk(os.path.join(root, top)):
            dirs[:] = sorted(x for x in dirs if x != "__pycache__")
            out += [os.path.relpath(os.path.join(d, n), root) for n in names if n.endswith((".java", ".dart"))]
    out += [n for n in os.listdir(root) if n.endswith("_data.py") and os.path.isfile(os.path.join(root, n))]
    out += [n for n in EXTRA if os.path.isfile(os.path.join(root, n))]
    return sorted(p.replace(os.sep, "/") for p in out)


def compile_server(root, out):
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    if JAVA:
        src = sorted(os.path.join(root, "app", n) for n in os.listdir(os.path.join(root, "app")) if n.endswith(".java"))
        cmd = ["javac", "--release", "17", "-encoding", "UTF-8", "-d", os.path.join(out, "classes")] + src
    else:
        cmd = [shutil.which("dart") or "dart", "compile", "kernel", os.path.join(root, "bin", "serve.dart"), "-o", os.path.join(out, "server.dill")]
    r = subprocess.run(cmd, cwd=root, capture_output=True, text=True, env=env)
    if r.returncode:
        sys.exit("build: the server does not compile:\n" + (r.stderr or r.stdout)[-1500:])


def build(root=ROOT, out=None):
    ver = version(root)
    out = out or os.path.join(root, "dist", f"app-v{ver}")
    if os.path.exists(out):
        shutil.rmtree(out)
    os.makedirs(out)
    compile_server(root, out)
    for rel in EXTRA:
        if os.path.isfile(os.path.join(root, rel)):
            shutil.copyfile(os.path.join(root, rel), os.path.join(out, rel))
    man = {}
    for d, dirs, names in os.walk(out):
        for n in names:
            rel = os.path.relpath(os.path.join(d, n), out).replace(os.sep, "/")
            if rel != "MANIFEST.json":
                man[rel] = sha(os.path.join(d, n))
    json.dump({"version": ver, "files": dict(sorted(man.items()))}, open(os.path.join(out, "MANIFEST.json"), "w"), indent=1, sort_keys=True)
    return out, ver, man


def verify(out):
    """Files whose SHA-256 no longer matches MANIFEST.json (an empty list = the build is exactly what was built)."""
    man = json.load(open(os.path.join(out, "MANIFEST.json")))["files"]
    return [rel for rel, h in man.items() if not os.path.isfile(os.path.join(out, rel)) or sha(os.path.join(out, rel)) != h]


if __name__ == "__main__":
    out, ver, man = build()
    bad = verify(out)
    print(f"build: {os.path.relpath(out, ROOT)} (v{ver}), {len(man)} files, manifest {'verified' if not bad else 'BROKEN: ' + ', '.join(bad)}")
    sys.exit(1 if bad else 0)
