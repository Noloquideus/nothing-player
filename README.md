# Nothing Player

Nothing Player is a local MP3 player with audio-reactive Glyph effects through Nothing's official SDK. Android automatically selects the recognized Nothing phone model; **Phone (4a) Pro** remains the fallback 13×13 preview. Choose another model manually in Settings → Appearance or Glyph Studio without changing audio or playback configuration. Windows offers the same model-specific previews, not hardware control.

| Device | Glyph hardware |
| --- | --- |
| Phone (4a) Pro | 13×13 Matrix |
| Phone (3) | 25×25 Matrix |
| Phone (1) / Phone (2) | 15 / 33 addressable zones |
| Phone (2a) / (2a) Plus | 26 zones |
| Phone (3a) / (3a) Pro | 36 zones |
| Phone (4a) / (4b) | 6 / 4 Glyph Bar zones |
| Phone (3a) Lite | Single-light preview only (no supported public SDK) |

Every non-default profile includes three built-in presets and a native matrix or zone editor. Older 13×13 custom presets remain portable. Physical output requires a matching phone, supported Nothing OS and foreground app access; older Android 14/15 firmware may require vendor SDK authorization. The preview is available regardless of hardware.

## Windows desktop (x64)

The same repository also contains a native Windows desktop app. See [Windows build and feature guide](desktop/README.md) for EXE/MSI and portable builds.

### Desktop gallery

Real Compose Desktop screens rendered offscreen against a fictional local library and simulated playback. No personal media or account data is included.

| Library | Now Playing |
| :---: | :---: |
| <img src="docs/screenshots/desktop-library.png" width="440" alt="Windows library"> | <img src="docs/screenshots/desktop-now-playing.png" width="440" alt="Windows now playing"> |
| **Queue** | **DSP Studio** |
| <img src="docs/screenshots/desktop-queue.png" width="440" alt="Windows queue"> | <img src="docs/screenshots/desktop-studio.png" width="440" alt="Windows DSP Studio"> |
| **Glyph Studio** | **Listening Wrapped** |
| <img src="docs/screenshots/desktop-glyph-studio.png" width="440" alt="Windows Glyph Studio"> | <img src="docs/screenshots/desktop-listening-wrapped.png" width="440" alt="Windows listening statistics"> |

## Chrome and Firefox browser companion

One extension codebase, two Manifest V3 packages. Control the running Windows player from the browser toolbar: artwork, transport, progress, synchronized lyrics, library search, queue, volume, saved DSP presets, and shortcuts to the desktop Studio and song recognition. Playback, recognition permissions and DSP stay in the Windows app; there is no duplicate music library, web audio interception or cloud relay.

| Chromium / Player | Firefox / Player | Library |
| :---: | :---: | :---: |
| <img src="docs/screenshots/browser-player.png" width="240" alt="Chromium mini player"> | <img src="docs/screenshots/browser-firefox-player.png" width="240" alt="Firefox mini player"> | <img src="docs/screenshots/browser-library.png" width="240" alt="Browser library search"> |
| **Queue** | **DSP Sound** | **Offline setup** |
| <img src="docs/screenshots/browser-queue.png" width="240" alt="Browser queue"> | <img src="docs/screenshots/browser-sound.png" width="240" alt="Browser sound presets"> | <img src="docs/screenshots/browser-offline.png" width="240" alt="Browser connection setup"> |

These screenshots use the production React components with a fictional, isolated fixture (rendered in Chromium and Firefox). [Extension installation, architecture and build guide](browser-extension/README.md).

