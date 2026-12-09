## Cross-platform UI frameworks for a TV-first Jellyfin client (as of 2026-12-09)

**Method note:** Findings come from WebSearch/WebFetch. Several GitHub pages showed no release dates, and GitHub API/page fetches sometimes failed. Anything not directly verified is marked LOW or "not found".

### Key finding
Moonfin, one of the clients you were unhappy with, has moved to Flutter. The Moonfin-Client org's **Moonfin-Core** is Dart/Flutter. It lists Android phone, Android TV/Google TV, Fire TV, iOS, tvOS, macOS, Windows, Linux and PWA web as "full support" from one codebase. It requires Flutter 3.47 or newer, has 1.3k stars and 85 open issues, and the org was updated 2026-12-09 (HIGH, https://github.com/Moonfin-Client/Moonfin-Core). Its Tizen/webOS/Xbox client is a separate JavaScript repo (React/Enact/Sandstone) (HIGH, https://github.com/Moonfin-Client). So even the framework closest to your goal needs a second codebase for Tizen. Moonfin also ships a C# server plugin as its companion (HIGH, same org page). Its player engine is not named on the README ("Playback and Codecs" wiki exists; not read).

Other Jellyfin clients:
- **Streamyfin:** Expo/React Native, 5.4k stars, mobile and TV (Apple TV and Android TV topics, TV setup doc) (HIGH, https://github.com/streamyfin/streamyfin).
- **Jellyflix:** Flutter, 467 stars, iOS, Android, macOS, Windows, Linux and a demo-only web build with no playback. No TV mentioned (HIGH, https://github.com/jellyflix-app/jellyflix).
- **Official Android TV app:** native Kotlin/Gradle, v0.19.9 on F-Droid 2026-05-11 (HIGH, https://f-droid.org/en/packages/org.jellyfin.androidtv/).
- **Jellyfin Kotlin SDK:** supports Android and JVM targets (MEDIUM, https://relatedrepos.com/gh/jellyfin/jellyfin-sdk-kotlin).
- **Compose-based Jellyfin clients:** Void and JellyPlay (Android/TV, Compose, ExoPlayer/libmpv/LibVLC). Both are small and I did not verify their maturity (LOW).
- **KMP/Compose Jellyfin clients:** only small hobby projects found (Yama, Styx 2, both music-oriented or iOS-incomplete) (LOW).
- **No production TV media app** on Compose Multiplatform found.

### (a) Flutter
- **Version:** docs reflect Flutter 3.50 (updated 2026-11-20). 3.41 shipped Feb 2026 and 3.44 about May 2026. Impeller is the default on Android API 29+ (HIGH for docs.flutter.dev/release/archive; MEDIUM for the dates, which come from third-party blogs).
- **Reach:**
  - Android TV, Android phone/tablet, Windows, web, macOS and iOS are covered by one engine. Moonfin-Core is the proof (HIGH).
  - tvOS is covered through the Moonfin codebase (MEDIUM).
  - Tizen: only via the community flutter-tizen embedder, which I did not verify. It is not a web target, and Moonfin chose JavaScript for Tizen (LOW).
  - Android TV is not an officially documented Flutter target (not found).
- **D-pad/focus:**
  - Core directional traversal is geometric and unreliable for TV. A July 2026 conference session advises custom focus grouping with FocusManager (MEDIUM, https://www.wearedevelopers.com/videos/2087-no-touch-no-gestures-can-you-still-build-a-great-ux?t=616).
  - Fixes are third-party: the `dpad` package (3.3.0, focus regions with memory, MIT) (HIGH, https://pub.dev/documentation/dpad/latest/), and `tv_textfield` for focus lost after the keyboard closes (flutter#147772) (HIGH, https://pub.dev/packages/tv_textfield).
- **Weak-SoC performance:**
  - No official TV benchmark found.
  - One report describes Impeller rendering corruption on a Shield TV Pro that worked on Chromecast with Google TV (LOW, https://forums.developer.nvidia.com/t/flutter-app-4k-rendering-on-nvidia-shield/312695).
  - Impeller can be disabled via an AndroidManifest flag (HIGH, https://docs.flutter.dev/perf/impeller).
- **Adaptive layout:** strong in-framework (LayoutBuilder, MediaQuery, breakpoints). Same widgets everywhere, which fits "same experience, adapted layouts."
- **Video:**
  - media_kit (libmpv): Android, iOS, macOS, Windows and Linux. Web support is "extremely limited". Android TV is not mentioned in its README (HIGH, https://github.com/media-kit/media-kit).
  - video_player (ExoPlayer/AVPlayer) also exists.
  - Moonfin documents an mpv.conf and per-platform backends (MEDIUM).
- **Dev loop:** stateful hot reload, the best of the four. flutter_test golden tests run headless on all platforms.
- **AI agents:** Dart is well-represented in training data and the tooling is cohesive. Pub.dev TV packages are small and fast-moving, so check each one by hand.

### (b) Kotlin Multiplatform + Compose Multiplatform
- **Version:** CMP 1.10.0 was released Jan 2026 (HIGH, https://blog.jetbrains.com/kotlin/2026/01/compose-multiplatform-1-10-0/). The 1.13.0 docs page is dated 2026-12-01, with a beta01 tag linked, so it is probably not yet stable (MEDIUM, https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html).
- **Maturity:**
  - Android, iOS (stable since 1.8, May 2025) and desktop JVM are Stable.
  - Web (Kotlin/Wasm) is Beta since 1.9.0 (Sept 2025). I found no 2026 stable announcement (HIGH, https://kotlinlang.org/docs/multiplatform/supported-platforms.html; the table is dated 2025-09-10).
  - Wasm payload is large: skiko.wasm is 7.4 MB in 1.13.
  - macOS and Windows come via desktop JVM.
  - Tizen: no path.
- **TV:**
  - `androidx.tv:tv-material` 1.1.0 and `tv-foundation` 1.0.0 went stable 2026-05-06 (HIGH, https://developer.android.com/jetpack/androidx/releases/tv).
  - These are Android-only. tv-foundation's lazy layouts were deprecated, and focus-restore and carousel bugs were fixed over time.
  - Standard Compose focus, with `focusRestorer`, is available in common code.
  - Nothing TV-specific on the iOS or desktop targets (the 1.13 notes mention no TV or focus changes).
- **Weak-SoC performance:** best of the four on Android TV, because it uses the native Compose runtime plus Media3. Compose-on-TV tuning guidance exists (baseline profiles) (MEDIUM).
- **Adaptive layout:** window size classes and adaptive libraries, mostly Android-first.
- **Video:**
  - Android: Media3/ExoPlayer or libmpv.
  - iOS: AVPlayer via interop.
  - Desktop: VLCJ or libmpv via JNI.
  - Web: HTML video.
  - There is no single common player API, so you write expect/actual wrappers.
- **Dev loop:**
  - Compose Hot Reload is bundled from 1.10 for desktop targets (HIGH, https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html).
  - The page says 1.12 adds an MCP server to it, which suits agents (MEDIUM, same page).
  - Android Studio previews also work.
  - Android's Compose screenshot testing covers Android only (HIGH, https://developer.android.com/studio/preview/compose-screenshot-testing). Roborazzi/Paparazzi for CMP: not verified.
  - Gradle and Kotlin build times are slow.
- **AI agents:** Kotlin and Compose are well-covered. KMP-specific API churn and the Gradle/iOS toolchain are harder for agents.
- **Tizen:** unreachable, so a separate web client would be needed.

### (c) React Native
- **Versions:**
  - RN 0.88 was posted 2026-10-19, with 0.89 due about 2026-12-07 (HIGH, https://reactnative.dev/blog/2026/10/19/react-native-0.88).
  - react-native-tvos tracks core releases. The New Architecture has been mandatory since 0.82 (HIGH, https://github.com/react-native-tvos/react-native-tvos/).
  - Expo SDK 56 pairs with react-native-tvos 0.85, and SDK 55 with 0.83 (HIGH, https://docs.expo.dev/guides/building-for-tv/).
- **Reach:**
  - Android TV (API 24+), Apple TV (tvOS 15.1+), iOS and Android from one project.
  - react-native-windows 0.85 is New-Architecture-only and needs Visual Studio 2026 (HIGH, https://devblogs.microsoft.com/react-native/react-native-windows-v0-85-is-here/).
  - react-native-macos: not found.
  - Web via react-native-web (not verified).
  - Tizen: no official path. react-native-tvos and react-native-windows are separate forks, so core cannot be shared in one project.
- **Focus:**
  - Native focus engine (tvOS) plus Android focus.
  - `TVFocusGuideView`, `nextFocus*`, FlatList focus trapping and snap alignment are built in.
  - Android-only scroll animation timing (HIGH, same repo page).
  - Best of the four for TV focus out of the box.
- **Performance:** Hermes plus Fabric. No weak-SoC benchmark found (LOW).
- **Video:** Expo `expo-video` is listed as supported on TV. react-native-video and mpv wrappers were not verified.
- **Dev loop:** Fast Refresh. Expo DevClient works on Android TV; on Apple TV, EAS-dependent features are missing.
- **AI agents:** the largest ecosystem of the four. Testing uses Jest/RNTL, and screenshot testing needs Detox/Maestro or similar. TV-fork version pinning is a friction point.

### (d) Pure web (React/Solid/Svelte, LightningJS, Capacitor, Tauri, Electron)
- **Reach:**
  - Browser: native.
  - Tizen: native (jellyfin-tizen and Moonfin Smart-TV are web apps).
  - Windows/macOS: Electron or Tauri.
  - Android/iOS: Capacitor, or Tauri 2 mobile.
  - Android TV: Capacitor WebView. A Lightning 3 + SolidJS sample app uses this route (LOW, https://awesome.ecosyste.ms/projects/github.com%2Fgabrielmaialva33%2Fstreamix-tv).
- **Android TV WebView risk:** engine version varies wildly. Two TVs on the same Android 12 shipped Chromium 66 and 102 (MEDIUM, https://better-xcloud.github.io/guide/android-webview-tweaks). Some TCL TVs failed in one guide (LOW).
- **LightningJS:** Lightning 3 and Blits exist, a WebGL renderer for weak TV hardware (MEDIUM, https://github.com/rdkcentral/Lightning). The lightning-tv GitHub org showed no updates after late 2024 (LOW).
- **Focus:** you build a spatial navigation layer yourself. Chromium spatial-nav exists but is not reliable on TV.
- **Tauri:**
  - Tauri 2 supports Android and iOS (HIGH, https://v2.tauri.app/blog/tauri-2-0-0-beta/).
  - The community libmpv plugin 0.3.2 (2025-11-24) is Windows-tested only. macOS is untested and Linux is experimental (HIGH, https://docs.rs/crate/tauri-plugin-libmpv/0.3.2/source/README.md).
  - Tauri mobile is not a TV target.
- **Video:** HTML5 video, hls.js, shaka. Subtitle delay is easy. Codec and HDR/DTS support varies per device, so it is the weakest for direct play. Native mpv or ExoPlayer give more control.
- **Dev loop:** fastest in the browser. Playwright gives screenshot tests on every platform.
- **AI agents:** best of the four, since it is the largest corpus and the easiest to test headlessly.
- **Production TV apps:** Tizen/webOS apps (Moonfin Smart-TV, jellyfin-tizen); Lightning is widely used in set-top boxes.

### Comparison table

| | Flutter | KMP + Compose MP | React Native | Pure web |
|---|---|---|---|---|
| Android TV | Works in practice (Moonfin); not officially documented | Best (tv-material stable) | Good (react-native-tvos) | WebView lottery |
| Android phone/tablet | Strong | Strong | Strong | Capacitor, OK |
| Windows | Stable | Desktop JVM, stable | react-native-windows 0.85 (separate fork) | Electron/Tauri |
| Web | Weak for video | Wasm Beta | react-native-web (LOW) | Native |
| macOS | Stable | Desktop JVM | Not found | Electron/Tauri |
| iOS | Stable | Stable | Stable | Capacitor |
| Tizen | Community only (LOW) | None | None | Native |
| D-pad/focus | Poor by default; packages | Good on Android only | Best built-in | DIY |
| Weak-SoC perf | Unproven | Best on Android | Unproven | Risky, varies per WebView |
| Player | media_kit/ExoPlayer | Per-platform wrappers | expo-video etc. | HTML5 only |
| Dev loop | Best | Slowest | Fast | Fastest |
| AI-agent fit | Good | Medium | Very good | Best |
| Shipping TV example | Moonfin-Core | Official app is native Kotlin (not KMP) | Streamyfin | Moonfin Smart-TV, jellyfin-tizen |

### Top 2 risks per framework
- **Flutter:**
  1. Android TV focus and text input rely on third-party packages (dpad, tv_textfield) plus Flutter issues like #147772.
  2. Impeller and rendering on low-end TV GPUs is unproven, and there is no official TV support.
- **KMP + Compose MP:**
  1. The Tizen and web gap: the web target is still Beta, and Tizen is unreachable.
  2. TV focus support exists only on Android. iOS, desktop and tvOS need their own focus logic, and the player must be wrapped per platform.
- **React Native:**
  1. Forked ecosystems (tvos vs windows vs macos) cannot share one project, and react-native-macos is unverified.
  2. TV-fork version lag and Apple TV limitations on tooling.
- **Pure web:**
  1. Android TV WebView fragmentation, with D-pad latency and a DIY focus engine.
  2. Weak direct-play and codec control compared with native engines.

### Bottom line
Flutter looks like the only option where one UI codebase has already reached Android TV, tvOS, desktop, mobile and PWA (Moonfin-Core). Tizen would still be a separate web client. This is a lead for the user's decision, not a verdict.

---
# Fact-check

## Fact-check of "frameworks" report (checked 2026-12-09)

### 1. Corrections

- **Tizen via Flutter is not "community only (LOW)".** flutter-tizen is "sponsored and maintained by Samsung Research", tracks current Flutter (release `3.50.1-tizen.1.0.1`, 2026-12-01), targets Smart TV Tizen 6.0+, and Samsung documents store publishing. This weakens "Tizen needs a second codebase". HIGH. https://github.com/flutter-tizen/flutter-tizen · https://developer.samsung.com/smarttv/develop/native/flutter.html
  - Caveats: Flutter apps must use the 2026 TV SDK. There is no libmpv; video goes through `video_player_avplay`/`video_player_tizen`, which have no TV-emulator support, seek to keyframes only, and pass only `Cookie`/`User-Agent` headers. Subtitle and audio track APIs are not documented. HIGH. https://github.com/flutter-tizen/plugins/tree/master/packages/video_player_avplay
- **"One engine covers everything, Moonfin-Core is the proof" is overstated.** HIGH. https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/HEAD/pubspec.yaml
  - Its pubspec pins media_kit 1.2.6 with forked `media_kit_video` and forked Android/Windows libmpv builds.
  - Apple platforms use a separate "AetherEngine".
  - tvOS needs the third-party `flutter-tvos` toolchain and `*_tvos` plugin forks.
- **react-native-macos exists** (report: "not found"). microsoft/react-native-macos 0.83.1 was released 2026-12-05; it trails core by several versions. HIGH. https://github.com/microsoft/react-native-macos
- **Lightning/Solid is active** (report: "no updates after late 2024"). `lightning-tv/solid` is archived because it moved to `solid-tv/solid`. `@solidtv/solid` 1.8.1 and `@lightningjs/blits` 2.18.0 were both published 2026-12-07. HIGH. https://github.com/solid-tv/solid · https://registry.npmjs.org/@lightningjs/blits
- **Official Android TV app is at v0.20.2** (2026-12-07), not 0.19.9. HIGH. https://github.com/jellyfin/jellyfin-androidtv/releases
- **React Native 0.89 shipped 2026-12-09** (report: "due"). HIGH. https://reactnative.dev/blog
- **Streamyfin's player is mpv, not expo-video.** Its README says it uses MPV "on all platforms, powered by MPVKit". It also has a companion Jellyfin plugin. v0.55.2 (2026-10-16) ships TV builds; the rewritten player is opt-in on Android/Android TV. HIGH. https://github.com/streamyfin/streamyfin
- **Compose Multiplatform stable is 1.12.x** (1.12.0 in August 2026, docs at 1.12.2), not 1.10. 1.13 is beta01. MEDIUM. https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html
- **Impeller is also the default on Windows, macOS and Linux since Flutter 3.47**, and that opt-out is slated for removal. HIGH. https://docs.flutter.dev/perf/impeller

### 2. Confirmed

- Moonfin-Core: Dart, Flutter ≥ 3.47, 1,329 stars, v3.1.1 (2026-11-19); Tizen/webOS is a separate JS repo; C# plugin. https://github.com/Moonfin-Client
- Flutter stable dates: 3.41.0 on 2026-02-11, 3.44.0 on 05-18, 3.47.0 on 08-12, 3.50.0 on 11-11; latest is 3.50.2 (12-04). https://storage.googleapis.com/flutter_infra_release/releases/releases_windows.json
- tv-material 1.1.0 and tv-foundation 1.0.0 stable on 2026-05-06. https://developer.android.com/jetpack/androidx/releases/tv
- Compose Multiplatform web is Beta in a table dated 2025-09-10. https://kotlinlang.org/docs/multiplatform/supported-platforms.html
- Compose Hot Reload MCP server (labelled experimental). Same 1.12 notes.
- Expo SDK 56 pairs with react-native-tvos 0.85; `Video` is supported on TV; the Apple TV dev client is limited. https://docs.expo.dev/guides/building-for-tv/
- react-native-windows 0.85 (2026-10-21) needs Visual Studio 2026; legacy architecture removed. https://devblogs.microsoft.com/react-native/react-native-windows-v0-85-is-here/
- media_kit on web is "extremely limited" (HTML video, no libmpv). https://pub.dev/packages/media_kit
- Jellyfin Kotlin SDK v1.9.4 (2026-10-26) is JVM + Android only; `jellyfin-api` declares only a `jvm` target, so iOS/Wasm cannot use it as-is. https://github.com/jellyfin/jellyfin-sdk-kotlin
- `dpad` 3.3.0, MIT. It has only 23 likes and about 5.9k downloads. https://pub.dev/packages/dpad

### 3. Unverifiable

- JetBrains blog posts for 1.10/1.12 (HTTP 403).
- Whether Compose web went stable after the 2025 table.
- The skiko.wasm 7.4 MB figure.
- The Shield Impeller corruption report.
- The WebView Chromium 66/102 claim.
- The conference-talk advice.
- tauri-plugin-libmpv status.
- Jellyflix, Void and JellyPlay details.
- No official Flutter Android TV docs page was found, which matches the report.

### 4. Missed

- **Fladder.** A Flutter Jellyfin client with 2,775 stars, v0.12.1 (2026-11-20). It covers Android + TV, web/Docker, Windows, macOS, Linux and iOS, and is a plausible candidate for the "impressive multiplatform port". It uses vendored media_kit forks plus `fvp`/`video_player` and an ExoPlayer "native player" on Android. HIGH. https://github.com/DonutWare/Fladder
- **Wholphin's stack.** It is Compose for TV (tv-material/tv-foundation) + Media3 1.11.1 + mpv + jellyfin-sdk 1.9.4, with 3,491 stars and v1.1.2 (2026-11-20). Its README advertises add/remove/re-order home rows. It is the real shipping reference for the Compose-TV path. HIGH. https://github.com/damontecres/Wholphin
- **media_kit maintenance risk.** pub.dev 1.2.6 was published about 12 months ago, and both Moonfin and Fladder carry forks. Budget for fork upkeep on the "no engine work" goal. MEDIUM.
- **LG "Flutter for webOS TV" SDK** (webOS TV 26 Re:New and later). Flutter now has vendor-backed paths on both major non-Android TV platforms. MEDIUM. https://webostv.developer.lge.com/news/flutter-for-webos-tv-is-now-available-for-developers
- **Neither Moonfin nor Fladder depends on `dpad` or `tv_textfield`.** Moonfin uses its own `GamepadNavigationScope`. Expect to own the focus layer. MEDIUM (pubspec grep only).

**Net effect:** Flutter is stronger on Tizen than the report says (Samsung-maintained embedder) and weaker on "reuse the engine" (the player differs per platform, and media_kit is run from forks).