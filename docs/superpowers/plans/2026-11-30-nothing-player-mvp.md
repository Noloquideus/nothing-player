# Nothing Player MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship a buildable Android MVP that imports and plays local MP3 files and drives the real Nothing Phone (4a) Pro Glyph Matrix with four audio-reactive modes.

**Architecture:** A single Compose activity presents the library, now-playing, and Glyph Studio screens while a Media3 `MediaSessionService` owns playback. A shared audio-analysis pipeline turns `Visualizer` data into normalized frames consumed both by the Compose preview and an Activity-lifecycle-gated adapter around Nothing's official Glyph Matrix SDK.

**Tech Stack:** Kotlin, Android API 36, Jetpack Compose Material 3, Navigation Compose, Media3 ExoPlayer/Session, Room, DataStore, Android Visualizer, Nothing Glyph Matrix SDK 2.0.

**Spec:** `docs/superpowers/specs/2026-11-30-nothing-player-mvp-design.md`

## Global Constraints

- Target Nothing Phone (4a) Pro (`Glyph.DEVICE_25111p`) and query the runtime matrix length instead of hardcoding SDK defaults.
- Use `setAppMatrixFrame`/`closeAppMatrix`; direct matrix control requires Nothing system build `20250801+` and a visible Activity.
- Persist MP3 document URI grants; do not request broad `READ_MEDIA_AUDIO` access.
- Request `RECORD_AUDIO` only when enabling reactive Glyph analysis, and attach `Visualizer` only to a nonzero player audio-session ID.
- Music may continue in a Media3 playback foreground service, but matrix output stops on pause/end/disable or when the Activity is no longer visible.
- Do not add automated test sources or test tasks, per the user's explicit instruction. Verification is lint, compilation, APK assembly, dependency inspection, and manual/static requirement checks.
- Follow the supplied black/white/red visual direction; no fake screen-only Glyph substitute.
- Fetch `glyph-matrix-sdk-2.0.aar` from official commit `999b1143a6bff0dd79db11d21b92c15c56a346b1` and verify its recorded SHA-256 before compilation.

## Review Focus

- Revoked or unreadable document URI: keep the rest of the library usable and mark/remove only the unavailable item.
- Player audio-session ID changes: release the old `Visualizer`, attach only after a new nonzero ID, and never analyze global session 0.
- Non-Nothing/old-firmware device: playback remains usable and Glyph status explains unsupported/update-required state without SDK crashes.
- Activity backgrounding or playback pausing: immediately clear and close matrix output so the last frame cannot remain frozen.
- Empty library/invalid metadata: show a useful import state and safe title/artist/duration fallbacks rather than crashing.

---

### Task 1: Android foundation and vendor SDK integration

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`
- Create: `app/build.gradle.kts`
- Create: `app/proguard-rules.pro`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values/themes.xml`
- Create: `scripts/download-glyph-sdk.ps1`
- Create: `.gitignore`

**Interfaces:**
- Consumes: official AAR at the pinned commit.
- Produces: package `dev.noloquideus.nothingplayer`, application theme, manifest permissions/service declaration, and a verified local `app/libs/glyph-matrix-sdk-2.0.aar` dependency.

- [ ] **Step 1: Scaffold the Gradle Android application**

Configure Kotlin/Compose, compile/target SDK 36, minimum SDK 33 (required by the official Glyph Matrix AAR), Java 17, and dependencies for Compose, Navigation, Lifecycle, Media3, Room/KSP, DataStore, Coil, and the local AAR.

- [ ] **Step 2: Add the deterministic SDK download script**

Download the AAR from the exact official commit, compare SHA-256 to a constant obtained from that artifact, and fail without leaving a corrupt target file.

- [ ] **Step 3: Define manifest and resources**

Declare `RECORD_AUDIO`, media playback foreground-service permissions/type, Nothing's `com.nothing.ketchum.permission.ENABLE`, a `NothingKey=test` metadata value for debug development, launcher activity, and non-exported playback service.

