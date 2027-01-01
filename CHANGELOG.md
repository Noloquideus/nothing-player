# Changelog

All notable changes to Nothing Player are documented here.

## [Unreleased]

## [0.10.58] - 2027-01-02

### Added

- Add a 120 FPS visualization target, with frame pacing tied to display callbacks on Android.
- Model-specific Glyph rear-panel previews and automatic Android phone selection; preserve manual overrides and keep unsupported phones preview-only.

## [0.10.57] - 2027-01-02

### Added

- Attach alternate audio from supported links in Android Edit Track and from authorized direct audio files on Windows, keeping prior versions available.
- Recognize public SoundCloud track and official share links in the Android and Windows import flows; open the official creator-enabled download page and import the user's downloaded file without stream extraction.
- Preview public SoundCloud titles, uploader names and available artwork through official oEmbed without requesting audio.

### Changed

- Organize Edit Track into distinct metadata, audio, sound/playback and visual/lyrics sections, with a cover header, active-variant indicators and easier access to track-specific controls.

## [0.10.56] - 2026-12-29

### Fixed

- Import MP3, M4A, AAC, FLAC, WAV, OGG and OPUS files when selecting an audio folder on Android, with the same validation and duplicate protection.
- Update folder import labels and status messages to describe audio files rather than MP3 only.

## [0.10.55] - 2026-12-29

### Changed

- Show the active playback queue as a Library ordering on Android and a Library tab on Windows, with the regular track rows, search, editing and Now Playing access.
- Keep generated queue order explicit and retain the existing queue and album context when selecting a queued track.
- Reorder and remove tracks from the queue independently of library membership.

## [0.10.54] - 2026-12-27

### Added

- Add prominent playlist import shortcuts and best-effort public-link metadata imports for Spotify, YouTube and Apple Music, alongside official API and export options. Public-link results may be partial; audio is not retrieved.

### Changed

- Refine Connect on Android and Windows with adaptive room cards, device and latency indicators, playback progress, invitation and transfer panels.

### Fixed

- Apply the Nothing Player icon to Windows launchers, installers, windows and the system tray; validate native icon resources during packaging.

## [0.10.53] - 2026-12-27

### Added

- Connect for Android and Windows: discover local rooms, join through a QR code or invitation, and listen together using the host playback timeline, next-track prefetch, per-device volume and delay correction.
- Secure, opt-in library transfer of local audio, artwork, available lyrics/LRC and Audio DNA, with SHA-256 integrity verification and duplicate protection. No existing library files are overwritten.
- Android local-only Wi-Fi hotspot and foreground session notification; Windows uses its system mobile hotspot settings. Room transport is private-network TLS with an ephemeral pinned certificate and a random invitation. No cloud service or VPN is required.
- Add Connect setup, security and limitations documentation, loopback tests with multiple clients, Android instrumentation coverage and Windows silent WASAPI and transfer smoke tests. Physical cross-device timing still needs validation; the first release uses best-effort synchronization, not sample-accurate playback.

## [0.10.52] - 2026-12-27

### Added

- Add a Chrome and Firefox desktop companion with a Nothing-style mini-player, local library search, queue, synchronized lyric preview, volume, saved DSP presets and shortcuts to Now Playing, Studio and recognition.
- Register the bundled native messaging host only when enabled in Windows Settings. The local bridge is authenticated, uses bounded messages and a limited command set, and is disconnected when the application is closed or the feature is disabled.
- Publish unsigned Chrome and Firefox ZIPs and SHA-256 checksums alongside the Android and Windows release assets. Add reproducible desktop and browser UI screenshot galleries to the README.

## [0.10.51] - 2026-12-27

### Changed

- Rework Windows navigation into grouped, collapsible sections with a compact breadcrumb, Back/Forward shortcuts and theme-aware transitions.
- Redesign the adaptive Windows transport, library and Now Playing screens; smooth reactive progress and live cover lighting with independent Motion Lab controls, and add optional synchronized lyrics following.

### Fixed

- Preserve Windows library scroll anchors across navigation and restarts, including per-sort positions; isolate live playback updates from library rendering.
- Keep paused and stopped playback paused during seeking, preserve the current queue and playlist overrides when choosing queued tracks, and switch WASAPI endpoints without adding extra playback starts.
- Reject unavailable tracks and stale playback callbacks; preserve listening counters when editing metadata. Verify all 23 desktop pages, native audio playback, crossfade and the packaged Windows launcher.

