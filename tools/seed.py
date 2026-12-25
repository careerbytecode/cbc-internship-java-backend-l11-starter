"""Seed practice data (Level 10 Optimizer): your own server answers 50 valid inputs of your set, then data/perf/answers.jsonl
gets N answers (those 50, round and round), so speed is measured on a realistic amount of data, never on your real one.
Usage: python tools/seed.py [N]"""
import json
import os
import shutil
import sys
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
import v2kit as K   # noqa: E402
from tools.perfkit import PERF   # noqa: E402


def seed(folder=PERF, n=3000):
    """Fresh practice data with n answers. Returns (n, labels)."""
    os.environ["RATE_PER_MINUTE"] = "1000000"   # 50 answers in a few seconds: no rate limit while seeding
    try:
        p, base, key = K.start(50, "seed")
        K.stop(p)
    finally:
        os.environ.pop("RATE_PER_MINUTE", None)
    rows = [json.loads(l) for l in open(os.path.join(ROOT, "data", "seed", "answers.jsonl"), encoding="utf-8") if l.strip()]
    shutil.rmtree(os.path.join(ROOT, "data", "seed"), ignore_errors=True)
    assert len(rows) == 50, f"the app saved {len(rows)} of 50 answers"
    os.makedirs(folder, exist_ok=True)
    t0 = int(time.time() * 1000) - n * 1000
    with open(os.path.join(folder, "answers.jsonl"), "w", encoding="utf-8") as f:
        for i in range(n):
            r = dict(rows[i % 50]); r["id"] = i + 1; r["at"] = t0 + i * 1000
            f.write(json.dumps(r, separators=(",", ":")) + "\n")
    return n, sorted({r["label"] for r in rows})


if __name__ == "__main__":
    n, labels = seed(n=int(sys.argv[1]) if len(sys.argv) > 1 else 3000)
    print(f"seeded {n} answers in data/perf/answers.jsonl, labels: {', '.join(labels)}")