- [ ] **Step 4: Verify the foundation**

Run the SDK downloader, `./gradlew.bat :app:dependencies`, and `./gradlew.bat :app:assembleDebug`. Expected: exit 0 and a debug APK.

- [ ] **Step 5: Commit**

Commit foundation, wrapper, resources, and download script as `chore: scaffold Nothing Player Android app`.

### Task 2: Persistent MP3 library and playback service

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackEntity.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackDao.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/data/AppDatabase.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/data/TrackRepository.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/playback/PlaybackService.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/playback/PlaybackConnection.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/model/Track.kt`

**Interfaces:**
- Produces: `TrackRepository.tracks: Flow<List<Track>>`, `suspend fun importUris(uris: List<Uri>)`, `suspend fun remove(uri: String)`, and `PlaybackConnection` state/commands for queue, play/pause, seek, previous, and next.

- [ ] **Step 1: Implement Room persistence and metadata extraction**

Persist canonical URI, title, artist, duration, and optional artwork bytes; extract with `MediaMetadataRetriever`, use filename/“Unknown artist” fallbacks, and preserve successful items if one URI fails.

- [ ] **Step 2: Implement persisted document imports**

Take persistable read grants for each selected URI, deduplicate by URI primary key, and expose unavailable-item state when access is later revoked.

- [ ] **Step 3: Implement Media3 playback**

Own ExoPlayer and `MediaSession` in `PlaybackService`, rebuild the queue from library tracks, expose a lifecycle-safe controller connection, and update position/duration/isPlaying/current-index flows.

- [ ] **Step 4: Verify library and playback compilation**

Run `./gradlew.bat :app:lintDebug :app:assembleDebug`. Inspect the merged manifest to confirm the service and permissions; inspect sources to confirm no `READ_MEDIA_AUDIO` and no session-0 Visualizer usage.

- [ ] **Step 5: Commit**

Commit as `feat: add local MP3 library and playback service`.

### Task 3: Audio-reactive frame engine and physical Glyph controller

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphMode.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphSettingsRepository.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphFrame.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphFrameRenderer.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/AudioReactiveEngine.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphController.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphCoordinator.kt`

**Interfaces:**
- Consumes: playback audio-session ID and playing state from `PlaybackConnection`; Activity visible state from `GlyphCoordinator.setAppVisible(Boolean)`.
- Produces: `GlyphSettingsRepository.settings: Flow<GlyphSettings>`, `AudioReactiveEngine.frames: StateFlow<GlyphFrame>`, and `GlyphController.status: StateFlow<GlyphStatus>`.

- [ ] **Step 1: Implement persisted mode/intensity/enabled settings**

Use DataStore defaults `BEAT`, intensity `0.75f`, enabled `true`; clamp intensity to `0f..1f`.

- [ ] **Step 2: Implement normalized 13×13 effect rendering**

Define immutable `GlyphFrame(width, height, brightness)` and render Beat center pulse, Bass rings/blocks, Wave trace, and Spectrum bars from waveform/FFT inputs with values clamped to `0f..1f`.

- [ ] **Step 3: Implement safe Visualizer lifecycle**

Request no global session, recreate only after nonzero session changes, emit a silent frame on pause/end, and recover from unsupported/effect initialization errors without affecting playback.

- [ ] **Step 4: Implement Nothing SDK lifecycle**

Initialize manager, register `Glyph.DEVICE_25111p` only in `onServiceConnected`, check runtime matrix length, send throttled raw frames with `setAppMatrixFrame`, and clear/close/uninitialize on all required lifecycle transitions.

- [ ] **Step 5: Verify engine/controller integration**

Run `./gradlew.bat :app:lintDebug :app:assembleDebug`; use bytecode/source inspection to confirm `setAppMatrixFrame`, `closeAppMatrix`, `DEVICE_25111p`, nonzero-session guard, and Activity visibility gating are present.

- [ ] **Step 6: Commit**

Commit as `feat: add audio reactive Glyph Matrix engine`.

