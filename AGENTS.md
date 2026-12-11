# Rules for coding agents

cross-fin is a Jellyfin client for TV shows and movies, built with Kotlin Multiplatform and Compose
Multiplatform. The owner is a Kotlin/Compose developer who works on UI and UX and wants as little code to
maintain as possible.

## Where information lives

| Information | Source | Read with |
|---|---|---|
| Roadmap | GitHub milestones | `gh api repos/{owner}/{repo}/milestones` |
| Tasks, bugs, feature specs, open questions | GitHub issues | `gh issue list`, `gh issue view N` |
| Product scope and needs | `docs/requirements.md` | |
| Decisions and their reasons | `docs/decisions/` | |
| Visual direction | `docs/design.md` | |
| Dependency versions | the Gradle version catalog | |
| Module list | the Gradle settings file | |

GitHub is the shared state: it is the same from every branch and worktree. Files in the repository are only
shared once merged into `main`.

## What must not be written in the repository

- Status ("in progress", "done", "as of <date>"), task lists, plans, open questions. They go in issues.
- Notes, memory or hand-off files for agents.
- References to branches, experiments or code that are not on `main`.
- Copies of values that live elsewhere (version numbers, module lists). Name the file that holds them.
- Research reports. Put findings in the issue that asked for them.

## Docs

- `docs/requirements.md` says what the product must do. It changes only when the owner decides so in an issue.
- `docs/decisions/NNNN-title.md` holds one decision per file: status, context, decision, consequences.
  An accepted decision is never edited. To change it, add a new file that says which one it replaces, and
  set the old one's status to "superseded by NNNN".
- Describe what exists and why. Do not describe what the code already shows.

## Issues

- Types: `Bug`, `Task`, `Feature`. A `Feature` is split into `Task` sub-issues.
- You may open issues. Always add the label `needs-triage`. Do not set a milestone or a priority: the owner
  does that and removes `needs-triage`.
- Work only on issues without `needs-triage`.
- The issue body is the spec. Use these headings:
  - Task or Feature: `Goal`, `Acceptance criteria`, `Out of scope`, `References`.
  - Bug: `What happened`, `Steps to reproduce`, `Expected`, `Target and build`.
- Found something outside your issue? Open a new issue. Do not widen the current one.

```sh
gh issue create --type Task --label needs-triage --title "..." --body "..."
gh issue create --type Task --parent 12 --blocked-by 9 --label needs-triage --title "..." --body "..."
```

## Working on an issue

1. Claim it: `gh issue edit N --add-assignee @me`. Skip issues that are already assigned.
2. Branch from an up-to-date `main`: `gh issue develop N --name <type>/<N>-<short-name>`.
   `<type>` is one of `feat`, `fix`, `docs`, `chore`, `refactor`, `test`, `ci`.
3. One issue per pull request. Keep it small.
4. Open the pull request with `gh pr create`. The body starts with `Closes #N`.
5. The pull request title follows Conventional Commits (`feat: ...`, `fix: ...`). It becomes the commit
   message: pull requests are squash-merged.
6. Wait for the checks: `gh pr checks --watch`. Fix what fails.
7. Rebase on `main` before merging if `main` moved.

## Who merges

| Pull request touches | Merged by |
|---|---|
| Only `docs/` or `README.md`, and the change was approved by the owner in the linked issue | The agent, once checks pass: `gh pr merge --squash` |
| Anything else: code, Gradle files, `.github/`, `AGENTS.md`, `CLAUDE.md` | The owner |

Never push to `main` directly.