## [0.10.50] - 2026-12-27

### Added

- Select a Nothing phone under Appearance or Glyph Studio. Phone (4a) Pro remains the default; use the official unified Glyph SDK for Phone (1), (2), (2a), (2a) Plus, (3a), (3a) Pro, (3), (4a) and (4b). Phone (3a) Lite is preview-only until its public SDK supports Glyph Light.
- Three device-specific built-in presets per other model, and editable custom patterns with 13×13 or 25×25 matrices and native, individually selectable light zones. Existing portable presets remain compatible.

### Fixed

- Keep library scrolling stable while listening statistics are updated. Restore the visible track and exact offset across navigation, search, sort changes and process recreation without altering the playback queue.
- Keep Glyph output bound to matching physical hardware only; close the previous SDK session before changing phone profiles.

## [0.10.49] - 2026-12-24

### Added

- Add a README gallery showing all Android home-screen widget types and supported size variants.

### Changed

- Play the selected recognition style as a smooth, launcher-side animation loop without a visible timer or per-second artwork updates; stop the animation when recognition ends.

### Fixed

- Start Recognize from its home-screen widget without opening the player; show listening, matching, cancellation and song result directly on the widget.
- Prevent clipped Audio DNA widget metrics with compact rows and size-aware expanded layout selection.

## [0.10.48] - 2026-12-24

### Added

- Add DSP Quick Switch (2×2) with two configurable EQ/device-profile shortcuts and confirmed session-only Pure Audio; Lyrics Live (4×2) with current/next saved LRC cues, playback progress and one-tap opening; Music Radar (2×2) for randomly playing local tracks or albums; Listening Wrapped (4×2) with actual daily listening time, top artist and hour activity.
- Add a 2×2 Recognize home-screen widget using the selected recognition button design and current theme. Tap opens Recognize and starts listening after foreground and microphone permission checks; launcher artwork updates automatically on style changes.

### Changed

- Refine the home-screen widget layouts and animate the Vinyl record at 33 1/3 RPM in the launcher while audio is actually playing; pause uses a stationary layout. Position updates no longer resend the record bitmap or restart rotation.

### Fixed

- Refresh playback widgets immediately on play/pause, seek, track change and updated media metadata, serialize rapid control taps across receiver instances while retaining the existing Vinyl and compact artwork designs.

## [0.10.47] - 2026-12-23

### Added

- First public Windows x64 release: native Compose Desktop player with local library, playlists, queue, audio variants, Audio DNA, listening statistics, Library Doctor and Windows WASAPI playback.
- Windows Studio includes shared Nothing DSP, FAUST, FFmpeg, SotF and FIR/convolution, Smart Gain, A/B/X, device correction and opt-in exclusive playback for supported PCM formats.
- Windows visual customization includes Live Cover, reactive progress bars, virtual Glyph, recognition animations, Motion Lab, Theme Studio and custom colors.
- Windows online catalogs, radio, authorized metadata imports, lyrics editing and optional local Whisper.cpp transcription; account-dependent services require appropriate credentials.
- Add Android-compatible backup transfers and shared settings/profile import; this is file-based transfer, not automatic live synchronization.
- Publish signed Android APK and Windows EXE/MSI/portable ZIP together, with SHA-256 checksums. Windows installers are not yet Authenticode-signed.

### Changed

- Split reusable audio, library, playback, visualization and network logic into independent shared JVM modules.

### Fixed

- Keep crossfade and track-bound A/B loops running under the playback service rather than the visible activity. Respect pauses, seeks, audio-focus suppression, route changes and secondary buffering; isolate overlap DSP ownership and use ordinary transitions for the session-bound Android AudioFX engine.
- Centralize local and streaming playback recovery with bounded per-item/queue retries. Cancel stale retry requests on user actions and avoid restarting a paused track or circling a broken repeat-all queue.
- Preserve edited queue membership and order during library refresh and reconnection, fix Play Next placement (including shuffle), and restore positions only for the same media item.
- Resolve device correction from the primary AudioTrack or the system's anticipated media route while paused. Never reuse disconnected device identities or automatically select a profile for ambiguous multi-output routing.
- Prevent Crossfade from pausing the primary player at the end of a track. The Media3 queue now advances naturally, then resumes at the matching overlap position; manual skips, changed queues and unavailable secondary streams fall back to ordinary playback.

