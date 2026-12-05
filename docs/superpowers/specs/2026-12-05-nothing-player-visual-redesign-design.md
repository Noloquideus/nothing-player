# Nothing Player visual redesign

## Intent

Bring the application UI in line with the supplied Nothing Player references: monochrome AMOLED canvas, restrained red accent, technical monospace labels, compact spacing, and clear music-first hierarchy. Preserve all existing playback, MP3, metadata, lyrics/LRC, queue, Glyph and equalizer behavior.

## Goals

- Refresh Library, Now Playing, Glyph Studio, Equalizer, Create/Edit Track and Artists screens.
- Use one shared visual language: 4/8/12/16/24/32 dp spacing, custom dark surfaces, red for active/primary actions only.
- Make Now Playing artwork/lyrics/Glyph modes visually distinct and easy to switch.
- Make Create/Edit Track a focused full-screen-feeling flow rather than a dense generic form.
- Keep the main Library information architecture and all business logic intact.

## Non-goals

- No changes to database schemas, playback engine, download providers, lyrics providers or Glyph hardware integration.
- No new automated tests, per project request.
- No imitation of Nothing OS system UI beyond the app's own visual language.

## Approach

Keep the existing Jetpack Compose screens and view models. Introduce shared design primitives (screen header, technical label, compact action, surface/card variants), then refactor each secondary screen to use them. The Library list gets a visual pass but remains the same screen and data flow. Bottom sheets that are editing-heavy will use the same section hierarchy and safe-area handling without changing their routes.

## Reference decisions

- Canvas `#101010`; surfaces `#1C1C1C` / `#2B2B2B`; accent `#FF3933`; text `#F4F4F4`.
- Monospace is reserved for labels, timestamps, status, controls and Glyph/Equalizer technical content. Track titles and lyrics use readable proportional text.
- Prefer compact rectangular/low-radius surfaces over a page full of identical large rounded cards.
- Active navigation, selected modes, progress and primary buttons use red; inactive controls remain monochrome.

## Deliverables

- Updated Compose UI and theme primitives.
- Screenshot catalog refreshed after device verification.
- Debug APK built, linted and installed on the connected phone.
