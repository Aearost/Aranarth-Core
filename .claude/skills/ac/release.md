# /ac release

Creates the GitHub release for the current version, as a **draft** the user publishes themselves. Running this skill
is not by itself permission to change anything: **the user approves the plan in step 2b before any commit, merge,
push, build or release happens**. Publishing the draft is always the user's own click on GitHub.

Arguments (optional): a version (defaults to `version:` in `src/main/resources/plugin.yml`), `notes-only` (only write
the release notes file, touch no git state), `no-merge` (skip the merge/push and build from the current `master`).

## 1. Preflight (stop and report on any failure)

1. `git branch --show-current` is `dev`, and `git status --porcelain` shows no tracked changes. Uncommitted work
   means: list it and ask whether to `/ac commit` it first or leave it out of the release.
2. Version `X.Y` matches across `plugin.yml`, the latest `src/main/resources/changelog/changelog v.X.Y.txt` and its
   first line `AranarthCore v. X.Y`. `gh release view X.Y` must fail (no existing release or tag with that name).
3. Run `node .claude/skills/ac/organize.js --check`. If it is not organized, note it for the plan; after approval in step 2b, run it without
   `--check` and commit the result with the message `Organized the X.Y changelog`.
4. Compile: `"/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4/plugins/maven/lib/maven3/bin/mvn" -q -o compile`.

## 2. Release notes (before any git changes, so the user approves them with the plan)

Read the bodies of the last three releases for tone (`gh release view <v> --json body -q .body`), then write
`temp/release_notes_X.Y.md` from the changelog. Exact layout:

```
### <Theme A>, <Theme B>, and <Theme C>
This release <brings|introduces|expands> <one sentence naming the 3-5 biggest things, ending without a period>
- <headline change>
- <headline change>
...

Many bug fixes and minor additions and changes. See changelog for full release notes.
```

Rules, taken from 1.10 - 1.17:
- **Title:** `### ` + the two or three biggest themes, comma-separated with an Oxford comma and a lowercase `and`
  (`### Avatar Relics, Aranarthium Textures, and Per-World Bending`). Title Case for the themes.
- **Intro:** one sentence starting `This release brings ...` / `This release introduces ...` / `This release expands
  ...`, summarizing the themes plus a broad nod to the rest. No trailing period.
- **Bullets:** 6-15 `- ` lines, ordered by player impact (biggest systems first, small QoL last), not by changelog
  category. No trailing periods. Each bullet is one sentence that may **merge several related changelog entries**
  (`Added Kyoshi's Fans, Mai's Knives, Aang's Glider, ...`; `/d rank now shows ..., /d home is no longer ..., and
  ...`). Prefer `Added` / `Implemented` / `Reworked` / `<Thing> now ...`. Use the player-facing names and commands.
- Leave out pure fixes unless one is big enough to headline (a dupe, lost inventories, a large cross-server fix:
  `Fixed numerous cross-server issues, including ...`). Leave out internal or tooling entries (code style,
  Claude rules, refactors like "Centralized ... into AfkUtils") entirely. Never mention issue numbers.
- **Footer:** blank line, then exactly `Many bug fixes and minor additions and changes. See changelog for full release notes.`
- Same English rules as the codebase prose: US spelling, no em/en dashes.

Show the user the title and bullets in the reply (short), and say the full file is at `temp/release_notes_X.Y.md`.
With `notes-only`, stop here.

## 2b. Get the user's approval (always)

Show the plan in one short list: the version, how many commits on `dev` are not on `master`
(`git log --oneline origin/master..dev | wc -l`), whether the changelog needs an "Organized" commit, the release
title and bullets, and the actions that follow (push dev, merge into master with `Merge branch 'dev'`, push master,
build, create the draft with the jar and changelog). Then ask with AskUserQuestion: **Release** / **Edit notes** (apply
their changes to the notes file and re-ask) / **Cancel**. Nothing in steps 3 - 6 runs without "Release" in this
run, and the step 1.3 "Organized the X.Y changelog" commit also waits for it.

## 3. Merge dev into master and push

The Discord bot pushes `chore: add ticket attachment ...` commits straight to `master`, so master is usually ahead
of the local copy.

1. `git fetch origin`
2. `git push origin dev` (pull `--no-rebase` first if `origin/dev` is ahead; stop on conflicts).
3. `git checkout master` then `git pull --ff-only origin master`.
4. `git merge --no-ff dev -m "Merge branch 'dev'"` (the exact message used for every past release). On a conflict:
   `git merge --abort`, `git checkout dev`, and report the files. Never resolve release conflicts silently.
5. `git push origin master`. Never force-push.

## 4. Build the jar from master

1. Still on `master`: `"/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4/plugins/maven/lib/maven3/bin/mvn" -q -o clean package`.
   Do not pass `-Ddeploy.dir` - the release build must not overwrite the test servers' jars.
2. Check `target/AranarthCore.jar` exists, was just written, and its `plugin.yml` says the right version:
   `unzip -p target/AranarthCore.jar plugin.yml | grep '^version:'`.
3. Copy the changelog to the asset name the releases use (dots, no space):
   `cp "src/main/resources/changelog/changelog v.X.Y.txt" "temp/changelog.v.X.Y.txt"`.

## 5. Create the draft release

```
gh release create X.Y --draft --target master --title "AranarthCore v. X.Y" \
  --notes-file temp/release_notes_X.Y.md target/AranarthCore.jar "temp/changelog.v.X.Y.txt"
```

- Tag `X.Y` (no `v`), title `AranarthCore v. X.Y`, assets exactly `AranarthCore.jar` and `changelog.v.X.Y.txt`.
- A draft does not create the tag until it is published; that is expected.
- Do not pass `--latest` or `--prerelease`; the user publishes from the GitHub UI and it becomes Latest then.

## 6. Back to dev

1. `git checkout dev` then `git merge --ff-only master` so dev carries the merge commit and the bot's attachment
   commits, then `git push origin dev`. If fast-forward is impossible, stop and report.
2. Ask whether to start the next version now. If yes, run `/ac changelog next` (see `changelog.md`), then offer
   to commit it with `Created the <next> changelog file and updated plugin.yml to <next>` (this commit gets the same
   approval step as `/ac commit`).

## 7. Report

The draft's URL (`gh release view X.Y --json url -q .url`), the merge commit hash, the jar size and version, and a
reminder that the draft still needs publishing. Then delete `temp/changelog.v.X.Y.txt`; keep the notes file until
the user confirms the release is published.