## [0.10.46] - 2026-12-23

### Changed

- Replace imported and long designed FIR overlap-save transforms with causal non-uniform partitioned convolution: a small direct head, precomputed fixed FFT tiers capped at 4096 points, reusable channel/work buffers, and in-place processing without added block latency. Preserve arbitrary callback sizes, stereo and complete drain tails. On a Nothing Phone (4a) Pro, the warmed 32,768-tap stereo / 256-frame synthetic comparison measured 8.47 → 0.47 ms mean per block (18×); see [benchmark details](docs/fir-safety-benchmark.md).
- Harden Smart Gain against stale settings and DSP transitions with per-chain safety caps, guarded DSP configuration acceptance, prepared FIR peak bounds and ramped ordinary gain changes. Show observed app-PCM clipping/headroom separately from estimated reserves; no guarantee for system effects, unobserved hardware or all signal peaks.

- Match Smart Gain, DSP Battle, Signal Path and Pure Audio to the Studio instrument tiles with theme-aware meters and signal diagrams. Live indicators use measured/reportable state; the A/B illustration is schematic.

- Expand Library Doctor and move it directly into Library: inspect local audio containers and SHA-256 checksums, review exact and possible duplicates, find missing or invalid artwork, lyrics and tags, and run scoped batch repairs. Duplicate entries are moved to Recently removed without deleting audio files; online enrichment and permanent cleanup require confirmation.
- Rework Listening Wrapped with real active listening time, period and year selection, artist, track and genre rankings, listening-hours heatmap and musical discoveries. Preserve existing day/session history and record hourly duration from this update; missing local genre tags remain unknown.
- Extend DSP Battle to Sound A/B: compare independent snapshots of current sound, presets, device-correction profiles and dry reference, edit EQ/FX per side, match loudness and run blind ABX on the same local excerpt without altering playback settings.

## [0.10.45] - 2026-12-22

### Added

- Add Smart Gain in Studio: opt-in measured track/collection loudness normalization from Audio DNA, adjustable target and estimated DSP headroom, with peak-aware gain limits and separate crossfade gain stages. No changes to source media.

- Add DSP Battle in Studio: two isolated offline DSP renders of the same local excerpt, measured loudness matching, A/B previews and randomized blind ABX tests. The system Android AudioFX backend is excluded because it cannot render offline.

- Add Convolution Studio inside Acoustic Lab: import, preview, enable, bypass or reset a bounded WAV impulse response; convert it to the active PCM rate, apply conservative headroom and run it inside the FIR engine without changing the original file.

- Add Signal Path in Studio: report the primary local stream's source, decoder, PCM, runtime DSP, gain, AudioTrack configuration and observed route; distinguish unknown hardware and system stages.

- Add Pure Audio in Studio: session-only opt-in negotiation of an exact compatible Android USB bit-perfect mixer, bypass app processing on the accepted path, report format and actual route separately, and safely restore normal playback if unsupported.

## [0.10.44] - 2026-12-22

### Changed

- Simplify Add Music into clear local-file, folder, catalog-search, link and metadata-only routes. Keep cancelled document selection in the chooser, validate links before importing, confirm metadata-only additions, show search source selection on demand and provide a clear import completion action.

- Match Acoustic Lab to Studio with a real device-correction response preview, active output/profile status and consistent theme-aware navigation cards.

- Retire favorites throughout the player: remove track hearts, favorite filters and artist sorting, favorite-based radio recommendations and Motion Lab's retired heart effect. Preserve legacy database and backup fields plus user-created custom radio stations.

### Added

- Reorganize navigation around Library, Discover, Recognize, Studio and Settings. Library has direct local/imported source switching and listening stats; Discover contains online browsing, radio, network and discovery mix; Studio has Sound and Visual tabs, device profiles, Glyph, Live Cover, progress and recognition styling. Add a global online mini-player and direct queue builder access from Now Playing. Keep legacy theme preset identifiers compatible. Replace all four illustrated navigation tiles with the same theme-aware icon, title and description cards.

- Add an independent Live Cover RGB lighting switch that removes all colored overlays while keeping the artwork pulse and progress-bar reaction.

