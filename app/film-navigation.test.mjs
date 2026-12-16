import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';

// Static integration checks only. Device checks are described in README.
const source = readFileSync(new URL('./src/main/java/app/anflix/mobile/FilmMakinesiActivity.java', import.meta.url), 'utf8');
const film = source.slice(source.indexOf('private void openFilmTab()'), source.indexOf('private void showTab('));

test('Film launches the pinned browser tab without replacing the active WebView', () => {
  assert.match(source, /tabButtons\[FILM\] = button\("FilmMakinesi", this::openFilmTab\)/);
  assert.match(film, /tab\.launchUrl\(this, Uri\.parse\(START_URLS\[FILM\]\)\)/);
  assert.doesNotMatch(film, /createBrowser\(|\.loadUrl\(|\bactive\s*=|\bfinish\(/);
  assert.match(source, /if \(first == FILM\) \{[^}]*showTab\(DIZILLA\);\s*if \(state == null\) openFilmTab\(\);/);
});

test('Both controls target the existing ANFLIX activity and reject mutable extras', () => {
  for (const token of ['new Intent(this, FilmMakinesiActivity.class)', 'FLAG_ACTIVITY_CLEAR_TOP',
      'FLAG_ACTIVITY_SINGLE_TOP', 'FLAG_IMMUTABLE', '.setUrlBarHidingEnabled(false)',
      '.setActionButton(returnIcon(), label, back, false)', '.addMenuItem(label, back)']) {
    assert.ok(film.includes(token), token);
  }
});

test('A missing browser offers a retry and sports retain their own navigation', () => {
  assert.match(film, /ActivityNotFoundException[\s\S]*retryFilm = true/);
  assert.match(source, /if \(retryFilm\) openFilmTab\(\);/);
  for (const tab of ['LIVEBALL','SPORTPLUS']) assert.ok(source.includes('() -> openGeckoSports(' + tab + ')'));
});
