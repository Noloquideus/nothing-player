# Embedded yt-dlp downloader design

## Intent

Nothing Player must download permitted YouTube audio without requiring a second app. A user pastes a URL in the existing download sheet; the app runs an embedded yt-dlp-based Android runtime, converts the best available audio to MP3, and imports the finished file into the Nothing Player library.

## Goals

- Replace the current external YTDLnis Intent handoff with an in-process download path.
- Reuse the Android runtime approach used by YTDLnis (yt-dlp plus its required Python/JS and FFmpeg components) rather than maintaining a fragile custom YouTube extractor.
- Keep WorkManager foreground progress, cancellation, metadata/artwork import, and the existing library flow.
- Verify a real public video on the connected Nothing phone and produce an installable debug APK.

## Non-goals

- Private, paid, members-only, DRM-protected, or login/cookie-based downloads.
- Reproducing the YTDLnis UI, queue manager, terminal, or plugin marketplace.
- Tests, per the user's explicit project constraint.

## Constraints and licensing

- The embedded yt-dlp/YTDLnis-derived runtime is GPLv3 or includes GPLv3 components; the repository and distributed APK must adopt compatible GPLv3 notices and include corresponding source/license offers.
- Third-party binaries must be pinned, checksum-verified, and accompanied by their upstream licenses. No opaque network download of executables at runtime.
- Download only user-authorized content and show the existing permission reminder.
- APK size and ABI support must remain practical for the connected Android device.

## Chosen approach

Embed the downloader runtime as a small isolated engine behind the existing `YoutubeExtractor`/`DownloadTrackWorker` boundary. The engine provisions pinned yt-dlp and FFmpeg assets into app-private storage, executes yt-dlp with an audio-to-MP3 command, parses a machine-readable metadata result, and streams progress/cancellation back to WorkManager. The worker then uses the existing repository import path.

The current hand-written player-response extractor and external YTDLnis launcher become fallback/legacy code during migration and are removed from the primary UI path after the embedded engine succeeds on-device.

## Alternatives considered

- Keep the external YTDLnis Intent: smallest change, but it does not satisfy automatic in-app downloading or automatic library import.
- Merge the complete YTDLnis application: maximum upstream parity, but brings its unrelated UI and dependency graph into Nothing Player and creates a much larger maintenance surface.

## Open builder decisions

- Exact upstream Android runtime artifact and version must be selected by inspecting the current YTDLnis build/release scripts; choose the smallest reproducible artifact compatible with the project's minSdk and device ABI.
- If a fully embedded Python runtime is too large for the debug APK, use the same runtime as a separately packaged GPL asset delivered with the APK; runtime network fetching is not allowed.

## Decisions after builder review

- The project owner explicitly accepts a GPLv3 distribution for this version. The proprietary Nothing Glyph Matrix SDK remains separately attributed and its vendor terms are preserved.
- Downloads remain serialized through the existing unique WorkManager queue; no parallel downloads are introduced.
- Runtime provisioning, process, and conversion failures are terminal user-visible errors with retry. Restricted/private/login-required content is not retried through another extractor or credentials.
- The external YTDLnis Intent remains available only as a manual recovery path when the embedded runtime is unavailable; the normal button always uses the embedded engine.

