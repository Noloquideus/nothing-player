# Library protection, folder import and lyrics search

## Upgrade without losing audio

Install the update over an existing release signed with the same permanent key. Do not clear application data or uninstall. The database remains version 16, with its existing non-destructive migration chain. No automatic move or deletion of existing audio is performed.

In **Library → Backup Library**:
- **Export Library / Choose Folder**: select a folder using Android's file picker. An independent timestamped snapshot includes audio, LRC, JSON metadata, album membership and metadata-only tracks. Each copied audio file is verified using SHA-256. Existing files are never overwritten.
- **Use Default Music Folder**: future downloaded audio is mirrored to shared Music/Nothing Player via MediaStore. When a folder is explicitly chosen, new audio and sidecars are mirrored there instead.

A failed backup does not delete a successfully imported track. Check the warning in the protection dialog and export again if necessary. The internal copy remains the playback source, so backup needs additional space. Removing a library entry or version leaves its original audio intact. Existing private MP3 files are not automatically copied until an explicit export. The default MediaStore destination contains audio only; choose a folder and export for LRC and metadata. Backup does not include credentials, full settings, listening history, or complete audio-variant relationships. The previous Recovery actions and automatic JSON/album reconstruction are removed. Exports remain independent copies; import their MP3 files using the folder picker.

## Bulk MP3 import

Open **Library → + → Import MP3 folder**, select a directory in Android's system file picker, and grant access. Every directly contained .mp3 file (case-insensitive extension) is indexed. Subdirectories are not scanned. The app persists read access to the selected tree and plays the original files without moving or copying them. The original files must remain accessible. Existing rows and matching audio hashes, including alternative audio versions, are skipped; a bad file does not prevent other files from being imported. ID3 metadata and embedded artwork are read locally; matching .lrc files are imported without a network request. The operation reports added, skipped and failed counts. No automatic provider search runs during the batch; use the existing lyrics search afterwards. The individual/multi-file picker remains available.

## Lyrics Search

Manual search now retains all LRCLIB candidates returned by its bounded query variants before filtering for actual timestamped text. Sources are queried independently; title-only, separate artist/title and Cyrillic transliteration are supported. Alternative artists and lengths remain visible in manual search; title/artist match and duration rank results, while automatic selection remains conservative. Detail queries for lrc.red and NetEase are capped and time-bounded to avoid excessive requests. Provider failures are reported without suppressing results from healthy sources. Edit title/artist and preview the lyrics before applying them. Existing lyrics are not overwritten by an automatic fill.

Provider limits and availability can still reduce the number of results. No claim is made that every track has 30 LRC variants.

## Verification

- JVM regression tests use synthetic LRCLIB responses including valid LRC after item 8, provider failures and duration ranking.
- Instrumentation tests check removal without deleting audio, preservation of existing LRC and Room migration 15 → 16.
- On a physical ARM64 device before broad rollout: install over the current signed release, verify track count and playback; select a folder with multiple MP3s, a matching LRC, duplicates and a corrupt file; repeat the import and restart the app to verify persisted read access; verify export files and hashes; verify public copies survive uninstall on a disposable test library only; test several real tracks across providers.
