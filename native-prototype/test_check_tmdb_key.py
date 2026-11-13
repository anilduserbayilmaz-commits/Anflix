#!/usr/bin/env python3
"""Tests for ANFLIX Native build credential gating. Never uses real credentials."""
import importlib.util
from pathlib import Path
import urllib.error
import unittest

path = Path(__file__).with_name("check-tmdb-key.py")
spec = importlib.util.spec_from_file_location("anflix_tmdb_preflight", path)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class Response:
    status = 200
    def __init__(self, data):
        self.data = data

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False

    def read(self, *args):
        import json
        return json.dumps(self.data).encode("utf-8")


class VerifyTmdbKeyTests(unittest.TestCase):
    def test_missing_key_fails_without_network(self):
        calls = []
        success, summary = module.verify("", lambda *_args, **_kwargs: calls.append(1))
        self.assertFalse(success)
        self.assertIn("missing", summary)
        self.assertEqual(calls, [])

    def test_placeholder_fails_without_network(self):
        for value in ("DEMO_KEY", "  demo_key ", "YOUR_API_KEY", "PLACEHOLDER"):
            success, _ = module.verify(value, lambda *_a, **_k: self.fail("no calls expected"))
            self.assertFalse(success)

    def test_http_401_does_not_pass(self):
        def bad(request, timeout):
            raise urllib.error.HTTPError(request.full_url, 401, "Unauthorized", {}, None)
        success, summary = module.verify("test-secret", bad)
        self.assertFalse(success)
        self.assertIn("HTTP 401", summary)
        self.assertNotIn("test-secret", summary)

    def test_empty_catalog_fails(self):
        success, summary = module.verify("test-secret", lambda *_a, **_k: Response({"results": []}))
        self.assertFalse(success)
        self.assertIn("empty", summary)

    def test_good_metadata_endpoints_pass(self):
        requested = []
        def good(request, timeout):
            requested.append(request.full_url)
            return Response({"id": 550} if "/movie/550?" in request.full_url else {"results": [{"id": 550}]})
        success, summary = module.verify("test-secret", good)
        self.assertTrue(success)
        self.assertIn("passed", summary)
        self.assertEqual(len(requested), 3)

if __name__ == "__main__":
    unittest.main()
