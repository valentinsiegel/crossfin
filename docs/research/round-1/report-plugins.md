# Jellyfin server plugins and companion-plugin feasibility (as of 2026-12-09)

Method: web search plus page fetches. Many GitHub pages did not show release or commit dates, so I mark "date not found" rather than guess. Confidence: HIGH / MED / LOW.

## 0. Key environment facts
- **Jellyfin 12.0 was released 2026-09-07.** The "10." prefix is dropped. HIGH. [jellyfin.org](https://jellyfin.org/posts/jellyfin-release-12.0/), [HelpNetSecurity](https://www.helpnetsecurity.com/2026/09/08/jellyfin-12-0-security-fixes-arrive-alongside-the-removal-of-legacy-client-logins/)
- **Server runtime and plugin compatibility.** The server targets **.NET 10**. Plugins built for 10.11 (.NET 9) **will not load** on 12. Changed interfaces include `ISearchEngine`, parts of `IItemRepository` and `IUserManager`, and `GetBaseItemDtos` (4 to 5 parameters, which broke InfuseSync until patched). Third-party plugins need rebuilds, so ship two builds or two manifests. HIGH. [release post](https://jellyfin.org/posts/jellyfin-release-12.0/), [InfuseSync](https://community.firecore.com/t/infusesync-for-jellyfin-v12-0/60185)
- **API changes that affect a new client:**
  - Legacy `/emby/` and `/mediabrowser/` prefixes are removed.
  - Legacy auth and login are disabled by default.
  - `GET /QuickConnect/Initiate` is removed (POST only).
  - `GetItems` is now async, and `recursive` semantics changed when `includeItemTypes` is set.
  - OpenAPI moved to Swashbuckle 10, so regenerate SDKs.
  - Alternate versions now work for episodes, with resume data that follows the version.
  - Subtitle settings are now per-library.
  - Playlists and collections are stored as one row per item (faster, duplicates allowed).
  - Plugins can now provide similarity and recommendation data. HIGH. [release post](https://jellyfin.org/posts/jellyfin-release-12.0/)
- **Decision for the client:** target the 10.11 and 12 APIs. Do not rely on legacy routes.

## 1. Inventory: what a NATIVE client can call

| Plugin | Native-callable HTTP? | Details | Version / licence / activity |
|---|---|---|---|
| **Moonfin "Moonbase"** server plugin (Moonfin-Client/Plugin) | **YES, the richest set** | Routes below | Jellyfin 10.10+. GPL-3.0. 544 commits. Release date not found. HIGH on routes. [repo](https://github.com/Moonfin-Client/Plugin), [API ref](https://github.com/Moonfin-Client/Plugin/wiki/API-Reference) |
| **Home Screen Sections** (IAmParadox27) | **YES, but they return web-oriented sections** | `GET /HomeScreen/Sections`, `GET /HomeScreen/Section/{type}`, `/ModularHomeViews/UserSettings`. Needs File Transformation and Plugin Pages plugins. Auth user must match `userId`, otherwise 403. Native apps are not mentioned as supported. Release 2.5.0.0 added a Continue/Next Up combined section and lazy loading (early Jan 2026). Last push seen: 2025-12-13. | 10.10.7+ and 10.11. GPL-3.0. MED. [repo](https://github.com/IAmParadox27/jellyfin-plugin-home-sections), [newreleases](https://newreleases.io/project/github/IAmParadox27/jellyfin-plugin-home-sections/release/2.5.0.0) |
| **Streamyfin plugin** | **YES** | `/streamyfin/v1/my-media`, `/streamyfin/v1/for-you` (`seeds`, `perSeed`, `limit`), `/streamyfin/notification`. Also pushes admin-managed config (Free/Suggested/Locked settings, home sections, per-user or group targeting, Seerr/Streamystats/Marlin URLs) to the Streamyfin app only. No separate config route is documented. | 10.11.9+ or 12. **MPL-2.0**. 493 commits. HIGH. [repo](https://github.com/streamyfin/jellyfin-plugin-streamyfin) |
| **Jellyfin Enhanced** (n00bcodr) | Mostly web UI injection plus a server component | No REST routes documented. Server side has Spoiler Guard and a tag cache. Works on 10.11 and 12, with separate manifests. 12.1.0.0 added Seerr recommendations and Wikidata awards. | GPL-3.0. MED. [repo](https://github.com/n00bcodr/Jellyfin-Enhanced), [releases](https://newreleases.io/project/github/n00bcodr/Jellyfin-Enhanced/release/12.1.0.0) |
| **KefinTweaks** (ranaldsgift) | **NO. Web-only JS** | "Won't function in any apps that don't use the Web UI." Needs JS Injector. Has custom rows, watchlist (stored in the Likes UserData field, JSON export) and stats. v0.5.0, date not found. | MIT. HIGH. [repo](https://github.com/ranaldsgift/KefinTweaks) |
| **SmartLists** (jyourstone) | Mostly produces ordinary playlists and collections. A client reads them through the standard API. | Rule-based playlists and collections, with import from MDBList, IMDb, Trakt and TMDB. User-created lists need File Transformation and Plugin Pages. Latest seen: v10.11.25.1 (unverified). Its own REST routes are not documented. | Active. Licence not checked. MED. [newreleases](https://newreleases.io/project/github/jyourstone/jellyfin-smartlists-plugin/release/v10.11.20.0), [manifest/docs](https://gh.r-mj.com/jyourstone/jellyfin-smartlists-plugin) |
| **Collection Sections** (IAmParadox27) | Web only. Extends Home Screen Sections. | Not checked further. | LOW. [repo](https://github.com/IAmParadox27/jellyfin-plugin-collection-sections) |
| **Playback Reporting** (official) | Plugin has its own query routes, not verified. Not needed if you use the standard `/UserItems` and Sessions data. | v18, released 22 May (year not shown). | LOW. [releases](https://github.com/jellyfin/jellyfin-plugin-playbackreporting/releases) |
| **Trakt** (official) | No client API. It syncs watch state to Trakt. | v30, 2026-05-22 per a mirror. | LOW to MED. [releases](https://github.com/jellyfin/jellyfin-plugin-trakt/releases), [mirror](https://gitpedia.pages.dev/wiki/jellyfin/jellyfin-plugin-trakt) |
| **Intro Skipper / segments** | The native `/MediaSegments` API exists. Docs say only the web client consumes segments. A client can query it and skip natively. | An October 2025 forum report says intro and credit segments went missing after 10.11. No resolution found. | LOW to MED. [docs](https://jellyfin.org/docs/general/server/metadata/media-segments), [forum](https://forum.jellyfin.org/t-introskipper-10-11-1) |
| **Custom Tabs** | Not verified. Expected to be web-only. | Not found. | LOW |
| **Auto Collections** | Not found in my searches. | Not found. | not found |
| **Rewatch tracking** | **Not found.** No plugin matched. | Gap to fill. | not found |

### Moonbase routes a native client can call (HIGH)
- **Settings sync**
  - `GET`, `POST` and `DELETE /Moonfin/Settings`
  - `/Moonfin/Settings/Stream` (SSE)
  - `/Moonfin/Settings/Resolved/{global|desktop|mobile|tv}`
  - `/Moonfin/Settings/Profile/{profile}`
  - `/Moonfin/Defaults`
  - `GET /Moonfin/Ping` (feature flags, `profile=` parameter)
- **Custom rows:** `GET /Moonfin/CustomRows/Items`. It resolves external lists (`source` = imdb, tmdb, tmdb_chart, tmdb_discover, justwatch, mdblist, letterboxd) into items, cached 24h and filtered by parental limit. These are **external-source rows, not smart filters over your own library.**
- **Collection order:** `GET` and `POST /Moonfin/Collections/{id}/Order` (per-user saved order).
- **Similar items:** `GET /Moonfin/Items/{id}/Similar`.
- **Other routes:**
  - Bookmarks: `/Moonfin/Bookmarks`
  - Seasonal row: `/Moonfin/Seasonal/Row`
  - Media bar: `/Moonfin/MediaBar`
  - Ratings (MDBList and TMDB)
  - Anime markers
  - Seerr proxy: `/Moonfin/Seerr/Api/**`
  - Watch Party
  - SyncPlay relay
  - Notifications
  - Sign-in PINs
  - Client logs
- **Use as a reference only.** Moonfin is GPL-3.0 and tied to its own settings schema. Do not depend on it, and mirror its design instead. Settings profiles (global/desktop/mobile/tv) are directly relevant to the cross-platform goal.

## 2. Building a plugin in late 2026
- **Template:** [jellyfin-plugin-template](https://github.com/jellyfin/jellyfin-plugin-template). Its `build.yaml` on master still says `targetAbi: "10.11.0.0"` and `framework: "net9.0"`. Its README is inconsistent (mentions net8.0 and net9.0) and pins `Jellyfin.Controller` and `Jellyfin.Model` 10.11.5. HIGH.
  - For **Jellyfin 12** you need net10.0 and the 12.x NuGet packages. I found no confirmed 12 value for `targetAbi` (not found). Check the template's branches or [Enhanced's 12 manifest](https://raw.githubusercontent.com/n00bcodr/jellyfin-plugins/main/12/manifest.json) as a working example.
  - A plugin built against 10.11 shows "NotSupported" if the package version does not match the server.
- **REST controllers:** an ordinary ASP.NET `ControllerBase` with `[Authorize]`, `[ApiController]` and `[Route]`. HIGH (template README).
- **Config:** a class inheriting `BasePluginConfiguration`, plus `IPluginConfigurationPage` for a dashboard page. HIGH.
- **Scheduled tasks:** `IScheduledTask`. For long-running work use `IHostedService`. The main plugin class cannot also be one. HIGH.
- **Per-user data:** the plugin config is global. For per-user data, write your own JSON or SQLite files under the plugin data path (`IApplicationPaths`). This is the pattern I infer from Moonfin and KefinTweaks, which store per-user settings server-side. MED. I did not verify code.
- **Managers (DI):** `ILibraryManager`, `IUserManager`, `IUserDataManager`, `ISessionManager` and `IItemRepository` are available (the last has breaking changes in 12). HIGH.
- **Repository manifest:** a JSON manifest listing versions with `targetAbi`, a checksum, and a zip URL. Use one manifest per server major (Enhanced does 10.10, 10.11 and 12). HIGH. [Enhanced](https://github.com/n00bcodr/Jellyfin-Enhanced)
- **Breakage risk:** HIGH. 12.0 broke every 10.11 plugin (.NET bump plus interface changes), and several plugins needed same-day patches. Keep the plugin thin, call only stable managers, and use CI builds for both targets. Expect a rebuild at each major release.
- **Licence note:** many existing plugins are GPL-3.0, so copying code from them forces GPL. Streamyfin (MPL-2.0) and KefinTweaks (MIT) are the freer ones to read and reuse.

## 3. What a small custom plugin could provide

1. **Server-stored custom home rows (smart filters, per user).** Feasible, **small to medium**.
   - Store a row definition as JSON (filters, sort, limit, per-profile) per user.
   - `GET /MyApp/Rows` returns the definitions. `GET /MyApp/Rows/{id}/Items` resolves a definition through `ILibraryManager.GetItemsResult` or an `InternalItemsQuery` and returns standard `BaseItemDto`s.
   - The client could also resolve rows itself through the stock `/Items` filters (genres, tags, played state, sort), so the plugin is only needed for cross-device storage. **Fallback with no plugin:** store rows in a hidden JSON file or user-scoped config (see per-user storage above).
2. **Rewatch sessions and history.** **Medium. This is the best reason to have a plugin.** I found nothing existing.
   - Jellyfin user data holds only a single `Played` flag, `PlayCount` and `LastPlayedDate`.
   - The plugin would hook `IUserDataManager.UserDataSaved` (or `ISessionManager` playback-stopped events) and log per-item watch events with a "rewatch run" id.
   - It would expose `GET /MyApp/Rewatch/Runs`, `POST /MyApp/Rewatch/Runs`, and `Progress`, and handle "start a rewatch of series X" and "next unwatched in this run".
   - For a rewatch of a whole series, a run keeps its own watched set without clearing the real `Played` flags.
   - Playback Reporting data could be an input, but it has its own schema.
3. **Mixed movie and show ordered lists (franchise watch order).** **Small.**
   - Jellyfin playlists already mix movies and episodes. Playlists (and collections) are stored as one row per item as of 12, and the existing `/Playlists/{id}/Items/{itemId}/Move/{newIndex}` route handles reordering. On 10.11, collection order is not stored.
   - Moonfin's `/Moonfin/Collections/{id}/Order` shows the pattern if you need ordering on collections.
   - The client probably needs no plugin here, just a good UI over playlists. A plugin adds franchise presets or auto-built lists.
4. **Per-series audio/subtitle preference.** **Small.** Client-side first, plugin second.
   - Jellyfin keeps audio and subtitle language per user, not per series.
   - A client can store `{seriesId: {audioLang, subLang, delayMs}}` locally and sync it through plugin storage (or Moonfin-style settings sync).
   - A plugin is only needed to carry preferences across devices.
5. **Subtitle delay.** A client and player feature, not a plugin feature. Subtitle delay for some players (mpv and ExoPlayer) is an engine capability, outside this topic.

## 4. Build vs reuse recommendation

| Feature | Recommendation | Why |
|---|---|---|
| Custom home rows | **Build** (small plugin endpoint, or client-side first). Optionally reuse SmartLists to create the playlists and collections that rows display. | Existing row solutions are web-only (Home Screen Sections, KefinTweaks) or external-source only (Moonfin). |
| Rewatch tracking | **Build.** Highest value of the four. | Nothing found. Needs an event log the stock server lacks. |
| Mixed ordered lists | **Reuse** native playlists and collections (SmartLists for rule-based ones). Build only the UI. | Server data model already supports mixed items. |
| Per-series track preference | **Build in the client**, with plugin sync later. | Small and simple. |
| Settings sync across devices | **Build** a thin settings endpoint modelled on Moonfin's profile model (global/tv/desktop/mobile), or defer. | Fits the same-experience goal. |
| Skip intro/credits | **Reuse** the native segments API plus Intro Skipper or a segment provider. | No custom plugin needed. Check 10.11 and 12 status of your chosen provider. |
| Ratings, Seerr, similar | **Reuse** or skip. | Not among your nine pain points. |
| Watch history stats | **Reuse** Playback Reporting if wanted. | Maintained, official. |

**Overall:** start with the client alone against the stock API (most pain points are UI). Write a companion plugin only for rewatch history and cross-device settings sync. Keep it to one controller and JSON file storage so the rebuild cost at each Jellyfin major release stays small.

**Gaps (not found):** exact `targetAbi` for 12 in the template; release dates for Moonbase, Home Screen Sections 2.5+ and Streamyfin; Custom Tabs and Auto Collections status; Intro Skipper status on 12; whether Home Screen Sections works inside native apps.

---
# Fact-check

# Fact-check: "plugins" report (checked 2026-12-09)

## 1. Corrections

- **Server is at 12.4, not 12.0.** Releases: 12.0 (08 Sep on GitHub, blog post dated 07 Sep), 12.1 (15 Sep), 12.2 (05 Oct), 12.3 (23 Oct), 12.4 (26 Oct 2026). Plugins now gate on point releases: Intro Skipper requires "Jellyfin 12.4.0 (or newer)", Home Screen Sections needed a release per 12.x. HIGH. https://github.com/jellyfin/jellyfin/releases , https://github.com/intro-skipper/intro-skipper
- **`targetAbi` for 12 is `12.0.0.0` with `net10.0`** (report: "not found"). The official Playback Reporting `build.yaml` uses it. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin-plugin-playbackreporting/master/build.yaml
- **Home Screen Sections is at 3.0.4.0 (31 Oct 2026), not 2.5.0.0.** 3.0.0.0 (08 Sep) added Jellyfin 12 and dropped 10.10.7. 3.0.3.0 bound user-scoped endpoints to the authenticated user. "Native apps not mentioned" is wrong: 2.3.12.0 added an experimental Streamyfin override, temporarily disabled in 3.0.x. HIGH. https://github.com/IAmParadox27/jellyfin-plugin-home-sections/releases
- **Rewatch "nothing found / stock server lacks an event log" is overstated.** Official Playback Reporting (v19, targetAbi 12.0.0.0) exposes `/user_usage_stats/PlayActivity`, `/{userId}/{date}/GetItems` and `POST submit_custom_query`. HIGH on routes; MEDIUM that rows are one per play (not re-verified in schema). Community `jellyfin-analytics` (MIT, 10.11 only, 0 stars) records each play once under `/UserAnalytics/Users/{userId}/History`. A custom plugin is only needed for "rewatch run" semantics. https://raw.githubusercontent.com/jellyfin/jellyfin-plugin-playbackreporting/master/Jellyfin.Plugin.PlaybackReporting/Api/PlaybackReportingActivityController.cs , https://github.com/JTCozart/jellyfin-analytics
- **User data is not just Played/PlayCount/LastPlayedDate.** `UserItemData` also holds `PlaybackPositionTicks`, `IsFavorite`, `Likes`, `Rating`, and per-item `AudioStreamIndex` / `SubtitleStreamIndex`. With `RememberAudioSelections` / `RememberSubtitleSelections`, the server restores those per item. So track memory exists per item (index-based), not only "per user language". HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/MediaBrowser.Controller/Entities/UserItemData.cs , https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/Library/MediaSourceManager.cs
- **Media segments: the docs do not say only the web client consumes them.** They say clients decide. Android TV has supported segments since 0.18. HIGH. https://jellyfin.org/docs/general/server/metadata/media-segments , https://jellyfin.org/posts/androidtv-v0.18.0/
- **Jellyfin Enhanced does document REST routes** and is at v12.19.0.0 (06 Dec 2026), not 12.1.0.0. Routes: `GET/POST /JellyfinEnhanced/user-settings?fileName=…` (per-user JSON files), `/JellyfinEnhanced/version`, Seerr proxy. MEDIUM (docs page 404'd on direct fetch; seen via search snippet). https://n00bcodr.github.io/Jellyfin-Enhanced/advanced/api , https://github.com/n00bcodr/Jellyfin-Enhanced/releases
- **Streamyfin has config routes** in source: `GET /streamyfin/config`, `/v1/config`, `/v1/config/schema`. Latest 0.70.1.0 (26 Nov 2026). HIGH. https://raw.githubusercontent.com/streamyfin/jellyfin-plugin-streamyfin/develop/Jellyfin.Plugin.Streamyfin/Api/StreamyfinController.cs
- **SmartLists is AGPL-3.0 and now requires Jellyfin 12** (10.11 frozen at v12.0.1.0). HIGH. https://github.com/jyourstone/jellyfin-smartlists-plugin
- **Moonbase latest is 3.1.1 (19 Nov 2026)**; it also targets Emby 4.8+ and Plex/Silo. HIGH. https://github.com/Moonfin-Client/Plugin/releases

## 2. Confirmed

- 12.0 facts: .NET 10, "10." dropped, 10.11 plugins will not load, `/emby` and `/mediabrowser` removed, legacy auth off, Swashbuckle 10, per-library subtitles, playlist rows, plugin similarity providers. HIGH. https://jellyfin.org/posts/jellyfin-release-12.0/
- QuickConnect `Initiate` is POST only. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/QuickConnectController.cs
- Template still `targetAbi 10.11.0.0` / `net9.0` / packages 10.11.5; README mixes net8.0 and net9.0; `IScheduledTask`, `IHostedService`, `ControllerBase` guidance as stated. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin-plugin-template/master/build.yaml
- Moonbase routes as listed; CustomRows sources are external only. HIGH. https://github.com/Moonfin-Client/Plugin/wiki/API-Reference
- Streamyfin: MPL-2.0, 10.11.9+ or 12, `-jf11` / `-jf12` builds. HIGH. https://github.com/streamyfin/jellyfin-plugin-streamyfin
- KefinTweaks is web-UI only, v0.5.0. HIGH. https://raw.githubusercontent.com/ranaldsgift/KefinTweaks/main/README.md
- `POST /Playlists/{id}/Items/{itemId}/Move/{newIndex}` exists; Collections have no move route even on master. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/PlaylistsController.cs , https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/CollectionController.cs
- `IUserDataManager.UserDataSaved` and `ISessionManager.PlaybackStopped` exist. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/MediaBrowser.Controller/Session/ISessionManager.cs

## 3. Unverifiable

- `GetBaseItemDtos` 4 to 5 parameters: a forum user's attribution only. Firecore shipped InfuseSync 1.5.3 on 21 Aug 2026 without naming the cause. https://community.firecore.com/t/infusesync-for-jellyfin-v12-0/60185
- `GetItems` `recursive` wording: the post says it "applies recursive when filters are requested", not specifically `includeItemTypes`.
- KefinTweaks MIT licence and its Likes-field watchlist: not re-checked.
- Per-user storage pattern in Moonfin: code not read.
- Commit counts and release years (GitHub pages omit the year; 2026 inferred from ordering).

## 4. Missed

- **Stock `DisplayPreferences` API** (`GET/POST /DisplayPreferences/{id}?userId&client`) stores arbitrary per-user, per-client `CustomPrefs` key-values server-side with no plugin. It covers settings sync, custom row definitions and per-series preferences before any plugin is written. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Jellyfin.Api/Controllers/DisplayPreferencesController.cs
- **Wholphin already does client-side home customization** (add, remove, reorder rows; pin collections, playlists, genres, studios) and v1.1.2 (20 Nov 2026) improved track persistence for series. v1.2.0 will require Jellyfin 12+. So "row solutions are web-only or external-only" is false, and it is a GPL-2.0 reference. HIGH. https://github.com/damontecres/Wholphin/releases
- **Jellyfin Tentacle**: a plugin plus its own Kotlin Android TV app where smart playlists become home rows; a direct precedent for the plugin-plus-native-client design. Versions and licence not found. MEDIUM. https://lucas-romanenko.github.io/jellyfin-tentacle/
- **Jellyfin 13 unstable already exists** (Streamyfin README, 2026-10-06); plan plugin CI for three ABIs. MEDIUM. https://raw.githubusercontent.com/streamyfin/jellyfin-plugin-streamyfin/develop/README.md
- No official server-side home-sections API was found, shipped or planned. LOW.