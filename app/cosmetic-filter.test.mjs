import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import { readFileSync } from 'node:fs';

const filter = readFileSync(new URL('./src/main/assets/anflix-cosmetic-filter.js', import.meta.url),'utf8');

function node(tag, text = '', className = '', href = '') {
  const attrs = href ? { href } : {};
  const props = {};
  const obj = {
    nodeType: 1, tagName: tag.toUpperCase(), className, textContent: text,
    dataset: {}, children: [], parentElement: null,
    getAttribute: x => attrs[x] ?? null,
    matches: x => x.toLowerCase() === tag.toLowerCase(),
    querySelector: () => null,
    style: {
      getPropertyValue: key => props[key]?.value ?? '',
      getPropertyPriority: key => props[key]?.priority ?? '',
      setProperty(key, value, priority = '') { props[key] = { value, priority }; },
      removeProperty(key) { delete props[key]; },
      get display() { return props.display?.value ?? ''; }
    }
  };
  return obj;
}
function run(host = 'tur.sportplus.tv') {
  const root = node('html');
  const body = node('body');
  const ad = node('div','Stake Casino · Sports betting, Poker, Games', 'sponsor-banner');
  const adLink = node('a','Stake Casino · Sports betting', '', 'https://stake.com/');
  const other = node('div','Thailand U23 - Singapore U23');
  const player = node('div','68’ Thailand U23', 'video-player');
  player.querySelector = () => node('video');
  ad.children.push(adLink);
  adLink.parentElement = ad;
  ad.parentElement = body;
  other.parentElement = body;
  player.parentElement = body;
  body.children.push(ad, other, player);
  const all = [adLink, ad, other, player];
  const document = {
    body, documentElement: root,
    querySelectorAll(selector) {
      if (selector === 'a[href], [data-href]') return [adLink];
      if (selector.includes("[class*='advert']")) return [ad];
      if (selector === 'a, div, section') return all;
      return [];
    }
  };
  const window = {};
  class Observer {
    observe() {}
    disconnect() {}
  }
  vm.runInNewContext(filter, {
    location: { hostname: host, href: 'https://' + host + '/football/match/' },
    window, document, URL, MutationObserver: Observer,
    setTimeout() {}
  });
  return { ad, other, player, adLink, window };
}
test('Stake banner disappears while football match and media player stay visible', () => {
  const { ad, other, player } = run();
  assert.equal(ad.style.display,'none');
  assert.equal(other.style.display,'');
  assert.equal(player.style.display,'');
});
test('Turning off ANFLIX cosmetic filter restores original banner layout', () => {
  const { ad, window } = run();
  assert.equal(ad.dataset.anflixAdHidden,'yes');
  window.__anflixCosmetic.stop();
  assert.equal(ad.style.display,'');
  assert.equal(ad.dataset.anflixAdHidden,undefined);
});
test('No cosmetic injection on unrelated sites such as Dizilla', () => {
  const { ad, window } = run('dizilla.la');
  assert.equal(ad.style.display,'');
  assert.equal(window.__anflixCosmetic,undefined);
});
test('Cosmetic filtering is idempotent for SPA updates', () => {
  const { ad, window } = run();
  window.__anflixCosmetic.scan();
  window.__anflixCosmetic.scan();
  assert.equal(ad.style.display,'none');
  window.__anflixCosmetic.stop();
  assert.equal(ad.style.display,'');
});
