# Waveform seekbar and playback smoothness

## Intent

Replace the standard seek slider with a Nothing-style waveform seekbar and reduce playback/UI jank on real devices, including when Glyph hardware is disabled.

## Scope

- Draw a lightweight cached waveform in the player screen; render played bars red and remaining bars gray.
- Keep drag preview local and send one Media3 seek when the gesture ends.
- Avoid blocking the main thread or decoding audio during Compose recomposition.
- Preserve existing queue, repeat, lyrics, and Glyph behavior.

## Approach

The waveform uses a deterministic, cached envelope derived from the track identity and duration. This avoids an audio decoder on the UI thread and gives stable visuals for every local/imported track. A Canvas composable owns gesture state and delegates the final position to the existing `PlayerViewModel.seekTo` API. Playback state publication remains bounded and persistence is already coalesced.

## Non-goals

- No new audio engine, external waveform dependency, or tests.
- No changes to Glyph hardware control or permissions.

## Acceptance

The waveform responds continuously while dragging, seeks once on release, does not crash when Glyph is disabled, and the app builds/lints and runs on the connected phone without fatal playback errors.
