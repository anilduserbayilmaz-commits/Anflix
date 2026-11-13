# ANFLIX Native Preview — experimental Android build

The old ANFLIX project has a WebView/Cinemeta catalog with an empty verified-source registry. It cannot currently satisfy the requirement of selecting a current film and playing it in-app.

This experiment builds a separate APK using the MIT-licensed OpenStream Android app and its bundled provider architecture. Upstream: https://github.com/Ivorisnoob/OpenStream, pinned commit daede4f1c117fd0d98b6410d7cc3ce28f341c1f4. This is an upstream-based technical preview, not an original-source ANFLIX engine. The MIT license is retained in the APK. The prototype uses a distinct application ID so it cannot replace the old ANFLIX.

OpenStream uses Kotlin/Media3/ExoPlayer, parallel built-in source checks and fallback, with no mandatory Firebase sign-in. Its default TMDB metadata key is DEMO_KEY and may be heavily rate-limited without a separate key. The sources are third-party: their availability and rights must be verified, and an APK build alone cannot prove any particular commercial title plays.

The workflow in .github/workflows/anflix-native-prototype.yml retrieves the pinned upstream commit, changes only application ID and visible label, includes the MIT notice, builds a debug APK, and outputs a separate versioned package. The old ANFLIX project remains untouched.

Acceptance test on device: current film loads in the catalog; one-tap play starts video and audio; player seeks and resumes; source failures attempt alternatives automatically; no user-entered URL or addon setup. If playback fails the preview has not passed, even if CI succeeded. The software license is not a license for third-party film streams.
