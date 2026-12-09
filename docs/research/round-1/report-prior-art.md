## Prior art report (as of 2026-12-09)

Method: GitHub REST API via WebFetch (api.github.com/repos/<owner>/<repo>), READMEs and directory listings. `gh` CLI was not installed. Reddit and forums were NOT searched, so "complaints" below come from GitHub issues only, and only the first ~100k characters of each issue list were read (truncated). Anything not stated is marked "not found".

### 1. Survey table
Stars and last push come from api.github.com/repos/<repo>. Confidence is HIGH for stars, push date, license and language. MEDIUM for platforms and engines taken from READMEs.

| Client | Platforms shipped | UI framework | Player engine | License | Stars / last push |
|---|---|---|---|---|---|
| **Moonfin-Core** (Moonfin-Client org) | Android phone/tablet, Android TV, Fire TV, iOS, Apple TV (tvOS 18), Windows, macOS, Linux, web PWA via plugin | Flutter, one codebase | media_kit (libmpv) on Android/Windows/Linux; "AetherEngine" on Apple; Media3 backend and an HTML video backend for web (file names in `lib/playback`) | GPL-3.0 | 1,329 / 2026-12-09 |
| **Moonfin Smart-TV** | Samsung Tizen (2017+), LG webOS (2016+), Fire TV Vega OS, Xbox | SolidTV: SolidJS plus a LightningJS fork, renders to one WebGL canvas | Samsung AVPlay, webOS Starfish, Xbox player, Fire TV WebView; libass for ASS | MPL-2.0 | 518 / 2026-12-09 |
| **Moonfin Roku** | Roku | BrighterScript (fork of the official Roku client) | not checked | GPL-2.0 | 111 / 2026-12-09 |
| **Moonbase** (plugin) | Jellyfin 10.10+, Emby, Silo, Plex (Plex via a separate Docker service) | C# | n/a | GPL-3.0 | 521 / 2026-12-09 |
| **Plezy** (edde746) | Plex, Jellyfin and Emby servers. iOS, Android, Android TV, Fire TV, tvOS, macOS, Windows, Linux. No web | Flutter | mpv built from the project's own pipeline; ExoPlayer is the Android default | GPL-3.0; name and logo are trademarked | 4,391 / 2026-12-09 |
| **Fladder** (DonutWare) | Android, Android TV, iOS, macOS, Windows, Linux, web, Docker. No tvOS or Tizen found | Flutter | media_kit plus video_player plus fvp (forks) | GPL-3.0 | 2,775 / 2026-12-04 |
| **Streamyfin** | iOS, Android; TV is in progress (topics "androidtv", "appletv"; completeness not stated) | Expo / React Native | MPV via MPVKit and a native module | MPL-2.0 | 5,414 / 2026-12-09 |
| **Wholphin** | Android TV and Fire TV only | Kotlin (framework not named; likely Compose) | ExoPlayer, optionally MPV | GPL-2.0 | 3,491 / 2026-12-08 |
| **Findroid** | Android phone/tablet | Kotlin | not checked | GPL-3.0 | 4,327 / 2026-12-07 |
| **Swiftfin** (official) | iOS and tvOS | Swift | not stated on the README | MPL-2.0 | 4,328 / 2026-12-08 |
| **jellyfin-androidtv** (official) | Android TV and Fire TV | Kotlin | Media3/ExoPlayer (not re-checked) | GPL-2.0 | 4,795 / 2026-12-08 |
| **jellyfin-web** (official) | Browser; wrapped by the Tizen and webOS apps | JavaScript | HTML5 video | GPL-2.0 | 4,036 / 2026-12-09 |
| **jellyfin-tizen** (official wrapper) | Samsung TV | JavaScript | web player | MPL-2.0 | 1,776 / 2026-12-07 |
| **jellyfin-webos** (official wrapper) | LG TV | JavaScript | web player | MPL-2.0 | 893 / 2026-11-11 |
| **jellyfin-desktop** (successor of Jellyfin Media Player) | Windows, macOS, Linux | C++, Qt WebEngine | libmpv | GPL-2.0 | 6,149 / 2026-12-09 |
| **Finamp** | iOS and Android, music only | Flutter | not checked | MPL-2.0 | 4,660 / 2026-12-05 |
| **AFinity** (MakD) | Android | Kotlin, Compose, Material 3 | LibMPV | GPL-3.0 | 285 / 2026-12-08 |
| **Void** | Android TV (Play Store `com.hritwik.avoid`) | Kotlin, Compose | not found | GPL-3.0 per AlternativeTo (LOW) | GitHub repo not found |
| **DUNE** (Sam42a) | Android TV, fork of the official client | Kotlin | not checked | GPL-2.0 | 965; ARCHIVED, last push 2026-01-21 |
| **Jellyflix** | Several unrelated projects share the name; one is desktop plus iOS/Android, another is Android TV. Not verified | not checked | not checked | not checked | not found |
| **Litefin** (MoazSalem) | Claims Tizen, webOS, Android, Windows, Linux, macOS, web | JavaScript | not found (README 404) | MPL-2.0 | 547 / 2026-12-08, created 2026-02-13 |
| **Other multi-platform** | | | | | |
| VibeyFin | iOS/iPadOS native SwiftUI, Android Compose, Kotlin Multiplatform core | native UI per platform | not checked | MPL-2.0 | 3 stars; a pattern to look at, not a dependency |
| tsukimi | Linux | Rust | not checked | GPL-3.0 | 3,112 |
| Blink | desktop | Tauri and React | not checked | GPL-3.0 | 1,174 |
| switchfin | PC, PS4, PS Vita, Switch | C++ | not checked | Apache-2.0 | 922 |
| jellyfin-vue | web | Vue | not checked | GPL-3.0 | 1,721 |

