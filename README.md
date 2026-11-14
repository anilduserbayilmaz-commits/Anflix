# ANFLIX

Android-first movie/TV catalogue, in-app Media3 player, and a user-requested internal browser for FilmMakinesi. The embedded website is clearly identified as a website rather than represented as a licensed native stream provider.

## Current Android track

- **v1.3.4 RC13 Android / v1.3.3 RC12 Windows**: provider-based catalogue, title search, season/episode selection, exact stream resolution, progress tracking and continue-watching rows.
- Bundled licensed content provider: **Caminandes**, three Blender Studio short animation episodes with direct HTTPS media links hosted by Internet Archive. A previous RC6 build passed automated Android 35 emulator playback checks for episode 1. RC9 needs separate emulator playback verification; a signed APK build alone is insufficient.
- Cinemeta supplies metadata, posters, descriptions and ratings for popular films/series, **not video streams**. A title in the metadata catalogue is not a promise of available playback.
- **Personal video library:** Android uses the system's Storage Access Framework picker for the user's own videos; approved document URIs are retained locally for replay in Media3. Windows has an in-app file picker using the web video renderer. No video file is uploaded to a backend by this feature.
- No TMDb key, sign-in or viewer-entered provider URL required.

## Source architecture

The bundled `app/src/main/assets/anflix-content-engine.js` adds an explicit content-source contract with `catalog()`, `search(query)`, `get(id)`, and `resolve(type,id,episodeId)`. Developer-managed providers must be approved, identify the exact work/episode, provide permitted HTTPS stream URLs, and attach rights-cleared metadata. The internal player opens the resolved file; it does **not** open external movie websites.

The independent Stremio addon adapter in `stremio-sources.js` remains available. Its registry at `provider-registry.js` is deliberately empty while suitable licensed providers have not been validated.

**Dizilla, FilmMakinesi, LiveBall Süper Lig, and SportPlus Futbol** are four independently retained **primary ANFLIX tabs** on Android and Windows. ANFLIX still opens directly into Dizilla, without the legacy catalog homepage. LiveBall opens its verified Turkish Super League competition page (`https://liveball.sx/league/tr-superleague`); SportPlus opens its verified live football schedule (`https://tur.sportplus.tv/football/`) because an exclusive Turkish Süper Lig league index URL could not be confirmed. The persistent ANFLIX toolbar provides back, reload and exit; switching tabs preserves each site's navigation URL and history. On Android RC13, at most two heavy WebViews remain live; an older tab may reload its saved page when revisited, reducing multi-tab freezes. Full-screen video temporarily hides chrome and restores it on exit. Android accounts for status/navigation insets, so controls do not overlap the system bar. The old catalog remains in source code but is no longer the startup screen. Dizilla's entry is exactly `https://dizilla.la/` with no invented category paths. This is the original remote website, not a scraped feed, mirrored catalogue, or claim of independent playing permissions. The other user-suggested domains (DiziBox, DiziYou, DiziBox İzle, HDFilmDiziİzle) remain candidates, not native stream integrations. A WebView that opens a site's own page does not demonstrate that any film/episode successfully plays. Their commercial video permissions, authorized API access and in-app streaming have not been established. The app does not bypass DRM, access controls, or source protections, and does not pretend website links are native playback.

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
