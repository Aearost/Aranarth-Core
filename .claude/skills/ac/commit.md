# /ac commit

Turns the finished work into one commit that reads exactly like the user's own ~2,900 commits, with the changelog
updated in the same commit. **Nothing is staged, written to the changelog, committed or pushed until the user
approves the plan in step 3**, every time, even when they asked for `/ac commit push`. The standing "no commits" rule
still applies everywhere else.

Arguments (any order, all optional):
- `push` - push `dev` to `origin` after committing.
- `no-changelog` - commit without a changelog entry.
- `#NNN` - the GitHub issue this closes, if the conversation did not already name one.

**Nothing to commit but `push` given** (or `/ac push`): skip to step 6 after showing the unpushed commits
(`git log --oneline origin/dev..dev`) and asking **Push** / **Cancel**.

## 1. Look before touching anything

Run `git status --porcelain`, `git diff --stat`, `git diff --cached --stat` and `git branch --show-current`.

- Commits go on `dev`. On any other branch, stop and ask.
- Sort the changes into **ours** (files this session changed for the feature/fix) and **other** (changes that were
  already there or that belong to something else). Commit only ours. If it is unclear whether a file belongs, ask
  with one question listing the files, rather than guessing.
- Untracked files that belong to the work (new classes, lang keys, resource pack JSON, docs) get `git add`ed.
  Never add: `temp/`, `target/`, `.claude/settings.local.json`, `backups/`, `*.env`, credentials, logs, jars, or
  anything else `.gitignore` would normally cover. If a file looks like a secret, stop and warn.
- If a file mixes our hunks with someone else's unrelated hunks, say so and ask before staging it whole.

## 2. Write the commit message

Mirror the user's style. Measured over their history: **no subject/body split, no blank lines, no prefixes, no
trailing periods, no `Co-Authored-By` or other trailers**, issue references always at the end of a line.

- **One line per player-facing change**, written as a single plain-English sentence. The first line is the
  headline change. Further lines (directly below, no blank line) are either additional changes made in the same
  commit or one-line clarifications of the headline (see the relic examples below).
- **Openers**, in order of how often the user uses them: `Fixed ...`, `Added ...`, `Implemented ...`,
  `Removed ...`, `Changed ...`, `Updated ...`, `Made ...`, `Renamed ...`, `Allowed ...`, `Prevented ...`. Behavior
  changes are often phrased as the subject doing something: `<Thing> now <does X>` / `<Thing> no longer <does Y>` /
  `<Thing> can now ...`.
- Write for players, not developers: name the item, command, ability or GUI the way players see it
  (`/d add <player> <dominion>`, `Ardent Aranarthium`, `the Sawmill`). Code identifiers only for purely technical
  commits (`Centralized all AFK functionality into AfkUtils`).
- **Issue references go on the same line, at the very end, after a single space**: `... to the maximum #533`.
  Never on a line of their own, never `Closes #533`, never in parentheses. Put the `#NNN` on the line the issue
  is about (normally the first). Only use an issue number the user gave or that the session worked from; never guess.
- US English ("Armor", "color"), no em/en dashes, no emoji.
- Keep each line under ~200 characters; split into a second line rather than chaining many clauses.

Real examples from the log (copy their rhythm):

```
Sandbending abilities now all have a configurable chance to blind targets on hit #528
```
```
Ardent Aranarthium now also boosts Crossbows, with bolts bursting into iron Shrapnel shards
Removed the Crossbow buff from Elven Aranarthium
```
```
Added support for aliases for combos #527
Added support to use FrostBreath (JedCore) instead of IceBreath (Hyperion) in the IceDrill (Hyperion) combo
```
```
Kyoshi's Fans now fight as a pair of weapons #121
Each fan has independent damage and cooldowns, swung with left-click and right-click
Made Kyoshi's Fans close while the attack is on cooldown, not the bending ability
```
```
Fixed sneak actions not working in Dominions with bending disabled
```

Before writing, run `git log --no-merges -n 40 --format='%B----'` to refresh the feel of the latest wording,
especially for the same feature area.

## 3. Get the user's approval (always, before any change)

Decide the changelog bullet(s) using the rules in step 4, but do not write them yet. Then show, compactly:

- The commit message, exactly as it will be committed (in a code block).
- The files to be committed, marking new ones (`new`), and any modified files left out (`left out`).
- The changelog bullet(s) with prefix and category, or why there is none.
- Whether it will be pushed to `origin/dev`.

Then ask with AskUserQuestion: **Commit**, **Commit and push** (list the one that matches the request first),
**Edit** (the user says what to change; apply it, show the plan again and re-ask), **Cancel**. Stop on Cancel and
leave the working tree as it was. No answer means no commit: never proceed on silence or on an earlier approval
from another commit in the session.

## 4. Update the changelog (unless `no-changelog`)

File: the highest `src/main/resources/changelog/changelog v.X.Y.txt`. Its version must match `version:` in
`src/main/resources/plugin.yml`; if not, stop and ask.

1. Decide which commit lines are changelog bullets. Additional changes are bullets; a line that only explains
   the headline (like "Each fan has independent damage...") is not.
2. **Skip follow-ups to unreleased work.** If the change fixes or tweaks something that was itself added in this
   same unreleased version (its bullet is already in this changelog), do not add a `[~] Fixed ...` bullet: players
   never saw the bug. Mention it to the user instead; if the existing bullet is now inaccurate, propose a reword and
   only edit it with their OK.
3. Prefix: `[+]` something new (feature, command, buff, support), `[~]` a fix or a change to existing behavior,
   `[-]` a removal, nerf or new restriction ("no longer", "can no longer", "Removed").
4. Bullet text: the commit line with the issue reference dropped (the changelog normally leaves `#NNN` out). It
   may be trimmed to the player-relevant part (e.g. drop "more to be added over time").
5. Category: pick from the section headers that exist in the current file (as of 1.18: World & Events; Bending &
   Abilities; Dominion; Aranarthium, Items & Crafting; Economy, Jobs & Quests; Chat, UI & Sounds; Quality of Life;
   Cross-server & Technical; Miscellaneous). Append the bullet at the bottom of that category. Never invent a new
   category without asking.
6. Run `node .claude/skills/ac/organize.js` so the file stays sorted `[+]`, `[~]`, `[-]`.
7. Purely internal commits (version bumps, `.claude/` tooling, docs, build config) get no changelog entry unless
   the user asks for one.

## 5. Commit

1. Confirm the build still compiles if Java changed and nothing compiled it since the last edit:
   `"/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4/plugins/maven/lib/maven3/bin/mvn" -q -o compile`.
   A failing build stops the commit.
2. Stage exactly the approved files plus the changelog: `git add -- <file> <file> ...` (never `git add -A` or `.`).
3. Write the message to a scratchpad file and run `git commit -F <file>` so multi-line messages survive intact.
   Never `--amend`, never `--no-verify`.
4. Show `git log -1 --stat --format=%B` to the user.

## 6. Push (only when the user picked "Commit and push" in step 3)

1. `git fetch origin` then check `git status -sb`. If `origin/dev` has commits we lack (the Discord bot pushes
   ticket attachments to master, and other machines may push to dev), run `git pull --no-rebase origin dev`; on
   conflict stop and show the conflicting files.
2. `git push origin dev`. Never force-push.

## 7. Report

End with: the commit hash and message, the changelog bullet(s) and category added (or why none), whether it was
pushed, and any other modified files that were left out on purpose. Replace the usual "Suggested Commit Message"
block with this, since the commit now exists.
