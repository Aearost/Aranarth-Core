---
name: ac
description: AranarthCore dev toolkit with subcommands - "changelog" sorts the changelog ("changelog next" creates the next version's empty changelog and bumps plugin.yml), "commit" commits in Aearost's style with a changelog entry (and pushes with "push"), "release" merges dev to master, builds and drafts the GitHub release, "ability" runs the Ability Lab (research, propose, review, apply new bending abilities), "announcement" drafts the next Discord update post in Toku's style. Use when the user types /ac <subcommand> or asks for one of these. Commit and release only ever run when the user asks for them.
argument-hint: "changelog [next [version]] | commit [push] [no-changelog] [#issue] | release [version] [notes-only] [no-merge] | ability <research|propose|review|apply> ... | announcement [since-date] [focus]"
---

# /ac

One entry point for the AranarthCore dev workflow. The first word of the arguments picks the subcommand; everything
after it is that subcommand's arguments.

| Subcommand | Aliases | Instructions | What it does |
| --- | --- | --- | --- |
| `changelog` | `organize`, `cl` | `changelog.md` | Sorts each changelog category into `[+]`, `[~]`, `[-]`; `changelog next [version]` creates the next empty changelog and bumps plugin.yml |
| `commit` | `c` | `commit.md` | Commits in the user's style, adds + sorts the changelog entry, optional `push` |
| `release` | `ship` | `release.md` | Organizes, merges dev to master, builds the jar, drafts the GitHub release |
| `ability` | `abilities`, `lab` | `ability.md` | Ability Lab: `research`, `propose`, `review`, `apply` |
| `announcement` | `announce`, `post` | `announcement.md` | Drafts the next Discord update post since the last announcement into `temp/announcement_draft.txt` |

## Routing

The user will not remember the subcommands or their arguments, so the skill does the remembering: it reads the
repo state and says which command and arguments fit, in plain words.

1. Read the first word of the arguments and match it (case-insensitive) against the table. Also accept plain
   words that clearly mean one (`/ac push` = `commit push`, `/ac notes` = `release notes-only`,
   `/ac bump` / `/ac new version` = `changelog next`, `/ac ideas` = `ability propose`). Say which one it became.
2. Before following the subcommand, check the **Hints** table below. If a row matches, say it in one line
   (`Heads up: ...`) and either adjust (when the hint is harmless, e.g. adding the `#issue`) or ask with
   AskUserQuestion, recommended option first (when it changes what happens, e.g. pushing or releasing).
3. Read the matching file in this skill's folder (`.claude/skills/ac/<file>`) and follow it, passing it the
   remaining arguments.
4. **No arguments or an unknown word: run the status check** below and recommend, rather than only listing.

## Status check (bare `/ac`)

Run these quietly from the repo root (no changes, no Discord call):

- `git status --porcelain` and `git branch --show-current`
- `git log --oneline origin/dev..dev` (unpushed commits) after `git fetch origin -q`
- `node .claude/skills/ac/organize.js --check`
- the current version (`plugin.yml`) and `gh release view <version> --json isDraft,publishedAt` (released, draft,
  or not yet)
- `git log --oneline origin/master..dev | wc -l` (changes waiting for a release)

Then reply with a short "Where things stand" (3-5 lines) and **one recommended next command**, plus at most two
alternatives, each with one line on what it would do. Close with the full subcommand table in compact form so the
user can see everything at a glance. Examples of the recommendation:

| State | Recommend |
| --- | --- |
| Uncommitted changes from this session | `/ac commit` (or `/ac commit push` if dev also has unpushed commits) |
| Clean tree, unpushed commits | `/ac push` (pushes dev only, nothing new is committed) |
| Changelog unsorted | `/ac changelog` |
| Current version's release is a draft | Publish it on GitHub, then `/ac announcement` and `/ac changelog next` |
| Current version already published | `/ac changelog next` (new entries would land in a released file) |
| Many changes waiting, nothing pressing | `/ac release notes-only` to preview the notes |

## Hints

Flag these whenever they apply, inside any subcommand, in one line each:

| Situation | Flag |
| --- | --- |
| `commit` while the session worked from issue #N and no `#N` was given | Add `#N` automatically and say so |
| `commit` without `push`, and dev already has unpushed commits or the user said "push" earlier | Offer "Commit and push" as the first option |
| `commit` when the only changes are `.claude/`, docs or a version bump | Suggest `no-changelog` (and do it by default) |
| `commit` when the change fixes something added in this same unreleased version | Say no changelog bullet will be added and why |
| `commit` with changes from several unrelated features | Suggest splitting into separate commits, one per feature |
| `changelog` when the current version is already released | Suggest `changelog next` instead; new bullets belong in the next file |
| `changelog next` when the current version has no release yet | Ask first; suggest `/ac release` before bumping |
| `release` while the tree has uncommitted work | Suggest `/ac commit` first |
| `release` just to see the wording, or the user sounds unsure | Suggest `notes-only` first |
| `release` when `origin/master` has non-bot commits not on dev | Flag it before merging; suggest `no-merge` only if the user already merged by hand |
| `release` finished | Suggest `/ac announcement` once it is published, and `/ac changelog next` |
| `announcement` when the last post was before the most recent release | Suggest covering since that release, or since the last post, and ask which |
| `announcement` with a theme clearly dominating the changes | Suggest the focus word (e.g. `bending`) |
| `ability propose` with no catalog for that element | Suggest `ability research <element>` first (and its cost) |
| `ability research all` when only one element is being worked on | Suggest `ability research <element>` instead (2 agents, not 12) |
| `ability` after a proposals file was written but never reviewed | Suggest `ability review` |
| `ability review` decisions saved but not applied | Suggest `ability apply` |

Keep hints short and never more than three at once. A hint never overrides the approval steps in `commit` and
`release`.

## Shared rules

- `commit` and `release` change git history and GitHub: run them only on the user's explicit request, never as a
  side effect of another subcommand or task.
- Never run agents with `isolation: "worktree"`.
- The changelog sorter is `node .claude/skills/ac/organize.js` (run from the repo root); `commit` and `release`
  both call it, so the changelog is always sorted before it is committed or released.
- This `/ac` is the Claude Code toolkit only; it has nothing to do with the in-game `/ac` admin command.
