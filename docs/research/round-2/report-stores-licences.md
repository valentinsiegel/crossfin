## Store distribution and licensing report for cross-fin (researched 2026-12-09)

Confidence key: HIGH = read on the primary source this session; MEDIUM = secondary source or inference; LOW = unverified. Items marked "not found" were searched and not confirmed.

### Corrections to the earlier round
- **Moonfin-Core is GPL-3.0, "or later".** The repo LICENSE file is GPLv3 and the README says "version 3 or any later version" (HIGH): https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/README.md and https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/LICENSE. A web-search summary of the GitHub org page said GPL v2. I found no primary-source support for that, so treat it as wrong.
- **Moonfin-Core is already on Google Play, F-Droid, Amazon Appstore, the iOS/tvOS/macOS App Store, the Microsoft Store, Flathub and Snap** (HIGH, same README). Its README does not mention Tizen. The Tizen/webOS app is the separate Moonfin Smart-TV repo.
- **Plezy** is GPL-3.0 (README) and is sold on the App Store ($5.99 US), Google Play and Amazon (MEDIUM): https://raw.githubusercontent.com/edde746/plezy/main/README.md. The AUR package says "GPL-3.0-or-later" (MEDIUM). It plays through mpv.
- **Fladder** is GPL-3.0 (HIGH): https://raw.githubusercontent.com/DonutWare/Fladder/develop/README.md. Its README lists Google Play and Flathub but no App Store, Microsoft Store or Tizen.
- **Swiftfin** is MPL-2.0 and ships on the App Store, with a TestFlight beta (HIGH): https://github.com/jellyfin/Swiftfin.

### Google Play (Android TV + mobile)
- **Personal developer accounts created after 2023-11-13 must run a closed test first.** The test needs at least 12 testers opted in continuously for 14 days. Then you click "Apply for production" and answer three questionnaire sections. Google says review is usually 7 days or less (HIGH): https://support.google.com/googleplay/android-developer/answer/14151465. I found no 2026 change to the numbers.
  - Practitioner claims that dropping below 12 resets the clock are not in Google's docs (LOW).
  - Organization accounts are not covered by the rule, but they need a D-U-N-S number (MEDIUM): https://www.choicely.com/blog/google-play-12-tester-rule.
- **Target API from 2026-08-31:** new apps and updates must target API 36 in general, but only API 34 for Android TV and XR. Existing apps need API 35 (TV: 34). An extension to 2026-11-01 can be requested (HIGH): https://developer.android.com/google/play/requirements/target-sdk. Today is past that date, so the rule is already live.
- **TV app quality criteria (updated May 2026)** (HIGH): https://developer.android.com/docs/quality-guidelines/tv-app-quality
  - Tier 3 "TV Ready" is the minimum for review.
  - Manifest: a `CATEGORY_LEANBACK_LAUNCHER` activity, and touchscreen declared `required="false"`. Without these the app is not treated or reviewed as a TV app.
  - Launcher: a 320x180 banner containing the app name, plus an icon.
  - Navigation: full D-pad navigation, and Back returns to the TV home screen.
  - Playback: D-pad centre toggles play/pause, left/right seek, and the Play/Pause media key works. The screen must not enter Ambient Mode during active video playback. Video must pause when the user leaves the app.
  - Memory limits on low-RAM devices.
  - TV-PS: `minSdk` must be 31 or lower.
  - TV-G1: App Bundle (AAB) is mandatory.
  - TV-G6: from 2026-08-01, 32-bit and 64-bit ABIs plus 16 KB page-size support. This matters for bundled mpv/FFmpeg `.so` files; they must be rebuilt for 16 KB alignment.
  - TV-G5: provide test login credentials in Play Console, so the reviewers need a reachable Jellyfin demo server.
  - Tier 2 recommends Baseline Profiles, 4K assets and MediaSession voice. Tier 1 recommends the Engage SDK for continue-watching.
- **One listing can serve TV and mobile.** Upload separate form-factor artifacts, or one AAB with both. Google says a blocked TV artifact can hold up listing updates for other form factors, which is why Google suggests replacing it with an empty submission (HIGH, same page).
- Review specifics for media apps beyond the above: not found.

