# UX patterns report: dense, fast, customizable Jellyfin client (TV / tablet / phone / desktop)

Date 2026-12-09. Research depth was limited: about 8 searches/fetches. Items marked "(prior knowledge)" were NOT verified on the web and are LOW to MEDIUM confidence. Not found: Netflix episode-list specifics, Arctic Fuse 2 / Zephyr view details, Samsung Tizen design numbers, official minimum TV text size in sp.

## 1. Verified facts about existing projects (useful for reuse and positioning)
- **Fladder** (Flutter; Android, iOS, macOS, Windows, Linux, web). Releases: `nightly` 2026-12-04, `v0.12.1` 2026-11-20. HIGH. https://api.github.com/repos/DonutWare/Fladder/releases and https://github.com/DonutWare/Fladder
- **Wholphin** (Android TV). Releases: `develop` 2026-12-04, `v1.1.2` 2026-11-20. HIGH. https://api.github.com/repos/damontecres/Wholphin/releases
- **Moonfin** is now an organisation (HIGH, https://github.com/Moonfin-Client):
  - **Moonfin Core**: Flutter client for Android, iOS, macOS, Windows, Linux, web and experimental Tizen. It is the shared codebase behind the Android TV and Apple TV apps, GPL v2.
  - **Smart TV client**: separate Enact/Sandstone app for Samsung Tizen and LG webOS, MPL 2.0. https://github.com/Moonfin-Client/Smart-TV
  - **Moonbase plugin**: server-side, GPL v3. Version 2.0.2 added separate layouts for TV, mobile and desktop that sync through the plugin. It proxies Seerr through Jellyfin. https://github.com/Moonfin-Client/Plugin/releases
  - **Home rows**: Moonfin claims fully customizable rows (Seerr, TMDb, IMDb lists, MDBList). Smart-TV 2.5.0 added favorites, collections and genres rows and a Modern vs classic row style. MEDIUM, from the Emby forum post and release notes. https://emby.media/community/topic/148699-plugin-moonfin-for-moonfin-clients/
  - **Implication**: the owner's "custom rows only on web" complaint is partly out of date. Moonfin already has a plugin-synced, cross-platform Flutter codebase. The new app must beat it on episode/season navigation and density, not merely on "has rows". A build-vs-fork decision (Moonfin Core is GPL v2) is worth putting to the owner.
- **Plex 2025 redesign**: it started on mobile on 2025-03-31, Apple TV in Jan 2025, other TVs later (the current state of the Android TV app was not confirmed). The season screen became a vertical episode list with menus for switching season/episode. Users complained that vertical is bad on tablets (they asked for the horizontal view back or a setting). They also disliked the "Season X" tile before episode 1, which stops auto-landing on the next unwatched episode. HIGH. https://techcrunch.com/2025/03/31/streaming-service-plex-rolls-out-a-revamped-mobile-app and https://forums.plex.tv/t/season-episode-list-view-bug/914321
  - **Lessons**: land on the next-unwatched episode, and offer a layout toggle per form factor.
- **Infuse**: moved to a flattened show page where you switch seasons on an episode-details page. Users asked for "all episodes" in one scrollable list. MEDIUM. https://community.firecore.com/t/option-for-all-episodes-at-top-level-for-tv-shows-or-scrollable-episode-list-across-seasons/13613.md
  - Firecore says TVDB episode art is low-resolution, so thumbnails are kept small on Apple TV. https://community.firecore.com/t/tv-show-episode-artwork/18398.md

## 2. 10-foot UI fundamentals
- Google: viewers sit about 3 m (10 ft) away. Keep text large or limit the amount of text. The D-pad needs instant, distinct focus feedback. TV is a communal device, so profile and privacy matter (watch-history rows are visible to everyone). HIGH. https://developer.android.com/design/ui/tv/guides/foundations/design-for-tv
- Overscan-safe margins: 48 dp left/right and 27 dp top/bottom (5%). Leanback already includes them. Do not clip backgrounds to the safe area; let backdrops bleed and keep only interactive and text elements inside. Amazon wants the focused item and text inside the inner 90%. HIGH. https://developer.android.com/training/tv/playback/compose/layouts
- Use dp/sp, and `FocusRequester` for explicit focus order in Compose. HIGH (same source).
- Samsung Tizen guidance: not found.
- **D-pad travel cost** (prior knowledge, design inference, LOW):
  - Every extra screen hop costs 2-4 presses.
  - Rule of thumb: the primary action should be reachable in at most 2 presses from landing. Remember and restore focus on back-navigation.
  - Keep the episode list as a first-class focus group, so Left/Right changes season and Up/Down moves episode without leaving the screen.
  - Use long-press or a dedicated Menu key for secondary actions (mark watched, play from start), instead of a "go to" screen.
- Density: TV text can be small but not tiny. Test on the real TV and set the density as a user-selectable scale (compact / comfortable / large) rather than a hard-coded sp value.

## 3. Series / season / episode layouts that fix pain point 1
Concrete patterns (the specifics for Infuse, Plex and Apple TV are from section 1; the others are prior knowledge, LOW, not verified this session: Netflix, Apple TV app, Kodi Arctic Fuse 2 / Zephyr, Emby, Stremio):
1. **Master-detail, season chips on top.** A hero strip (backdrop, title, one-line meta) occupies about 25% of the height. Below it, season chips, then a vertical or horizontal episode list with 16:9 thumbnails, with the focused episode's synopsis shown in a docked pane. Netflix TV and Apple TV use a variant: a season dropdown plus an episode list with description inline in the row.
2. **Horizontal episode strip + details pane.** The strip sits at the bottom, the focused episode's synopsis, runtime and tracks above it (Kodi-skin style, Plex's old horizontal view). It is great for D-pad (left/right scrubbing) and bad on phones.
3. **Single flattened scroll** (Infuse "all episodes"): season headers are sticky separators in one long list. It is the best for binge and rewatch (scroll position equals progress), and it is cheap on D-pad travel.
4. **Episode screen as the series screen**: opening an episode never leaves the episode list visible-but-dimmed. This is the direct fix for pain point 1: a persistent left-hand list or bottom strip.
- Density modes: compact = text rows with small thumbs and watched-state dots, 10-14 episodes visible on TV; expanded = large 16:9 cards with 2-line synopsis.
- Adaptive mapping: TV and desktop use master-detail; tablet uses list-detail (Compose `ListDetailPaneScaffold`); phone uses a single column with sticky season header.
- Details such as ratings, crew and tech specs go behind a "more" disclosure or a long-press. Show one meta line (year, runtime, rating, resolution/HDR badges) and a 2-line synopsis (pain point 2).

