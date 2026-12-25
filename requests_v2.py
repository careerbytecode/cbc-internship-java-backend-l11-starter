"""The 6 feature requests for v2.0 live in Requests.java. Run all: python requests_v2.py   One: python requests_v2.py F3
(exit code 0 = accepted). DONE = the feature works as the customer asked, TODO = not yet."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # so Python finds v2kit.py next to this file
from v2kit import run_requests

if __name__ == "__main__":
    code, lines = run_requests(sys.argv[1:])
    print("\n".join(lines))
    sys.exit(code)
