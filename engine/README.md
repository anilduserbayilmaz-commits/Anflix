# ANFLIX source engine prototype (13 November 2026)

The \`engine/\` folder contains a **testable** automatic-source resolver for Android and Windows.
It is not connected to the production screen yet; no APK is released from this change.

- Inputs: film/series title, exact year, optional IMDb ID.
- Providers are registered by the application developer, not by an end user.
- Only explicit open-license providers are enabled by the prototype.
- The Archive adapter rejects approximate titles, mismatched years, trailers, samples, missing licenses, and files that do not look like full MP4 files. Generic Archive results never appear on the homepage.
- A network probe uses HTTP Range GET and requires real media Content-Type; a webpage, 403, or invalid URL is rejected.
- Network success is **found_unverified**, not "Watch now": phone playback and media duration are separate checks.
- The source engine itself is platform-independent ECMAScript. Playback remains Android Media3 / Windows WebView2 until a separate native desktop player is built.

Run tests: \`node --test engine/source-engine.test.mjs\`.

**Unresolved:** No recent copyrighted commercial movie stream has been licensed, obtained, or verified. Existing catalog listings are *not* playback sources. Third-party site plugins were examined for architecture only; no scraper or stream extraction was incorporated.

A release must pass actual Android playback (start, pause, resume, seek, sustained play). Do not claim a working movie streaming service from unit tests alone.

## Third-party site-adapter feasibility (2026-11-13)

Research found two different non-drop-in integration styles:

- Ripplay/cloudstream-repo distributes **Kotlin/CloudStream .cs3 plugins** (GPLv3), including named FilmMakinesi and FullHDFilmizlesene modules. The ANFLIX Android WebView and Windows WebView2 cannot load .cs3 modules directly; reusing them would require a compatible runtime or separate adapters and license compliance.
- Batuhan4/fullhdfilmizlesene-stremio is a **self-hosted Node/Stremio service** (MIT), documented for the earlier **.nz** domain, while the URL supplied for investigation ends in **.now**. Its own README describes an HLS proxy for origin/referer requirements. It is not a standalone APK library or a verified current source; successful Android/Windows movie playback was not demonstrated.

Therefore the technical discovery is **not** evidence of a working one-tap film source. No unaudited third-party scraper code or proxy is embedded into ANFLIX. Any future integration must have clear distribution/streaming permission, pass current-domain and title matching checks, and prove playback on the actual device. The engine's source probes cannot assert rights or final video decodability.


## Integrated Stremio manifest adapter (2026-11-13)

The Android and Windows user interfaces now load:
- \`app/src/main/assets/provider-registry.js\` — a developer-controlled provider list.
- \`app/src/main/assets/stremio-sources.js\` — an HTTPS-only Stremio manifest + stream API adapter.

The movie detail screen calls this adapter automatically, with the IMDb/episode ID. It rejects torrents, non-HTTPS URLs and external-player references. Streams returned by an addon are **unverified**, not guaranteed to work. The end user never has to enter provider URLs.

**Important limitation:** The registry is deliberately EMPTY until a provider's streaming rights and actual endpoint are independently verified. Consequently this change **does not** make new commercial films stream for free. UI returns an accurate "no verified provider configured" message. The prior test film and public Archive adapters are not presented as a substitute for current releases.

This is a genuinely wired-in adapter, not merely a detached design. Test with \`node --test engine/*.test.mjs\`; Android and Windows build workflows include the new bundled scripts.
