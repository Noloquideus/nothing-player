# Internet Radio Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Add a native Radio Browser station catalog with search, filters, favorites, and Media3 streaming.

**Architecture:** A serializable station model and OkHttp repository fetch Radio Browser JSON through the public mirror API. A Preferences DataStore stores favorite station snapshots. `PlaybackConnection` gains a radio-specific MediaItem path while the existing `PlaybackService` remains the only player. A `RadioViewModel` drives a Compose `RadioScreen` and a new navigation destination.

**Tech Stack:** Kotlin, Jetpack Compose, Media3, OkHttp, Preferences DataStore, kotlinx.serialization.

**Spec:** `docs/superpowers/specs/2026-12-10-internet-radio-design.md`

## Global Constraints

- Use existing OkHttp, Media3, Compose, and Preferences DataStore dependencies.
- Keep stream playback in `PlaybackService`; no second ExoPlayer instance.
- Keep station requests bounded at 50 results and debounce search input.
- Do not add tests; verify with Gradle compilation, API smoke calls, and device installation/UI inspection.

## Review Focus

- Empty or malformed API responses produce an empty state/error message, never a crash.
- Stations with missing `url_resolved` are not playable and are excluded from play actions.
- Radio media IDs must not be mistaken for local track URIs or reset by library queue refresh.
- Favorite data survives process restart and duplicate saves remain de-duplicated by station UUID.
- A failed stream transition leaves the Radio screen usable and reports a recoverable error.

---

### Task 1: Station models, API, and favorites

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioModels.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioBrowserRepository.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioFavoritesRepository.kt`

**Interfaces:**
- `@Serializable data class RadioStation(stationUuid: String, name: String, streamUrl: String?, favicon: String?, country: String?, countryCode: String?, tags: String?, codec: String?, bitrate: Int?, clickCount: Int?)`.
- `RadioBrowserRepository.featured(limit: Int = 20): Result<List<RadioStation>>`.
- `RadioBrowserRepository.search(name: String = "", country: String? = null, tag: String? = null, limit: Int = 50): Result<List<RadioStation>>`.
- `RadioBrowserRepository.resolveStream(station: RadioStation): Result<String>` using `/json/url/{stationuuid}` to count the click and return the resolved URL.
- `RadioFavoritesRepository.favorites: Flow<List<RadioStation>>`, `suspend fun toggle(station)`, and `suspend fun isFavorite(uuid)`.

- [ ] Implement JSON DTO decoding with `ignoreUnknownKeys`, URL encoding, `hidebroken=true`, and a 50-result cap.
- [ ] Try `all.api.radio-browser.info` first and fall back to a mirror from `/json/servers` when the request fails.
- [ ] Persist only validated stations with nonblank UUID/name; handle corrupt DataStore JSON as an empty list.
- [ ] Verify compilation with `:app:assembleDebug`.

### Task 2: Media3 radio playback

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/playback/PlaybackConnection.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/playback/PlaybackService.kt`

**Interfaces:**
- Add `fun playRadio(station: RadioStation, resolvedUrl: String)` to `PlaybackConnection`.
- Add a stable radio media ID format `radio:<stationUuid>` and metadata title/artist/artwork.

- [ ] Build a radio `MediaItem` with `Uri.parse(resolvedUrl)` and replace the current media item without touching the local track queue database.
- [ ] Preserve background playback, notification controls, repeat-off semantics, and existing playback parameters.
- [ ] Ensure library queue refresh ignores radio IDs and does not replace an active radio stream.
- [ ] Verify compilation and inspect `PlaybackState` transitions after starting a radio item.

### Task 3: Radio view-model and navigation

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/NothingPlayerApp.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`

**Interfaces:**
- `RadioViewModel` exposes `uiState: StateFlow<RadioUiState>`, `setQuery`, `selectTab`, `selectCountry`, `selectGenre`, `toggleFavorite`, `play(station)`, and `clearError`.
- Add `Radio` route and `RadioViewModel` construction from application scope.

- [ ] Load featured stations on first entry, debounce name search by 350 ms, and cancel stale requests.
- [ ] Expose tabs `FOR YOU`, `POPULAR`, `COUNTRIES`, `GENRES` plus favorite state and a bounded result list.
- [ ] Add a Radio item to the existing bottom navigation while preserving Library, Search, and Studio entry points.
- [ ] Verify radio route opens from the library and state survives recomposition.

### Task 4: Radio screen UI

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioScreen.kt`

**Interfaces:**
- `RadioScreen(viewModel: RadioViewModel, onBack: () -> Unit)`.

- [ ] Match the Nothing Player visual language: dot-style `RADIO.`, red active state, dark surfaces, compact chips, and station rows.
- [ ] Render featured “ON AIR” card, search field, country/genre chips, popular stations, favorites, bitrate/codec, favicon, and play/favorite controls.
- [ ] Show loading, empty, offline/error, and stream-starting states without blocking the rest of the screen.
- [ ] Reuse existing `MiniPlayer`-style playback controls where a local track is not available, using current `PlaybackState` for play/pause.

### Task 5: Build, install, and handoff

**Files:**
- Modify: `docs/superpowers/specs/2026-12-10-internet-radio-design.md` only for material implementation decisions.

- [ ] Run `./gradlew.bat --no-daemon :app:assembleDebug`.
- [ ] Smoke-check Radio Browser featured/search endpoints and install the APK to the connected Nothing device.
- [ ] Verify Radio navigation, station search, favorite toggle, and starting a stream from the device UI.
- [ ] Confirm no diagnostic logging is left in radio code and report the APK path.
