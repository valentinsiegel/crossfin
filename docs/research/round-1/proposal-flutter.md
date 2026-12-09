# Proposal: Flutter everywhere (advocate brief, 2026-12-09)

**Thesis.** Flutter is the only stack where one UI codebase already ships a Jellyfin client on Android TV, phone/tablet, Windows, macOS, iOS and web (Moonfin-Core 3.1.1, Fladder 0.12.1, Plezy), and it has a Samsung-maintained Tizen embedder (flutter-tizen 3.50.1, 2026-12-01). HIGH. https://github.com/Moonfin-Client/Moonfin-Core · https://github.com/flutter-tizen/flutter-tizen
It is not engine-free: every serious Flutter client wrote player code. Tizen is unproven.

## Architecture (Dart workspace, Jellyfin 12.x only)

| Module | Content | Reuse |
|---|---|---|
| `api` | Typed client, auth, WebSocket | No official Dart SDK. Either generate from OpenAPI 12.4 (Fladder: chopper + swagger_dart_code_generator) or `dart_jellyfin` 0.4.3 (BSD-3, targets 12.4, published ~25 days ago, 844 downloads: LOW maturity). https://pub.dev/packages/dart_jellyfin |
| `data` | Cache-first repositories, image cache, sync via `DisplayPreferences.CustomPrefs` | Drift/SQLite; a simpler store behind the same interface on Tizen (Fladder's Tizen PR: Drift "not really supported") |
| `playback` | `PlayerBackend` interface, DeviceProfile per backend, track matcher | See per-target table |
| `subtitles` | Dart-side text-cue renderer with offset | Shared by all backends |
| `focus` | D-pad engine: focus memory, input-mode tracking, route boundaries | Own code, modelled on Plezy `lib/focus` (24 files, GPL-3: ideas only unless the app goes GPL). `dpad` package is too small to depend on |
| `design` + `ui` | Tokens, density presets, adaptive layouts by window class and input mode | Riverpod, go_router |

The key design choice: fetch text subtitles from Jellyfin's subtitle stream route and render them in Dart. Delay then behaves identically on every engine. Only ASS styling and PGS stay engine-side.

## Per-target plan

| Target | Backend | Maturity |
|---|---|---|
| Android TV | Own thin Media3 plugin (Kotlin) for HDR/DV/passthrough; media_kit/libmpv as SDR + ASS fallback (mpv on Android: no HDR, PCM only, per Wholphin wiki) | UI proven (Moonfin, one APK for TV + mobile). Engine: must be written. HIGH |
| Android phone/tablet | Same APK | Strong |
| Windows | media_kit/libmpv (git dependency; pub 1.2.6 is ~12 months old) | Strong; native `sub-delay` |
| Tizen 6.0+ (2021+) | flutter-tizen + `video_player_avplay` 0.8.24 | Experimental. See risks |
| Browser | HTML video backend | Weakest: media_kit web is "extremely limited"; ship last |
| macOS / iOS | media_kit (libmpv), AVPlayer optional | Stable Flutter targets; simulator on the MBP |

Verified today in the avplay plugin source: `audioTracks`, `textTracks`, `setTrackSelection`, `setCaptionOffset`, picture captions. So track memory and delay are reachable on Tizen. HIGH. https://raw.githubusercontent.com/flutter-tizen/plugins/main/packages/video_player_avplay/lib/video_player.dart

## The 9 pain points

1. **Navigation:** series page = episode list in one screen (`/Shows/{id}/Episodes`), lands on next unwatched. Pure UI.
2. **Density:** density tokens (compact/comfortable/large); details behind a disclosure.
3. **Customization:** typed settings schema, profiles global/tv/mobile/desktop, synced in `CustomPrefs` (no plugin).
4. **Speed:** local DB, stale-while-revalidate, blurhash, sized + tagged images, prefetch on focus, WebSocket invalidation.
5. **Custom rows:** row = saved `/Items` query as JSON in `CustomPrefs`; edited on phone/desktop, rendered everywhere.
6. **Rewatch:** `enableRewatching=true` on `/Shows/NextUp` as baseline; rewatch runs as client state (`LastPlayedDate >= startedAt`).
7. **Mixed shows/movies:** `includeItemTypes=Movie,Series`, playlists for franchise order, one card type.
8. **Track memory:** per-series store, matched by language/flags/codec, not by index.
9. **Subtitle delay:** Dart renderer offset (text); mpv `sub-delay`; Media3 1.12 `timeOffsetUs`; avplay `setCaptionOffset`. Embedded PGS on Samsung direct play cannot be shifted.

**Server plugin:** not needed for v1. Later, one thin C# plugin (`net10.0`, `targetAbi 12.0.0.0`): play-event log for true rewatch history (or reuse Playback Reporting) and all home rows in one call.

## Common code share (estimate, MEDIUM-LOW)

About 85-90% of all code is shared Dart. Android TV, phone, Windows, macOS, iOS: ~95% shared. Tizen: ~80-85% (player backend, storage, theme workarounds). Per-platform: one Kotlin Media3 plugin (roughly 2-3k lines), the Tizen backend, small shims.

## Top 5 risks

1. **Tizen.** HIGH risk.
   - HLS in `video_player_avplay` needs a partner-level certificate, and Jellyfin transcodes are HLS: a sideloaded build gets direct play only. https://raw.githubusercontent.com/flutter-tizen/plugins/main/packages/video_player_avplay/README.md
   - One TPK per Tizen version; no emulator; seeks land on keyframes; only Cookie/User-Agent headers.
   - Tooling is x64 only: build on the PC.
   - Only evidence is Fladder's unmerged PR #680 (S90C; dropped animations, Drift workaround, TrueHD flaky). https://github.com/DonutWare/Fladder/pull/680
   - 2017-2020 Samsung sets are excluded.
2. **Android TV engine.** No off-the-shelf Flutter player does HDR/DV/passthrough. Owning a Media3 plugin contradicts "no engine work".
3. **Focus.** Flutter's default directional traversal is weak; the focus layer is ours.
4. **media_kit upkeep.** Moonfin and Fladder both run forks.
5. **TV performance.** No Flutter/Impeller benchmarks on weak SoCs or Samsung TVs; Flutter web is heavy.

## Spike (1-2 weeks) to retire risk 1

On the real Samsung TV, from the PC:
- Focus grid of ~200 posters from the real server; measure cold start and focus-to-paint.
- avplay direct play of HEVC HDR10 MKV; switch audio; external SRT with `setCaptionOffset`; PGS.
- Force a transcode: confirm HLS fails without partner cert, then try `video_player_tizen` (public API; no audio-track selection) and a progressive `http` TranscodingProfile (untested, LOW).
- Check Drift/sqlite and per-version TPK on the actual Tizen version.

Exit rule: if direct play, tracks, delay and smooth focus pass, Tizen stays in. If not, Tizen becomes a second web `.wgt` codebase or is dropped; Flutter remains valid for the other six targets.
Spend two days in parallel on Android TV: HDR/DV through a minimal Media3 plugin.

## Where Flutter is genuinely weaker

- **vs web-engine TV app (SolidTV/Litefin style):** Tizen proven from 2017 sets, full AVPlay API, OTA updates without re-signing, official TypeScript SDK, Playwright testing.
- **vs Kotlin/Compose:** best Android TV result (tv-material, direct Media3, official Kotlin SDK, Wholphin as reference).
- **vs React Native tvOS:** better built-in TV focus engine; native Apple TV.
- Browser quality, no official Dart SDK, Android TV not an officially documented Flutter target, tvOS needs a third-party embedder.
- Copying from Moonfin/Plezy/Fladder makes the app GPL-3 (fine for personal use).