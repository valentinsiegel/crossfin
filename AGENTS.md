# Rules for coding agents

cross-fin is a Jellyfin client for TV shows and movies, built with Kotlin Multiplatform and Compose
Multiplatform. The owner is a Kotlin/Compose developer who works on UI and UX and wants as little code to
maintain as possible.

## Where information lives

| Information | Source |
|---|---|
| Roadmap | GitHub milestones: `gh api repos/{owner}/{repo}/milestones` |
| Tasks, bugs, feature specs, open questions | GitHub issues: `gh issue list`, `gh issue view N` |
| Product scope and needs | `docs/requirements.md` |
| Decisions | `docs/decisions/` |
| Features that differ by platform | `docs/platforms.md`, updated in the pull request that changes one |

GitHub is the same from every branch and worktree. Files are shared only once merged into `main`.

## Writing docs

Write only what the owner decided or what exists on `main`. If you are not sure something is decided, ask
the owner.

Do not write:

- status, plans, task lists or open questions: they go in issues;
- notes, memory or hand-off files;
- values that live elsewhere, such as version numbers;
- anything about branches or code that are not on `main`.

`docs/requirements.md` and `docs/decisions/` change only when the owner asks for it.

## Issues

- Types: `Bug`, `Task`, `Feature`. A `Feature` is split into `Task` sub-issues.
- The issue body is the spec. Headings:
  - Task or Feature: `Goal`, `Acceptance criteria`, `Out of scope`, `References`.
  - Bug: `What happened`, `Steps to reproduce`, `Expected`, `Target and build`.

## Build

`./gradlew check assembleDebug :app:android:assembleRelease` is what CI runs. It needs JDK 21 or later and
the Android SDK (`local.properties` with `sdk.dir`, or `ANDROID_HOME`). Without the release key the release
APK is built unsigned.

The iOS app is the Xcode project `app/ios/Crossfin.xcodeproj`, built on a Mac with Xcode; its build runs
Gradle for the Kotlin code (module `:app:ios`). CI builds it for the simulator, unsigned:
`xcodebuild -project app/ios/Crossfin.xcodeproj -scheme Crossfin -destination 'generic/platform=iOS Simulator' build`.

`./gradlew ktfmtFormat` formats the Kotlin sources and Gradle scripts; `check` fails on unformatted code.

`./gradlew staticCheck` runs the fast checks: the format, Android Lint in every Android module, the tests of the lint rules and the rules of `konsist-tests/`. Run it before reporting a change.

The project's own lint rules are in `lint-checks/`, each with its tests; their ids start with `Crossfin`.

The rules on declarations, imports and code text are tests in `konsist-tests/`, one test per rule. Its
`SuppressionsTest` lists every suppression with its reason; there is no lint baseline.

The code uses one word per concept in its names. The list is the `glossary` of `NamingRulesTest` in
`konsist-tests/`.