Sources: https://api.github.com/repos/Moonfin-Client/Moonfin-Core, https://github.com/Moonfin-Client, https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/README.md, https://raw.githubusercontent.com/Moonfin-Client/Smart-TV/main/README.md, https://raw.githubusercontent.com/edde746/plezy/main/README.md, https://raw.githubusercontent.com/DonutWare/Fladder/main/README.md, https://raw.githubusercontent.com/streamyfin/streamyfin/master/README.md, https://raw.githubusercontent.com/damontecres/Wholphin/main/README.md, https://raw.githubusercontent.com/jellyfin/jellyfin-desktop/master/README.md, https://api.github.com/search/repositories?q=jellyfin+client+tizen+OR+tvos+OR+flutter+OR+kotlin-multiplatform, https://github.com/awesome-jellyfin/awesome-jellyfin/blob/main/CLIENTS.md.

### 2. Best candidates for the "impressive multi-platform port"
1. **Moonfin-Core.** It is now a Flutter rewrite covering 9 targets from one repo. Release 3.1.1 (2026-11-19) merged the Android TV and Android mobile apps into one APK. Moonfin was previously a Kotlin fork of the official Android TV client (MEDIUM). Plus a separate Tizen/webOS codebase. HIGH.
2. **Plezy.** Plex-first, with Jellyfin and Emby added. Flutter with TV, desktop and mobile in one repo. HIGH.
3. **Fladder.** The classic "Flutter Jellyfin on everything" project. It covers phone, TV, desktop and web, but no tvOS or Tizen. HIGH.
4. **Streamyfin** (React Native) and **Litefin** (Tizen to desktop) are weaker candidates. MEDIUM.

### 3. Deep dives

