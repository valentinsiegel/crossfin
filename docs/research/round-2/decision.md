# cross-fin architecture decision (2026-12-09)

Checked today on top of the dossier:
- Off Android, Compose's `getFocusDirection` maps only Tab, DirectionCenter and Back, so arrow keys do not move focus (HIGH, [RootNodeOwner.skiko.kt](https://raw.githubusercontent.com/JetBrains/compose-multiplatform-core/jb-main/compose/ui/ui/src/skikoMain/kotlin/androidx/compose/ui/node/RootNodeOwner.skiko.kt)).
- MediaMP 0.6.0 is built with Kotlin 2.5.0 and CMP 1.13.0, so that pair works in practice (MEDIUM, [README](https://raw.githubusercontent.com/open-ani/mediamp/main/README.md)).
- Media3 1.12.0 is still rc01 (25 Nov); stable is 1.11.1 (HIGH, [releases](https://developer.android.com/jetpack/androidx/releases/media3)).

## 1. Decision

**Yes: KMP + Compose Multiplatform is the main stack, with one common UI for Android TV, phone, desktop and iOS. Tizen is a separate decision, gated by a spike.**

1. **Android TV parity is structural.** CMP on Android is Jetpack Compose, so Media3 is called directly with the official app's libraries. Wholphin (Compose + Media3) is on Play and Amazon, so the shape passes TV review (HIGH).
2. **No stack avoids a second Tizen app.** Moonfin (Flutter) maintains one too. KMP is the only candidate that can still share the core, or possibly the UI, with Tizen.
3. **The KMP tax on Android TV is real but small.** It is a focus kit plus about 40 hand-written endpoints. `tv-material` is Android-only (HIGH).
4. **The desktop target doubles as the dev harness on both PC and Mac.** Hot Reload with its MCP server is JVM-only (MEDIUM).
5. **Desktop video is solved.** MediaMP draws mpv into the Compose scene (HIGH), and a native process avoids the WebView memory risk under Play's TV-ME limit.

**What would overturn it:**
- Spike S1 shows the common focus kit cannot match `tv-material` on the real TV. Then the Android UI moves to `androidMain` with `tv-material` and only the core stays KMP.
- Windows, macOS, iOS and browser are dropped for good. Then a plain Jetpack Compose app with the official SDK 1.9.4 is less code.
- Tizen becomes urgent on a pre-2025 set and two UIs are unacceptable.

I reject the Wholphin fork. It locks the project into GPL-2.0, Android TV only, with someone else's UI.

## 2. Target plan

| Target | Route | Maturity | When |
|---|---|---|---|
| Android TV | CMP common UI + Media3 direct | Stable; focus kit is ours | Now (S1, S2), then MVP |
| Android phone/tablet | Same APK, own width breakpoints (M3 Adaptive is alpha) | Stable | After TV MVP |
| Samsung Tizen | See section 3 | Unproven | Spike early, build after TV MVP |
| Windows | CMP desktop (JVM) + MediaMP mpv | UI stable; player pre-1.0 | Dev harness from day 1; product in phase 3 |
| macOS | Same as Windows | Same | With Windows |
| Browser | Compose/Wasm + HTML video, or the Tizen web UI if that route wins | Kotlin/Wasm stable in 2.5.0; Compose web level unconfirmed | After the Tizen outcome |
| iOS | CMP iOS + AVKit | Stable UI; subtitles WebVTT only | Last |

## 3. Tizen strategy

The only Tizen set that matters at first is the owner's own, so the installed engine decides, not market reach.

1. **Compose/Wasm `.wgt`.** Only if the set reports Chromium 119 or newer and the spike passes. It is the only option that keeps one UI in Kotlin. No precedent exists, and the nearest proxy (Flutter CanvasKit on webOS) went badly. My estimate is a one-in-three chance (LOW).
2. **Fork Moonfin Smart-TV (MPL-2.0), restyled**, with the cross-fin core compiled to Kotlin/JS behind a Promise facade for rows and settings. It works from Tizen 3.0 and has AVPlay done. Cost: a SolidJS codebase to learn, and no Samsung-store precedent.
3. **Kotlin/JS core under our own thin web UI.** Only if the fork proves hard to restyle.
4. **Defer indefinitely.** An Android TV stick on the Samsung's HDMI port covers the need with zero code.
5. **Standalone TypeScript app.** Rejected: most code, nothing shared.

**Deciding experiment (S3, 1 day):**
- Log `navigator.userAgent` on the set first.
- Sideload a wizard `wasmJs` app with a 20-poster LazyRow.
- Check boot (WasmGC), WebGL2, D-pad key events, 30 fps or better, cold start, and AVPlay HLS visible through a hole-punched canvas with a translucent scrim.
- Try `composeCompatibilityBrowserDistribution` in the same session.
- Any failure sends us to option 2.

**What the model year changes:**
- **2025 or 2026 (M120/M130):** option 1 is testable.
- **2024:** only if a Tizen upgrade raised the engine to 119 or newer (unconfirmed).
- **2023 or older:** option 1 is dead in practice; go straight to option 2.

The Samsung store allows Public Sellers to launch in the US only (HIGH), so store distribution there comes last either way.

## 4. Playback

A common `PlayerEngine` interface covers load, tracks, external subtitles, subtitle delay, speed, a state flow and a surface composable.

| Target | Libraries | Custom code left |
|---|---|---|
| Android | `androidx.media3` 1.11.1, then 1.12.0 when stable; `media3-ui-compose`; `media3-session`; `org.jellyfin.media3:media3-ffmpeg-decoder` (audio only, GPL-3.0); `ass-media` 0.5.1 | DeviceProfile builder, refresh-rate switching, track mapping, playback reporting, segment skip, external-player intent |
| Windows/macOS | MediaMP 0.6.0 mpv with LGPL runtimes; `player.impl` (`MPVHandle`) for `sub-delay` and `sub-add` | Thin adapter; pin CMP to the version MediaMP supports. Fallback: external mpv over JSON IPC |
| iOS | MediaMP AVKit | Profile that makes the server convert or burn subtitles |
| Browser | `<video>` + hls.js (MediaMP `HTMLVideoElement`) | Same |
| Tizen | `webapis.avplay`, via Kotlin externals (option 1) or the fork's TypeScript | Depends on S3 |

**Meeting "at least the official Android TV app":**
- Same engine stack, plus the dossier's 10-point checklist run side by side with v0.20.2 on the same TV and files.
- The DeviceProfile is re-implemented from `MediaCodecList` and passthrough capability checks, not copied.
- Subtitle delay uses `timeOffsetUs` (1.12), which exceeds the official app. It covers sideloaded subtitles only, so embedded text tracks should be requested as external streams from the server (MEDIUM, from memory; verify in S2).
- mpv on Android is not in v1.

## 5. API layer and local data

- **HTTP:** Ktor client 3.6.2 (OkHttp, Darwin and Js engines) with kotlinx.serialization and `ignoreUnknownKeys`.
- **Endpoints:** about 40, hand-written, with nullable or defaulted DTOs. Tests use Ktor `MockEngine` on recorded fixtures.
- **Baseline:** Jellyfin 12.4. Take it from SDK 1.9.x and the OpenAPI document, not the official app's pins.
- **Official SDK:** not in `commonMain`. It is JVM/Android only and upstream closed the iOS PR (HIGH).
- **Auth:** `Authorization: MediaBrowser …` only, QuickConnect via POST, one DeviceId per user.
- **Rows:**
  - Latest added and latest released: `/Items` with `includeItemTypes=Movie,Series`, sorted by `DateCreated` or `PremiereDate`.
  - Tag rows: `tags=`.
  - Next Up: `/Shows/NextUp` with `enableRewatching`.
- **True-crime library:** split it server-side into a movies and a shows library, then regroup with a tag row.
- **Synced settings:** one JSON blob key in DisplayPreferences. POST replaces the whole set, and `client` is capped at 32 characters (HIGH).
- **Server plugin:** none yet. Moonbase (GPL-3.0) is the reference when one is needed.
- **Images:** Coil 3.4 or newer with its Ktor network module.
- **UI plumbing:** Navigation 3 1.2.0, Lifecycle/ViewModel 2.11.0, manual constructor injection.
- **Local storage:** a key-value store plus Coil's disk cache in v1. Add Room 3.0.3 only when a real cache is needed. DataStore, Koin and Metro versions were not found.

## 6. Licence and stores

**Licence: MPL-2.0 for own code.**
- **Allowed in:** Apache-2.0 code (Media3, MediaMP), MPL-2.0 files (Moonfin Smart-TV, Litefin, Swiftfin, Streamyfin), and dynamically linked LGPL (mpv, FFmpeg runtimes).
- **Android binary:** it carries Jellyfin's GPL-3.0 decoder, so it is conveyed under GPL-3 terms. MPL's secondary-licence clause allows that (my analysis, not legal advice).
- **Not allowed in:** jellyfin-androidtv or Wholphin code (treat both as GPL-2.0-only), or Animeko (AGPL).
- **Why not GPL-3:** it would add only Dart and C# donors, nothing in Kotlin.
- **Plugin:** a separate repo, GPL-3.0.

**Store path, in order:**
1. Sideloaded APK. Register the package name and signing key for Android developer verification now.
2. Google Play: closed test with 12 testers for 14 days, leanback entry and banner, AAB, 16 KB pages, target API 34 (TV) and 36 (mobile), a demo server for reviewers.
3. Amazon Appstore, Fire OS devices only. Vega sticks cannot take the APK.
4. Microsoft Store: free account, MSIX or Conveyor.
5. macOS notarised build ($99 a year).
6. iOS.
7. Samsung Seller Office.

"cross-fin" stays a codename. Jellyfin's branding page discourages "-fin" names, so pick the public name before step 2.

## 7. Gradle modules

Start with these:
- `:core:api` — Ktor client, auth, DTOs.
- `:core:data` — repositories, row engine, settings sync.
- `:core:playback` — `PlayerEngine`, DeviceProfile model, track matching, reporting.
- `:player:media3` — Android implementation.
- `:ui:focus` — arrow-key `moveFocus` handler, focus restore, pivot scrolling.
- `:ui:app` — theme, components, screens, navigation.
- `:app:android` — single TV + phone APK.
- `:app:desktop` — JVM entry and dev harness.
- `:testing:fixtures` — recorded JSON.

Add later: `:player:mpv`, `:player:avkit`, `:player:web`, `:app:ios`, `:app:web`. Keep a `js` target on `:core:*` in reserve for Tizen.

## 8. Spikes

| # | Spike | Duration | Kill criterion |
|---|---|---|---|
| S1 | Home screen from `commonMain` on the **real Android TV** and on desktop (PC and Mac): 6 rows of 30 posters from the live server, own focus kit, release build | Days 1-4 | Visible jank (`dumpsys gfxinfo`), lost focus, or worse feel than Wholphin after 2 extra tuning days → Android UI goes to `tv-material` in `androidMain` |
| S2 | Media3 parity on the same TV: HDR10/DV, TrueHD/DTS passthrough, ASS, PGS, external SRT with delay, refresh-rate switch, against the official v0.20.2 | 5 days | A file the official app direct-plays still fails → revisit the profile approach and licence before any UI work |
| S3 | Tizen gate (section 3), once the model is known | 1 day | Boot, WebGL2, D-pad, video-under-canvas, or under 30 fps → option 2 |
| S4 | MediaMP mpv on Windows and macOS with a Compose overlay and `sub-delay` | 2 days | Texture path breaks or forces an older CMP → external mpv over IPC |
| S5 | DisplayPreferences round-trip, `enableRewatching`, tag rows on 12.4 | Half a day | Blob rejected → bring the plugin forward |

Dev loop, set up during S1: same repo on both machines, the Mac reached as a Termic peer, adb over the network to the TV. iOS and macOS packaging runs on the Mac only.

## 9. Do not build yet

- The Tizen app, the browser app, iOS, tvOS, Vega and webOS.
- The server plugin.
- A local database, offline downloads, multi-server support.
- mpv on Android, DV7→8.1 conversion, Cast, SyncPlay.
- An SDK fork or an OpenAPI generator pipeline.
- Anything depending on Material3 Adaptive.
- Music, live TV, books.
- The Play listing and store assets.
- Theming or settings beyond what S1 and S2 need.
