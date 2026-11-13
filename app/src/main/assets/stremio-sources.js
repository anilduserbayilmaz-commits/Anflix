(function(root) {
  "use strict";
  // Stremio manifest + /stream/{type}/{id}.json adapter.
  // Metadata and public links alone do NOT establish copyright permission.
  const cache = new Map();
  const MAX_PROVIDERS = 6, MAX_STREAMS_PER_PROVIDER = 8;
  function secureUrl(raw) {
    try {
      const u = new URL(String(raw || ""));
      return u.protocol === "https:" && !u.username && !u.password ? u.href : null;
    } catch (_) { return null; }
  }
  function validId(value) {
    return /^[A-Za-z0-9:_-]{2,240}$/.test(String(value || ""));
  }
  function manifestIsStreamProvider(m, type, id) {
    if (!m || typeof m !== "object" || !m.id || !Array.isArray(m.resources)) return false;
    if (Array.isArray(m.types) && !m.types.includes(type)) return false;
    for (const r of m.resources) {
      if (r === "stream") return true;
      if (!r || r.name !== "stream") continue;
      if (Array.isArray(r.types) && !r.types.includes(type)) continue;
      if (Array.isArray(r.idPrefixes) && !r.idPrefixes.some(p => id.startsWith(p))) continue;
      return true;
    }
    return false;
  }
  async function getJson(url, timeoutMs=10000) {
    const ac = new AbortController();
    const timer = setTimeout(() => ac.abort(), timeoutMs);
    try {
      const response = await fetch(url, {headers: {Accept: "application/json"}, signal: ac.signal});
      if (!response.ok) throw new Error("HTTP " + response.status);
      const data = await response.json();
      if (!data || typeof data !== "object") throw new Error("Invalid JSON document");
      return data;
    } finally { clearTimeout(timer); }
  }
  function manifestBase(raw) {
    const value = secureUrl(raw);
    if (!value) return null;
    const u = new URL(value);
    if (!u.pathname.endsWith("/manifest.json")) return null;
    // Preserve path prefixes; strip only the filename.
    return u.origin + u.pathname.slice(0,-("/manifest.json".length));
  }
  async function loadManifest(entry) {
    const url=secureUrl(entry.manifestUrl);
    if (!manifestBase(url)) throw new Error("Invalid addon manifest URL");
    if (cache.has(url)) return cache.get(url);
    const result=await getJson(url);
    cache.set(url,result);
    return result;
  }
  async function requestProvider(entry, type, id) {
    const manifest=await loadManifest(entry);
    if (!manifestIsStreamProvider(manifest,type,id)) return [];
    const base=manifestBase(entry.manifestUrl);
    const path=base+"/stream/"+encodeURIComponent(type)+"/"+encodeURIComponent(id)+".json";
    const json=await getJson(path);
    const streams=Array.isArray(json.streams)?json.streams:[];
    return streams.slice(0,MAX_STREAMS_PER_PROVIDER).flatMap(s => {
      // Reject torrent hashes, player-specific identifiers, DRM/external links,
      // non-HTTPS redirects and any stream without a direct HTTPS url.
      const u=secureUrl(s && s.url);
      if (!u || s.infoHash || s.ytId || s.externalUrl) return [];
      return [{
        url:u,
        name:String(s.name || s.title || entry.id || manifest.name || "Video kaynağı").slice(0,120),
        provider:String(entry.id || manifest.id).slice(0,80),
        verification:"unverified"
      }];
    });
  }
  async function resolve(type, id) {
    const allowed=(type==="movie"||type==="series") && validId(id);
    if (!allowed) return {status:"invalid_request", streams:[], checked:0, failures:0};
    const config=Array.isArray(root.ANFLIX_PROVIDER_REGISTRY)
      ?root.ANFLIX_PROVIDER_REGISTRY.filter(p=>p&&secureUrl(p.manifestUrl)&&manifestBase(p.manifestUrl)).slice(0,MAX_PROVIDERS):[];
    if (!config.length) return {status:"not_configured",streams:[],checked:0,failures:0};
    const results=await Promise.allSettled(config.map(p=>requestProvider(p,type,id)));
    let failures=0;
    const streams=[];
    const unique=new Set();
    for(const result of results){
      if(result.status!=="fulfilled"){failures++;continue;}
      for(const row of result.value){
        if(unique.has(row.url))continue;
        unique.add(row.url);
        streams.push(row);
      }
    }
    return {
      status:streams.length?"found_unverified":failures===results.length?"provider_error":"not_found",
      streams,checked:config.length,failures
    };
  }
  root.ANFLIX_SOURCE_ENGINE={resolve,configured:()=>Array.isArray(root.ANFLIX_PROVIDER_REGISTRY)?root.ANFLIX_PROVIDER_REGISTRY.length:0};
})(window);
