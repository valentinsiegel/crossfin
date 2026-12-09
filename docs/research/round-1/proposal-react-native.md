# Proposal: React Native / Expo + react-native-tvos, with React Native Web for browser and Tizen

**Thesis.** This is the only candidate where the official Jellyfin SDK, the data layer and the UI components are all one language (TypeScript) on every target including Tizen. A shipping Jellyfin client (Streamyfin, MPL-2.0) already proves the native half. The web/Tizen half is unproven for Jellyfin and is the main risk.

## Architecture (monorepo)

| Package | Content | Shared? |
|---|---|---|
| `core` | `@jellyfin/sdk` 1.0.2 (official, server 12.x), TanStack Query with a persisted cache, settings schema, row definitions, track matching, rewatch runs, DeviceProfile builder | 100% |
| `ui` | Design tokens, focus-aware primitives (card, row, chip, sheet), screens, density and breakpoint logic; `.tv` / `.web` / `.tizen` file variants where needed | ~75% |
| `player` | One TS interface (load, tracks, `setSubtitleDelay`, segments); native backends per platform | Interface only |
| `apps/native` | Expo; `EXPO_TV=1` prebuild switches between phone and TV builds | Shell |
| `apps/web` | React Native Web build: browser, Tizen `.wgt`, desktop shell | Shell |

Reused engines, so no engine is written from scratch:
- **Android / Android TV:** Media3, plus mpv as an SDR/ASS fallback. Streamyfin ships local modules `exoplayer-player` and `mpv-player`; MPL-2.0 is file-level copyleft, so they can be lifted. HIGH. https://github.com/streamyfin/streamyfin/tree/develop/modules
- **iOS / tvOS:** MPVKit module, same source.
- **Browser:** `<video>` + hls.js + `@jellyfin/libass-wasm` + `libbitsub`.
- **Tizen:** an AVPlay wrapper; Moonfin Smart-TV's `src/platform/tizen` (MPL-2.0) is the reference.
- **Focus:** the native focus engine via react-native-tvos (`TVFocusGuideView`) on Android TV and tvOS. On web and Tizen, `react-tv-space-navigation` (MIT, 322 stars, targets Android TV, tvOS and web-based TVs). MEDIUM. https://github.com/bamlab/react-tv-space-navigation

Streamyfin's current stack confirms the base is live: expo 58.0.23, `react-native-tvos@0.88.1-0`, `@jellyfin/sdk` 1.0.2, TanStack Query 5, MMKV 4, FlashList 2, and no react-native-web. HIGH. https://raw.githubusercontent.com/streamyfin/streamyfin/develop/package.json

## Per-target plan and maturity

| Target | Route | Maturity |
|---|---|---|
| Android TV | Expo + react-native-tvos + Media3 module | Good. Streamyfin ships it, but its native player is opt-in there (dossier). |
| Android phone/tablet | Same project, phone prebuild | Strong. |
| iOS / tvOS | Same project + MPVKit | Strong; Streamyfin is on the App Store. Apple TV dev client is limited. https://docs.expo.dev/guides/building-for-tv/ |
| Browser | React Native Web | Medium. Codec limits are those of the browser. |
| Tizen | React Native Web `.wgt` + AVPlay | Unproven for Jellyfin. Amazon's multi-TV sample only calls its web build "useful for" webOS and Tizen. LOW-MEDIUM. https://github.com/AmazonAppDev/react-native-multi-tv-app-sample |
| Windows | Web build in a Tauri/Electron shell | Weak. react-native-windows is a separate fork, so it is not used. |
| macOS | Same shell | Weak. react-native-macos trails core (0.83.1). |

## The nine pain points

