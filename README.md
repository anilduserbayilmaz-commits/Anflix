# ANFLIX

ANFLIX V1.1 RC3 — automatic, copyright-compliant media source discovery (experimental).

## Viewer experience
- User searches movies/series in Cinemeta metadata catalog.
- Pressing Play **automatically** checks verified openly licensed archive content by exact movie title, not user-entered URLs.
- Built-in licensed open movies (Big Buck Bunny, Sintel, Elephants Dream, Tears of Steel) can be watched in the embedded player; source URLs are configured in code, not by the viewer.
- “Ücretsiz” tab lists licensed open films, and tries Internet Archive (media search + item license metadata + MP4/WebM resource).
- No manual addon manifest URLs, website search, or user-submitted video URLs on the app UI.
- Movies without a verified accessible license will show an unavailability message — this does not provide movies from commercial streaming libraries.
- Favorites and playback progress stored on device.

## Sources and licensing
- Blender Foundation / Blender Institute original open movies, available under CC BY (original credits maintained): https://peach.blender.org/about/ ; https://studio.blender.org/films/ . The streaming mirror currently points to Google's sample video bucket. This link might become unavailable, and real Android playback is not guaranteed until tested.
- Internet Archive item API https://archive.org/advancedsearch.php and /metadata; only metadata declaring supported Creative Commons/Public Domain licenses are accepted for direct playback. Archive metadata may be wrong or out of date; we do not claim legal verification of each uploader.
- Cinemeta is metadata only. ANFLIX does not bypass DRM, authentication, or streaming subscriptions.

## Build & verification
- GitHub Actions: .github/workflows/android-debug.yml builds a debug-signed APK. Debug signatures may vary among builds.
- HTML and JS lint tests passed; mocked mobile-browser interaction tests passed.
- Physical-device verification of the new RC3 APK and third-party networks is still required.
