# Requirements and decisions

Source: the owner's brief and answers of 2026-12-09. Update this file when a decision changes.

## Scope

- **Content:** TV shows and movies only. No music, live TV or books.
- **Server:** Jellyfin 12.x (12.4.0 at the time of writing). A companion server plugin is acceptable.
- **Targets, in priority order:** Android TV (primary, real device with network adb), Samsung Tizen TV,
  Android phone and tablet, Windows desktop, browser, macOS, iOS (simulator first).
- **Same experience everywhere**, adapted to each screen and input (D-pad, touch, mouse and keyboard).
- **Distribution:** sideloading first, app stores later.
- **Playback on Android TV:** at least what the official jellyfin-androidtv app supports.

## Owner

- Android developer, fluent in Kotlin and Jetpack Compose. Kotlin Multiplatform + Compose Multiplatform is
  the presumed stack unless it blocks a target.
- Wants to work on UI and UX, not on playback engines or SDKs.
- Wants as little code to maintain as possible; this also decides between one shared UI and native UIs.

## Features

| # | Need | Decision so far |
|---|---|---|
| 1 | Navigation | The series screen is the episode list; selecting an episode never leaves it. |
| 2 | Density | One meta line, short synopsis; crew, ratings and tech details behind "More". |
| 3 | Customization | Settings synced across devices. |
| 4 | Speed | Cache-first, prefetch on focus. |
| 5 | Custom home rows | Latest added, latest released, rows based on tags. Defined once, shared by all devices. |
| 6 | Rewatch | A rewatch has its own progress and keeps the earlier watch history; a "rewatching" state per series drives Next Up. |
| 7 | Mixed shows and films | A library that mixes shows and films (the owner's true-crime library displays badly today) must render properly; custom rows are the expected way in. Ordered watch lists mixing both are welcome. |
| 8 | Track memory | Audio and subtitle choice remembered per series. |
| 9 | Subtitle delay | Delay or advance, remembered per episode or series. |

## Open questions

- Samsung TV model year (decides what can run on it).
- Licence: is GPL acceptable? It conditions reuse of code from other clients and the store path.
- Build new, or fork an existing client and replace its UI?
- Which UI direction (see `docs/design/README.md`).
