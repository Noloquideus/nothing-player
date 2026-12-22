# Audio engine verification

## Implemented behavior

- Media3/ExoPlayer remains the playback engine.
- `pauseAtEndOfMediaItems = false` and skip-silence disabled preserve gapless
  transitions where the source format permits them.
- Crossfade uses a second ExoPlayer. The next item is prepared at zero volume
  before the current item ends, both players are ramped in opposite directions,
  and the MediaSession player takes over at the secondary player's current
  position. This is a true overlapping crossfade.
- Smart Gain is opt-in. It uses complete, current measured Audio DNA integrated
  loudness and true peak. Track mode and estimated collection mode preserve
  source files, with a configurable target, a maximum +6 dB boost and an
  estimated -1 dBTP ceiling plus optional DSP headroom. Unknown or stale
  measurements leave the level unchanged. The per-player pre-DSP gain is
  independent of crossfade volume. It is not a true-peak limiter.
- DSP Battle decodes one local excerpt (up to 8 seconds), renders the same
  excerpt in two isolated in-process backends, and matches measured LUFS by
  attenuation only. Auditions use a separate AudioTrack only while the main
  players are paused. Android AudioFX is excluded from offline comparisons.
- Convolution Studio imports bounded mono/stereo WAV IRs into private storage,
  optionally resamples and attenuates the taps, and applies them only to the
  FIR engine after the EQ and before downstream effects. Original files stay intact.
- Signal Path observes source, decoded sink input, primary DSP, gain, actual
  AudioTrack configuration and reported route. Hardware mixer/codec/DAC stages
  are not inferred from matching sample rates.
- Pure Audio supports session-only requests for exact 16-bit mono/stereo PCM
  through a compatible USB mixer on Android 14+. It refuses unsupported routes
  and incompatible playback settings; format or route changes during bypass
  pause playback and restore normal processing. App-observed mixer and route
  confirmation do not measure internal DAC processing. Hardware volume may be
  required, so lower the external DAC/amplifier volume before enabling.
- Parametric mode exposes frequency, gain, Q, preamp and limiter settings. The
  Android DynamicsProcessing backend applies frequency/gain and its limiter;
  Q is retained for backends that expose a Q control because the platform
  `EqBand` API does not expose it on the supported devices.
- Existing Media3 audio focus, noisy-output handling, lock-screen controls,
  headset buttons and Bluetooth/USB output routing remain enabled. The DSP is
  reattached when Android reports an output-device change.
- Shuffle, repeat, A-B loop, speed, pitch, seek and queue operations are
  persisted/handled by the playback controller. Process restore restores the
  queue and position but does not start audio automatically.
- A failed item is retried once, then skipped at most once; the UI displays the
  reason instead of silently looping.

## Manual acceptance run

On the connected phone, verify this sequence with two local tracks:

1. Start track A, lock the screen, pause and resume from the media notification.
2. Enable Track transition, set 2 seconds, and confirm the actual overlapping crossfade without a volume jump.
3. Seek during the last five seconds, skip, enable shuffle and cycle repeat.
4. Set A/B points and confirm the loop; change speed and pitch while looping.
5. Connect/disconnect Bluetooth or USB audio and confirm playback continues,
   without a jump in Android system volume; confirm EQ remains attached.
6. Temporarily make a queue item unavailable and confirm one retry followed by
   an explanatory skip message.

The service now exposes a Media3 `MediaLibraryService` root and the current
queue for Android Auto/browser clients. Head-unit behavior still needs a
physical Android Auto validation run.
