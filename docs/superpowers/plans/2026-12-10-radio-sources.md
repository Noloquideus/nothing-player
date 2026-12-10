# Internet Radio Sources Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Add dedicated Radio Browser, Online Radios, SomaFM, and Radio Paradise sources to the existing Nothing Player radio screen while preserving the shared Media3/Glyph playback path.

**Architecture:** A source-aware repository delegates network-backed browsing to Radio Browser or Online Radios and serves curated official presets for SomaFM/Radio Paradise. All results are normalized into the existing `RadioStation` model; `RadioViewModel` exposes the selected source and the screen renders one common station list.

**Tech Stack:** Kotlin, Jetpack Compose, OkHttp, kotlinx.serialization, Media3, Preferences DataStore.

**Spec:** `docs/superpowers/specs/2026-12-10-radio-sources-design.md`

## Global Constraints

- No backend or API keys.
- No WebView and no HTML scraping.
- Streams remain direct provider URLs; the app does not proxy or redistribute audio.
- Online Radios attribution is visible in the source/about surface.
- No tests are added; use Gradle build, API smoke calls, and device smoke checks.

## Review Focus

- Switching source while a radio stream is playing must not reset or crash the Media3 session.
- Online Radios API envelope/errors must not be decoded as a station list.
- SomaFM and Radio Paradise presets must have valid HTTPS/direct stream URLs and stable IDs.
- Quality variants must remain selectable without making a network request for curated static sources.
- Empty/offline source responses must show the existing error/empty state instead of stale results.

---

### Task 1: Source contracts and catalogs

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioSource.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioSourcesRepository.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioModels.kt`

**Interfaces:**
- Produces `enum class RadioSource { RADIO_BROWSER, ONLINE_RADIOS, SOMAFM, RADIO_PARADISE }`.
- Produces `suspend fun featured(source: RadioSource, limit: Int): Result<List<RadioStation>>`.
- Produces `suspend fun search(source: RadioSource, query: String, country: String?, genre: String?, limit: Int): Result<List<RadioStation>>`.
- Produces `suspend fun variants(station: RadioStation): Result<List<RadioStation>>`.

- [ ] Add source identity to `RadioStation`, normalize it in persistence, and include it in generated IDs so same-named stations from different sources do not collide.
- [ ] Wrap the existing `RadioBrowserRepository` in the source repository and preserve its mirror fallback/click-counter behavior.
- [ ] Implement Online Radios `GET https://www.onlineradios.app/api/v1/stations` mapping `{stations, next_offset}` and query parameters `q`, `country`, `genre`, `limit`.
- [ ] Add curated SomaFM presets using official direct HTTPS channel URLs and MP3/AAC variants for a small set of channels.
- [ ] Add curated Radio Paradise presets using official HTTPS-compatible AAC/MP3 stream URLs and bitrate labels; omit unstable FLAC entries.
- [ ] Return source-specific variants for quality selection and deterministic empty results for unsupported filters.
- [ ] Run a PowerShell smoke script that calls Online Radios and checks at least one station maps to a non-empty `streamUrl`; inspect curated URLs for non-empty HTTPS values.
- [ ] Commit as `feat: add radio source adapters`.

### Task 2: ViewModel source state

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`

**Interfaces:**
- `RadioUiState.source: RadioSource` defaults to `RADIO_BROWSER`.
- `RadioViewModel.selectSource(source: RadioSource)` switches source and refreshes the current query/filter.
- `RadioViewModel.play(station, quality)` resolves variants through `RadioSourcesRepository` before `PlaybackConnection.playRadio`.

- [ ] Replace direct repository calls with source-aware delegation while retaining debounce, favorites, recommendations, random station, custom station, and reconnect state.
- [ ] Clear stale station lists on source changes and keep the active Media3 radio item untouched until a new station is explicitly played.
- [ ] Keep Smart Radio recommendations limited to Radio Browser/Online Radios; curated sources use their own preset lists.
- [ ] Run `:app:compileDebugKotlin` and inspect state transitions through the existing device UI.
- [ ] Commit as `feat: make radio view model source aware`.

### Task 3: Radio source selector and attribution UI

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioScreen.kt`
- Optionally modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/StudioScreen.kt` only if a source/about entry is needed there.

- [ ] Add a horizontally scrollable source selector with labels `RADIO BROWSER`, `ONLINE RADIOS`, `SOMAFM`, and `RADIO PARADISE`.
- [ ] Show source-specific empty/loading/error states without changing the existing station card layout.
- [ ] Keep random, favorites, custom URL, quality menu, station frequency, and Glyph-reactive playback controls shared across sources.
- [ ] Add a compact attribution/info card: Online Radios data link and provider links for SomaFM/Radio Paradise.
- [ ] Run `git diff --check` and install the debug APK on the connected Nothing device; manually switch all four source chips and play one station/preset from each available source.
- [ ] Commit as `feat: add radio source selector`.

### Task 4: Full verification and handoff

**Files:**
- No new production files.

- [ ] Run `./gradlew.bat --no-daemon :app:assembleDebug` and require exit code 0.
- [ ] Run API smoke checks for Radio Browser and Online Radios; verify curated source lists are non-empty in app state.
- [ ] Install `app/build/outputs/apk/debug/app-debug.apk` with ADB and check logcat for no `FATAL EXCEPTION` after opening Radio and switching sources.
- [ ] Report APK path, source limitations, and the fact that no tests were added.

