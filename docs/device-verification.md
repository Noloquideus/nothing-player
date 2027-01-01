# Phone (4a) Pro device verification

Use this checklist on a physical Nothing Phone (4a) Pro running system build `20250801` or newer. These are manual acceptance checks, not automated tests.

## Setup

- [ ] Run `scripts/download-glyph-sdk.ps1` and confirm checksum verification succeeds.
- [ ] Run `adb shell settings put global nt_glyph_interface_debug_enable 1`.
- [ ] Install `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] Confirm Nothing OS shows the Glyph SDK activation notification.
- [ ] Install version 0.1 first, import a track, then run `adb install -r` with version 0.2 and confirm the Room migration preserves it.

## Library and persistence

- [ ] With an empty database, Library shows the import call to action without crashing.
- [ ] Import several MP3 files in one selection.
- [ ] Confirm title, artist, duration, and embedded artwork appear when present.
- [ ] Confirm missing tags fall back to filename and “Unknown artist”.
- [ ] Restart the app and confirm the imported library remains available.
- [ ] Revoke or remove one selected document and confirm other tracks remain usable while the missing file is marked unavailable.
- [ ] Edit title, artist, lyrics, and artwork; exercise crop, pan, zoom, rotation, and reset.
- [ ] Restart the app and confirm every edit persists without changing playback position.
- [ ] Remove a downloaded track and confirm its app-owned MP3 disappears; confirm a picker-imported source file remains untouched.

## Playback

- [ ] Tap a track and confirm playback starts at the selected queue item.
- [ ] Verify play/pause, seeking, previous, and next.
- [ ] Background the app and confirm audio continues with a media notification.
- [ ] Return to the app and confirm position/current-track state catches up.
- [ ] Switch between Lyrics and Glyph modes while playing and confirm both render without restarting the track.

## Authorized public-video download

Use only a public test video whose audio you own or are authorized to download.

- [ ] Paste an invalid or unsupported URL and confirm the submit action remains disabled with a clear message.
- [ ] Download an authorized ordinary public video and observe Preparing, Downloading, Converting, and Importing stages.
- [ ] Grant notification permission and confirm the foreground progress notification and Cancel action work while the app is backgrounded.
- [ ] Confirm the resulting MP3 appears once in Library with title, artist, thumbnail, and playable duration.
- [ ] Download the same URL again and confirm it is not duplicated.
- [ ] Cancel a second download during transfer; confirm no partial row or playable partial MP3 remains, then retry successfully.
- [ ] Disable the network during extraction/download and confirm a safe network failure with a retry action.
- [ ] Try an unavailable/private/age-restricted/live link and confirm it is rejected without asking for account credentials.
- [ ] Exercise low-storage behavior and confirm it fails before conversion without corrupting existing tracks.
- [ ] Kill and relaunch the app during queued/running work; confirm WorkManager restores a coherent state and cleanup occurs.
- [ ] Uninstall the app and confirm its private downloaded MP3 files are removed by Android.

## Glyph Matrix

- [ ] Verify that Auto detects Phone (4a) Pro, channel previews change when manually selecting another model, and returning to Auto restores the detected phone. Changing the profile affects Glyph only.
- [ ] Select the matching device, verify 13×13 or 25×25 Matrix output, or all documented zones for Phone (1), (2), (2a), (2a) Plus, (3a), (3a) Pro, (4a) and (4b).
- [ ] Verify each of the three built-in presets, copy one and create a custom native pattern. Select a single zone/pixel and confirm that no unrelated zone/pixel lights up.
- [ ] Select a mismatched device and confirm preview remains available while physical output stops; select the matching device again and confirm it reconnects. Phone (3a) Lite is preview-only.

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

Model identification uses the [Google Play device catalogue](https://storage.googleapis.com/play_public/supported_devices.csv) and hardware authorization remains gated by the [official Glyph SDK](https://github.com/Nothing-Developer-Programme/Glyph-Developer-Kit) / [Glyph Matrix SDK](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit). The vector rear panels are illustrative, channel-indexed previews, not official product images. Phone (3a) Lite is preview-only; Phone (4c) has no documented Glyph interface and does not receive hardware frames.