1. **Navigation:** one series screen with a persistent episode list from `/Shows/{id}/Episodes`, landing on the next unwatched episode. Pure UI.
2. **Density:** density tokens (compact / comfortable / large) per form factor; crew and ratings behind a disclosure.
3. **Customization:** a typed settings schema in `core`, synced through `DisplayPreferences.CustomPrefs` (no plugin needed).
4. **Speed:** persisted query cache painted first, revalidated on WebSocket `UserDataChanged`; `expo-image` disk cache, blurhash, FlashList, prefetch on focus.
5. **Custom rows:** JSON row definitions resolved client-side through `/Items` filters, stored in CustomPrefs. A plugin is only needed later to aggregate rows in one call.
6. **Rewatch:** `enableRewatching=true` on `/Shows/NextUp` as the baseline; "rewatch runs" as client state. A thin plugin (one controller hooking `PlaybackStopped`) only for per-pass history.
7. **Mixed shows/movies:** `includeItemTypes=Movie,Series`, playlists as ordered franchises, one title-page template.
8. **Track memory:** per-series store matched by language, flags and codec, not by index. Pure TS, identical everywhere.
9. **Subtitle delay:** mpv `sub-delay`; Media3 1.12 `timeOffsetUs` for subtitles fetched as external streams; AVPlay `setSubtitlePosition` for downloaded external files; cue shifting on web. Embedded PGS in direct play on Samsung cannot be delayed.

## Share of common code

About 70-80% across Android TV, phone, iOS and tvOS, and about 60-70% once Tizen, browser and desktop are included. MEDIUM: this is my estimate, consistent with vendor figures of 70-85% (Amazon, https://developer.amazon.com/apps-and-games/blogs/2026/05/sharing-your-vega-app-across-platforms) and 60-80% (Callstack, https://www.callstack.com/blog/cross-platform-tv-apps-with-react-native-for-tvos-android-tv-and-tizen). `core` is 100% shared even if a target ends up with a different renderer.

## Top 5 risks

1. **Tizen through React Native Web.** DOM rendering on Chromium M76-M94 sets with 0.5-1.5 GB of memory; Moonfin chose a WebGL canvas there. Callstack shipped a Samsung app from a shared RN codebase but does not disclose how. No Jellyfin precedent found.
2. **The player is still engine work.** `react-native-video` v7 lists TV support as "in review" and track control as "in development", so it is not usable here. HIGH. https://github.com/TheWidlarzGroup/react-native-video The plan depends on adopting Streamyfin's native modules and writing AVPlay and web backends: four backends to keep honest in the DeviceProfile.
3. **Fork friction.** Expo's docs pair SDK 56 with tvos 0.85 and require manual upgrades; TV and phone are separate prebuilds, not one APK as Moonfin has; Windows and macOS are separate forks.
4. **Two focus systems** (native engine vs JS LRUD on web). `react-tv-space-navigation` states that virtualizing many rows "does not work well for now" and that React 19 with Expo is in progress.
5. **Weak-SoC performance on Android TV.** No benchmark found for long virtualized rows on the JS thread.

**Spike (1-2 weeks) for risk 1.** Build one home screen (20 rows of 30 cards), the series/episode screen and a player from the shared `ui` package, then:
- package it as a `.wgt` on the real Samsung TV with AVPlay direct play of an HEVC file, an external SRT and `setSubtitlePosition`;
- build the same components with `EXPO_TV=1` on the real Android TV using Streamyfin's ExoPlayer module;
- measure focus-to-paint (target under 100 ms) and dropped frames while scrolling.

If Tizen fails, Tizen gets a sibling SolidTV/Lightning UI on top of the same `core`, or is dropped; the native targets are unaffected.

## Where this stack is genuinely weaker

- **Versus Flutter:** three full Jellyfin references (Moonfin-Core, Plezy, Fladder) against one; real native Windows and macOS apps with libmpv; one APK for TV and phone; pixel-identical rendering. Flutter also has a Samsung-maintained Tizen embedder, though with the HLS partner-certificate limit.
- **Versus Compose for TV:** Wholphin's stack (tv-material, Media3 called directly) is the best Android TV experience and already has rewatch, delay and per-series tracks.
- **Versus a pure web / Lightning UI:** that route is proven on Tizen back to 2017 sets and can self-update without re-signing.
- **Desktop** is the weakest target here: a web shell without libmpv means browser-level direct play.

Not verified: the user's Samsung model year, React Native Web behaviour on real Tizen hardware, and whether Streamyfin's modules can be extracted cleanly.