# Phone (4a) Pro device verification

Use this checklist on a physical Nothing Phone (4a) Pro running system build `20250801` or newer. These are manual acceptance checks, not automated tests.

## Setup

- [ ] Run `scripts/download-glyph-sdk.ps1` and confirm checksum verification succeeds.
- [ ] Run `adb shell settings put global nt_glyph_interface_debug_enable 1`.
- [ ] Install `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] Confirm Nothing OS shows the Glyph SDK activation notification.

## Library and persistence

- [ ] With an empty database, Library shows the import call to action without crashing.
- [ ] Import several MP3 files in one selection.
- [ ] Confirm title, artist, duration, and embedded artwork appear when present.
- [ ] Confirm missing tags fall back to filename and “Unknown artist”.
- [ ] Restart the app and confirm the imported library remains available.
- [ ] Revoke or remove one selected document and confirm other tracks remain usable while the missing file is marked unavailable.

## Playback

- [ ] Tap a track and confirm playback starts at the selected queue item.
- [ ] Verify play/pause, seeking, previous, and next.
- [ ] Background the app and confirm audio continues with a media notification.
- [ ] Return to the app and confirm position/current-track state catches up.

## Glyph Matrix

- [ ] Deny `RECORD_AUDIO` once and confirm playback continues while Glyph Studio explains the missing permission.
- [ ] Grant `RECORD_AUDIO`, play a track, and confirm the Matrix begins responding.
- [ ] Verify Beat produces transient center pulses.
- [ ] Verify Bass emphasizes low-frequency rings/blocks.
- [ ] Verify Wave traces the waveform across the Matrix.
- [ ] Verify Spectrum displays frequency bars.
- [ ] Move the intensity slider from low to high and confirm hardware brightness changes without changing audio volume.
- [ ] Disable Glyph and confirm the Matrix clears immediately.
- [ ] Pause playback and confirm the last frame does not remain frozen.
- [ ] Background/lock the app and confirm the Matrix clears while audio continues.
- [ ] Open a system Glyph Toy and confirm its higher-priority override does not stop audio or crash the app.

## Compatibility states

- [ ] On a non-Nothing device/emulator, confirm playback works and Glyph Studio reports unsupported hardware.
- [ ] On firmware older than `20250801`, confirm Glyph Studio asks for a system update rather than attempting direct rendering.
- [ ] Re-enable Glyph debug mode after its 48-hour expiry and confirm the app reconnects on the next playback session.
