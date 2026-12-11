# On-demand Whisper.cpp models Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Let a user download, manage, and use a Whisper.cpp model only when they explicitly choose offline LRC generation.

**Architecture:** A model registry/store owns model files and preferences. A foreground WorkManager worker downloads a selected model with resumable `.part` storage. A second worker path decodes the track to a temporary WAV, runs the whisper-android AAR, and writes timestamped LRC to Room.

**Tech Stack:** Kotlin, Jetpack Compose, WorkManager, OkHttp, Android MediaExtractor/MediaCodec, `dev.ffmpegkit-maintained:whisper-android:1.0.0`.

**Spec:** `docs/superpowers/specs/2026-12-11-on-demand-whisper-models-design.md`

## Global Constraints

- Download only after explicit user action.
- Store models privately in `filesDir/whisper-models`.
- Do not commit model binaries.
- Keep the user-visible UI in the existing Nothing Player dark/red style.
- Do not add tests.

## Review Focus

- Interrupted download: partial file remains resumable and never appears as an installed model.
- Server without range support: worker restarts from zero safely.
- Model deletion: only the selected app-private model file is removed.
- Content URI audio: it is materialized to a temporary MP3 before decoding.
- Large-model inference: work runs off the main thread and releases native model resources.

### Task 1: Model registry and resumable download

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/WhisperModel.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/WhisperModelStore.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/WhisperModelDownloadWorker.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/WhisperModelCoordinator.kt`

- [ ] Define model metadata, private storage, selected-model preference, and atomic install/delete operations.
- [ ] Implement foreground OkHttp download with HTTP range resume and WorkManager progress/error data.
- [ ] Add coordinator methods to enqueue, observe, and cancel model downloads.

### Task 2: Offline transcription

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/GenerateLyricsWorker.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/WhisperAudioConverter.kt`

- [ ] Add the free whisper-android AAR.
- [ ] Decode MP3 to 16 kHz mono PCM WAV with Android media APIs.
- [ ] Run whisper.cpp with the installed model, convert segments to LRC, and release native resources.

### Task 3: Lyrics UI and ViewModel wiring

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/LyricsSource.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/lyrics/LyricsGenerationCoordinator.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/PlayerViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/NowPlayingScreen.kt`

- [ ] Expose selected model, installed status, progress, and delete/download actions.
- [ ] Pass generation method/model to the worker and make Whisper use local work without a network constraint.
- [ ] Add a compact model manager card to Lyrics with model picker, download progress, and delete action.

### Task 4: Verification

- [ ] Run `git diff --check`.
- [ ] Run `./gradlew.bat :app:assembleDebug`.
- [ ] Install the APK on the connected device and inspect startup/logcat for fatal crashes.
- [ ] Commit the implementation.
