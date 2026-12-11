# 0002 — Smart TVs through the Compose web build

**Status:** accepted by the owner on 2026-12-10.

## Context

LG webOS and Samsung Tizen sets only run web apps. The Compose UI compiles for the web and runs in a desktop
browser with the focus kit working. Nothing has been run on a television, and no public attempt exists.

## Decision

Recent LG and Samsung sets are targets of the same code through the Compose web build, packaged per vendor.
The web build target is kept compiling; on-device testing comes later.

| Set | Engine | Build |
|---|---|---|
| Samsung 2025+, LG webOS 25+ | Chromium 120 or later | Wasm |
| Samsung 2024, LG webOS 24 | Chromium 108 | JavaScript fallback |
| Older | — | Not reachable with Compose |

Shared logic stays free of Compose and Android types, and the core modules keep a `js` target that is
compiled in every web build. This keeps the fallbacks below cheap.

## Consequences

Known risks, in order: speed and memory on a TV chip, WebGL2 availability, start-up time, native video
beneath the canvas, remote keys beyond the arrows.

If the Compose web build is too slow on televisions, in order of preference:

1. Fork Moonfin Smart-TV (MPL-2.0) and restyle it, with the cross-fin core compiled to Kotlin/JS for rows
   and settings. It works from 2017 sets and has the native players done.
2. Kotlin/JS core under our own thin web UI, if the fork is hard to restyle.
3. Defer. An Android TV stick on the set's HDMI port covers the need with no code.
