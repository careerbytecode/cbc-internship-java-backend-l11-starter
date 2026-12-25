"""Level 9 Pro: 4 tests for the portfolio site (generator, escaping, audit, sitemap). They run your plain Java (JDK only, no libraries) generator
and audit through tools/sitekit.py. CareerByteCode Team."""
import json
import os
import shutil
import sys
import tempfile
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
from tools.sitekit import audit, build, releases   # noqa: E402


class TestSite(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def test_one_case_study_per_release(self):
        pages = build(out=os.path.join(self.tmp, "d"))
        self.assertEqual(len([p for p in pages if p.startswith("projects/")]), len(releases()))

    def test_every_page_passes_the_audit(self):
        build(out=os.path.join(self.tmp, "d"))
        res = audit(os.path.join(self.tmp, "d"))
        self.assertTrue(res and all(ok for rows in res.values() for _, ok in rows), res)

    def test_text_is_escaped(self):
        root = os.path.join(self.tmp, "r"); os.makedirs(os.path.join(root, "site"))
        shutil.copy(os.path.join(ROOT, "CHANGELOG.md"), root)
        P = json.load(open(os.path.join(ROOT, "site", "portfolio.json"), encoding="utf-8")); P["name"] = "<script>x</script> & 'me'"
        json.dump(P, open(os.path.join(root, "site", "portfolio.json"), "w"))
        build(root=root, out=os.path.join(root, "docs"))
        t = open(os.path.join(root, "docs", "index.html"), encoding="utf-8").read()
        self.assertNotIn("<script>x", t); self.assertIn("&lt;script&gt;x&lt;/script&gt; &amp; &#x27;me&#x27;", t)

    def test_sitemap_lists_pages_but_not_404(self):
        build(out=os.path.join(self.tmp, "d"))
        s = open(os.path.join(self.tmp, "d", "sitemap.xml")).read()
        self.assertIn("about.html", s); self.assertNotIn("404", s)


if __name__ == "__main__":
    unittest.main()
