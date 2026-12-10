# Radio All Sources Design

## Intent

Add one virtual source, `ALL SOURCES`, so a user can search for a station once across every configured provider without manually switching source chips.

## Approaches

1. **UI-only sequential fan-out:** keep each provider call in the screen and merge results there. Rejected because loading, cancellation, errors, deduplication, and future providers would leak into Compose UI.
2. **Repository fan-out (selected):** keep provider-specific adapters in `RadioSourcesRepository`, add one aggregate method that queries network sources concurrently and filters curated sources locally. This preserves the existing `RadioViewModel` contract and shared station playback path.
3. **Remote metasearch service:** add a backend that owns aggregation. Rejected because the app currently has no backend, API keys, or proxy requirement, and direct provider calls already work.

## Behavior

- `ALL_SOURCES` appears first in the horizontal source selector and is not persisted as a real provider.
- Existing default remains `RADIO_BROWSER`.
- Featured mode combines provider featured lists; query/filter mode searches all providers.
- Radio Browser and Online Radios are queried concurrently. SomaFM and Radio Paradise are filtered from their built-in official catalogs.
- Results are deduplicated by normalized stream URL first, then by case-insensitive name plus country. The first provider result wins, keeping its source identity for quality variants and playback.
- A provider failure does not hide successful results from other providers. The aggregate call fails only when every provider fails and no results are available.
- The station subtitle shows the provider title when the station comes from `ALL_SOURCES`.
- Existing playback, favorites, quality selection, random station, custom station, frequency, and Glyph behavior remain unchanged.

## Constraints

- No backend, API keys, WebView, scraping, or new tests.
- Preserve direct stream URLs and existing attribution copy.
- Keep cancellation responsive when the search query changes or the source changes.

