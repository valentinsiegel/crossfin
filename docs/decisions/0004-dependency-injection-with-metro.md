# 0004 — Dependency injection with Metro

Accepted by the owner on 2026-12-22.

## Decision

[Metro](https://zacsweers.github.io/metro/) builds the repositories and the view models, on every target.

## Why

- A missing dependency fails the build. With Koin, the app crashes when the screen opens.
- It supports every target of the project, without KSP, which kotlin-inject needs.

## Consequences

- Metro is a Kotlin compiler plugin: a new Kotlin version waits for a Metro release that supports it.
- The build needs JDK 21, which the Metro Gradle plugin requires.
- A view model that takes arguments from its screen declares a factory that lists them.
- A test of a class gives fakes to its constructor, without Metro. A test of `App` gives its fakes to the
  graph, which Metro builds.
