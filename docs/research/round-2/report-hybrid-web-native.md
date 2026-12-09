## Hybrid "web UI + native player" for cross-fin: findings (verified 2026-12-09)

**Bottom line:** Hybrid is a real, widely used pattern. It is the only pragmatic way to cover Tizen, because Compose has no Tizen target. It does NOT fit "Kotlin/Compose dev who wants a native-feeling Android TV client". The strongest evidence is that Moonfin's Android TV app, the one that feels native, is not hybrid: it is Flutter plus native Media3. I found no measured benchmarks of WebView UI on Android TV (see section 3).

### 1. Who does hybrid, and how the video is layered

| Project | Stack | Video layering | Confidence |
|---|---|---|---|
| jellyfin-android (official phone app) | Kotlin/Java "web wrapper" that "integrates with the official web client". Rewritten mid-2020, replacing a Cordova client. Release flavors: Google Play and Amazon Appstore (with Chromecast), plus a libre F-Droid build. [README](https://raw.githubusercontent.com/jellyfin/jellyfin-android/master/README.md) | README says nothing about ExoPlayer or the WebView-to-player bridge. I could not confirm it. It does not cover Android TV. | HIGH on wrapper, LOW on player details |
| jellyfin-desktop | "Built with Qt WebEngine and libmpv". [README](https://raw.githubusercontent.com/jellyfin/jellyfin-desktop/master/README.md) | Compositing is not documented in the README. | HIGH on stack |
| jellyfin-tizen (official) | Jellyfin Web built into `www/`, packaged as `Jellyfin.wgt` with the Tizen CLI. Needs Tizen Studio 4.6+, a Samsung certificate and Node 20+. [README](https://raw.githubusercontent.com/jellyfin/jellyfin-tizen/master/README.md) | Not documented in the README, so AVPlay vs HTML5 video is not confirmed. | HIGH on packaging |
| Moonfin Smart-TV (Tizen, webOS, Vega, Xbox) | SolidTV = SolidJS plus a fork of the LightningJS renderer. Every screen is drawn into one WebGL canvas "with the video playing underneath it". Playback paths are Samsung AVPlay, webOS Starfish, the Fire TV WebView and the Xbox player. Supports Samsung 2017 and later (Tizen 3.0+). [repo](https://github.com/Moonfin-Client/Smart-TV) | Transparent canvas over a native video plane. This is the canonical TV hybrid pattern. | HIGH |
| Litefin ([MoazSalem/litefin](https://github.com/MoazSalem/litefin)) | Vanilla JS with no framework, custom virtualized rows and grids (`VirtualCardRow`, `VirtualGrid`). Tauri v2 for desktop and Android. | Android uses a native Media3 ExoPlayer backend and Tizen uses AVPlay ([v2.0.20 notes](https://github.com/MoazSalem/litefin/releases)). The README does not say how the video surface is stacked under the Android WebView. | HIGH on stack, LOW on layering |

Notes on Litefin:
- The repo has 26 open issues. Titles I saw are "Firestick 4K won't launch" (#684), "Long-pressing OK repeats input" (#447) and "Resume/seek problems on a 2022 Samsung TV" (#229, 73 comments, the biggest). [issues](https://github.com/MoazSalem/litefin/issues)
- I only saw page 1 of the issue list. I found no WebView-performance or memory issue titles, but absence is not evidence.
- I found no Capacitor or Tauri TV app with published performance data. "Not found".

The generic recipe is a transparent web UI over a native video surface (SurfaceView, AVPlay plane, or libmpv). The JS side sends play, seek and track commands through a JS-to-native bridge, and the native side reports time and state back.

### 2. Moonfin: what the Android TV app really is (corrects the earlier round)
- **It is Flutter plus native Media3.** The Moonfin-Core org repo is Dart, and the org page calls it "the shared codebase behind the Android TV, Fire TV (Fire OS), and Apple TV apps" ([org](https://github.com/Moonfin-Client)). The [Playback wiki](https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs) says:
  - Android TV, Google TV and Fire TV use native Media3/ExoPlayer, with no mpv option.
  - Phones and tablets default to Media3, with media_kit (libmpv) selectable.
  - Windows, Linux and web use media_kit.
  - iOS, tvOS and macOS use "AetherEngine".
  - Tizen is not covered there. (HIGH)
- **Release:** [Moonfin-Core v3.1.1, 19 Nov](https://github.com/Moonfin-Client/Moonfin-Core/releases). Android TV and Android mobile are now one single APK (`Moonfin_Android_v3.1.1.apk`, 140 MB) that picks the TV or phone layout itself. v3.0.0 (30 Oct) was a renumbering so all clients share one version scheme. (HIGH)
- **It does not feel "web" because it is not web.** Neither the TV UI nor the player is a WebView. (HIGH)
- **Earlier Moonfin Android TV app: yes, a fork of jellyfin-androidtv.** [AndroidTV-FireTV 1.0.0](https://newreleases.io/project/github/Moonfin-Client/AndroidTV-FireTV/release/1.0.0) is described as a fork of Jellyfin Android TV with quality-of-life additions, app id `org.moonfin.androidtv`, with releases up to at least 1.4.1. That upstream is mixed Java (about 60%) and Kotlin (about 40%) ([upstream](https://github.com/jellyfin/jellyfin-androidtv)).
  - The AndroidTV-FireTV repo now returns 404 and is not in the org's 6 public repos, so it is gone or private. I did not find a migration announcement. (MEDIUM)
  - Caveat: the newreleases page labels itself "tvOS 1.0.0" and its text matches the Flutter mobile/desktop release, so it may be mislabeled. Treat the fork claim as MEDIUM.
- **Moonfin Tizen is a separate codebase.** [Smart-TV](https://github.com/Moonfin-Client/Smart-TV) is JavaScript, SolidTV and WebGL.
  - A search result and the org page's Moonfin-Core blurb mention "experimental Tizen" for Moonfin-Core, but the Moonfin-Core README and wiki say nothing about Tizen. I could not verify it. (LOW)
  - Moonfin therefore maintains two UI codebases for Android TV and Tizen, which is the cost cross-fin wants to avoid.

### 3. Android WebView performance on TV
Not found: no benchmarks of focus latency, scroll FPS or memory for Android System WebView on CCwGTV, onn 4K, Shield or TV SoCs. What exists:
- **Weak hardware.** The Chromecast with Google TV has a low-end Amlogic SoC and 2 GB RAM. [9to5Google](https://9to5google.com/2021/07/30/chromecast-google-tv-slow-tricks/) says there is no magic pill, and [Neowin](https://www.neowin.net/news/google-tv-is-slow-admits-co-and-is-working-on-fixing-multiple-performance-issues/) reports Google admitting Google TV performance problems (2022). This is native-UI context, and a DOM-heavy UI would sit on the same slow GPU. (MEDIUM)
- **Anecdote.** A [Kotlin Slack thread](https://slack-chats.kotlinlang.org/t/511830/i-created-an-app-in-compose-for-androidtv-i-m-now-ditching-c) shows an Android TV dev ditching Compose. It is Compose-vs-other and anecdotal, and I did not read it in depth. (LOW)
- **WebView update channel is unreliable on TV.** Forum threads such as [Can't update Android System WebView on Chromecast with Google TV](https://www.googlenestcommunity.com/t5/Chromecast/Can-t-update-Android-System-WebView-on-Chromecast-with-TV/m-p/313071) and a [Sony support article](https://www.sony.co.in/electronics/support/articles/00114152) describe stuck or failed WebView updates and the uninstall-updates-and-retry workaround. So the Chromium version on a TV may lag, which hurts a modern-CSS or WebGL UI. (MEDIUM)
- **Fire TV** ships Amazon WebView (AWV) on Fire OS 5 and later, a hardware-optimized, GPU-accelerated Chromium build. Behavior can differ from stock WebView. [Amazon docs](https://developer.amazon.com/docs/fire-tv/hybrid-apps-overview.html). I did not find the Chromium version per Fire OS release. (HIGH on AWV existing, vendor claim on speed)
- **Mitigation seen in practice.** Moonfin's SolidTV uses a single WebGL canvas, and Litefin uses custom virtualized rows and grids. Both exist because plain DOM is slow on TV chips. This implies hybrid needs a purpose-built renderer to feel right, not just jellyfin-web. (MEDIUM, inference)

### 4. Store acceptance
- **Google Play.** [TV app quality](https://developer.android.com/docs/quality-guidelines/tv-app-quality) (updated May 2026) allows WebView explicitly under TV-WB: for web content the app must use only WebView and must not launch a browser. A WebView-based TV app is therefore acceptable.
  - Requirements still apply to a hybrid: the leanback launcher manifest entry, banner, five-way D-pad navigation (TV-DP), Back leading to home, and the app filling the screen with a non-transparent background (TV-TR).
  - It also needs an Android App Bundle (TV-G1), 64-bit plus 16 KB page-size support from Aug 1 2026 (TV-G6), minSdk 31 or lower (TV-PS), and test credentials in Play Console (TV-G5).
  - Tier 2 adds Baseline Profiles (TV-BP), which are a Compose/native tool. Tier 1 includes the Engage SDK, and Cast Connect is a Tier 2 item. These are all easier natively.
  - The official jellyfin-android wrapper ships on Play and Amazon, so a WebView wrapper clearly passes review. (HIGH)
- **Amazon.** AWV is available on Fire TV and falls back to stock WebView elsewhere ([FAQ](https://developer.amazon.com/docs/fire-tv/web-hybrid-app-faq.html)). Amazon's own docs treat hybrid and web apps as first-class on Fire TV, so acceptance is not an obstacle. I found no Appstore-specific WebView rejection rules. (MEDIUM)
- **Samsung Seller Office** acceptance of Tizen web apps: not researched here. Not found.

### 5. Conclusion
**Hybrid wins over two native codebases only when** Tizen or webOS is a hard requirement, because a web UI is the only thing that runs there. Then one web UI plus thin native players (Media3, AVPlay, mpv) is the cheapest way to cover everything. Litefin and Moonfin Smart-TV prove this works, but Moonfin's Tizen app is a bespoke WebGL renderer, not stock web.

**For this owner it fits poorly:**
1. Android TV is priority 1. The native-feeling reference (Moonfin Android TV) is Flutter plus Media3, not WebView. WebView on weak TV SoCs, with a WebView update channel that is unreliable on TV, is the main risk.
2. He knows Kotlin and Compose, so a JS/TS UI would be a second skill set with a second ecosystem. That works against "as little code to maintain as possible" and against working on UI/UX instead of the player.
3. Hybrid still needs native player glue per platform (Media3 on Android, AVPlay on Tizen), so the player effort is not removed.
4. Store acceptance is not the differentiator. Play and Amazon accept WebView apps.

**Suggested positioning:**
- **Primary:** native KMP/CMP for Android TV, phone and desktop, with Media3 on Android and a separate player abstraction on desktop.
- **Tizen:** treat it as a separate, later, optional target: either a minimal web/Lightning-style client on its own track (the Moonfin pattern), or drop it until the model year is known. Tizen 2023 and later (M94+) can run a modern web UI, while 2021 and earlier (M76) is a constraint.
- **Do not** build the Android TV UI as a web or Tauri app just to share code with Tizen.

**Gaps:** AVPlay vs HTML5 in the official jellyfin-tizen, jellyfin-android's player bridge internals, WebView-on-TV benchmarks, Samsung store rules, and the exact Moonfin migration date from the Kotlin fork to Flutter.

---
# Fact-check

## Fact-check: "hybrid-web-native" report (verified 2026-12-09)

### 1. Corrections
- **jellyfin-androidtv is not "Java ~60% / Kotlin ~40%".** Upstream is Kotlin 69.7% today; the 60/40 figure came from an old fork page. Latest release v0.20.2, about 7 Dec 2026 (shields: "last monday"). HIGH. https://img.shields.io/github/languages/top/jellyfin/jellyfin-androidtv.json
- **jellyfin-android's player bridge is confirmable, and it is not the "transparent web UI over video" pattern.** (HIGH)
  - It bundles Media3 1.11.1 (exoplayer, hls, session, cast), Jellyfin's ffmpeg decoder and libass. https://raw.githubusercontent.com/jellyfin/jellyfin-android/master/gradle/libs.versions.toml
  - `bridge/NativePlayer.kt` is a `@JavascriptInterface` class; `isEnabled()` is true only when the user setting is `EXO_PLAYER`. `loadPlayer()` emits `LaunchNativePlayer`, handled by `supportFragmentManager.addFragment<PlayerFragment>(args)`, i.e. a separate native player screen. https://raw.githubusercontent.com/jellyfin/jellyfin-android/master/app/src/main/java/org/jellyfin/mobile/events/ActivityEventHandler.kt
- **"jellyfin-android ships on Play, so a WebView wrapper passes TV review" does not follow.** Its manifest has no `LEANBACK_LAUNCHER`, no leanback feature and no banner, so it is never reviewed as a TV app. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin-android/master/app/src/main/AndroidManifest.xml
- **Official jellyfin-tizen: HTML5 video, not AVPlay.** HIGH that AVPlay is absent from `tizen.js`, MEDIUM that the official app therefore relies on jellyfin-web's HTML5 player.
  - `tizen.js` has no `avplay`; it declares `htmlvideoautoplay` and uses `webapis` only for panel-resolution checks. https://raw.githubusercontent.com/jellyfin/jellyfin-tizen/master/tizen.js
  - AVPlay exists only as "experimental" in a community build variant (OSA). https://github.com/jeppevinkel/jellyfin-tizen-builds
- **Litefin is at v2.10.0 (20 Nov 2026), not v2.0.20 (18 Oct).** It ships four Tizen build tiers (Modern, Normal, Legacy, Ultra-Legacy) reaching back to "Tizen 2.3+ … Chromium 32+", and v2.10.0 adds tunneled playback. HIGH. https://github.com/MoazSalem/litefin/releases
- **"Experimental Tizen" in Moonfin-Core is not supported.** The repo has no `tizen/` directory (android, ios, linux, macos, tvos, web, windows only), and the current org profile omits the phrase. https://github.com/Moonfin-Client/Moonfin-Core
- **Moonfin org profile contradicts the Smart-TV repo.** The profile says Smart-TV is "built with React/Enact/Sandstone"; `package.json` 3.1.1 shows `solid-js`, `@solidtv/solid`, `@solidtv/renderer`. The report's SolidTV claim is right and the profile is stale. https://raw.githubusercontent.com/Moonfin-Client/Smart-TV/main/package.json
- **TV-G6 wording:** apps "must support both 32- and 64-bit architectures" plus 16 KB pages (from 1 Aug 2026).

### 2. Confirmed
- Moonfin-Core is Dart 92.2%, GPL-3.0 (LICENSE is GPLv3; profile says "GPL v3 or later"). https://github.com/Moonfin-Client/Moonfin-Core
- Android TV, Google TV and Fire TV use Media3 only; phones default to Media3 with media_kit optional; Windows, Linux and web use media_kit; Apple uses AetherEngine. https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs
- v3.1.1 on 19 Nov, "Android TV and Android Mobile are now in one single APK" (140 MB); 3.0.0 on 30 Oct. https://github.com/Moonfin-Client/Moonfin-Core/releases
- Smart-TV: MPL-2.0, one WebGL canvas "with the video playing underneath it", AVPlay/Starfish, Samsung 2017+. https://github.com/Moonfin-Client/Smart-TV
- AndroidTV-FireTV repo returns 404. https://github.com/Moonfin-Client/AndroidTV-FireTV
- jellyfin-desktop: "Qt WebEngine and libmpv", Qt 6.11, v2.1.0-pre2 on 20 Nov. https://github.com/jellyfin/jellyfin-desktop/releases
- Play TV criteria TV-WB, TV-TR, TV-DP, TV-G1, TV-G5, TV-PS (minSdk ≤ 31), TV-BP and TV-CT in Tier 2, Engage in Tier 1; tiers added May 2026. https://developer.android.com/docs/quality-guidelines/tv-app-quality
- Samsung engine table (2026 = M130 … 2021 = M76; also 2020 = M69, 2017 = M47). https://developer.samsung.com/smarttv/develop/specifications/web-engine-specifications.html
- Amazon AWV on Fire OS 5+, no Chromium version given; the page dates from 29 Oct 2020, so it is stale. https://developer.amazon.com/docs/fire-tv/hybrid-apps-overview.html

### 3. Unverifiable
- Earlier Moonfin Android TV app as a jellyfin-androidtv fork: newreleases.io now titles that page "Moonfin-Client/tvOS 1.0.0" with Flutter text. Keep at MEDIUM/LOW.
- Litefin issue numbers (#684, #447, #229): not checked.
- Kotlin Slack thread: HTTP 429.
- Amazon FAQ "falls back to stock WebView": the page is only an index.
- Litefin's Android video-under-WebView layering: still undocumented.

### 4. Missed
- **Play has a hard memory criterion that hits WebView UIs: TV-ME (Tier 3).** On low-RAM TV devices total app memory "must not" exceed 280 MB (Anon+Swap + Graphics + File) on 1 GB devices, with ≤ 200 MB recommended for Anon+Swap + Graphics. This is the missing quantitative argument against a Chromium UI process on Android TV. HIGH. https://developer.android.com/training/tv/playback/memory
- **Samsung store acceptance is answered.** The official Jellyfin Tizen app (a jellyfin-web wrapper) has been in the Samsung TV store since about Feb 2026, 2021+ models only, after initially failing review. https://www.sammobile.com/news/jellyfin-app-samsung-tv-launched-plex-alternative/ Moonfin says neither the Samsung nor the LG store carries it yet. https://raw.githubusercontent.com/Moonfin-Client/.github/main/profile/README.md
- **Flutter + Media3 passes TV store review.** Moonfin is on Google Play (including Android TV), the Amazon Appstore and the App Store (same profile README).
- **Fire TV is splitting.** New sticks (4K Select, 2026 Stick HD) run Vega OS, where APKs do not run and sideloading is blocked, so an Android TV APK no longer covers new Fire TV sticks. Moonfin covers Vega from its web codebase. MEDIUM (press). https://9to5google.com/2025/09/30/amazon-fire-tv-android-vega-os-switch/
- **Compose-for-web on Tizen was never considered.** CMP web is Beta since 1.9.0 (Sept 2025). https://blog.jetbrains.com/kotlin/2025/09/compose-multiplatform-1-9-0-compose-for-web-beta/ No working Tizen example was found, and a Kotlin Slack snippet reports focus and key events failing in a TV WebView proof of concept. LOW, worth a spike.
