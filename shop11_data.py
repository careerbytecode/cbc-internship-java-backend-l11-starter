"""Practice shop of the Java Backend with Spring Boot + AI internship, Level 11 Guardian (CareerByteCode). Your app is
Java; this small Python helper (plain Python 3) writes your set's data, compiles and runs your Java with the JDK (--release 17,
so JDK 17 or newer works), and checks the output against the right answers. GitHub Codespaces has a JDK ready; on a
laptop install Temurin JDK 21 (free); in Colab run  !apt-get -qq install -y openjdk-17-jdk-headless  once.
Level 11 = your order check as v2.4 reviewed and hardened the way security teams do: a threat model, a fuzz test, the root fix,
injection checks, security headers, a wrong-key lockout, privacy for strangers and 8 security checks in CI; the fixes in Java."""
import base64, csv, hashlib, hmac, json, os, random, shutil, subprocess, sys

SHOPS = ["Anna Bakery", "Kumar Mobiles", "Green Leaf Cafe", "Sri Textiles", "Book Nook", "Fresh Mart", "Spark Electricals",
         "Glow Salon", "Fit Zone", "Paws Pet Store", "Toy Planet", "Sweet Spot", "Print Hub", "Cycle World", "Herbal Care",
         "Pizza Corner", "Shoe Box", "Craft Studio", "Tech Fix", "Flower Bay"]
CITIES = ["Chennai", "Madurai", "Bengaluru", "Coimbatore", "Pune", "Hyderabad", "Kochi", "Mumbai", "Delhi", "Jaipur",
          "Lucknow", "Kolkata", "Ahmedabad", "Mysuru", "Trichy", "Chandigarh", "Indore", "Goa", "Vizag", "Puducherry"]
PRODUCTS = ["cake", "bread", "cookie", "juice", "coffee", "sandwich", "muffin", "tea"]
STATUSES = ["NEW", "PAID", "SHIPPED", "DELIVERED", "CANCELLED"]
NAMES = ["Asha", "Ravi", "Meena", "Arun", "Divya", "Karthik", "Priya", "Vikram", "Lakshmi", "Suresh"]


def shop(s):
    s = max(1, min(20, int(s)))
    return {"set": s, "biz": SHOPS[s - 1], "city": CITIES[s - 1], "kind": "shop whose orders API now has logins and real traffic"}


def prices(s):
    r = random.Random(6600 + int(s)); return {p: r.randint(2, 40) * 10 for p in PRODUCTS}


def orders(s):
    """150 orders: id, customer, product, qty, price (whole rupees each), status, day (1 to 30 of December 2026)."""
    r = random.Random(7700 + int(s)); P = prices(s); out = []
    for k in range(1, 151):
        p = r.choice(PRODUCTS)
        out.append({"id": 1000 + k, "customer": r.choice(NAMES), "product": p, "qty": r.randint(1, 6), "price": P[p],
                    "status": r.choice(STATUSES), "day": r.randint(1, 30)})
    return out


def stock(s):
    """Units in stock per product (the stock service answers this)."""
    r = random.Random(7800 + int(s)); return {p: r.choice([0, 3, 8, 15, 40]) for p in PRODUCTS}


def users(s):
    """Who can log in: name, password, role (ADMIN sees everything, CUSTOMER only their own orders)."""
    r = random.Random(7900 + int(s))
    out = [{"name": "admin", "password": f"admin-{int(s):02d}", "role": "ADMIN"}]
    out += [{"name": n, "password": f"{n.lower()}-{r.randint(100, 999)}", "role": "CUSTOMER"} for n in NAMES[:4]]
    return out


def jwt_secret(s):
    """The JWT signing secret. In real life it lives in an environment variable (JWT_SECRET), never in the code."""
    r = random.Random(8000 + int(s)); return "jwt-" + "".join(r.choice("abcdefghjkmnpqrstuvwxyz23456789") for _ in range(24))


def total(o):
    return 0 if o["status"] == "CANCELLED" else o["qty"] * o["price"]


