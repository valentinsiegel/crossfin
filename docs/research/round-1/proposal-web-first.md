# Proposal: web-first TypeScript (one Solid app, thin native shells, native players)

## Why this stack deserves a hearing
- **It is the only stack where Tizen is a first-class target.** A `.wgt` over AVPlay is proven by Moonfin Smart-TV on 2017+ sets, with sideload OTA updates (HIGH, https://github.com/Moonfin-Client/Smart-TV). Flutter on Tizen needs a partner certificate for HLS and one TPK per Tizen version (HIGH, dossier fact-check).
- **One project already ships this shape.** Litefin delivers Tizen, webOS, Android TV/Fire TV and desktop from one JS codebase. Android TV is "Tauri v2 and Media3 ExoPlayer"; v2.10.0 (2026-11-20) has APK and four `.wgt` variants (HIGH, https://github.com/MoazSalem/Litefin/releases). It is young, has 547 stars and shows no iOS build.
- **The only official SDK that runs on every target is TypeScript.** `@jellyfin/sdk` 1.0.x targets server 12.x (HIGH, https://github.com/jellyfin/jellyfin-sdk-typescript).
- **Both web references are MPL-2.0**, so files can be reused without making the app GPL. The Flutter references are GPL-3.0.
- **Best fit for AI agents.** Browser hot reload plus Playwright screenshots, with no device needed for most UI work.

## Architecture
| Module | Content | Shared? |
|---|---|---|
| `core` (TS, no UI) | `@jellyfin/sdk`, query cache persisted to IndexedDB, WebSocket invalidation, row engine, rewatch engine, track matcher, settings schema, `DisplayPreferences` sync, DeviceProfile builder | 100% |
| `ui` (SolidJS, DOM) | Design tokens, density classes, own spatial-focus manager (D-pad, hover, touch), screens | ~90%; layouts vary by size class |
| `player` | One `PlayerBackend` interface (tracks, select, `setSubtitleDelay`, capabilities) | Interface shared, backends per platform |
| Shells | Tizen `.wgt`; Tauri v2 for Windows, macOS, Android; static site for browser | Per platform, thin |
| Plugin (C#, later) | One controller: play-event log, optional row aggregation | n/a |

Backends, all reusing existing engines:
- **Tizen:** AVPlay.
- **Android / Android TV:** Media3 through a small Kotlin plugin, video surface under a transparent WebView.
- **Browser:** `<video>` + hls.js + `@jellyfin/libass-wasm` + `libbitsub`, as jellyfin-web does.
- **Windows / macOS:** libmpv, following the official jellyfin-desktop pattern of web UI over libmpv.
- **iOS:** MPVKit or AVPlayer behind a Swift plugin.

Renderer choice: DOM first, as Litefin does. SolidTV's WebGL renderer (`@solidtv/solid` 1.8.1, Apache-2.0, https://github.com/solid-tv/solid) is the fallback for TVs. It would fork the view layer, because canvas primitives are not DOM.

## Per-target maturity
| Target | Plan | Maturity |
|---|---|---|
| Tizen | `.wgt` + AVPlay, built on the PC, real TV via sdb | High; best of any stack |
| Browser | Static build behind Traefik, LAN only | High; codec limits mean more transcodes |
| Android TV | Tauri v2 shell + Media3 plugin | Medium-low; one precedent (Litefin), performance unmeasured |
| Android phone/tablet | Same APK, touch layouts | Medium; will not feel fully native |
| Windows | Tauri + libmpv | Medium-low; `tauri-plugin-libmpv` 0.3.2 dates from 2025-11-24 and is Windows-tested only (https://docs.rs/crate/tauri-plugin-libmpv/0.3.2/source/README.md) |
| macOS | Tauri `.dmg` | Low; that plugin is "Not tested" on macOS |
| iOS | Tauri or Capacitor + Swift player plugin | Low; no Jellyfin precedent found |

## The nine pain points
All logic lives in `core`, so each is written once.

1. **Navigation:** series page with an inline episode list from `/Shows/{id}/Episodes`, landing on next unwatched.
2. **Wasted space:** density tokens (compact, comfortable, large) per size class; crew and ratings behind a disclosure.
3. **Customization:** typed settings schema synced through `DisplayPreferences.CustomPrefs`, with no plugin.
4. **Speed:** stale-while-revalidate from IndexedDB, sized and tagged images, blurhash, prefetch on focus, WebSocket invalidation.
5. **Custom rows:** JSON row definitions resolved client-side through `/Items` filters and stored in CustomPrefs. Complex rows are authored in the browser build.
6. **Rewatch:** `enableRewatching=true` on Next Up as the baseline, plus a client rewatch run (`startedAt` against `LastPlayedDate`). The plugin's event log comes later for true per-pass history.
7. **Mixed shows and movies:** one item template, multi-type `/Items` queries, playlists as ordered franchises.
8. **Track memory:** per-series store matched by language, flags and codec, never by index.
9. **Subtitle delay:**
   - mpv: one property.
   - AVPlay: `setSubtitlePosition`, for external subtitles downloaded locally.
   - Media3: `timeOffsetUs` in 1.12 (rc01 as of 2026-11-25), for sideloaded subtitles.
   - Web: shift the cues.
   - Embedded PGS on Samsung direct play cannot be shifted (HIGH).

## Common code
About 80% overall: `core` fully, `ui` about 90%, and five player backends plus shells making up the rest. If TVs need the WebGL renderer, this drops to roughly 60-65%. (LOW; my estimate.)

## Top five risks
1. **Android TV, the primary target.** WebView versions vary by device (reported, unverified), and D-pad latency and video-under-WebView compositing with HDR and passthrough are unmeasured.
2. **"No engine work" leaks.** There are five backends, and we own the Kotlin and Swift bridges.
3. **Desktop direct play.** The libmpv embedding is thinly maintained; Litefin uses a WASM/WebCodecs player instead.
4. **Apple targets.** WKWebView alone means no MKV, so heavy transcoding without a native plugin. There is no tvOS path.
5. **The focus engine is ours**, and old Tizen Chromium (M76-M94) limits CSS.

## Spike (1-2 weeks) to retire risk 1
- Build a Solid DOM home (10 virtualized rows of 30 cards) and a series page in a Tauri v2 Android shell, on the real Android TV.
- Add a Kotlin Media3 plugin playing HEVC HDR10/DV with TrueHD passthrough and an external SRT with live offset.
- Package the same bundle as a `.wgt` with AVPlay on the Samsung.
- Pass means focus-to-paint under 100 ms, no dropped frames while scrolling, cold start to content under 1.5 s, and HDR and passthrough intact.
- If it fails, retry with the SolidTV renderer. If that fails too, this stack loses Android TV and should only supply the Tizen and browser clients.

## Where this stack is weaker
- **Android TV feel** against Compose (Wholphin) or Flutter (Moonfin-Core, Plezy): no native focus system, plus a WebView dependency.
- **Phone and tablet polish:** scroll physics and gestures.
- **Apple platforms:** Flutter ships iOS, macOS and tvOS today; here they are the least proven.
- **Proof at scale:** the only whole-stack precedent is one small, young project, against three Flutter clients with 1.3k-4.4k stars.
- **Offline downloads** and background playback are harder in WebViews. (MEDIUM; not researched.)