import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const providerScript = readFileSync(new URL('./src/main/assets/anflix-content-engine.js', import.meta.url), 'utf8');
const html = readFileSync(new URL('./src/main/assets/index.html', import.meta.url), 'utf8');
const script = html.match(/<script>([\s\S]*?)<\/script>/)?.[1];
assert.ok(script, 'App inline script must exist');

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
function boot(fetchJSON, cache = null) {
  const storage = new Map();
  if (cache) storage.set('ANFLIX_v122_catalog', JSON.stringify(cache));
  const nodes = new Map();
  function node(id) {
    if (!nodes.has(id)) nodes.set(id, {
      innerHTML: '', textContent: '', value: '', style: {},
      classList: { add() {}, remove() {}, toggle() {}, contains() { return false; } },
      querySelectorAll() { return []; },
      addEventListener() {},
    });
    return nodes.get(id);
  }
  const document = { getElementById: node, querySelectorAll: () => [] };
  const window = { addEventListener() {}, ANFLIX_SOURCE_ENGINE: { configured: () => 0 }, ANFLIX_NATIVE: { openPlayer() {} } };
  const ctx = {
    document, window,
    localStorage: { getItem: k => storage.get(k) ?? null, setItem: (k, v) => storage.set(k, v) },
    fetch: async url => ({ ok: true, json: async () => fetchJSON(String(url)) }),
    URL, URLSearchParams, AbortController, setTimeout, clearTimeout,
    console,
  };
  vm.runInNewContext(providerScript, ctx, { timeout: 1000 });
  vm.runInNewContext(script, ctx, { timeout: 1000 });
  return { window, nodes, storage };
}

test('cached catalog stays visible when both catalog services fail', async () => {
  const year = String(new Date().getFullYear());
  const cache = { movies: [{ id: 'tt0000001', name: 'Saved Film', releaseInfo: year, type: 'movie' }], series: [] };
  const app = boot(async () => { throw Error('Network offline'); }, cache);
  await sleep(90);
  assert.equal(app.window.anflixDebug.state.status, 'cached');
  assert.equal(app.window.anflixDebug.state.movies[0].name, 'Saved Film');
  assert.match(app.nodes.get('main').innerHTML, /Saved Film/);
});

test('search keeps movie results if series search fails', async () => {
  const year = String(new Date().getFullYear());
  const app = boot(async url => {
    if (url.includes('/top/search=') && url.includes('/series/')) throw Error('Series endpoint unavailable');
    if (url.includes('/top/search=')) return { metas: [{ id: 'tt0000002', name: 'Batman Test Movie', releaseInfo: year }] };
    if (url.includes('/year/')) return { metas: [{ id: 'tt0000003', name: 'Catalog Entry', releaseInfo: year }] };
    return { metas: [] };
  });
  await sleep(90);
  assert.equal(app.window.anflixDebug.state.status, 'ready');
  const state = app.window.anflixDebug.state;
  state.page = 'search';
  await app.window.anflixDebug.loadCatalog();
  app.nodes.get('searchInput').oninput({ currentTarget: { value: 'Batman' } });
  await sleep(480);
  assert.equal(state.searchList.length, 1);
  assert.equal(state.searchList[0].name, 'Batman Test Movie');
});

test('Cinemeta rating and description appear in ANFLIX without a separate IMDb request', async () => {
  const year = String(new Date().getFullYear());
  const app = boot(async url => {
    if (url.includes('/year/')) return { metas: [{ id: 'tt1234567', name: 'Örnek Film', releaseInfo: year, imdbRating: '8.6', description: 'Örnek film konusu' }] };
    return { metas: [] };
  });
  await sleep(90);
  const html = app.nodes.get('main').innerHTML;
  assert.match(html, /poster-rating/);
  assert.match(html, /8\.6/);
  assert.equal(app.window.anflixDebug.state.movies[0].description, 'Örnek film konusu');
});

