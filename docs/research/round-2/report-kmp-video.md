## Playback layer report for cross-fin (2026-12-09)

Many GitHub pages were summarised by a small model and gave no release dates. The GitHub API was rate-limited. Anything marked "not found" really was not visible.

### 1. Player wrappers for KMP / Compose

| Library | Targets | Licence | Maintenance | Tracks / ext. subs / delay / passthrough / HDR / speed |
|---|---|---|---|---|
| **MediaMP** (open-ani) https://github.com/open-ani/mediamp | Android = ExoPlayer; Win/macOS/Linux = bundled mpv+FFmpeg (VLC deprecated); iOS = AVKit; web = HTMLVideoElement | Apache-2.0 code. Bundled natives are LGPL-2.1+, and the Linux mpv runtime is GPL-3 | Active. v0.6.0 targets CMP 1.13.0 and Kotlin 2.5.0. Needs minSdk 24 and compileSdk 37.1. 296 commits. No release dates visible. | README documents only PlaybackSpeed. Subtitle formats are listed per backend (ASS, SRT, VTT, PGS). Track selection, external subs, delay, passthrough and HDR are not documented (not found). `player.impl` exposes the raw ExoPlayer, AVPlayer or `MPVHandle`. Desktop hardware decode: D3D11VA, VideoToolbox. (HIGH on targets and licence, MEDIUM on the rest) |
| **ComposeMediaPlayer** (kdroidFilter) https://github.com/kdroidFilter/ComposeMediaPlayer | Desktop, Android, iOS, web | MIT | The repo is now a migration notice. Code moved to the Nucleus media modules (v3.0.0); old code is on the `archive` branch (v0.11.4). | HLS/DASH, in-stream subtitles, audio language and variant selection, speed. Engines per OS are not named: native libraries built in Nucleus CI. Earlier docs said Media Foundation on Windows and AVPlayer on macOS. On desktop the video is a GPU texture inside the Compose scene, which needs `nucleusApplication` (a custom window runtime). External-sub API, delay, passthrough and HDR are not found. (MEDIUM) |
| **Chaintech compose-multiplatform-media-player** | Android, iOS, desktop | Not verified | Desktop needs VLC installed, so it is not usable for end users. | Not evaluated. LOW. |
| **mpv_kmp** (guyuuan) https://github.com/guyuuan/mpv_kmp | Android, iOS, Desktop | Apache-2.0 | v0.1.1, 109 commits, 2 stars, no dates. Too immature. | Has a Compose module, PiP, media session and a Gradle plugin that embeds mpv and FFmpeg dylibs on iOS and desktop. Rendering approach and track/delay APIs are not found. |
| **Enaium mpv-kmp** https://github.com/Enaium/mpv-kmp/wiki | Kotlin/Native bindings pinned to mpv 0.42.0 | Not verified | Small | Bindings only, no UI. You supply libmpv. |
| **MPVKit** (Swift) https://github.com/mpvkit/MPVKit | macOS, iOS, tvOS | LGPL, with a separate GPL variant | Active (MEDIUM) | No Kotlin wrapper found. It would need cinterop or a Swift bridge. |
| **vlcj / VLCKit** | JVM / iOS | GPL / LGPL | Not checked | Not recommended. Animeko moved off VLC (see below). |
| ComposeMultiplatform "kmpv", KitePlayer, player-mdk | various | not checked | tiny | Not evaluated. |

No library found exposes the full set (subtitle delay, passthrough, HDR) through a KMP-wide API. Anything beyond play, pause, seek and speed means using the underlying engine through `player.impl` or writing `expect/actual` code.

