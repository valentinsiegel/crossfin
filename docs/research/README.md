# Research

Each report was written by a research agent from web sources and then checked by a second agent against
primary sources. **Read the "Fact-check" section at the end of each file first: its corrections override the
report above it.**

## Round 1 — 2026-12-09 — stack-agnostic survey

| File | Topic |
|---|---|
| [round-1/verdict.md](round-1/verdict.md) | Scoring of four candidate stacks, feature ranking, open questions |
| [round-1/report-prior-art.md](round-1/report-prior-art.md) | Existing Jellyfin clients and how the multi-platform ones are built |
| [round-1/report-tizen.md](round-1/report-tizen.md) | What can run on Samsung TVs, tooling, sideloading |
| [round-1/report-frameworks.md](round-1/report-frameworks.md) | Flutter, Compose Multiplatform, React Native, web |
| [round-1/report-playback.md](round-1/report-playback.md) | Player engines per platform |
| [round-1/report-jellyfin-api.md](round-1/report-jellyfin-api.md) | Server API and SDKs against each feature |
| [round-1/report-plugins.md](round-1/report-plugins.md) | Server plugins and how to build one |
| [round-1/report-feature-feasibility.md](round-1/report-feature-feasibility.md) | The nine needs, how others solve them |
| [round-1/report-dev-setup.md](round-1/report-dev-setup.md) | Tooling on Windows and macOS, testing, CI |
| [round-1/report-ux-patterns.md](round-1/report-ux-patterns.md) | TV UX patterns and three design directions |
| `round-1/proposal-*.md` | One advocate proposal per stack (Flutter, KMP + Compose, React Native, web-first) |

Round 1 was run before the owner said he is a Kotlin/Compose developer; its verdict (Flutter first) weighs
that as a tie-breaker it did not have. Round 2 re-examines the decision with that input.

## Round 2 — 2026-12-09 — Kotlin Multiplatform in depth

| File | Topic |
|---|---|
| [round-2/decision.md](round-2/decision.md) | Final architecture call: targets, Tizen strategy, playback, licence, modules, spikes |
| [round-2/view-kmp-champion.md](round-2/view-kmp-champion.md) | The case for KMP + Compose Multiplatform |
| [round-2/view-skeptic.md](round-2/view-skeptic.md) | The case against it |
| [round-2/report-cmp-state.md](round-2/report-cmp-state.md) | Compose Multiplatform and KMP in December 2026 |
| [round-2/report-compose-wasm-tv.md](round-2/report-compose-wasm-tv.md) | Can the Compose web build run on Samsung and LG TVs |
| [round-2/report-kmp-video.md](round-2/report-kmp-video.md) | Player libraries per target; what the official Android TV app supports |
| [round-2/report-kmp-jellyfin-sdk.md](round-2/report-kmp-jellyfin-sdk.md) | API access from common code; KMP Jellyfin prior art |
| [round-2/report-hybrid-web-native.md](round-2/report-hybrid-web-native.md) | Web UI with a native player |
| [round-2/report-stores-licences.md](round-2/report-stores-licences.md) | Store rules and licence compatibility |

The resulting decision is summarised in [../architecture/stack-decision.md](../architecture/stack-decision.md).
