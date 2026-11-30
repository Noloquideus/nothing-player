# Track Editor and On-Device Audio Download Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add editable artwork/title/artist/lyrics and a one-APK clean-room public YouTube audio downloader that produces offline MP3 tracks without incorporating GPL code.

**Architecture:** Extend the existing Room track model and Compose library/player surfaces for editable metadata. A foreground WorkManager pipeline uses an original Kotlin extractor, sandboxed QuickJS, OkHttp, Android media decoders, and an LGPL LAME JNI library to download and transcode one public audio stream at a time into app-owned storage.

**Tech Stack:** Kotlin, Jetpack Compose, Room 2.8.4, Media3 1.9.3, WorkManager, OkHttp, kotlinx.serialization JSON, CashApp QuickJS Android 0.9.2, Android MediaExtractor/MediaCodec, NDK/CMake, LAME, Nothing Glyph Matrix SDK.

**Spec:** `docs/superpowers/specs/2026-12-01-track-editor-youtube-download-design.md`

## Global Constraints

- Keep one installable Android APK and the existing `dev.noloquideus.nothingplayer` application ID.
- Original application and clean-room extractor code remain MIT; no yt-dlp, youtube-dl, NewPipe extractor, FFmpeg, or GPL-derived source/regex/test data may enter the project.
- LAME remains a separately identified LGPL native component with reproducible source download/build and notices.
- Support only ordinary public, non-live, single-video YouTube URLs; do not use accounts, cookies, alternate-client access bypasses, DRM circumvention, or restriction bypasses.
- Downloaded MP3 files live in app-owned storage and are removed by uninstall; public export is out of scope.
- Preserve minSdk 33, target/compile SDK 36, Media3 background playback, and current Nothing Glyph behavior.
- Do not add automated test files, per the user's explicit project constraint. Every task uses compile/lint/static/manual verification instead of TDD.
- Do not rewrite imported MP3 tags or delete device-imported files.

## Review Focus

- Existing database upgrade: a v1 install must open as v2 without losing tracks or overwriting edited metadata.
- Hostile/changed player responses: missing fields, oversized HTML/JS, redirects, expired/ciphered URLs, and unsupported transforms must fail with a bounded actionable error rather than crash or execute Android APIs.
- Cancellation and process death: network, codec, JNI, temp files, foreground notification, and Room state must converge without orphaned jobs or partially imported tracks.
- Audio variation: Opus/AAC source, mono/stereo, changing PCM output format, unknown content length, and long duration must produce a playable non-empty MP3 or a clear unsupported-format error.
- Metadata races: editing or deleting the current track during playback/download must preserve the correct media ID/position and never delete a device-owned source file.

---

### Task 1: Persist Editable Track Metadata

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/model/Track.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackEntity.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackDao.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/data/AppDatabase.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackRepository.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryViewModel.kt`

**Interfaces:**
- Produces: `Track.lyrics: String`, `Track.sourceType: TrackSource`, `Track.sourceUrl: String?`, `Track.localFilePath: String?`.
- Produces: `TrackRepository.updateMetadata(uri: String, title: String, artist: String, lyrics: String, artwork: ByteArray?)`.
- Produces: `TrackRepository.importDownloaded(file: File, sourceUrl: String, title: String, artist: String, artwork: ByteArray?): Track`.

- [ ] **Step 1: Add schema fields and explicit migration**

Add the four spec columns, `TrackSource`, DAO metadata/source queries, and `MIGRATION_1_2` with exact defaults `''`, `DEVICE`, and `NULL`. Register the migration without destructive fallback.

- [ ] **Step 2: Separate import from user-owned display metadata**

Make repeated SAF imports refresh availability/duration without replacing a row's edited title, artist, artwork, or lyrics. Add app-owned file import and duplicate `sourceUrl` lookup.

- [ ] **Step 3: Make removal source-aware**

Delete `localFilePath` only for `YOUTUBE`; release persisted URI permission only for `DEVICE`; coordinate current-item removal through the existing playback connection.

- [ ] **Step 4: Expose edit state and save operation**

Add `editingTrack: StateFlow<Track?>`, `beginEdit(track)`, `cancelEdit()`, and `saveEdits(title, artist, lyrics, artwork)` to `LibraryViewModel`; trim title/artist, reject blank title, and map blank artist to `Unknown artist`.

- [ ] **Step 5: Verify and commit**

Run `./gradlew.bat :app:kspDebugKotlin :app:compileDebugKotlin` and inspect the generated Room schema SQL/logs for a clean v1→v2 migration. Commit `feat: persist editable track metadata`.

### Task 2: Add Track and Artwork Editors

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/TrackEditorSheet.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/artwork/ArtworkCropDialog.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/artwork/ArtworkProcessor.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`

