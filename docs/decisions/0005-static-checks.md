# 0005 — Static checks: ktfmt, Android Lint and Konsist

Accepted by the owner on 2026-12-25.

## Decision

- [ktfmt](https://github.com/facebook/ktfmt), `kotlinlang` style, formats the Kotlin sources and the Gradle
  scripts.
- [Android Lint](https://developer.android.com/studio/write/lint) runs in every Android module. A rule that
  needs the types of the code, such as a rule on a composable call, is a Lint check of the project.
- [Konsist](https://docs.konsist.lemonappdev.com/) holds the rules on declarations, imports and code text,
  one test per rule.
- detekt is not used.

## Why

- Lint comes with the Android Gradle plugin and resolves types. Konsist does not resolve types.
- A Konsist rule is a few lines. The same rule as a Lint check is about three times longer.
- When the decision was taken, only an alpha of detekt supported the Kotlin version of the project.

## Consequences

- The build fails on unformatted code, on a Lint error and on a broken rule.
- There is no Lint baseline. Each suppression is listed with its reason in a Konsist test.
- Konsist is a beta with one maintainer. If it is abandoned, its rules are rewritten as Lint checks.
- A new version of the Android Gradle plugin needs the matching version of the Lint API.
