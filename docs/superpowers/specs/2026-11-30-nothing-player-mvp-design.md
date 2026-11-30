# Nothing Player MVP — Design

## Intent

Build an Android music player for Nothing Phone (4a) Pro that plays MP3 files selected from the device and drives the real 13×13 Glyph Matrix in response to the currently playing audio. The visual direction follows the supplied monochrome Nothing-style mockups with red accents.

## Goals

- Import one or more local MP3 files through Android's system document picker and retain access across launches.
- Show a persistent local library with track metadata and playback state.
- Play, pause, seek, skip, and continue playback through a Media3 media session.
- Control the physical Glyph Matrix through Nothing's official Glyph Matrix SDK.
- Provide four selectable effects: Beat, Bass, Wave, and Spectrum.
- Provide intensity control and an explicit Glyph enabled switch.
- Degrade safely on non-Nothing devices: music playback remains available, while hardware controls clearly report that Glyph Matrix is unavailable.

## Non-goals for MVP

- Lyrics, album browsing, cloud streaming, playlists, equalizer, account system, downloads, or online metadata lookup.
- Legacy segmented Glyph hardware support.
- A fake on-screen replacement for hardware Glyph output. The small matrix view in settings is only a live configuration preview.
- Automated test files, per the user's explicit request.

## Constraints

- Target device is Nothing Phone (4a) Pro (`Glyph.DEVICE_25111p`), Android 16/API 36 class hardware, with a 13×13 Glyph Matrix.
- The official SDK permits direct app control only while the app is in the foreground. Audio may continue in the background, but the third-party Glyph animation must stop when the app loses foreground access.
- Audio-reactive data comes from Android's `Visualizer` attached to the Media3 player's nonzero audio session and requires runtime `RECORD_AUDIO` permission. Session changes recreate the analyzer; the global output session is not used.
- The official proprietary AAR will be fetched from a pinned commit in Nothing's public developer-kit repository and verified by checksum rather than committed as an unexplained binary.
- Direct app rendering requires Nothing system build `20250801` or newer. Older firmware is reported as update-required.

## Approaches considered

1. **Official Glyph Matrix SDK with direct frame rendering — selected.** Audio FFT/waveform data is converted into 13×13 brightness frames and sent with `setAppMatrixFrame`. This matches the target hardware and supports the requested effects.
2. **Legacy Glyph Developer Kit effects.** Better suited to older phones with individually indexed light strips and does not model the 4a Pro matrix correctly.
3. **Screen-only simulation.** Portable but does not satisfy the requirement for physical Glyph reaction and was explicitly rejected.

## Product design

### Library

- Header, import action, search field, track count, and a track list styled after the supplied mockup.
- The import action opens Android's multi-select document picker restricted to MP3/audio.
- Each row shows title, artist, duration, and optional embedded artwork; missing art uses a generated dot-matrix placeholder.
- A bottom mini-player exposes current track, progress, play/pause, and opens Now Playing.

### Now Playing

- Artwork/visual matrix panel, title, artist, seek bar, elapsed/total time, previous, play/pause, and next.
- A clear Glyph status control shows active, unavailable, permission needed, or foreground-only state.
- Navigation leads to Glyph Studio.

### Glyph Studio

- Live 13×13 preview driven by the same normalized frame data sent to the phone.
- Four modes:
  - **Beat:** transient pulse expanding from the center.
  - **Bass:** low-frequency energy rendered as rings/blocks.
  - **Wave:** waveform traced across the matrix.
  - **Spectrum:** frequency bars across the matrix.
- Intensity scales LED brightness without changing audio volume.
- Disabling Glyph immediately clears/closes the app matrix session.

## Architecture

- Single-activity Kotlin app using Jetpack Compose and Material 3.
- Media3 `MediaSessionService` owns ExoPlayer and the playback queue.
- Room stores persisted document URIs and lightweight track metadata.
- Repository exposes library and player state to lifecycle-aware ViewModels.
- `AudioReactiveEngine` converts Visualizer callbacks into device-independent normalized frames.
- `GlyphController` owns SDK initialization, device detection, registration after `onServiceConnected`, Activity-visible lifecycle gating, throttling, `setAppMatrixFrame` calls, `closeAppMatrix()`, and `unInit()` cleanup. Matrix output is never inferred from playback foreground-service status.
- `GlyphFrameRenderer` converts normalized effect frames into the 13×13 SDK data format; the Compose preview consumes the same frames.
- Runtime matrix length comes from `Common.getDeviceMatrixLength()`; raw output size is validated before sending and is 169 values on the target device.
- DataStore stores selected mode, intensity, and enabled state.

## Error handling and lifecycle

- Invalid, revoked, or unreadable URIs are marked unavailable and can be removed from the library.
- Unsupported devices never attempt SDK registration.
- SDK failures are surfaced as a compact status message and never interrupt playback.
- Matrix updates are frame-limited to avoid excessive binder traffic; the matrix is cleared when playback pauses/stops/ends, Glyph is disabled, or the app leaves the visible foreground.
- Media session and notification keep audio playback compliant with modern Android background execution rules.
- The manifest declares media-playback foreground-service permissions/type plus Nothing's Glyph permission. SAF grants provide file access, so broad `READ_MEDIA_AUDIO` access is not requested.
- A Glyph Toy can temporarily override direct app output; this is shown as an expected system-priority state rather than a playback failure.

## Delivery and verification

- Include setup instructions for Android Studio, SDK download, Glyph debug mode, permissions, and physical-device installation.
- Verify with Gradle clean/lint/assemble tasks and an APK build. No automated test sources or test task are added.
- Create a public GitHub repository under `Noloquideus` and push the verified source after local review.