1. Install Nothing Player for Windows v0.10.52 or later and open it. In Settings, choose **Enable browser connection**.
2. Download the matching Chrome or Firefox ZIP from [GitHub Releases](https://github.com/Noloquideus/nothing-player/releases/latest) and extract it.
3. Chrome: open `chrome://extensions`, enable Developer mode, select **Load unpacked** and choose the extracted directory. Firefox: open `about:debugging#/runtime/this-firefox`, select **Load Temporary Add-on**, choose `manifest.json`. Firefox temporary installs disappear on restart; these ZIPs are unsigned developer packages, not listings in the browser stores.
4. Open the extension. It connects only while the desktop bridge is enabled and Nothing Player is running.

## Connect · listen together and send files

Create a private room on Android or Windows, pair devices by QR/invitation, and listen together on a local Wi-Fi network. Guests follow the host timeline with independent volume and delay correction; explicitly allowed library transfers preserve local audio, artwork, available lyrics and Audio DNA with duplicate detection. Android supports a local-only hotspot; Windows uses its system mobile hotspot settings. See [Connect setup, security and limitations](docs/connect.md).

## Android home-screen widgets

Eight widget types, with ten layout variants. Add them from the Android launcher's widget picker. The renders below were captured on a Nothing Phone using the actual Android RemoteViews layouts and synthetic demo data; widget dimensions can vary by launcher.

### Compact widgets

| Music Control (2×2) | Vinyl (2×2) | Recognize (2×2) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/widgets/music-control-compact.png" width="180" alt="Music Control artwork widget"> | <img src="docs/screenshots/widgets/vinyl.png" width="180" alt="Vinyl record widget"> | <img src="docs/screenshots/widgets/recognize.png" width="180" alt="Recognize widget"> |
| Tap artwork to play or pause. | Record rotates during playback. | Recognize directly from the home screen with your selected style; tap again to stop. |
| **DSP Quick Switch (2×2)** | **Music Radar (2×2)** | **Audio DNA (compact)** |
| <img src="docs/screenshots/widgets/dsp-quick-switch.png" width="180" alt="DSP Quick Switch widget"> | <img src="docs/screenshots/widgets/music-radar.png" width="180" alt="Music Radar widget"> | <img src="docs/screenshots/widgets/audio-dna-compact.png" width="210" alt="Compact Audio DNA widget"> |
| Switch configured sound presets. | Discover a random local track or album. | View current track analysis. |

### Expanded widgets

| Music Control (expanded) | Audio DNA (expanded) |
| :---: | :---: |
| <img src="docs/screenshots/widgets/music-control-expanded.png" width="340" alt="Expanded Music Control widget"> | <img src="docs/screenshots/widgets/audio-dna-expanded.png" width="340" alt="Expanded Audio DNA widget"> |
| Playback controls, artwork and progress. | BPM, key, loudness, energy, bass and Glyph mode. |
| **Lyrics Live (4×2)** | **Listening Wrapped (4×2)** |
| <img src="docs/screenshots/widgets/lyrics-live.png" width="340" alt="Lyrics Live widget"> | <img src="docs/screenshots/widgets/listening-wrapped.png" width="340" alt="Listening Wrapped widget"> |
| Current and next synced lyric lines. | Today's listening time, top artist and hourly activity. |

Developers can regenerate the previews with `scripts/export-widget-gallery.ps1 -Serial <device-serial>` and a connected Android test device (PowerShell 7). If a newer debug app is already installed, set `APP_VERSION_CODE` to its version code or higher before building; the script never uninstalls or downgrades the app.

## MVP features

- Import multiple MP3 files through Android's system document picker.
- Download permitted YouTube audio in-app through the embedded yt-dlp/FFmpeg runtime and import the resulting MP3 automatically.
- Import public MP3Party links when the page exposes a direct audio file; access-controlled or unavailable pages are rejected.
- Edit per-track Glyph mode, intensity, and enabled state; automatic artwork and lyrics enrichment are attempted for imported audio.
- Artist identities and audio hashes are stored for artist search and duplicate detection.
- Edit a track's title, artist, artwork crop, and lyrics.
- Persist file access and track metadata between launches.
- Background playback through Media3 with play, pause, seek, previous, and next controls.
- Four hardware Glyph effects: Beat, Bass, Wave, and Spectrum.
- Eight hardware Glyph effects: Beat, Bass, Wave, Spectrum, VU Meter, Ripple, Starfield, and Dual Bars.
- Five-band in-app equalizer with Flat, Bass, Vocal, Rock, Electronic, and Custom presets.
- Free LRCLIB lyric search with candidate selection and editable import.
- Glyph intensity and enabled controls.
- A Nothing-inspired dark UI with red accents.
- Safe fallback: playback remains available when Glyph hardware is unsupported.
- A switchable Media3 EQ / Nothing-style DSP engine with preamp, limiter, compressor, bass and stereo controls.
- A real-time Signal Monitor with PCM peak meters, LUFS loudness, true peak, gain reduction and clipping status.

## Requirements

- Nothing Phone (4a) Pro (`Glyph.DEVICE_25111p`).
- Android 16 / API 36; application minimum SDK is 33 because the official vendor AAR declares API 33.
- Nothing system build `20250801` or newer for direct `setAppMatrixFrame` support.
- JDK 17 and Android SDK Platform 36 with Build Tools 36.0.0.
- PowerShell for the deterministic vendor download scripts.
- Stable Rust toolchain with the `aarch64-linux-android` target and Android NDK `29.0.14206865` for the upstream SotF and AutoEQ audio bridge.

## Build

The proprietary Glyph Matrix AAR and the LGPL LAME sources are intentionally not committed. The scripts download exact upstream artifacts and verify SHA-256 before building.

```powershell
.\scripts\download-glyph-sdk.ps1
.\scripts\download-lame.ps1
rustup target add aarch64-linux-android
.\gradlew.bat :app:lintDebug :app:assembleDebug
```

The installable APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Architecture

See [module boundaries and Desktop design](docs/architecture.md). Common JVM modules are built and tested separately from Android-specific adapters.

## Online listening

Browse connected streaming sources, import playlist metadata and resolve songs to available sources. See the [online library guide](docs/online-library.md) for supported exports, Spotify authorization and YouTube playlist import.

## Changelog and releases

`CHANGELOG.md` is maintained continuously on `main`. Every user-visible change is added under `Unreleased` and grouped as **Added**, **Changed**, **Fixed**, or **Removed**. When a release is created, the `Unreleased` section is renamed to the release version and date, then a new empty `Unreleased` section is added above it. A release tag and GitHub release are created only when explicitly requested; ordinary pushes do not publish a release.

## Enable Glyph development mode

Connect the phone with USB debugging enabled and run:

```powershell
adb shell settings put global nt_glyph_interface_debug_enable 1
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug manifest uses Nothing's documented `NothingKey=test`. Debug mode is automatically disabled by Nothing OS after 48 hours and must then be enabled again. Android 16 no longer requires a production Nothing API key, but the metadata remains for compatibility.

## How to use

1. Open Library and tap the red plus button to select local MP3 files.
2. Tap the link button, paste a regular `youtube.com/watch` or `youtu.be` link, and tap **Download MP3**. The embedded yt-dlp runtime downloads and converts the file, then adds it to the library automatically.
3. Use a track's three-dot menu to edit its title, artist, artwork crop, or lyrics.
4. Start a track and grant audio-recording permission when prompted for Android's `Visualizer`. The Shazam screen separately records a 12-second microphone clip only after you tap **Recognize from microphone**; it deletes the temporary clip after the lookup.
5. Open Glyph Studio, select an effect, and adjust intensity.
6. Keep the application visible while using the physical Glyph Matrix.

## Library and sound tools

- **Library → Library doctor:** read-only diagnostics identify inaccessible or unreadable local audio, changed checksums, exact byte-identical duplicates and possible alternative versions, missing covers and lyrics, and malformed tags. Review every proposed batch action; moving duplicate entries to Recently removed is reversible and does not erase their files. Container probes cannot guarantee that every audio frame decodes.
- **Library → Listening stats:** explore local listening time, top tracks and artists, first-heard tracks, activity by time and date, and genres read from existing local audio tags. Hour-duration history starts with the updated recorder; older day and session totals are retained, and unavailable genres are not inferred.
- **Studio → DSP Battle (Sound A/B):** choose a local excerpt, capture two independent DSP settings or device correction profiles, edit them or use a dry reference, then compare level-matched versions and run a randomized blind ABX test. Hardware/system Android AudioFX processing is excluded from offline renders; the main player is not changed.

## Lyrics and recognition

- New tracks try LRCLIB for synchronized LRC and Genius for plain lyrics. Genius can return HTTP 403; LRCLIB is then tried for plain text. Editing a track offers separate LRC and plain searches across LRCLIB, lrc.red and NetEase, with Genius available for plain text. Groq and Whisper.cpp generation remain separate actions.
- The **Shazam** button between Radio and Studio recognizes a microphone clip or a selected audio file. Its default source generates a SongRec fingerprint locally using Audile's GPL module, then queries Shazam's matching service. It requires no API key but uses an unofficial endpoint that may change.
- Choose multiple sources to see separate matches. With one source selected, configured alternatives are tried if it finds nothing. AcoustID uses Chromaprint and works best with full files; AudD and ACRCloud require each user's own credentials and may impose service limits. Keys are encrypted on the device.
- VK and Musixmatch are not included as free lyric providers because full-text access requires licensed service access. Genius is best effort because its official API does not expose full lyrics.

The arm64 SongRec library and its complete Rust source are in `app/src/main`. The release workflow rebuilds the native library with Rust 1.95 and the pinned Android NDK. See [third-party notices](THIRD_PARTY_NOTICES.md) for licenses.

GitHub releases are built with `assembleRelease`, not a debug APK. Configure repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD`, and `ANDROID_KEY_ALIAS` before creating a release tag. The workflow refuses to publish a release when the stable keystore is missing, preventing an APK from being signed with a temporary key that cannot update an installed build.

## Audio DNA

Open **Audio DNA** from a song's three-dot menu or from Now Playing. The app decodes the local audio in a background worker and saves a per-song profile: estimated BPM and key, energy, bass, brightness, warmth, dynamics, rhythmic and atmospheric traits, a waveform, and a suggested Glyph mode. RMS loudness is stored in dBFS; when the native libebur128 meter is available, the profile also stores measured integrated LUFS, loudness range and true peak. Mood, musical key and higher-level traits remain estimates, not authoritative metadata.

## Audio processing and monitoring

The equalizer can run in Media3 EQ mode or in the full Nothing-style DSP mode. Processing uses real PCM frames and resets all time-dependent state when bypass, mode or limiter settings change. The look-ahead limiter uses a 4 ms delay with an O(1) monotonic peak queue and drains its delay line at end of stream. The Signal Monitor receives measurements from the active processor and reports channel peaks, momentary/short-term/integrated loudness when available, true peak, gain reduction and clipping.

Profiles are cached on the device and re-analyzed when the song's audio identity changes. The screen ranks other analyzed songs by their audio traits, can start a smart playback queue, applies the suggested Glyph preset on request, and exports its data as JSON. Analysis runs entirely offline and does not send audio to a server.

## Remote music

Open **Library → Online** to browse a separate streaming library. Audius offers a public catalog and search without signing in; users can optionally supply their own Audius API key for higher limits. Use **+** to add an OpenSubsonic/Navidrome server with a username and password or an OpenSubsonic API key, or a Jellyfin server with a username and password. Jellyfin saves the returned session token, not the password. Connection data is encrypted with Android Keystore.

Remote tracks play in their own Media3 queue and do not become local files. The current version supports browsing, search, pagination, and streaming. It does not download remote tracks for offline use. A server using plain HTTP should only be used on a trusted network; HTTPS is preferred. Yandex Music and VK Music are not offered as login choices because their music libraries and streams have no stable public third-party API contract; unofficial clients may stop working without warning.

## Audio-download scope

Use the downloader only for audio you own or have permission to download. Version 0.2 supports ordinary public, non-live YouTube videos without login. Age-restricted, private, members-only, paid, live, DRM-protected, or otherwise access-controlled content is intentionally unsupported. The app does not accept cookies, credentials, or account sessions and does not attempt to bypass restrictions.

The app embeds the GPLv3 yt-dlp Android runtime and FFmpeg. Runtime executables are packaged with the pinned Gradle dependencies; Nothing Player does not download executable code at runtime.

Downloaded MP3 files are kept in app-owned private storage and are removed by Android when the app is uninstalled. Removing a downloaded track from the library also removes its app-owned MP3. Files imported through the system picker remain owned by the user and are never deleted by the app.

## Platform limitations

- Nothing's direct app Matrix API works only while the app is visible. Audio continues in the Media3 foreground service, but Glyph output is cleared when the app is backgrounded or playback pauses.
- A Glyph Toy opened from the system carousel has higher priority and can temporarily override app output.
- Phone (3) and legacy segmented Glyph devices are outside this MVP's supported hardware target.
- Physical Glyph behavior cannot be validated on a generic emulator; use the checklist in [`docs/device-verification.md`](docs/device-verification.md).

## Privacy

Nothing Player has no account, analytics, or cloud backend. Network access is opt-in and is used for pasted audio links, artwork and lyrics lookup, radio catalogues, remote music servers, and optional recognition or transcription providers. Audio DNA and local SongRec fingerprint generation run on the device. When the user selects a cloud transcription or recognition provider, the selected audio or fingerprint is sent to that provider and its own limits and privacy policy apply. API keys are encrypted with Android Keystore and are not written to logs. Imported and downloaded tracks stay on the device.

## Vendor SDK

The unified Glyph SDK is owned and distributed by Nothing. Review the upstream terms and documentation before redistribution: [Glyph Developer Kit](https://github.com/Nothing-Developer-Programme/Glyph-Developer-Kit) and [GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

## License

Application source code is available under the MIT License. Nothing's vendor SDK is not covered by this repository's license.

LAME is used as an independently built shared native library under the GNU LGPL. See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for source, license, and relinking instructions. Nothing's vendor SDK remains subject to Nothing's separate terms.