- Link Live Cover and progress bar by default: one interpolated audio response, shared RGB and sensitivity, optional independent settings, and a combined preview.

- Add Live Cover for local and online playback: Pulse, Halo and Matrix styles, shared Glyph audio analysis, frequency-based bass/presence/percussion reaction, adjustable sensitivity and RGB palette, simulated previews and reset in Appearance.
- Remove the default Now Playing title to give the artwork a cleaner header; keep Back, Audio information and optional custom theme header titles.

- Expand Online Listening into Browse, Library and Player tabs with playback controls and an online queue. Import Spotify JSON/ZIP, Apple Music XML/CSV, YouTube Music Takeout and VK CSV/M3U metadata; preview and save local playlists, match tracks against connected streaming sources, and play resolved matches. Add optional official Spotify PKCE read-only authorization and YouTube Data API public playlist import.

- Automatically find exact local/online matches, artwork and lyrics at import; display track assets and queue creator-authorized Audius/Jamendo offline downloads through the local library pipeline.

- Expand keyless Apple Music imports with nested privacy-library archives, track ID playlist mapping, UTF-16 exports, and personal pasted track lists for Spotify and Apple Music.

- Add keyless VK, Yandex Music and SoundCloud metadata transfers from personal JSON/CSV/TXT/ZIP, VK audio-list HTML and pasted lists, with sanitized original track links.

## [0.10.43] - 2026-12-22

### Added

- Add the Nothing Motion System across navigation, the player, library and Studio. Motion Lab exposes 41 independently configurable effects with live previews, individual reset and confirmed global reset.
- Add Theme Studio with built-in and custom presets, live preview, editable palettes, typography, tile layout and local JSON import/export.
- Add a shared, full-spectrum RGB/HEX color picker and a persistent reusable palette for Theme Studio and player progress.
- Expose the full 32-filter FAUST and 64-filter SotF banks with independently saved bands, adjustable filter counts, neutral extra slots and scrollable editors. Reserve capacity for compatible device correction.
- Expose FFmpeg Loudness and Notch controls and Android AudioFX tone effects backed by its system EQ, including session-scoped dynamics where supported.
- Add six selectable Recognize button designs: Dot Matrix, Radar, Orbit, Pulse Orb, Signal Pad and Prism. Each has a centered, text-free visual, real listening animation, capture progress, matching state and a simulated settings preview that does not use the microphone.
- Extend visual previews across Motion Lab, the RGB picker, Theme Studio, Glyph Studio, the track editor and language settings.
- Add UI, Audio and System tabs to Diagnostics, with local frame timing charts, jank counts, rolling percentiles, reset and refresh controls, engine status, DSP timing, memory, storage, permissions and a previewable diagnostic report.

### Changed

- Make player progress indicators more dimensional, high-contrast and responsive across the played section, including radial and waveform designs. Add adjustable sensitivity and color, and Off, Played and Full track reaction modes.
- Redesign Settings with clearer navigation, toggles, selected states and accents. Split Appearance into theme, motion, progress and recognition settings; simplify Playback and remove the duplicate Studio shortcut.
- Consolidate Privacy into Diagnostics, preserving listening history, permission management and confirmed credential removal. Retire the old Privacy tile from Theme Studio without breaking existing preset imports.
- Add an Experimental settings page with clearly marked active and planned features, toggleable Online Listening and short descriptions for unfinished ideas. Expand the roadmap with library transfer and personal design.

### Fixed

- Distinguish idle DSP engines from unavailable backends, keep runtime status tied to the active native instance, and preserve supported system dynamics settings when compression is bypassed.
- Keep Recognize artwork centered through idle, listening and matching. Interpolate the drawing in one canvas, remove animated blur and keep controls in a stable layout to reduce transition overhead.

## [0.10.42] - 2026-12-22

### Fixed

