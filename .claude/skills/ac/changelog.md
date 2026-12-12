# /ac changelog

Two modes:

- `/ac changelog` sorts the latest changelog.
- `/ac changelog next [version]` starts the next version: an empty changelog file with the category headers, plus
  the `plugin.yml` version bump.

## Sort (`/ac changelog`)

Sorts the bullets of every category in `src/main/resources/changelog/changelog v.X.Y.txt`:

1. All `[+]` entries, then all `[~]` entries, then all `[-]` entries.
2. Inside each group the sort is stable: an entry that was higher on the list stays higher.

Category headers, blank lines, the title line and the wording of every entry are never touched.

Steps, run from the repo root:

1. - `node .claude/skills/ac/organize.js --check` lists what would move and exits 1 if the file needs sorting.
   - `node .claude/skills/ac/organize.js` sorts the latest changelog in place.
   - Pass a path to target an older file: `node .claude/skills/ac/organize.js "src/main/resources/changelog/changelog v.1.17.txt"`.
2. With no path, the script picks the highest `changelog v.X.Y.txt`. Old files named `changelog.txt` or
   `changelog.v.1.1.txt` are only sorted when passed explicitly.
3. Report how many entries moved. Do not commit: `/ac commit` and `/ac release` take care of that.

Rules:

- Never reword, re-prefix or move an entry to another category here. Re-categorizing is a separate request
  (see the changelog structure memory) and needs the user's OK.
- A line inside a category that does not start with `[+]`, `[~]` or `[-]` stays attached to the bullet above it.
- A changelog that is already sorted is left byte-for-byte unchanged, including CRLF vs LF line endings.

## Next version (`/ac changelog next [version]`)

Also used for "start the next version", "create the 1.19 changelog", and by `/ac release` step 6.

1. Check the current version has been released: `gh release view <current>` should show a release (draft or
   published). If not, say so and ask before starting the next version, since new entries would otherwise land in
   the wrong file.
2. Run `node .claude/skills/ac/organize.js --next` (or `--next <version>` when the user named one). It:
   - creates `changelog v.<next>.txt` with the line `AranarthCore v. <next>` and every category header of the latest
     file, separated by blank lines, with no entries and no trailing newline (the same shape as the hand-made files);
   - sets `version:` in `src/main/resources/plugin.yml` to `<next>` (add `--no-plugin-yml` to skip that);
   - refuses if the file already exists.
   The default next version adds 1 to the last part: 1.18 becomes 1.19, 1.9 becomes 1.10. Use `--next 2.0` for a
   major jump.
3. Report the new file and the categories it carries over. Do not commit. If the user wants it committed, that goes
   through `/ac commit` with `no-changelog` and the message
   `Created the <next> changelog file and updated plugin.yml to <next>`.
