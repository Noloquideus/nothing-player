# Nothing Player visual redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Rework the app screens to match the supplied Nothing Player references while preserving playback and metadata behavior.

**Architecture:** Keep existing Compose routes and view models. Add shared visual primitives and refactor screen composables to consume them; no data or playback changes.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, existing Nothing Player theme and Gradle build.

**Spec:** `docs/superpowers/specs/2026-12-05-nothing-player-visual-redesign-design.md`

## Global Constraints

- Preserve existing MP3, metadata, lyrics/LRC, queue, Glyph and equalizer flows.
- Canvas `#101010`; surfaces `#1C1C1C` / `#2B2B2B`; accent `#FF3933`; text `#F4F4F4`.
- No automated tests; verify with Gradle build/lint and connected-device launch.

## Review Focus

- Long titles and artist names must remain readable without colliding with controls.
- Bottom sheets must respect safe areas and remain scrollable on the phone display.
- Selected Glyph/EQ modes must be visually distinct using the red accent.
- Now Playing must keep lyrics/LRC and Glyph switching functional.
- Existing routes must keep their back behavior and playback state.

### Task 1: Shared visual language

**Files:** `ui/theme/Color.kt`, `ui/theme/Type.kt`, `ui/theme/Theme.kt`, `ui/components/ScreenChrome.kt`

- [ ] Align colors, typography roles and spacing primitives with the spec.
- [ ] Expose reusable compact header, technical label and surface helpers.
- [ ] Compile the app.

### Task 2: Secondary screens

**Files:** `ui/player/NowPlayingScreen.kt`, `ui/glyph/GlyphStudioScreen.kt`, `ui/equalizer/EqualizerScreen.kt`, `ui/library/ArtistSheet.kt`, `ui/library/CreateSongSheet.kt`, `ui/library/TrackEditorSheet.kt`, `ui/download/DownloadTrackSheet.kt`

- [ ] Replace generic Material hierarchy with the shared Nothing Player hierarchy.
- [ ] Apply compact controls, active red states and readable content typography.
- [ ] Keep all existing callbacks and state flows unchanged.

### Task 3: Library visual pass

**Files:** `ui/library/LibraryScreen.kt`, `ui/components/MiniPlayer.kt`

- [ ] Preserve the Library layout and data flow while tightening header, tabs, row density, mini-player and bottom navigation.
- [ ] Keep long-press reorder and current-track continuity intact.

### Task 4: Verification and handoff

- [ ] Run `:app:compileDebugKotlin :app:lintDebug :app:assembleDebug`.
- [ ] Install the APK on the connected phone, launch it, and inspect logcat for fatal crashes.
- [ ] Capture refreshed screen screenshots and update the catalog.
- [ ] Commit and push the redesign.
