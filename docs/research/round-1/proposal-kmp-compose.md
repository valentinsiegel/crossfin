# Proposal: Kotlin Multiplatform + Compose Multiplatform

**Thesis.** This stack is the best fit for the primary target (Android TV) and covers Android phone/tablet, Windows and macOS with one UI. It has no Compose route to Tizen, so Samsung needs a second, thin UI. It is the right pick only if Android TV quality outweighs "one UI including Samsung".

## Architecture

| Module | Content | Reuse |
|---|---|---|
| `core:api` (common) | Jellyfin 12.x client | Official `jellyfin-sdk-kotlin` 1.9.4 works unchanged on Android **and** desktop JVM, so 4 of 7 targets (HIGH: JVM/Android only, https://github.com/jellyfin/jellyfin-sdk-kotlin). Its `jellyfin-api` commonMain depends only on kotlinx libraries, with OkHttp isolated in `jvmMain`, so adding iOS/JS targets with a Ktor engine is a bounded fork (MEDIUM, inferred from https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-api/build.gradle.kts). Fallback: OpenAPI Generator `multiplatform`, whose documented baseline is an old Ktor 1.6.7 (https://openapi-generator.tech/docs/generators/kotlin/). |
| `core:data` (common) | Cache-first repositories, WebSocket invalidation, row engine, track matcher, rewatch runs, `DisplayPreferences.CustomPrefs` sync | SQLDelight/Room-KMP, Coil 3 (MEDIUM, not re-verified) |
| `core:player` (common interface + actuals) | `PlayerEngine`: tracks, subtitle delay, speed, device profile | Android: Media3 + libass-android, mpv as SDR/ASS fallback. Desktop: libmpv. iOS: AVKit or MPVKit. Web: `<video>` + hls.js + libass-wasm. MediaMP already wraps ExoPlayer, mpv (JVM Windows/macOS/Linux), AVKit and HTMLVideoElement behind one commonMain API; Apache-2.0, v0.6.0 for CMP 1.13, 158 stars. It exposes no track or delay API, so use `player.impl` (HIGH, https://github.com/open-ani/mediamp). |
| `ui` (common) | Design tokens, focusable card/row/sheet, all screens, density classes | Compose foundation focus APIs (`focusRestorer`) are in common code. `tv-material` is Android-only, so build our own components. |
| `app-*` | Shells: androidApp (TV + mobile in one APK), desktopApp, iosApp, webApp | |
| `tizen/` | Separate web UI over AVPlay | See Tizen row |
| `plugin/` | C# thin controller, `net10.0`, targetAbi `12.0.0.0` | Later |

## Per-target plan

| Target | Route | Maturity |
|---|---|---|
| Android TV | Compose + Media3 1.12 + official SDK | **Best of all candidates** (HIGH). Wholphin ships this exact stack (https://github.com/damontecres/Wholphin). Hardware DV/HDR/passthrough without a bridge. |
| Android phone/tablet | Same APK, window size classes | Stable |
| Windows, macOS | Compose Desktop (JVM) + libmpv | UI stable. Video inside a Compose window is the unproven part (MEDIUM). |
| iOS | CMP iOS + AVKit/MPVKit | UI stable (https://kotlinlang.org/docs/multiplatform/supported-platforms.html). Needs the SDK fork. Do last. |
| Browser | Kotlin/Wasm, canvas-rendered | **Beta**, no stable announcement found. Needs Chrome 119+/Safari 18.2+ (https://kotlinlang.org/docs/wasm-faq.html). |
| Tizen | (a) Kotlin/JS export of `core:*` (Kotlin/JS is Stable) under a thin SolidTV or DOM `.wgt` on AVPlay; (b) Compose-Wasm `.wgt`, conceivable only on 2025+ sets (M120/M130) and untested (LOW); (c) defer | **No Compose path** (HIGH). A second UI codebase. |

## The 9 pain points

1. **Navigation:** one "cockpit" series screen in common Compose, using `/Shows/{id}/Episodes`, landing on the next unwatched episode.
2. **Wasted space:** density tokens (compact/comfortable/large) per window class.
3. **Customization:** typed settings schema, synced through `CustomPrefs`, with global/tv/mobile/desktop profiles.
4. **Speed:** local DB with stale-while-revalidate, Coil disk cache with tagged sized images, prefetch on focus, baseline profiles. The native Compose runtime is the fastest option on weak TV SoCs (MEDIUM).
5. **Custom rows:** rows are saved `/Items` queries stored as JSON in `CustomPrefs`. No plugin is needed; add one later only for aggregation.
6. **Rewatch:** `enableRewatching=true` on NextUp gives the baseline. Rewatch runs are client state; a thin plugin (or Playback Reporting) adds per-play history.
7. **Mixed shows/movies:** `includeItemTypes=Movie,Series`, playlists as ordered franchises, one title-page template.
8. **Track memory:** per-series store matched by language/flags rather than index. Wholphin's `SeriesTrackChoice` is the reference.
9. **Subtitle delay:** Media3 1.12 `timeOffsetUs` for sideloaded subtitles (rc01 2026-11-25, https://developer.android.com/jetpack/androidx/releases/media3); mpv `sub-delay` on desktop; AVPlay `setSubtitlePosition` on Tizen. Embedded PGS stays limited everywhere.

## Share of common code (estimate, LOW to MEDIUM)

- Android TV + phone + Windows + macOS: about 85-90% in commonMain (all UI and logic).
- Adding iOS and web: the same UI, about 80%.
- Tizen: 0% of the UI. About 30-40% of the logic if the Kotlin/JS export works; otherwise only the JSON schemas.

## Top 5 risks

1. **Tizen** requires a second UI, which breaks "exact same experience" unless the design tokens are mirrored by hand.
2. **Player layer** is expect/actual per platform, which is the engine work the owner wants to avoid. MediaMP is small, and track/delay/HDR logic remains ours.
3. **No precedent:** no production KMP/Compose TV media app was found on more than Android; the Jellyfin KMP clients are hobby-grade.
4. **SDK gap** on iOS/web/Tizen (fork or generate), plus Jellyfin 12/13 churn.
5. **Web is Beta** with a multi-megabyte canvas runtime. D-pad focus outside Android is ours to build. Gradle is slow for agents.

**Spike (1-2 weeks), aimed at risk 1 and touching risk 2.**
- Week 1: `core:api` + `core:data` compiled for Android, JVM and Kotlin/JS (`@JsExport`). One Compose home + series screen with D-pad on the real Android TV (Media3) and on Windows (mpv via MediaMP), with a live subtitle delay.
- Week 2: a minimal `.wgt` on the real Samsung TV consuming the JS bundle: login, two rows, AVPlay direct play, `setSubtitlePosition`. Measure bundle size, cold start and focus latency.
- Exit: if the Kotlin/JS core is too heavy or brittle on the TV's Chromium, Tizen becomes a standalone TypeScript app on `@jellyfin/sdk` and the true cost is known.
- Prerequisite: the Samsung TV's model year.

## Where this stack is weaker

- **vs Flutter:** Flutter has a Samsung-maintained Tizen embedder and three shipping all-platform Jellyfin clients (Moonfin-Core, Fladder, Plezy) to read; one UI really does reach TV, desktop, mobile and web. Its Tizen HLS needs a partner certificate, and its Android TV engines were hand-written anyway.
- **vs web-first:** native on Tizen and browser, official TypeScript SDK, fastest agent loop (Playwright).
- **vs React Native:** proven tvOS path (Streamyfin).
- **Desktop** is a JVM app (bundled runtime, larger installer, slower start); tvOS is unsupported by Compose.
- **Licensing:** Wholphin is the best reference but GPL-2.0 and Android-only. Copying from it makes the app GPL, and its `tv-material` UI does not port to commonMain.