test('No invented rating if Cinemeta does not supply a valid number', async () => {
  const year = String(new Date().getFullYear());
  const app = boot(async url => {
    if (url.includes('/year/')) return { metas: [{ id: 'tt9999000', name: 'Puansız Film', releaseInfo: year, imdbRating: null }] };
    return { metas: [] };
  });
  await sleep(90);
  assert.doesNotMatch(app.nodes.get('main').innerHTML, /poster-rating"/);
});

test('licensed three-part series has real per-episode HTTPS links and is visible on home', async () => {
  const app = boot(async () => ({metas:[]}));
  await sleep(80);
  const html = app.nodes.get('main').innerHTML;
  assert.match(html, /Caminandes/);
  const series=app.window.anflixDebug.state.items.get('open:caminandes');
  assert.equal(series.videos.length,3);
  assert.deepEqual(Array.from(series.videos.map(e=>e.episode)),[1,2,3]);
  assert.ok(series.videos.every(e=>e.url.startsWith('https://archive.org/download/')));
});

test('licensed series episode resolves directly through ANFLIX player', async () => {
  const app = boot(async () => ({metas:[]}));
  await sleep(80);
  const debug=app.window.anflixDebug;
  await debug.openDetail('open:caminandes');
  assert.match(app.nodes.get('detailDialog').innerHTML, /Llamigos/);
  assert.doesNotMatch(app.nodes.get('detailDialog').innerHTML, /Video kaynağı henüz yok/);
  await debug.resolveStreams(debug.state.items.get('open:caminandes'),'open:caminandes:2');
  assert.equal(debug.state.playerItem.id,'open:caminandes:2');
  assert.ok(debug.state.streams[0].url.includes('/Caminandes2GranDillama/'));
});

test('local licensed show catalog is integrated into search and can resume by episode', async () => {
  const app=boot(async()=>({metas:[]}));
  await sleep(80);
  const debug=app.window.anflixDebug;
  assert.equal(debug.CONTENT.configured(),1);
  assert.equal(debug.CONTENT.search('caminandes')[0].id,'open:caminandes');
  assert.match(app.nodes.get('main').innerHTML,/Uygulama içinden izlenebilir diziler/);
  debug.state.progress['open:caminandes:2']=97;
  debug.state.page='home';
  await debug.loadCatalog();
  assert.match(app.nodes.get('main').innerHTML,/İzlemeye devam et/);
  await debug.openDetail('open:caminandes');
  assert.match(app.nodes.get('detailDialog').innerHTML,/Devam: 1 dk/);
});

test('new provider resolver delegates to registered rights-cleared source', async () => {
  const app=boot(async()=>({metas:[]}));
  await sleep(80);
  const debug=app.window.anflixDebug;
  await debug.openDetail('open:caminandes');
  await debug.resolveStreams(debug.state.items.get('open:caminandes'),'open:caminandes:3');
  assert.equal(debug.state.playerItem.id,'open:caminandes:3');
  assert.ok(debug.state.streams[0].url.includes('CaminandesLlamigos'));
});

test('device-picked local media is shown inside ANFLIX and playable without a web provider', async()=>{
 const app=boot(async()=>({metas:[]}));
 await sleep(100);
 const id='local:11111111-2222-4333-8444-555555555555';
 app.window.anflixLocalLibrarySync([{id,name:'Dizim S01E01.mp4'}]);
 const st=app.window.anflixDebug.state;
 assert.equal(st.localVideos.length,1);
 assert.equal(st.items.get(id).name,'Dizim S01E01.mp4');
 assert.match(app.nodes.get('main').innerHTML,/Dizim S01E01.mp4/);
 await app.window.anflixDebug.openDetail(id);
 assert.match(app.nodes.get('detailDialog').innerHTML,/Cihazdan oynat/);
 assert.doesNotMatch(app.nodes.get('detailDialog').innerHTML,/Video kaynağı henüz yok/);
});

test('Android file picker is callable from ANFLIX while native bridge handles the SAF grant',async()=>{
 const app=boot(async()=>({metas:[]}));
 await sleep(80);
 let called=0;
 app.window.ANFLIX_NATIVE.pickLocalVideo=()=>{called+=1};
 app.window.anflixDebug.pickLocalVideo();
 assert.equal(called,1);
});

test('FilmMakinesi is a real ANFLIX in-app source entry, not a fake metadata stream', async()=>{
 const app=boot(async()=>({metas:[]}));
 await sleep(100);
 assert.match(app.nodes.get('main').innerHTML,/openFilm/);
 assert.match(app.nodes.get('main').innerHTML,/FilmMakinesi/);
 assert.match(html,/data-page="sites"/);
 assert.match(html,/FilmMakinesi'nde ara/);
});

test('FilmMakinesi source launches separate Android browser via native bridge',async()=>{
 const app=boot(async()=>({metas:[]}));
 await sleep(100);
 const launched=[];
 app.window.ANFLIX_NATIVE.openFilmMakinesi=section=>launched.push(section);
 app.window.anflixDebug.openFilmMakinesi('series');
 app.window.anflixDebug.openFilmMakinesi('movies');
 assert.deepEqual(launched,['series','movies']);
});

test('Windows host receives FilmMakinesi route through WebView2 messaging', async()=>{
 const app=boot(async()=>({metas:[]}));
 await sleep(90);
 const messages=[];
 delete app.window.ANFLIX_NATIVE.openFilmMakinesi;
 app.window.chrome={webview:{postMessage:x=>messages.push(x)}};
 app.window.anflixDebug.openFilmMakinesi('series');
 app.window.anflixDebug.openFilmMakinesi('movies');
 assert.deepEqual(messages,['ANFLIX_FILMMAKINESI:series','ANFLIX_FILMMAKINESI:movies']);
});

test('Dizilla native WebView is offered on ANFLIX home and sites page', async () => {
  const app = boot(async () => ({ metas: [] }));
  await sleep(100);
  assert.match(app.nodes.get('main').innerHTML,/openDizilla/);
  assert.match(app.nodes.get('main').innerHTML,/Dizilla/);
  assert.match(html,/data-page="sites"/);
  app.window.anflixDebug.state.page='sites';
  await app.window.anflixDebug.loadCatalog();
  assert.match(app.nodes.get('main').innerHTML,/Dizilla · Dizi izle/);
  assert.match(app.nodes.get('main').innerHTML,/FilmMakinesi/);
});
test('Dizilla launches only via ANFLIX native Android bridge without leaving the app', async () => {
  const app=boot(async()=>({metas:[]}));
  await sleep(90);
  const called=[];
  app.window.ANFLIX_NATIVE.openDizilla=()=>called.push('dizilla');
  app.window.anflixDebug.openDizilla();
  assert.deepEqual(called,['dizilla']);
});
test('Dizilla launches via Windows WebView2 message when Android bridge is absent', async () => {
  const app=boot(async()=>({metas:[]}));
  await sleep(90);
  const msg=[];
  app.window.chrome={webview:{postMessage:s=>msg.push(s)}};
  app.window.anflixDebug.openDizilla();
  assert.deepEqual(msg,['ANFLIX_DIZILLA:home']);
});
test('Dizilla remains a website route, not a fabricated video provider', async () => {
  const app=boot(async()=>({metas:[]}));
  await sleep(90);
  assert.equal(app.window.anflixDebug.CONTENT.owns('dizilla.la'),false);
  assert.equal(app.window.anflixDebug.CONTENT.configured(),1);
});
