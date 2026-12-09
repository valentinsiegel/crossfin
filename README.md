# cross-fin

A Jellyfin client for TV shows and movies that gives the same experience on every screen: Android TV first,
then Samsung Tizen, Android phones and tablets, Windows, the browser, macOS and iOS.

**Status (2026-12-09):** research and UI drafts done; Kotlin Multiplatform + Compose Multiplatform proposed as
the stack. First spike in progress on a branch.

## Why

Existing clients (official Android TV app, Moonfin, Wholphin) fall short on the same points. cross-fin must:

1. keep the episode list on screen — opening an episode never hides the rest of the season;
2. stop wasting space — one meta line and a short synopsis, crew and ratings behind "More";
3. be customizable;
4. feel instant — cache-first screens, prefetch on focus;
5. offer user-defined home rows (latest added, latest released, by tag, saved filters);
6. treat rewatches as first-class: a new watch has its own progress and keeps the history;
7. mix shows and films in one list or library;
8. remember audio and subtitle choices per series;
9. let you delay or advance subtitles.

## Documentation

| Path | Content |
|---|---|
| [docs/product/requirements.md](docs/product/requirements.md) | Requirements and the owner's decisions so far |
| [docs/architecture/stack-decision.md](docs/architecture/stack-decision.md) | Stack, targets, modules and spikes (proposed) |
| [docs/design/README.md](docs/design/README.md) | UI directions and the design canvas |
| [docs/research/README.md](docs/research/README.md) | Research reports, each with its fact-check |

Documentation lives in this repository rather than in the Gitea wiki, so coding agents on either machine
read it with the code.
