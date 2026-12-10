# Internet Radio Sources Design

## Intent

Expand Nothing Player's existing Radio screen with dedicated source collections while keeping one station model and one Media3 playback path. The user should be able to switch between Radio Browser, Online Radios, SomaFM, and Radio Paradise without leaving the app.

## Goals

- Add a visible source selector to the Radio screen.
- Keep Radio Browser search, filters, favorites, random station, custom URLs, and auto-reconnect working.
- Add Online Radios API browsing/search through its public JSON API.
- Add curated SomaFM channels using official direct HTTPS stream URLs.
- Add curated Radio Paradise streams with selectable bitrate/format presets.
- Normalize all source entries into `RadioStation`, so favorites, Glyph audio reactivity, Media3 playback, and reconnect behavior remain shared.
- Show source attribution and stream limitations in the app's radio info/settings surface.

## Non-goals

- No backend, API keys, user accounts, or WebView-based source screens.
- No scraping of provider HTML pages.
- No attempt to mirror full provider catalogs locally.
- No guaranteed now-playing metadata when a provider's stream does not expose ICY metadata.

## Constraints

- Radio Browser and Online Radios requests are performed with the existing OkHttp client and kotlinx serialization stack.
- SomaFM and Radio Paradise stream presets are static, small, and HTTPS-first; users can still add any direct URL through Custom Station.
- Radio Paradise FLAC is exposed only when a stable external-player URL is available; otherwise the UI must not claim FLAC support for that preset.
- Online Radios attribution is displayed in the Radio source/about surface.
- SomaFM's published direct-link terms are treated as personal-use streams; the app does not proxy or redistribute audio.
- No tests are added per the user's project instruction; verification is Gradle build plus API/device smoke checks.

## Approaches considered

1. Route every source through Radio Browser. Smallest code change, but sources are not independent and dedicated catalogs/quality choices are lost.
2. Open each provider in a WebView. Fastest visual integration, but poor background playback, unreliable Glyph/audio-session behavior, and brittle HTML scraping.
3. Use source adapters that return the shared `RadioStation` model and feed the existing Media3 path. This preserves current playback/favorites/Glyph behavior and makes provider-specific data explicit. Selected.

## Selected design

Create a `RadioSource` enum and source repository/adapters. Radio Browser remains the default adapter. Online Radios maps its `stations` JSON response to `RadioStation`; SomaFM and Radio Paradise use curated preset lists with source-specific stream variants represented as station entries. `RadioViewModel` owns the selected source and delegates browse/search/random operations to the active adapter. The Compose screen adds a compact source row and keeps the existing station cards, quality menu, favorites, and play buttons.

The existing `PlaybackConnection.playRadio` remains unchanged: every adapter supplies a resolved stream URL and metadata. Because radio and local audio share the Media3 audio session, the current GlyphCoordinator automatically receives radio audio whenever Glyph is enabled and supported by the phone.