- Roll back a storage move by deleting only documents created by that move.
- Keep the downloaded update package outside the temporary cache and skip it when clearing cache.
- Resume playback after restart only for the same restored track and an available audio output.
- Pause library reconciliation while a storage move journal is still open.
- Refresh permission status when returning from Android settings, and show Diagnostics instead of unfinished performance modes.
- Move and delete only files recorded in the library or the app file registry, and keep sidecar files beside a known library track.
- Recheck destination files before deleting originals, and pause the move if the storage is unavailable.
- List Storage Access Framework children through the tree URI instead of a single-document URI.
- Recover an interrupted storage move before reconciling the library, and lock move and recovery in the repository.
- Record each destination before copying, and append journal lines instead of rewriting the whole journal.
- Abandon a failed update session, restore a verified update package after process death, and keep that package if installation is cancelled.
- Reject a storage folder that matches or nests inside the current folder of the same type, and require the same provider when checking ownership.
- Move only Nothing Player files, copy nested folders, verify size and checksum, and delete originals only after the database update.
- Reject a storage folder that matches or nests inside the library, saved-files or backup folder.
- Resume or roll back an interrupted storage move from a journal, and ask before moving files.
- Write the update APK off the main thread and ignore a second install tap while installation is running.

### Changed

- Rebuild the Settings pages as working panels for appearance, language, integrations, playback, storage, performance and privacy.
- Show the library, saved-files and backup paths as Storage buttons.

## [0.10.41] - 2026-12-22

### Fixed

- Restore the previous DSP engine with its own format and settings after a failed pre-audio replacement.

### Changed

- Rebuild Settings as Appearance, Language, Integrations, Playback, Storage, Performance, Privacy and About. Keep Integrations, and move Coming soon into About.
- Lay the settings tiles out as equal squares, two per row, and rebuild About with the project page. Keep the planned services on Roadmap.
- Show the installed build, audio engines, libraries and integrations on Build Information, and open Roadmap from the former Report Issue tile.
- Draw a route mark on the Roadmap tile.
- Turn the Updates tile into a scan that checks GitHub, then downloads and installs a newer release.
- Remove View Project from the About project page.
- Finish the update scan animation before showing the result, then return the tile to Updates after the checkmark.
- Keep a found update on the tile until it is installed, and check for releases when the app starts and every six hours.
- Match the Updates tile to the other About tiles, drop Open-source licenses, and make Build Information its own wide tile.
- Open the changelog inside About, split by version, instead of sending the tile to GitHub.
- Size the settings tiles to the full width of each row.
- Switch the whole interface between English and Russian from Language.
- Add a fully customizable interface to the roadmap.
- Let Storage choose the library, saved-files and backup folders, and move the existing files when a folder changes.
- Show the library, saved-files and backup paths on Storage.

## [0.10.40] - 2026-12-21

### Fixed

- Serialize DSP engine ownership so process, live settings, and close cannot overlap, and close each engine exactly once.
- Keep leftover PCM across short outputs, FIFO overflow, crossfade saturation, and EOS, and drain only the caller-provided room.
- Report FFmpeg consume and error status so a failed graph no longer looks like a silent zero-length block or a second pass over accepted PCM.
- Fill DSP latency from real frame counts and hold outgoing PCM so a delay increase cannot replay or skip markers.
- Snapshot catch-up history with its serial and enforce one deadline from preparation through activation.
- Recover software DSP after an AudioFX failure on the prepare worker, with a temporary bypass until the candidate is ready.
- Keep Signal Monitor configure, reset, and release commands, and ignore PCM from older stream epochs.
- Stop the Signal Monitor worker on release, keep decode scratch on the producer, and wake the worker without 4 ms polling.
- Keep DSP engine close and configure off the playback lock, and replace a prepared engine only at a PCM block boundary.
- Bind each Signal Monitor loudness meter to its worker and analyze queued PCM after control commands.
- Close DSP engines even after the prepare executor stops, finish reset off the caller lock, and reject a stale initial engine configuration.

## [0.10.39] - 2026-12-21

### Added

- Add a DSP Performance tile in Studio with realtime budget, underrun, JNI and FIFO diagnostics.

### Changed

- Replace the Studio visualizer tile with DSP Performance and remove that tile from Hub.
- Swap the Studio DSP Performance and Speed / Pitch tiles, and label every Studio tile and screen with its name.

### Fixed

