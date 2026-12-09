## Jellyfin API / SDKs as data layer (verified 2026-12-09; no gh CLI, used GitHub API/raw via WebFetch)

### 1. Server state (HIGH)
- **Server versioning changed: 10.11 is followed by 12.0, there is no 10.12.** Releases: v12.0 2026-09-08, 12.1 09-15, 12.2 10-05, 12.3 10-23, **12.4 2026-10-26 (latest stable)**. OpenAPI info.version = 12.4.0. Sources: https://api.github.com/repos/jellyfin/jellyfin/releases , https://api.jellyfin.org/openapi/jellyfin-openapi-stable.json
- Upgrade path to 12.0 is from 10.10.7 or 10.11.x only. Server is .NET 10, so plugins must be rebuilt. https://api.github.com/repos/jellyfin/jellyfin/releases/tags/v12.0
- Client-relevant changes in 12.0 (same release notes, plus https://jellyfin.org/posts/jellyfin-release-12.0/):
  - Removed `/emby/*` and `/mediabrowser/*` route prefixes. Legacy authorization is disabled by default. Use `Authorization: MediaBrowser Token=...` only. `GET /QuickConnect/Initiate` is removed, so use POST. Also removed: `GET /Items/{id}/CriticReviews`, `POST /Users/{id}/EasyPassword`. (A Digg/Neowin snippet and the official note disagree on how "hard" the break is; the release notes themselves list the removals.)
  - `GetItems` is now async. It applies `recursive` when `includeItemTypes` is given, so results can differ from 10.11. ItemByName is restricted and people are deduplicated. Sorting uses SortName/CleanName. Image endpoints no longer upscale.
  - Continue Watching, Next Up and **rewatching queries are faster**. Playlist/BoxSet items are now their own DB rows, so paging and edits are cheap. Playlists allow duplicates. BoxSet and Playlist can be filtered per library. Episodes can have multiple versions. Plugins can add search and similarity/recommendation providers. Suggestion-row source is configurable per library. Audio and subtitle language filters were added.
  - Server policy: do not use endpoints that are missing from the OpenAPI spec or marked obsolete.
- Official hint that 12.0 is stable for clients, and a SDK-compat trap: Wholphin maintainer says a newer SDK (12.x) against a 10.11 server broke many features because new responses have required fields that old servers omit. An old SDK on a new server works well. Plan: **target 12.x only, or pin the SDK to the server major.** https://github.com/damontecres/Wholphin/discussions/1640 (HIGH)

### 2. SDKs
| SDK | State | Notes |
|---|---|---|
| **jellyfin-sdk-kotlin** | v1.9.4 (2026-10-26), API 12.4.0; min 12.0.0 | **Not Kotlin Multiplatform for usable purposes.** README: "JVM and Android". Root `jellyfin-api/build.gradle.kts` declares only a `jvm` target. Release notes mention "Migrate to android multiplatform plugin" (that is the AGP KMP-library plugin, not iOS/JS). Ktor-based. klibs.io lists Android and JVM only. https://github.com/jellyfin/jellyfin-sdk-kotlin (HIGH) |
| **@jellyfin/sdk (TypeScript)** | 1.0.2 (2026-10-23, "Latest"), 1.0.1 (10-16), 1.0.0 (09-11) | Support table: 1.0.x = server 12.x; 0.12/0.13 = 10.11.x; 0.11 = 10.10. OpenAPI Generator + Axios. Works in browser, Node, React Native, Tizen web. https://github.com/jellyfin/jellyfin-sdk-typescript (HIGH on versions; dates have no year on the page, MEDIUM) |
| **jellyfin-sdk-swift** (JellyfinAPI) | 3.3.0 (2026-10-02), "Generate 12.1" | Maintained by LePips (Swiftfin dev). https://github.com/jellyfin/jellyfin-sdk-swift (HIGH) |
| **jellyfin-sdk-csharp** | v2026.10.12 (2026-10-12) | Kiota-generated, I believe (MEDIUM). |
| **Dart** | No official SDK found. Fladder generates a client from OpenAPI (a `swagger` folder is in the repo; generator not confirmed) | Generating Dart (or any language) from the official OpenAPI JSON is the standard route. |

Consequences:
- A Kotlin-only SDK means a KMP/Compose Multiplatform app cannot use it on iOS/web/Tizen as-is. You would generate your own client from `jellyfin-openapi-stable.json` (OpenAPI Generator has a `kotlin` multiplatform/ktor client generator, MEDIUM) or use the TS SDK.
- The TS SDK covers browser, Tizen (web runtime), and, via a web UI shell, Android TV, phones, desktop (Tauri/Electron) and iOS/macOS (Capacitor/Tauri). One web-tech stack plus one SDK covers every target.
- Flutter precedent: **Fladder** (https://github.com/DonutWare/Fladder) is a Flutter Jellyfin frontend for Android, Android TV, Web, macOS, Windows, iOS, Linux. Latest release v0.12.1 (2026-11-20). It plans "improved dPad navigation for non-tv devices", so TV focus is a known weak point. No Tizen. Jellyfin 12 support not stated (not found). Jellyflix (https://github.com/jellyflix-app/jellyflix) is another cross-platform desktop and mobile client; its framework was not confirmed.
- Tizen only runs web apps (Tizen Studio web, or Flutter-tizen via a community embedder, MEDIUM). That pushes toward a web-tech UI for the single-codebase goal.

### 3. Pain points vs API

**Home rows / custom rows (5, 3).**
- Stock: `GET /DisplayPreferences/{id}?userId=&client=` returns `CustomPrefs` (string dictionary). Web stores `homesection0..N` and per-client UI state there. This is per-user, per-client-name server storage that you can freely use for your own JSON (e.g. client=`myapp`). (MEDIUM, from knowledge; field names not re-verified.)
- Any "custom row" is just a saved query: `GET /Items` (filters, genres, tags, collections, `sortBy=Random/DatePlayed`...) plus `/Items/Latest`, `/UserItems/Resume`, `/Shows/NextUp`, `/Items/Suggestions`. **Rows are fully client-implementable with the stock API.** A client can store rule definitions in CustomPrefs or locally.
- The Home Screen Sections plugin (https://github.com/IAmParadox27/jellyfin-plugin-home-sections) exposes REST endpoints (`/HomeScreen/Sections`, `/HomeScreen/Section/{type}`, `/ModularHomeViews/UserSettings`) so a native client could consume them in principle. But it depends on File Transformation and Plugin Pages plugins (web injection), officially supports 10.11, and mentions no 12.x (not found). Do not build on it. HIGH.

**Remembered audio/subtitle tracks (8).**
- Server per-user config has `RememberAudioSelections`/`RememberSubtitleSelections`, `AudioLanguagePreference`, `SubtitleLanguagePreference`, `SubtitleMode`, `PlayDefaultAudioTrack` (MEDIUM; not re-verified in 12.x spec). The **server does not remember a per-series choice**. Its "remember" is only the client-visible `UserData.AudioStreamIndex/SubtitleStreamIndex` (per item, set on playback progress reports); each new episode gets default selection by language/mode/flags.
- Clients forget because the client picks the track from index or language and mishandles mismatches. Real example: Android TV 0.19.7 resets subtitles to None on each episode transition; closed 2026-04-18 with PR #5519 (https://github.com/jellyfin/jellyfin-androidtv/issues/5509). Roku reports show similar behaviour. (HIGH that it is a client bug class.)
- Fix is **client-side state**: store per series (and per language/codec/title heuristics, not index) the last audio language, subtitle language, forced/SDH flag; on each episode pick by matching, not by index. Optionally persist this in `DisplayPreferences.CustomPrefs` so it syncs across your own devices.

**Rewatch support (6).**
- `UserItemDataDto`: `Played`, `PlayCount`, `LastPlayedDate`, `PlaybackPositionTicks`, `PlayedPercentage`, `IsFavorite`, `Rating`, `Likes` (MEDIUM; not re-verified). A completed rewatch increments PlayCount and updates LastPlayedDate. Only the last-played date is kept, **no per-play history** in the stock API (not found otherwise; the Playback Reporting plugin does keep history, MEDIUM).
- `GET /Shows/NextUp` parameters (verified in `TvShowsController.cs`, HIGH): `userId, startIndex, limit, fields, seriesId, parentId, enableImages, imageTypeLimit, enableImageTypes, enableUserData, nextUpDateCutoff (default null=MinValue), enableTotalRecordCount, enableResumable (true), enableRewatching (default false)`. `enableRewatching=true` includes already watched series' next episode after the last played one. Combined with `nextUpDateCutoff` for date limiting. 12.0 made rewatching queries faster. Source: https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/TvShowsController.cs
- A real "rewatch mode" (restart a series, track "rewatch run N", reset progress without losing watched history) needs **client-side state** (CustomPrefs) or a plugin. Resetting `Played` via API destroys history.

**Mixed show/movie (7).** Stock: BoxSets and Playlists can hold movies, series, episodes; `GET /Items?includeItemTypes=Movie,Series` mixes freely; `/Items/Latest` per library. 12.0 improves collections/playlists (per-library filters, Collections tab in all libraries, "Mixed Media" view in web). The "mixed" gap is only in client UI. **Stock API suffices.**

**Subtitle delay (9).** No server API stores or applies an offset; forum evidence says it is a player feature (libVLC, MPV shims) (https://forum.jellyfin.org/t-subtitle-offset). Subtitle fetch endpoints return text/ASS per index (`/Videos/{id}/{sourceId}/Subtitles/{index}/Stream.{fmt}`, and a `/{startPositionTicks}/` variant) (MEDIUM). **Client player feature + client-side persistence** of offset per item/series. Burn-in/transcode would not respect it, so require direct-play-friendly/external text subs.

**Next Up / segments / live updates.**
- Media Segments API exists since 10.10 (`GET /MediaSegments/{itemId}`; types Intro/Outro/Recap/Preview/Commercial); providers are plugins (Intro Skipper etc.), none built in (MEDIUM; web search returned nothing authoritative, not found in sources).
- WebSocket `/socket` (with `api_key`/`deviceId`): `UserDataChanged`, `LibraryChanged`, `Sessions`, `PlayState` commands, `ScheduledTasks...` (MEDIUM, from knowledge). Good for live refresh of rows and progress.
- Quick Connect: `POST /QuickConnect/Initiate` (GET removed in 12.0), `GET /QuickConnect/Connect?secret=`, `POST /Users/AuthenticateWithQuickConnect` (HIGH for the Initiate change; the rest MEDIUM). Ideal for TV login.

### 4. Caching and speed (MEDIUM; general knowledge, not re-verified)
- Images: `/Items/{id}/Images/{type}` accepts `tag` (ImageTags), `maxWidth/maxHeight/quality/format`; with `tag` the server sends long-lived cache headers (immutable). Always request exact size + tag, use webp, prefer `fillWidth/fillHeight`. 12.0 no longer upscales. BlurHashes come in `ImageBlurHashes` on the item (nested by image type, tag).
- `fields=` defaults to a slim DTO; request only needed `Fields` (Overview, Genres, MediaSources only on detail screen), `enableImageTypes`, `imageTypeLimit=1`, `enableTotalRecordCount=false` for rows, `limit`. Series/season lists: use `/Shows/{id}/Episodes?seasonId=` to show all episodes in one screen (fixes pain point 1 with zero plugin).
- Fast clients: Findroid (local Room DB, offline), Streamyfin (React Native, TanStack Query cache), Swiftfin (in-memory + image cache) (MEDIUM; not verified this session). Pattern: persistent local DB or query cache, show stale instantly, revalidate on `UserDataChanged`/`LibraryChanged` WebSocket events, prefetch next rows and next-episode art, `DateLastSavedUserData`/`MinDateLastSaved` for deltas (the `/Items?...&minDateLastSaved` style filter, MEDIUM).

### 5. Verdict
- **Stock API alone:** (1) season/episode hierarchy via `/Shows/{id}/Episodes`, (2) compact layouts, (3) customization UI, (5) custom rows as saved queries, (7) mixed content, (6) basic rewatch via `enableRewatching` + PlayCount/LastPlayedDate, (4) speed via fields/image tuning.
- **Client-side state (stored locally and/or in `DisplayPreferences.CustomPrefs` for sync):** (8) per-series track memory, (9) subtitle offset, row definitions, rewatch runs/history, offline cache.
- **Server plugin needed only if:** you want cross-client shared rows, per-play history, or server-side stored per-series preferences with schema. Nothing in the pain list strictly requires it. Defer a plugin; build on CustomPrefs first.
- **SDK decision:** TypeScript SDK 1.0.x (+ Swift SDK for native iOS if ever) is the only one covering non-JVM targets. Kotlin SDK is JVM/Android only. Pin to server 12.x.

Not found: Dart official SDK, Fladder Jellyfin-12 support, Home Screen Sections plugin 12.x support, authoritative MediaSegments docs page.

---
# Fact-check

## Fact-check: "jellyfin-api" report (verified 2026-12-09 against repos, raw source, the live OpenAPI 12.4.0 spec, release feeds)

### 1. Corrections
- **Kotlin SDK is not Ktor-based.** `jellyfin-api` has only a `jvm` target with OkHttp in `jvmMain`; `jellyfin-core` adds `android` and depends on `jellyfin-api-okhttp` (okhttp 5.5.1). JVM/Android-only conclusion stands. https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-core/build.gradle.kts (HIGH)
- **`UserItemDataDto` has no `AudioStreamIndex`/`SubtitleStreamIndex`.** They are server-internal; clients see the remembered choice only as `MediaSourceInfo.DefaultAudioStreamIndex/DefaultSubtitleStreamIndex`, computed per item in `MediaSourceManager`. A client must honor those defaults and report indexes in progress calls. https://api.jellyfin.org/openapi/jellyfin-openapi-stable.json , https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/Library/MediaSourceManager.cs (HIGH)
- **`api_key` is legacy auth, off by default in 12.x.** `AuthorizationContext` gates `X-Emby-Token`, `X-MediaBrowser-Token` and `?api_key=` behind `EnableLegacyAuthorization`; `?ApiKey=` still works. The report's WebSocket `api_key` advice would fail; same for image/stream URLs. Fladder shipped a fix for exactly this. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Server.Implementations/Security/AuthorizationContext.cs (HIGH)
- **Home Screen Sections plugin does support 12.x**: 3.0.0.0 (2026-09-08) added Jellyfin 12; 3.0.4.0 (2026-10-31) "Added support for 12.3 and 12.4". README is stale. Per-minor support releases show fragility, so "do not build on it" still holds. https://github.com/IAmParadox27/jellyfin-plugin-home-sections/releases (HIGH)
- **Fladder has Jellyfin 12 support**: v0.12.0 (2026-11-16) lists the 12.0 poster fix (#1142) and "api_key deprecation". Its client is Chopper-based (`chopper ^8.7.1`), with media_kit/fvp and Drift. https://github.com/DonutWare/Fladder/releases (HIGH)
- **Swift SDK latest is 3.4.0 (2026-10-28)**, not 3.3.0. https://github.com/jellyfin/jellyfin-sdk-swift/releases (HIGH)
- **"Resetting Played destroys history" is only true for `DELETE /UserPlayedItems/{id}`** (`ResetPlayedState` zeroes PlayCount). `POST /UserItems/{id}/UserData` updates only supplied fields, so a client can set `Played=false` and keep `PlayCount`/`LastPlayedDate`: rewatch needs no plugin. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/Library/UserDataManager.cs (HIGH)
- **"Official hint that 12.0 is stable for clients" is unsupported.** The Wholphin discussion says the opposite: v1.2.0 (12-only) is delayed to January 2027 or later. The official Android TV app v0.20.2 (2026-12-07) still uses the "Jellyfin 10.11 based SDK". https://github.com/damontecres/Wholphin/discussions/1640 , https://github.com/jellyfin/jellyfin-androidtv/releases (HIGH)
- **"TS SDK is the only one covering non-JVM targets" is overstated**: two live Flutter clients cover the same targets with Dart clients (see Missed).
- Minor: tagged images get a 365-day cache; no `immutable` directive found in `ImageController.cs`. Jellyflix is stale (last release 2025-06-08).

### 2. Confirmed
- Releases 12.0 (2026-09-08) to 12.4 (2026-10-26), spec version 12.4.0. https://api.github.com/repos/jellyfin/jellyfin/releases
- 12.0 notes: upgrade from 10.10.7/10.11.x, .NET 10, `/emby` and `/mediabrowser` removed, `GET /QuickConnect/Initiate` removed, GetItems changes, faster rewatch queries. https://jellyfin.org/posts/jellyfin-release-12.0/
- Kotlin SDK v1.9.4 (2026-10-26), minimum API 12.0.0. https://github.com/jellyfin/jellyfin-sdk-kotlin/releases
- TS SDK 1.0.2 (2026-10-23), 1.0.x = 12.x, Axios. https://github.com/jellyfin/jellyfin-sdk-typescript
- C# SDK v2026.10.12, Kiota. https://github.com/jellyfin/jellyfin-sdk-csharp
- `/Shows/NextUp` parameters and defaults, including `enableRewatching=false`: exact match in spec.
- `DisplayPreferences` (`client` required, arbitrary `CustomPrefs`; reserved keys `homesection*`, `tvhome`, `skipForwardLength`...). https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/DisplayPreferencesController.cs
- `UserConfiguration` remember/language fields, `UserItemDataDto` fields, `/MediaSegments/{itemId}`, `minDateLastSaved`, `audioLanguages`/`subtitleLanguages`, `/Shows/{id}/Episodes?seasonId=`, both subtitle stream routes, `UserDataChanged`/`LibraryChanged` messages: all in the spec.
- No subtitle-offset field anywhere in the spec (zero matches).
- Android TV #5509, closed 2026-04-18 by PR #5519. https://github.com/jellyfin/jellyfin-androidtv/issues/5509
- The owner's own server reports 12.4.0 (local `/System/Info/Public`), so "target 12.x only" is viable.

### 3. Unverifiable
- klibs.io listing; TS SDK running on old Tizen Chromium without transpiling; Findroid/Streamyfin/Swiftfin caching descriptions; Playback Reporting history; "no built-in segment provider".
- The release notes' "batch APIs for user data / resetting stream selections" are not in the REST spec.

### 4. Missed
- **Moonfin is now the main precedent for the whole project.** Moonfin-Core v3.1.1 (2026-11-19) is one Flutter codebase for phones, tablets, Windows, macOS, Linux, Android TV, Fire TV, Apple TV and web (Dio, media_kit/mpv, Drift; GPL-2). https://github.com/Moonfin-Client/Moonfin-Core
- **Moonfin's TV app is separate**: Smart-TV v3.1.1 (2026-11-29), SolidTV/LightningJS on a WebGL canvas, Tizen 3.0+ and webOS 3.0+. Even they did not ship Flutter on Tizen. https://github.com/Moonfin-Client/Smart-TV
- **Moonbase plugin** v3.1.1 (2026-11-19, Jellyfin 10.10+): settings and home-row layout sync, server-fetched external rows, Seerr proxy, hosts the web app. This is the "server plugin for custom rows on native clients" the owner asked about. https://github.com/Moonfin-Client/Plugin
- **Streamyfin companion plugin** 0.70.1.0 (2026-11-26) is a second precedent. https://github.com/streamyfin/jellyfin-plugin-streamyfin
- **flutter-tizen** is actively released (3.50.1-tizen.1.0.1, 2026-12-01), so a Flutter Tizen build is less far-fetched than "community embedder" implies. https://github.com/flutter-tizen/flutter-tizen/releases