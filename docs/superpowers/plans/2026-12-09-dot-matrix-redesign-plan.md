# Dot Matrix Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Переделать все основные экраны Nothing Player в единую AMOLED/dot-matrix систему из утверждённого референса, сохранив текущие playback, LRC, Glyph, EQ, импорт и загрузки.

**Architecture:** Существующая Jetpack Compose-навигация и view models сохраняются. Общие цвета, типографика, spacing, outline-контейнеры, dot-заголовки и playback dock выносятся в переиспользуемые UI-компоненты; экраны затем собираются из этих компонентов без изменения базы данных и playback service.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Media3 ExoPlayer, Room, Nothing Glyph Matrix SDK 2.0.

**Spec:** `docs/superpowers/specs/2026-12-09-dot-matrix-redesign-design.md`

## Global Constraints

- Canvas: `#090909` / AMOLED black.
- Accent: Nothing red `#FF3939` только для active/playback/error states.
- Сохранить текущие playback, LRC, waveform seekbar, Glyph, EQ, MP3 import/download и artist flows.
- Не добавлять тесты.
- APK проверять на подключённом Nothing Phone в портретной ориентации.

## Review Focus

- Длинные названия/имена артистов: ellipsis без перекрытия controls.
- LRC и plain text: synced highlight/scroll не должны ломать нижний playback dock.
- Track без artwork: fallback surface остаётся читаемым.
- Glyph permission/service unavailable: status и controls не должны становиться невидимыми.
- Маленький экран/gesture inset: нижний dock и системная навигация не перекрываются.

### Task 1: Shared dot-matrix design system

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Color.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Type.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/theme/Theme.kt`
- Create/modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/NothingUi.kt`

**Interfaces:**
- Produce `NothingDotTitle`, `NothingSectionLabel`, `NothingOutlineCard`, `NothingSegmentedControl`, `NothingRedButton` and shared spacing/shape constants.

- [ ] Define black/surface/red/white/gray tokens and accessible dark-theme contrast.
- [ ] Add dot-matrix title treatment with a readable fallback font.
- [ ] Add reusable outline surfaces, segmented controls and active-state styling.
- [ ] Build debug APK and verify existing Library still renders.
- [ ] Commit `feat: add dot matrix design system`.

### Task 2: Now Playing and Lyrics reference screens

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/player/NowPlayingScreen.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/WaveformSeekBar.kt`
- Reuse: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/ArtworkImage.kt`

**Interfaces:**
- Keep `PlayerDock` as the shared navigation/control surface for Lyrics, Audio, EQ and Glyph.
- Keep `LrcParser`-based active line selection driven by `PlaybackState.positionMs`.

- [ ] Match reference layout: dot title, large artwork, dot waveform, timestamps, transport controls and red active button.
- [ ] Preserve synced/plain lyrics toggle, smooth active-line color transition and auto-scroll.
- [ ] Keep artwork fallback and long-title ellipsis.
- [ ] Verify on device by opening current track and switching Now Playing/Lyrics repeatedly.
- [ ] Commit `feat: redesign now playing and lyrics`.

### Task 3: Library and Artists

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/ArtistSheet.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/components/MiniPlayer.kt`

**Interfaces:**
- Consume shared design components from Task 1; keep existing `LibraryViewModel` callbacks and drag reorder behavior.

- [ ] Replace Material-heavy cards with compact outline rows and small artwork discs.
- [ ] Keep only Tracks and Artists tabs; remove Albums/Playlists from visible navigation.
- [ ] Restyle artist list, track counts, attached-song actions and delete affordance.
- [ ] Preserve smooth drag reorder, mini-player and current-track state.
- [ ] Verify reorder, play, search and artist attachment on device.
- [ ] Commit `feat: redesign library and artists`.

### Task 4: Glyph and Equalizer

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/glyph/GlyphStudioScreen.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/equalizer/EqualizerScreen.kt`

**Interfaces:**
- Consume shared sections/controls; preserve `GlyphViewModel` and `EqualizerViewModel` APIs.

- [ ] Restyle Glyph preview as a bordered matrix display with dot controls and red active mode.
- [ ] Restyle EQ graph, presets and five bands with light text on dark surfaces.
- [ ] Keep permission/status/error states explicit and readable.
- [ ] Verify Glyph disabled/unsupported and EQ enabled/disabled states.
- [ ] Commit `feat: redesign glyph and equalizer`.

### Task 5: Create Song and Track Editor

**Files:**
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/CreateSongSheet.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/TrackEditorSheet.kt`
- Modify: `app/src/main/java/dev/noloquideus/nothingplayer/ui/library/MetadataSearchSheet.kt`

**Interfaces:**
- Preserve existing MP3 picker, URL download, metadata search, cover, lyrics, LRC and save callbacks.

- [ ] Convert bottom-sheet sections into full-height dot-matrix editor sections matching reference hierarchy.
- [ ] Use consistent source/metadata/lyrics cards and one red primary save action.
- [ ] Keep loading/error/download states visible without purple Material defaults.
- [ ] Verify create, edit, replace MP3 and attach LRC flows.
- [ ] Commit `feat: redesign song editors`.

### Task 6: Integration verification and release APK

**Files:**
- Modify only if required by integration: `app/src/main/java/dev/noloquideus/nothingplayer/ui/NothingPlayerApp.kt`
- Output: `app/build/outputs/apk/debug/app-debug.apk`

- [ ] Run `./gradlew.bat :app:assembleDebug`.
- [ ] Install APK with ADB on the connected Nothing Phone.
- [ ] Verify launch, Library, Now Playing, Lyrics/LRC, Glyph, EQ, artist and editor navigation.
- [ ] Capture screenshots of all redesigned screens for visual comparison.
- [ ] Commit final integration changes.

