# Feasibility of the 9 pain points (research 2026-12-09)

**Method note:** I ran 8 web searches and 1 repo-page fetch. Several claims below come from search snippets or forum posts, not primary docs. Where I could not verify something I say "not verified". Items 1 and 3 below are based on forum threads and could not be confirmed against current release notes.

## Key verified facts
- **Home Screen Sections (HSS)** (IAmParadox27) is a server plugin. [Repo](https://github.com/IAmParadox27/jellyfin-plugin-home-sections). Confidence HIGH.
  - It exposes REST endpoints that any client can call: `/HomeScreen/Sections`, `/HomeScreen/Section/{type}` and `/ModularHomeViews/UserSettings`. They are authenticated per user.
  - Built-in sections: Continue Watching, Next Up, Latest, Because You Watched, Watch Again, Genre, Studio/Network, Decade, Starring, Directed By, Hidden Gems, Finish These Collections, Discover and My Requests (Jellyseerr), Upcoming (*arr).
  - Other plugins can register sections via `PluginInterface.RegisterSection`.
  - It needs File Transformation and Plugin Pages to patch the web UI.
  - So the "web only" impression applies to the rendering. The data is reachable from a native client. I did not find the latest release date; a search snippet shows 2.5.0.0 and a "combined Continue Watching/Next Up" section ([newreleases](https://newreleases.io/project/github/IAmParadox27/jellyfin-plugin-home-sections/release/2.5.0.0)).
  - Related: [Collection Sections](https://github.com/IAmParadox27/jellyfin-plugin-collection-sections). KefinTweaks can source sections from playlists, collections, genres, tags and search terms ([release](https://newreleases.io/project/github/ranaldsgift/KefinTweaks/release/v0.3.1)).
- **Moonfin has a server plugin** for settings sync, now branded "Moonbase". [Plugin repo](https://github.com/Moonfin-Client/Plugin/releases). Confidence MEDIUM, because the version and date info is conflicting.
  - Clients call `GET /Moonfin/Ping` and `GET /Moonfin/Settings`; the server wins on conflict ([older repo](https://github.com/RadicalMuffinMan/moonfin-server)).
  - Mirror shows 3.0.0, GitHub shows v2.0.3; I could not resolve which is current.
  - It proves the pattern "plugin stores per-user client settings".
- **Android TV subtitle offset:** forum threads say there is no subtitle offset option in the official Android TV app. A July 2024 reply said it might come with the playback engine rework ([forum](https://forum.jellyfin.org/t-subtitle-offset-android-tv), [issue 4833](https://github.com/jellyfin/jellyfin-androidtv/issues/4833)). The web client has had the option since about 2019. Current status in Dec 2026: not verified.
- **Rewatch:** I found no Jellyfin feature request or native rewatch concept ([searched](https://forum.jellyfin.org/printthread.php?tid=15113)). Confidence MEDIUM.

## Per pain point

### 1. Navigation and hierarchy (season/episode siblings visible from an episode)
- Existing clients: Plex, Infuse and Apple TV show episode lists inline on the series page. This is a UI pattern, not a data issue.
- Data model: `GET /Shows/{id}/Episodes?seasonId=` returns the siblings. Fully supported.
- Type: client-only. Difficulty: **S**. Risk: D-pad focus design, not data.

### 2. Wasted screen space
- Existing clients: Infuse and Kodi skins (Arctic Fuse, Estuary variants) offer density options. I did not verify specifics.
- Type: client-only, an adaptive layout system with density presets. Difficulty: **M**. Risk: keeping one layout engine good across 10-foot, touch and mouse.

### 3. Customization
- Type: client-only for local look and feel; settings that must sync across devices need a store (see item 5). Difficulty: **M**. Risk: scope creep. Design a small, typed settings schema early.

### 4. Speed / caching
See the "Speed" section below. Client-only. Difficulty: **M**. Risk: cache invalidation for watched state.

### 5. Custom home rows
- What users build (from the HSS built-in list and KefinTweaks sources): genre, tag, studio, decade, cast/director, collections, playlists, "Because You Watched", Watch Again, Hidden Gems, random picks, Seerr "My Requests", Upcoming.
- Where the definition should live: I recommend **row definitions as a JSON document, stored server-side per user** so that all devices share it. Two options:
  - (a) Own plugin endpoint, like Moonfin's `/Moonfin/Settings`. Simple key-value storage with ETag.
  - (b) Piggyback on HSS endpoints. Zero server work and you inherit its rows, but you depend on a third-party plugin and its maintenance.
- A third fallback with no plugin: store the JSON in the user's Jellyfin `DisplayPreferences` (client-keyed, exists in the API). Not verified for arbitrary size or content. It would need testing.
- Row types executed client-side: they map to `/Items` filters (`Genres`, `Tags`, `Studios`, `Years`, `SortBy=Random`, `IsPlayed`, `Filters=IsResumable`, etc.), which are standard Jellyfin API. Confidence HIGH on general capability; I did not re-verify every filter.
- Type: client-only works for filter rows; a plugin is needed only for sync, "Because You Watched" recommendations if you do not want to compute them client-side, and Seerr proxying. Difficulty: **L** with sync, **M** without. Risk: query cost on big libraries (mitigate with caching); decision on plugin dependence.

### 6. Rewatches (the hard one)
**How others model it**
- Plex: no native rewatch. Users request "Mark for rewatch" and a rewatch counter ([thread](https://forums.plex.tv/t/mark-for-rewatch/231369)). Confidence MEDIUM, since it is old forum evidence and may have changed.
- Trakt: rewatch is a **point-in-time marker**. History is kept untouched and progress is recomputed from that point forward ([Trakt forum](https://forums.trakt.tv/t/rewatching-tv-shows/19094)). Reportedly VIP-gated. Confidence MEDIUM.
- Emby: the only way to get a show back into Next Up is to mark it unwatched, which wipes played dates ([Emby thread](https://emby.media/community/topic/77325-re-watch-or-reset-playstate-without-reset-watch-count)). A developer request also notes that re-queuing without playback can inflate PlayCount ([Emby](https://emby.media/community/topic/149687-developer-api-add-an-item-to-resumenext-up-without-starting-playback/)).
- Kodi: not verified.

**Jellyfin data model:** one UserData record per user per item (`Played`, `PlayCount`, `LastPlayedDate`, `PlaybackPositionTicks`). A client can write it via the UserData endpoint ([Firecore thread](https://community.firecore.com/t/sync-ratings-to-jellyfin/60409)). Next Up is computed server-side from played state and cannot be told "I am rewatching".

**Designs that work on Jellyfin (my recommendations, not sourced):**
- **A. Client-computed rewatch state, stored in the shared definition store.** Keep a "rewatch session" per series: `{seriesId, startedAt, mode}`. The client builds its own "Rewatch Next Up" row: for the series, take episodes in order and treat an episode as done if `LastPlayedDate >= startedAt`. Jellyfin's own Played flag and history stay untouched, as in Trakt. Needs per-user storage on the server (plugin or DisplayPreferences) so it syncs. This is the cleanest design. Risk: `LastPlayedDate` is overwritten on every play, so you only get the latest play, not a full history. A plugin that records a play-event log fixes that.
- **B. Plugin-side event log.** The plugin listens to playback stop events and appends `(item, timestamp, positionPct)` to its own table. This gives real history, per-pass progress and "watched N times". Difficulty L.
- **C. Reset-based (Emby style):** mark the series unwatched. Simple but loses data; do not do this.
- Partial and in-progress rewatch resume positions work for free, because `PlaybackPositionTicks` is separate from `Played`.

Type: local state plus server plugin for correctness. Difficulty: **L** (A) to **XL** (B plus UI). Risk: Jellyfin's Next Up and Continue Watching on other clients will disagree with yours; sync with other apps like Trakt plugins is messy.

### 7. Mixed show/movie
- Jellyfin collections (BoxSets) can hold both movies and series, but the forum reports odd rendering: a mixed collection shows at the top level, and its TV shows also appear individually at the top level ([forum](https://forum.jellyfin.org/t-behavior-of-collections-in-movies-vs-shows?pid=51716)). Mixed libraries are discouraged because the file-name parser struggles ([forum](https://forum.jellyfin.org/t-how-to-have-mix-movies-shows-in-one-folder?pid=21008)). Confidence MEDIUM (anecdotal).
- Plex: collections cannot freely mix types ([forum](https://forums.plex.tv/t/mix-movie-and-shows-in-same-collection/794811)). Emby: one comment only; not verified.
- Client design: a **"universe/franchise" object** defined in the same shared store as rows: an ordered list of item IDs (movies, series, seasons, or even single episodes) with a watch order (release or chronological). Your own Next Up logic walks that list. Unified library view means querying `IncludeItemTypes=Movie,Series` with one `/Items` call, which the API supports.
- Continue watching across both: `/Items/Resume` already returns movies and episodes together (standard behavior, MEDIUM confidence). The work is a good merged UI.
- Type: client plus the shared store; no plugin strictly required. Difficulty: **L**. Risk: poor metadata and ordering data; you must author or import the orders (TMDB collections only cover movies).

### 8. Remember audio/subtitle per series
- Plex remembers per episode by default, with a manual per-show setting hidden in advanced edit ([thread](https://forums.plex.tv/t/persistent-sticky-audio-and-subtitle-track-selection-at-series-level/937532)). Third-party Plex Auto Language exists. Confidence MEDIUM. Kodi: not verified.
- Jellyfin: per-user language preferences only (`AudioLanguagePreference`, `SubtitleLanguagePreference`, `SubtitleMode`). Nothing per series. Confidence MEDIUM.
- Design: client stores `{seriesId: {audioLang, audioCodecHint, subLang, subForced/SDH flag}}`. On play, match against the available streams of the next episode (by language, then title/codec/channels, then fallback). Sync via the shared store. Client-only with synced store. Difficulty: **M**. Risk: stream-matching heuristics across releases with differently named tracks.

### 9. Subtitle delay
- Web has it; Android TV official does not (see above). Depends on the player engine: ExoPlayer/Media3 has no built-in delay, so you need to shift timestamps on text cues yourself or use mpv/libVLC, which both support it (general knowledge, not verified here).
- Persist per file (itemId plus mediaSourceId) in the same store. Difficulty: **M** if the engine supports it, **L** with ExoPlayer on image-based subs (PGS cannot be shifted easily). Risk: it is engine-dependent per platform, the one place the "no engine work" goal leaks.

## Speed: what makes a client feel instant on a weak TV box
These are engineering recommendations from general experience, not from sourced research:
- Stale-while-revalidate: paint home rows from a local cache (SQLite or on-disk JSON) in under 100 ms, then refresh in the background and diff.
- Request only needed `Fields` and use `ImageTags`/blur hash placeholders; request correctly sized images (`maxWidth`) and use a disk image cache with prefetch for the focused neighborhood.
- Virtualized lists with fixed item sizes; avoid layout during D-pad focus moves; keep animations to transform and opacity.
- Preload the next episode's playback info while the current one plays.
- Parallelize home-row fetches; render rows as they arrive.
- A plugin can help by aggregating all home rows in one endpoint call (HSS does a section-per-call model).
- Measure on the real Android TV box early; a frame-time budget test belongs in CI.

## Priority table (hardest / riskiest first)

| # | Item | Diff. | Needs | Main risk | Suggested proof of concept |
|---|---|---|---|---|---|
| 1 | Rewatch (6) | L-XL | local state + plugin for history | Next Up mismatch with other clients; no full history | Throwaway script: store a rewatch marker per series (JSON in DisplayPreferences or a tiny plugin endpoint), compute a rewatch Next Up from `LastPlayedDate`; then add a plugin play-event log |
| 2 | Subtitle delay (9) | M-L | engine capability | PGS and ExoPlayer limits | Pick the player per platform; verify a live +/- offset on a real TV with SRT and ASS, then PGS |
| 3 | Custom rows plus sync (5) | L | store; plugin optional | Filter coverage; plugin dependence | Render 5 row types (genre, tag, studio, random, collection) from one JSON definition on two devices; test HSS endpoints with a token |
| 4 | Mixed universes (7) | L | shared store | Ordering data and metadata | Author one franchise (e.g. a film plus series list), render a unified watch-order page with a mixed Next Up |
| 5 | Speed/caching (4) | M | client | Cache invalidation | Cold-start to first paint on the real TV with 5k items; budget under 1 s |
| 6 | Per-series tracks (8) | M | store | Matching heuristics | Remember on episode 1, auto-pick on episode 2 of three different releases |
| 7 | Customization (3) | M | store | Scope | Typed settings schema with sync |
| 8 | Space/density (2) | M | none | One layout engine across inputs | Prototype one screen at 3 densities and 3 form factors |
| 9 | Navigation (1) | S | none | D-pad focus | Episode page with an inline season strip |

**Open decision for the owner:** own server plugin (settings store plus play-event log, and maybe row aggregation) versus relying on HSS and Moonfin-style endpoints. My recommendation: build a small own plugin, because rewatch history and cross-device sync cannot be done cleanly without it, and keep every feature working in a degraded local-only mode when the plugin is absent.

---
# Fact-check

# Fact-check: "feature-feasibility" report (verified 2026-12-09)

## 1. Corrections

- **"No native rewatch concept; Next Up cannot be told 'I am rewatching'" is wrong.** `GET /Shows/NextUp` has `enableRewatching` (default `false`, "includes already watched episodes"), plus `enableResumable` and `nextUpDateCutoff`. With it on, the server adds a second per-series candidate ordered by last-played date, so a series can appear twice. A new client gets a baseline rewatch Next Up with one query parameter; design A/B is only needed for per-pass progress and history. HIGH. [TvShowsController.cs](https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/TvShowsController.cs), [TVSeriesManager.cs](https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/TV/TVSeriesManager.cs)
- **HSS version is stale.** Latest is 3.0.4.0 (2026-10-31), not 2.5.0.0; 3.0.0.0 (2026-09-08) added Jellyfin 12 support and dropped 10.10.7. HIGH. [releases](https://github.com/IAmParadox27/jellyfin-plugin-home-sections/releases/tag/3.0.0.0)
- **Moonfin plugin version and scope.** Current is Moonbase 3.1.1 (2026-11-19); the "v2.0.3" reading is outdated. It is far more than settings sync: `/Moonfin/CustomRows/Items` (TMDB, MDBList, JustWatch, Letterboxd, IMDb rows), Seerr proxy, per-profile overrides (`global/tv/mobile/desktop`). "Server wins on conflict" is not documented; POST "merge or replace via body". GPL-3.0. HIGH. [API reference](https://github.com/Moonfin-Client/Plugin/wiki/API-Reference), [repo](https://github.com/Moonfin-Client/Plugin)
- **"Jellyfin: nothing per item/series for tracks" is incomplete.** `UserConfiguration.RememberAudioSelections` / `RememberSubtitleSelections` (default true) make the server restore the saved stream index **per item** (not per series). Per-series carry-over is therefore client work, as the report concludes, but the baseline exists. HIGH. [MediaSourceManager.cs](https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/Library/MediaSourceManager.cs)
- **"ExoPlayer/Media3 has no built-in delay" is going stale.** androidtv maintainer (2026-08-27) says subtitle offset can "finally" be implemented once the next Media3 ships; upstream change androidx/media#3370 is merged. Whether it covers PGS: not found. MEDIUM. [issue 2479](https://github.com/jellyfin/jellyfin-androidtv/issues/2479)
- **Issue 4833 mis-cited.** Opened 2025-08-01 and closed same day as duplicate of #2479 (open since 2023); no "July 2024" content there. HIGH. [4833](https://github.com/jellyfin/jellyfin-androidtv/issues/4833)
- **Endpoint paths.** Resume is `GET /UserItems/Resume` (not `/Items/Resume`); user data is `GET/POST /UserItems/{itemId}/UserData`; the `/Users/{userId}/...` forms are obsolete. HIGH. [ItemsController.cs](https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/ItemsController.cs)

## 2. Confirmed

- HSS endpoints `/HomeScreen/Sections`, `/HomeScreen/Section/{type}`, `/ModularHomeViews/UserSettings`, per-user auth (userId mismatch = 403); needs File Transformation + Plugin Pages; `RegisterSection` via reflection. HIGH. [README](https://github.com/IAmParadox27/jellyfin-plugin-home-sections)
- HSS data is consumable by a native client: Wholphin's plugin has a `CustomEndpoint` row type citing HSS. HIGH. [jellyfin-plugin-wholphin](https://github.com/damontecres/jellyfin-plugin-wholphin)
- `/Moonfin/Ping` and `/Moonfin/Settings` exist. HIGH. [API reference](https://github.com/Moonfin-Client/Plugin/wiki/API-Reference)
- Official Android TV app still has no subtitle offset; 0.20 (2026-11-10) does not add it (libVLC, which had it, was removed in 0.17). HIGH. [0.20 post](https://jellyfin.org/posts/androidtv-v0.20.0)
- `GET /Shows/{seriesId}/Episodes?seasonId=` (also `adjacentTo`, `startItemId`). HIGH. Same controller URL as above.
- `/Items` accepts multi-type `includeItemTypes`, `genres`, `tags`, `studios`, `years`, `isPlayed`, `sortBy=Random`. HIGH. ItemsController URL above.
- UserData is writable, including `LastPlayedDate`, `PlayCount`, `Played`, `PlaybackPositionTicks`. HIGH. [UpdateUserItemDataDto.cs](https://raw.githubusercontent.com/jellyfin/jellyfin/master/MediaBrowser.Model/Dto/UpdateUserItemDataDto.cs)
- DisplayPreferences `CustomPrefs` is a per user/item/client key-value store; `Key`/`Value` have no length limit, `Client` max 32 chars. HIGH. [controller](https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/DisplayPreferencesController.cs), [entity](https://raw.githubusercontent.com/jellyfin/jellyfin/master/src/Jellyfin.Database/Jellyfin.Database.Implementations/Entities/CustomItemDisplayPreferences.cs)
- Trakt rewatch is VIP-only and history-preserving. MEDIUM. [Trakt forum](https://forums.trakt.tv/t/rewatching-tv-shows/19094)
- Plex: no official rewatch feature found; still a request. MEDIUM. [thread](https://forums.plex.tv/t/mark-for-rewatch/231369)

## 3. Unverifiable

- Emby and Kodi rewatch behaviour; mixed-collection rendering anecdotes; Plex per-show track setting: not checked at primary source.
- Whether the Media3 offset change handles image subtitles (PGS): not found.
- Whether Wholphin's subtitle delay works on ExoPlayer or only MPV (v0.3.7 changelog says "MPV: Adjust subtitle delay/offset"): MEDIUM. [v0.3.7](https://newreleases.io/project/github/damontecres/Wholphin/release/v0.3.7)

## 4. Missed

- **Jellyfin 12.0 (2026-09-07; current v12.4, 2026-10-26)** is absent from the report and reshapes the plugin decision: server targets .NET 10 (10.11 plugins do not load), deprecated auth mechanisms disabled by default (PR #15559), `/emby/` prefixes removed, `GetItems` recursion semantics changed, SDKs must be regenerated, episodes gain alternate versions, subtitle settings per library. HIGH. [release post](https://jellyfin.org/posts/jellyfin-release-12.0/)
- **Wholphin companion plugin** (work in progress, Jellyfin 12.1+, Wholphin 1.1.0+): admin-defined home rows in YAML, Seerr auto-config, `CustomEndpoint` rows. Wholphin 1.1.x (v1.1.2, 2026-11-20) also "improved track persistence for series & episodes", so pain points 5 and 8 are partly addressed upstream. HIGH. [plugin](https://github.com/damontecres/jellyfin-plugin-wholphin)
- **Rewatch Next Up plugin** (lanjak, Jellyfin 12.2, listed 2026-10-29, 0 stars): forces `enableRewatching=true` server-side for all clients. LOW maturity. [repo](https://github.com/lanjak/jellyfin-plugin-rewatch-nextup)
- **Streamyfin plugin** (0.70.1.0, jf11/jf12 builds): third precedent for a client-settings companion plugin. MEDIUM. [release](https://newreleases.io/project/github/streamyfin/jellyfin-plugin-streamyfin/release/0.70.1.0)
- **Playback Reporting plugin** already keeps a play-event log, relevant to design B before writing an own logger; fields and Jellyfin 12 support not verified. LOW. [repo](https://github.com/jellyfin/jellyfin-plugin-playbackreporting)
- Official androidtv 0.20 remembers a subtitle language change for the next episode. HIGH. [0.20 post](https://jellyfin.org/posts/androidtv-v0.20.0)