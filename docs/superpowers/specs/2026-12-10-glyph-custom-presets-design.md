# Glyph Studio 2.0: built-in and custom presets

## Intent

Expand Glyph Studio with the nine visual presets from the supplied reference and let users create their own 13×13 Glyph patterns that still react to music.

## Goals

- Keep all existing built-in modes.
- Add Heartbeat, Vinyl, Black Hole, Rain, Fireworks, DNA, Equalizer, Progress, and Bass Drop as audio-reactive modes.
- Add a user preset editor with a 13×13 drawing matrix.
- Let each custom preset use Static, Beat, Bass, Spectrum, Wave, or Pulse reaction.
- Persist custom presets locally and support selecting, editing, and deleting them.
- Preserve the current Glyph lifecycle, brightness policy, and 33 ms frame throttling.

## Non-goals

- No cloud sync or account system.
- No per-pixel color editing; the device matrix remains monochrome brightness.
- No change to the audio capture or Nothing Matrix SDK integration.

## Approaches considered

1. Replace the current modes with the nine reference presets. This matches the picture but removes existing user-facing modes, so it is rejected.
2. Add only static thumbnails. This is visually close but does not satisfy audio-reactive Glyph behavior, so it is rejected.
3. Add nine dynamic built-ins and a hybrid custom editor. This preserves existing behavior and gives users both recognizable presets and a way to draw their own shape. This is the selected approach.

## Design

`GlyphMode` receives the nine new built-in values. `GlyphFrameRenderer` maps each mode to a deterministic 13×13 algorithm using the existing waveform/FFT inputs. The editor stores a named 13×13 brightness mask plus a reaction type and sensitivity/smoothing values in Preferences DataStore as JSON. The selected custom preset is represented separately from built-in mode selection so existing track overrides remain compatible.

Glyph Studio shows built-in modes in the existing tile grid, followed by saved custom presets and a `CREATE PRESET` action. The editor supports tap/drag painting, clear, name, reaction selection, sensitivity, smoothing, preview, save, and delete. Custom frames are modulated from the selected reaction source before the existing global intensity, battery-saver, and night-mode multipliers are applied.

## Acceptance criteria

- All 18 built-in modes compile, appear in Glyph Studio, and render a distinct live frame.
- A user can draw, save, select, edit, and delete a custom preset without losing it after app restart.
- Custom presets react to the selected audio source while Static remains unchanged.
- Existing tracks, Glyph enable/disable, lifecycle handling, and system-service safety continue to work.
