# Nothing Player architecture

The repository is a Gradle multi-project build. The shipped application is still Android; no Desktop application or Windows native binaries are part of this change.

## Modules

| Module | Responsibility | Platform |
| --- | --- | --- |
| `:app` | Compose screens, Android lifecycle and Media3 session, device/Glyph adapters, Room and DataStore, import/download/recognition, native packaging | Android |
| `:core:audio` | EQ settings and stable codec, PCM DSP engines and routing, FIR, effects, telemetry, JVM JNI bridges, signal metrics and PCM readers | JVM; native engines require platform binaries |
| `:core:library` | Track and per-track preferences, normalized metadata, conservative library repair rules, listening intervals, LRC and embedded ID3 lyrics | JVM |
| `:core:playback` | Queue ordering, resume decisions, retry budget and track-bound A/B state | JVM |
| `:core:visualization` | Audio analysis frame, progress and cover responses, Glyph presets and pure recognition rendering | JVM |

Dependency direction:

```text
app -> core:audio
    -> core:library -> core:audio
    -> core:playback -> core:library
    -> core:visualization
```

Core must not depend on Android, Media3, Compose UI, Room, WorkManager, or the app module. It may depend on the JVM and explicitly declared JVM dependencies. Platform-specific APIs and lifecycle belong in adapters in the app. Existing packages, application IDs, database schema, persisted preference/enum keys and JNI class names remain unchanged. The Android Gradle project still owns its existing CMake and Rust build, vendor binaries and APK packaging.

The audio engine contract, runtime status, FIR design, individual backends and PCM router are separate source files inside the audio module.

## Testing

To configure only the JVM modules, use the same commands with the Gradle property -PcoreOnly=true and omit the app task.

Run the four JVM suites and Android JVM integration tests together:

```powershell
.\gradlew.bat :core:audio:test :core:library:test :core:playback:test :core:visualization:test :app:testDebugUnitTest
```

Both CI and release verification run all of these suites. Android native and service integration tests still require a connected ARM64 device. The native FFmpeg/Faust/SotF tests on a bare JVM exercise the existing unavailable/fallback behavior, not Windows-native implementations.

## Future Desktop (design, not implemented)

A separate `:desktop` module in this repository can use Compose Desktop with a desktop-specific navigation/layout, consume these common JVM modules and package a Windows installer. Windows needs its own audio transport and decoding (for example WASAPI output plus a decoder), filesystem and database adapters, media controls, and separately built native libraries. Android AudioFX and phone Glyph hardware are not portable. A shared PCM path and output-specific resampling, buffering, drift compensation and calibration would be the basis for simultaneous independent Windows audio endpoints; their synchronization must be measured, not assumed.

Future extraction priorities: pure Smart Gain planning and crossfade decisions, library statistics and Audio DNA detached from Room entities, network providers whose authentication is platform-independent, then shared library/preset exchange manifest with stable IDs, versioning, checksums and explicit conflict rules. Keep Android migrations and real-device regressions passing at each step. Do not copy Android contexts, content URIs, device sessions or encrypted credentials to the desktop.
