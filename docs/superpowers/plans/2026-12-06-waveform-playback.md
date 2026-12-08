# Waveform seekbar and playback smoothness Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Add a responsive waveform seekbar and reduce UI work that makes playback feel laggy.

**Architecture:** Keep waveform drawing in a focused Compose component with memoized bars and local drag state. Reuse the existing Media3 seek API once per completed gesture; avoid audio decoding and additional dependencies.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Media3, Android Canvas.

**Spec:** `docs/superpowers/specs/2026-12-06-waveform-playback-design.md`

## Global Constraints

- Do not add automated tests.
- Glyph control remains independent of seeking.
- Keep the existing Nothing monochrome/red visual language.

## Review Focus

- Empty track/duration: waveform disabled and no divide-by-zero.
- Short tracks: minimum bar count remains usable.
- Drag cancellation/track changes: no stale seek is sent to a different track.
- Glyph disabled: seek path remains functional without Glyph calls.
- Recomposition: waveform bars are not regenerated every position tick.

### Task 1: Waveform seekbar component

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/WaveformSeekBar.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/NowPlayingScreen.kt`

- [ ] Implement a Canvas waveform with memoized bars, local drag preview, and one `onSeekFinished` callback.
- [ ] Replace the Material Slider and preserve duration labels and disabled state.
- [ ] Build and lint the debug variant.

### Task 2: Device verification and delivery

**Files:**
- No new production files.

- [ ] Install the debug APK on the connected device.
- [ ] Exercise a long waveform swipe and inspect logcat for fatal app errors.
- [ ] Commit and push the implementation.
