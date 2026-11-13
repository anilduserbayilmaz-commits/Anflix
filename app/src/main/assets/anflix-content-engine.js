/**
 * ANFLIX in-app content provider contract.
 *
 * A provider offers catalog(), optional search(query), and resolve({type,id,episodeId}).
 * Only register a source with an independently checked right to display and play its media.
 * The bundled catalogue is not a third-party website wrapper: its video files are fetched
 * directly by ANFLIX's Media3 player. No HTML scraping, DRM bypass or hidden source switching.
 */
(function (root) {
  'use strict';
  const registered = [];
  function secureHttps(value) {
    try {
      const u = new URL(String(value || ''));
      return u.protocol === 'https:' && !u.username && !u.password ? u.href : null;
    } catch (_) { return null; }
  }
  function safeId(value) {
    return typeof value === 'string' && /^[a-zA-Z0-9][a-zA-Z0-9:_-]{1,159}$/.test(value);
  }
  function normalize(query) {
    return String(query || '').normalize('NFKD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
  }
  function catalog() {
    const seen = new Set(), items = [];
    for (const p of registered) {
      let entries;
      try { entries = p.catalog(); } catch (_) { continue; }
      if (!Array.isArray(entries)) continue;
      for (const m of entries) {
        if (!m || !safeId(m.id) || seen.has(m.id) || !['movie','series'].includes(m.type)) continue;
        seen.add(m.id);
        items.push({ ...m, providerId:p.id });
      }
    }
    return items;
  }
  function get(id) {
    return catalog().find(m => m.id === id) || null;
  }
  function owns(id) { return !!get(id); }
  function search(query) {
    const term=normalize(query);
    if (!term) return catalog();
    return catalog().filter(m=>normalize(m.name).includes(term) ||
      (Array.isArray(m.genres) && m.genres.some(g=>normalize(g).includes(term))));
  }
  function register(provider) {
    if (!provider || provider.approved !== true || !safeId(provider.id) ||
      typeof provider.catalog !== 'function' || typeof provider.resolve !== 'function' ||
      registered.some(p=>p.id===provider.id)) return false;
    registered.push(provider);
    return true;
  }
  async function resolve(type, id, episodeId) {
    const m=get(id);
    if (!m || m.type!==type) return {status:'not_found',streams:[]};
    const p=registered.find(v=>v.id===m.providerId);
    if (!p) return {status:'not_found',streams:[]};
    let result;
    try { result=await p.resolve({type,id,episodeId:episodeId||null,media:m}); }
    catch (_) { return {status:'provider_error',streams:[]}; }
    const streams=[], seen=new Set();
    for (const source of Array.isArray(result?.streams)?result.streams:[]) {
      const url=secureHttps(source?.url);
      if (!url || seen.has(url) || streams.length>=6 || source?.rightsCleared!==true) continue;
      seen.add(url);
      streams.push({url,name:String(source.name||'Video').slice(0,120),
        provider:String(source.provider||p.id).slice(0,80),verification:'rights-cleared-source'});
    }
    if (!streams.length) return {status:'not_found',streams:[]};
    const selection=result?.selection;
    return {status:'ok',streams,selection:selection&&safeId(selection.id)?selection:m};
  }
  const CAMINANDES = {
    id:'open:caminandes',type:'series',name:'Caminandes (Açık Lisans)',
    year:'2013–2016',releaseInfo:'2013–2016',
    description:"Blender Studio'nun üç kısa animasyon bölümü. Koro adlı lamanın maceraları. Özgün jenerikler ve lisans atıfları korunur.",
    symbol:'🦙',genres:['Animasyon','Komedi'],rights:'CC BY / CC BY-SA',
    videos:[
      {id:'open:caminandes:1',season:1,episode:1,title:'Llama Drama',released:'2013-01-01',
       url:'https://archive.org/download/Caminandes1LlamaDrama/01_llama_drama_1080p.mp4',license:'CC BY 3.0'},
      {id:'open:caminandes:2',season:1,episode:2,title:'Gran Dillama',released:'2013-11-22',
       url:'https://archive.org/download/Caminandes2GranDillama/02_gran_dillama_1080p.mp4',license:'CC BY-SA 3.0'},
      {id:'open:caminandes:3',season:1,episode:3,title:'Llamigos',released:'2016-01-29',
       url:'https://archive.org/download/CaminandesLlamigos/Caminandes_%20Llamigos-1080p.mp4',license:'CC BY 3.0'}
    ]
  };
  register({
    id:'blender-caminandes',approved:true,
    catalog:()=>[CAMINANDES],
    async resolve({type,id,episodeId}) {
      if (type!=='series'||id!==CAMINANDES.id) return {streams:[]};
      const e=CAMINANDES.videos.find(v=>v.id===(episodeId||CAMINANDES.videos[0].id));
      if (!e) return {streams:[]};
      return {
        selection:{...CAMINANDES,id:e.id,name:CAMINANDES.name+' · '+e.episode+'. '+e.title},
        streams:[{url:e.url,name:e.title+' · '+e.license,provider:'Internet Archive / Blender Studio',rightsCleared:true}]
      };
    }
  });
  root.ANFLIX_CONTENT_ENGINE=Object.freeze({catalog,get,owns,search,register,resolve,configured:()=>registered.length});
})(window);
