# 0001 — Kotlin Multiplatform + Compose Multiplatform

Accepted by the owner on 2026-12-10.

## Decision

One code base in Kotlin Multiplatform, with one common Compose Multiplatform UI for every target.

## Why

- On Android, Compose Multiplatform is Jetpack Compose, so Android libraries such as Media3 are used
  directly.
- The owner is a Kotlin/Compose developer.
- The desktop target is also the development harness.

## Consequences

- `androidx.tv` (tv-material) is Android-only: TV components are built in common code.
- Off Android, arrow keys do not move focus in Compose: a focus kit is needed for desktop and web.
