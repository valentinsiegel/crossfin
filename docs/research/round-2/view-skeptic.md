# The case against KMP + Compose Multiplatform for cross-fin

**Thesis:** CMP gives a stable shared UI only on targets ranked 3, 4, 6 and 7. It cannot reach target 2 (Tizen), is Beta on target 5 (browser), and makes target 1 (Android TV) worse than plain Jetpack Compose. A second UI codebase is needed anyway, so "one codebase" is not what he would get.

## Where it fails, by target

**1. Android TV: KMP taxes the primary target.**
- `tv-material` 1.1.0 and `tv-foundation` 1.0.0 are Android-only (AAR-only `.module`), so `commonMain` means hand-building cards, rows, carousels and pivot scrolling. HIGH. https://dl.google.com/android/maven2/androidx/tv/tv-material/1.1.0/tv-material-1.1.0.module
- `jellyfin-sdk-kotlin` 1.9.4 cannot live in `commonMain`. The iOS/Ktor PR #1301 was closed "invalid" on 17 Oct 2026, so he would hand-write and maintain an API client. HIGH. https://github.com/jellyfin/jellyfin-sdk-kotlin/pull/1301
- Google's preview screenshot testing excludes non-Android KMP targets, and the Hot Reload MCP agent loop is desktop/JVM only (MEDIUM for the latter). https://developer.android.com/studio/preview/compose-screenshot-testing
- Wholphin (plain Compose `tv-material` + Media3 + mpv) is already on Google Play and Amazon, so the non-KMP stack has passed TV review. HIGH. https://raw.githubusercontent.com/damontecres/Wholphin/main/README.md

**2. Tizen: no viable CMP path.**
- CMP 1.13.0 web requires "browsers with WasmGC support" (Chromium 119+), so 2025+ Samsung sets as shipped; tvOS is also absent from the platform list. HIGH, re-checked today. https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html
- Compose for web is still listed Beta, though that page is dated Sep 2025. MEDIUM. https://kotlinlang.org/docs/multiplatform/supported-platforms.html
- No Compose-Wasm-on-Tizen app was found. Kotlin Slack threads asking about D-pad focus in the wasm build and in a TV webview show no confirmed fix (LOW, search snippets only). https://slack-chats.kotlinlang.org/t/27551068/
- The closest proxy, Flutter CanvasKit on webOS, shows sluggish frames, broken focus and low-memory kills. HIGH for the facts, but it is Flutter. https://forum.webostv.developer.lge.com/t/performance-regression-on-webos-after-upgrading-flutter-version-canvaskit-wasm-issues/28019
- Video under the UI is not supported officially: `HtmlElementView` overlays the canvas, and hole-punching is a community hack (MEDIUM).
- The only Samsung-store precedent is a plain web wrapper (official Jellyfin app, about Feb 2026). MEDIUM.

**3. Playback: he becomes a player-engine integrator.**
- KMP means one `PlayerEngine` over Media3, mpv, AVKit and HTML video, plus AVPlay outside it.
- MediaMP is the only credible wrapper: pre-1.0, 158 stars, v0.6.0 tagged 6 Dec 2026. It already requires Kotlin 2.5.0, while CMP 1.13.0 is built on 2.4.20 and its compatibility page does not list 2.5.0. HIGH. https://github.com/open-ani/mediamp
- Its Windows surface reads Skiko's private memory layout, so each CMP upgrade can break video. HIGH.
- Subtitle delay, external-subtitle add, passthrough and HDR are absent from its common API; iOS and web take WebVTT only. HIGH.

**4. Browser.** A canvas-rendered app with a 7.4 MB `skiko.wasm` before app code, and Navigation 3 without browser history (CMP-8924). HIGH.

**5. Desktop.** It ships a JVM; jpackage cannot cross-build; the Microsoft Store MSIX route is community scripts (MEDIUM); the Linux mpv runtime is GPL-3.0.

**6. iOS (rank 7).** LGPL libraries with static Kotlin/Native linking are awkward (MEDIUM, legal reasoning), and no CMP tvOS artifacts exist.

**7. Stores.** New Fire TV sticks run Vega OS, which takes web or React Native apps only, so a web client is needed there as well (MEDIUM). CMP adds no store reach that Android-native plus web lacks, except iOS.

**8. Maintenance.** CMP went 1.10 to 1.13 in 11 months and Kotlin 2.4.0 to 2.5.0 in six. Every bump must be co-ordinated across CMP, MediaMP, Coil, Room and Ktor, with no upstream SDK to absorb Jellyfin's monthly API changes.

**What is truly shareable** is about 40 endpoints and a row engine: small, and not the UI/UX he wants to spend time on.

## What I would do instead

Two apps, each native to its platform:

1. **Android TV and phone/tablet: one plain Jetpack Compose app, no KMP.**
   - Stack: `tv-material`, Media3 1.12 once stable, `ass-media`, Jellyfin's FFmpeg decoder, and the official SDK 1.9.4.
   - Seriously consider forking Wholphin (GPL-2.0). It is his exact stack, already has Media3 + mpv, refresh-rate switching, subtitle delay and DV handling, and its device profile is adapted from the official client.
   - That is the least code for "matches jellyfin-androidtv", and it leaves him on UI/UX. Cost: the app is GPL-2.0.
2. **Everything else: one TV-first web app.**
   - Tizen is unavoidable as web. Once it exists, browser is free, Vega and webOS are close, and Windows/macOS are a wrapper (Litefin does Tauri v2 with native backends; the Tauri detail is unverified).
   - Start from Moonfin Smart-TV (MPL-2.0, SolidJS/LightningJS, AVPlay, Tizen 3.0+) or the Litefin model. https://github.com/Moonfin-Client/Smart-TV
   - Cost: a second language, and no Samsung-store precedent for the LightningJS variant.
3. **KMP only at the edge, later.** If duplicated logic hurts, extract a pure-Kotlin core to Kotlin/JS, which is JetBrains' recommended use for web-native UI. https://kotlinlang.org/docs/web-overview.html

**Why this fits a Kotlin developer:** his Kotlin/Compose skill goes to ranks 1 and 3, where the Google-supported libraries exist. The web app covers ranks 2, 4, 5 and 6 with one UI, where CMP would cover 4 and 6 stably and 5 in Beta.

**If one codebase outranks Kotlin:** Flutter is the proven choice. Moonfin-Core ships a single APK for TV and phone and is on Play, Amazon, the App Store and the Microsoft Store. It still needs a separate Tizen app.

## What would change this verdict
- Tizen is dropped, or the TV turns out to be 2025+ and the one-day Wasm spike passes (boot, D-pad focus, AVPlay under the canvas, 30 fps or better).
- Desktop and iOS move up the priority list.
- JetBrains ships Compose web as Stable with documented directional focus.
