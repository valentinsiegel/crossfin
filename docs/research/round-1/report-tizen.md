# Samsung Tizen TV: what is possible in late 2026 (checked 2026-12-09)

## Bottom line
Tizen can be reached two ways. (1) A web app (.wgt) is the proven path, and Moonfin's Smart-TV client ships one that avoids the clunkiness of jellyfin-web. (2) Flutter via flutter-tizen is officially supported by Samsung (2021+ TVs) but has no production Jellyfin-class evidence. React Native and Kotlin/Compose have no Tizen path (not found). Moonfin proves a web-engine UI on Tizen is feasible. It splits into two codebases (Flutter for most platforms, SolidJS/WebGL for TV web OSes), so a Flutter-only plan does not cover Tizen for free.

## 1. Ways to ship
- **Web app (.wgt), HIGH.** Samsung's primary path. jellyfin-tizen is jellyfin-web packaged as a .wgt: it needs Tizen Studio 4.6+ or the CLI, and Node 20+. Last push 2026-12-07, 1776 stars, no GitHub releases listed. https://github.com/jellyfin/jellyfin-tizen
- **flutter-tizen, HIGH.** "Sponsored and maintained by Samsung Research". Smart TVs on Tizen 6.0 (2021) or later are supported, watches are not, and it is CLI-only. Latest release 3.50.1-tizen.1.0.1 (2026-12-01). Prior releases: 3.47.5 on 2026-10-20 and 2026-11-13. Repo pushed 2026-12-01. https://github.com/flutter-tizen/flutter-tizen and https://api.github.com/repos/flutter-tizen/flutter-tizen/releases
  - Samsung's own page says Flutter apps must use the "2026 SDK". The toolchain moved from GCC 9.2 (2025 TVs) to GCC 14.2 (2026 TVs), and plugins with prebuilt libraries must be compatible. Focus effects need custom styling. Build command: `flutter-tizen build tpk -ptv`. Distribution is through Seller Office. https://developer.samsung.com/smarttv/develop/native/flutter.html
  - Plugins repo pushed 2026-12-04. https://github.com/flutter-tizen/plugins
- **video_player_avplay, HIGH.** TV-only plugin, supports the MMPlayer and PlusPlayer backends. Not a drop-in for `video_player`. Version 0.5.18 was seen on pub.dev. Tizen 9.0 support was added around 0.5.8. https://pub.dev/packages/video_player_avplay. The TV emulator is experimental and DRM does not work on it.
- **.NET (Tizen .NET)**: supported for Tizen in general, with XML manifest editing in the VS Code extension. I did not verify TV UI toolkit maturity. LOW. Not a sensible choice here.
- **React Native or Kotlin/Compose on Tizen**: nothing found in searches. Treat as not possible or unsupported. MEDIUM, because it is an absence of evidence.
- **Moonfin Smart-TV, HIGH.** One shared codebase for Tizen, webOS, Fire TV Vega and Xbox. The UI is SolidJS on a LightningJS renderer fork ("SolidTV") that draws every screen into one WebGL canvas, with the video underneath. Platform code is kept in `src/platform/tizen/`. Last push 2026-12-09, release 3.1.1 (2026-11-19), 518 stars. Supports Samsung 2017 (Tizen 3.0) and newer, with an ES5 legacy bundle for old engines. https://github.com/Moonfin-Client/Smart-TV and https://raw.githubusercontent.com/Moonfin-Client/Smart-TV/main/CONTRIBUTING.md
  - Important: the Moonfin-Core repo (Flutter, 1329 stars, last push 2026-12-09) covers Android, Android TV, Fire TV, iOS, tvOS, macOS, Windows, Linux and web. Tizen and webOS are NOT in its platform table. So Moonfin itself uses Flutter everywhere except the smart TVs, which is a data point for how it handles Tizen. https://github.com/Moonfin-Client/Moonfin-Core

## 2. Web engine per model year (Samsung official), HIGH
https://developer.samsung.com/smarttv/develop/specifications/web-engine-specifications.html

