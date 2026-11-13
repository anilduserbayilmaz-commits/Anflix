# ANFLIX

Android and Windows personal media discovery/player experiment.

## Current build status
- Current Android development track: V1.2.3 RC2 (Cinemeta metadata, cached offline catalog, local favourites/progress, player shell). No TMDb API key or account is required. This is a build candidate until Android test evidence is confirmed.
- Experimental Stremio manifest + stream adapter is now **wired into the detail screen** on main, but no rights-cleared current-film streaming provider is enabled yet. No new APK is labelled a working film streaming app.
- User-entered website, video and addon URLs are not required or shown.
- When there is no provider, film details disable the play button instead of promising a video that does not exist.
- Source engine is shared through the Android bundled JS and Windows WebView2 assets. 

## TMDb decision (2026-11-13)
- The separate OpenStream native prototype relied on a rejected TMDb `DEMO_KEY` and failed its catalog emulator smoke test. This experiment is **paused**, not the active ANFLIX product path.
- The active Android app uses Cinemeta for movie/TV metadata and stores the latest successful catalog on the device. Searches tolerate one of the movie/series endpoints failing.
- Selecting a title triggers automatic source resolution where a verified developer-managed provider exists; no provider is currently configured for recent commercial films.

## Testing
- `node --test engine/*.test.mjs` verifies matching, URL filtering and Stremio response handling with mock servers.
- GitHub Actions compiles Android and Windows artifacts; compilation and unit tests are **not device playback evidence**.
- Commercial streaming rights, playback availability and continuous on-device playback have not been verified.

## References
- Stremio HTTP add-on protocol: https://stremio.github.io/stremio-addon-sdk/protocol.html
- Source adapter: `app/src/main/assets/stremio-sources.js`
- Developer-managed registry: `app/src/main/assets/provider-registry.js`
- Existing independent exact-match/probe prototype: `engine/source-engine.mjs`
- License/access concerns: `docs/SOURCE_ENGINE_INVESTIGATION_2026-11-13.md`
