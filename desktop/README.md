# Nothing Player for Windows x64

The Windows app is an independent Compose Desktop application in the same repository as Android. Both use Gradle and the shared Kotlin core, not an Android emulator or WebView.

## Build locally

Requires Windows 10/11 x64, JDK 17, stable Rust with target x86_64-pc-windows-msvc, and Visual Studio C++ Build Tools (Desktop development with C++). Run from the repository root:

```powershell
.\scripts\build-desktop.ps1
```

The script verifies upstream native archives, compiles the original DSP JNI and Rust bridges, runs shared unit tests and desktop smoke checks, and generates the EXE installer, MSI installer and portable ZIP under `desktop/build/compose/binaries/main`. Use `-NoAudioDevice` for headless CI or `-SkipNative` to reuse an already prepared runtime. Build or run desktop only with `gradlew.bat -PdesktopOnly=true :desktop:run` after native preparation. The ordinary Android Gradle build is unchanged; `-Pdesktop=true` includes both apps.

Portable: extract the whole folder, then open Nothing Player.exe. The launcher needs the adjacent app and runtime directories. No external Java or FFmpeg installation is required. Installer updates use one stable Windows upgrade UUID; installers are not Authenticode-signed yet.

## Current desktop capabilities

- Local audio library, playlists, album/artist views, queue, shuffle/repeat, seeking and AB loops, crossfade, speed/pitch, volume, metadata, lyrics, artwork.
- Native Windows WASAPI output endpoint selection (shared float PCM; not exclusive or bit-perfect); original Nothing DSP, FAUST, FFmpeg and SotF/AutoEQ engines and FIR processing.
- Shared Smart Gain safety, real PCM meters, signal visualization, Audio DNA analysis and comparison, A/B/X DSP listening and Acoustic Lab correction from measurement files.
- Library Doctor, listening statistics, appearance, music-reactive cover/progress, diagnostic information and local ZIP backup/restore.
- Remote sources, public authorized downloads, Internet radio, metadata import from exported playlists, microphone recognition with a user-supplied AcoustID key. Provider access and account-specific behavior depend on provider credentials and permissions.
- Windows account credentials protected with DPAPI. Audio files stay where imported; backups copy local media, never delete originals.

Windows data lives in %LOCALAPPDATA%\NothingPlayer, separate from Android. Android-specific AudioFX, hardware Glyph SDK, Android service/notification/widget integration and browser authentication are not Windows features. Remote account integration, UI motion settings and other platform-specific screens are not guaranteed one-for-one parity. Phone/PC sync, multiple simultaneous audio endpoints and exclusive mode are future work. No GitHub release is created by CI; verified packages are uploaded as workflow artifacts.
