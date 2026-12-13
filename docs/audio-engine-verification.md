# Audio engine verification

## Implemented behavior

- Media3/ExoPlayer remains the playback engine.
- `pauseAtEndOfMediaItems = false` and skip-silence disabled preserve gapless
  transitions where the source format permits them.
- The setting formerly called crossfade is explicitly a **sequential fade**:
  the current player fades out and the next item fades in. It is not presented
  as overlapping two audio streams.
- ReplayGain track/album comments are read from local files when available and
  attenuated to unity to avoid positive-gain clipping.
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
2. Enable Track transition, set 2 seconds, and confirm the documented
   sequential fade (no two-track overlap).
3. Seek during the last five seconds, skip, enable shuffle and cycle repeat.
4. Set A/B points and confirm the loop; change speed and pitch while looping.
5. Connect/disconnect Bluetooth or USB audio and confirm playback continues,
   without a jump in Android system volume; confirm EQ remains attached.
6. Temporarily make a queue item unavailable and confirm one retry followed by
   an explanatory skip message.

The service now exposes a Media3 `MediaLibraryService` root and the current
queue for Android Auto/browser clients. Head-unit behavior still needs a
physical Android Auto validation run. True two-player overlap remains outside
this single-player engine and is intentionally not called crossfade.