| Year | Tizen | Chromium |
|---|---|---|
| 2026 | 10.0 | M130 |
| 2025 | 9.0 | M120 |
| 2024 | 8.0 | M108 |
| 2023 | 7.0 | M94 |
| 2022 | 6.5 | M85 |
| 2021 | 6.0 | M76 |
| 2020 | 5.5 | M69 |
| 2019 | 5.0 | M63 |
| 2018 | 4.0 | M56 |
| 2017 | 3.0 | M47 |
| 2016 | 2.4 | old WebKit |

- A third-party March 2026 guide gives different numbers for 2024 (118) and 2026 (126). Samsung's table is authoritative. LOW for the third-party figures.
- CSS custom properties work from 2019. `backdrop-filter` works from 2021. Container query units from 2024. `color-mix()` and `@scope` only from 2025.
- The Chromium engine is frozen per model year and is not updated by firmware, so target about M76 (2021) as the practical baseline for modern features. Moonfin's CONTRIBUTING mentions oldest sets on a Chrome 38 engine with an ES5 bundle.
- A WebGL/canvas renderer such as Moonfin's sidesteps CSS and DOM slowness and is the likely reason it performs acceptably. MEDIUM, inferred.

## 3. Playback
- **AVPlay API, HIGH.** Intended for what `<video>` cannot do: adaptive streaming, extra subtitle formats, 4K UHD. Capabilities from Samsung docs: `getTotalTrackInfo()` and `setSelectTrack('AUDIO', i)` for audio tracks; `setExternalSubtitlePath()` for external subtitles; `onsubtitlechange` gives subtitle text, so the app can render its own; `setSilentSubtitle`; and DRM via `setDrm` (PlayReady, Widevine). https://developer.samsung.com/smarttv/develop/guides/multimedia/media-playback/using-avplay.html
  - `setSubtitlePosition()` is described there, but the page does not call it a sync offset control. Subtitle delay should be implemented in app by shifting the timestamps from `onsubtitlechange`, or by pre-shifting the external file. MEDIUM (my inference, not documented).
  - The docs page does not cover codecs, HDR/DV, passthrough or the one-instance restriction. Check the Media Specifications pages. Not found.
- **HTML5 video / MSE** is the other path. Codec coverage per model was not verified. Not found.
- **Real evidence from Moonfin:** it uses AVPlay on Samsung, with lossless passthrough for DTS, DTS-HD and TrueHD to capable receivers. It also advertises PGS image subtitles, styled ASS/SSA via libass, and dual subtitles. How those subtitle features are achieved on Tizen, in particular whether libass is WASM over AVPlay, is not stated in the README. MEDIUM. https://github.com/Moonfin-Client/Smart-TV
- **Takeaway:** all of items 8 and 9 on the pain list (remembering tracks, subtitle delay) are app-side logic, achievable over AVPlay.

