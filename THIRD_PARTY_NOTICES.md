# Third-party notices

Nothing Player's application code is licensed under the MIT License. The following separately licensed component is included in built APKs.

The embedded yt-dlp runtime makes the distributed application GPLv3-compatible. Source and license offers for the GPL components are documented below; the Nothing Glyph Matrix SDK remains a separate proprietary vendor component.

## Audile SongRec fingerprint module

- Upstream: <https://github.com/AudileTeam/Audile/tree/master/core/recognition/native/songrecfp>
- Role: create local Shazam audio fingerprints for the default recognition source.
- License: GPL-3.0-or-later. The copied source and full GPL text are in `app/src/main/rust/songrecfp`; the license is also packaged as `assets/SONGREC-GPL-3.0.txt`.
- The prebuilt arm64 library in `app/src/main/jniLibs/arm64-v8a` can be regenerated with the Rust build step in `.github/workflows/release.yml`. This changes the licensing obligations for distributed APKs; the separate MIT license still covers Nothing Player's original source files.

The module communicates with Shazam's remote matching service using an unofficial interface. This is a network dependency and its availability is not guaranteed by Audile or Nothing Player.

## Chromaprint

- Upstream: <https://github.com/acoustid/chromaprint>
- Role: local fingerprints for the optional AcoustID source.
- License: LGPL-2.1; source is in `app/src/main/cpp/vendor/chromaprint` and its license is packaged as `assets/CHROMAPRINT-LGPL-2.1.txt`.
- Built as a separate shared library that can be replaced and relinked with the source and build scripts in this repository.
- The bundled KissFFT dependency uses BSD-3-Clause; its license is packaged as `assets/KISSFFT-BSD-3-Clause.txt`.

## libebur128 1.2.6

- Upstream: <https://github.com/jiixyj/libebur128/tree/v1.2.6>
- Pinned source commit: `67b33abe1558160ed76ada1322329b0e9e058b02`
- Role: local EBU R 128 / ITU-R BS.1770 integrated loudness, true peak, and loudness range measurement for Audio DNA.
- License: Expat/MIT. The original source and `COPYING` are in `app/src/main/cpp/vendor/libebur128`; the license is included in the APK as `assets/LIBEBUR128-MIT.txt`. The bundled queue header notice is included as `assets/LIBEBUR128-QUEUE.txt`.

## LAME 4.0

- Project: LAME Ain't an MP3 Encoder
- Upstream source: <https://sourceforge.net/projects/lame/files/lame/4.0/>
- Archive SHA-256: `3DF5124D5AD3A98312FFD7BA6A9B36230E4F8A3E66D3CE0F425E336C32D216EB`
- License: GNU Lesser General Public License, as supplied in LAME's `COPYING` file

The deterministic `scripts/download-lame.ps1` script downloads and verifies the complete corresponding source used by this project. The upstream source is kept unmodified; Android-specific configuration and JNI glue live outside `app/src/main/cpp/vendor/lame` and are covered by this repository's MIT License.

LAME is built into `libmp3lame.so` and linked dynamically by `libnothing_lame.so`. To inspect, modify, or relink it:

1. Run `scripts/download-lame.ps1` to obtain the verified source.
2. Modify or replace `app/src/main/cpp/vendor/lame` with a compatible LGPL build.
3. Build with `gradlew.bat :app:assembleDebug` using the pinned Android NDK/CMake versions.
4. Install the rebuilt APK. The application does not cryptographically restrict a user-built replacement library.

The full GNU Library General Public License version 2 text is included in the downloaded LAME source and packaged inside the APK as `assets/LAME-LGPL.txt`. You may also obtain the matching text from <https://www.gnu.org/licenses/old-licenses/lgpl-2.0.html>.

## Nothing Glyph Matrix SDK

The unified Glyph SDK AAR is proprietary software owned and distributed by Nothing. It is not covered by this repository's MIT License or by LAME's LGPL. The project downloads the verified vendor artifact separately with `scripts/download-glyph-sdk.ps1`. Review Nothing's current terms and documentation at <https://github.com/Nothing-Developer-Programme/Glyph-Developer-Kit> and <https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit> before redistribution.

## BgUtils 4.0.3

- Project: <https://github.com/LuanRT/BgUtils>
- Pinned source commit: `f842f8a14435a35800ff469d315bb1a7e6d7a64a`
- License: MIT, included in the APK as `assets/po/BGUTILS-MIT.txt`
- Integration: the generated browser bundle is executed only inside a restricted Android WebView; no GPL yt-dlp provider is included.

## youtubedl-android 0.18.1 / yt-dlp / FFmpeg

- Project: <https://github.com/yausername/youtubedl-android>
- Maven artifacts: `io.github.junkfood02.youtubedl-android:library:0.18.1` and `ffmpeg:0.18.1`
- Role: embedded yt-dlp executable, Python runtime, and FFmpeg used for in-app audio extraction.
- License: GNU GPLv3 and the respective upstream component licenses.
- Source and license: <https://github.com/yausername/youtubedl-android>, <https://github.com/yt-dlp/yt-dlp>, and the dependency source archives. The exact Maven versions are pinned in `app/build.gradle.kts`.
- Runtime provisioning: yt-dlp, Python, and FFmpeg are extracted from the pinned APK dependencies; Nothing Player does not fetch executable code at runtime.

Corresponding source offer: the complete corresponding source for the Android wrapper and build scripts is available at <https://github.com/yausername/youtubedl-android/tree/v0.18.1>; yt-dlp source and GPLv3 text are available at <https://github.com/yt-dlp/yt-dlp/tree/2025.11.12>. The Maven POMs and Gradle dependency-verification metadata identify the exact resolved artifacts included in the APK.

## Components not included

AndroidX, Kotlin, OkHttp (including okhttp-tls 4.12.0), ZXing Core 3.5.3 (QR invitations), Media3, Room, WorkManager, and Kotlin Serialization retain their respective upstream Apache 2.0 notices and licenses; their dependency metadata is available from the Gradle dependency report.

The repository does not bundle the separate YTDLnis application; the normal download path is fully in-process.


## Windows desktop

- Native FFmpeg 8.1.2 full shared Windows builds: <https://github.com/GyanD/codexffmpeg/releases/tag/8.1.2>; the corresponding FFmpeg source is <https://ffmpeg.org/releases/ffmpeg-8.1.2.tar.xz>. The build's configuration is available via ffmpeg.exe -buildconf. GNU GPLv3 and the dependent-library notices apply; the matching distribution license is copied as FFMPEG-LICENSE.txt. The binaries are separate replaceable files in the application resources directory; scripts/prepare-desktop.ps1 reconstitutes the pinned runtime.
- libebur128, FAUST and SotF DSP code use the same vendored source and notices as the Android build. The libebur128 license is copied as LIBEBUR128-LICENSE.txt. Compose Desktop, Skiko, the JDK runtime and other Java dependencies retain their respective upstream notices and licenses.

### Desktop whisper.cpp

- Original CPU build v1.8.2: https://github.com/ggml-org/whisper.cpp/releases/tag/v1.8.2
- MIT license: desktop/third-party/WHISPER-MIT.txt, packaged under the whisper runtime folder.
- The optional GGML model files are downloaded only when requested, from https://huggingface.co/ggerganov/whisper.cpp at the pinned revision in LyricsGeneration.kt, and SHA-256 verified. They are not distributed in the application installers.
