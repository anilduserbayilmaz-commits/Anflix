import { exactWorkMatch, permittedOpenLicense } from "../source-engine.mjs";

/**
 * Experimental exact-match public-license provider.
 * NEVER put generic Archive search results in ANFLIX's film home feed.
 * Permission metadata alone is not a proof of upload rights.
 */
export function internetArchiveProvider({ fetchImpl = fetch, timeoutMs = 12000 } = {}) {
  async function json(url) {
    const abort = new AbortController();
    const timer = setTimeout(() => abort.abort(), timeoutMs);
    try {
      const r = await fetchImpl(url, { signal: abort.signal });
      if (!r.ok) throw new Error("archive_http_" + r.status);
      return await r.json();
    } finally { clearTimeout(timer); }
  }

  return {
    id: "internet-archive-exact",
    rightsMode: "open-license",
    async find(work) {
      const title = String(work.name || "").trim().replace(/["\\]/g, " ").slice(0, 90);
      const year = Number(work.year);
      if (!title || !Number.isInteger(year) || year < 1900) return [];
      const q = 'mediatype:movies AND title:"' + title + '" AND year:' + year;
      const p = new URLSearchParams({ q, rows: "12", output: "json" });
      for (const field of ["identifier", "title", "year", "licenseurl"]) p.append("fl[]", field);
      const search = await json("https://archive.org/advancedsearch.php?" + p.toString());
      const result = [];
      for (const entry of (search.response?.docs || []).slice(0, 6)) {
        const candidate = { title: entry.title, year: entry.year };
        if (!exactWorkMatch(work, candidate) || !permittedOpenLicense(entry.licenseurl)) continue;
        const id = String(entry.identifier || "");
        if (!/^[a-z0-9_.-]{2,180}$/i.test(id)) continue;
        const metadata = await json("https://archive.org/metadata/" + id);
        const lic = metadata.metadata?.licenseurl;
        if (!permittedOpenLicense(lic)) continue;
        const files = (metadata.files || [])
          .filter(f => /\.mp4$/i.test(f.name || "") && !/(sample|preview|trailer)/i.test(f.name || ""))
          .filter(f => Number(f.size) > 5_000_000)
          .sort((a, b) => Number(b.size || 0) - Number(a.size || 0));
        if (!files.length) continue;
        const path = files[0].name.split("/").map(encodeURIComponent).join("/");
        result.push({
          title: entry.title, year: entry.year,
          licenseUrl: lic,
          url: "https://archive.org/download/" + encodeURIComponent(id) + "/" + path
        });
      }
      return result;
    }
  };
}