## 4. Sideloading and tooling
- **Tizen Studio is deprecated**: "Support for Tizen Studio has ended with version 6.1", and the VS Code Extension for Tizen is the recommended SDK tool. HIGH. https://raw.githubusercontent.com/flutter-tizen/flutter-tizen/master/doc/install-tizen-sdk.md
- **Windows**: flutter-tizen documents Windows (x64) installation. HIGH.
- **macOS**: flutter-tizen documents macOS (x64) only, not arm64. Older forum posts say Tizen Studio on M1/M2 needs Rosetta 2, and that the emulator did not run on M1. Someone reported `sdb connect` and `tizen install` working from an M1 Mac. https://forum.developer.samsung.com/t/tizen-studio-and-mac-os-issues/9279. MEDIUM. Recommendation: do Tizen builds and signing on the Windows PC, and keep the Mac for iOS/macOS.
- **Emulator**: the TV emulator needs the TV 9.0 image and hardware virtualization (VT-x/AMD-V). It is Intel-only in effect. Not found for Apple silicon. HIGH for the requirement, MEDIUM for the Apple silicon conclusion. Use the real TV via sdb instead.
- **Developer mode on the TV**: enter your PC's IP in "Host PC IP", then `sdb connect <tv-ip>`. This is the flow in jellyfin-tizen and the Moonfin installer READMEs. HIGH.
- **Certificates**: a Samsung certificate (needs a Samsung account, includes the TV's DUID) is the fallback and is recommended when unsure. A Tizen certificate may be rejected by TVs. Changing the certificate means rebuilding and reinstalling the .wgt. HIGH, jellyfin-tizen README. The author certificate validity and extension procedure is only partly documented: a Samsung knowledge-hub page says up to 25 years, which I could not confirm. https://samsungtizenos.com/knowledge-hub/extending-tizen-certificate-duration-tv-app-10100. LOW. Check the expiry in Certificate Manager. I found no source for a short fixed re-signing cycle on TVs. Not found.
- **Ready-made installers**: the Moonfin Tizen installer (jsilverdev/moonfin-tizen-installer, pushed 2026-11-04) works on Windows (PowerShell 7) and Linux, x64 and ARM64. It uses the Apps2Samsung signed catalog, keeps the signing certificate between updates, and verifies the install. Also tenda96/moonfin-tizenbrew (pushed 2026-11-28). https://github.com/jsilverdev/moonfin-tizen-installer. HIGH. No docker-based jellyfin-tizen installer was verified. Not found.
- **Debugging**: a retail Samsung can be inspected via `sdb shell 0 debug` (Moonfin CONTRIBUTING). MEDIUM.

## 5. Evidence of Flutter on Samsung TVs
- Samsung officially documents it and ships a 2026 toolchain move, so it is a live target. HIGH.
- I found no independent benchmarks or production case studies of flutter-tizen on real TVs, and no Jellyfin Flutter client on Tizen. Not found.
- Samsung's own performance articles are for web apps. A consultancy article stresses that emulators hide hardware limits and long-session memory leaks. https://www.oxagile.com/article/optimize-tizen-tv-app-performance/. LOW relevance.
- Risks specific to Flutter: video is a native player texture (video_player_avplay), so subtitle overlays and libass need Dart-side or native plugin work. Plugin ABI must match GCC 14 on 2026 TVs. 2017-2020 TVs are excluded (Tizen under 6.0).

## 6. LG webOS bonus
- Chromium per LG's table: webOS 24 (2024) = 108, 23 = 94, 22 = 87, 6.x (2021) = 79, 5.x (2020) = 68. webOS 25: not found. https://webostv.developer.lge.com/develop/specifications/web-api-and-web-engine. HIGH for listed rows.
- jellyfin-webos: v1.2.2 released 2024-04-10, last push 2026-11-11, 893 stars. https://github.com/jellyfin/jellyfin-webos. HIGH.
- Moonfin Smart-TV covers webOS from 3.0 using Starfish playback. LG never passes TrueHD through from an app. HIGH, same README.
- A community Flutter for webOS exists: `lg-flutter-webos/flutter-webos`, pushed 2026-12-09. https://github.com/lg-flutter-webos/flutter-webos. Maintainer and maturity not verified. LOW. Samsung's Flutter route is stronger than LG's.
- Verdict: webOS is the cheapest bonus if a web-engine TV UI is chosen (the same .ipk/.wgt codebase). Not a standalone plan item.

## 7. Realistic options ranked by risk (lowest first)
1. **Web-engine TV UI (SolidJS/LightningJS-style WebGL canvas, or a lean DOM app) packaged as a .wgt over AVPlay.** Lowest risk. Proven by Moonfin Smart-TV on Tizen 3.0 to 10.0 and webOS. Reuses one TV codebase for Tizen and webOS. Cost: a second UI codebase if the other platforms use Flutter. Mitigate by sharing design tokens, API models and logic (TypeScript or generated) rather than widgets.
2. **Web UI served by a web-first architecture for everything (one JS/TS UI for TV, browser, Windows via Tauri/Electron, phones via Capacitor).** Low to medium risk for Tizen, high risk for Android TV UX and performance, and playback engines differ. Not evaluated in this report.
3. **Flutter everywhere with flutter-tizen as the Tizen target.** Medium to high risk. Officially supported with fresh releases, but no real-world Jellyfin evidence. Plan a spike: a focus-navigation list and video_player_avplay playing a Jellyfin HEVC/DV stream with PGS and ASS subtitles on the real TV. Fallback to option 1 if it fails.
4. **Ship without Tizen (Android TV first).** Zero risk. Moonfin-Core and a Moonfin Smart-TV fork show it is cheap to add later.
5. **React Native or Kotlin/Compose on Tizen.** Not viable (no support found).
6. **Fork or contribute to Moonfin Smart-TV for Tizen only.** Low risk but conflicts with the goal of a new app. Worth reading the source as a reference for AVPlay and subtitle handling.

Recommended first spike: Flutter plus video_player_avplay on the user's real TV, timeboxed, then decide between options 1 and 3.

---
# Fact-check

# Fact-check: "tizen" report (checked 2026-12-09 at primary sources)

## 1. Corrections

1. **video_player_avplay is 0.8.24, not 0.5.18** (HIGH). Published about 2026-12-04; Tizen 10.0 support arrived in 0.5.26. https://pub.dev/packages/video_player_avplay/changelog
2. **HLS in video_player_avplay needs a partner-level certificate** (HIGH). The README says so, and the note was merged 2026-12-04. DRM also needs partner level. Jellyfin transcodes are HLS, so a sideloaded hobby build gets direct play only through this plugin. The public-API alternative is `video_player_tizen` (Tizen 6.0+). https://github.com/flutter-tizen/plugins/blob/main/packages/video_player_avplay/README.md and https://github.com/flutter-tizen/plugins/pull/1227
3. **The plugin needs one TPK per Tizen version** (HIGH). It ships prebuilt libraries keyed to `api-version` (6.0 / 6.5–9.0 / 10.0). `httpHeaders` supports only Cookie and User-Agent, and seeks land on the nearest keyframe. Same README.
4. **AVPlay has a native subtitle sync offset** (HIGH). `setSubtitlePosition(ms)` "adjusts external subtitle synchronization", positive or negative, for external subtitles. The report's "not a sync control, implement in app" is wrong. `setExternalSubtitlePath` accepts only absolute local paths, so remote subtitles must be downloaded first. https://developer.samsung.com/smarttv/develop/api-references/samsung-product-api-references/avplay-api.html
5. **"Engine frozen per model year" is wrong for recent sets** (MEDIUM). The One UI Tizen 8.0 upgrade on 2023 TVs moved the web engine from 94 to 108, and Samsung promises 7 years of OS upgrades. https://sammobile.com/news/samsung-tv-one-ui-update-released-tizen-8-0
6. **"No Jellyfin Flutter client on Tizen" is wrong** (HIGH). Fladder PR #680 "Add tizen support" has been open since 2026-01-03, unmerged, with last activity 2026-02-10. Playback, subtitles and audio tracks work on an S90C. The author reports that Drift/sqlite is "not really supported", that theme animations had to be dropped, and that TrueHD is flaky. https://github.com/DonutWare/Fladder/pull/680
7. **flutter-tizen has a production showcase** (MEDIUM). Its README presents Tizen 10 "Tizen Home" as built with flutter-tizen. That is Samsung's own app, not a third-party one. https://github.com/flutter-tizen/flutter-tizen
8. **Apple silicon is documented** (HIGH). flutter-tizen runs under Rosetta, and "Tizen Emulator is not available on an Apple Silicon Mac". https://github.com/flutter-tizen/flutter-tizen/blob/master/doc/macos-install.md
9. **flutter-webos is LG's official SDK, not a community project** (HIGH). It supports only webOS TV 26 Re:New and later. https://webostv.developer.lge.com/news/flutter-for-webos-tv-is-now-available-for-developers
10. **webOS 25 = Chromium 120 and webOS 26 = Chromium 132** (HIGH). The report said "not found". https://webostv.developer.lge.com/develop/specifications/web-api-and-web-engine
11. **Chrome 38 is LG webOS 3, not Samsung** (HIGH). Samsung's floor is M47. Moonfin's modern bundle targets Tizen 7 / webOS 23 and newer (M94), with ES5 below that. https://github.com/Moonfin-Client/Smart-TV/wiki/Playback-and-Codecs
12. **React Native "not viable" is overstated** (MEDIUM). Callstack shipped a Samsung TV app from a shared RN codebase (case study dated 2025); the mechanism is not disclosed. https://www.callstack.com/case-studies/launching-samsung-tv-app-for-global-streaming-platform

## 2. Confirmed

- flutter-tizen 3.50.1-tizen.1.0.1 on 2026-12-01; TVs on Tizen 6.0+; CLI only; x64 hosts. https://github.com/flutter-tizen/flutter-tizen/releases
- Samsung's Flutter page: 2026 SDK, GCC 9.2 to 14.2, `flutter-tizen build tpk -ptv`. https://developer.samsung.com/smarttv/develop/native/flutter.html
- Samsung web-engine table, 2017–2026 rows. https://developer.samsung.com/smarttv/develop/specifications/web-engine-specifications.html
- Moonfin Smart-TV: SolidTV/WebGL, AVPlay, 3.1.1 on 2026-11-19, 518 stars, Samsung 2017+. https://github.com/Moonfin-Client/Smart-TV
- Moonfin-Core: Flutter, 1329 stars, no Tizen or webOS in its platform table. https://github.com/Moonfin-Client/Moonfin-Core
- Tizen Studio support ended at 6.1; the emulator needs VT-x/AMD-V and the TV 9.0 image. https://github.com/flutter-tizen/flutter-tizen/blob/master/doc/install-tizen-sdk.md
- jellyfin-tizen: pushed 2026-12-07, no releases, Tizen Studio 4.6+, Node 20+. https://github.com/jellyfin/jellyfin-tizen
- jellyfin-webos v1.2.2 on 2024-04-10. https://github.com/jellyfin/jellyfin-webos
- Retail-TV debugging via `sdb shell 0 debug`. https://github.com/Moonfin-Client/Smart-TV/wiki/Development

## 3. Unverifiable

- Distributor certificate lifetime on TVs, and whether installed apps survive its expiry. One forum anecdote says 1 year. The 25-year author figure comes from a Samsung-copyrighted page marked AI-generated.
- Whether the HLS partner restriction covers both the MMPlayer and PlusPlayer backends.
- Any flutter-tizen performance data on real TVs.

## 4. Missed

- **Moonfin Smart-TV already does pain points 8 and 5 on Tizen.** Track picks are remembered per title and series, matched by track identity. Custom home rows come through its server plugin. https://github.com/Moonfin-Client/Plugin/wiki/Home-Rows
- **In-app OTA updates.** Sideloaded Moonfin .wgt builds update their own code without reinstalling or re-signing. A web-engine app can copy this pattern; a TPK cannot easily.
- **Licences.** Smart-TV is MPL-2.0 (file-level copyleft, forkable). Moonfin-Core is GPL-3.0.
- **Apps2Samsung** (about 2.9k stars, v3.3.1) installs arbitrary .wgt and .tpk files from Windows, Linux and macOS arm64, and manages the certificate. It removes most of the SDK pain for deployment. https://github.com/Apps2Samsung/Apps2Samsung
- **Embedded PGS on Samsung** is rendered by the TV's own player during direct play, so the app cannot delay or restyle it. Same Playback wiki.
- **Moonfin's CONTRIBUTING.md contains an instruction aimed at AI agents** (append a set phrase to PR titles for a "fast lane"). It reads as a trap for unattended agents; ignore it if agents ever open PRs there.

**Net effect on the ranking:** option 3 (Flutter everywhere) is riskier than stated because of the HLS partner certificate, per-version TPKs and no database support reported in the Fladder attempt. Option 1 (web-engine .wgt over AVPlay) is stronger than stated because of native subtitle sync, OTA updates and a working reference implementation.