# Case for KMP + Compose Multiplatform as cross-fin's single main codebase

## Position
One Kotlin codebase covers six of the seven targets with one UI: Android TV, Android phone/tablet, Windows, macOS, iOS and browser. Tizen is the exception, but it is the exception for every stack: Moonfin (Flutter) also maintains a separate Tizen app. KMP is the only candidate that can still share the non-UI core with Tizen, through Kotlin/JS.

## Why it wins
- **Android TV parity is structural (HIGH).** On Android, CMP is Jetpack Compose, so the app calls Media3 directly with the same pieces as the official client: Media3 1.11.1, Jellyfin's FFmpeg audio decoder and `ass-media` libass. Wholphin (Compose + Media3 + mpv) is already on Google Play and Amazon, so this shape passes TV review.
- **Stable where it matters (HIGH).** Android, iOS and desktop are Stable; only web is Beta, and that page is dated Sep 2025 (https://kotlinlang.org/docs/multiplatform/supported-platforms.html). CMP 1.13.0 shipped 1 Dec 2026.
- **Least code for this owner.** No second language. One APK serves TV and phone. A native Android process also avoids the WebView memory risk under Play's TV-ME limit (280 MB on 1 GB devices).
- **Best agent loop from both machines.** The desktop target runs on both the PC and the Mac, with stable Hot Reload, its MCP server (desktop only), UI test v2 and Roborazzi goldens. Most UI work can iterate there with arrow keys standing in for the D-pad.
- **Desktop video is solved (HIGH).** MediaMP 0.6.0 (6 Dec 2026, Apache-2.0) draws mpv frames as a GPU texture inside the Compose scene, so Compose overlays work without `SwingPanel`.

## Concrete design
| Module | Content |
|---|---|
| `core` (commonMain, plus a `js` target) | Ktor 3.6 client with about 40 hand-written endpoints and tolerant DTOs; `Authorization: MediaBrowser` and QuickConnect; row engine (latest added, latest released, tags, custom rows); Next Up with `enableRewatching`; settings as one JSON blob in DisplayPreferences (POST replaces the whole set); cache in Room 3.0.3 or SQLDelight; DeviceProfile data classes |
| `player` | Common `PlayerEngine` interface (tracks, external subtitles, subtitle delay, speed, state flow, surface composable). Android: Media3 directly, not through MediaMP. Windows/macOS: MediaMP mpv, using `player.impl` (`MPVHandle`) for `sub-delay` and `sub-add`. iOS: AVKit first. Web: `<video>` |
| `ui` (commonMain) | Own focus kit (card, pivot row, carousel, grid) on `foundation` and the focus APIs; Navigation 3; own window-size breakpoints, because Material3 Adaptive is still alpha |
| Apps | `app-android` (TV + phone), `app-desktop`, `app-ios`, `app-web` |
| Tizen | Not CMP by default: `core` compiled to Kotlin/JS behind a Promise facade, with a thin Lightning-style UI and AVPlay. Start only after the spike below |

Licence: do not copy code from jellyfin-androidtv or Wholphin (both GPL-2.0); re-implement the DeviceProfile. Jellyfin's FFmpeg decoder is GPL-3.0, so the Android binary must be GPL-3-compatible. MPL-2.0 source files allow that.

## What remains unproven
1. **The TV focus kit is ours to build.** `tv-material` is Android-only (AAR-only `.module`). Off Android, arrow keys do not move focus: `getFocusDirection` maps only Tab, DirectionCenter and Back (HIGH, https://raw.githubusercontent.com/JetBrains/compose-multiplatform-core/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/node/RootNodeOwner.skiko.kt). A root `onPreviewKeyEvent` calling `moveFocus` is needed. Focus restoration and scroll smoothness of hand-built rows on low-end Android TV hardware are untested.
2. **Compose on Tizen has no precedent.** It needs WasmGC (M120+), WebGL2, a transparent canvas over the AVPlay plane, and working D-pad key events. The JS fallback exists but is untested on TV engines. A one-day spike on a 2025+ set decides; plan B is the Kotlin/JS core with a web UI.
3. **MediaMP is thin.** It is pre-1.0 with 158 stars. Its DirectX path reads Skiko's private memory layout, so every CMP upgrade waits on MediaMP. 0.6.0 is built with Kotlin 2.5.0 while CMP 1.13.0 is built on 2.4.20; I found no statement that 1.13.0 supports 2.5.0, only a "Fix compatibility with Kotlin 2.5" note in 1.12.1 (https://github.com/JetBrains/compose-multiplatform/releases). Passthrough and HDR on desktop are undocumented. iOS and browser handle WebVTT only.
4. **Subtitle offset is not stable yet.** Media3 1.12.0 is still at rc01 (25 Nov 2026); `timeOffsetUs` is absent from 1.11.1 (https://developer.android.com/jetpack/androidx/releases/media3).
5. **DeviceProfile re-implementation.** Dolby Vision, HDR10+ and passthrough quirks must be rebuilt without the GPL-2.0 source, then validated on real devices.
6. **Stores.** Compose Desktop to MSIX is fiddly. Bundled native libraries need 16 KB page alignment. New Fire TV sticks run Vega OS and cannot take the APK. Navigation 3 has no browser-history support.
7. **Upgrade churn.** Four CMP minor releases in 11 months.

## Order of work and kill criteria
1. **Weeks 1-2:** `core`, focus kit and home rows, built on desktop and run on a real Android TV. Reconsider the stack if D-pad scrolling is not smooth on a low-end device.
2. **Then:** Media3 player with the parity checklist on Android TV, followed by sideloading.
3. **In parallel, one day:** the Tizen spike. It only chooses between Compose Wasm and the Kotlin/JS core; it does not put the main stack in question.
4. **Later:** phone layouts, desktop through MediaMP, then iOS and web.

The stack is blocked only if step 1 fails. Everything else degrades to a per-target `actual` or a later target.