**Interfaces:**
- Consumes: Task 1 edit state and `saveEdits`.
- Produces: `ArtworkProcessor.renderSquare(context: Context, uri: Uri, transform: ArtworkTransform): ByteArray` and `ArtworkTransform(scale: Float, offsetX: Float, offsetY: Float, quarterTurns: Int)`.

- [ ] **Step 1: Add the row overflow action and metadata sheet**

Add `Edit track` and existing removal behavior to a menu that does not trigger row playback. Build title, artist, lyrics, artwork, cancel, and save controls with draft state keyed by track URI.

- [ ] **Step 2: Add photo selection and crop dialog**

Use Android Photo Picker, decode a bounded orientation-corrected preview, and open a square crop dialog supporting pan, pinch zoom, 90° rotate, reset, cancel, and apply.

- [ ] **Step 3: Render bounded artwork off the UI thread**

Render a 640×640 JPEG, reduce quality until at most 512 KiB, handle unsupported/oversized images without replacing the draft, and recycle intermediate bitmaps.

- [ ] **Step 4: Verify interaction and commit**

Run Compose compilation and manually inspect previews/device layout for small screens and keyboard insets. Commit `feat: edit track details and artwork`.

### Task 3: Display Lyrics and Live Metadata

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/playback/PlaybackConnection.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/PlayerViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/NowPlayingScreen.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/MiniPlayer.kt`

**Interfaces:**
- Consumes: Task 1 track fields.
- Produces: player display metadata that refreshes by stable media ID without resetting current position.

- [ ] **Step 1: Reconcile edited queue metadata**

When a track row changes but media IDs/order remain stable, replace only changed MediaItems and preserve current ID, position, play state, and prepared state.

- [ ] **Step 2: Add `LYRICS / GLYPH` selector**

Keep playback controls reachable in both modes; make lyrics vertically scrollable; show `No lyrics added` and an edit route/action when blank.

- [ ] **Step 3: Verify playback continuity and commit**

Build, then manually edit the playing track and confirm title/artist/artwork/lyrics update without seeking or pausing. Commit `feat: show lyrics and live track edits`.

### Task 4: Implement the Clean-Room Public Video Extractor

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadModels.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/YoutubeUrl.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/YoutubeExtractor.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/PlayerScriptResolver.kt`

**Interfaces:**
- Produces: `YoutubeUrl.parse(raw: String): Result<YoutubeVideoId>`.
- Produces: `YoutubeExtractor.extract(videoId: YoutubeVideoId): ExtractedAudio`.
- Produces: `ExtractedAudio(videoId, title, artist, durationMs, thumbnailUrl, streamUrl, mimeType, bitrate, contentLength, requestHeaders)`.
- Produces: bounded `DownloadFailure` categories used by UI and Worker.

- [ ] **Step 1: Add permissive dependencies**

Pin OkHttp, kotlinx.serialization JSON, and `app.cash.quickjs:quickjs-android:0.9.2`; inspect Gradle dependency licenses and fail the task if any GPL component appears.

- [ ] **Step 2: Parse and normalize supported URLs**

Accept `youtube.com/watch?v=`, `music.youtube.com/watch?v=`, `m.youtube.com/watch?v=`, and `youtu.be/`; require an 11-character video ID; reject bare IDs, playlists without a video, non-HTTPS hosts, and non-YouTube lookalikes.

- [ ] **Step 3: Parse bounded public player responses**

Fetch with timeouts and size limits, extract only documented JSON-shaped page state needed for metadata/streaming formats, select highest-bitrate supported audio, and return explicit unavailable/live/restricted/changed-response failures.

- [ ] **Step 4: Resolve ciphered URLs in an isolated JS runtime**

Fetch only the player script URL from the same YouTube origin, cap size/time, locate the required transform entry point using independently authored structural parsing, evaluate only the minimal transform closure in QuickJS, expose no native bridge, and validate the resulting HTTPS CDN URL.

- [ ] **Step 5: Perform static abuse review and commit**

Confirm every response/script/read limit, redirect allowlist, URL host check, JS timeout, cache bound, and error mapping is present. Compile and commit `feat: extract public YouTube audio streams`.

### Task 5: Build the LGPL MP3 Encoding Pipeline

