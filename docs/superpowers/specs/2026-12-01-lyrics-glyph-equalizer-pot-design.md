# Nothing Player 0.3 — PO-token downloads, Genius lyrics, Glyph effects, and equalizer

## Intent

Extend Nothing Player while preserving the original product shape: one installable APK, no application backend, no user account, and playback that remains useful without network access. Version 0.3 must make public YouTube audio downloads work under current Proof-of-Origin enforcement, fetch lyrics selected by the user from Genius, add four distinct audio-reactive Glyph Matrix effects, and add an equalizer that changes the audio produced by this app.

The user explicitly prohibited automated test files. Verification therefore uses compiler/lint gates, focused diagnostic probes, APK inspection, and a physical-device acceptance matrix on the connected Nothing phone.

## Goals

- Download ordinary public, non-live YouTube audio in the app when the user has permission to do so.
- Generate the currently required content-bound PO token entirely on the phone without a project-owned server or YouTube login.
- Search Genius using the current track title and artist, let the user choose a match, parse its lyrics, and save the result into the existing editable lyrics field.
- Expand Glyph Studio from four modes to eight visually distinct modes.
- Provide a persistent five-control equalizer with presets and a custom mode.
- Preserve existing tracks, edits, playback position, downloaded files, and v1/v2 database upgrades.

## Non-goals

- No private, paid, members-only, age-gated, DRM-protected, or authenticated YouTube content.
- No cookie import, account session, CAPTCHA bypass, or restriction bypass.
- No lyric synchronization, translation, crowdsourced editing, or bulk library scraping in 0.3.
- No system-wide equalizer; it affects only Nothing Player's ExoPlayer session.
- No backend, analytics, or remote configuration service.

## Anti-goals

- Never silently send a song library, lyrics, cookies, or account identity to a project-controlled service.
- Never persist or log PO tokens, signed media URLs, BotGuard challenges, or full Genius pages.
- Never execute downloaded JavaScript in the Android app process. The required YouTube interpreter runs only inside a hardened WebView sandbox.
- Never overwrite user-edited metadata or lyrics during refresh/re-download.
- Never delete a picker-owned source file.

## Constraints and current evidence

The connected A069P device reproduced two separate failures. A mobile browser user-agent caused an allowlisted YouTube redirect that the strict client rejected; switching the bootstrap request to a desktop user-agent fixed that boundary. The subsequent media request consistently returned `HTTP 403` from `googlevideo.com`. Current yt-dlp client metadata and PO-token guidance classify Android GVS URLs as requiring or recommending a PO token. Therefore changing headers, following more redirects, or rotating client versions is not a durable fix.

BgUtils core is MIT-licensed and documents the current BotGuard challenge, integrity-token, and content-bound token flow. The GPL yt-dlp provider wrapper will not be used or packaged. Only the pinned MIT core needed for the WebView bridge may enter the APK.

Genius does not expose complete lyrics as a stable unauthenticated application API. The selected approach uses public search/page responses and is necessarily a bounded parser with a manual fallback. Lyrics remain editable and the selected Genius page is attributed.

## Approaches considered

### 1. Fully on-device integration — selected

- Package a checksum-pinned build of MIT BgUtils core and run it in a restricted Android WebView.
- Parse Genius public search and song pages on device.
- Use Android's session Equalizer effect and the existing Visualizer/Glyph pipeline.

This preserves the one-APK requirement and keeps credentials out of the system. It costs APK complexity and ongoing maintenance when YouTube or Genius changes behavior.

### 2. Project-owned extraction backend

A server could update YouTube/Genius behavior without shipping a new APK, but introduces hosting, operational cost, privacy scope, and a new trust boundary. It conflicts with the user's one-APK direction.

### 3. Restrict downloads to token-free/embeddable videos

This is the smallest implementation, but the connected-device reproduction already shows that an ordinary requested video fails. It does not satisfy the product goal.

## Architecture overview

```text
Library / Player
  ├─ Download sheet ──> YoutubeExtractor ──> PoTokenProvider(WebView)
  │                                      └─> GVS stream ─> MP3 ─> Room
  ├─ Lyrics action ───> GeniusLyricsRepository ─> candidate picker ─> Room
  ├─ Glyph Studio ────> Visualizer ─> GlyphFrameRenderer (8 modes) ─> hardware
  └─ Equalizer screen -> EqualizerSettingsRepository -> PlaybackService audio effect
```

