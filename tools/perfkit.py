"""Perf kit (Level 10 Optimizer): starts your real server on a copy of the practice data and calls it over HTTP, the way a
load-testing tool (k6, Locust) does. Your app stays Java; this file only measures it from the outside.
GET /metrics shows rows_parsed: how many stored rows your app read and parsed since it started."""
import gzip as _gz
import json
import os
import shutil
import subprocess
import sys
import urllib.error
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
import v2kit as K   # noqa: E402
import shop11_data as V   # noqa: E402

JAVA = True
PERF = os.path.join(ROOT, "data", "perf")   # the practice data (tools/seed.py makes it)


def _env(**kw):
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None); env.update(kw)
    return env


def ensure(data=PERF):
    """Seed the practice data first when it is missing (a fresh copy of the repo has none)."""
    if not os.path.exists(os.path.join(data, "answers.jsonl")):
        from tools.seed import seed
        seed(data)


def start(name="run", data=PERF):
    """Your server on a fresh copy of the practice data in data/<name> (no rate limit for measuring).
    Returns (process, base_url, key). Stop it with stop(process)."""
    os.chdir(ROOT)
    ensure(data)
    dst = os.path.join(ROOT, "data", name)
    shutil.rmtree(dst, ignore_errors=True); os.makedirs(dst)
    shutil.copyfile(os.path.join(data, "answers.jsonl"), os.path.join(dst, "answers.jsonl"))
    key = V.app_key(K.my_set())
    env = _env(PORT="0", APP_KEY=key, DATA_DIR=os.path.join("data", name), RATE_PER_MINUTE="1000000")
    if JAVA:
        K.build()
        cmd = ["java", "-cp", "build", "Serve"]
    else:
        V.write_data(K.my_set())
        cmd = [shutil.which("dart") or "dart", "--disable-analytics", "run", "bin/serve.dart"]
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, env=env)
    line = p.stdout.readline().strip()
    while line and "port" not in line and p.poll() is None:
        line = p.stdout.readline().strip()
    if "port" not in line:
        p.terminate(); sys.exit("The app did not start: " + line)
    return p, "http://127.0.0.1:" + line.split()[-1], key


def stop(p):
    K.stop(p)


def get(base, path, key=None, gz=False, method="GET", body=None):
    """One HTTP call. Returns (status, body bytes as sent, headers). gz=True asks for gzip."""
    h = {"Accept-Encoding": "gzip" if gz else "identity"}
    if key:
        h["X-API-Key"] = key
    data = None
    if body is not None:
        data = json.dumps(body).encode(); h["Content-Type"] = "application/json"
    req = urllib.request.Request(base + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.read(), {k.lower(): v for k, v in r.headers.items()}
    except urllib.error.HTTPError as e:
        return e.code, e.read(), {k.lower(): v for k, v in e.headers.items()}


def text(b, headers):
    return (_gz.decompress(b) if headers.get("content-encoding") == "gzip" else b).decode("utf-8")


def parsed(base):
    return int(json.loads(get(base, "/metrics")[1])["rows_parsed"])


def rows_read(base, path, key=None):
    """(rows the app parsed for one call, the answer as JSON)."""
    a = parsed(base); st, b, h = get(base, path, key)
    return parsed(base) - a, json.loads(text(b, h))


def label(data=PERF):
    """The label of the oldest practice answer (search by label uses it)."""
    with open(os.path.join(data, "answers.jsonl"), encoding="utf-8") as f:
        return json.loads(f.readline())["label"]
