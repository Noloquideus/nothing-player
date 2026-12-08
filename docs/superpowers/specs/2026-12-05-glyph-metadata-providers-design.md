# Nothing Player Glyph, Metadata, and Provider Expansion Design

## Intent
Extend the existing local player with per-track Glyph behavior, safer visual events, power-aware output, metadata enrichment, duplicate detection, artist entities, and provider-based URL import.

## Approved approach
- Keep the existing Android/Compose/Media3/Room architecture.
- Store per-track Glyph overrides and artist identity in Room with migrations.
- Keep Glyph rendering local and deterministic; events are derived from playback transitions and audio analysis.
- Use free LRCLIB for lyrics and a public artwork provider for metadata enrichment.
- Treat MP3Party as best-effort only: parse a publicly exposed audio URL when available, never bypass 451, authentication, geo, CAPTCHA, or anti-bot controls.
- Import tracks into app-private storage, persist lyrics and artwork with the track, and hash audio for duplicate detection.

## Goals
- Glyph presets: Beat, Bass, Wave, Spectrum, Pulse; per-track overrides; start/transition/end events; battery saver; night brightness.
- Artist entities with create/edit, track assignment, and search.
- Automatic artwork and lyrics enrichment during import.
- Duplicate detection by SHA-256 plus duration/size guard.
- URL provider abstraction with MP3Party best-effort adapter and clear failure states.

## Non-goals
- Bypassing site access controls or downloading content without user permission.
- Full social streaming/catalog integration.
- Automated tests, per the project constraint.
