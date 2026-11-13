#!/usr/bin/env python3
"""Fail closed when ANFLIX Native has no working TMDB credentials.

The source APK depends on TMDB integer movie/TV IDs and consumes multiple
TMDB endpoints. A successful Gradle build is NOT evidence that metadata
queries work. Never print the key or upstream response body.
"""
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request


def verify(api_key, opener=urllib.request.urlopen):
    if not api_key or not api_key.strip() or api_key.strip().upper() in {
        "DEMO_KEY", "YOUR_API_KEY", "TEST", "PLACEHOLDER"
    }:
        return False, "TMDB_API_KEY is missing or a placeholder; native catalog would return HTTP 401"

    checks = (
        ("trending/all/week", {"page": "1"}),
        ("search/movie", {"query": "Batman", "page": "1"}),
        ("movie/550", {}),
    )
    for endpoint, params in checks:
        q = urllib.parse.urlencode({**params, "api_key": api_key.strip(), "include_adult": "false"})
        req = urllib.request.Request("https://api.themoviedb.org/3/" + endpoint + "?" + q,
                                     headers={"Accept": "application/json", "User-Agent": "ANFLIX-Preview-Preflight/0.2"})
        try:
            with opener(req, timeout=14) as resp:
                if resp.status != 200:
                    return False, f"{endpoint}: HTTP {resp.status}"
                data = json.load(resp)
                if not isinstance(data, dict) or (endpoint != "movie/550" and not data.get("results")):
                    return False, f"{endpoint}: empty or invalid result"
                if endpoint == "movie/550" and not data.get("id"):
                    return False, f"{endpoint}: missing movie ID"
        except urllib.error.HTTPError as exc:
            return False, f"{endpoint}: HTTP {exc.code} (key rejected or rate-limited)"
        except (TimeoutError, urllib.error.URLError, ValueError) as exc:
            return False, f"{endpoint}: network or response error ({type(exc).__name__})"
    return True, "TMDB metadata preflight passed: trending, search and details returned usable data"


if __name__ == "__main__":
    ok, summary = verify(os.getenv("TMDB_API_KEY", ""))
    print(("PASS: " if ok else "FAIL: ") + summary)
    sys.exit(0 if ok else 1)
