# Requirements

What the product must do. Reasons for technical choices are in `docs/decisions/`.

## Scope

- **Content:** TV shows and movies only. No music, live TV or books.
- **Server:** Jellyfin 12.x. A companion server plugin is acceptable.
- **Targets, in priority order:** Android TV (primary), Android phone and tablet, Windows desktop, browser,
  macOS, iOS, and recent LG webOS and Samsung Tizen televisions through the web build.
- **Same experience everywhere**, adapted to each screen and input (D-pad, touch, mouse and keyboard).
- **Distribution:** sideloading first, app stores later.
- **Playback on Android TV:** at least what the official jellyfin-androidtv app supports.

## Needs

| # | Need | Requirement |
|---|---|---|
| 1 | Navigation | The series screen is the episode list; selecting an episode never leaves it. |
| 2 | Density | One meta line, short synopsis; crew, ratings and tech details behind "More". |
| 3 | Customization | Settings synced across devices. |
| 4 | Speed | Cache-first, prefetch on focus. |
| 5 | Custom home rows | Latest added, latest released, rows based on tags. Defined once, shared by all devices. |
| 6 | Rewatch | A rewatch has its own progress and keeps the earlier watch history; a "rewatching" state per series drives Next Up. |
| 7 | Mixed shows and films | A library that mixes shows and films must render properly; custom rows are the expected way in. Ordered watch lists mixing both are welcome. |
| 8 | Track memory | Audio and subtitle choice remembered per series. |
| 9 | Subtitle delay | Delay or advance, remembered per episode or series. |
