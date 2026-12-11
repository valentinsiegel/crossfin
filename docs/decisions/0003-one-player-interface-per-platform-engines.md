# 0003 — One player interface, one engine per platform

**Status:** accepted by the owner on 2026-12-10, as part of the stack decision.

## Context

No single video library covers every target. The owner wants to work on UI, not on playback engines.

## Decision

One `PlayerEngine` interface in common code: load, tracks, external subtitles, subtitle delay, speed, state,
surface. Each platform implements it with an existing library.

| Target | Engine |
|---|---|
| Android | Media3, Jellyfin's FFmpeg audio decoder, `ass-media` for ASS subtitles |
| Windows, macOS | MediaMP with mpv |
| iOS | MediaMP with AVKit |
| Browser | HTML video + hls.js |
| LG webOS, Samsung Tizen | The set's native player (webOS media pipeline, Samsung AVPlay) beneath the canvas |

## Consequences

- "At least the official Android TV app" is checked by playing the same files side by side on the same TV.
- If mpv inside a Compose window does not hold on desktop, the fallback is an external mpv driven over IPC.
