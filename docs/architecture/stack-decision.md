# Stack decision

**Status:** proposed on 2026-12-09, awaiting the owner's confirmation on the open points at the end.
**Basis:** research rounds 1 and 2 (`docs/research/`), in particular `round-2/decision.md` and the opposing
case in `round-2/view-skeptic.md`.

## Decision

Kotlin Multiplatform + Compose Multiplatform is the main stack: one common UI for Android TV, Android phone
and tablet, Windows, macOS and iOS. Samsung Tizen is a separate decision, gated by a one-day spike.

Why:

1. On Android, Compose Multiplatform *is* Jetpack Compose, so Media3 is called directly with the same
   libraries as the official Android TV app. Wholphin proves the shape passes TV store review.
2. No stack avoids a second app for Samsung. Moonfin (Flutter) maintains one too. KMP is the only candidate
   that can still share its core, and possibly its UI, with Tizen.
3. The owner is a Kotlin/Compose developer.
4. The desktop (JVM) target doubles as the development harness on both the PC and the Mac, with hot reload.
5. Desktop video has a working route (MediaMP draws mpv into the Compose scene).

What it costs:

- `androidx.tv` (tv-material) is Android-only, so cards, rows and pivot scrolling are ours to build in
  common code.
- Off Android, arrow keys do not move focus in Compose. A small focus kit is needed for desktop and web.
- The official Kotlin SDK is JVM/Android only, so about 40 endpoints are hand-written on Ktor.
- The player layer is one interface with one implementation per platform.

What would overturn it:

- Spike S1 shows the common focus kit cannot match tv-material on the real TV. Then the Android UI moves to
  `androidMain` with tv-material and only the core stays multiplatform.
- Windows, macOS, iOS and browser are dropped for good. Then a plain Jetpack Compose app is less code.

## Targets

| Target | Route | When |
|---|---|---|
| Android TV | Common Compose UI + Media3 | Now |
| Android phone/tablet | Same APK, width breakpoints | After the TV MVP |
| Windows, macOS | Compose desktop (JVM) + mpv through MediaMP | Dev harness from day 1; product later |
| Samsung Tizen | See below | Spike early, build after the TV MVP |
| Browser | Compose web, or the Tizen web UI if that route wins | After the Tizen outcome |
| iOS | Compose iOS + AVKit | Last |

## Tizen

Options in order of preference:

1. **Compose web build packaged as a `.wgt`.** Needs a TV web engine at Chromium 119 or newer (2025+ sets as
   shipped) and a passing spike. The only option that keeps one UI in Kotlin. No precedent; estimated one
   chance in three.
2. **Fork Moonfin Smart-TV (MPL-2.0) and restyle it**, with the cross-fin core compiled to Kotlin/JS for rows
   and settings. Works from 2017 sets and has Samsung's native player done.
3. **Kotlin/JS core under our own thin web UI**, if the fork proves hard to restyle.
4. **Defer.** An Android TV stick on the Samsung's HDMI port covers the need with no code.

The TV's model year decides whether option 1 can even be tried.

## Playback

One `PlayerEngine` interface: load, tracks, external subtitles, subtitle delay, speed, state, surface.

| Target | Libraries |
|---|---|
| Android | Media3 (1.11.1, then 1.12 when stable), Jellyfin's FFmpeg audio decoder, `ass-media` for ASS |
| Windows, macOS | MediaMP with mpv |
| iOS | MediaMP with AVKit |
| Browser | HTML video + hls.js |
| Tizen | Samsung AVPlay |

"At least the official Android TV app" is checked by playing the same files side by side on the same TV.

## Data

- Ktor client + kotlinx.serialization, hand-written endpoints, tests on recorded-shape fixtures.
- Baseline server: Jellyfin 12.4.
- Synced settings and row definitions: one JSON blob in the server's per-user display preferences.
- No server plugin and no local database in the first version.
- Images: Coil 3.

## Modules

```
:core:api        Ktor client, auth, DTOs
:core:data       repositories, row engine, settings sync
:core:playback   PlayerEngine, device profile, track matching, reporting
:player:media3   Android implementation
:ui:focus        directional focus, focus restore, pivot scrolling
:ui:app          theme, components, screens, navigation
:app:android     one APK for TV and phone
:app:desktop     JVM entry and dev harness
:testing:fixtures synthetic JSON
```

Later: `:player:mpv`, `:player:avkit`, `:player:web`, `:app:ios`, `:app:web`.

## Spikes

| # | Spike | Kill criterion |
|---|---|---|
| S1 | Home screen from common code on the real Android TV and on desktop, own focus kit | Visible jank or lost focus after tuning → Android UI uses tv-material |
| S2 | Media3 parity with the official app on the same TV and files | A file the official app direct-plays fails → rethink before any UI work |
| S3 | Tizen gate: Compose web build on the real Samsung | Any of boot, D-pad, video under the canvas, 30 fps fails → Tizen option 2 |
| S4 | mpv in a Compose window on Windows and macOS with subtitle delay | Breaks → external mpv over IPC |
| S5 | Settings blob round-trip, rewatching in Next Up, tag rows on 12.4 | Blob rejected → bring a plugin forward |

## Not yet

The Tizen, browser and iOS apps; the server plugin; a local database; offline downloads; multi-server;
store listings; anything outside TV shows and movies.

## Open points for the owner

1. **Licence.** The research recommends MPL-2.0 for our own code. It allows reuse of Moonfin Smart-TV,
   Litefin, Swiftfin and Streamyfin files, but not code from the official Android TV app or Wholphin (GPL-2.0).
   The Android binary would still be distributed under GPL-3 terms because of Jellyfin's FFmpeg decoder.
2. **Samsung TV model year**, for the Tizen route.
3. **Application id.** `dev.naison.crossfin` is used in the spike; it should be settled before any store
   upload. "cross-fin" is a codename: Jellyfin's branding guidance discourages "-fin" names for public apps.
4. **The mixed true-crime library.** The research suggests splitting it into a shows library and a films
   library on the server and regrouping them in the client with a tag row. Confirm before anything is
   changed on the server.