**A. Moonfin-Core (Flutter) — the strongest match to your brief**
- **Layout.** Top-level folders are `android ios linux macos tvos web windows native packages lib`. `lib/` splits into `auth data di playback preference syncplay ui platform watch_party` (https://api.github.com/repos/Moonfin-Client/Moonfin-Core/contents/lib). `packages/` holds 21 local packages (https://api.github.com/repos/Moonfin-Client/Moonfin-Core/contents/packages). They include `server_core/emby/jellyfin/plex/silo`, `playback_core/jellyfin/...`, `design`, `moonfin_native_video`, plus forks (`custom_tv_text_field_fork`, `cached_network_image_fork`).
- **Code sharing.** Effectively 100% Dart for UI and logic. Only the video layer and a few `platform/` shims are per-platform. Stack: Riverpod, get_it, go_router (https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/pubspec.yaml). Tizen is "experimental" per a web search summary but is not in the README, pubspec or issues. Treat it as not shipped. Tizen has its own SolidTV app instead. HIGH.
- **Player abstraction.** `lib/playback` has 98 files. A backend interface has several implementations: `media_kit_player_backend`, `media3_player_backend`, `native_apple_player_backend`, `html_video_backend`. Around them sit `device_profile_builder`, `audio_capability_probe`, `engine_trust`, `known_defects`, `delay_limits`, `rewind_subtitles`, `secondary_subtitle_position`, `last_playback_session_store`. This is a ready-made model of the abstraction you want, and it shows how much player work exists. It also already has subtitle delay limits.
- **D-pad.** The README says only "TV-tuned interface and D-pad navigation". Code signals: `lib/ui/navigation/focus_route_observer.dart` and a `gamepads` package for gamepad navigation on desktop and iOS (MEDIUM). I did not read the implementation.
- **Complaints.** The visible open issues are mostly playback bugs on Android TV. These are an OSD rendered upside down (#2703), Media3 failing on fMP4 HLS transcodes (#1793), passthrough audio silent after pause (#2689), HDR HEVC/TS transcode stalls (#2743) and zoom distortion on Shield (#2335). No focus or D-pad issues were visible. The app is heavy (98 playback files, a 56 KB `app.dart`). Reddit not checked.
- **Server plugin "Moonbase".** It provides settings sync and custom home rows (Letterboxd, TMDB, MDBList, IMDb lists, seasonal row). It also serves a web app at `/Moonfin/Web/`, includes a Seerr proxy, and supports Watch Parties (https://github.com/Moonfin-Client/Plugin). This directly covers your pain point 5 for native clients, and it is the plugin pattern you described. HIGH.

**B. Plezy (Flutter)**
- **Layout.** `lib/` has `focus connection data database mpv navigation providers screens services watch_together widgets`, plus `server/`, `shared/` and `packages/`. There is one folder per OS (including `tvos`) and a Maestro UI test folder (https://api.github.com/repos/edde746/plezy/contents).
- **D-pad.** The best TV focus code I found. `lib/focus/` has 24 files: `dpad_navigator`, `focus_memory_tracker`, `input_mode_tracker`, `focusable_wrapper`, `focusable_slider`, `focusable_text_field`, `covered_route_focus_boundary`, `hub_vertical_navigation`, `key_event_utils`, `transport_keys` (https://api.github.com/repos/edde746/plezy/contents/lib/focus). The README adds D-pad, keyboard and gamepad support, a "Force TV mode" on desktop, and runtime tracking of the input mode. HIGH.
- **Player.** An `lib/mpv` wrapper (`player/`, `video.dart`). Android defaults to ExoPlayer with mpv as an alternative. The README says some features need the mpv backend.
- **Complaints.** Playback stutter (27 comments, "since 2.18.0"), glitches on the Google TV Streamer and Apple TV, TrueHD passthrough cutting out, and a Jellyfin STRM failure. No focus issues were visible. LOW-MEDIUM, because the issue list was truncated.

**C. Fladder (Flutter)**
- **Layout.** A single app with `lib/` folders `jellyfin screens providers routes seerr services shaders wrappers stubs`. The API client is generated with chopper and swagger_dart_code_generator, with drift for local storage (https://raw.githubusercontent.com/DonutWare/Fladder/main/pubspec.yaml). There are no local packages and no Tizen package.
- **Player.** media_kit plus video_player plus fvp, all as DonutWare forks.
- **D-pad.** The README lists "improved dPad navigation for non-TV devices" as a planned feature (MEDIUM). That implies D-pad support exists only for TV.
- **Complaints.** The visible issues show the same pattern as the others. External ASS subtitles not showing on Android TV (#919, 16 comments), a crash opening a movie on Android TV (#634), 4K direct-play stutter (#731), poor performance on older hardware (#868), and trouble with special-style subtitles (#447). The repo has about 150 open issues. MEDIUM.

### 4. Cross-cutting observations
- **Flutter plus media_kit/libmpv is the dominant pattern.** Moonfin-Core, Plezy and Fladder all use it for TV, phone and desktop. Every one of them ships per-platform exceptions for the hard parts (Apple native player, Media3/ExoPlayer on Android TV, HTML video for web).
- **Samsung TV is not covered by any Flutter client I found.** Moonfin runs a separate SolidTV/LightningJS codebase for Tizen. Official jellyfin-tizen wraps jellyfin-web. Samsung says Flutter on TV needs Tizen 6.0 or later, and for 2026 TVs requires the 2026 SDK (GCC 14.2) (https://developer.samsung.com/smarttv/develop/native/flutter.html). The flutter-tizen repo was last pushed 2026-04-10 (https://github.com/flutter-tizen/flutter-tizen). I found no Jellyfin client in Flutter on Tizen TV. HIGH for "not found", MEDIUM for "does not exist".
- **Most reported bugs are playback and codecs** (HDR, passthrough audio, ASS subtitles, stutter), not UI. This supports your plan to reuse an engine rather than build one.
- **Subtitle delay already exists** in Moonfin-Core (`delay_limits.dart`) and in mpv itself.
- **Wholphin** already offers customizable home rows and a combined Continue Watching/Next Up, but only on Android TV and Fire TV.

### 5. What can legally be reused
- **Permissive enough to copy code into any license:** MPL-2.0 (Streamyfin, Swiftfin, Finamp, jellyfin-tizen/webos, Moonfin Smart-TV, Litefin) is file-level copyleft. Modified MPL files must stay MPL, but they can live inside a differently licensed app. Apache-2.0 (switchfin) is fully permissive.
- **Strong copyleft, so any copied code makes your whole app GPL:** Moonfin-Core, Moonbase, Plezy, Fladder (GPL-3.0), Wholphin, jellyfin-androidtv, jellyfin-web, jellyfin-desktop (GPL-2.0). For a personal-use project this is fine. If you ever distribute it, the whole app must be GPL, source included. GPL-2.0-only and GPL-3.0 code are not compatible with each other. Check "or later" clauses.
- **Reading code for ideas** (focus architecture, player abstraction) carries no licensing issue.
- **Trademark.** Plezy forks distributed beyond personal use must follow its TRADEMARKS.md (HIGH).
- **Server plugin.** Moonbase is GPL-3.0. Jellyfin plugins are normally GPL, so writing your own companion plugin is simplest. It can follow Moonbase's endpoint design without copying it.

### 6. Lessons
1. Check Flutter first for the shared UI. Three live, popular projects have already shown it covers phone, Android TV, tvOS and desktop. Samsung TV needs a separate decision (flutter-tizen with 2026 SDK, or a web wrapper like Moonfin's).
2. Reuse the engine, not the UI: `media_kit`/libmpv plus a Media3 backend on Android TV is the proven pairing. Put the player behind your own interface from day one.
3. Build the D-pad focus layer first. Plezy's `lib/focus` (focus memory, input-mode tracking, covered-route boundaries) is the reference. Retrofitting focus later is what hurts most.
4. Keep server logic (custom rows, settings sync) in a companion plugin, as Moonbase does, so rows and preferences are the same on every device.
5. Expect most support work to be codecs, HDR, passthrough audio and subtitles. A device-capability profile layer (as in Moonfin's `device_profile_builder`) is worth studying.
6. Scope risk: Moonfin needs 21 packages and 98 playback files to cover multiple servers. Support Jellyfin only.

Not done: reddit and forum research, license check of individual dependencies, reading Moonfin or Plezy focus code in detail, Void/Jellyflix repo discovery, Findroid and Finamp engine details.

---
# Fact-check

## Fact-check of "prior-art" report (verified 2026-12-09)

Method: raw.githubusercontent.com files, GitHub Atom feeds, repo/wiki pages, jellyfin.org, pub.dev. GitHub REST API was rate-limited, so stars were only spot-checked (Moonfin org, Litefin, jellyfin-desktop all match).

### 1. Corrections

- **"Flutter + media_kit/libmpv is the dominant pattern; media_kit + Media3 on Android TV is the proven pairing" is overstated. HIGH.**
  - Moonfin's Android TV/Fire TV engine is its own native Media3/ExoPlayer backend. media_kit is the default only on Windows/Linux/web and a "legacy option" on Android phones. Apple platforms use a custom "AetherEngine". https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs
  - Plezy has no media_kit dependency. It ships its own mpv build and Kotlin/JNI glue. https://raw.githubusercontent.com/edde746/plezy/main/pubspec.yaml and https://raw.githubusercontent.com/edde746/plezy/main/android/app/build.gradle.kts
  - media_kit's last pub.dev release (1.2.6) is about 12 months old; Moonfin and Fladder both pin forks. https://pub.dev/packages/media_kit
  - Consequence: no off-the-shelf Flutter player covers Android TV well. Each serious client wrote engine code.
- **flutter-tizen "last pushed 2026-04-10" is wrong. HIGH.** Latest release is `3.50.1-tizen.1.0.1` on 2026-12-01. It is Samsung-maintained and Tizen Home is built with it. Flutter on Samsung TV is a live option for Tizen 6.0 (2021) and later. https://github.com/flutter-tizen/flutter-tizen/releases.atom and https://github.com/flutter-tizen/flutter-tizen
- **Litefin is under-rated ("README 404", "weaker candidate"). HIGH.** The default branch is `development`; the README exists. It is the only project found that ships Tizen, webOS, Android TV/Fire TV, Windows/Linux/macOS and web from one codebase.
  - Vanilla JS; Tauri v2 for desktop and Android; AVPlay, webOS and Media3 backends; its own server plugin.
  - v2.10.0 on 2026-11-20, 2,739 commits, MPL-2.0. https://github.com/MoazSalem/Litefin
  - It is the closest match to "same app including Samsung".
- **Streamyfin "TV in progress" is outdated. HIGH.** Apple TV is on the App Store (v0.54.1), and Android TV is supported, with its native player opt-in (v0.55.0). It builds on `react-native-tvos@0.88.1`. https://github.com/streamyfin/streamyfin/releases and https://raw.githubusercontent.com/streamyfin/streamyfin/master/package.json
- **Void "repo not found" is wrong. MEDIUM.** https://github.com/hritwikjohri/VoidTV-for-jellyfin exists: GPL-3.0, Kotlin/Compose, MPV primary with ExoPlayer fallback, about 200 stars. Last commit on main is 2026-01-30.
- **Fladder "media_kit + video_player + fvp, all forks" is partly wrong. HIGH.** Only media_kit is a DonutWare fork. https://raw.githubusercontent.com/DonutWare/Fladder/main/pubspec.yaml
- **Moonfin tvOS is not stock Flutter. HIGH.** It needs the third-party `flutter-tvos` embedder (fluttertv.dev, "not affiliated with Google or Apple"). https://pub.dev/packages/flutter_tvos

### 2. Confirmed

- Moonfin-Core: Flutter, 9 targets, v3.1.1 dated 19 Nov, with "Android TV and Android Mobile are now in one single APK". GPL v3 or later. https://github.com/Moonfin-Client/Moonfin-Core/releases
- Moonfin Core has no `tizen/` folder (404), so Tizen is not shipped from Flutter. https://github.com/Moonfin-Client/Moonfin-Core
- Smart-TV is SolidTV/LightningJS, v3.1.1, MPL-2.0. The org README still says Enact, which is stale. https://raw.githubusercontent.com/Moonfin-Client/Smart-TV/main/package.json
- `lib/playback` has 98 files, including `delay_limits.dart`. Subtitle delay ships in 100 ms steps. https://github.com/Moonfin-Client/Moonfin-Core/tree/main/lib/playback
- Plezy `lib/focus` has 24 files as listed; GPL-3.0; TRADEMARKS.md as described. https://github.com/edde746/plezy/tree/main/lib/focus
- Plezy covers Plex, Jellyfin and Emby, with ExoPlayer as the Android default. https://raw.githubusercontent.com/edde746/plezy/main/README.md
- Moonbase: settings sync, home rows including custom lists, web app at `/Moonfin/Web/`, Jellyfin 10.10+. https://github.com/Moonfin-Client/Plugin/wiki/Home-Rows
- Wholphin: Compose with tv-material, Media3 1.11.1 plus MPV, GPL-2.0, customizable home rows. https://raw.githubusercontent.com/damontecres/Wholphin/main/gradle/libs.versions.toml
- Samsung: Flutter since Tizen 6.0; 2026 TVs need the 2026 SDK (GCC 14.2). https://developer.samsung.com/smarttv/develop/native/flutter.html
- jellyfin-desktop: Qt WebEngine plus libmpv, GPL-2.0. jellyfin-tizen and jellyfin-webos are MPL-2.0. Streamyfin is MPL-2.0.

### 3. Unverifiable

- "Moonfin was previously a Kotlin fork of jellyfin-androidtv": no legacy repo in the org; release notes only mention an "original Android TV app".
- Litefin creation date, DUNE archive status, and the exact push dates and stars of the remaining repos (API blocked).
- "No focus/D-pad issues visible" in any tracker: issue lists were not re-read.
- GPL-2.0 "only" vs "or later" for Wholphin and jellyfin-androidtv.

### 4. Missed

- **Jellyfin 12.0 shipped on 2026-09-07 (the "10." prefix was dropped). HIGH.** https://jellyfin.org/posts/jellyfin-release-12.0/
  - Legacy auth is disabled and `/emby/` paths are removed.
  - `GetItems` semantics changed; `GET /QuickConnect/Initiate` is removed.
  - The OpenAPI document changed, so SDKs must be regenerated.
  - Plugins must be rebuilt for .NET 10.
  - Wholphin still states 10.10/10.11, and Home Screen Sections states 10.10.7/10.11.
- **SDK landscape. HIGH.** The official Kotlin SDK is JVM/Android only and LGPL-3.0, not multiplatform. https://github.com/jellyfin/jellyfin-sdk-kotlin No official Dart SDK was found: Fladder generates its client from OpenAPI and Moonfin wrote its own `server_jellyfin`.
- **The "web-only custom rows plugin" is Home Screen Sections (IAmParadox27).** GPL-3.0, 570 stars. It exposes authenticated `/HomeScreen/Sections` endpoints that a native client could call. https://github.com/IAmParadox27/jellyfin-plugin-home-sections Streamyfin has its own settings and home plugin. https://github.com/streamyfin/jellyfin-plugin-streamyfin
- **React Native with react-native-tvos** (Streamyfin) is a second proven shared-UI route for phone, Android TV and tvOS. The report presents Flutter as the only one.
- Plezy already advertises "Audio & subtitle choices remembered per title" (pain point 8).
- Moonfin Smart-TV's SolidTV build is a recent rebuild, so it is young code.