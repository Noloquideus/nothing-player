# Smart Music Library, AI Lyrics and Widgets

## Intent

Extend Nothing Player with useful local intelligence while preserving the current offline-first player and Nothing/Glyph visual identity. The feature set includes AI-generated lyrics with timestamps, smart metadata and duplicate detection, listening history and smart playlists, local audio analysis, a Wrapped-style report, offline radio recommendations, and Android home-screen widgets.

## Non-negotiable constraints

- Only free/open-source services or free tiers are used by default.
- No provider API key is bundled in the APK, source, manifest, or build config.
- When a provider needs a key, the user supplies their own key in Settings; the value is stored locally using Android Keystore-backed encryption.
- AI and network features are opt-in and fail soft; local playback and existing library features continue without network access.
- No sleep timer is added in this scope.
- No automated tests are added because the user explicitly requested “не пиши тесты”; verification is Gradle compilation, APK install, and device smoke checks.

## Architecture

The app remains native Kotlin/Compose with Room, WorkManager, Media3, and the existing `TrackRepository`/`PlaybackConnection` graph. New provider code is isolated behind interfaces so a local implementation can replace a BYOK cloud provider without UI changes.

### AI Lyrics

`TranscriptionProvider` exposes `suspend fun transcribe(audio: File, language: String?): TranscriptionResult`. `GroqTranscriptionProvider` is the optional BYOK implementation using the user's Groq key, `whisper-large-v3-turbo`, multipart upload, and verbose JSON timestamps. `GenerateLyricsWorker` copies/chunks a local file when it exceeds provider limits, retries transient failures with bounded backoff, merges segments, and stores valid LRC plus plain text. The UI exposes provider/key state, a “generate LRC” action, and a clear local-only error when no key is configured.

### Smart metadata and duplicates

Every imported track gets a cheap local SHA-256 (already present) and an optional acoustic fingerprint. `FingerprintProvider` is a local interface; the first implementation is a deterministic lightweight fingerprint derived from decoded PCM windows so it works without a server. AcoustID/MusicBrainz lookup is optional BYOK/attribution-aware enrichment: MusicBrainz needs no key but requires a meaningful User-Agent; AcoustID is disabled until the user supplies their own application key. Duplicate candidates are shown before destructive actions.

### Local audio intelligence

`AudioAnalysisWorker` reads local media with Android media APIs and stores BPM estimate, loudness, duration, and energy. Analysis is bounded, cancellable, and scheduled only for local files. The values feed smart playlists, Glyph intensity, and future parametric EQ defaults. Key detection remains a best-effort nullable field.

### History, smart playlists and Wrapped

Playback start/complete/skip events are persisted locally with track URI, timestamp, listened milliseconds, and completion flag. Repository queries expose recently added, most played, favorites, never played, and “similar” tracks using available genre/BPM/energy fields. Wrapped is a local aggregate screen; no account or upload is required.

### Offline radio

The existing radio repository remains the network source. “Offline radio” means a queue generated from local tracks when the network is unavailable; radio stations are never downloaded implicitly. Recommendations use history plus local analysis and fall back to shuffled available tracks.

### Widgets

Use Android `AppWidgetProvider`/RemoteViews to avoid adding a large UI dependency. A 2×2 widget shows artwork, title/artist, play/pause, and next; a 4×2 widget adds a progress bar and favorite action. A small `WidgetStateStore` mirrors playback state and is updated from `NothingPlayerApplication`. Widget taps use explicit PendingIntents into the existing activity/service. No sensitive metadata leaves the device.

## Privacy and failure behavior

Keys are never logged. Network requests include only the selected audio file and user-supplied key. Provider errors are rendered as actionable states, not crashes. WorkManager retries only IO/5xx failures; 4xx responses stop with a user-facing explanation. Deleting a track also deletes its history and analysis rows.

## Delivery order

1. BYOK settings and AI Lyrics vertical slice.
2. History schema, playback event recording, and smart playlist queries.
3. Fingerprint/metadata enrichment and duplicate UI.
4. Local audio analysis and Offline Radio fallback.
5. Wrapped aggregates.
6. Android widgets and end-to-end device verification.
