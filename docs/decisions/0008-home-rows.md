# 0008 — Home rows: latest releases and one mixed "Recently added" row

Accepted by the owner on 2026-12-31.

## Decision

- The home screen has four rows after the carousel, the same on every server:

  | Row | Content | Order |
  |---|---|---|
  | Continue watching | films and episodes in progress, next episodes | as before |
  | Latest releases: films | films | release date, newest first |
  | Latest releases: shows | the newest season of each show, already released | release date of the season, newest first |
  | Recently added | films and episodes together | date added, newest first |

- These rows replace the "Recently added" row of each library.
- The carousel keeps one slide per library.
- The rows use only the standard API of Jellyfin. No server plugin is needed.

## Why

- With one row per library, the home screen changed from one server to the other and had no row sorted by
  release date.
- A show with a new season goes back to the start of "Latest releases: shows", even when it was added long
  ago.
- A plugin such as Home Screen Sections must be installed by the server owner. The app must work without
  it.

## Consequences

- A row title no longer opens a library, because a row no longer belongs to one library.
- "Recently added" is correct only when the server keeps the date of the first import. A server that takes
  the date of the file shows an upgraded file as new. This is set on the server, not in the app.
- `/Items/Latest` without a library returned no film on the tested server, so "Recently added" is built
  from two queries, one for films and one for episodes, merged in the app.
- Rows chosen by the user (issue #9) and rows by genre are not part of this decision.
