# Library protection and lyrics search (0.10.1)

## Upgrade without losing audio

Install the update over the signed v0.10.0 release. Do not clear application data or uninstall. The database remains version 16, with its existing non-destructive migration chain. No automatic move or deletion of existing audio is performed.

In **Library → Backup / Recover Library**:
- **Export Library / Choose Folder**: select a folder using Android's file picker. An independent timestamped snapshot includes audio, LRC, JSON metadata, album membership and metadata-only tracks. Each copied audio file is verified using SHA-256. Existing files are never overwritten.
- **Recover from Music Folder**: select a folder containing music, a previous snapshot, or MP3/LRC pairs. Recovery is offline, additive, and hash-deduplicated. Existing entries are not overwritten; missing files can be reattached. Album membership is restored by audio hash or backup metadata ID.
- **Recover Unlinked Local Files**: scan private app-managed music for unreferenced audio without deleting it.
- **Use Default Music Folder**: future downloaded audio is mirrored to shared Music/Nothing Player via MediaStore. When a folder is explicitly chosen, new audio and sidecars are mirrored there instead.

A failed backup does not delete a successfully imported track. Check the warning in the protection dialog and export again if necessary. The internal copy remains the playback source, so backup needs additional space. Removing a library entry or version leaves its audio intact for recovery. Existing private MP3 files are not automatically copied until an explicit export. The default MediaStore destination contains audio only; choose a folder and export for LRC and metadata. Backup does not include credentials, full settings, listening history, or complete audio-variant relationships. Tracks removed by a previous uninstall or data clear cannot be restored by this feature unless another copy exists.

## Lyrics Search

Manual search now retains all LRCLIB candidates returned by its bounded query variants before filtering for actual timestamped text. Sources are queried independently; title-only, separate artist/title and Cyrillic transliteration are supported. Alternative artists and lengths remain visible in manual search; title/artist match and duration rank results, while automatic selection remains conservative. Detail queries for lrc.red and NetEase are capped and time-bounded to avoid excessive requests. Provider failures are reported without suppressing results from healthy sources. Edit title/artist and preview the lyrics before applying them. Existing lyrics are not overwritten by an automatic fill.

Provider limits and availability can still reduce the number of results. No claim is made that every track has 30 LRC variants.

## Verification

- JVM regression tests use synthetic LRCLIB responses including valid LRC after item 8, provider failures and duration ranking.
- Instrumentation tests check removal without deleting audio, preservation of existing LRC and Room migration 15 → 16.
- On a physical ARM64 device before broad rollout: install over v0.10.0, verify track count and playback; export to a folder, inspect the files and hashes; recover from the folder without duplicates; remove an entry and recover it; verify public copies survive uninstall on a disposable test library only; test several real tracks across providers.