- Keep leftover realtime PCM in a bounded output FIFO, stop FFmpeg from reprocessing a consumed block, and restore software DSP with a new generation after an AudioFX failure.
- Count Signal Monitor skipped frames, cap crossfade pending buffers, fill latency without silence or marker replay, and publish DSP deadline misses separately from AudioTrack underruns.
- Keep FIFO overflow blocks, and warm restored software DSP from history after an AudioFX failure.
- Reuse realtime PCM, FFT and JNI buffers on the audio callback, skip inactive EQ bands, precompute per-frame coefficients, queue live DSP settings off the process lock, and move Signal Monitor analysis off the audio thread.
- Keep the previous DSP engine running when preparation exceeds its budget, and pause Signal Monitor analysis while Studio and Audio Lab are closed.
- Keep the playback controller connected when one MainActivity stops while another is still started, and launch a single MainActivity task so debug taps can start music.
- Retry Gradle plugin downloads in CI so a transient KSP resolution failure does not fail the build.

## [0.10.38] - 2026-12-21

### Fixed

- Confirm Android AudioFX actually turned off before software DSP takes PCM, keep the effect on until the software candidate is ready, and restore the saved software engine if activation fails.
- Align crossfade streams to one latency budget, mix FIFO frames by time, and keep queued PCM when DSP is turned off.
- Apply prepared engine settings before publishing them, and abandon a late catch-up without marking the candidate ready.
- Keep software DSP silent until Android AudioFX actually turns off, and keep the previous owner if that disarm or activation fails.
- Warm a prepared engine only on the prepare thread, catch up the new PCM tail, and clear the catch-up flag when preparation throws.
- Mix an overflowing crossfade as one timeline and do not reload a delay line with PCM that has already been played.

## [0.10.37] - 2026-12-21

### Fixed

- Bypass a disabled DSP immediately so drain does not keep an enabled engine tail, and keep held alignment across an AudioFX passthrough.
- Stop replaying already emitted PCM when latency grows, and mix FIFO overflow by frame time instead of concatenating both tails.
- Disarm Android AudioFX before software DSP takes PCM, and restore the previous software owner if system activation fails.
- Warm a prepared engine without sharing it with live setting changes, catch up only the new PCM, and clear a failed catch-up.

## [0.10.36] - 2026-12-21

### Fixed

- Prepare Android AudioFX without taking PCM ownership, then activate it only after the router switches to passthrough.
- Catch up prepared engines off the audio thread without holding the router lock, and keep limiter and engine switches continuous without replaying recent PCM.
- Keep FIFO overflow leftovers in chronological order, drain held latency after DSP is turned off, and follow FFmpeg applied settings for preamp, limiter, and latency.

## [0.10.35] - 2026-12-21

### Fixed

- Keep mixed crossfade PCM ahead of leftover FIFO frames, drain held latency after DSP is turned off, and cap transition FIFOs.
- Catch up prepared engines off the audio thread, finish an active crossfade before the next switch, and rebuild FFmpeg only after the live graph is actually lost.
- Crossfade limiter and bypass latency changes, and wait for Android AudioFX to attach before treating that engine as confirmed.

## [0.10.34] - 2026-12-21

### Fixed

- Keep one PCM owner across Nothing DSP and native engines so a switch cannot apply preamp twice.
- Hold latency alignment after a crossfade, clear seek history, and refuse a failed engine configuration.
- Drain a backend tail only after that backend processed enabled audio, and keep FFmpeg crossfades alive when block sizes differ.
- Restore Nyquist-disabled bands from the original profile when the sample rate rises, and reset integrated loudness on seek.
- Reject Faust chains longer than 32 bands in JNI, check SotF rollback results, and report gain reduction from the active backend.
- Keep latency alignment across later engine switches, drop stale warmup after seek, and emit each crossfade frame once.
- Drain the held alignment tail, release a dead FFmpeg graph after a failed rollback, and close native engines before a 5.1/7.1 bypass.
- Keep Nothing DSP processing on multichannel PCM, finish AudioFX ownership after seek, and stop replaying limiter delay after the limiter is turned back on.

## [0.10.33] - 2026-12-21

### Fixed

