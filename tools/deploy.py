"""Deploy stage (Level 8 Deployer): copy a build into deploy_area/releases/NNN-v<VERSION>/, start it, and switch CURRENT to it
ONLY if the health gate passes (health 200, ready 200, the right version). A bad release never goes live: CURRENT stays on the
last good one. deploy_area/ plays the server here; on a real host the same steps run in your deploy job.
Usage: python tools/deploy.py   (builds first, then deploys that build)"""
import json
import os
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = True   # this repo's app is Java (app/*.java)
AREA = os.path.join(ROOT, "deploy_area")
KEEP = 3   # good releases kept for rollback


def _p(area, *x):
    return os.path.join(area, *x)


def current(area=AREA):
    f = _p(area, "CURRENT")
    return open(f).read().strip() if os.path.exists(f) else ""


def good(area=AREA):
    f = _p(area, "GOOD")
    return [x for x in open(f).read().split() if x] if os.path.exists(f) else []


def my_set():
    try:
        return int(open(os.path.join(ROOT, "my_set.txt")).read().strip())
    except (OSError, ValueError):
        return 1


def start(folder):
    """Starts the compiled release in its own process (as a host would). Returns (process, base URL) or (None, '')."""
    sys.path.insert(0, ROOT)
    import shop11_data as V
    here = os.getcwd(); os.chdir(folder)
    try:
        V.write_data(my_set())   # the server's own data folder (on a host it lives outside the release)
    finally:
        os.chdir(here)
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    env.update(PORT="0", APP_KEY=V.app_key(my_set()), DATA_DIR="data")
    for n in ("PARTNER_URL", "PARTNER_TOKEN", "WEBHOOK_SECRET"):   # the host's Environment page; here practice values
        env.setdefault(n, "http://127.0.0.1:9" if n == "PARTNER_URL" else "practice-" + n.lower())
    cmd = ["java", "-cp", "classes", "Serve"] if JAVA else [shutil.which("dart") or "dart", "server.dill"]
    p = subprocess.Popen(cmd, cwd=folder, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, env=env)
    line = p.stdout.readline().strip()
    port = line.split()[-1] if "port" in line else ""
    if not port.isdigit():
        p.kill(); p.wait()
        return None, ""
    return p, f"http://127.0.0.1:{port}"


def get(url):
    try:
        with urllib.request.urlopen(url, timeout=10) as r:
            return r.status, r.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()
    except Exception:
        return 0, ""


def gate(folder, version):
    """The health gate: [(check, ok)] for health, ready and version on the started release."""
    p, base = start(folder)
    if not p:
        return [("the server starts", False)]
    try:
        v = get(base + "/api/version")
        try:
            got = json.loads(v[1]).get("version") if v[0] == 200 else ""
        except ValueError:
            got = ""
        return [("health is 200", get(base + "/health")[0] == 200), ("ready is 200", get(base + "/ready")[0] == 200),
                (f"version is {version}", got == version)]
    finally:
        p.terminate(); p.wait()


def deploy(build_dir, area=AREA):
    """Deploys one build. Returns (live, release name, gate rows)."""
    man = json.load(open(os.path.join(build_dir, "MANIFEST.json")))
    rel = _p(area, "releases"); os.makedirs(rel, exist_ok=True)
    n = max([int(x[:3]) for x in os.listdir(rel) if x[:3].isdigit()] + [0]) + 1
    name = f"{n:03d}-v{man['version']}"
    dst = _p(rel, name)
    shutil.copytree(build_dir, dst)
    rows = gate(dst, man["version"])
    live = all(ok for _, ok in rows)
    if live:
        open(_p(area, "CURRENT"), "w").write(name + "\n")
        g = good(area) + [name]
        for old in g[:-KEEP]:
            shutil.rmtree(_p(rel, old), ignore_errors=True)
        open(_p(area, "GOOD"), "w").write("\n".join(g[-KEEP:]) + "\n")
    with open(_p(area, "deploy_log.jsonl"), "a") as f:
        f.write(json.dumps({"release": name, "live": live, "gate": rows, "at": time.strftime("%Y-%m-%d %H:%M:%S")}) + "\n")
    return live, name, rows


if __name__ == "__main__":
    sys.path.insert(0, ROOT)
    from tools.build import build
    out, ver, man = build()
    live, name, rows = deploy(out)
    for c, ok in rows:
        print(("OK   " if ok else "FAIL ") + c)
    print(f"deploy: {name} {'is LIVE' if live else 'stopped by the health gate'}; CURRENT = {current() or 'none'}")
    sys.exit(0 if live else 1)
