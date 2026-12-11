# 0004 — Data layer: hand-written Ktor client, settings stored on the server

**Status:** accepted by the owner on 2026-12-10, as part of the stack decision.

## Context

The official Jellyfin Kotlin SDK is JVM/Android only, so it cannot be used from common code. Settings and
home row definitions must be the same on every device.

## Decision

- Ktor client + kotlinx.serialization, with hand-written endpoints (about 40), tested on fixtures that have
  the shape of recorded responses.
- Baseline server: Jellyfin 12.4.
- Synced settings and row definitions: one JSON blob in the server's per-user display preferences.
- No server plugin and no local database in the first version.
- Images: Coil 3.

## Consequences

- New server endpoints are added by hand.
- If the server rejects the settings blob, a companion plugin is brought forward.
