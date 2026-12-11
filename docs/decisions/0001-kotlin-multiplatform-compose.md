# 0001 — Kotlin Multiplatform + Compose Multiplatform as the stack

**Status:** accepted by the owner on 2026-12-10.

## Context

The product needs one experience on Android TV, Android phone and tablet, Windows, macOS, iOS, the browser
and recent smart TVs (see `docs/requirements.md`). Flutter, React Native, a web-first stack and Kotlin
Multiplatform were compared. The research reports are kept at the git tag `archive/research`.

## Decision

Kotlin Multiplatform + Compose Multiplatform: one common UI for Android TV, Android phone and tablet,
Windows, macOS, iOS and the browser.

Why:

1. On Android, Compose Multiplatform is Jetpack Compose, so Media3 is called directly with the same
   libraries as the official Android TV app. Wholphin shows this shape passes TV store review.
2. It keeps smart TVs reachable: the Compose UI compiles for the web (see decision 0002).
3. The owner is a Kotlin/Compose developer.
4. The desktop (JVM) target is also the development harness on the PC and the Mac, with hot reload.
5. Desktop video has a working route: MediaMP draws mpv into the Compose scene.

## Consequences

- `androidx.tv` (tv-material) is Android-only: cards, rows and pivot scrolling are built in common code.
- Off Android, arrow keys do not move focus in Compose: a focus kit is needed for desktop and web.
- The official Jellyfin Kotlin SDK is JVM/Android only: the endpoints are hand-written (see decision 0004).
- The player is one interface with one implementation per platform (see decision 0003).

## What would overturn it

- The common focus kit cannot match tv-material on a real Android TV. Then the Android UI moves to
  `androidMain` with tv-material and only the core stays multiplatform.
- Windows, macOS, iOS and browser are dropped for good. Then a plain Jetpack Compose app is less code.
