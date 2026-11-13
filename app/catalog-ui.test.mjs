import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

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
  const window = { addEventListener() {}, ANFLIX_SOURCE_ENGINE: { configured: () => 0 } };
  const ctx = {
    document, window,
    localStorage: { getItem: k => storage.get(k) ?? null, setItem: (k, v) => storage.set(k, v) },
    fetch: async url => ({ ok: true, json: async () => fetchJSON(String(url)) }),
    URL, URLSearchParams, AbortController, setTimeout, clearTimeout,
    console,
  };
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
