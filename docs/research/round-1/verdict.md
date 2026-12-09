# Stack judgment (2026-12-09)

Judge spot-checks done today, on claims the advocates introduced:
- **Confirmed:** HLS in `video_player_avplay` needs a partner-level certificate (README on `main`, PR #1227 merged 2026-12-04). HIGH. https://github.com/flutter-tizen/plugins/pull/1227
- **Confirmed:** the same plugin exposes `audioTracks`, `textTracks`, `setTrackSelection` and `setCaptionOffset`. HIGH. https://raw.githubusercontent.com/flutter-tizen/plugins/main/packages/video_player_avplay/lib/video_player.dart
- **Corrects the web advocate:** Litefin's desktop player is a WASM/WebCodecs engine (`movi-player`) with HTML5 fallback, not libmpv, and its README mentions no iOS. HIGH. https://raw.githubusercontent.com/MoazSalem/Litefin/development/README.md
- **Confirmed:** `dart_jellyfin` 0.4.3 is BSD-3, targets 12.4, has 844 downloads, and its author says it was written with an AI agent. Treat as LOW maturity. https://pub.dev/packages/dart_jellyfin
- **Confirmed:** MediaMP is pre-1.0 with 158 stars and documents no track or delay API. https://github.com/open-ani/mediamp

## 1. Scoring (5 = best; for risk, 5 = safest)

| Criterion | Flutter | KMP + Compose | RN + tvos + RNW | Web-first TS |
|---|---|---|---|---|
| Android TV quality | **4** three shipping clients; focus layer and Media3 bridge are ours | **5** Wholphin's exact stack, Media3 called directly | **3** Streamyfin ships; native player opt-in, JS thread unbenchmarked | **2** WebView; one young precedent (Litefin) |
| Tizen feasibility | **2** 2021+ only, HLS blocked, one TPK per version, Fladder PR stalled | **1** no path; second UI | **2** RNW DOM `.wgt` unproven | **5** AVPlay `.wgt` proven from 2017 sets, OTA updates |
| Phone/tablet | **5** | **5** | **5** | **3** WebView feel |
| Windows | **4** libmpv through media_kit forks | **3** JVM app; video-in-Compose unproven | **2** web shell only | **3** Tauri; no libmpv precedent |
| Browser | **2** heavy; media_kit web "extremely limited" | **2** Wasm still Beta | **3** RNW | **5** native |
| macOS/iOS | **4** stable targets; Moonfin needed a custom Apple engine | **3** iOS stable, SDK fork needed | **3** iOS/tvOS strong, macOS weak | **2** no precedent, WKWebView has no MKV |
| Playback without engine work | **3** desktop/Apple reuse; Android TV needs a Kotlin Media3 plugin | **3** zero bridge on Android; expect/actual elsewhere | **3** Streamyfin MPL modules liftable; AVPlay and web to write | **2** five backends, Kotlin and Swift bridges, video under a WebView |
| UI consistency | **4** pixel-identical, minus Tizen if it falls back | **3** identical on 4-6 targets, zero on Tizen | **3** two focus systems, two renderers | **5** one DOM UI (unless TVs force WebGL) |
| Dev loop with AI agents | **4** hot reload, headless goldens, Windows build as proxy | **3** slow Gradle; desktop hot reload | **3** Fast Refresh; fork pinning, weak visual tests | **5** browser plus Playwright |
| Long-term risk | **3** media_kit forks, no official Dart SDK | **3** SDK fork, web Beta, no multi-target precedent | **2** tvos/windows/macos fork lag | **3** durable platform; TV WebView variance |
| **Unweighted total** | **35** | **31** | **29** | **35** |

Flutter and web-first tie unweighted. The owner's stated weights (Android TV first, speed, no engine work) break the tie toward Flutter. Web-first loses exactly where the owner's complaints are loudest: a slow primary TV app.

## 2. Recommendation

**Primary: Flutter for Android TV, phone/tablet, Windows, macOS and iOS, with web last. Jellyfin 12.x only. Tizen is decided by a timeboxed spike.**

- **Precedent.** It is the only stack where one UI already ships a Jellyfin client on five of the seven targets (Moonfin-Core 3.1.1, Plezy, Fladder 0.12.1). HIGH.
- **Engine work is not zero, but it is bounded.** It comes to one Kotlin Media3 plugin, about 2-3k lines by the advocate's estimate (LOW). If the app is GPL-3, Moonfin-Core's playback backends and Plezy's `lib/focus` can be lifted outright rather than re-derived. That licence choice is the biggest lever on "no engine work".
- **Tizen is the weak point.** Moonfin, with far more hands, kept Tizen as a separate web codebase, and Fladder's Tizen PR has been idle since February. The planning assumption should be Flutter plus a thin TypeScript `.wgt` for Samsung, sharing design tokens, JSON schemas and `CustomPrefs`-synced settings. flutter-tizen is the upside case.

**Runner-up: web-first TypeScript (Litefin shape).** It is the only route to truly one UI including Samsung, with the official `@jellyfin/sdk`, MPL-2.0 references and the best agent loop. It becomes primary if Tizen matters as much as Android TV and the WebView spike passes.

**KMP/Compose** is the right answer only if the real scope shrinks to Android TV, phone and Windows. **React Native** has no criterion where it leads.

**Cheapest spikes, in order:**

| # | Spike | Cost | Confirms or kills |
|---|---|---|---|
| 0 | Zero-code bake-off on the real devices. Android TV: Moonfin-Core 3.1.1 (Flutter), Plezy (Flutter), Wholphin (Compose), Litefin (WebView). Samsung: Moonfin Smart-TV and Litefin `.wgt`. Compare cold start, focus latency, HDR and passthrough. | About 2 hours | Which runtime is acceptable on this hardware, before any code |
| 1 | Flutter on Android TV: 200-poster grid and series screen with our own focus layer; minimal Media3 1.12 plugin playing HEVC HDR/DV with passthrough and an external SRT with live offset. | 2-3 days | Kills Flutter if focus-to-paint exceeds 100 ms or HDR/passthrough breaks through the texture path |
| 2 | Tizen from the PC: flutter-tizen with avplay direct play, track switch, `setCaptionOffset`, a progressive (non-HLS) transcode profile (untested, LOW), and storage. Same day, a "hello AVPlay" `.wgt`. | 2-3 days | Decides Flutter-on-Tizen against a second web codebase |
| 3 | Only if spike 0 shows Litefin feeling native on the Android TV: Solid DOM home in a Tauri shell with a Media3 plugin. | 3-4 days | Promotes the runner-up |

## 3. Answers that would flip the recommendation

- **Samsung model year before 2021:** flutter-tizen is impossible. Tizen becomes a web `.wgt`; if Tizen is co-primary, web-first becomes primary.
- **Tizen is "nice to have":** Flutter confirmed, Tizen deferred. If Apple and browser are also low priority, Compose wins.
- **Samsung relies on transcodes** (not mostly direct play): the HLS block makes flutter-tizen unusable when sideloaded.
- **Dolby Vision, HDR10+, TrueHD or DTS-HD passthrough needed on Android TV:** native Media3 is mandatory. This penalises web-first and media_kit-only plans, and favours Compose slightly.
- **Weak Android TV hardware** (TV built-in SoC or a cheap stick, not a Shield-class box): favours Compose, hurts WebView most.
- **Which Moonfin was "slow":** if it was 3.x (Flutter), that is evidence against the runtime or against Moonfin's implementation. Spike 0 settles it.
- **Languages the owner can review:** fluent Kotlin favours Compose; fluent TypeScript favours web-first; no Dart is a minor cost.
- **Not willing to go GPL-3, or wants store or closed distribution:** Flutter loses its reuse shortcut; web-first has MPL-2.0 references.
- **Family users on mixed devices** (older Samsung or LG, iPhones): favours web-first, with webOS nearly free.
- **Offline downloads on phones:** favours native (Flutter) over web.
- **Apple TV wanted:** Flutter needs a third-party embedder; React Native is strongest there.

## 4. Pain points, hardest first

| # | Pain point | Approach | Lives in | Size | Proof of concept |
|---|---|---|---|---|---|
| 9 | Subtitle delay | Request text subtitles as external streams, then offset per engine: mpv `sub-delay`, Media3 1.12 `timeOffsetUs` (sideloaded only), AVPlay `setSubtitlePosition`/`setCaptionOffset`, cue shift on web. Embedded PGS on Samsung direct play cannot shift (HIGH); PGS on Media3 unknown. Persist per item and series. | Player and local state | M-L | Live ±offset with SRT, ASS and PGS on the real Android TV; SRT on the Samsung |
| 4 | Speed/caching | Local DB with stale-slim `fields`, sized and tagged images, blurhash, prefetch on focus, WebSocket invalidation (header or `ApiKey`; `api_key` is off by default in 12.x). | Client and local DB | M-L | Cold start to painted home under 1 s from cache on the real TV |
| 6 | Rewatch | Baseline is `enableRewatching=true` on `/Shows/NextUp`. Runs are client state (`startedAt` against `LastPlayedDate`). `POST /UserItems/{id}/UserData` can set `Played=false` and keep `PlayCount`. Per-play history via Playback Reporting or a thin plugin later. | Client and `CustomPrefs`; plugin optional | L | Script against the server: one series, a marker, a computed "rewatch next up" |
| 5 | Custom rows | A row is a JSON saved query resolved through `/Items`, stored in `DisplayPreferences.CustomPrefs` (no value length limit, HIGH). Complex rows authored on phone or desktop. The remote-friendly editor is the real risk. | Client and `CustomPrefs`; plugin only for aggregation | M-L | Five row types from one JSON on two devices |
| 8 | Track memory | Per-series store matched on language, forced/SDH, codec and channels, never on index. The server remembers per item only. Wholphin's `SeriesTrackChoice` is the reference. | Local state and `CustomPrefs` | M | Three releases with differently ordered tracks |
| 7 | Mixed shows/movies | Multi-type `/Items`, playlists as ordered franchises (the `Move` route exists; collections have none), `/UserItems/Resume`. Risk is authoring the order data. | Client | M | One franchise page with a mixed next-up |
| 3 | Customization | Typed settings schema with global/tv/mobile/desktop profiles. Risk is scope creep. | Client and `CustomPrefs` | M | Change on phone, appears on TV |
| 2 | Wasted space | Density tokens; crew and ratings behind a disclosure. | Client | M | One screen at three densities and three form factors |
| 1 | Navigation | Series screen is the episode list (`/Shows/{id}/Episodes`), lands on next unwatched, focus memory. | Client | S | Depends on the focus layer |

The D-pad focus engine is not on the owner's list but sits under items 1, 2 and 5. Build it first.

No pain point strictly needs a server plugin. Defer it: one C# controller, `net10.0`, `targetAbi 12.0.0.0`.

## 5. Module layout and reuse (Flutter)

| Module | Content | Reuse |
|---|---|---|
| `packages/jf_api` | Typed client, `Authorization: MediaBrowser Token=`, WebSocket | Generate from OpenAPI 12.4 as Fladder does (chopper plus swagger_dart_code_generator). Evaluate `dart_jellyfin` as a shortcut. Pin to server major. |
| `packages/jf_data` | Cache-first repositories, settings schema, row/rewatch/track stores, `CustomPrefs` sync | Drift/SQLite behind an interface (Fladder's Tizen PR reports Drift "not really supported") |
| `packages/playback` | `PlayerBackend` interface, per-backend DeviceProfile, track matcher, offset | Android: own Kotlin plugin on Media3 1.12, FFmpeg audio extension, libass-android 0.6.0-beta. Windows/macOS/iOS: media_kit as a git dependency. Web: HTML video. Under GPL-3, lift Moonfin-Core's backends. |
| `packages/focus` | Focus memory, input-mode tracking, route boundaries | Modelled on Plezy `lib/focus`; do not depend on `dpad` |
| `packages/design` | Tokens, density presets, focusable card/row/sheet | Own |
| `app/` | Screens, Riverpod, go_router | — |
| Image cache | Sized, tagged requests; disk cache; blurhash | `cached_network_image` (Moonfin runs a fork); not re-verified today, MEDIUM |
| `tizen/` | flutter-tizen target, or TS `.wgt` on `@jellyfin/sdk` and AVPlay | Moonfin Smart-TV `src/platform/tizen` (MPL-2.0) as reference; Apps2Samsung for installs |
| Tests | Headless goldens; Maestro `pressKey Remote Dpad`; adb and mobile-mcp on the real TV | — |

## 6. Open questions the research could not settle

1. Samsung TV model year and Tizen version, and whether it direct-plays most of the library.
2. How much Tizen matters: co-primary, later, or optional.
3. Android TV device model, and the audio chain (AVR, passthrough, Dolby Vision).
4. Which Moonfin version was tried, and what exactly felt slow.
5. Is a GPL-3 app acceptable, so Moonfin and Plezy code can be reused? Any plan to distribute?
6. Is forking Moonfin-Core or Wholphin and replacing the UI acceptable, or must it be a new codebase?
7. Languages the owner can read comfortably (Dart, Kotlin, TypeScript, C#).
8. Other users and their devices; is Apple TV or LG in scope?
9. Offline downloads on phones: needed?
10. Rewatch semantics: is "next up for rewatched series" enough, or are per-pass history and counters wanted (the only thing that justifies a plugin)?
11. Is installing third-party apps on both TVs for spike 0 acceptable?

Not verified by anyone: flutter-tizen performance on a real TV, a non-HLS transcode path on Tizen, PGS offset on Media3 1.12, Litefin's actual feel on Android TV, and a paid Apple account requirement beyond the 7-day free signing.