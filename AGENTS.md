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
- You may open issues, always with the label `needs-triage` and without milestone or priority. The owner
  triages.
- Work only on issues without `needs-triage`.
- The issue body is the spec. Headings:
  - Task or Feature: `Goal`, `Acceptance criteria`, `Out of scope`, `References`.
  - Bug: `What happened`, `Steps to reproduce`, `Expected`, `Target and build`.

```sh
gh issue create --type Task --parent 12 --label needs-triage --title "..." --body "..."
```

## Working on an issue

1. Claim it: `gh issue edit N --add-assignee @me`.
2. Create its branch: `gh issue develop N --checkout`.
3. Open a pull request: `gh pr create`. The body starts with `Closes #N`. The title follows Conventional
   Commits (`feat: ...`, `fix: ...`) and becomes the commit message: pull requests are squash-merged.
4. Wait for the checks: `gh pr checks --watch`.

## Build

`./gradlew check assembleDebug` is what CI runs. It needs JDK 17 or later and the Android SDK
(`local.properties` with `sdk.dir`, or `ANDROID_HOME`).

When you are done with an Android emulator, shut it down (`adb -s <emulator> emu kill`), even if you did not
start it.

## Who merges

| Pull request touches | Merged by |
|---|---|
| Only `docs/` or `README.md`, and the owner approved the change in the linked issue | The agent: `gh pr merge --squash` |
| Anything else | The owner |
