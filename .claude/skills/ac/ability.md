# /ac ability

Three agents do the work: `pk-ability-scout` and `canon-bending-scout` build the catalog, `ability-designer` writes
proposals. Everything lives in `docs/ability-lab/`:

```
docs/ability-lab/
  catalog/projectkorra/<scope>.md   one per scope, from pk-ability-scout
  catalog/canon/<scope>.md          one per scope, from canon-bending-scout
  catalog/INDEX.md                  totals + refresh dates, written by this skill
  proposals/<YYYY-MM-DD>-<focus>.md one per propose run
  decisions.md                      every approved / maybe / rejected idea with the user's note
```

Scopes: `air`, `water`, `earth`, `fire`, `chi`, `avatar` (Avatar State, energy, spirit). Never run agents with
`isolation: "worktree"`.

## `research [scope|all] [pk|canon]`

The catalog is expensive to build and changes rarely, so it is cached: refresh a scope only when asked or when its
file is missing or older than ~3 months.

1. Tell the user how many agents will start (all + both = 12) and that they run in the background.
2. Start one agent per scope per source, all in one message so they run in parallel:
   - `pk-ability-scout` with "Scope: <scope>. Output file: docs/ability-lab/catalog/projectkorra/<scope>.md".
   - `canon-bending-scout` with "Scope: <scope>. Output file: docs/ability-lab/catalog/canon/<scope>.md".
3. As each finishes, relay its short summary. When all are done, rewrite `catalog/INDEX.md`: a table of scope,
   source, total, installed count, refresh date, plus the scouts' "best Survival uses" lines collected into one
   list. That list seeds the next propose run.
4. Do not commit; the user decides when to `/ac commit` the catalog.

## `propose [focus] [count]`

`focus` is an element, sub-element, Survival theme (farming, mining, building, travel, fishing, smelting, mobs,
water, light) or `any`; `count` defaults to 10.

1. Check `catalog/INDEX.md` exists. If the focus's catalogs are missing, offer to run `research` for that scope first.
2. For `count` above 12 or focus `any`, split the work: one `ability-designer` per element (or per theme), each with
   its share of the count and its own output file, then merge them into one
   `proposals/<date>-<focus>.md`, dropping duplicates across agents.
3. Otherwise start one `ability-designer` with "Focus: <focus>. Count: <count>. Output file:
   docs/ability-lab/proposals/<date>-<focus>.md".
4. Read the result yourself and check every proposal against the house rules before showing it: no real place or
   people names in ability names, no duplicate of an installed ability, an exploit review that actually names
   guards, tunables meant for `abilities.yml`. Fix or drop weak ones and say which.
5. Reply with the one-line pitch list, then offer `review`.

## `review [proposal file]`

Publish an editable review page (the user likes deciding per item on a page): one card per proposal showing every
field, with Approve / Maybe / Reject buttons, a priority (1-3), and a notes box, saved to the page's database.
Read the artifact guide topics (`pages`, `design`) before the first publish. Then save a project memory with the
page URL, the db shape, and "read back when the user says to apply the ability review", like the other review-page
memories.

## `apply [proposal file]`

1. Read the review page's saved decisions.
2. Append every decided idea to `docs/ability-lab/decisions.md` (date, name, element, decision, priority, note).
   Rejected ideas stay there forever so designers never re-propose them.
3. For approved ideas, ask whether to open GitHub issues for them (one per ability, body = the proposal section) or
   to start implementing one. Implementation follows the Ability rules in `CLAUDE.md`, including the Aranarthium
   interaction checklist and `abilities.yml` tunables, and the usual exploit review.
