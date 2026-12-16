# ANFLIX

## Android 1.4.0 RC19 — return navigation

FilmMakinesi opens in a browser Custom Tab. The red back arrow and the “ANFLIX’e dön” menu item target the existing app screen. Browser support varies. If controls are missing, use Android Back or switch to ANFLIX in Recents. Cookies and filtering in this tab belong to the browser. Sports tabs still open GeckoView.

Smoke test on Android: scroll Dizilla, open FilmMakinesi, navigate a few pages and tap the red arrow. Check the previous scroll position, then repeat with the menu and browser close action. Rotate while the tab is open. Returning must not launch another tab. Check retry offline and verify both sports tabs still launch.

Android-first movie/TV catalogue, in-app Media3 player, and a user-requested internal browser for FilmMakinesi. The embedded website is clearly identified as a website rather than represented as a licensed native stream provider.

## Current Android track

- **v1.3.7 RC16 Android / v1.3.3 RC12 Windows**: provider-based catalogue, title search, season/episode selection, exact stream resolution, progress tracking and continue-watching rows.
- Bundled licensed content provider: **Caminandes**, three Blender Studio short animation episodes with direct HTTPS media links hosted by Internet Archive. A previous RC6 build passed automated Android 35 emulator playback checks for episode 1. RC9 needs separate emulator playback verification; a signed APK build alone is insufficient.
- Cinemeta supplies metadata, posters, descriptions and ratings for popular films/series, **not video streams**. A title in the metadata catalogue is not a promise of available playback.
- **Personal video library:** Android uses the system's Storage Access Framework picker for the user's own videos; approved document URIs are retained locally for replay in Media3. Windows has an in-app file picker using the web video renderer. No video file is uploaded to a backend by this feature.
- No TMDb key, sign-in or viewer-entered provider URL required.

## Source architecture

The bundled `app/src/main/assets/anflix-content-engine.js` adds an explicit content-source contract with `catalog()`, `search(query)`, `get(id)`, and `resolve(type,id,episodeId)`. Developer-managed providers must be approved, identify the exact work/episode, provide permitted HTTPS stream URLs, and attach rights-cleared metadata. The internal player opens the resolved file; it does **not** open external movie websites.

The independent Stremio addon adapter in `stremio-sources.js` remains available. Its registry at `provider-registry.js` is deliberately empty while suitable licensed providers have not been validated.

**Dizilla, FilmMakinesi, LiveBall Süper Lig, and SportPlus Futbol** are four **primary ANFLIX tabs** on Android and Windows. ANFLIX still opens directly into Dizilla, without the legacy catalog homepage. LiveBall opens its verified Turkish Super League competition page (`https://liveball.sx/league/tr-superleague`); SportPlus opens its verified live football schedule (`https://tur.sportplus.tv/football/`) because an exclusive Turkish Süper Lig league index URL could not be confirmed. The WebView toolbar provides back, reload and exit. Custom Tabs and GeckoView manage their own navigation. On Android RC14, at most two heavy WebViews remain live; an older tab may reload its saved page when revisited, reducing multi-tab freezes. Full-screen video temporarily hides chrome and restores it on exit. Android accounts for status/navigation insets, so controls do not overlap the system bar. The old catalog remains in source code but is no longer the startup screen. Dizilla's entry is exactly `https://dizilla.la/` with no invented category paths. This is the original remote website, not a scraped feed, mirrored catalogue, or claim of independent playing permissions. The other user-suggested domains (DiziBox, DiziYou, DiziBox İzle, HDFilmDiziİzle) remain candidates, not native stream integrations. A WebView that opens a site's own page does not demonstrate that any film/episode successfully plays. Their commercial video permissions, authorized API access and in-app streaming have not been established. The app does not bypass DRM, access controls, or source protections, and does not pretend website links are native playback.

## Validation

- `node --test app/*.test.mjs` — catalog cache, metadata, source matching, episode selection, rights gate and HTTPS filters.
- `node --test engine/*.test.mjs` — independent exact-title/stream verification prototype.
- GitHub Actions `android-debug.yml` — builds a versioned APK and verifies signing.
- `anflix-licensed-episode-smoke.yml` — runs the APK on Android emulator and requires Media3 readiness, playing state and advancing playback timestamp.
- `anflix-local-file-smoke.yml` — checks SAF file selection and real playback using a locally generated MP4; its result is reported independently from the APK build.

- `anflix-filmmakinesi-webview-smoke.yml` checks the in-app FilmMakinesi Android activity and page navigation; the website might deny access or restrict its player.\n- `anflix-dizilla-webview-smoke.yml` verifies the in-app Dizilla page in Android WebView, its HTTPS navigation and return to ANFLIX. Passing this test does **not** prove video playback rights or actual video playback.

