# Track editor and on-device YouTube audio download

## Intent

Extend Nothing Player so a listener can personalize every library item and can add an offline track by pasting a YouTube link. The experience stays inside one Android APK: editing, downloading, conversion, import, playback, lyrics, and Glyph reactions require no companion PC, companion APK, or project-owned server.

The download function is intended only for the user's own content, content they have permission to download, and freely licensed or public-domain material. The application will state this at the point of use and will not support authenticated content, cookies, DRM circumvention, or access-control bypasses.

## Goals

- Let the user edit a track's square artwork, title, artist, and lyrics.
- Open an artwork editing screen after the user picks a replacement image.
- Let the user crop, pan, zoom, rotate, reset, and confirm the artwork before saving it.
- Show saved lyrics on the Now Playing screen.
- Let the user paste a single public YouTube video URL and download the best available audio on the phone.
- Convert that source to a highest-quality MP3, import it automatically, and keep it available offline.
- Show durable download progress and a useful error or cancellation state.
- Preserve existing local imports, playback, and Glyph behavior.

## Non-goals

- Playlists, channels, bulk downloading, search inside YouTube, or YouTube account login.
- Downloading members-only, age-restricted, region-blocked, paid, or DRM-protected media.
- Claiming that a 320 kbps MP3 is higher fidelity than YouTube's source stream. The UI will say `Best available → high-quality MP3`.
- Automatic lyrics lookup, synchronized lyrics, ID3 rewriting, cloud sync, or sharing downloaded files.
- A general-purpose photo editor with filters, drawing, or color correction.
- Automated tests, per the original project constraint. Verification will use lint, compilation, APK inspection, and a manual device checklist.

## Approaches considered

### 1. Independent on-device extractor and MP3 encoder — selected

Implement a narrow, clean-room YouTube audio extractor in Kotlin and run it inside the player. It reads public watch/player responses, resolves the best audio stream, uses an MIT-licensed JavaScript engine only when the current player requires a signature transform, downloads the stream, decodes it with Android media APIs, and encodes MP3 through an LGPL LAME native library. This delivers one APK without linking GPL code. The tradeoff is that it supports a much smaller surface than yt-dlp and must be maintained when YouTube changes its public player responses or JavaScript.

### 2. Project-owned conversion server

Send the URL to a backend and return an MP3. This produces a smaller Android application and centralizes extractor updates, but adds hosting cost, abuse prevention, storage, privacy, and an operational dependency. It was rejected because the selected experience must work locally without a server.

### 3. PC companion workflow

Keep yt-dlp on the computer and streamline file import. This is technically simpler and robust, but it does not deliver the requested phone-only flow.

### Rejected: port or wrap yt-dlp inside the player

Porting, translating, or adapting yt-dlp code and then labeling the result MIT would not be a clean-room implementation and would not remove its license obligations. The GPL Android wrapper also conflicts with distributing Nothing's closed-source AAR in the same combined APK. The selected implementation may reproduce externally observable behavior and public protocol handling, but it must not copy yt-dlp source, regex tables, tests, generated extractor code, or nontrivial implementation structure.

## User experience

### Library actions

The Library header keeps the existing red import button and adds a distinct link/download action. Tapping download opens a bottom sheet containing:

- a YouTube URL field;
- the label `Best available → high-quality MP3`;
- a short rights notice;
- a `DOWNLOAD` action disabled until a supported `youtube.com`, `music.youtube.com`, or `youtu.be` video URL is present.

Once submitted, the sheet becomes a progress card with these stages: preparing, downloading, converting, importing, complete. It shows percentage when yt-dlp supplies it, a determinate or indeterminate progress bar, and a cancel action. Completion closes the sheet only after the new track is present in Room; the library then highlights or scrolls to the imported item. Failures remain visible with a concise reason and retry action.

Only one active conversion runs at a time in the MVP. A second valid link is queued by WorkManager rather than starting another decode/encode pipeline.

### Track editor

Each available track row gains an overflow menu. `Edit track` opens a full-height bottom sheet with:

- current square artwork;
- title field;
- artist field;
- multiline lyrics field;
- `CANCEL` and `SAVE` actions.

Title is required after trimming. Artist may be blank and is displayed as `Unknown artist`. Lyrics may be empty. Saving changes only Nothing Player's Room data; it does not modify the source MP3 or its ID3 tags.

Tapping the artwork opens Android's photo picker. After a selection, the application opens its own artwork editor instead of saving immediately. The editor shows a square crop viewport and supports drag to position, pinch to zoom, 90-degree rotation, reset, cancel, and apply. Applying renders a square 640×640 JPEG at bounded quality and returns it to the track editor. The database is updated only when the parent editor's `SAVE` action is pressed.

### Now Playing and lyrics

The lower part of Now Playing gains a `LYRICS / GLYPH` selector. `GLYPH` preserves the current Matrix preview. `LYRICS` shows a vertically scrollable, quiet text view using the saved lyrics; when empty it shows `No lyrics added` with an edit shortcut. Playback controls remain reachable in both modes.

## Data design

Room moves from schema version 1 to version 2 with an explicit migration. Existing `title`, `artist`, and `artwork` columns remain the editable display values. The `tracks` table adds:

- `lyrics TEXT NOT NULL DEFAULT ''`;
- `sourceType TEXT NOT NULL DEFAULT 'DEVICE'` (`DEVICE` or `YOUTUBE`);
- `sourceUrl TEXT` for provenance and duplicate detection;
- `localFilePath TEXT` for app-owned downloads.

Existing rows migrate as `DEVICE` tracks with empty lyrics and null source fields. `Track`, `TrackEntity`, DAO update methods, repository mapping, Media3 metadata, mini-player, and Now Playing all consume edited display values.