- Keep Faust limiter ceiling, latency and drain tied to the limiter switch, and apply Dynamic Bass, notch and shelf Q as frequency-selective filters.
- Report FIR group delay, drain the convolution tail at end of stream, and keep FFmpeg live updates transactional without substituting silent PCM blocks.
- Return SotF JNI apply failures, keep last-known-good settings, and refuse EQ profiles that exceed the selected backend capability.
- Bypass unsupported channel layouts without remixing PCM, give one engine ownership of the Media3 buffer, and crossfade backend switches after latency alignment.
- Show pre-DSP and post-DSP Signal Monitor values in Studio and Audio Lab, including the AudioFX note that Media3 PCM excludes the system post-effect.
- Hand PCM ownership back to Nothing DSP after Android AudioFX, including when the native router has no engine instance.
- Show the Effects controls for FFmpeg, FIR, Faust and SotF instead of hiding them behind the Nothing DSP parametric flag.
- Run FFmpeg, FIR, Faust and SotF effects inside those engines instead of routing them through the Nothing DSP processor.
- Keep the FFmpeg engine available when loudness or notch filters are requested, and report FIR/FFmpeg runtime readiness instead of leaving those engines marked unavailable.
- Keep a pending DSP engine switch alive across seek and re-prepare it when the active instance no longer matches the selected configuration.
- Apply live EQ gain, preamp and coefficient updates on the current engine, and debounce heavy FIR or engine rebuilds so slider motion does not recreate DSP on every change.
- Catch sharp limiter peaks with look-ahead on the FIR, Faust and SotF fallback chains, keep a hard -1 dBFS ceiling, and drain delayed samples at end of stream.
- Update FFmpeg graph parameters in place, keep Q for pass and shelf filters, distinguish EAGAIN from hard graph errors, and return the native tail instead of dropping it.
- Compare FIR and FFmpeg rebuilds against the actually applied configuration so a pending frequency change cannot be treated as already live.
- Run the full Faust effect chain from the Faust program, including the look-ahead limiter and hard ceiling.
- Keep SotF configuration errors visible after later successful audio blocks, wait for the DSP prepare worker outside the router lock, and require confirmation before permanent deletion of shared library files.
- Keep Global EQ independent from device correction, follow the actual playback route, restore deleted tracks on reimport, and keep listening history after a track is removed.
- Make Library Doctor repair missing metadata and remove orphaned managed files, publish runtime status from the active DSP instance, and validate EQ settings through one runtime contract.
- Keep Nothing DSP ready as soon as it is selected, and let SotF run EQ chains longer than 20 filters when device correction and Clarity are both active.

### Changed

- Build the pinned upstream SotF Rust plugins and AutoEQ optimizer into the arm64 APK.
- Route SotF EQ, gain, dynamic bass, stereo image, loudness compensation, compressor and limiter through upstream Rust code; restore the configured filters after an audio pipeline flush.
- Fit imported measurement curves with the upstream AutoEQ optimizer instead of assigning raw samples to the nearest EQ bands.

## [0.10.30] - 2026-12-19

### Added

- Added Smart Search with metadata, Audio DNA and similar-track modes.
- Added target-sound DNA controls, BPM/key filters, ranked matches, pagination and playlist saving.
- Added Hub entries and screens for Backup & Recovery and Library Doctor.

### Changed

- Standardized Back navigation placement and icon treatment across screens.
- Removed the unused More button from the My Tracks toolbar.

## [0.10.28] - 2026-12-19

### Added

- Added the FAUST realtime DSP engine generated from the checked-in `NothingFaust.dsp` source.
- Connected the FIR / Convolution engine to the Media3 realtime processor chain.


## [0.10.27] - 2026-12-18

### Added

- Added automatic Audio DNA analysis for all available library tracks at application startup.
- Added paginated Audio DNA scheduling in pages of eight tracks to keep large libraries responsive.
- Added automatic Audio DNA scheduling for newly imported tracks and tracks whose audio source hash changed.

### Changed

- Reused persisted Room profiles and analysis task states so completed tracks are not decoded again unnecessarily.

## [0.10.26] - 2026-12-18

### Added

- Added a Nothing-style Artists catalog with grid/list layouts, search and sorting.
- Added artist detail screens with artwork fallback, playback statistics, album-style artwork row and track list.
- Added Play all and Shuffle actions for an artist.
- Added a Nothing-style Playlists catalog with grid/list layouts, search, sorting and a New playlist card.
- Added an explicit Original playlist playback mode alongside Random, Discovery, DNA Queue and Harmony.

### Changed

- Reworked playlist cards to use large artwork, track counts and a compact Nothing-style layout.
- Kept playlist and artist playback actions connected to the existing playback queue and preserved library data during debug installation.

## [0.10.25] - 2026-12-18

### Added

