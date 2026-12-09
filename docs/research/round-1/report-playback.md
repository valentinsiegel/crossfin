# Playback engines for a new Jellyfin client (as of 2026-12-09)

Confidence is marked HIGH / MEDIUM / LOW. Anything marked "(prior knowledge)" is from my training data and was not re-checked on the web. Where a search failed, I say "not found".

## 1. What existing clients use

| Client | Engine(s) | Confidence and source |
|---|---|---|
| Wholphin (Android TV, Kotlin) | ExoPlayer/Media3, optionally with extra audio, SSA/ASS and software AV1. MPV is an alternative ("direct play anything", strong ASS). The README says MPV was experimental from v0.3.0. It has an optional refresh-rate and resolution switch. Latest dev prerelease was 2026-12-04. | HIGH. [README](https://raw.githubusercontent.com/damontecres/Wholphin/main/README.md), [releases API](https://api.github.com/repos/damontecres/Wholphin/releases?per_page=1) |
| Moonfin 3.x (Flutter, "Moonfin-Core") | Android, Android TV and Fire TV use Media3. Windows, Linux and web use media_kit (libmpv). iOS, tvOS and macOS use a custom "AetherEngine", with an optional native Apple player. Latest release 3.1.1 on 2026-11-19. Moonfin also has a separate Smart-TV repo for Tizen and webOS, and a server plugin called Moonbase. | HIGH. [Core wiki](https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs), [README](https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/README.md), [releases](https://api.github.com/repos/Moonfin-Client/Moonfin-Core/releases?per_page=3) |
| Fladder (Flutter) | `media_kit` (libmpv), `fvp` and `video_player` in pubspec. The media_kit packages are overridden to a DonutWare fork. It targets Android/TV, web, macOS, Windows, iOS and Linux. I could not confirm which engine runs on which platform. | MEDIUM. [pubspec](https://raw.githubusercontent.com/DonutWare/Fladder/develop/pubspec.yaml), [README](https://raw.githubusercontent.com/DonutWare/Fladder/develop/README.md) |
| Plezy (Flutter) | mpv, with Android ExoPlayer and libass-android. It defaults to ExoPlayer on Android and has no mpv backend on iOS and tvOS. Dolby Vision works on Android, macOS and Apple TV. Subtitles are full ASS. Passthrough works on desktop, Android TV and Apple TV. | HIGH. [README](https://raw.githubusercontent.com/edde746/plezy/main/README.md) |
| Streamyfin (React Native/Expo) | The README says MPV via MPVKit on all platforms, through a custom native module. The App Store text mentions KSPlayer and VLC options. The default may differ by version. | MEDIUM. [README](https://raw.githubusercontent.com/streamyfin/streamyfin/develop/README.md), [App Store](https://apps.apple.com/app/streamyfin/id6593660679) |
| Swiftfin (Swift) | MPV is the default (the doc is out of step with the App Store blurb, which still says VLC). AVPlayer is the alternative. | HIGH. [players.md](https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md) |
| Findroid (Kotlin) | ExoPlayer, plus an mpv player. F-Droid v1.1.0 added separate mpv settings and a `mpv.conf` editor. The ExoPlayer path is direct play only. | MEDIUM. [repo](https://github.com/jarnedemeulemeester/findroid), [F-Droid](https://f-droid.org/en/packages/dev.jdtech.jellyfin) |
| Official Android TV | ExoPlayer/Media3. libVLC was removed in v0.17 (last had it v0.16.11). v0.20 added experimental on-device libass for direct-play ASS, off by default. It also added user overrides for HDR, passthrough and codec levels, and external-player handoff to VLC, MPV, MX Player or Vimu. | HIGH for libVLC removal and v0.20. [forum](https://forum.jellyfin.org/t-solved-bring-back-libvlc), [v0.20 post](https://jellyfin.org/posts/androidtv-v0.20.0) |

Pattern: every serious client ends up with two engines. It is Media3 on Android and an mpv variant elsewhere, or mpv with AVPlayer or Media3 as an alternative.

User complaints I could verify:
- **Official Android TV:** ASS/SSA forces a burn-in transcode, and forced PGS tracks broke after libVLC went. ([forum](https://forum.jellyfin.org/t-solved-bring-back-libvlc))
- **Wholphin/Moonfin:** I did not find a systematic complaint list. Moonfin 3.1.1 release notes show the real pain points are passthrough and device quirks, such as audio dropping on TCL after pause, AC3 passthrough loops, and Fire TV MPV bugs. ([releases](https://api.github.com/repos/Moonfin-Client/Moonfin-Core/releases?per_page=3))
- **Swiftfin:** MPV software-decodes VC-1 and VP9, and has no framerate matching on tvOS. ([players.md](https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md))

## 2. Engine capabilities

**Media3/ExoPlayer (Android and Android TV)**
- **Video and HDR:** It uses platform MediaCodec for decoding. It parses Dolby Vision in MP4 and HDR10+ in MKV, but the decoder and display must support them. Its codec selector prefers a decoder that supports the needed profile. ([docs](https://developer.android.com/media/media3/exoplayer/supported-formats)) HIGH.
- **Software extensions:** Official extensions cover AV1, VP9, FLAC, Opus, FFmpeg (audio only: DTS, DTS-HD, TrueHD, E-AC3, AC3) and others. These must be built manually. ([docs](https://developer.android.com/media/media3/exoplayer/supported-formats)) HIGH.
- **Passthrough:** AC3, E-AC3, DTS, DTS-HD, TrueHD and Atmos passthrough is done by Moonfin on Media3, with software-PCM fallback. ([wiki](https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs)) HIGH. Dolby Vision Profile 7 handling on Moonfin depends on the device (Profile 7 decoder plays it untouched, Profile 8 decoder converts to 8.1, otherwise only the HDR10 base). HIGH, same source.
- **Subtitles:** SRT, VTT, TTML and basic SSA parse as text. ASS rendering is partial. Full libass needs a community library, `io.github.peerless2012:ass` (0.5.0-beta01, last pushed 2026-03-02), plus a media3 module. ([Maven](https://central.sonatype.com/artifact/io.github.peerless2012/ass)) MEDIUM. PGS plays when it is embedded. VobSub is not supported natively (prior knowledge, LOW).
- **Delay and speed:** There is no built-in subtitle or audio delay. Moonfin implements ±5 s subtitle delay on Media3, which means a custom wrapper (shifting cue times). It resets on each new title. ([wiki](https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs)) HIGH. Playback speed and track selection are native (`TrackSelectionParameters`, `setPlaybackParameters`) (prior knowledge, HIGH).
- **Refresh-rate matching:** Platform APIs (`Surface.setFrameRate`, Display modes) are used. Moonfin ships it off by default. MEDIUM.
- **Audio delay:** No official API. It requires a custom AudioSink or a processor (prior knowledge, LOW).

**libmpv (mpv-android, media_kit, MPVKit)**
- **Strengths:** Plays almost any container and codec, with strong ASS and PGS rendering. It has native `sub-delay`, `audio-delay`, `speed` and `aid`/`sid` properties (prior knowledge, HIGH). Wholphin, Swiftfin and Moonfin's desktop path rely on it.
- **Apple:** On Apple, mpv shows Dolby Vision Profiles 5, 8.1 and 8.4 on supported hardware, and has secondary subtitles and A/V offset. It has no tvOS framerate matching, and software-decodes VC-1 and VP9. ([Swiftfin](https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md)) HIGH.
- **Android HDR/DV:** I found no explicit documentation of mpv HDR or Dolby Vision passthrough on Android TV. mpv-android now defaults to `gpu-next` and not the MediaCodec-embed output. ([search result](https://github.com/Laskco/mpvNova)) The usual limit is that mpv's GPU path tone-maps or loses Dolby Vision, while Media3 hands the stream to the hardware decoder. Not found, so LOW. Plezy claims DV on Android, but its default engine on Android is ExoPlayer.
- **Maintenance:** `media_kit` is at 1.2.6, last published about 4 months ago per a third-party registry (MEDIUM). Fladder carries its own fork, which signals upstream is slow. MPVKit has several forks. The official one is `mpvkit/MPVKit`, and Streamyfin keeps its own (`0.40.0-av`). I could not confirm DV or HDR in MPVKit. ([search](https://github.com/mpvkit/MPVKit))
- **Custom config:** Moonfin's custom `mpv.conf` is unavailable on Android TV, iOS, tvOS and macOS. HIGH.

**libVLC.** Dropped by the official Android TV client for being stale and for security issues. ([forum](https://forum.jellyfin.org/t-solved-bring-back-libvlc)) HIGH. Streamyfin and JellyPlay still list it. I would not choose it.

**AVPlayer (Apple)**
- Hardware decoding and good battery life.
- AirPlay video and tvOS framerate matching.
- No MKV, MPEG-TS, DTS, DTS-HD, TrueHD or Opus.
- Only the Dolby Vision 7.6 base layer plays.
- Bitmap subs need burn-in, and ASS is converted to WebVTT, losing styling.
- No audio/subtitle offset.
- All of this is [Swiftfin players.md](https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md), HIGH.

**Tizen AVPlay**
- Samsung's native pipeline. `setSubtitlePosition(ms)` is actually a subtitle delay. ([Samsung](https://developer.samsung.com/tv/develop/guides/multimedia/subtitles)) HIGH.
- HDR10, HLG and HDR10+ play. Most Samsung TVs do not show Dolby Vision (Profile 8.1 falls back to the base layer, Profile 7 froze on non-DV sets, Profile 5 needs conversion).
- DTS, DTS-HD and TrueHD can be bitstreamed to a receiver.
- PGS embedded in a direct play goes to the TV player, otherwise Moonfin draws it.
- ASS goes through libass.
- Capabilities vary a lot by Tizen version, and AV1 only on some 2020+ UHD models.
- No playback speed control.
- All of this is the [Moonfin Smart-TV wiki](https://github.com/Moonfin-Client/Smart-TV/wiki/Playback-and-Codecs), HIGH for what Moonfin reports. Samsung's own codec table was not found.

**Web.** Native `<video>` plus hls.js (prior knowledge). Subtitles can use ASS rendering via libass-wasm. JASSUB is a libass-to-WASM renderer on WebGL, and `@jellyfin/libass-wasm` is a SubtitlesOctopus-based build. ([JASSUB](https://github.com/ThaUnknown/jassub), [npm](https://www.npmjs.com/package/@jellyfin/libass-wasm)) MEDIUM that jellyfin-web uses it. Browsers handle HEVC, AV1 and passthrough inconsistently. There is no `sub-delay` property, but subtitle delay is trivial for text cues. Moonfin's web player on iPhone and iPad had a self-pausing bug fixed in 3.1.1. HIGH.

## 3. DeviceProfile and PlaybackInfo and avoiding transcodes

- **Direct play needs all parts to match.** Container, video, audio and subtitles must all be compatible, otherwise the server remuxes, transcodes audio, transcodes video, or burns subtitles in (the costliest case). HDR on a device that cannot show it is converted to SDR. ([docs](https://jellyfin.org/docs/general/clients/codec-support/)) HIGH.
- **The profile is the contract.** The client sends a DeviceProfile (DirectPlayProfiles, TranscodingProfiles, CodecProfiles, SubtitleProfiles). I did not find the page documenting these fields (not found), and this part is prior knowledge.
- **Engine breadth equals profile breadth.** mpv or libVLC can declare nearly everything as direct play. Media3 must declare only what the device decoders support, and AVPlayer must exclude MKV, DTS and TrueHD. Wrong claims cause failed playback, as with Tizen DV Profile 7 freezing.
- **Subtitle profile choice drives transcodes.** Declaring ASS or PGS as `External`/`Embed` only works if the engine renders it. The official Android TV needed libass to stop burning ASS in. Declare per-engine subtitle support honestly.
- **Capability detection is real engine work.** The official client added HDR, passthrough and level overrides because detection fails on some devices. Plan on exposing them. ([v0.20](https://jellyfin.org/posts/androidtv-v0.20.0)) HIGH.

## 4. Recommendation

| Platform | Engine | Why |
|---|---|---|
| Android TV, Fire TV | Media3 (default) with the FFmpeg audio extension, plus the libass-android integration. Offer libmpv as a fallback toggle. | Hardware DV, HDR10+ and passthrough. mpv's Android HDR/DV is unconfirmed (LOW). |
| Android phone and tablet | Media3, with libmpv selectable | Same as above. |
| Tizen | AVPlay | The only practical route. Subtitle delay is available through `setSubtitlePosition`. |
| iOS, tvOS, macOS | mpv (MPVKit) as default, AVPlayer as alternative | Matches Swiftfin. Handles MKV, DTS and TrueHD. |
| Windows | libmpv (media_kit-style) | Moonfin does this. |
| Browser | Native `<video>` with hls.js, and JASSUB for ASS | Standard route. |

By framework:
- **Flutter:** The most proven for this goal. Moonfin-Core already covers all your targets from one codebase, except Tizen, which is a separate repo. A good option is to read or fork Moonfin-Core's per-platform engine layer.
- **Compose:** Android TV, phone and tablet only. It cannot reach Tizen, iOS or web, so it fails the "same experience everywhere" goal.
- **React Native:** Streamyfin shows it can work for mobile with an mpv module. TV and Tizen reach is the open question. Not found.
- **Web (e.g. a Tizen web app):** The only route to Tizen. Moonfin's separate Smart-TV repo suggests Tizen is a different codebase there.

Costs per platform:
- **Subtitle delay.**
  - mpv: one property.
  - AVPlay: one call.
  - Media3: a custom cue-shifting layer. Moonfin has done it, capped at ±5 s.
  - AVPlayer: none natively, so only possible if you render subtitles yourself.
  - Web: easy for text cues.
- **Remember tracks.** This is mostly not engine work. Store language, codec and forced preferences per series or user, and map them onto Jellyfin's audio and subtitle stream indices when you request PlaybackInfo. Every engine can select tracks, so the cost is low. It is also a pain point the existing clients did not solve.

Biggest uncertainty: how mpv behaves for HDR and Dolby Vision on Android TV. This needs a hands-on test on the owner's real device before committing to it as a fallback.

---
# Fact-check

# Fact-check: "Playback engines" report (checked 2026-12-09)

Most of the engine table holds up. Nine claims are wrong or outdated, and three of them change the architecture decision: Media3 subtitle delay, the framework reach of Compose and Flutter, and mpv on Android TV.

## 1. Corrections

1. **"Media3: no built-in subtitle delay; needs a custom cue-shifting layer" is outdated.** Media3 1.12.0-alpha01 (2026-10-21) adds `MediaItem.SubtitleConfiguration.timeOffsetUs` for sideloaded subtitles, changeable mid-playback via `replaceMediaItem`. 1.12.0-rc01 is dated 2026-11-25; latest stable is 1.11.1 (2026-09-10). It covers only subtitles delivered as external streams, not embedded ones. HIGH. https://developer.android.com/jetpack/androidx/releases/media3
2. **"VobSub is not supported natively" is wrong.** Media3 has a VobSub parser; fixes are listed in 1.9.1 (2026-01-26) and 1.10.0 (2026-03-26). HIGH. Same URL.
3. **"mpv HDR/DV on Android: not found, biggest uncertainty" is answered.** Wholphin's wiki says MPV "Cannot play HDR content on Android" and always decodes audio to PCM (no passthrough). mpv is therefore an SDR and ASS fallback only on Android TV. HIGH. https://github.com/damontecres/Wholphin/wiki
4. **"mpv-android now defaults to gpu-next" is wrong.** Upstream defaults to `vo=gpu`; `gpu_next` is a preference defaulting to `false`. The report cited a fork (mpvNova). Last mpv-android release: 2026-09-17. HIGH. https://raw.githubusercontent.com/mpv-android/mpv-android/master/app/src/main/java/is/xyz/mpv/MPVView.kt
5. **"Compose cannot reach iOS or web" is wrong.** Compose Multiplatform is Stable on Android, iOS and Desktop (JVM), and Beta on Web (Wasm). No Tizen is correct. HIGH; the page is dated 2025-09-10. https://kotlinlang.org/docs/multiplatform/supported-platforms.html
6. **"Web is the only route to Tizen" is wrong.** Samsung-sponsored flutter-tizen targets Smart TVs on Tizen 6.0 (2021) or later, and its plugins repo has `video_player_avplay`. Older TVs do need web. MEDIUM (maturity untested; last commit date not found). https://github.com/flutter-tizen/flutter-tizen , https://github.com/flutter-tizen/plugins
7. **"Streamyfin: MPV on all platforms" and "RN TV reach: not found" are outdated.**
   - v0.55.0 (4 Oct 2026) added a native player on iPhone, iPad and Apple TV, default on tvOS 26+.
   - It also added an ExoPlayer engine on Android TV with HDR10/HDR10+, DV Profile 5 and Atmos passthrough.
   - Apple TV builds have been on the App Store since v0.54.1, so React Native does reach TV.
   - HIGH. https://github.com/streamyfin/streamyfin/releases
8. **"media_kit 1.2.6 published about 4 months ago" is wrong.** pub.dev says 12 months ago. The Git repo is active (last commit 2026-11-23, Flutter 3.44 integration), so a git dependency is needed in practice, which is what Fladder does. HIGH. https://pub.dev/packages/media_kit , https://github.com/media-kit/media-kit/commits/main/
9. **"Remembering tracks is a pain point existing clients did not solve" is outdated.**
   - Official Android TV v0.20 (2026-11-10) remembers the subtitle choice for the next episode.
   - Wholphin lists "Remember chosen audio & subtitle tracks" as complete, with a fix in v1.1.2 (2026-11-20).
   - HIGH. https://jellyfin.org/posts/androidtv-v0.20.0 , https://github.com/damontecres/Wholphin/wiki
10. **libass-android version is stale.** Maven Central shows 0.6.0-beta01, published about 27 days ago, not 0.5.0-beta01. HIGH. https://central.sonatype.com/artifact/io.github.peerless2012/ass
11. **"Wholphin MPV experimental from v0.3.0" is not in the README**, and MPV is not on the Experimental-settings wiki page. MEDIUM. https://github.com/damontecres/Wholphin/wiki/Experimental-settings
12. **Tizen AVPlay nuances.**
    - The API reference says `setSubtitlePosition` adjusts *external* subtitle sync, and external subtitles must be local files.
    - `setSpeed` exists but only as ±2/4/8/16x trick-play; Moonfin dropped speed control because non-1x played silently.
    - HIGH. https://developer.samsung.com/smarttv/develop/api-references/samsung-product-api-references/avplay-api.html

## 2. Confirmed

- Wholphin uses ExoPlayer or MPV with a refresh-rate switch; the dev prerelease is dated 2026-12-04 and stable v1.1.2 is 2026-11-20. https://raw.githubusercontent.com/damontecres/Wholphin/main/README.md
- Moonfin-Core is one Flutter codebase including Android TV, Fire TV and tvOS. Engines per platform, ±5 s Media3 delay resetting per title, the mpv.conf limits and DV Profile 7 handling are as stated; 3.1.1 is dated 2026-11-19. https://github.com/Moonfin-Client/Moonfin-Core/wiki/Playback-and-Codecs
- Swiftfin offers MPV (default) and AVPlayer, and the feature rows match. mpv arrived in 1.7.0 (11 Nov); latest is 1.7.1 (16 Nov). https://raw.githubusercontent.com/jellyfin/Swiftfin/main/Documentation/players.md
- Plezy supports Jellyfin, uses mpv, and defaults to ExoPlayer on Android. https://raw.githubusercontent.com/edde746/plezy/main/README.md
- Fladder's pubspec has media_kit, fvp and video_player, with DonutWare git overrides; v0.12.1 is dated 20 Nov. https://raw.githubusercontent.com/DonutWare/Fladder/develop/pubspec.yaml
- Official Android TV: libVLC went in 0.17, and 0.16.11 was the last with it. v0.20 has experimental libass (off by default), overrides and external players, and requires server 10.11. https://forum.jellyfin.org/t-solved-bring-back-libvlc
- The Media3 FFmpeg extension is audio-only and extensions must be built manually. https://developer.android.com/media/media3/exoplayer/supported-formats
- jellyfin-web uses `@jellyfin/libass-wasm` 4.2.4, not JASSUB. https://raw.githubusercontent.com/jellyfin/jellyfin-web/master/package.json

## 3. Unverifiable

- The forum thread does not contain the "ASS burn-in / forced PGS broke" complaints attributed to it.
- Streamyfin's App Store text was not checked.
- MPVKit DV/HDR support was not checked.
- Samsung's subtitle guide lists only SAMI, SMPTE-TT and DFXP, so native SRT/ASS/PGS support on AVPlay is unconfirmed.
- Findroid's release date was not found; its README lists Android TV as "planned".

## 4. Missed

- **Server-side track memory exists but is per item.** `RememberAudioSelections` and `RememberSubtitleSelections` read the same item's user data, with no series carry-over. Per-series memory is therefore client or plugin logic. HIGH. https://raw.githubusercontent.com/jellyfin/jellyfin/master/Emby.Server.Implementations/Library/MediaSourceManager.cs
- **AetherEngine is a reusable Apple engine.** It is LGPL-3.0 Swift: FFmpeg demux, VideoToolbox decode, HDR10+/DV, and Profile 7 to 8.1 conversion via libdovi. It is an alternative to MPVKit. MEDIUM (from search results). https://github.com/superuser404notfound/AetherEngine
- **Moonfin Smart-TV is built with SolidTV** (SolidJS on LightningJS) for Tizen, webOS, Vega OS and Xbox. This is a reference stack for older Tizen sets. https://github.com/Moonfin-Client/Smart-TV
- **Moonfin-Core is GPL-3.0-or-later.** Forking its engine layer, as the report suggests, binds the new app to the GPL. https://raw.githubusercontent.com/Moonfin-Client/Moonfin-Core/main/README.md
- **jellyfin-web ships `libbitsub` 1.13.0**, a Rust/WASM PGS and VobSub renderer usable for web and Tizen bitmap subtitles. MEDIUM. Same package.json URL as above.
- **jellyfin-desktop** (Qt WebEngine plus libmpv) is the official desktop pattern of a web UI over libmpv. https://github.com/jellyfin/jellyfin-desktop
- **Media3 1.12.0-beta01** adds HEVC fallback for backward-compatible DV Profile 7 and a DTS-HD passthrough fix. https://developer.android.com/jetpack/androidx/releases/media3