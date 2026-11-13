/**
 * ANFLIX shared source resolver (prototype).
 * Used independently of the Android/Windows UI until playback is proven.
 * 'reachable' means only that a server responded with media-like bytes,
 * NOT that the whole movie plays or is properly licensed.
 */
export function normalizeTitle(value) {
  return String(value ?? "").normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "").toLowerCase()
    .replace(/[^a-z0-9]+/g, " ").trim();
}

export function permittedOpenLicense(value) {
  if (!value) return false;
  try {
    const u = new URL(String(value));
    const host = u.hostname.toLowerCase();
    if (!["creativecommons.org", "www.creativecommons.org"].includes(host)) return false;
    const p = u.pathname.toLowerCase();
    return /^\/licenses\/(by(?:-sa|-nc(?:-sa)?)?)\/\d/.test(p) ||
      /^\/publicdomain\/(zero|mark)\/\d/.test(p);
  } catch { return false; }
}

export function exactWorkMatch(work, candidate) {
  if (!work || !candidate) return false;
  const id = String(work.imdbId || work.id || "");
  const candidateId = String(candidate.imdbId || "");
  if (id.startsWith("tt") && candidateId && candidateId !== id) return false;
  if (id.startsWith("tt") && candidateId === id) return true;
  const nameA = normalizeTitle(work.name || work.title);
  const nameB = normalizeTitle(candidate.title || candidate.name);
  const y1 = Number(work.year), y2 = Number(candidate.year);
  return !!nameA && nameA === nameB && y1 >= 1900 && y1 === y2;
}

function sourceHttps(value) {
  try {
    const url = new URL(value);
    return url.protocol === "https:" && !url.username && !url.password ? url.href : null;
  } catch { return null; }
}

const VIDEO_MIMES = [
  "video/mp4", "video/webm", "video/quicktime",
  "application/vnd.apple.mpegurl", "application/x-mpegurl",
  "application/dash+xml"
];

export async function probeMedia(url, { fetchImpl = fetch, timeoutMs = 9000 } = {}) {
  const safe = sourceHttps(url);
  if (!safe) return { status: "invalid_url" };
  const abort = new AbortController();
  const timer = setTimeout(() => abort.abort(), timeoutMs);
  try {
    const response = await fetchImpl(safe, {
      method: "GET", headers: { Range: "bytes=0-4095" },
      redirect: "follow", signal: abort.signal
    });
    const type = (response.headers.get("content-type") || "").split(";")[0].toLowerCase().trim();
    const finalUrl = sourceHttps(response.url || safe);
    if (!response.ok || !finalUrl) return { status: "http_error", httpStatus: response.status };
    if (!VIDEO_MIMES.includes(type)) return { status: "not_media", httpStatus: response.status, type };
    // A positive HTTP response and content type do not prove playable video.
    // Do not stream/download the file as part of this preflight.
    if (response.body && typeof response.body.cancel === "function")
      await response.body.cancel().catch(() => {});
    return { status: "http_reachable", httpStatus: response.status, type, url: finalUrl };
  } catch (error) {
    return { status: "network_error", error: error?.name || "fetch_failed" };
  } finally { clearTimeout(timer); }
}

export function createSourceEngine(providers, { fetchImpl = fetch } = {}) {
  if (!Array.isArray(providers)) throw new TypeError("providers must be an array");
  return {
    async check(work) {
      if (!work?.name || !Number(work.year)) return { status: "invalid_work", candidates: [] };
      const settled = await Promise.allSettled(providers.map(provider => provider.find(work)));
      const seen = new Set();
      const candidates = [];
      for (let i = 0; i < settled.length; i++) {
        const result = settled[i];
        const provider = providers[i];
        if (result.status !== "fulfilled" || !Array.isArray(result.value)) continue;
        if (provider.rightsMode !== "open-license") continue; // no untrusted hosting bypass
        for (const candidate of result.value) {
          if (!exactWorkMatch(work, candidate)) continue;
          if (!permittedOpenLicense(candidate.licenseUrl)) continue;
          if (candidate.isTrailer || candidate.isSample) continue;
          const url = sourceHttps(candidate.url);
          if (!url || seen.has(url)) continue;
          seen.add(url);
          const probe = await probeMedia(url, { fetchImpl });
          candidates.push({
            provider: provider.id, url, title: candidate.title,
            status: probe.status, licenseUrl: candidate.licenseUrl,
            contentType: probe.type || null,
            devicePlayed: false
          });
        }
      }
      return {
        // Never claim device playability from an HTTP probe alone.
        status: candidates.some(c => c.status === "http_reachable")
          ? "found_unverified" : "unavailable",
        candidates
      };
    }
  };
}
