# ANFLIX

Android-first movie/TV catalogue and in-app Media3 player. The interface stays inside ANFLIX; no site-opening buttons are used as a substitute for genuine playback.

## Current Android track

- **v1.2.9 RC8 Android/Windows builds**: provider-based catalogue, title search, season/episode selection, exact stream resolution, progress tracking and continue-watching rows.
- Bundled licensed content provider: **Caminandes**, three Blender Studio short animation episodes with direct HTTPS media links hosted by Internet Archive. A previous RC6 build passed automated Android 35 emulator playback checks for episode 1. RC8 needs separate emulator playback verification; a signed APK build alone is insufficient.
- Cinemeta supplies metadata, posters, descriptions and ratings for popular films/series, **not video streams**. A title in the metadata catalogue is not a promise of available playback.
- **Personal video library:** Android uses the system's Storage Access Framework picker for the user's own videos; approved document URIs are retained locally for replay in Media3. Windows has an in-app file picker using the web video renderer. No video file is uploaded to a backend by this feature.\n- No TMDb key, sign-in or viewer-entered provider URL required.

## Source architecture

The bundled `app/src/main/assets/anflix-content-engine.js` adds an explicit content-source contract with `catalog()`, `search(query)`, `get(id)`, and `resolve(type,id,episodeId)`. Developer-managed providers must be approved, identify the exact work/episode, provide permitted HTTPS stream URLs, and attach rights-cleared metadata. The internal player opens the resolved file; it does **not** open external movie websites.

The independent Stremio addon adapter in `stremio-sources.js` remains available. Its registry at `provider-registry.js` is deliberately empty while suitable licensed providers have not been validated.

The user-suggested domains (DiziBox, DiziYou, Film Makinesi, DiziBox İzle, HDFilmDiziİzle) are **candidate sources, not integrations**. Their commercial video permissions, authorized API access and in-app streaming have not been established. The app does not bypass DRM, access controls, or source protections, and does not pretend website links are native playback.

## Validation

- `node --test app/*.test.mjs` — catalog cache, metadata, source matching, episode selection, rights gate and HTTPS filters.
- `node --test engine/*.test.mjs` — independent exact-title/stream verification prototype.
- GitHub Actions `android-debug.yml` — builds a versioned APK and verifies signing.
- `anflix-licensed-episode-smoke.yml` — runs the APK on Android emulator and requires Media3 readiness, playing state and advancing playback timestamp.\n- `anflix-local-file-smoke.yml` — checks SAF file selection and real playback using a locally generated MP4; its result is reported independently from the APK build.

**Passing a build is not the same as passing playback.** Open licensed samples cannot be presented as evidence of streaming rights or function for recent copyrighted TV series.

## Project note

Future extensions should add sources through documented, permitted interfaces and reuse the same ANFLIX home/search/detail/playback UI. The paused TMDb-dependent native prototype is not the active development path.