**Files:**
- Create: `scripts/download-lame.ps1`
- Modify: `.gitignore`
- Create: `app/src/main/cpp/CMakeLists.txt`
- Create: `app/src/main/cpp/LameEncoderJni.cpp`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/LameEncoder.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/AndroidAudioTranscoder.kt`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- Produces: `LameEncoder(sampleRate: Int, channels: Int, quality: Int)` with `encode`, `flush`, and idempotent `close`.
- Produces: `AndroidAudioTranscoder.transcode(input: File, output: File, onProgress: (Float?) -> Unit)`.

- [ ] **Step 1: Pin and acquire LAME reproducibly**

Download a reviewed official LAME source release with a fixed SHA-256, retain `COPYING`, keep generated/vendor source ignored, and document the exact source URL and checksum.

- [ ] **Step 2: Configure Android native builds**

Install/pin the required NDK and CMake in the local SDK, compile only `arm64-v8a` for the Nothing Phone target, build LAME as a named shared library, and expose a minimal JNI bridge with checked handles and buffer sizes.

- [ ] **Step 3: Implement decode-to-PCM and encode-to-MP3**

Use `MediaExtractor`/`MediaCodec`, react to output-format changes, support mono/stereo PCM 16-bit, apply backpressure, release every codec/extractor/native handle in `finally`, and write to a temp output only.

- [ ] **Step 4: Verify native artifact and commit**

Build the APK, inspect it for `arm64-v8a/libmp3lame.so` and the JNI library, confirm there are no GPL native libraries, and transcode a locally owned short Opus/AAC sample on the target device when available. Commit `feat: add LGPL MP3 transcoding`.

### Task 6: Orchestrate Foreground Downloads and Import

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadTrackWorker.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/DownloadCoordinator.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/download/AudioStreamDownloader.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackRepository.kt`

**Interfaces:**
- Produces: `DownloadCoordinator.enqueue(url: String): UUID`, `cancel(id: UUID)`, and `observe(): Flow<DownloadUiState>`.
- Consumes: Tasks 1, 4, and 5 interfaces.

- [ ] **Step 1: Add WorkManager and foreground notification configuration**

Declare internet/notification/foreground permissions and service types required at API 33–36; create a download channel and cancellation PendingIntent.

- [ ] **Step 2: Implement unique staged work**

Serialize jobs, publish `PREPARING/DOWNLOADING/CONVERTING/IMPORTING/COMPLETE/FAILED/CANCELLED`, propagate progress, and preserve a retryable normalized URL without storing cookies or credentials.

- [ ] **Step 3: Make file operations atomic and cancellation-safe**

Use per-job temp directories, bounded downloads, free-space preflight, validated final MP3, atomic move, Room import before cleanup, and idempotent cancellation/process-restart recovery.

- [ ] **Step 4: Verify lifecycle and commit**

Build and manually inspect WorkManager state transitions, cancellation cleanup, duplicate URL behavior, and notification behavior. Commit `feat: download and import offline tracks`.

### Task 7: Add the Download Experience

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/download/DownloadTrackSheet.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`

**Interfaces:**
- Consumes: Task 6 `DownloadCoordinator` and Task 4 URL validation/errors.

- [ ] **Step 1: Add the link action and URL sheet**

Add a distinct header action, supported URL validation, `Best available → high-quality MP3`, the rights notice, and a disabled submit action until valid.

- [ ] **Step 2: Render all durable job states**

Show stage, progress/indeterminate bar, title when known, cancel, retry, success, and category-specific failures without exposing raw exceptions.

- [ ] **Step 3: Surface the imported result**

After Room confirms the inserted track, close or complete the sheet, clear stale job state, and make the new row visible without resetting current playback.

- [ ] **Step 4: Verify UI and commit**

Compile, inspect dark theme/insets/keyboard behavior, and manually exercise invalid URL, cancellation, retry, and duplicate URL. Commit `feat: add in-app audio download flow`.

### Task 8: Compliance, Documentation, and Release Verification

**Files:**
- Modify: `README.md`
- Create: `THIRD_PARTY_NOTICES.md`
- Modify: `docs/device-verification.md`
- Modify: `app/src/main/res/values/strings.xml` if notices are localized there

**Interfaces:**
- Consumes: all prior tasks.

- [ ] **Step 1: Document scope and licenses**

Document public-authorized-content-only use, unsupported cases, app-owned storage deletion on uninstall, clean-room implementation, QuickJS/Apache notices, LAME/LGPL source and relink instructions, and Nothing's separate SDK terms.

- [ ] **Step 2: Run the complete static/build gate**

Run `./gradlew.bat clean :app:lintDebug :app:assembleDebug`, `git diff --check`, dependency-license inspection, APK permission/native-library inspection, and confirm zero automated test files were added.

- [ ] **Step 3: Run the manual device matrix**

Upgrade an installed v1 APK, edit all metadata fields and artwork, play lyrics/Glyph modes, download an authorized public video, cancel/retry another, test network loss/unavailable/duplicate/low-storage paths, and verify background notification/playback behavior.

- [ ] **Step 4: Produce and record the APK**

Copy the verified APK to the user-facing outputs folder, calculate SHA-256, update versionCode/versionName, and record any device-only limitations that could not be exercised.

- [ ] **Step 5: Final review and commit**

Review the whole branch against the spec and commit `docs: document track editing and audio downloads`.
