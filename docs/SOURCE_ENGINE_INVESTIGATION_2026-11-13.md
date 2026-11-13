# ANFLIX source-engine investigation — 2026-11-13

## Goal
The user wants Android/Windows ANFLIX to show contemporary films and play them with one tap. No user-entered website or video URLs, no filler demo films, and no misleading "Play" buttons where no working video exists.

## Confirmed findings
- Cinemeta returns metadata, posters, seasons and IMDb IDs, **not** a video stream.
- A page for **Heart of the Beast (2026)** exists at FilmMakinesi: https://filmmakinesi.to/film/vahsinin-kalbi-2026/ . This page is marked **Sinema Çekimi**; page presence is NOT a verified playable source.
- FullHDFilmizlesene lists Heart of the Beast as a 2026 title: https://www.fullhdfilmizlesene.now/ . Claims of 4K are not independently verified.
- Community projects describe provider-specific extraction for **both** sites:
  - https://github.com/Ripplay/cloudstream-repo (CloudStream providers; GPL-3.0)
  - https://github.com/Emre-Kahveci/CloudStreamHub (CloudStream providers; GPL-3.0; modules may be disabled)
  - https://github.com/Batuhan4/fullhdfilmizlesene-stremio (self-hosted Stremio addon; older documented host is .nz, which may no longer match .now)
  - https://github.com/fmustafayaman/turkish-nuvio (Nuvio-specific provider scripts; GPL-3.0)
- None of these third-party projects has been tested end-to-end with ANFLIX on the user's phone. Source sites might limit access, change hostnames, or require a referral context. Open-source code does not establish rights to redistribute a film.
- CloudStream's base app explicitly supplies no video sources by default. Its extension API/runtime is separate from ANFLIX's current WebView + Media3 architecture.

## Decision
Do **not** embed scraper code or a proxy for third-party commercial films until the content rights and permitted integration are established. Do not present a title as watchable solely because a listing page or parser exists.

## Proposed clean architecture
`Catalog (IMDb/TMDB/Cinemeta)` → `Provider registry` → `Availability and permission check` → `Playable stream verification` → `Native Media3 player (Android) / desktop player`.

Each provider should expose a narrowly scoped `search(title, year, imdbId)` and `getAuthorizedSources(titleId)` contract and yield a structured status: `unavailable`, `found_unverified`, `playable_verified`, or `error`. Provider choice should happen automatically; user should not enter raw URLs.

## Acceptance criteria before another APK
1. One licensed film's **actual** Android playback is tested, not just a metadata card, build, sample clip or mocked response.
2. Playback starts, progresses, pauses/resumes and lasts at least several minutes without HTTP errors; ideally complete-film test.
3. Subtitle/audio support is verified where available.
4. Missing source produces a clear "Not available" state, not a nonfunctional Play button.
5. Home highlights current releases (film metadata); a separate "watch now" section includes only verified streams.
6. No domain drift, host bypass, DRM circumvention, credential sharing, user-input video URLs or unverified quality claims.
7. Android and Windows share source metadata/status contract, but player implementations remain platform-specific.
8. If any GPL-3.0 code is incorporated or distributed, follow its license, attribution and source availability obligations.

## Current status
This is a **technical research record, not a playback success**. No streaming adapter is activated and no APK is released from this investigation. All on-site playback still requires separate verification in a real browser/device and license checking.


## Additional candidate: HDFilmCehennemi (.nl)

User-supplied domain: https://www.hdfilmcehennemi.nl/ .

Third-party project references:
- https://github.com/Ripplay/cloudstream-repo lists HDFilmCehennemi as a Kotlin CloudStream plugin provider (GPL-3.0).
- https://github.com/Emre-Kahveci/CloudStreamHub lists a provider mapped to hdfilmcehennemi.nl.
- https://github.com/Batuhan4/hdfilmcehennemi-stremio is a maintained MIT-licensed fork of a self-hosted Stremio addon, claiming .nl domain support, with a separate server/proxy stack. This addon is **not** a drop-in ANFLIX WebView/Media3 module.

External access limitations: direct retrieval from the site resulted in HTTP 403 (Forbidden); independent monitors have also reported HTTP 451 (regional/legal restriction) and bot challenges. No playable movie URL was verified in ANFLIX. Repository README assertions about working extraction are not independent playback tests.

Security: third-party reputation services flag the domain as suspicious/high risk. Do not bundle or execute arbitrary binaries, trust ad redirects, or enable third-party site scripts without an independent safety review.

Status: **research-only candidate; unverified, disabled**. Do not label new commercial films playable until rights and device playback are confirmed.
