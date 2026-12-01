# Third-party notices

Nothing Player's application code is licensed under the MIT License. The following separately licensed component is included in built APKs.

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

The Glyph Matrix SDK AAR is proprietary software owned and distributed by Nothing. It is not covered by this repository's MIT License or by LAME's LGPL. The project downloads the vendor artifact separately with `scripts/download-glyph-sdk.ps1`. Review Nothing's current terms and documentation at <https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit> before redistribution.

## BgUtils 4.0.3

- Project: <https://github.com/LuanRT/BgUtils>
- Pinned source commit: `f842f8a14435a35800ff469d315bb1a7e6d7a64a`
- License: MIT, included in the APK as `assets/po/BGUTILS-MIT.txt`
- Integration: the generated browser bundle is executed only inside a restricted Android WebView; no GPL yt-dlp provider is included.

## Components not included

Nothing Player does not contain `yt-dlp`, `youtube-dl`, FFmpeg, QuickJS, or their source code. AndroidX, Kotlin, OkHttp, Media3, Room, WorkManager, and Kotlin Serialization retain their respective upstream Apache 2.0 notices and licenses; their dependency metadata is available from the Gradle dependency report.
# YTDLnis (external integration)

Nothing Player does not bundle or link YTDLnis. When installed separately, the app sends a YouTube URL to package `com.deniscerri.ytdl` through its documented Android intent interface (`TYPE=audio`, `BACKGROUND=true`). YTDLnis is licensed under GNU GPLv3; its source and license are available at <https://github.com/deniscerri/ytdlnis>. The YTDLnis name and APK remain separate from this MIT-licensed project.