Network components expose typed results and safe user messages. UI code never receives signed media URLs, raw HTML, BotGuard programs, or API keys.

## YouTube PO-token flow

### Acquisition

1. Normalize and validate the user's ordinary `youtube.com/watch` or `youtu.be` link.
2. Bootstrap only the public page/config fields needed for Innertube and visitor context, using the confirmed non-redirecting desktop user-agent.
3. Ask `PoTokenProvider` for a content-bound token for the selected video ID.
4. `PoTokenProvider` creates an off-screen WebView on the main thread and loads a project-owned asset shell through `WebViewAssetLoader`.
5. The asset shell loads the checksum-pinned MIT BgUtils core. Network access is restricted to the exact HTTPS hosts needed for the YouTube challenge and Web Anti-Abuse exchange.
6. The YouTube interpreter program is evaluated only in the WebView JavaScript VM. A narrow bridge returns `{requestId, token, expiry}`; it exposes no Android object graph, filesystem, cookies, or arbitrary native method invocation.
7. Request the supported player client with the matching visitor/session context and token fields, then attach the matching GVS token as required by that client contract.
8. Select the highest-bitrate direct `audio/webm` or `audio/mp4` format that passes existing HTTPS/host/size validation.

### WebView hardening

- No account cookies; use an ephemeral/no-persist cookie context and clear created cookies after the job.
- Disable file/content access, geolocation, media capture, DOM storage unless a measured BgUtils requirement proves necessary, mixed content, popups, downloads, and external navigation.
- Enable Safe Browsing where available.
- Allow only `https://appassets.androidplatform.net`, `www.youtube.com`, the selected Innertube host, `jnn-pa.googleapis.com`, and exact interpreter resource hosts derived from an allowlisted YouTube response.
- Reject non-HTTPS redirects and every unknown host.
- Enforce challenge/script/response byte caps and a total timeout.
- Destroy the WebView on completion/cancellation and redact tokens and signed URLs from logs.

### Compatibility and failure handling

PO-token generation is a versioned provider behind an interface. The first implementation pins a BgUtils commit and checksum, records its license in third-party notices, and exposes a specific `YouTube verification changed; update the app` error rather than `Network failed` when the challenge contract changes. The existing WorkManager cancellation, atomic MP3 validation, and deterministic final-file recovery remain in force.

The first implementation task is a physical-device proof: generate a token, download a bounded byte range for the user's reproduced video, and discard it. The rest of the feature is not wired until that proof succeeds. This avoids building the UI around an unverified attestation path.

## Genius lyrics flow

### User experience

The track overflow menu and editor gain `Find lyrics on Genius`. The app pre-fills `artist + title`, shows a loading state, and then displays up to ten candidate cards with title, primary artist, thumbnail, and Genius attribution. The user selects one candidate before lyrics are fetched.

The preview shows the beginning of the parsed text, source attribution, and `Import lyrics`. Import writes into the existing editor state; the user may edit before saving. Existing non-empty lyrics trigger an explicit replace confirmation. A permanent `Open on Genius` action and manual paste field remain available when parsing fails.

### Parser boundaries

- Search uses a public Genius response/page without embedding a secret client token in the APK.
- Candidate URLs must be HTTPS and under `genius.com` or an explicitly approved Genius subdomain.
- Song pages are capped at 2 MiB and parsed off the main thread with a pinned permissively licensed HTML parser.
- Extract only current `[data-lyrics-container]` blocks, convert structural breaks to newlines, decode entities, remove script/style content, normalize whitespace, and cap stored lyrics at 100,000 characters.
- Do not auto-import the first search result and do not crawl related songs.
- Store only selected lyrics plus `lyricsSourceUrl` and `lyricsFetchedAt`; never cache raw HTML.

Room advances from version 2 to version 3 with nullable `lyricsSourceUrl` and `lyricsFetchedAt`. The additive migration preserves all prior rows and edits.

## Glyph Studio expansion

The existing modes remain unchanged:

- `BEAT`: transient central ring.
- `BASS`: concentric low-frequency rings.
- `WAVE`: waveform trace.
- `SPECTRUM`: frequency bars.

Four new modes are added:

