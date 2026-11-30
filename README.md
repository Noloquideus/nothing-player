# Nothing Player

Nothing Player is a local MP3 player built specifically for the **Nothing Phone (4a) Pro**. It analyzes the audio played by the app and renders Beat, Bass, Wave, or Spectrum animations on the phone's real 13×13 Glyph Matrix through Nothing's official Glyph Matrix SDK.

## MVP features

- Import multiple MP3 files through Android's system document picker.
- Persist file access and track metadata between launches.
- Background playback through Media3 with play, pause, seek, previous, and next controls.
- Four hardware Glyph effects: Beat, Bass, Wave, and Spectrum.
- Glyph intensity and enabled controls.
- A Nothing-inspired dark UI with red accents.
- Safe fallback: playback remains available when Glyph hardware is unsupported.

## Requirements

- Nothing Phone (4a) Pro (`Glyph.DEVICE_25111p`).
- Android 16 / API 36; application minimum SDK is 33 because the official vendor AAR declares API 33.
- Nothing system build `20250801` or newer for direct `setAppMatrixFrame` support.
- JDK 17 and Android SDK Platform 36 with Build Tools 36.0.0.
- PowerShell for the deterministic vendor SDK download script.

## Build

The proprietary Glyph Matrix AAR is intentionally not committed. The script downloads the exact official artifact pinned to commit `999b1143a6bff0dd79db11d21b92c15c56a346b1` and verifies SHA-256 before placing it in `app/libs`.

```powershell
.\scripts\download-glyph-sdk.ps1
.\gradlew.bat :app:lintDebug :app:assembleDebug
```

The installable APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Enable Glyph development mode

Connect the phone with USB debugging enabled and run:

```powershell
adb shell settings put global nt_glyph_interface_debug_enable 1
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug manifest uses Nothing's documented `NothingKey=test`. Debug mode is automatically disabled by Nothing OS after 48 hours and must then be enabled again. Android 16 no longer requires a production Nothing API key, but the metadata remains for compatibility.

## How to use

1. Open Library and tap the red plus button.
2. Select one or more MP3 files and allow persisted access.
3. Start a track and grant microphone/audio-recording permission when prompted. The permission is required by Android's `Visualizer`; the app does not record or store microphone audio.
4. Open Glyph Studio, select an effect, and adjust intensity.
5. Keep the application visible while using the physical Glyph Matrix.

## Platform limitations

- Nothing's direct app Matrix API works only while the app is visible. Audio continues in the Media3 foreground service, but Glyph output is cleared when the app is backgrounded or playback pauses.
- A Glyph Toy opened from the system carousel has higher priority and can temporarily override app output.
- Phone (3) and legacy segmented Glyph devices are outside this MVP's supported hardware target.
- Physical Glyph behavior cannot be validated on a generic emulator; use the checklist in [`docs/device-verification.md`](docs/device-verification.md).

## Privacy

Nothing Player has no network permission, account, analytics, or cloud backend. Imported tracks stay on the device. It requests access only to files explicitly selected through Android's document picker.

## Vendor SDK

The Glyph Matrix SDK is owned and distributed by Nothing. Review the upstream terms and documentation before redistribution: [Nothing GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

## License

Application source code is available under the MIT License. Nothing's vendor SDK is not covered by this repository's license.
