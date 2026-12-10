# Glyph Studio 2.0 Implementation Plan

> **For agentic workers:** Implement task-by-task and verify each task before moving on. The user explicitly requested no tests; verification uses compilation, APK installation, and device inspection instead of adding test files.

**Goal:** Add nine audio-reactive Glyph modes and a persistent 13×13 custom preset editor with selectable reaction sources.

**Architecture:** Keep built-in modes in `GlyphMode` and `GlyphFrameRenderer`. Store custom presets as JSON in a dedicated Preferences DataStore. Extend the audio engine to render either a built-in mode or a selected custom mask modulated by waveform/FFT data, while leaving the existing controller lifecycle and brightness policy unchanged.

**Tech Stack:** Kotlin, Jetpack Compose, Android Preferences DataStore, kotlinx.serialization JSON, Android `Visualizer`, Nothing Glyph Matrix SDK.

**Spec:** `docs/superpowers/specs/2026-12-10-glyph-custom-presets-design.md`

## Global Constraints

- Matrix output remains monochrome 13×13 brightness values.
- Existing built-in modes and track overrides remain available.
- Existing Glyph lifecycle, 33 ms throttling, battery saver, night dimming, and permission behavior remain unchanged.
- No cloud sync, accounts, or tests are added.

## Review Focus

- Empty or malformed DataStore JSON must fall back to an empty custom-preset list.
- A custom mask with no lit cells must still render safely without crashing or producing invalid brightness values.
- Deleting the selected custom preset must fall back to `BEAT` and clear the selected ID.
- Changing the selected custom reaction must take effect without restarting playback.
- Pausing/resuming playback must preserve the selected custom preset and Glyph session.

---

### Task 1: Model and persistence

**Files:**
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/CustomGlyphPreset.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphPresetRepository.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphSettings.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphSettingsRepository.kt`

**Interfaces:**
- `enum class GlyphReaction { STATIC, BEAT, BASS, SPECTRUM, WAVE, PULSE }`.
- `@Serializable data class CustomGlyphPreset(id: String, name: String, mask: List<Float>, reaction: GlyphReaction, sensitivity: Float, smoothing: Float)`.
- `GlyphPresetRepository.presets: Flow<List<CustomGlyphPreset>>`, plus suspend `upsert`, `delete`, and `get(id)` operations.
- `GlyphSettings.customPresetId: String?`; repository method `setCustomPresetId(id: String?)`.

- [ ] Implement JSON serialization with validation for exactly 169 mask cells and clamped numeric values.
- [ ] Make malformed or missing JSON produce an empty list and preserve all existing settings defaults.
- [ ] Verify with `:app:assembleDebug` after the model compiles.

### Task 2: Built-in renderers and custom modulation

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphMode.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphFrameRenderer.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/AudioReactiveEngine.kt`

**Interfaces:**
- Add `HEARTBEAT`, `VINYL`, `BLACK_HOLE`, `RAIN`, `FIREWORKS`, `DNA`, `EQUALIZER`, `PROGRESS`, and `BASS_DROP` to `GlyphMode`.
- Add `GlyphFrameRenderer.custom(preset, waveform, fft, size = 13): GlyphFrame`.
- Extend `AudioReactiveEngine.start` to accept an optional `CustomGlyphPreset?` while preserving the built-in mode call path.

- [ ] Implement distinct 13×13 algorithms for each new mode using the existing FFT/waveform inputs.
- [ ] Implement custom reactions: static mask, low-frequency energy, bass energy, per-column spectrum, waveform position, and broad pulse energy.
- [ ] Apply sensitivity and smoothing before the existing global intensity/power/night multipliers.
- [ ] Verify compilation and inspect generated frames through the existing Glyph Studio preview.

### Task 3: Coordinator integration

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/glyph/GlyphCoordinator.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/NothingPlayerApplication.kt`

**Interfaces:**
- `GlyphCoordinator` consumes `GlyphPresetRepository.presets` and `GlyphSettings.customPresetId`.
- The coordinator resolves the selected custom preset first; if absent, it uses the existing built-in mode and track override behavior.

- [ ] Combine selected settings and preset flows without changing the existing active/session predicates.
- [ ] Restart only the audio renderer when the selected preset or its parameters change; do not close the Glyph system session during ordinary pauses.
- [ ] Fall back to `BEAT` when the selected preset is deleted or unavailable.
- [ ] Build and verify no regressions in the existing Glyph lifecycle.

### Task 4: View-model and editor UI

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/GlyphViewModel.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/GlyphStudioScreen.kt`
- Create: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/CustomGlyphPresetEditor.kt`

**Interfaces:**
- View-model exposes `presets`, `selectCustomPreset`, `saveCustomPreset`, `deleteCustomPreset`, and `clearCustomPresetSelection`.
- Editor accepts an optional existing preset and returns a validated `CustomGlyphPreset` through a save callback.

- [ ] Add the nine built-in modes to the existing tile grid with labels matching the reference.
- [ ] Add a custom-preset section and `CREATE PRESET` action.
- [ ] Implement a touch-friendly 13×13 grid supporting tap and drag painting, clear, name, reaction, sensitivity, and smoothing.
- [ ] Show the live matrix preview for both built-in and custom selections; preserve existing permission and enable controls.
- [ ] Ensure deleting a preset immediately selects `BEAT` if it was active.

### Task 5: Device verification and handoff

**Files:**
- Modify: `docs/superpowers/specs/2026-12-10-glyph-custom-presets-design.md` only if implementation decisions materially change.

- [ ] Run `./gradlew.bat --no-daemon :app:assembleDebug`.
- [ ] Install the APK to the connected Nothing device with ADB.
- [ ] Verify the nine new tiles, create/save/select/delete flow, and live custom reaction while a track plays.
- [ ] Confirm no temporary diagnostic logging remains in Glyph code.
- [ ] Commit the implementation with a focused message and report the APK path.
