"""Tools for v2.0 (plain Python 3; your app stays Java): run the acceptance checks (Requests.java), start your real
server (Serve) on a free port with fresh data, and call it over HTTP like a user. Needs a JDK 17+ (see shop11_data.py)."""
import glob, json, os, shutil, subprocess, sys, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, ROOT)
import shop11_data as V


def my_set():
    try:
        return int(open(os.path.join(ROOT, "my_set.txt")).read().strip())
    except (OSError, ValueError):
        return 1


def _env():
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    return env


def build(extra=()):
    """Write your set's data and compile app/*.java (+ extra files) into build/."""
    os.chdir(ROOT)
    V.write_data(my_set())
    V.javac(sorted(glob.glob("app/*.java")) + list(extra))


def run_requests(ids=()):
    """Run the 6 acceptance checks (or some). Returns (exit code, output lines)."""
    build(["Requests.java"])
    r = subprocess.run(["java", "-cp", "build", "Requests", str(my_set())] + list(ids), capture_output=True, text=True, timeout=180, env=_env())
    return r.returncode, r.stdout.splitlines()


def accepted(rid):
    return run_requests([rid])[0] == 0


def requests():
    """The 6 requests as (id, what the customer asked, feature file)."""
    out = []
    for line in run_requests(["--list"])[1]:
        rid, f, said = line.split(" | ", 2)
        out.append((rid, said, f))
    return out


def good(n, start=0):
    """n valid inputs of your set (product, qty, stock)."""
    s = my_set()
    return [{"product": V.PRODUCTS[(3 * k + s) % len(V.PRODUCTS)], "qty": 1 + (k + s) % 6, "stock": (7 * k + 3 * s) % 41} for k in range(start, start + n)]


def start(n=0, name="day", key=None):
    """Compile and start the real server (Serve) on a free port with fresh data in data/<name>, then save n answers
    through POST /api/predict. Returns (process, base_url, key). Stop it with stop(process)."""
    build()
    shutil.rmtree(os.path.join(ROOT, "data", name), ignore_errors=True)
    key = key or V.app_key(my_set())
    env = dict(_env(), PORT="0", APP_KEY=key, DATA_DIR=os.path.join("data", name))
    p = subprocess.Popen(["java", "-cp", "build", "Serve"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, env=env)
    line = p.stdout.readline().strip()
    if "port" not in line:
        p.terminate(); sys.exit("The app did not start: " + line)
    base = "http://127.0.0.1:" + line.split()[-1]
    for x in good(n):
        call(base, "POST", "/api/predict", x, key)
    return p, base, key


def stop(p):
    p.terminate()
    try:
        p.wait(timeout=10)
    except subprocess.TimeoutExpired:
        p.kill()


def call(base, method, path, body=None, key=None):
    """One HTTP call. body: a dict or list (sent as JSON) or text. Returns (status, text); never raises on 4xx/5xx."""
    data = None if body is None else (body.encode() if isinstance(body, str) else json.dumps(body).encode())
    h = {"Content-Type": "application/json"} if data is not None else {}
    if key:
        h["X-API-Key"] = key
    req = urllib.request.Request(base + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, r.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()