### Samsung TV Seller Office
- **Anyone with a Samsung Account can register. Every new member starts as a "Public Seller".** Public Sellers can launch TV apps in the United States only. To launch elsewhere you must become a Partner Seller. That needs an offline contract with Samsung HQ or a local subsidiary, then approval by a Samsung Content Manager (HIGH): https://developer.samsung.com/tv-seller-office/guides/membership/becoming-seller-office-member.html. The Seller Office guide mentions an "Individual" account type that needs no business registration number (MEDIUM): https://developer.samsung.com/tv-seller-office/guides/applications/entering-application-information.html.
- **Fees:** none mentioned (not found as a charge).
- **Privileges:** partner-level APIs are available only to partners, and using one without authorization is blocked at the pre-test step. Gated items include `sso.partner`, `billing`, `productinfo`, `adinfo` and `smartcontroller.microphone` (HIGH): https://developer.samsung.com/tv/distribute/launch-checklist. I did not find AVPlay, HLS or DRM listed as partner-gated. Whether AVPlay/DRM needs partner status is unconfirmed (LOW). Ask Samsung 1:1 support.
- **Package types:** `.wgt` for web apps, `.tpk` for Tizen .NET apps. Flutter-tizen registers as "Tizen .NET (TPK)".
- **Flutter-tizen publishing doc** (HIGH): https://github.com/flutter-tizen/flutter-tizen/blob/master/doc/publish-app.md
  - Build with `flutter-tizen build tpk --device-profile tv`.
  - Target only 2021-and-later model groups, because Flutter apps are not compatible with 2020 or older models.
  - Distributing outside the US needs a Partner Group.
  - Review "may take more than 4 weeks".
- **Submission needs:**
  - the signed package with `author-signature.xml`
  - the same Tizen ID and author certificate for updates
  - a description file, logo, background image and four screenshots
  - a privacy policy URL if personal data is collected
  - test credentials
  - an app title matching the manifest label
- **LG Content Store** and **Amazon Appstore (Fire TV):** not researched in depth. Moonfin and Plezy ship on Amazon with an APK, so a Fire TV build of the Android TV app is cheap (MEDIUM).

### Apple App Store and copyleft
- **VLC history:** VLC for iOS was pulled in January 2011 after a VideoLAN developer complained that Apple's terms conflict with the GPL (MEDIUM): https://thenextweb.com/news/apple-officially-pulls-vlc-from-the-app-store. Many commentators argue GPL and LGPL are structurally awkward with the App Store terms. That is opinion, not a legal finding.
- **Practice today:** Moonfin-Core (GPL-3), Plezy (GPL-3, paid) and Swiftfin (MPL-2) all ship on the App Store (HIGH for Moonfin/Swiftfin, MEDIUM for Plezy). They publish source and rely on the copyright holder's own distribution being allowed. For a sole copyright holder, shipping your own GPL code on the App Store is fine, because the licence binds others, not you. The real risk is third-party GPL contributors or dependencies whose authors have not granted an App Store exception. I found no sourced guidance on how these projects handled it. The legal status of third-party GPL code on the App Store is therefore LOW confidence, and a lawyer should check it.
- **Cleanest route for iOS:** MPL-2.0 or Apache-2.0 for your own code. Use dynamic or LGPL-compliant libraries and an LGPL-only mpv build (see below).
- **Cost:** $99 per year; no fee waiver for individuals; apps are removed if you do not renew (HIGH): https://developer.apple.com/help/account/membership/program-enrollment/. macOS notarization with a Developer ID also needs the paid program. I did not verify this on Apple's page (MEDIUM).

### Microsoft Store and macOS
- Individual Store accounts became free in 2025 (MEDIUM, no 2026 source): https://www.windowscentral.com/microsoft/windows-11/microsoft-store-drops-fees-for-individual-developers-apple-still-charges-usd99-per-year. Company accounts pay a one-time $99.
- The Store accepts MSIX and also MSI/EXE submissions (HIGH): https://learn.microsoft.com/en-us/windows/apps/publish/publish-your-app/msix/app-package-requirements. A Compose Desktop (JVM) app needs `createDistributable` output wrapped as MSIX with `makeappx`/`makepri`. The Store re-signs it. Community scripts and the library msstorelib exist (MEDIUM): https://slack-chats.kotlinlang.org/t/18892981/just-a-short-question-has-anybody-ever-published-a-compose-d. That is workable but fiddly; Flutter has an official MSIX flow and Moonfin ships on the Store.
- Compose Multiplatform's Gradle plugin handles macOS signing and notarization (MEDIUM): https://kotlinlang.org/docs/multiplatform/_llms/compose-native-distribution.txt.

