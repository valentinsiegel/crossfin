# Design

Design canvas (private, Claude Design): https://claude.ai/artifact/Ra7SKWduPvvqhu2RkC8wqY

## Visual language

Dark ground, a single accent for focus, primary action and progress, Inter for text and Space Grotesk for
headings. Every screen shows the same rewatch state and the per-series remembered audio, subtitles and
delay.

## Series screen — candidate directions (TV, 1920×1080)

| Direction | Principle | Layout |
|---|---|---|
| **A · Cockpit** | Everything one press away; never leave the list. | Episode list on the left (all seasons in one scroll, about twelve rows), details docked on the right. |
| **B · Marquee** | Cinematic, with a content strip always on screen. | Large stage for the focused episode, horizontal episode strip at the bottom (five cards visible). |
| **C · Library** | The user's lists are the product; shows and films are one stream. | One title page for a mixed watch order (series then film), rewatch heat bar, restart-this-watch action. |

The choice between them is recorded in `docs/decisions/` once made.

## Supporting screens

- **Home** — dense rows including user-defined ones (saved filter, random pick); a "Customize home" mode
  with move and hide controls.
- **Player** — side sheet with audio and subtitle tracks, subtitle delay in 0.1 s steps, and "apply to this
  episode / this series".
- **Phone** — the Cockpit series screen in one column; the selected episode expands inline.
