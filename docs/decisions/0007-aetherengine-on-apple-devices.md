# 0007 — AetherEngine plays the video on Apple devices

Accepted by the owner on 2026-12-29. macOS added on 2026-12-30.

## Decision

- On iPhone, iPad and macOS, the video player is
  [AetherEngine](https://github.com/superuser404notfound/AetherEngine).
- The engine stays behind the `PlayerEngine` interface of the common code. No type of the engine is used
  outside the code that implements this interface, so that another player can replace it.
- The player for Windows is not chosen.

## Why

- It reads the files Apple's player refuses, such as MKV with DTS or TrueHD sound, and leaves the picture,
  HDR and Dolby Vision to Apple's player.
- Other Jellyfin clients for iPhone and iPad use it.
- It is one Swift package for every Apple platform: less code to maintain than a player written for the app.
- Its licence (LGPL-3.0) lets a GPL-3.0 app include it, and an added permission allows distribution through
  the App Store.

## Consequences

- The iOS app has Swift code between `PlayerEngine` and the engine.
- The engine re-encodes DTS, TrueHD and Opus sound to E-AC-3.
- If the engine is abandoned or fails on a device, another player is written behind `PlayerEngine`.
