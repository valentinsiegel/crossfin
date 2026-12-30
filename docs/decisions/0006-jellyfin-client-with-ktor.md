# 0006 — Jellyfin client written with Ktor

Accepted by the owner on 2026-12-29. It replaces the choice of the official Kotlin SDK, made on 2026-12-17.

## Decision

The app calls the Jellyfin server with its own client, written with [Ktor](https://ktor.io/) in common code
and used on every target. The official Jellyfin Kotlin SDK is no longer used.

## Why

- The official SDK is built only for the JVM and Android. Its maintainer closed the request for other
  targets on 2026-10-17 ([pull request 1301](https://github.com/jellyfin/jellyfin-sdk-kotlin/pull/1301)), so iOS
  and the browser need another client.
- One client on every target: with the SDK on Android and another client elsewhere, the same calls and models
  would be kept twice.

## Consequences

- The calls to the server and the fields read from its answers are written in `:data:jellyfin`, behind the
  `:core` interfaces. A change of the server's API is followed by hand.
