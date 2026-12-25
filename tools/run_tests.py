"""Test stage (Level 8 Deployer): every test of the repo in one command, the same here and in CI: the Java tests of the app
(12 v2.0 + 4 team + 6 integration + 4 perf from Level 10) and the Python tests of the pipeline itself (tests/test_deploy.py, from Day 12).
Usage: python tools/run_tests.py. Exit 1 when a test fails."""
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = True   # this repo's app is Java (app/*.java)
sys.path.insert(0, ROOT)
os.chdir(ROOT)
import shop11_data as V   # noqa: E402


def my_set():
    try:
        return int(open("my_set.txt").read().strip())
    except (OSError, ValueError):
        return 1


def run():
    """Returns (passed, total, lines)."""
    s = my_set()
    if JAVA:
        parts = [V.app(["tests/AppTestV2.java"], "AppTestV2", [s]), V.app(["tests/TeamTest.java"], "TeamTest", [s]),
                 V.app(["tests/IntegrationTest.java", "partner/PartnerApi.java"], "IntegrationTest", [s]), V.app(["tests/PerfTest.java"], "PerfTest", [s])]
    else:
        parts = [V.app("tests/app_test_v2.dart", [s]), V.app("tests/team_test.dart", [s]), V.app("tests/integration_test.dart", [s])]
    lines, passed, total = [], 0, 0
    for got, n in zip(parts, (12, 4, 6, 4)):
        kv = V.kv(got); lines += [l for l in got if l.startswith(("PASS", "FAIL"))]
        passed += int(kv.get("passed", 0)); total += int(kv.get("total", n))
    t = subprocess.run([sys.executable, "-m", "unittest", "discover", "-s", "tests", "-p", "test_*.py"], capture_output=True, text=True)
    o = t.stdout + t.stderr
    ran = int((re.search(r"Ran (\d+) test", o) or [0, 0])[1]); bad = sum(int(x) for x in re.findall(r"(?:failures|errors)=(\d+)", o))
    lines += [f"{'PASS' if not bad else 'FAIL'} pipeline tests (tests/test_deploy.py): {ran - bad} of {ran}"] if ran else []
    return passed + ran - bad, total + ran, lines


if __name__ == "__main__":
    p, t, lines = run()
    print("\n".join(lines))
    print(f"tests: {p} of {t} pass")
    sys.exit(0 if p == t and t > 0 else 1)
