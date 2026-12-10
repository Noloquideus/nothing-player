# Radio All Sources Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an `ALL SOURCES` mode that searches and combines stations from Radio Browser, Online Radios, SomaFM, and Radio Paradise.

**Architecture:** `RadioSourcesRepository` owns provider fan-out, concurrent network calls, curated-source filtering, and deterministic deduplication. `RadioViewModel` treats `ALL_SOURCES` like any other selected source, while the existing station cards and Media3 playback path remain shared.

**Tech Stack:** Kotlin, coroutines, Jetpack Compose, OkHttp, kotlinx.serialization, Media3.

**Spec:** `docs/superpowers/specs/2026-12-10-radio-all-sources-design.md`

## Global Constraints

- No backend, API keys, WebView, scraping, or new tests.
- Existing default source remains `RADIO_BROWSER`.
- Provider failures must not discard successful results from other sources.
- Direct provider stream URLs and existing attribution remain unchanged.

## Review Focus

- Empty query across all sources returns a useful combined featured list.
- A partial provider outage still renders successful stations.
- Duplicate URLs and same-name stations are not repeated.
- Query cancellation does not allow stale aggregate results to overwrite newer results.
- Stations keep their source identity so quality selection and playback resolve correctly.

### Task 1: Aggregate repository contract

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioSource.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/radio/RadioSourcesRepository.kt`

**Interfaces:**
- Add `RadioSource.ALL` with display title `All sources` and no provider attribution URL.
- Add `suspend fun featuredAll(limit: Int = DEFAULT_LIMIT): Result<List<RadioStation>>`.
- Add `suspend fun searchAll(query: String, country: String? = null, genre: String? = null, limit: Int = DEFAULT_LIMIT): Result<List<RadioStation>>`.

- [ ] Implement aggregate calls with `coroutineScope` and `async`, preserving cancellation and collecting per-provider `Result` values.
- [ ] Merge successful lists, deduplicate by normalized stream URL and then lowercased name/country, and cap the result at `limit`.
- [ ] Return a failure only when every provider failed; return successful partial results otherwise.
- [ ] Keep `variants` and `resolveStream` provider-dispatched through the station's original source.
- [ ] Commit as `feat: add all-radio-sources repository mode`.

### Task 2: ViewModel and selector integration

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/radio/RadioScreen.kt`

**Interfaces:**
- `RadioViewModel` routes `ALL` to `featuredAll`/`searchAll`.
- Source selector renders `ALL SOURCES` first while excluding only `CUSTOM`.

- [ ] Add source-aware branch in `fetchStations` without changing the existing default source.
- [ ] Add `ALL SOURCES` caption and append provider title to station subtitles when the aggregate source is selected.
- [ ] Preserve loading, error, favorites, random, quality, frequency, and playback behavior.
- [ ] Commit as `feat: expose all radio sources in search`.

### Task 3: Verification and handoff

**Files:**
- No new production files.

- [ ] Run `git diff --check`.
- [ ] Run `./gradlew.bat --no-daemon :app:assembleDebug`.
- [ ] Install the APK with ADB and switch to `ALL SOURCES` on the connected phone.
- [ ] Search for a common station term and verify combined rows plus source labels; inspect logcat for no fatal exception.
- [ ] Report APK path and changed files; do not add tests.

