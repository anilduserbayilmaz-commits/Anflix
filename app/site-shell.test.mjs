import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const activity = readFileSync(new URL('./src/main/java/app/anflix/mobile/FilmMakinesiActivity.java', import.meta.url),'utf8');
const manifest = readFileSync(new URL('./src/main/AndroidManifest.xml', import.meta.url),'utf8');

test('ANFLIX launcher is the four-tab website shell instead of the unused catalog', () => {
  assert.match(manifest, /<activity android:name="\.SportsGeckoActivity" android:exported="true"[\s\S]*?android\.intent\.action\.MAIN/);
  assert.match(manifest, /<activity android:name="\.MainActivity"[^>]*\/>/);
  assert.equal((manifest.match(/android\.intent\.action\.MAIN/g) || []).length, 1);
});

test('All four sites retain independent WebViews on tab switches', () => {
  assert.match(activity, /private final WebView\[\] sites = new WebView\[TITLES\.length\]/);
  assert.match(activity, /tabButtons\[DIZILLA\]/);
  assert.match(activity, /tabButtons\[FILM\]/);
  assert.match(activity, /tabButtons\[LIVEBALL\]/);
  assert.match(activity, /tabButtons\[SPORTPLUS\]/);
  assert.match(activity, /WebView page = createBrowser\(index, true\)/);
  assert.match(activity, /sites\[active\]\.setVisibility\(View\.GONE\)/);
  assert.match(activity, /Log\.i\("ANFLIXTabs", "ACTIVE "/);
});

test('Android status bar insets and exits are first-class controls', () => {
  assert.match(activity, /WindowInsets\.Type\.statusBars\(\) \| WindowInsets\.Type\.navigationBars\(\)/);
  assert.match(activity, /"✕", this::finish/);
  assert.match(activity, /this::back/);
  assert.match(activity, /this::reload/);
  assert.match(activity, /root\.requestApplyInsets\(\)/);
});

test('Remote website WebViews never get a native JavascriptInterface', () => {
  assert.doesNotMatch(activity, /addJavascriptInterface/);
  assert.match(activity, /setAllowFileAccess\(false\)/);
  assert.match(activity, /setMixedContentMode\(WebSettings\.MIXED_CONTENT_NEVER_ALLOW\)/);
  assert.match(activity, /"https"\.equalsIgnoreCase\(url\.getScheme\(\)\)/);
});

test('SportPlus football schedule and LiveBall Süper Lig have distinct verified entry URLs', () => {
  assert.match(activity, /https:\/\/liveball\.sx\/league\/tr-superleague/);
  assert.match(activity, /https:\/\/tur\.sportplus\.tv\/football\//);
  assert.match(activity, /ANFLIXLiveBallWeb/);
  assert.match(activity, /ANFLIXSportPlusWeb/);
  assert.match(activity, /first = Math\.max\(0, Math\.min\(sites\.length - 1,/);
});

test('High-memory remote sports sites are capped to prevent tab-switch ANRs', () => {
  assert.match(activity, /MAX_LIVE_WEBVIEWS = 2/);
  assert.match(activity, /limitWebViews\(index\)/);
  assert.match(activity, /savedPages\[victim\] = state/);
  assert.match(activity, /old\.destroy\(\)/);
  assert.match(activity, /site\.restoreState\(saved\)/);
});

test('TLS errors are always blocked but broken subresources never obscure a playing episode', () => {
 assert.match(activity, /handler\.cancel\(\)/);
 assert.doesNotMatch(activity, /handler\.proceed\(\)/);
 assert.match(activity, /isMainDocumentSslFailure\(view, problem\)/);
 assert.match(activity, /failed\.equals\(view\.getUrl\(\)\)/);
 assert.match(activity, /SSL_BLOCKED host=/);
});
test('Sports tab offers browser-powered fallback without redirecting arbitrary ad hosts', () => {
 assert.match(activity, /sportBrowserRow\.setVisibility\(index >= LIVEBALL \? View\.VISIBLE : View\.GONE\)/);
 assert.match(activity, /this::openSportsInBrowser/);
 assert.match(activity, /CustomTabsIntent\.Builder\(\)/);
 assert.match(activity, /tab\.launchUrl\(this, uri\)/);
 assert.match(activity, /allowedHost/);
 assert.match(activity, /Uri\.parse\(START_URLS\[active\]\)/);
 assert.match(activity, /setMixedContentMode\(WebSettings\.MIXED_CONTENT_NEVER_ALLOW\)/);
});

test('Ad blocking is a user switchable local preference that leaves video streams running', () => {
  assert.match(activity, /getSharedPreferences\("ANFLIX_PRIVACY", MODE_PRIVATE\)/);
  assert.match(activity, /getBoolean\("adblock_enabled", true\)/);
  assert.match(activity, /private volatile boolean adBlockEnabled = true/);
  assert.match(activity, /this::toggleAdBlock/);
  assert.match(activity, /putBoolean\("adblock_enabled", adBlockEnabled\)/);
  assert.match(activity, /shouldInterceptRequest\(WebView view, WebResourceRequest req\)/);
  assert.match(activity, /req\.isForMainFrame\(\)/);
  assert.match(activity, /AdBlocker\.shouldBlock\(uri\.getHost\(\), uri\.getPath\(\), false\)/);
  assert.match(activity, /new ByteArrayInputStream\(new byte\[0\]\)/);
  assert.match(activity, /privacyBar\.setVisibility\(View\.GONE\)/);
  assert.match(activity, /privacyBar\.setVisibility\(View\.VISIBLE\)/);
});

test('SportPlus has a genuine in-app compatibility mode and does not require external Chrome', () => {
 assert.match(activity, /settings\.setUserAgentString\(chromeCompatibleAgent/);
 assert.match(activity, /sportCompatibility = getSharedPreferences/);
 assert.match(activity, /this::openGeckoSports/);
 assert.match(activity, /view\.reload\(\)/);
 assert.match(activity, /"🦊 Dahili futbol oynatıcı"/);
 assert.match(activity, /settings\.setMediaPlaybackRequiresUserGesture\(false\)/);
});
test('Ad filtering now targets SportPlus first-party ads without interrupting player scripts', () => {
 assert.match(activity, /getAssets\(\)\.open\("anflix-cosmetic-filter\.js"\)/);
 assert.match(activity, /applyCosmeticFilter\(view, url, index\)/);
 assert.match(activity, /index >= LIVEBALL && !AdBlocker\.isGamblingAdHost/);
 assert.match(activity, /if \(index >= LIVEBALL && isMediaResource/);
 assert.match(activity, /__anflixCosmetic\.stop\(\)/);
});

test('Alternative sports player uses embedded GeckoView, not a Chrome Custom Tab',()=>{
 const file=readFileSync(new URL('./src/main/java/app/anflix/mobile/SportsGeckoActivity.java',import.meta.url),'utf8');
 const ext=JSON.parse(readFileSync(new URL('./src/main/assets/anflix-sports-extension/manifest.json',import.meta.url),'utf8'));
 assert.match(file,/new GeckoSession\(\)/);
 assert.match(file,/new GeckoView\(this\)/);
 assert.match(file,/gecko\.setSession\(session\)/);
 assert.match(file,/ensureBuiltIn\(EXTENSION, EXT_ID\)/);
 assert.match(file,/session\.loadUri\(HOMES\[index\]\)/);
 assert.match(file,/\{"dizilla", "film", "liveball", "sportplus"\}/);
 assert.match(file,/sessions\[index\] = createSession\(index\)/);
 assert.match(file,/onLoadRequest[\s\S]*?isAllowedUrl\(KEYS\[index\], request\.uri\)/);
 assert.match(file,/isAllowedUrl/);
 assert.match(manifest,/\.SportsGeckoActivity/);
 assert.equal(ext.browser_specific_settings.gecko.id,'anflix-sports@anflix.local');
 assert.equal(ext.content_scripts[0].all_frames,true);
 assert.equal(ext.content_scripts[0].run_at,'document_start');
 assert.ok(ext.permissions.includes('webRequestBlocking'));
});