### Task 4: Nothing-style Compose user interface

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/MainActivity.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/NothingPlayerApp.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Color.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Theme.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Type.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryViewModel.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/PlayerViewModel.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/NowPlayingScreen.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/GlyphViewModel.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/GlyphStudioScreen.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/MatrixPreview.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/MiniPlayer.kt`

**Interfaces:**
- Consumes: repository, playback, settings, frame, and status flows from Tasks 2–3.
- Produces: system document-picker import flow and navigable Library, Now Playing, and Glyph Studio screens.

- [ ] **Step 1: Build application composition and navigation**

Create dependencies once in `NothingPlayerApplication`, bind/unbind playback controller from lifecycle, and signal Activity visibility to Glyph coordination.

- [ ] **Step 2: Build Library screen**

Match the supplied dark Nothing aesthetic with red accents, multi-select MP3 import, search, empty/error states, track rows, current-track highlight, and mini-player.

- [ ] **Step 3: Build Now Playing screen**

Add artwork/matrix visual, metadata fallbacks, seek/progress, previous/play-pause/next, and a concise hardware Glyph status/control leading to Studio.

- [ ] **Step 4: Build Glyph Studio screen**

Render the same live frame in a 13×13 preview, four mode buttons, intensity slider, enable switch, runtime permission request, and statuses for unsupported/old firmware/background/overridden/error states.

- [ ] **Step 5: Verify UI and accessibility**

Run `./gradlew.bat :app:lintDebug :app:assembleDebug`; inspect Compose previews or layout output for empty, populated, playing, and unavailable-Glyph states; confirm interactive controls have content descriptions and adequate contrast/touch targets.

- [ ] **Step 6: Commit**

Commit as `feat: add Nothing style player interface`.

### Task 5: Documentation, release verification, and GitHub publication

**Files:**
- Create: `README.md`
- Create: `LICENSE`
- Create: `docs/device-verification.md`
- Modify: `.gitignore`

**Interfaces:**
- Consumes: completed app and Gradle tasks.
- Produces: install/setup instructions, physical-device checklist, verified debug APK, and public GitHub repository.

- [ ] **Step 1: Document setup and limitations**

Explain Android Studio/JDK/SDK prerequisites, vendor AAR download, Glyph debug command, permissions, Android 16/API 36 target, foreground-only matrix limitation, firmware `20250801+`, and APK location.

- [ ] **Step 2: Add manual device verification checklist**

Cover MP3 import/persistence, metadata fallbacks, queue controls, each effect, intensity, disable/clear, pause/background clear, permission denial, old firmware, non-Nothing fallback, and Glyph Toy override.

- [ ] **Step 3: Run fresh release verification**

Run `./gradlew.bat clean :app:lintDebug :app:assembleDebug` and verify exit 0. Inspect APK contents, dependency report, manifest, `git diff --check`, and ensure no test source directories/files were added.

- [ ] **Step 4: Perform independent code review and resolve important findings**

Review the final diff against the design, particularly SDK lifecycle, Android permission/service behavior, resource cleanup, and user-visible failure states; rerun the fresh verification after fixes.

- [ ] **Step 5: Create and push the public repository**

Create `Noloquideus/nothing-player`, set `origin`, push the main branch and tags if any, then verify the public repository URL and default branch.

- [ ] **Step 6: Commit**

Commit documentation/release adjustments as `docs: add setup and device verification guide` before pushing.

## Self-review result

- Spec coverage: every goal, explicit non-goal, lifecycle constraint, screen, and delivery requirement maps to Tasks 1–5.
- Step granularity: each step produces one reviewable subsystem or verification result; no implementation bodies are prescribed beyond pinned API calls/values.
- Type consistency: repository, playback, settings, frame, status, and visibility interfaces are introduced before UI consumption.
- Review focus: all five high-risk conditions are assigned to the task that owns their behavior and are repeated in the final physical-device checklist.
- Proportion: the plan fixes file ownership, interfaces, pinned SDK requirements, verification, and commits without transcribing implementation code.