- `VU_METER`: mirrored vertical level meters driven by smoothed RMS/FFT energy.
- `RIPPLE`: multiple outward rings whose spacing and brightness follow beat and bass energy.
- `STARFIELD`: deterministic bright points selected by frequency bins, with decay between frames; no uncontrolled random flicker.
- `DUAL_BARS`: low frequencies grow upward from the bottom while highs grow downward from the top.

`AudioReactiveEngine` owns small per-mode smoothing/decay state and resets it on session/mode changes. Rendering remains bounded to 13×13 floats and the same intensity setting affects preview and hardware. Glyph Studio uses a scrollable two-column grid so eight choices remain reachable on the target display.

## Equalizer

### Audio ownership

`PlaybackService`, which owns ExoPlayer and its audio session, also owns and releases `android.media.audiofx.Equalizer`. The effect is recreated when ExoPlayer's positive audio-session ID changes and released on service destruction. Failures never stop playback; the UI reports unsupported/unavailable state.

### User model

The UI presents five stable controls from low to high frequencies, regardless of the device's actual number of equalizer bands. Each control maps to the nearest actual band-center range, and gains are clamped to the device-reported level range.

Presets:

- `FLAT`
- `BASS`
- `VOCAL`
- `ROCK`
- `ELECTRONIC`
- `CUSTOM`

Changing a slider switches to `CUSTOM`. Settings contain enabled state, preset, and five normalized gain values and persist in a dedicated DataStore. Applying a preset or toggle while playing updates the current session without restarting or seeking the track. The equalizer affects only Nothing Player.

The main navigation becomes `LIBRARY / GLYPH / EQ`, with Equalizer as its own screen. Now Playing may expose a small EQ shortcut but does not duplicate the controls.

## Data and interfaces

```kotlin
interface PoTokenProvider {
    suspend fun tokenFor(videoId: YoutubeVideoId, visitorData: String): PoToken
}

interface GeniusLyricsRepository {
    suspend fun search(query: String): List<GeniusCandidate>
    suspend fun fetch(candidate: GeniusCandidate): ParsedLyrics
}

data class EqualizerSettings(
    val enabled: Boolean,
    val preset: EqualizerPreset,
    val gains: List<Float>, // exactly five values in -1f..1f
)
```

Download failures distinguish bootstrap network, verification/token, unavailable/restricted video, GVS rejection, storage, conversion, and import. User messages remain safe; debug logs may contain status code and stage but never signed URLs or tokens.

## Licensing and notices

- App code remains MIT.
- Use only the MIT BgUtils core pinned by commit/archive SHA-256; do not include the GPL provider wrapper.
- Pin and record the HTML parser's permissive license.
- Keep the existing LAME Library GPL source/relink path and Nothing SDK separation.
- Package all added license texts inside the APK and update `THIRD_PARTY_NOTICES.md`.

## Verification

No automated test files are added. Required gates:

1. Clean compiler, Android Lint, and debug APK assembly.
2. Dependency inspection proves no yt-dlp, youtube-dl, FFmpeg, GPL PO-provider wrapper, or account SDK entered the APK.
3. APK inspection confirms arm64 native libraries, license assets, version, permissions, and no exported WebView bridge component.
4. Connected-device matrix:
   - reproduced public YouTube link completes download, MP3 conversion, import, and playback;
   - PO token and signed URL are absent from logcat and app storage after completion;
   - cancellation during token, download, conversion, and import converges cleanly;
   - changed/offline/unavailable cases show the correct category;
   - Genius search, candidate selection, parse, replace confirmation, attribution, manual fallback, and persistence;
   - all eight Glyph modes visibly differ on the Matrix and clear on pause/background;
   - every EQ preset and custom slider audibly changes playback without position reset; disable returns to flat;
   - v2→v3 upgrade preserves tracks, artwork, edits, lyrics, source paths, and current playback behavior.

## Delivery order

1. Prove BgUtils token + bounded GVS read on the connected phone.
2. Replace the current Android direct-client download path and verify end-to-end MP3 import.
3. Add Genius schema, parser, and selection UI.
4. Add four Glyph modes and scrollable Studio UI.
5. Add Equalizer service ownership, persistence, and UI.
6. Run compliance/build/device verification, produce version 0.3 APK, and push commits to GitHub.