### Licence matrix
| Component | Licence | Notes |
|---|---|---|
| jellyfin-androidtv | GPL-2.0 | The LICENSE file is GPLv2 and the GitHub badge says GPL 2.0 (HIGH). IzzyOnDroid says "or later" (MEDIUM), a SourceForge mirror says GPLv3 (LOW). Per-file headers not verified. Treat as **GPL-2.0-only until a header is checked**. |
| Wholphin | GPL-2.0 | The repo LICENSE file is GPLv2 (HIGH): https://raw.githubusercontent.com/damontecres/Wholphin/main/LICENSE. "Only vs or later" not verified. Play Store presence not found. |
| Moonfin-Core, Plezy, Fladder | GPL-3.0 (or later) | See corrections above. |
| Moonfin Smart-TV, Litefin, Streamyfin, Swiftfin | MPL-2.0 | Per the earlier round and the Swiftfin page. I did not verify Streamyfin and Litefin this round. |
| MediaMP, Media3 | Apache-2.0 | Per the earlier round and not re-verified. |
| libass | ISC | Per the task statement. |
| mpv | GPLv2+ by default; LGPLv2.1+ if built with `-Dgpl=false` | The mpv Copyright file warns the switch alone does not create an LGPL grant (HIGH): https://raw.githubusercontent.com/mpv-player/mpv/master/Copyright |
| FFmpeg | LGPL-2.1+ by default; GPL if GPL parts or `--enable-gpl` | Compliance steps include dynamic linking and shipping source (HIGH): https://www.ffmpeg.org/legal.html |
| jellyfin-sdk-kotlin | LGPL-3.0 | Per the earlier round. |

Legality rules of thumb (my analysis, not legal advice):
- GPL-2.0-only and GPL-3.0 code **cannot be combined** in one app, since GPLv2-only is incompatible with GPLv3. The exception is GPL-2.0-or-later code. This means androidtv or Wholphin code (GPL-2.0-only) cannot be mixed with Moonfin/Plezy/Fladder code (GPL-3).
- Apache-2.0 and MPL-2.0 code can go into a GPL-3 app. MPL-2.0 can go into a GPL-2.0 app only through its secondary-licence clause. Apache-2.0 is incompatible with GPL-2.0-only but fine in GPL-3.
- A permissively or MPL-licensed app can only embed LGPL libraries with dynamic linking, or by providing relinkable object files. Linking GPL builds of mpv or FFmpeg makes the whole app GPL.
- Reusing code from the GPL clients (androidtv, Wholphin, Moonfin-Core) makes the combined work GPL. **Copying their code is incompatible with a permissive app licence.**

### Jellyfin branding
- The name "Jellyfin" is reserved for the project and its official clients. Third parties may mention it descriptively ("a Jellyfin client"). The guidelines discourage names that combine "Jelly" or "fin" with another word, and "strongly encourage" a unique name (HIGH): https://jellyfin.org/docs/general/contributing/branding. **"cross-fin" falls under that "-fin" discouragement.** The listed community clients (Sailfin, Fintunes, Finer, Moonfin, Fladder) show it is tolerated in practice but not endorsed (MEDIUM).
- Do not use the Jellyfin logo or a rotated or embedded version. The colour gradient is allowed. A page I fetched says the guidelines may be outdated because of an ongoing rebrand. Name and logo are trademarks in CA, US, EU and CN (MEDIUM): https://jellyfin.org/docs/project/branding. For store listings, choose a non-"-fin" name and describe it as "a client for Jellyfin".

