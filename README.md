# ANFLIX

Android and Windows personal media discovery/player experiment.

## Current build status
- Current released Android build: V1.2.2 RC1 (catalog and playback shell only, not verified for new commercial movies).
- Experimental Stremio manifest + stream adapter is now **wired into the detail screen** on main, but no rights-cleared current-film streaming provider is enabled yet. No new APK is labelled a working film streaming app.
- User-entered website, video and addon URLs are not required or shown.
- When there is no provider, film details disable the play button instead of promising a video that does not exist.
- Source engine is shared through the Android bundled JS and Windows WebView2 assets. 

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