**Passing a build is not the same as passing playback.** Open licensed samples cannot be presented as evidence of streaming rights or function for recent copyrighted TV series.

## Project note

Future extensions should add sources through documented, permitted interfaces and reuse the same ANFLIX home/search/detail/playback UI. The paused TMDb-dependent native prototype is not the active development path.


## Sports website tabs (RC12/RC13)

LiveBall and SportPlus are displayed in separate **website WebViews**, each with its own page history. This update does not extract live streams, evade paywalls, change site permissions, filter SportPlus's whole football schedule to only Turkish league games, or certify that any individual Turkish league match plays. Remote video access depends on the source and region. Site pop-ups are disabled; embedded page ads may still be visible.

## Android RC14: video/player troubleshooting

- **Dizilla SSL message:** Android WebView reports certificate failures for embedded page resources as well as for the main document. ANFLIX now **always cancels** the invalid-certificate request; it only shows a full-width blocking error for the main document, never for a third-party image/ad/iframe while the episode is already playing. This fixes the misleading overlay without ignoring TLS errors.
- **LiveBall & SportPlus:** the two sports tabs show a **🌐 Tarayıcı oynatıcısı** button above the site. If the site works in Chrome but not Android WebView (different video codecs/player APIs, cookies or popup handling), tap it to reopen the current verified site URL in Android browser-powered Custom Tabs. Close it to return to ANFLIX. This is an **optional in-app browsing fallback**, not extraction into the ANFLIX native player; individual live matches still require testing on the phone.
- Custom Tabs uses `androidx.browser:browser:1.10.0`. The fallback accepts only the original `liveball.sx` or `sportplus.tv` hosts and subdomains for its URL, and otherwise opens that site's pinned HTTPS starting page. SSL errors are never bypassed.

## Android RC15: local ad blocking

- An always-visible `🛡 Reklam engelleme: AÇIK/KAPALI` switch is now built into the native ANFLIX four-tab WebView shell. The setting defaults to on, can be switched off instantly, and is saved only in local Android SharedPreferences.
- A conservative offline ad-host list filters **third-party ad/advertising requests** in `WebViewClient.shouldInterceptRequest` and known ad-host navigations. No paid blocking service, subscription, API key, or remote list requests are required. The site pages, HLS/DASH segments, MP4s, subtitles and non-ad CDN hosts are explicitly preserved.
- Filtering is best-effort: first-party ads, inline page promotions, Javascript `blob:` resources, and newly appearing advertising domains may remain. If a video's playback is affected, turn the switch **KAPALI**; changing the setting does not force a currently playing video to reload.
- **Chrome Custom Tabs uses the browser app's own network stack**. ANFLIX WebView filtering does not extend into the SportPlus/LiveBall `Tarayıcı oynatıcısı` fallback; browser-side ad blocking is governed by the browser and its settings. Native Windows WebView2 filtering is not part of RC15.
- Java-only `AdBlockerSelfTest` verifies domain boundaries, publisher hosts and allowed video resources during the GitHub Android build.

## Android RC16: SportPlus in-app player + first-party betting banners

RC15 only filtered a small set of third-party ad hostnames; screenshots from the phone showed first-party **Stake / 1win** gambling cards remained visible next to the match player. In RC16:

- `anflix-cosmetic-filter.js` is injected into SportPlus/LiveBall top-level pages after load, watches for newly inserted sponsor cards, and hides identified first-party betting ads. It avoids `<video>`, `<iframe>`, audio, canvas and player containers, and turning ad blocking off restores hidden cards.
- In the two sports WebViews, request filtering no longer blocks generic third-party ad/script domains that might also provide the player. Known gambling ad domains are still blocked, with video segments always exempted.
- The sports toolbar now leads with **▶ Dahili uyum: AÇIK/KAPALI**, a toggle for an alternative Chrome-style User-Agent inside the **existing ANFLIX WebView**, rather than suggesting that an external Chrome tab is the in-app player. Changing it reloads the current page; the original **↗ Tarayıcı** fallback remains optional if a site uses capabilities that cannot be provided by Android WebView.
- No SSL checks are bypassed, no DRM/paywall bypass or stream extraction is performed, and the external browser fallback cannot be filtered by ANFLIX. Unit tests validate ad-card cleanup and known ad-host/video exemptions; live SportPlus/LiveBall player compatibility must still be verified on a real device. Passing the APK build alone does not prove it.