- Added a real-time Signal Monitor fed from the Media3 PCM processor.
- Added libebur128 streaming measurements for momentary, short-term and integrated loudness plus true peak.
- Added a Nothing-style monitor layout with L/R meters, LUFS cards, true peak, gain reduction and clipping status.
- Added Android AudioFX as a real system equalizer engine alongside Nothing DSP.
- Added Audio Lab peak history, integrated LUFS, clipping count and statistics reset.
- Added Speed & Pitch presets: Original, Slowed, Nightcore and Practice.
- Added functional crossfade presets: Equal power, Linear, Smooth, Long blend and Quick cut.

### Changed

- Replaced the limiter's per-sample full-buffer peak scan with an O(1) monotonic peak queue.
- Added a 4 ms look-ahead limiter drain at end of stream so delayed samples are not lost.
- Improved True Peak estimation with 4× inter-sample interpolation when native measurement is unavailable.
- Reset limiter, compressor, filter, loudness and dynamic-bass state when bypass, engine mode or limiter settings change.
- Kept bypass transparent while allowing the processor chain to observe PCM for monitoring.
- Reworked the AudioFX engine selector into a compact Nothing-style dropdown with future engine placeholders.
- Made crossfade curves apply to the real dual-player transition instead of only the preview graph.

### Fixed

- Prevented stale delayed samples from leaking into playback after switching bypass or DSP modes.
- Prevented old loudness windows from carrying over when seeking or changing tracks.
- Preserved application data while installing the debug build used to validate the Studio updates.

## [0.10.17] - 2026-12-16

- Redesigned Vinyl Player as a 2×2 widget with optional 3×3/4×4 resizing.
- Added centered circular artwork, visible tonearm, playback status dot and full-widget Play/Pause action.
- Removed light borders from all home-screen widgets.

## [0.10.16] - 2026-12-16

- Fixed widget overlays for Nothing Launcher `RemoteViews` inflation.
- Made the compact music widget a full-cover tap target with visible play/pause feedback.
- Kept the debug application installable alongside production as `dev.noloquideus.nothingplayer.debug`.

## [0.10.14] - 2026-12-16

- Rebuilt the synchronized `main` branch as a fresh signed release APK.
- Preserved the adaptive control, Audio DNA and Vinyl widget implementation from `v0.10.13`.

## [0.10.13] - 2026-12-16

- Replaced the legacy home-screen widget set with one resizable music-control widget.
- Added adaptive compact and expanded Audio DNA widget layouts.
- Added the Vinyl Player widget with artwork, play/pause and full-cover background.
- Removed obsolete listening-stats and duplicate now-playing widget providers.

## [0.10.12] - 2026-12-15

- Added Wear OS media-session support with a stable session ID and app launch action.
- Added GitHub release update checks with rate limiting and release notifications.
- Added an Audio DNA home-screen widget with BPM, key, LUFS, energy, bass and Glyph recommendation.
- Added a Quick Settings tile for play/pause control.
- Added full-cover, center-cropped artwork layers to now-playing widgets.

## [0.10.9] - 2026-12-15

- Added equal-power Crossfade 2.0 with readiness synchronization.
- Applied parametric EQ with real Q-aware biquad filters to both overlapping streams.
- Reworked ReplayGain to use decoded libebur128 LUFS and True Peak measurements.
- Fixed manual lyrics search so alternative duration candidates are retained and ranked.

## [0.10.4] - 2026-12-14

- Restored the Lyrics format switch and managed track bundles.
- Improved embedded lyrics, artwork and audio-file handling.

## [0.10.0] - 2026-12-13

- Added Audio DNA analysis, recognition improvements and expanded Glyph effects.
- Added listening statistics and responsive home-screen widgets.

## [0.9.0] - 2026-12-12

- Added listening statistics, year summaries and responsive widgets.

## [0.8.0] - 2026-12-12

- Added offline Audio DNA track analysis.

## [0.7.0] - 2026-12-11

- Added music recognition and multiple lyrics providers.

## [0.6.0] - 2026-12-10

- Added overlapping crossfade and parametric equalizer foundations.

## [0.5.0] - 2026-12-10

- Added A-B repeat and 10-band equalizer controls.

[0.10.12]: https://github.com/Noloquideus/nothing-player/releases/tag/v0.10.12
