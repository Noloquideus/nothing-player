# Library protection, folder import and lyrics search

## Upgrade without losing audio

Install the update over an existing release signed with the same permanent key. Do not clear application data or uninstall. The database remains version 16, with its existing non-destructive migration chain. No automatic move or deletion of existing audio is performed.

## Shared file storage

New downloaded music and lyrics are stored in the visible internal-storage folder **Download/Nothing Player/** using Android MediaStore Downloads. There is no permanent private copy of newly downloaded audio. Files are staged in the app cache while downloading/converting, verified by SHA-256, published with IS_PENDING and then referenced by content URI. The temporary file is discarded after processing. Playback, audio variants, Audio DNA, ReplayGain and lyrics transcription resolve the same audio location, including legacy paths and imported document URIs.

Synchronized lyrics are saved as UTF-8 .lrc, plain lyrics as .txt. New or edited lyrics are saved on import, search result application, manual edits and transcription. Identical versions are reused; changed lyrics get a timestamped revision without overwriting existing files. Room retains a local text copy and library metadata for fast display; the public files are independently accessible. If publication fails, the text remains in Room and the Library backup dialog displays a warning. A missing text is not fabricated. Folder-imported audio remains in the selected original folder; its saved lyrics are also written to the public Nothing Player folder.

In **Library → Backup Library → Export Library**, select a separate destination using Android's file picker. An independent timestamped snapshot includes audio, LRC/TXT, JSON metadata, album membership and metadata-only tracks. Each copied audio file is verified using SHA-256. Existing files are never overwritten. The export choice does not change primary storage.

Public files are designed to survive uninstall/data clearing; after reinstall grant access again using the folder importer. Database metadata/settings are not guaranteed to survive uninstall, and no Recovery/JSON reconstruction is provided. Existing private MP3 files from older versions are not moved or deleted automatically; export them explicitly if needed. Removing an entry or variant leaves its original audio intact.

## Bulk MP3 import

Open **Library → + → Import MP3 folder**, select a directory in Android's system file picker, and grant access. Every directly contained .mp3 file (case-insensitive extension) is indexed. Subdirectories are not scanned. The app persists read access to the selected tree and plays the original files without moving or copying them. The original files must remain accessible. Existing rows and matching audio hashes, including alternative audio versions, are skipped; a bad file does not prevent other files from being imported. ID3 metadata and embedded artwork are read locally; matching .lrc and .txt files, including the latest Nothing Player lyric revisions, are imported without a network request. The operation reports added, skipped and failed counts. No automatic provider search runs during the batch; use the existing lyrics search afterwards. The individual/multi-file picker remains available.

## Lyrics Search

Manual search now retains all LRCLIB candidates returned by its bounded query variants before filtering for actual timestamped text. Sources are queried independently; title-only, separate artist/title and Cyrillic transliteration are supported. Alternative artists and lengths remain visible in manual search; title/artist match and duration rank results, while automatic selection remains conservative. Detail queries for lrc.red and NetEase are capped and time-bounded to avoid excessive requests. Provider failures are reported without suppressing results from healthy sources. Edit title/artist and preview the lyrics before applying them. Existing lyrics are not overwritten by an automatic fill.

Provider limits and availability can still reduce the number of results. No claim is made that every track has 30 LRC variants.

## Verification

- JVM regression tests use synthetic LRCLIB responses including valid LRC after item 8, provider failures and duration ranking.
- Instrumentation tests check public audio after staging cleanup, public lyric extensions and revisions, legacy and content URI resolution, removal without deleting audio, preservation of existing LRC and Room migration 15 → 16.
- On a physical ARM64 device before broad rollout: install over the current signed release, verify track count and playback; select a folder with multiple MP3s, a matching LRC, duplicates and a corrupt file; repeat the import and restart the app to verify persisted read access; download a permitted MP3 and play it directly from the shared folder, edit or generate lyrics and inspect the resulting files, exercise ReplayGain and Audio DNA; verify export files and hashes; verify public files survive uninstall on a disposable test library only; test several real tracks across providers.
