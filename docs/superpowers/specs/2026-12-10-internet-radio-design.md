# Internet Radio Design

## Intent

Add an Internet Radio area to Nothing Player using the public Radio Browser
catalog. Users should be able to discover stations, search by name, filter by
country or genre, save favorites locally, and play a station through the same
Media3 player, mini-player, notification, background playback, and Glyph
pipeline used by local tracks.

## Goals

- Add a native `Radio` destination styled like the existing Nothing Player UI.
- Load stations from Radio Browser's JSON API without an API key or backend.
- Support featured stations, name search, country/genre filters, and station
  details (name, country, tags, codec, bitrate, favicon when available).
- Play direct `url_resolved` streams through the existing `PlaybackConnection`.
- Persist favorite station UUIDs locally and allow removing favorites.
- Handle network errors, missing stream URLs, and malformed station data without
  crashing the app.

## Non-goals

- Recording, downloading, or caching radio streams.
- User accounts or cloud-synced favorites.
- Replacing the existing local-track queue or metadata model.
- Embedding radio-browser.info in a WebView.

## Chosen approach

Use a small OkHttp-based `RadioBrowserRepository` with a rotating API mirror
(`all.api.radio-browser.info` first, then a resolved mirror) and kotlinx
serialization DTOs. Convert a selected station to a Media3 `MediaItem` with a
stable `radio:<uuid>` media ID and metadata, then expose it through the current
playback connection. A dedicated `RadioViewModel` owns search/filter state and
local favorites; the new Compose screen renders featured, filtered, and saved
station lists.

The WebView and separate playback-service approaches were rejected: WebView
cannot share queue/notification/Glyph state, while a second service would
duplicate the already-working Media3 lifecycle.

## Constraints

- Use existing OkHttp, Media3, Compose, and Preferences DataStore dependencies.
- Keep stream playback in `PlaybackService`; no second ExoPlayer instance.
- Keep station requests bounded (`limit <= 50`) and debounce search input.
- Do not add tests, per project request; verify with Gradle compilation and
  device installation/UI inspection.
