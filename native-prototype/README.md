# ANFLIX Native Preview — experimental Android build

The old ANFLIX project has a WebView/Cinemeta catalog with an empty verified-source registry. It cannot currently satisfy the requirement of selecting a current film and playing it in-app.

This experiment builds a separate APK using the MIT-licensed OpenStream Android app and its bundled provider architecture. Upstream: https://github.com/Ivorisnoob/OpenStream, pinned commit daede4f1c117fd0d98b6410d7cc3ce28f341c1f4. This is an upstream-based technical preview, not an original-source ANFLIX engine. The MIT license is retained in the APK. The prototype uses a distinct application ID so it cannot replace the old ANFLIX.

OpenStream uses Kotlin/Media3/ExoPlayer, parallel built-in source checks and fallback, with no mandatory Firebase sign-in. Its default TMDB metadata key is DEMO_KEY and may be heavily rate-limited without a separate key. The sources are third-party: their availability and rights must be verified, and an APK build alone cannot prove any particular commercial title plays.

The workflow in .github/workflows/anflix-native-prototype.yml retrieves the pinned upstream commit, changes only application ID and visible label, includes the MIT notice, builds a debug APK, and outputs a separate versioned package. The old ANFLIX project remains untouched.

Acceptance test on device: current film loads in the catalog; one-tap play starts video and audio; player seeks and resumes; source failures attempt alternatives automatically; no user-entered URL or addon setup. If playback fails the preview has not passed, even if CI succeeded. The software license is not a license for third-party film streams.


## Emulator-confirmed failure and fix gate — November 13, 2026

Native Preview v0.1 was compiled and bundled, but **failed runtime validation**:
- Android 35 Pixel emulator reproduced the user's `Couldn't reach the catalog` message.
- TMDB calls for trending, search and detail were sent with `api_key=DEMO_KEY`, and returned **HTTP 401**.
- This was a real app failure despite a successful Gradle build. The APK is retained for rollback/debugging but is **not a working release**.

The build now verifies a developer-configured `TMDB_API_KEY` against three actual TMDB endpoints, without printing or embedding it in logs. Configure it as a **GitHub repository Actions secret**, not in a chat message or a tracked file:

`https://github.com/anilduserbayilmaz-commits/Anflix/settings/secrets/actions` → New repository secret → `TMDB_API_KEY`.

Keys require their own legitimate TMDB API access and compliance with TMDB terms. The secret is used only to build the personal app, never to validate ownership of video streams. The native build fails before compiling when the key is missing/invalid; it will produce a **distinct v0.2** artifact only after passing the preflight. Five unit tests for the preflight run automatically in the source-engine CI job.

The Android emulator smoke workflow triggers automatically **after a successful native build**. It now requires a populated movie shelf plus a typed `Batman` search—not just launch, a Welcome overlay or a blank page. Screenshots and logcat are retained as test evidence. Streaming playback requires a separate rights-cleared end-to-end test before release.

**Current state:** Native preview v0.2 is blocked by missing GitHub `TMDB_API_KEY`. There is no new working APK. The legacy Android and Windows apps are preserved.
