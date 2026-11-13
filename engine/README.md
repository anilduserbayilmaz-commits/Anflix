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
