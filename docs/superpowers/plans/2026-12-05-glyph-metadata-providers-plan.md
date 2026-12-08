# Glyph, Metadata, and Provider Expansion Implementation Plan

> **For agentic workers:** execute task-by-task; no automated tests are added because the user explicitly prohibited tests.

**Goal:** Add per-track Glyph controls, power-aware visual events, metadata enrichment, artists, duplicate detection, and best-effort URL imports without bypassing site controls.

**Architecture:** Extend Room from version 3 with artists, audio hash, and Glyph override fields. Keep provider adapters isolated from the worker and use LRCLIB/artwork enrichment after import. Add Glyph runtime policy around the existing coordinator and renderer.

**Tech Stack:** Kotlin, Compose, Media3, Room, WorkManager, OkHttp, Nothing Glyph SDK.

**Spec:** docs/superpowers/specs/2026-12-05-glyph-metadata-providers-design.md

## Global Constraints
- No automated test files.
- Preserve existing tracks through Room migrations.
- Do not bypass 451, CAPTCHA, authentication, geo restrictions, or anti-bot controls.
- Keep APK-compatible dependencies pinned.

## Review Focus
- Existing databases migrate without losing tracks or edited metadata.
- Reordering/enrichment does not interrupt the currently playing Media3 item.
- Unknown provider responses fail clearly and clean up partial files.
- Glyph output is disabled or throttled when battery/night policy requires it.
- Duplicate imports do not create a second playable row.

### Task 1: Room metadata model
- Modify TrackEntity/Track/DAO/Repository/AppDatabase to add artistId, audioHash, glyph override fields, and ArtistEntity/ArtistDao with migration 3→4.
- Preserve legacy artist strings by creating/looking up artist rows during migration/import.

### Task 2: Artist and duplicate UX
- Add artist management/search and duplicate warnings to library/editor flows.
- Hash imported audio in app-private storage and compare duration/size before insertion.

### Task 3: Lyrics and artwork enrichment
- Keep LRCLIB as the lyrics provider; add artwork lookup and persist metadata during import/download.
- Add explicit source/error states and allow manual override.

### Task 4: Glyph runtime
- Add Pulse mode, per-track override resolution, start/transition/end events, battery saver, and night brightness policy.
- Keep global settings as fallback and expose controls in Glyph Studio/editor.

### Task 5: URL provider adapters
- Add a provider interface and MP3Party best-effort adapter for public direct audio links only; route failures to the existing downloader error UI.

### Task 6: Verification and release
- Run lint/assemble, install via ADB, manually verify import, duplicate warning, artist search, lyrics/artwork enrichment, Glyph policy, and blocked provider URL behavior.
- Build the user-facing debug APK and report commit/hash.