def write_data(s):
    os.makedirs("data", exist_ok=True)
    with open("data/orders.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(["id", "customer", "product", "qty", "price", "status", "day"])
        for o in orders(s):
            w.writerow([o[k] for k in ("id", "customer", "product", "qty", "price", "status", "day")])
    with open("data/stock.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(["product", "units"]); w.writerows(sorted(stock(s).items()))
    with open("data/users.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f); w.writerow(["name", "password", "role"]); w.writerows([[u["name"], u["password"], u["role"]] for u in users(s)])
    return "data/orders.csv"


def jwt(s, sub, role, exp):
    """The JWT the right code makes (HS256), to compare with yours."""
    b = lambda d: base64.urlsafe_b64encode(json.dumps(d, separators=(",", ":")).encode()).rstrip(b"=").decode()
    head = b({"alg": "HS256", "typ": "JWT"}) + "." + b({"sub": sub, "role": role, "exp": exp})
    sig = base64.urlsafe_b64encode(hmac.new(jwt_secret(s).encode(), head.encode(), hashlib.sha256).digest()).rstrip(b"=").decode()
    return head + "." + sig


def java(sources, main, args=(), timeout=180, env_extra=None):
    """Compile the .java files into build/ and run the main class. Returns its output lines. Stops with the compiler's
    message when the code does not compile, so you see exactly which line to fix."""
    if not shutil.which("javac"):
        sys.exit("No JDK found: install JDK 17+ (see the top of shop5_data.py), then run again.")
    os.makedirs("build", exist_ok=True)
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None); env.update(env_extra or {})
    c = subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-d", "build"] + list(sources), capture_output=True, text=True, env=env)
    if c.returncode != 0:
        print(c.stderr.strip()); sys.exit("Fix the Java compile error above, then run again.")
    p = subprocess.run(["java", "-cp", "build", main] + [str(a) for a in args], capture_output=True, text=True, timeout=timeout, env=env)
    if p.returncode != 0:
        print(p.stdout.strip()); print("\n".join(l for l in p.stderr.splitlines() if not l.startswith("Picked up")))
        sys.exit(f"Java stopped with an error (exit {p.returncode}).")
    return p.stdout.splitlines()


def kv(lines):
    """Lines like  key=value  from your Java output, as a dict."""
    return dict(l.split("=", 1) for l in lines if "=" in l and not l.startswith(" "))


def check(got, want):
    """Print each answer next to the right one. Returns how many match."""
    ok = 0
    for k, v in want.items():
        g = got.get(k); good = g == str(v); ok += good
        print(f"  {'OK  ' if good else 'FIX '} {k} = {g}" + ("" if good else f"   (want {v})"))
    return ok


def javac(sources):
    """Compile only (into build/). Used when the program is a server that keeps running."""
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None)
    c = subprocess.run(["javac", "--release", "17", "-encoding", "UTF-8", "-d", "build"] + list(sources), capture_output=True, text=True, env=env)
    if c.returncode != 0:
        print(c.stderr.strip()); sys.exit("Fix the Java compile error above, then run again.")


def serve(s, main="ShopApi"):
    """Start the API (already compiled) on a free port with JWT_SECRET set. Returns (process, base_url). Stop it with p.terminate()."""
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None); env["JWT_SECRET"] = jwt_secret(s)
    p = subprocess.Popen(["java", "-cp", "build", main, "0"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, env=env)
    line = p.stdout.readline().strip()
    if "port" not in line:
        p.terminate(); sys.exit("The API did not start: " + line)
    return p, "http://127.0.0.1:" + line.split()[-1]


def http(method, url, body=None, headers=None):
    """One HTTP call. Returns (status, text, headers) and never raises on 4xx/5xx."""
    import urllib.request, urllib.error
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method, headers=dict(headers or {}, **({"Content-Type": "application/json"} if data else {})))
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, r.read().decode(), dict(r.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode(), dict(e.headers)


# ----- Level 3 Maker helpers: your app is the Java files in app/, every day compiles all of them -----
def app(day_files, main, args=(), env_extra=None, timeout=180):
    """Compile every app/*.java plus this day's files and run the day's main class. Returns its output lines."""
    import glob
    write_data(_set_of(args))
    return java(sorted(glob.glob("app/*.java")) + list(day_files), main, args, timeout=timeout, env_extra=env_extra)


def _set_of(args):
    return int(args[0]) if args else 1


def start_app(s, key, port="0"):
    """Compile app/*.java and start the real server (Serve) with PORT and APP_KEY set, like a free host does.
    Returns (process, base_url). Stop it with p.terminate()."""
    import glob
    write_data(s); javac(sorted(glob.glob("app/*.java")))
    env = dict(os.environ); env.pop("JAVA_TOOL_OPTIONS", None); env.pop("_JAVA_OPTIONS", None); env.update(PORT=str(port), APP_KEY=key)
    p = subprocess.Popen(["java", "-cp", "build", "Serve"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, env=env)
    line = p.stdout.readline().strip()
    if "port" not in line:
        p.terminate(); sys.exit("The app did not start: " + line)
    return p, "http://127.0.0.1:" + line.split()[-1]


def app_key(s):
    """Your practice API key. On a real host it lives only in the APP_KEY environment variable."""
    r = random.Random(9100 + int(s)); return "key-" + "".join(r.choice("abcdefghjkmnpqrstuvwxyz23456789") for _ in range(20))


def raw_http(method, url, data=b"", headers=None):
    """One HTTP call with a raw body (bytes). Returns (status, text). Never raises on 4xx/5xx."""
    import urllib.request, urllib.error
    req = urllib.request.Request(url, data=data if method != "GET" else None, method=method, headers=dict(headers or {}))
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, r.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()