A repeated device import must not overwrite user-edited title, artist, artwork, or lyrics. A repeated YouTube URL returns the existing track instead of creating a second database row unless its prior file is unavailable.

Downloaded media is stored under app-owned persistent storage in a dedicated `music` directory. It needs no broad media permission and is deleted when the corresponding downloaded track is removed. Device-imported files continue to use persisted SAF grants and are never deleted by the app.

The selected MVP behavior intentionally treats downloads as application data: uninstalling Nothing Player removes them. Exporting a downloaded MP3 to public `Music` or `Downloads` storage is outside this increment.

## Download architecture

- Add `INTERNET` and the foreground-service declarations needed by WorkManager for long-running downloads.
- Add WorkManager, OkHttp, a reviewed Android QuickJS binding, and a separately built LGPL LAME shared library. No yt-dlp, youtube-dl, NewPipe extractor, FFmpeg, or other GPL component is linked or copied.
- Validate and normalize the URL before enqueueing. Only a single YouTube video URL is accepted; obvious playlist parameters are stripped or rejected.
- A unique `DownloadTrackWorker` runs as a foreground worker with a notification and cancellation action.
- The clean-room extractor fetches the public watch document/player response, reads title, author, thumbnail, duration, and `streamingData`, and selects the highest-bitrate supported audio-only format. Direct stream URLs are used as-is. Ciphered URLs are resolved by fetching the referenced player JavaScript and executing only the extracted signature/n transform function in a sandboxed QuickJS context with no Android bridge, file access, or network access.
- Extraction is intentionally limited to ordinary public, non-live videos. It does not imitate alternate clients to bypass age, geographic, sign-in, bot, paid, or access restrictions.
- Download the selected WebM/Opus or MP4/AAC stream with the same required request headers, bounded redirects, resume-safe temporary output, content-length validation, and progress reporting.
- Decode the audio track to PCM through Android `MediaExtractor` and `MediaCodec`, then encode it through the separately linked LAME library using the highest practical VBR quality. This avoids FFmpeg and its optional GPL build surface while still producing a real MP3.
- Preserve available title/artist metadata and download the public thumbnail for the library artwork. ID3 writing is optional for the first implementation because Room remains the source of display metadata.
- Write to a temporary per-job directory, validate that the MP3 exists, has a readable duration, and is non-empty, then atomically move it into app music storage.
- Read the final file through the existing metadata pipeline, insert it into Room with `sourceType=YOUTUBE`, and only then delete temporary artifacts.
- On cancellation or failure, cancel network/decode work, close codecs and native encoder handles, and clean only that job's temporary directory. A completed library file is not removed by retry cleanup.
- Network loss, invalid/private/unavailable videos, unsupported player changes, conversion failures, low storage, and cancellation receive separate user-facing error categories.

The application does not send cookies, account credentials, device media, or library metadata to a project server. It does not download executable extractor updates. Network traffic for this feature is limited to the public video/watch/player, media CDN, and thumbnail endpoints needed for the URL the user submitted. Extractor fixes arrive only through a new signed APK release.

## Artwork processing

The crop editor is implemented with Compose gestures and bitmap rendering rather than a second editing dependency. It decodes a bounded preview, keeps crop transform state in the editor ViewModel, and performs the final crop/compression on `Dispatchers.Default/IO`. Rotation and crop calculations operate on the source orientation-corrected bitmap. Temporary picker access is read-only and no broad photo permission is requested.

The final 640×640 JPEG is capped to a safe database size by reducing quality if necessary. Existing imported embedded art remains at its current smaller thumbnail size until the user edits it.

## Lifecycle and failure behavior

- Track edits are transactional and survive process death after save.
- Closing either editor without save discards draft text and artwork.
- Playback queue synchronization keeps the current media ID and position when metadata changes.
- Deleting a currently playing downloaded track stops or advances playback before removing its file.
- A foreground notification keeps an active download visible when the app is backgrounded.
- Glyph analysis is unaffected and starts only when the completed MP3 is played.

## Licensing and distribution

The intended distribution remains GitHub source plus sideloaded APKs; Google Play and other stores are outside this increment.

Original application and extractor code remain MIT. QuickJS is MIT. LAME is LGPL, so the APK as a whole is not accurately described as containing only MIT code: it is an MIT application containing an explicitly identified LGPL shared library and Nothing's separately licensed proprietary SDK. Distribution must include license notices, LAME's corresponding source/version/build scripts or an equivalent compliant source offer, and the ability to rebuild/relink the published open-source application against a modified compatible LAME library. No GPL component may enter the dependency graph.

Nothing's proprietary Glyph Matrix AAR remains governed by its own EULA and outside the MIT application license. The existing deterministic AAR download step and vendor notice remain in place rather than relicensing or publishing the vendor binary as MIT.

## Verification

No automated test files will be added. Before delivery:

- run a clean lint and debug APK build;
- inspect the APK for required native ABIs and permissions;
- confirm the Room v1→v2 migration manually on an installed prior build without losing tracks;
- manually edit artwork/title/artist/lyrics and confirm all player surfaces update;
- manually download an authorized public test video with a direct URL and one requiring a current signature transform, observe foreground progress, cancel one run, retry, and play the completed MP3;
- verify playback, background audio, and all four Glyph modes on the Nothing Phone (4a) Pro;
- verify network-loss, invalid-link, unavailable-video, duplicate-link, and low-storage messages.

## Builder decisions left open

- Exact Compose state decomposition and file/class names.
- Exact wording and spacing within the established Nothing visual system.
- The pinned compatible WorkManager, OkHttp, QuickJS binding, and LAME source versions after dependency and license review.
- Whether a completed download sheet auto-dismisses after a short delay or waits for a tap, as long as success is clearly shown.