### Codec and patent notes
- FFmpeg is LGPL-2.1+ but, as the FFmpeg legal page puts it, patents are separate. Companies that make money from patented technology may owe fees (HIGH, https://www.ffmpeg.org/legal.html).
- The HEVC Advance pool licenses decoders in devices or software at first sale (HIGH): https://accessadvance.com/faq/.
- Dolby and DTS licensing for software decoders: not found. Android and Tizen platform decoders (MediaCodec, AVPlay) carry the vendor's licences, so prefer hardware and platform decoding. Dolby/DTS passthrough avoids bundling decoders. Bundle software HEVC, AC-3, E-AC-3 or DTS decoders only after checking, since a free app has little exposure (MEDIUM, inference).

### Recommended licence
**MPL-2.0 for the new app's own code** (file-level copyleft):
- It can embed Apache-2.0 libraries (Media3, MediaMP) and dynamically linked LGPL libraries.
- Its code can be reused by GPL-3 projects, and it matches Swiftfin and the Moonfin TV app.
- It is store-friendly. Swiftfin proves that on the App Store.

Fallback if you want to reuse GPL client code: GPL-3.0-or-later, which is what Moonfin and Plezy do, but then no GPL-2.0-only code can be imported. Apache-2.0 is also an option if you want maximum permissiveness. It would exclude GPL code reuse and would make jellyfin-sdk-kotlin (LGPL-3.0) a dynamic dependency.

Practical rules:
- Do not copy androidtv or Wholphin code.
- Build mpv, if used, with `-Dgpl=false` and FFmpeg as LGPL, and link them as shared libraries.
- Prefer Media3 (Apache-2.0) as the default Android engine.
- Keep jellyfin-sdk-kotlin as an unmodified dynamic LGPL dependency.

### Store-readiness checklist (in order)
1. **Sideload and F-Droid/GitHub:** pick a licence and a name that avoids "Jellyfin" and "-fin"; sign with a stable key; produce an APK per ABI.
2. **Google Play:** create a personal developer account; run a closed test with at least 12 testers for 14 days; set a leanback launcher, banner and touchscreen `required=false`; ship an AAB with 64-bit and 16 KB support; set `minSdk` to 31 or lower and a `targetSdk` that meets the rules (34 for TV, 36 for mobile); provide test credentials and a demo server; add a privacy policy; add TV screenshots.
3. **Amazon Appstore:** reuse the Android TV APK; Fire TV review specifics were not researched.
4. **Microsoft Store:** MSIX built from `createDistributable`; free individual account (verify the fee at signup).
5. **macOS:** Developer ID signing and notarization, which needs the $99 Apple program.
6. **iOS:** the same $99 Apple program; use a LGPL-compliant or permissive stack; add a privacy policy and test credentials.
7. **Samsung Tizen:** register at the Seller Office (a Public Seller can launch in the US only); package a `.wgt`, or a `.tpk` for Flutter (2021 and later models only, review about 4+ weeks); confirm with Samsung 1:1 whether AVPlay or HLS needs partner status; seek Partner Seller status for other countries.
8. **LG Content Store:** not researched.

---
# Fact-check

## Fact-check of "stores-licences" (checked 2026-12-09)

### 1. Corrections
- **Wholphin is on the stores** (HIGH). The report says "Play Store presence not found", but the README links Google Play (`com.github.damontecres.wholphin`) and Amazon Appstore, and targets Android TV and Fire TV: https://raw.githubusercontent.com/damontecres/Wholphin/main/README.md. The Play listing resolves: https://play.google.com/store/apps/details?id=com.github.damontecres.wholphin. So a Compose-TV + Media3 + mpv client has already passed TV review.
- **Wholphin adapts jellyfin-androidtv code** (HIGH). Its acknowledgements say the direct-play device-profile code is adapted from the official client (same README). That explains its GPL-2.0 licence and is exactly the code cross-fin would be tempted to copy.
- **Microsoft Store company accounts are also free** (HIGH). The report says a one-time $99. Microsoft Learn (updated 2026-10-29) says "no registration fees for either account type", only through the storedeveloper.microsoft.com flow; other entry points show the legacy flow: https://learn.microsoft.com/en-us/windows/apps/publish/partner-center/open-a-developer-account
- **Jellyfin trademark and rebrand claims have no source** (HIGH that the source is missing). The cited https://jellyfin.org/docs/project/branding returns 404. The live page https://jellyfin.org/docs/general/contributing/branding has no trademark-registration text and no rebrand note. The naming rules themselves are confirmed (see below).
- **Swiftfin's App Store precedent is stronger than stated** (HIGH for the engines). Swiftfin plays through MPV (default) and AVPlayer, not VLCKit: https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md. I did not check which mpv build (LGPL or GPL) it ships.
- **mpv LGPL mode costs little on the target platforms** (HIGH). `-Dgpl=false` drops only X11 output, OSS, VDPAU, JACK, DVD/CDDA/DVB, caca and legacy Direct3D: https://raw.githubusercontent.com/mpv-player/mpv/master/Copyright

### 2. Confirmed
- Moonfin-Core is GPL-3.0-or-later, on Play, F-Droid, Amazon, App Store, Microsoft Store, Flathub and Snap, with no Tizen mention: https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/README.md
- Moonfin Smart-TV is MPL-2.0; the Moonfin server plugin is GPL-3.0: https://github.com/Moonfin-Client
- Google Play closed test: accounts created after 2023-11-13, 12 testers, 14 consecutive days, review about 7 days: https://support.google.com/googleplay/android-developer/answer/14151465
- Target API from 2026-08-31: 36 in general, 34 for Android TV and XR, extension to 2026-11-01: https://developer.android.com/google/play/requirements/target-sdk
- TV quality criteria (TV-PS minSdk 31 or lower, TV-G1 AAB, TV-G5 credentials, TV-G6 32+64-bit and 16 KB from 2026-08-01, TV-DB, TV-BU, the empty-submission FAQ, May 2026 tiers): https://developer.android.com/docs/quality-guidelines/tv-app-quality
- Samsung Public Seller is US-only; Partner needs an offline contract; no fee mentioned: https://developer.samsung.com/tv-seller-office/guides/membership/becoming-seller-office-member.html
- Samsung "Individual" account type, four screenshots, test accounts per model group: https://developer.samsung.com/tv-seller-office/guides/applications/entering-application-information.html
- Samsung partner-gated privileges; AVPlay, DRM and HLS are not mentioned: https://developer.samsung.com/tv/distribute/launch-checklist
- flutter-tizen: TPK registered as Tizen .NET, 2021+ models, review over 4 weeks: https://raw.githubusercontent.com/flutter-tizen/flutter-tizen/master/doc/publish-app.md
- jellyfin-androidtv README says "GPL 2.0" and a sampled source file has no header; the same holds for Wholphin (GPLv2 LICENSE, no "or later" notice). Treating both as GPL-2.0-only is the right conservative reading: https://raw.githubusercontent.com/jellyfin/jellyfin-androidtv/master/README.md, https://raw.githubusercontent.com/damontecres/Wholphin/main/LICENSE
- jellyfin-sdk-kotlin is LGPL-3.0, "currently available for the JVM and Android": https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/README.md
- Swiftfin and Streamyfin are MPL-2.0 and on the App Store: https://github.com/jellyfin/Swiftfin, https://github.com/streamyfin/streamyfin
- Plezy is GPL-3.0, on App Store, Play, Amazon and Microsoft Store, and now supports Jellyfin: https://github.com/edde746/plezy
- Fladder is GPL-3.0, with Play and Flathub only: https://github.com/DonutWare/Fladder
- MediaMP source is Apache-2.0 (0.6.0), but its bundled mpv runtimes carry their own licences, including GPL-3.0 on Linux and LGPL-2.1+ elsewhere: https://github.com/open-ani/mediamp
- Apple: $99 per year, and individuals are excluded from fee waivers: https://developer.apple.com/help/account/membership/fee-waivers/
- Branding: "[word]fin" names are discouraged and a unique name is "strongly" requested: https://jellyfin.org/docs/general/contributing/branding

### 3. Unverifiable
- Plezy's $5.99 price and the AUR "or-later" label (the README lists no price).
- Whether AVPlay or DRM needs Samsung partner status.
- Litefin's Tauri v2 claim (MPL-2.0 is confirmed in search results only): https://github.com/MoazSalem/litefin
- The VLC 2011 history, the HEVC Advance claim and the Compose Desktop MSIX tooling were not re-checked.

### 4. Missed
- **Android developer verification affects the "sideload first" plan** (HIGH): https://developer.android.com/developer-verification and https://developer.android.com/developer-verification/guides/faq
  - Enforcement began 2026-09-30 for participating stores in Brazil, Indonesia, Singapore and Thailand; global rollout is planned for 2027.
  - Unregistered packages will then install only through ADB or the user's one-time "advanced flow", which has a 24-hour wait.
  - A free limited-distribution account covers up to 50 authorised devices with no government ID; full distribution costs $25 with ID.
  - Non-Play enforcement currently covers mobile and tablet only. TV is "recommended to register".
  - Losing the signing key blocks registration. Register the package name and key early.
- **The companion server plugin cannot be permissive or closed** (HIGH for the licence, my inference for the consequence). `Jellyfin.Controller` is published as `GPL-3.0-only`: https://raw.githubusercontent.com/jellyfin/jellyfin/master/MediaBrowser.Controller/MediaBrowser.Controller.csproj. The plugin binary is therefore GPL-3.0. MPL-2.0 source files are compatible, but the plugin repo should be licensed separately from the client.
- **Fire TV is not simply "reuse the APK"** (MEDIUM). Amazon says all Fire TV Sticks from the 4K Select onward run Vega OS (Linux, React Native or web apps, Appstore-only, no APKs): https://www.aftvnews.com/tag/sideload/. Whether Fire OS TVs and the Cube continue was not confirmed.
