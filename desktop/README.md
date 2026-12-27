# Nothing Player for Windows x64

Nothing Player has an independent Compose Desktop application in the same repository as Android. Both use Gradle and the shared Kotlin core, not an Android emulator or a WebView. The Windows application stores data in %LOCALAPPDATA%\NothingPlayer.

## Build and distribution

Requires Windows 10/11 x64, JDK 17, stable Rust with target x86_64-pc-windows-msvc, and Visual Studio C++ Build Tools (Desktop development with C++).

```powershell
.\scripts\build-desktop.ps1
```

The build verifies pinned native archives, compiles the original DSP JNI and Rust bridges, runs the shared and desktop unit tests, tests the packaged launcher and produces an EXE installer, MSI installer and portable ZIP under `desktop/build/compose/binaries/main`. Use `-NoAudioDevice` for headless CI, `-SkipNative` to reuse a prepared runtime, and `-Version 0.10.52` for a specific valid Windows installer version. Build or run desktop only with `gradlew.bat -PdesktopOnly=true :desktop:run` after native preparation. Optional real-window QA is available via `:desktop:desktopUiSmoke` (it uses an isolated fixture library and visits all desktop sections).

Portable: extract the whole folder, then open Nothing Player.exe. The launcher needs the adjacent app and runtime directories. No external Java, FFmpeg or Whisper CLI installation is required. Installers share a stable Windows upgrade UUID; they are not Authenticode-signed yet.

- Windows Desktop CI builds on main/PR and publishes downloadable packages in Actions artifacts.
- Pushing a version tag publishes one GitHub release containing the signed Android APK and Windows EXE/MSI/portable ZIP, including SHA-256 files, only after both build jobs and verification succeed. A manual branch build uploads artifacts without publishing a release.

## Desktop functionality

| Area | Windows implementation |
|---|---|
| Library and playback | Local audio files, artist/album/playlist views, editing, audio variants, metadata-only entries, queue ordering, shuffle/repeat, seeking and AB loops, per-track and per-playlist overrides, five crossfade curves, speed/pitch, volume, resume and optional notification-area controls |
| Discovery | Smart Search by metadata, audio DNA and similarity; original/random/discovery/harmonic/custom DNA queues; interactive music network and cluster playlists |
| Audio engineering | Native WASAPI endpoint selection; original Nothing DSP, FAUST, FFmpeg, SotF and FIR/convolution; parametric EQ, DSP effects, audio variants, Smart Gain track/album normalization and headroom, input/output LUFS and true peak, DSP metrics, signal path, A/B/X comparison |
| Pure Audio | Session-only WASAPI exclusive mode for supported decoded 16-bit mono/stereo formats at the source sample rate, with explicit enablement, processing bypass and incompatible-format fallback. Endpoint-support query is distinct from actual playback; no promise of bit-perfect conversion inside a decoder or DAC. |
| Acoustic Lab | AutoEQ native optimization, device profile catalog sources, imported PEQ/OPRA/measurements, target choices, saved output-bound profiles and curve comparison |
| Visuals | Reactive progress styles, segment shapes and RGB colors; Live Cover pulse/halo/matrix; original virtual Glyph matrix and custom preset editor; per-effect Motion Lab settings and six real recognition-button designs; theme palette, geometry, individual navigation tiles/headers, custom saved colors and named themes |
| Lyrics and recognition | Plain/synced lyric candidates from provider search, editable LRC and timestamp offsets, explicit local microphone fingerprint lookup, optional Groq transcription and offline whisper.cpp with checksum-verified on-demand models. Credentials for Groq/AcoustID/Musixmatch and successful provider calls depend on user-supplied keys. |
| Online import | Authorized Subsonic/Jellyfin/Audius/Jamendo/Plex/WebDAV/Internet Archive/SoundCloud, multiple radio catalogs, metadata search and permitted direct downloads, Spotify PKCE (register http://127.0.0.1:8765/callback), Apple Music developer/user token metadata import, YouTube Data API public playlist import, exported/pasted Spotify/Apple/YouTube/VK/Yandex/SoundCloud metadata. Exact local matching and explicitly authorized remote audio/asset downloads. |
| Maintenance | Library Doctor, listening statistics, JSON and ZIP backup/restore, variants and optional presets transfer, Android-compatible flat backup folders with checksum verification, daily on-launch local backup, diagnostics export and GitHub update checking |

Android-specific system AudioFX, physical Nothing Phone Glyph LEDs, Android widgets, Android Bluetooth/USB permission services and OS-specific transitions/haptics cannot be copied to Windows. The desktop uses its own native audio and virtual equivalents where appropriate. Live private-provider access requires the user's authorized credentials and is not certified for every account. No browser session interception, DRM bypass or undeclared credential extraction is used. Network/device sync is explicit via exported backup folders; continuous network sync and simultaneous multiple Windows outputs are separate future projects. Translation uses the existing Android language dictionary with desktop labels; new or unmatched strings may remain in English.

The bundled whisper.cpp 1.8.2 CPU runtime is MIT-licensed. Model weights are not included in EXE/MSI/ZIP; a user can download Tiny, Base or Small explicitly, with a pinned upstream revision and SHA-256 verification. Local Whisper processes audio offline. Cloud transcription sends the explicitly selected audio to Groq with the user's consent and key.

## Desktop navigation and playback

- Grouped, collapsible navigation with Back/Forward (`Alt+Left` / `Alt+Right`) and theme-aware selection.
- Library restores the visible track and pixel offset per sort after navigation and restart, with independent search and filter positions during a session.
- Responsive transport controls, precise seek, pause-preserving scrubbing, queue selection, and audio endpoint switching.
- Now Playing follows synchronized lyrics optionally; free scroll keeps the reader's place. Motion Lab controls visual amplitude smoothing and live cover fades independently from the playback clock.
- `gradlew.bat -PdesktopOnly=true :desktop:test :desktop:desktopSmoke :desktop:desktopUiSmoke` exercises desktop logic, a separate silent playback fixture, and all desktop pages.

## Browser companion (Chrome and Firefox)

Use Settings → Enable browser connection to register the bundled native messaging host for the current Windows user. No administrator access or browser session interception is necessary. It is disabled by default; disable it at any time to disconnect the bridge. The app must remain open (notification-area mode is supported). The extension uses a bounded authenticated loopback protocol and never receives local audio paths or account credentials. See [browser setup](../browser-extension/README.md).

Regenerate the documentation gallery with `gradlew.bat -PdesktopOnly=true :desktop:desktopReadmeScreenshots`; it renders actual Compose screens with fictional fixture data, without opening the real library.
