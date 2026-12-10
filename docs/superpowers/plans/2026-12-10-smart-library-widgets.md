# Smart Music Library, AI Lyrics and Widgets Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add free/BYOK AI lyrics, smart local library intelligence, listening history, and Android home-screen widgets without regressing offline playback.

**Architecture:** Keep Kotlin/Compose, Room, WorkManager, and Media3. Isolate providers behind interfaces, store user keys encrypted locally, and keep all network features optional. Use RemoteViews widgets to minimize dependency and startup overhead.

**Tech Stack:** Kotlin 2.2, Android SDK 36, Compose BOM, Room 2.8, WorkManager 2.11, Media3 1.9, OkHttp, Android Keystore, RemoteViews.

**Spec:** `docs/superpowers/specs/2026-12-10-smart-library-widgets-design.md`

## Global Constraints

- Only free/open-source services or free tiers are used by default.
- No provider API key is bundled; users enter their own keys and values are stored locally encrypted.
- AI/network features fail soft and never block offline playback.
- No sleep timer is added.
- No automated tests are added by explicit user request; use build/install/device smoke verification instead.

## Review Focus

- Empty/missing Groq key must leave the app usable and show an actionable state.
- Provider 4xx/5xx and files over upload limits must not crash or leave a stuck Worker.
- Room upgrades must preserve existing tracks, lyrics, artists, and Glyph settings.
- Playback history must not double-count repeated state callbacks.
- Widgets must render when no track is loaded and must control the existing Media3 session.

### Task 1: Encrypted BYOK settings and AI provider contracts

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/settings/ApiKeyStore.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/TranscriptionProvider.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/GroqTranscriptionProvider.kt`
- Modify: settings UI/navigation files to expose local provider settings.

**Interfaces:**
- Produces `ApiKeyStore.get/set(provider)` and `TranscriptionProvider.transcribe(audio, language)`.

- [ ] Implement Keystore-backed encrypted storage and provider status.
- [ ] Implement Groq multipart request with user key, bounded timeouts, and JSON parsing.
- [ ] Add Settings UI for Groq key, clear/remove, and privacy copy.
- [ ] Verify `:app:assembleDebug` and that no literal key exists in the source tree.

### Task 2: AI Lyrics Worker and LRC persistence

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/GenerateLyricsWorker.kt`
- Modify: `TrackEntity.kt`, `TrackDao.kt`, `AppDatabase.kt`, `TrackRepository.kt`, `PlayerViewModel.kt`, `NowPlayingScreen.kt`.

**Interfaces:**
- Worker input: track URI and language; output: stage/message.
- Repository method: `generateLyrics(uri: String): UUID`.

- [ ] Add Room fields for plain lyrics, LRC, generation source, and generation timestamp with migration.
- [ ] Implement bounded file copy/chunk path and conversion from verbose JSON segments to valid LRC.
- [ ] Surface generation action/progress/error in Lyrics UI and preserve existing manual editing.
- [ ] Verify with a local MP3 on device and inspect stored LRC.

### Task 3: History and smart playlists

**Files:**
- Create: `PlaybackEventEntity.kt`, `PlaybackEventDao.kt`, `HistoryRepository.kt`, `SmartPlaylistRepository.kt`.
- Modify: `AppDatabase.kt`, `NothingPlayerApplication.kt`, `PlaybackConnection.kt`, `LibraryViewModel.kt`, library UI.

- [ ] Add migration and idempotent play-session recording.
- [ ] Record start, pause, skip, and completion with listened duration.
- [ ] Add Recently Added, Most Played, Favorites, Never Played, and Offline Radio queries.
- [ ] Add compact library chips/sections and verify with play/pause/next smoke flow.

### Task 4: Fingerprint, metadata enrichment, and duplicate review

**Files:**
- Create: `FingerprintProvider.kt`, `LocalFingerprintProvider.kt`, `MetadataEnrichmentRepository.kt`.
- Modify: track schema/repository and import/edit UI.

- [ ] Store deterministic local acoustic fingerprint and analysis status.
- [ ] Add optional MusicBrainz enrichment with a meaningful User-Agent.
- [ ] Keep AcoustID disabled until a user key is supplied.
- [ ] Show duplicate candidates and require explicit user action before merge/delete.

### Task 5: Audio analysis and Offline Radio

**Files:**
- Create: `AudioAnalysisEntity.kt`, `AudioAnalysisDao.kt`, `AudioAnalysisWorker.kt`, `OfflineRadioRepository.kt`.
- Modify: database, import scheduling, Glyph/EQ consumers, radio UI.

- [ ] Compute duration/loudness/energy/BPM best-effort for local tracks.
- [ ] Schedule analysis after import without blocking playback.
- [ ] Generate a local recommendation queue when network radio is unavailable.
- [ ] Verify cancellation and partial-analysis recovery.

### Task 6: Nothing Wrapped

**Files:**
- Create: `WrappedRepository.kt`, `WrappedScreen.kt`, `WrappedViewModel.kt`.
- Modify: app navigation/library entry point.

- [ ] Aggregate hours listened, top tracks/artists, and day-of-week distribution locally.
- [ ] Render a shareable but offline-only report with no account requirement.

### Task 7: Android widgets

**Files:**
- Create: `widget/NowPlayingWidgetProvider.kt`, `widget/NowPlayingLargeWidgetProvider.kt`, `widget/WidgetStateStore.kt`, widget XML metadata/layout resources.
- Modify: manifest, `NothingPlayerApplication.kt`, playback event bridge.

- [ ] Add 2×2 widget with artwork/title/play-next controls.
- [ ] Add 4×2 widget with progress and favorite action.
- [ ] Handle empty state, stale state, and explicit intents.
- [ ] Verify widget pin/render/control on the connected phone.

### Task 8: Final verification and release artifact

- [ ] Run `git diff --check`.
- [ ] Run `./gradlew :app:assembleDebug`.
- [ ] Install APK with ADB, exercise import/playback/LRC/widget smoke paths, and inspect logcat for fatal exceptions.
- [ ] Record limitations and exact APK path; do not claim unimplemented pieces.
