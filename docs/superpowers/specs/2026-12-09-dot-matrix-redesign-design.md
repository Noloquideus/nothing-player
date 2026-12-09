# Nothing Player — Dot Matrix Redesign

## Intent

Перевести все экраны Nothing Player в единую визуальную систему из предоставленного референса: AMOLED-чёрный фон, dot-matrix типографика, тонкие контуры, красный активный акцент и музыкальные визуализации как основные элементы интерфейса.

## Goals

- Сделать Now Playing и Lyrics визуальным эталоном приложения.
- Перенести ту же систему на Library, Artists, Create Song, Track Editor, Glyph и Equalizer.
- Сохранить текущие функции: воспроизведение, LRC, waveform seekbar, Glyph, EQ, импорт MP3, загрузки и артистов.
- Уменьшить визуальный шум: меньше стандартных Material-карточек, единые отступы и состояния.
- Сохранить портретную ориентацию и корректную работу на Nothing Phone.

## Non-goals

- Не переписывать playback/database/download архитектуру.
- Не добавлять новые музыкальные сервисы или облачную синхронизацию.
- Не заменять реальные аудиоданные декоративными mock-элементами.

## Visual system

- Canvas: `#090909` / AMOLED black.
- Surface: почти чёрный с тонкой серой обводкой.
- Text: белый основной, серый вторичный.
- Accent: Nothing red `#FF3939` только для active/playback/error states.
- Typography: dot-matrix treatment для крупных заголовков и времени; моноширинный стиль для технических подписей; обычный читаемый шрифт для текста песен.
- Controls: тонкие outline-кнопки, pill-toggle только для выбора режима, крупная центральная кнопка Play.
- Motion: spring-анимации для переключения экранов, waveform, LRC-строк и drag reorder.

## Screen order

1. Now Playing + Lyrics — artwork, dot waveform, transport dock, LRC/plain toggle.
2. Library — compact track rows, artwork thumbnails, Tracks/Artists tabs, mini-player.
3. Glyph Studio — live matrix preview, mode chips, intensity and status.
4. Equalizer — compact graph/presets/bands with readable contrast.
5. Create Song / Track Editor — structured source, metadata, lyrics and LRC sections.
6. Artists — artist cards, track counts and attached songs.

## Implementation calls

- Использовать существующую Jetpack Compose-архитектуру и тему приложения.
- Вынести цвета, типографику, shapes, spacing и общие controls в theme/components.
- Сначала реализовать эталонные Now Playing/Lyrics, затем переиспользовать компоненты на остальных экранах.
- Для dot-matrix использовать доступный локальный шрифт/рендеринг без сетевого runtime-зависимого ресурса; fallback должен оставаться читаемым.
- После каждого этапа собирать APK и проверять на подключённом Nothing Phone.

## Acceptance criteria

- Все основные экраны выглядят частью одного продукта и используют одинаковые цвета/типографику.
- На Now Playing и Lyrics обложка, waveform, LRC и dock не перекрываются системными зонами.
- Активные состояния однозначно выделяются красным.
- Существующая библиотека, плеер, LRC, Glyph, EQ и импорт песен продолжают работать.
- APK устанавливается и запускается на подключённом телефоне.

