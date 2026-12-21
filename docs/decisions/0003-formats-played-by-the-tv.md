# 0003 — Formats: what the TV plays and what the server converts

Accepted by the owner on 2026-12-19.

## Decision

For codecs and formats, the app follows the most common approach of the Jellyfin TV clients (the official
Android TV app, Wholphin, Moonfin, Litefin): the best experience within the limits of each setup, with as little
server conversion as possible, and without settings of its own except “HDR formats” (added by the owner on 2026-12-21).

| Case | Rule |
|---|---|
| Sound | Passthrough to the sound system first, then the TV's decoders, then FFmpeg in the app for what they cannot play (DTS, TrueHD). The server does not convert a film because of its sound. |
| More channels than the output takes | Mixed down on the device. |
| HDR | Decided from the TV's decoders; HDR10+ plays where HDR10 plays. Settings › Advanced › “HDR formats” forces a format on or off. For a screen without HDR, the TV box converts the picture. |
| Stream converted by the server | The app plays the version the server built for the formats the TV declared, not the fallbacks listed after it. |
| Playback fails | One retry per item with a server conversion: of the sound only when the sound failed, of everything otherwise. A connection failure is not retried. |

## Why

- The four clients agree on these points, so users get the behaviour they know, and the server is used the way
  it is tested by them.
- A wrong guess about a TV costs one retry, not a failed playback.

## Consequences

- The app ships a native FFmpeg sound decoder (GPL-3.0, as this project), to keep in step with Media3.
- Atmos and DTS:X height channels are kept only when the sound system takes them by passthrough.
- On a screen without HDR, the picture depends on the TV box's own conversion.