### 2. Video inside a Compose Desktop window
- `SwingPanel` always sits above Compose content and clips whatever is under it. Source: https://kotlinlang.org/docs/multiplatform/compose-desktop-swing-interoperability.html (page dated 21 May 2026). HIGH.
- There is an experimental fix: `-Dcompose.interop.blending=true`, set before any Compose code runs. It lets Compose draw and take input over a `SwingPanel`. It is marked Experimental, with known limits in JetBrains/compose-multiplatform-core PR #915. A second experimental option, `compose.swing.render.on.graphics`, applies to `ComposePanel` only and has a performance cost that grows with panel size. HIGH on the properties, LOW on how well they work for video on macOS.
- A Kotlin Slack thread (https://slack-chats.kotlinlang.org/t/16620985/) confirms the long-standing complaint: custom Compose controls cannot be drawn over a Swing video surface. Its commenters mention libmpv work that avoids `SwingPanel`, with no release or timeline.
- Nucleus (the successor to ComposeMediaPlayer) avoids this by compositing a GPU texture into the Compose scene, but it requires its own application runtime. MEDIUM.
- mpv's render API into a Skia texture: no working open-source example found.
- Animeko (https://github.com/open-ani/animeko, AGPL-3.0) is the real production KMP app. Its README says Android uses ExoPlayer and PC uses VLC (older README text; MediaMP has since replaced VLC with mpv). The mediamp README does not say how the desktop surface is drawn (not found). Its AGPL licence means you cannot copy its code into a permissive project.
- Windows risk: the heavyweight surface needs the blending flag or a Nucleus-style texture path. macOS risk: macOS AWT heavyweight and Metal handling makes blending the least certain case. LOW, untested.

### 3. jellyfin-androidtv today (https://github.com/jellyfin/jellyfin-androidtv)
- Latest release v0.20.2 on 07 Dec 2026. v0.20.1 was 26 Nov and v0.20.0 was 10 Nov. HIGH.
- Licence is GPL-2.0 (LICENSE file). HIGH.
- Versions in `gradle/libs.versions.toml`: Media3 1.11.1, Jellyfin SDK 1.8.12, Kotlin 2.5.0. HIGH.
  - FFmpeg decoder is `org.jellyfin.media3:media3-ffmpeg-decoder` 1.9.0+1, Jellyfin's own build. Codec list not verified (LOW).
  - libass is `io.github.peerless2012:ass-media` 0.5.1.
- New modular structure under `playback/`: `core`, `jellyfin` (mediastream, playsession, queue, mediasegment, lyrics) and `media3/{exoplayer,session}`.
  - `ExoPlayerBackend` uses `DefaultRenderersFactory` with decoder fallback.
  - Extension renderer mode is PREFER when the user's `preferFfmpeg` setting is on, otherwise ON.
  - libass is enabled by wrapping the renderers factory in `AssRenderersFactory` with an OpenGL overlay.
  - Audio offload is enabled. No explicit passthrough code is in that file.
  - Refresh-rate switching is not in that file. Release notes show it exists in the app (v0.20.2: matches fractional frame rates).
  - Source: https://raw.githubusercontent.com/jellyfin/jellyfin-androidtv/master/playback/media3/exoplayer/src/main/kotlin/ExoPlayerBackend.kt
- The playback modules appear to be internal and are not published as Maven artifacts (not verified). They are Android-only. They depend on the app's `core` module, and the exoplayer module is `android.library`. They are GPL-2.0 with the rest of the repo.
  - Copying code requires your app to be GPL-2.0-compatible. Note that GPL-2.0-only is incompatible with Apache-2.0 and with GPL-3-only. Check this before choosing your own licence.
- Release notes:
  - v0.20.0: ASS direct play (#5121) and an always-burn-in subtitles option. Users can force common HDR formats on or off. fMP4 transcoding was added, but v0.20.2 disables it by default. An external player can be chosen (v0.20.2 adds Just Player).
  - v0.20.1: checks for local AC3, EAC3, DTS and TrueHD decoders. Honors the server's preferred subtitle track.
  - v0.20.2: resolution limits are computed from hardware decoder limits.
- Not found in release text: HDR10+ and passthrough settings. Behaviour is inferred from the profile code below.

### 4. Wholphin (https://github.com/damontecres/Wholphin)
- GPL-2.0. Requires Android 6 or newer. HIGH.
- Release page shows v1.1.2 (20 Nov) and a dev build (04 Dec). Those same snippets mention VLC and DV profile 7 to 8.1 conversion, which does not match a Media3+mpv app, so this release text may belong to another project (LOW). Treat the release data as unverified.
- libs.versions.toml (HIGH):
  - Media3 1.11.1 with `media3-ui-compose` and `media3-effect`.
  - Own extensions 0.2.4: `wholphin-mpv`, `decoder-ffmpeg`, `decoder-av1`.
  - `ass-media` 0.5.1.
  - Jellyfin SDK 1.9.4.
  - `exoplayerhdrutils` 0.4.1.
- DEVELOPMENT.md: two engines (Media3 and libmpv). Extensions come from a separate `wholphin-extensions` repo, with `wholphin-mpv-stub` as fallback. Unusable on its own but proves a Media3 plus mpv split.
- README: Exoplayer for "optional extra audio, SSA/ASS and AV1 software decoding". MPV is "for direct playing anything with great SSA/ASS subtitle support". It has automatic refresh rate and resolution switching.
- `ui/playback` contains `SubtitleDelay.kt` (UI only: steps of 50 ms, 250 ms and 1 s, with reset), `TrackSelectionUtils.kt`, `TracksChangedListener.kt` and `PlayExternalPage.kt`. How the delay is applied per engine is not found. I could not open `SeriesTrackChoice`.
- Note: Media3 1.12 adds subtitle `timeOffsetUs` (see section 5).

### 5. Media3 facts
- 1.11.1 is stable (10 Sep 2026). 1.12.0-rc01 is dated 25 Nov 2026. Source: https://developer.android.com/jetpack/androidx/releases/media3. HIGH.
- `MediaItem.SubtitleConfiguration.timeOffsetUs` arrived in 1.12.0-alpha01 (21 Oct 2026). It can be changed during playback with `replaceMediaItem`. It is not in 1.11.1.
- DV profile 7 HEVC fallback and decoder-selection fixes are in 1.12.0-beta01. DV profile 10 support is in 1.10.0.

### 6. DeviceProfile reuse
- The official app's `app/src/main/java/org/jellyfin/androidtv/util/profile/deviceProfile.kt` is the reference implementation. HIGH.
  - Entry points: `createDeviceProfile(context, userPreferences, serverVersion)` and an overload taking an explicit list of switches (AC3, EAC3, DTS, TrueHD, downmix, ASS and PGS direct play, AVC/HEVC levels, forced HDR on/off).
  - Uses `MediaCodecCapabilitiesTest` for codec, profile and level detection. `KnownDefects.kt` holds DV profile 7 and HEVC DV+HDR10+ workarounds.
  - The profile name is "AndroidTV-Default".
  - Subtitles: ASS/SSA and PGS are `Encode` (burned in) unless the user enables direct play. SRT, VTT and TTML are embedded or external.
  - HDR handling works through `inCollection` conditions on the range types, with `notEquals` values read by the server.
- Neither the official app nor the SDK offers a shareable profile builder (SDK 1.8.12 and 1.9.4 are JVM-only, LGPL-3.0). Copying the file means GPL-2.0 obligations. Re-implementing it from the same logic is the alternative.
- A KMP project can compile the SDK on Android and desktop JVM only. iOS and web need your own DeviceProfile JSON, built as hand-written data classes.

### 7. PlayerEngine plan
Define `expect interface PlayerEngine` (load, play/pause, seek, tracks, external sub, subtitle delay, speed, state flow, surface composable).

| Target | Library | Custom code remaining |
|---|---|---|
| Android TV / phone | `androidx.media3` 1.11.1 (move to 1.12 stable for subtitle offset) + Jellyfin `media3-ffmpeg-decoder` + `ass-media` libass, as in the official app. Wrap directly. Do not use MediaMP's ExoPlayer wrapper, because it exposes too little. | Compose surface (`media3-ui-compose`), track and subtitle UI, ASS and PGS handling, refresh-rate matching, DeviceProfile (ported from the official code, GPL-2.0 permitting), external-player intent |
| Windows | MediaMP mpv backend, or libmpv through `player.impl` for delay and tracks | Surface approach (blending flag vs separate window), track and subtitle commands via `MPVHandle`, DeviceProfile |
| macOS | Same as Windows | Same, plus verification of the heavyweight surface behaviour |
| iOS | MediaMP AVKit, or MPVKit through cinterop later | Track selection, subtitles (AVKit cannot render PGS or ASS), DeviceProfile |
| Web (not Tizen) | MediaMP HTMLVideoElement, or a thin `<video>` plus hls.js | Subtitles via VTT, DeviceProfile |
| Tizen | Separate project (AVPlay), not part of KMP | Out of scope |

### 8. "Matches official Android TV app" checklist
- [ ] Media3 ExoPlayer with decoder fallback
- [ ] FFmpeg audio decoder extension (codec list unverified)
- [ ] libass for ASS/SSA with direct play
- [ ] PGS (official default is burn-in via server transcode)
- [ ] AC3/EAC3/DTS/TrueHD: local decoder or passthrough check, per-codec user toggles
- [ ] Dolby Vision profile handling plus the known-defects workarounds; HDR10+ via range-type conditions
- [ ] Refresh-rate and resolution switching, including fractional rates
- [ ] External player option
- [ ] Server-preferred subtitle track honored; playback reporting on queue advance
- [ ] Media segments (skip intro) and next-up

---
# Fact-check

## Fact-check of "kmp-video" (2026-12-09)

### 1. Corrections

- **MediaMP desktop does not use a heavyweight Swing surface. It draws into the Compose scene (HIGH).** This removes the report's "blending flag vs separate window" risk in sections 2 and 7.
  - `MpvMediampPlayerSurface.desktop.kt` is a Compose `Canvas` that calls `drawIntoCanvas { skiaCanvas.drawImageRect(frame) }`.
  - The frame is a GPU texture shared with Skia: IOSurface/MTLTexture on macOS, NT shared handle opened as `ID3D12Resource` on Windows. Its comments say Compose overlays (danmaku) share the render pass.
  - Source: https://raw.githubusercontent.com/open-ani/mediamp/main/mediamp-mpv/src/desktopMain/kotlin/compose/MpvMediampPlayerSurface.desktop.kt
  - This also refutes "mpv render API into a Skia texture: no working open-source example found". MediaMP is that example, under Apache-2.0.
  - New risk: `skiko_directx_device.cpp` reads Skiko's private memory layout (comments name Skiko v0.9.37 and v0.153.0), so it is tied to specific CMP versions. https://raw.githubusercontent.com/open-ani/mediamp/main/mediamp-mpv/src/cpp/skiko_directx_device.cpp
- **MediaMP does have a common track-selection API (HIGH for the API, MEDIUM for per-backend completeness).** The report said "not found" and "exposes too little".
  - `MediaMetadata` exposes `audioTracks`, `subtitleTracks: TrackGroup<…>?` and `chapters`; `TrackGroup` has `select(track)`, `selected` and `candidates`. https://raw.githubusercontent.com/open-ani/mediamp/main/mediamp-api/src/commonMain/kotlin/features/MediaMetadata.kt
  - The mpv player registers MediaMetadata, PlaybackSpeed, AudioLevelController, Buffering, NetworkStats, Screenshots, VideoAspectRatio and FramePreview, and sets `hwdec=auto`. https://raw.githubusercontent.com/open-ani/mediamp/main/mediamp-mpv/src/jvmMain/kotlin/MpvMediampPlayer.jvm.kt
  - Still absent from the common API: `sub-delay`, `sub-add`, passthrough, HDR.
  - External subtitles on desktop are documented as supported. https://raw.githubusercontent.com/open-ani/mediamp/main/docs/supported-formats.md
- **MediaMP release dates are visible.** v0.6.0 was tagged 2026-12-06 and v0.5.0 on 2026-09-19. v0.5.0 made the Windows/macOS/Android libmpv runtimes LGPL-2.1+ (Linux stays GPL-3). https://github.com/open-ani/mediamp/tags
- **MediaMP mpv is not desktop-only (MEDIUM).** `mediamp-mpv` has `androidMain` and `iosMain` source sets (`MpvMediampPlayer.ios.kt`), and the README lists an Android mpv AAR. Maturity is unknown. https://github.com/open-ani/mediamp/tree/main/mediamp-mpv/src
- **Jellyfin's FFmpeg decoder codec list is known, and its repo is GPL-3.0 (HIGH).**
  - `build.sh`: `ENABLED_DECODERS=(flac alac pcm_mulaw pcm_alaw mp3 aac ac3 eac3 dca mlp truehd)`, audio only. https://raw.githubusercontent.com/jellyfin/jellyfin-androidx-media/master/build.sh
  - Licence is GPLv3. https://raw.githubusercontent.com/jellyfin/jellyfin-androidx-media/master/LICENSE
  - So the official GPL-2.0 app already ships a GPL-3.0 artifact. Whether jellyfin-androidtv is "GPL-2.0-only" or "or later" is stated nowhere I looked (no SPDX headers, README badge says "GPL 2.0"). The report's "GPL-2.0-only" incompatibility warning rests on an unstated assumption.
  - A cross-fin build using this decoder must be GPL-3-compatible.
- **Wholphin release data is genuine, not another project's (HIGH).** v1.1.2 (20 Nov) includes the experimental DV profile 7→8.1 conversion. The "VLC" line is a bug-fix entry; the README says the engines are "ExoPlayer or MPV". https://github.com/damontecres/Wholphin/releases
- **Passthrough is in the official app's profile code.** `deviceProfile.kt` calls `isPassthroughAudioAvailable(context, mime) || mediaTest.hasAudioDecoder(mime)`. https://raw.githubusercontent.com/jellyfin/jellyfin-androidtv/master/app/src/main/java/org/jellyfin/androidtv/util/profile/deviceProfile.kt
- **MPVKit is LGPL-3.0**, with a separate `-GPL` variant. https://github.com/mpvkit/MPVKit

### 2. Confirmed

- jellyfin-androidtv v0.20.2 on 07 Dec, v0.20.1 on 26 Nov, v0.20.0 on 10 Nov, with notes as reported. https://github.com/jellyfin/jellyfin-androidtv/releases
- Media3 1.11.1, SDK 1.8.12, Kotlin 2.5.0, ffmpeg decoder 1.9.0+1, ass-media 0.5.1. https://raw.githubusercontent.com/jellyfin/jellyfin-androidtv/master/gradle/libs.versions.toml
- `ExoPlayerBackend`: PREFER/ON extension mode, `AssRenderersFactory` with `OVERLAY_OPEN_GL`, audio offload; no delay or tunneling code. (URL in the report.)
- LICENSE files are GPLv2 for jellyfin-androidtv and Wholphin. https://raw.githubusercontent.com/damontecres/Wholphin/main/LICENSE
- Media3: 1.11.1 stable (10 Sep 2026), 1.12.0-rc01 (25 Nov), `timeOffsetUs` in 1.12.0-alpha01, DV profile 7 fallback in beta01, DV profile 10 in 1.10.0. https://developer.android.com/jetpack/androidx/releases/media3
- Wholphin versions: Media3 1.11.1, extensions 0.2.4, SDK 1.9.4, hdrutils 0.4.1. https://raw.githubusercontent.com/damontecres/Wholphin/main/gradle/libs.versions.toml
- jellyfin-sdk-kotlin declares only `jvm` and `android` targets; LGPL-3.0. https://raw.githubusercontent.com/jellyfin/jellyfin-sdk-kotlin/master/jellyfin-core/build.gradle.kts
- DeviceProfile: name "AndroidTV-Default", ASS/PGS `encode = true` with embedded/external gated by direct-play flags, `KnownDefects` usage (URL above).
- `SwingPanel` layering and experimental `compose.interop.blending`. https://kotlinlang.org/docs/multiplatform/compose-desktop-swing-interoperability.html
- ComposeMediaPlayer → Nucleus 3.0.0, MIT, desktop video needs `nucleusApplication`. https://raw.githubusercontent.com/kdroidFilter/ComposeMediaPlayer/master/README.md
- Chaintech (Apache-2.0, v1.0.53) requires VLC installed on desktop. https://raw.githubusercontent.com/Chaintech-Network/ComposeMultiplatformMediaPlayer/main/README.md
- mpv_kmp: Apache-2.0, 109 commits, v0.1.1. https://github.com/guyuuan/mpv_kmp

### 3. Unverifiable

- How Wholphin applies subtitle delay per engine. `SubtitleDelay.kt` is UI only; the caller was not found.
- Whether MediaMP's ExoPlayer backend accepts a custom `RenderersFactory` (needed for libass/FFmpeg). The v0.5.0 notes say the underlying player is "configurable at construction"; the source path was not found.
- Kotlin Slack threads (HTTP 429).
- Whether jellyfin-androidtv's playback modules are published to Maven.
- "AVKit cannot render PGS/ASS": no primary source checked.

### 4. Missed

- **SDK and server generation.** jellyfin-sdk-kotlin 1.9.0 (08 Sep 2026) "targets Jellyfin 12.0"; 1.8.12 (26 Jul) is a backport line. https://github.com/jellyfin/jellyfin-sdk-kotlin/releases
  - The official app's master is still on 1.8.12, while Wholphin is on 1.9.4 and says v1.2.0 will require Jellyfin 12+.
  - For a 12.4 server, cross-fin should take its API baseline from SDK 1.9.x and Wholphin, not from the official app's pins.
- **MediaMP as a single engine layer.** With the shared-texture surface, track API and mpv source sets for Android and iOS, the realistic choice is "Media3 direct on Android + MediaMP-mpv elsewhere". Much of the custom-surface work in section 7 disappears.
