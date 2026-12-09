## Compose Multiplatform / KMP state, Dec 2026 (for cross-fin)

Several answers below are inferred from fetched pages, not stated outright. Items I could not verify are listed under "Not found / unverified".

### 1. Versions and target stability
- **CMP 1.13.0 is latest, released 1 Dec 2026** (HIGH). It is built on Kotlin 2.4.20, with minimum 2.4.0 for Native and 2.4.20 for JS/Wasm. Source: https://github.com/JetBrains/compose-multiplatform/releases
- Release path in 2026:
  - 1.10 in Jan (Navigation 3 alpha on non-Android targets, Hot Reload stable): https://blog.jetbrains.com/kotlin/2026/01/compose-multiplatform-1-10-0/
  - 1.11 in May: https://blog.jetbrains.com/kotlin/2026/05/compose-multiplatform-1-11-0
  - 1.12 in Aug: https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html
  - 1.13 on 1 Dec: https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html
- Kotlin 2.4.0 shipped June 2026 (https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/). Kotlin 2.4.20 shipped 7 Sep 2026 (https://blog.jetbrains.com/kotlin/2026/09/kotlin-2-4-20-released/) (MEDIUM, from search snippets).
- Jetpack Compose is 1.13.0. Material3 is 1.13.0 (based on M3 1.5.0). Material3 Adaptive is only **1.4.0-alpha01**. Navigation is 2.10.0, Navigation3 is 1.2.0, Lifecycle is 2.11.0.
- **Stability**:
  - Android, iOS and desktop (JVM) are **Stable** (HIGH): https://kotlinlang.org/docs/multiplatform/supported-platforms.html. That page was last updated Sep 2025.
  - **Web on Kotlin/Wasm is Beta**, since 1.9.0 in Sep 2025 (MEDIUM-HIGH). The Kotlin FAQ still says Beta, and the Kotlin roadmap (last modified Aug 2026) lists "Promote Kotlin/Wasm to Stable" as new and in focus, with no date. Nothing I found says web went Stable in 2026. Sources: https://kotlinlang.org/docs/multiplatform/faq.html and https://kotlinlang.org/docs/roadmap.html
  - 2026 web changes: scroll and touch rework (1.11), automatic Noto font fallback (1.12), and stabilised `ComposeViewport`, `ComposeViewportConfiguration` and preload APIs (1.13).
  - 1.13 also adds WebGL interop (experimental), browser window insets, and a smaller `skiko.wasm` (8.6 MB to 7.4 MB).
  - Kotlin/JS Compose target: no Compose-on-JS stability is stated anywhere. Kotlin/JS itself is Stable for core KMP. The 2025 roadmap mentioned a JS fallback for browsers without Wasm.
- **tvOS and watchOS are Beta in core KMP, and JetBrains publishes no CMP tvOS artifacts.**
- **iOS in 2026**:
  - Native text input is opt-in and experimental (1.11), and making it the default is on the roadmap.
  - Concurrent rendering is on by default.
  - Minimum is iOS 14.
  - Lazy-list scrolling improved in 1.12.
  - `ComposeUIView` is stable in 1.13.
  - Safari-on-iOS 27 fixes landed in 1.12.2 and 1.13 betas.

### 2. Desktop (JVM only)
- Desktop is JVM only. Minimum is Windows 10 (x64/arm64), macOS 13 arm64, Ubuntu 20.04. Source: https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html
- **Startup**: 1.13 adds AppCDS/AOT via an `aot {}` block. JetBrains' own benchmark on an M1 Ultra shows cold start dropping from 2017 ms to 424 ms. It recommends JBR 25. Packaging also strips non-target binaries and JRE fonts (`stripJreFonts`). Source: https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html (HIGH, vendor benchmark).
- **Packaging**:
  - The Gradle plugin uses jpackage (Msi, Exe, Dmg, Deb, Rpm). It cannot cross-build, so you need a CI runner per OS. Source: https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html
  - Conveyor (Hydraulic) can build, sign and notarize for all OSes from any OS, and adds auto-update. It is free for open source and licensed otherwise (MEDIUM, older sources; I did not confirm 2026 pricing).
  - Installer sizes: not found.
- **Hot reload**: Compose Hot Reload is stable and on by default for desktop since 1.10. In 1.13 it is bundled at 1.3.0 with error recovery. **1.12 added an experimental MCP server for AI agents** that can trigger reloads, take screenshots, inspect the semantic tree, simulate clicks and read logs. Source: https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html (HIGH). It is useful for an agent UI loop.
- Windows and macOS rendering quality: no hard data found. 1.13 adds synchronous live-resize flags for Metal and DirectX.

### 3. Focus and D-pad in common code
- **There is no official multiplatform TV component library.**
  - `androidx.tv:tv-material` is stable 1.1.0 (6 May 2026) and `tv-foundation` is 1.0.0. They are distributed through Google Maven with `build.gradle` Android-style coordinates. Their 1.1.0 notes mention keeping platform types out of a "commonMain" sourceset, which hints at internal KMP structure. I found no statement that they ship non-Android targets. Source: https://developer.android.com/jetpack/androidx/releases/tv (MEDIUM: treat as Android-only until you check the artifact's `.module` file).
  - Practical consequence: a common TV UI means building your own focus-aware card, row and carousel components on `foundation` plus the focus APIs.
- The core focus APIs (`FocusRequester`, `focusGroup`, `focusRestorer`, `onKeyEvent`) live in compose-ui, which is multiplatform. `focusRestorer` has been stable since compose-ui 1.8. Docs: https://developer.android.com/develop/ui/compose/touch-input/focus. The CMP-specific behaviour of these APIs on iOS, desktop and web is not documented anywhere I could find (LOW). Test it early.
- Keyboard note from 1.11: `Key.Home` is deprecated in favour of `Key.MoveHome` or `Key.SystemHome`.
- **Community library `RokuFocus`** (`io.github.souravnoobcoder:roku-focus-list` 2.5.1, Apache-2.0) gives a fixed-highlight D-pad model. Source: https://klibs.io/project/souravnoobcoder/roku-focus-list
  - Verified: Android TV and Fire TV (minSdk 23), desktop, tvOS (with a settings plugin).
  - It also claims wasmJs and Samsung Tizen 9+ support, but only "compiles".
  - Single maintainer, small project (LOW-MEDIUM).
- Media3's Compose Player is D-pad aware. Wrapping `PlayerView` in `AndroidView` needs manual focus and key forwarding. Source: https://developer.android.com/media/media3/ui/androidtv

### 4. Adaptive layout and navigation
- Material3 Adaptive is multiplatform but still alpha (1.4.0-alpha01; 1.3.0 in 1.12.2). Source: whats-new-compose-113 and whats-new-compose-112.
- **Navigation 3** (1.2.0 in CMP 1.13) is multiplatform. "Stabilize Navigation3" for iOS is marked completed on the Kotlin roadmap. The Nav3 beta shipped without browser history or address-bar support. Navigation Compose 2.10.0 and Lifecycle/ViewModel are also multiplatform. Source: https://kotlinlang.org/docs/multiplatform/compose-multiplatform-and-jetpack-compose.html
- Decompose and Voyager: not researched.

### 5. Data layer
- **Room 3.0** (Mar 2026) is KMP-first, adds JS/Wasm, and is coroutine-only. Room 2.x is in maintenance mode. Source: https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html (MEDIUM, snippet; the room3 3.0.1 version was seen in a Korean-language docs page). Community consensus says SQLDelight is the longer-proven option.
- **Coil 3** is KMP (Android, JVM, iOS, macOS, JS, Wasm). 1.11 notes require Coil 3.4.0 on web. Coil's Ktor network module needs platform Ktor engines. Source: https://coil-kt.github.io/coil/upgrading_to_coil3 and whats-new-compose-111. BlurHash support was not verified.
- **Not found / unverified**: current versions for Ktor client, kotlinx.serialization, DataStore, Paging, Koin and Metro. Do not assume anything about them without checking.
- Jellyfin SDK: you have `jellyfin-sdk-kotlin`, which is JVM and Android only (per your context). A common-code client therefore likely means hand-written Ktor calls, or a generated OpenAPI client.

### 6. Testing and agent loop
- **Compose UI test v2** (`ComposeUiTest`, 1.11) works on non-Android targets, with a `StandardTestDispatcher` default. `runComposeUiTest`, `runSkikoComposeUiTest` and `runDesktopComposeUiTest` are deprecated in favour of v2. Source: https://kotlinlang.org/docs/multiplatform/whats-new-compose-111.html (HIGH).
- **Roborazzi** supports CMP desktop and iOS, but its own page still labels desktop support experimental. Source: https://takahirom.github.io/roborazzi/compose-multiplatform.html (MEDIUM). Paparazzi is Android/JVM only. **Google's Compose Preview Screenshot Testing is Android-only and does not support KMP non-Android targets.** Source: https://developer.android.com/studio/preview/compose-screenshot-testing (HIGH).
- Recommended screenshot approach, which is inferred rather than documented: render goldens on desktop via Roborazzi, with no device needed.
- **Android CLI 1.0 is stable** (announced Google I/O May 2026). It works with Claude Code, installs via winget, Homebrew or apt, and `android init` installs a base skill. Source: https://android-developers.googleblog.com/2026/05/android-cli-stable-1-0-agent-development.html. Google claims over 70% lower token use and 3x faster tasks, from internal tests (MEDIUM, vendor claim).
- Gradle speed tips: not researched.

### 7. Production apps on 4+ targets
- **Animeko (open-ani)** is described as 100% Kotlin/Compose Multiplatform and ships Android, iOS, Windows, macOS and Linux. TV is not mentioned. It uses ExoPlayer on Android and previously VLC on desktop. Source: https://github.com/open-ani/animeko (HIGH). No maintainer CMP experience notes were found.
- **MediaMP** 0.6.0 is built on CMP 1.13.0 and is pre-1.0 ("minor releases may contain breaking API changes"), with 158 stars. Source: https://github.com/open-ani/mediamp (HIGH)
  - Backends: ExoPlayer on Android, **MPV on JVM desktop (VLC deprecated)**, AVKit on iOS, HTMLVideoElement on Wasm.
  - It provides a `MediampPlayerSurface` composable.
  - There is no Tizen AVPlay backend and no mention of Android TV tuning.

### Not found / unverified
- Whether web went Stable in 2026 (the Beta status above is the best evidence).
- CMP-specific focus, D-pad and key-event behaviour on iOS, desktop and web.
- Whether tv-material ships non-Android targets.
- Installer size, Windows rendering quality, and Gradle build-speed benchmarks.
- Versions for Ktor, DataStore, Paging, Koin, Metro, Decompose, Voyager.
- BlurHash support in Coil 3.
- Whether CMP wasm works on Tizen TV engines. Tizen engines older than M120 or M130 may lack WasmGC.

### Top risks for a TV-first media client
1. **Tizen is not a CMP target in practice.** Web is Beta, needs WasmGC (so likely the 2025 and 2026 models at M120+ only, which is my inference from the engine list in your context), and the Wasm binary is about 7 MB per copy. Plan for a separate web UI on Tizen, or Android-only for the first release.
2. **No multiplatform TV widget kit.** You rebuild focus rows, carousels and pivot scrolling in common code, and `tv-material` is likely Android-only. Expect to hand-tune focus on every non-Android target.
3. **Focus and key behaviour on non-Android targets is undocumented.** Prototype it on desktop first, then Wasm.
4. **Player layer is thin.** MediaMP is pre-1.0 and small. Android TV parity with the official Jellyfin app (codec and HDR/DV, subtitles, audio passthrough) must come from Media3 directly, probably with an `expect/actual` player interface.
5. **No official Jellyfin SDK in common code** (JVM/Android only), so you need a custom Ktor-based client.
6. **Adaptive and web-navigation maturity.** Material3 Adaptive is alpha, and Navigation3 lacks browser-history support.
7. **iOS text input is still experimental and defaults to the older implementation**, although this matters little for a TV-first app.
8. **Desktop distribution.** jpackage cannot cross-build. Conveyor is a licensed third-party tool.
9. **Fast release cadence** (CMP 1.10 to 1.13 in about 11 months, Kotlin 2.4.0 to 2.4.20 in 3 months) means frequent upgrade churn.

---
# Fact-check

## Fact-check: "cmp-state" report (checked 2026-12-09)

### 1. Corrections
- **Kotlin/Wasm is no longer Beta, and the report missed Kotlin 2.5.0** (HIGH). Kotlin 2.5.0 shipped 2 Dec 2026: "Starting with Kotlin 2.5.0, Kotlin/Wasm is Stable". JS interop, the Component Model and `@WasmImport/@WasmExport` are excluded. https://kotlinlang.org/docs/whatsnew25.html, https://kotlinlang.org/docs/releases.html
  - Compose-for-web itself is still listed Beta, but that page is dated 10 Sep 2025. Its current level is unconfirmed, not "Beta". https://kotlinlang.org/docs/multiplatform/supported-platforms.html
  - CMP 1.13.0 is built on 2.4.20; MediaMP 0.6.0 already requires Kotlin 2.5.0 and `compileSdk` 37.1. https://raw.githubusercontent.com/open-ani/mediamp/main/README.md
- **The JS fallback shipped; it is not just a roadmap item** (HIGH). CMP 1.9.0 added the `composeCompatibilityBrowserDistribution` task, which packages JS and Wasm together and falls back to JS when the browser lacks modern Wasm features. https://kotlinlang.org/docs/multiplatform/whats-new-compose-190.html
  - So "Tizen older than M120 cannot run it" is not established. Whether the fallback works on Tizen is untested.
- **Room 3.0 went stable on 1 Jul 2026, not March** (HIGH). March was alpha01. Current is 3.0.3 (9 Sep 2026), with 3.1.0-alpha04 on 18 Nov. https://developer.android.com/jetpack/androidx/releases/room3
- **The "70% fewer tokens, 3x faster" claim is misattributed** (HIGH). It comes from the 16 Apr 2026 preview post and covers project and environment setup only. The 1.0 post (19 May) gives no figures. https://android-developers.googleblog.com/2026/04/build-android-apps-3x-faster-using-any-agent.html
- **Roborazzi marks both iOS and desktop as experimental**, not desktop only; web is absent (HIGH). https://takahirom.github.io/roborazzi/compose-multiplatform.html
- **Focus is not wholly undocumented on non-Android targets** (HIGH). Desktop docs cover `onKeyEvent`/`onPreviewKeyEvent`, Tab traversal, `FocusRequester`, `focusProperties` next/previous and `moveFocus`. Arrow-key or D-pad directional focus is not documented. https://kotlinlang.org/docs/multiplatform/compose-desktop-tabbing.html
- **The Hot Reload MCP server is desktop/JVM only** (MEDIUM, inferred from task names `hotMcpServerJvm`/`hotMcpServerDesktop`). The docs say other Hot Reload targets are still being explored, so the agent loop does not cover Android TV or web. https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html
- **Animeko's README still says VLC on PC**, not "previously" (LOW impact). https://github.com/open-ani/animeko

### 2. Confirmed
- CMP 1.13.0 released 1 Dec 2026 on Kotlin 2.4.20; Adaptive 1.4.0-alpha01, Navigation3 1.2.0, Hot Reload 1.3.0. https://github.com/JetBrains/compose-multiplatform/releases
- AOT/AppCDS benchmark (2017 ms to 424 ms on M1 Ultra; Windows 1356 ms to 650 ms), JBR 25, `skiko.wasm` 8.6 to 7.4 MB, WebGL interop experimental. https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html
- `tv-material` 1.1.0 and `tv-foundation` 1.0.0 (6 May 2026) are Android-only. The `.module` file has only AAR variants, which resolves the report's open question. https://dl.google.com/android/maven2/androidx/tv/tv-material/1.1.0/tv-material-1.1.0.module
- `jellyfin-sdk-kotlin` is JVM and Android only, LGPL-3.0; v1.9.4 (26 Oct 2026) targets Jellyfin 12.4. It already uses the KMP plugin with a `commonMain`. https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-core/build.gradle.kts
- Kotlin/Wasm needs Chrome 119+ or Safari 18.2+, so the M120 inference holds. https://kotlinlang.org/docs/wasm-faq.html
- Navigation 3 has no browser-history support (CMP-8924); the workaround is `com.github.terrakok:navigation3-browser`. https://kotlinlang.org/docs/multiplatform/compose-navigation-3.html
- UI test v2 and the `Key.Home` deprecation. https://kotlinlang.org/docs/multiplatform/whats-new-compose-111.html
- Google's preview screenshot testing excludes non-Android KMP targets. https://developer.android.com/studio/preview/compose-screenshot-testing
- MediaMP 0.6.0: 158 stars, pre-1.0, ExoPlayer/MPV/AVKit/HTMLVideo backends. https://github.com/open-ani/mediamp
- RokuFocus 2.5.1 has 2 stars; wasmJs only "compiles", iOS runtime is untested, and there is no real-TV Tizen test. https://github.com/souravnoobcoder/roku-focus-list
- Conveyor cross-builds and signs from Linux, and is free for open source. https://conveyor.hydraulic.dev/latest/

### 3. Unverifiable
- Compose wasm actually running on a Tizen TV: no primary report found. One Kotlin Slack thread reports focus and key events failing for Compose wasm in a TV webview; I saw only the search snippet (LOW). https://slack-chats.kotlinlang.org/t/27551068/
- Whether CMP 1.13.0 officially supports Kotlin 2.5.0: not found.
- Conveyor commercial price, and an explicit "no CMP tvOS artifacts" statement from JetBrains (only RokuFocus's README says so).

### 4. Missed
- **Licence traps in the cited player stack** (HIGH). Animeko is AGPL-3.0, so it is a reference and not a code donor. MediaMP's code is Apache-2.0, but its Linux mpv runtime and the `mediamp-mpv-runtime` aggregator are GPL-3.0. Windows and macOS runtimes are LGPL-2.1+, so depend on per-platform runtimes.
- **MediaMP subtitle support is uneven** (HIGH). iOS and browser handle WebVTT only, with no SRT or PGS. Audio-track selection, HDR and passthrough are undocumented. This falls short of the official Android TV client.
- **Google's standalone screenshot plugin is "no longer maintained"**, replaced by AGP 9.5 test suites. Android CLI adds `android preview render`. https://developer.android.com/studio/preview/compose-screenshot-testing