## 4. Home screen with user-defined rows (pain points 3, 5)
- Row types to support (a mix of Moonfin's claims and prior knowledge): Continue Watching (episodes and movies mixed), Next Up, Rewatching, Recently Added (per library or merged), Collection/Playlist, Genre, Favourites, saved Filter/Smart query (tag, year, unwatched, rating), "Because you watched", and Seerr/MDBList (optional, via a server plugin or client).
- Each row has these properties: title, source query, card shape (poster / 16:9 / square), density (card size), sort, and limit (see the row-config sketch below).
- **Editing with a remote**: a "Customize home" mode entered via long-press or Menu. In it, focus a row and use Up/Down with Select to "pick up", move and drop; use a side action for hide, rename or edit query. Row templates avoid typing: pick a type, then pick a library or genre from lists. Typing is hard on a remote, so author complex rows on phone, desktop or the web (the phone as remote editor) and sync via a plugin or user-settings in the server. Moonbase proves the sync approach works (https://github.com/Moonfin-Client/Plugin/releases, HIGH).
- Row config as data (JSON, synced) keeps the same home on all platforms (sketch): `{id, type, title, query, cardShape, size}`.

## 5. Player overlays (pain points 8, 9)
- **Layout**: a bottom control bar for scrub and play; a right-side sheet for audio, subtitles, speed and subtitle delay; a left or bottom episode list for "episodes in player"; a Next Up card in the last 20-30 s or after credits (use Intro Skipper chapter/segment data if present, prior knowledge).
- **Track picker**: one panel with Audio and Subtitles columns, forced/SDH/commentary labels shown, and the language list collapsed to preferred languages first, so it takes at most 3 presses.
- **Subtitle delay**: Left/Right at 100 ms (hold to repeat), a numeric readout ("+0.4 s"), reset, and "apply to this episode / to the series" (a per-series sticky offset). Feasibility depends on the chosen player (ExoPlayer/Media3 has no built-in offset for embedded subtitles; mpv/libmpv does; not verified this session, but flagged for the engine/feasibility agent).
- **Remembering preferences**: store per-series (not just global) audio/subtitle language, flavour and delay, and re-apply on each new episode. Make the rule visible: a small "Remembered for this series" chip.

## 6. Rewatch and mixed movie/show affordances (pain points 6, 7)
- Treat "series, movie, collection, franchise" as one Item type with a unified card; do not split Home into TV and Movies tabs. The nav should be Home, Library (mixed, filterable), Search, Rewatch (or a row), and Settings.
- Rewatch: a "Rewatch" status separate from "Played" (play count, last-watched date, "start rewatch" resets the progress pointer without deleting watch history). Show a "Rewatching S2E4 (2nd time)" badge, a rewatch row, and a "random unwatched/old favourite" row. Server support for rewatch state: Jellyfin has PlayCount and LastPlayedDate; the per-series rewatch pointer would need a plugin or client-side store (not verified; flag for the feasibility agent).
- Franchise/collection: show movies and shows in a single timeline (release or chronological order) within a collection page.

## 7. Adaptive design system (one design, many form factors)
- Breakpoints (Material 3): compact < 600 dp, medium 600-840, expanded 840+, plus large/extra-large. Compact uses a bottom bar, medium a nav rail, and expanded a rail or drawer. List-detail goes two-pane at expanded. HIGH. https://developer.android.com/develop/adaptive-apps/guides/canonical-layouts
- TV: top tabs or a left rail that collapses (expand on focus); Netflix/Plex-style. The suggested rule is a left rail on TV and desktop, a bottom bar on phone, and a rail on tablet.
- Input model: focus (TV, D-pad), hover (desktop, mouse), touch (phone). Build one focusable component set (card, row, chip, sheet) that draws a visible focus ring (scale 1.05-1.1 plus outline), a hover state, and a pressed state, with 48 dp touch targets on touch and larger targets on TV. Keep the visual language identical (tokens for color, type, radius, motion); change density tokens per class.
- Framework note (shared Flutter vs native is for another agent): Moonfin Core and Fladder prove Flutter can cover Android, iOS, macOS, Windows, web and (experimentally) Tizen with one UI. Tizen via Flutter is "experimental" per Moonfin, MEDIUM. https://github.com/Moonfin-Client

## 8. Perceived speed (pain point 4)
- **Skeletons plus blurhash/thumbhash**: Jellyfin items expose `ImageBlurHashes`, so cards paint instantly (prior knowledge, MEDIUM).
- **Cache-first navigation**: render screens from a local DB (SQLite/Drift or Room) and revalidate in the background (stale-while-revalidate); persist home rows and the last series state so cold start shows content in under 1 s.
- **Prefetch on focus**: after about 150-250 ms of focus on a card, prefetch the item details, the season/episode list and the backdrop; cancel on move.
- **Image pipeline**: request sized images (`maxWidth` / quality params), use a disk cache, and keep a decode-size budget on low-end TV chips.
- **Optimistic UI** for watched/favourite toggles.
- Measure: time-to-first-content, and focus-to-paint under 100 ms on the real TV.

## 9. Three design directions to mock up

**A. "Cockpit" (dense master-detail)**
- Principle: everything one press away; never leave the list.
- Home: a thin top hero (the continue-watching item with a play button) and then dense compact rows (small 16:9 and poster cards, 7-8 per screen on TV). A left rail that collapses on focus.
- Series: left column is the full episode list (all seasons in a single scroll with sticky season headers), right is a docked pane (16:9 still, 2-line synopsis, one meta line, Play / Play from start / Mark watched). The cursor lands on the next-unwatched episode. Tablet and desktop use the same layout; the phone collapses to a list with an inline expansion.
- Player: slim bottom bar; a right-side sheet for audio, subtitles and delay; Up opens the episode list on the left; a Next Up card at the end.

**B. "Marquee" (cinematic with persistent strip)**
- Principle: big backdrops for mood, but a content strip is always on screen.
- Home: full-bleed backdrop that changes with the focused card; two or three rows at the bottom (Continue, Next Up, one custom row) and a row of tabs at the top.
- Series: backdrop top 55%, with title, meta line and synopsis; a horizontal episode strip with season chips below (Kodi-style). Left/Right scrub the episodes, and the backdrop and synopsis update on focus. Movies in a franchise appear in the same strip.
- Player: a translucent overlay with chapter thumbnails, a track picker on a bottom shelf, and an episode strip that slides up.

**C. "Library" (mixed, query-driven, rewatch-first)**
- Principle: the user's queries are the product; shows and movies are one stream.
- Home: a stack of user-defined rows (saved filters, rewatch, random pick, collections) with a prominent "Customize" mode; a card density slider; on phone, the same rows plus an editor with typing.
- Series (and movie): one "title page" template; the top shows rewatch state (2nd watch, S2E4), then a flat list of all episodes (or movie parts) with a heat bar for watched status; a "Rewatch from start" action.
- Player: minimal overlay; a per-series memory chip for audio, subtitles and delay; a "Next in rewatch" card.

## 10. Suggested open questions for the owner
1. Is a fork of Moonfin Core (GPL v2) acceptable instead of from scratch?
2. Which of A/B/C feels right on a 55-inch TV at 3 m?
3. Should the rewatch state live in a plugin or in client sync?
4. Which player engine (affects subtitle delay on Tizen and Android TV)?

---
# Fact-check

# Fact-check: "ux-patterns" report (checked 2026-12-09)

## 1. Corrections

- **Moonfin Core is GPL-3.0-or-later, not GPL v2.** The README licence section and LICENSE file both say version 3. Wholphin is GPL-2.0, Fladder GPL-3.0. HIGH. https://github.com/Moonfin-Client/Moonfin-Core
- **Moonfin Core has no Tizen target, experimental or otherwise.** Its platform table lists Android, Android TV, Fire TV, iOS, tvOS, macOS, Windows, Linux and web. Tizen ships only from the separate React/Enact Smart-TV repo, which also covers webOS, Vega OS and Xbox. So no shipped Jellyfin client shows Flutter running on Tizen; Moonfin maintains two UI codebases, and Fladder has no Tizen build. HIGH. https://github.com/Moonfin-Client/.github/blob/main/profile/README.md
- **Version numbers are stale.** Moonfin Core, Smart-TV and the Moonbase plugin are all at 3.1.1 (2026-11-19), not Plugin 2.0.2 / Smart-TV 2.5.0. Moonfin now also targets Emby, Plex and Silo. HIGH. https://github.com/Moonfin-Client/Plugin/releases
- **Moonfin "custom rows" are external lists only.** A custom row is a TMDB list or collection, an MDBList list, or a Letterboxd list. I found no saved-filter or smart-query rows over the user's own library, so that gap is still open. MEDIUM. https://github.com/Moonfin-Client/Plugin/wiki/Home-Rows
- **Media3 subtitle offset is no longer missing, for sideloaded subtitles.** `MediaItem.SubtitleConfiguration.timeOffsetUs` landed in Media3 1.12.0-alpha01 (2026-10-21); 1.12.0-rc01 is dated 2026-11-25 and stable is still 1.11.1. Embedded tracks are not covered. Moonfin already ships a subtitle delay on Media3 (±5 s, 100 ms steps, resets per title). HIGH. https://developer.android.com/jetpack/androidx/releases/media3 and https://github.com/androidx/media/pull/3370
- **Overscan sourcing is muddled.** 48 dp / 27 dp is confirmed, but Google's design page also says 58 dp sides / 28 dp top-bottom and notes most modern TVs no longer overscan. The cited page says nothing about Leanback, `FocusRequester` or Amazon's 90% rule. HIGH. https://developer.android.com/design/ui/tv/guides/styles/layouts
- **Plex sourcing is weaker than stated.** TechCrunch (2025-03-31) only says a TV update "will soon" follow. The forum thread is about Android mobile (April 2025) and never mentions a "Season X" tile or next-unwatched landing. The "vertical is awful on tablets" complaint is confirmed. https://forums.plex.tv/t/season-episode-list-view-bug/914321

## 2. Confirmed

- Fladder: v0.12.1 on 2026-11-20, nightly on 2026-12-04, Flutter. https://github.com/DonutWare/Fladder
- Wholphin: v1.1.2 on 2026-11-20, last push 2026-12-08. https://github.com/damontecres/Wholphin
- Smart-TV is Enact/Sandstone under MPL-2.0; Plugin is GPL-3.0. https://github.com/Moonfin-Client/Smart-TV
- Moonbase syncs settings with global plus desktop/mobile/tv override profiles, and row layout syncs across devices. https://github.com/Moonfin-Client/Plugin/wiki/Settings-Sync
- Infuse "all episodes" request exists (2016 thread). https://community.firecore.com/t/option-for-all-episodes-at-top-level-for-tv-shows-or-scrollable-episode-list-across-seasons/13613
- `ListDetailPaneScaffold` goes two-pane at expanded width. https://developer.android.com/develop/adaptive-apps/guides/canonical-layouts

## 3. Unverifiable

- Infuse having "moved to a flattened show page", and the Firecore low-resolution artwork statement: not on the page I read; the second URL was not checked.
- Material 3 dp breakpoints: not on the cited page (it defers to the window-size-classes page).
- Contents of Plugin 2.0.2 and Smart-TV 2.5.0 release notes: the GitHub API rate limit blocked the check.
- The Plex Apple TV preview date (January 2025) rests on a search snippet from 9to5Mac only.

## 4. Missed

- **Wholphin already covers several of the pain points.** HIGH, from its README and source:
  - Home customization: add, remove and reorder rows; pin collections, playlists, favourites, genres and studios; merge Continue Watching and Next Up.
  - A "Subtitle delay" setting and an "Enable rewatching in next up" option (in `strings.xml`).
  - Per-series or per-season audio/subtitle memory in a local Room table (`SeriesTrackChoice`).
  - Both ExoPlayer and MPV engines.
  - Implication: the build-vs-fork question should include Wholphin (Kotlin/Compose, GPL-2.0), not only Moonfin. https://github.com/damontecres/Wholphin
- **Fladder has a subtitle offset control and a "Re-watch" string**, plus toggles for the server's remember-track settings (from its `app_en.arb`). https://github.com/DonutWare/Fladder
- **Jellyfin server track memory is per item, not per series.** `MediaSourceManager` reads the audio/subtitle index from that item's user data only. Per-series memory therefore needs a client store or a plugin. HIGH. https://github.com/jellyfin/jellyfin/blob/master/Emby.Server.Implementations/Library/MediaSourceManager.cs
- **The official Android TV app still has no subtitle offset.** Issue #2479 has been open since 2023; a maintainer said in August 2026 it is waiting on the Media3 release above. https://github.com/jellyfin/jellyfin-androidtv/issues/2479
- **Streamyfin** (Expo/React Native, MPV, Android TV and Apple TV topics) has a companion plugin that centralises settings and home-screen personalisation. Release date not found. https://github.com/streamyfin/streamyfin
- **Home Screen Sections plugin** describes itself as changing the web client's home screen and names no native clients, which supports the owner's original complaint. Last release date not found. https://github.com/IAmParadox27/jellyfin-plugin-home-sections
- **flutter-tizen** is maintained by Samsung Research and supports TVs on Tizen 6.0 (2021) or later only, whereas Moonfin's Enact client reaches 2017 sets. Last commit date not found. https://github.com/flutter-tizen/flutter-tizen