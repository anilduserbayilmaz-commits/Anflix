# ANFLIX

ANFLIX V1.1 RC1 is an experimental, personal-use Android WebView video player and film/series discovery interface.

- Film and series discovery from Stremio's official Cinemeta metadata addon (catalog + metadata). Cinemeta does **not** host or provide playable film streams.
- Search, artwork, metadata, seasons and episodes (subject to network access and provider responses).
- User-selected local video files and authorized direct HTTPS streams.
- Optional user-supplied Stremio-compatible add-on manifest URLs for stream discovery; no bypass of DRM or licensing.
- Local favorites and playback progress. No sign-in.

## Build

GitHub Actions workflow `.github/workflows/android-debug.yml` builds a DEBUG-signed test APK. Debug signing keys generated on different runners may differ. If Android says “App not installed” while upgrading RC3, uninstall the RC3 debug build before installing V1.1 RC1; uninstalling erases app-local data.

## Status

Web UI smoke-tested in Chromium (mock Cinemeta endpoints), including search, season selection, favorite, add-on selection and local sample MP4 playback. Android APK build depends on GitHub Actions. Device testing requires installation on Android.

## Licensing

ANFLIX is not a film hosting or redistributing service. Only play media you have legal access to. Third-party movie metadata, images and video links are subject to their respective services' terms.
