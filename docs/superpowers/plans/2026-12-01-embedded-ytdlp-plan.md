# Embedded yt-dlp downloader Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the external YTDLnis handoff with an in-process yt-dlp/FFmpeg audio downloader that imports the resulting MP3 into Nothing Player.

**Architecture:** Add the pinned `youtubedl-android` 0.18.1 runtime (yt-dlp, embedded Python, and FFmpeg) as an isolated Kotlin adapter. `DownloadTrackWorker` obtains metadata, executes a serialized MP3 request into its staging directory, reports progress and cancellation, and then reuses the existing repository import path. The current external YTDLnis Intent remains only as an explicit recovery action when the embedded runtime cannot initialize.

**Tech Stack:** Kotlin, Android WorkManager, `io.github.junkfood02.youtubedl-android:{library,ffmpeg}:0.18.1`, Room repository, Jetpack Compose, connected arm64 Android device.

**Spec:** `docs/superpowers/specs/2026-12-01-embedded-ytdlp-design.md`

## Global Constraints

- GPLv3 distribution is accepted for this version; include upstream source/license notices and keep Nothing SDK attribution.
- Downloads are serialized by the existing unique WorkManager queue.
- Do not add automated test files; verification is build/lint plus manual device execution.
- Do not use cookies, credentials, login sessions, or bypass private/paid/DRM restrictions.
- Do not fetch executable runtime components at runtime; dependencies are pinned in Gradle.

## Review Focus

- First initialization on a clean install: runtime extraction must complete before the worker starts and show a useful error if it cannot.
- A public YouTube URL that needs FFmpeg: the final MP3 must be created and imported, not just a source stream.
- Cancellation while yt-dlp is running: the child process must be destroyed and staging files cleaned.
- A restricted/private/live URL: show a terminal failure without invoking cookies or the external fallback automatically.
- Duplicate URL and existing final MP3: preserve the current repository deduplication/recovery behavior.

---

### Task 1: Add and document the embedded runtime

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `THIRD_PARTY_NOTICES.md`
- Modify: `README.md`

**Interfaces:**
- Produces the `YoutubeDL` and `FFmpeg` runtime classes for Task 2.

- [ ] Add pinned `library:0.18.1` and `ffmpeg:0.18.1` dependencies from Maven Central; retain the arm64 ABI filter and configure native-library extraction required by the library.
- [ ] Add GPLv3/yt-dlp/youtubedl-android/FFmpeg notices with exact versions and upstream source/license links; change the project distribution statement from MIT-only to GPLv3-compatible wording while retaining the proprietary Nothing SDK notice.
- [ ] Run dependency resolution and inspect the APK dependency report to confirm no unpinned runtime artifact is introduced.

### Task 2: Implement the embedded yt-dlp adapter

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/EmbeddedYtDlp.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadModels.kt`

**Interfaces:**
- Produces `EmbeddedYtDlp.initialize(context)`, `EmbeddedYtDlp.download(url, outputDir, processId, onProgress): EmbeddedDownloadResult`, and `EmbeddedYtDlp.cancel(processId)`.
- `EmbeddedDownloadResult` contains title, artist/uploader, thumbnail URL, and the final MP3 file.

- [ ] Initialize `YoutubeDL` and `FFmpeg` once from `NothingPlayerApplication.onCreate`, retaining an initialization error for the worker to surface.
- [ ] Build a request with `--no-playlist`, best available audio, `--extract-audio`, `--audio-format mp3`, `--audio-quality 0`, a staging output template, and machine-readable metadata options; reject unexpected output paths.
- [ ] Use `getInfo`/the library's metadata object for title, uploader, thumbnail, and duration, then execute the download with the callback's percentage and process identifier.
- [ ] Map yt-dlp process errors to existing `DownloadFailure` categories without treating restricted content as a retryable network error.
- [ ] Destroy the exact process on cancellation and make initialization/download failures recoverable through the existing worker result state.

### Task 3: Route WorkManager through the embedded adapter

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadTrackWorker.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadTrackSheet.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`

**Interfaces:**
- Consumes `EmbeddedYtDlp` from Task 2.
- Preserves `DownloadTrackWorker` progress stages and `TrackRepository.importDownloaded` behavior.

- [ ] Replace the handwritten extractor/stream/transcoder path in the primary worker flow with the embedded adapter's MP3 output while preserving staging, artwork normalization, atomic final-file move, and metadata import.
- [ ] Forward yt-dlp progress to the existing throttled WorkManager progress/notification updates; keep the serialized unique-work queue unchanged.
- [ ] Ensure cancellation propagates from WorkManager to yt-dlp and never publishes a partially written MP3.
- [ ] Keep the external YTDLnis launcher out of the normal start path and add a clearly labeled manual recovery action only for an initialization/runtime failure.

### Task 4: Build, install, and verify on the connected phone

**Files:**
- Modify only if verification exposes a concrete issue in the files above.

- [ ] Run `./gradlew.bat :app:lintDebug :app:assembleDebug` with JDK 17 available and confirm no lint errors.
- [ ] Install the generated debug APK with `adb install -r`, launch it on the connected Nothing phone, and submit a known public YouTube URL.
- [ ] Confirm logcat shows yt-dlp initialization, progress, FFmpeg conversion, and repository import; confirm the MP3 appears in the Library and plays.
- [ ] Manually exercise cancellation and a restricted URL; record the observed user-facing states in the handoff.
- [ ] Commit the implementation and publish the APK path and SHA-256.

