# /ac announcement

Drafts the next Discord update post for the Aranarth Announcements channel, covering everything shipped since the
last announcement, in Toku's voice. It only writes a draft file: it never posts to Discord.

Arguments (optional): a date `YYYY-MM-DD` to cover changes since then instead of the last announcement, or a focus
word (e.g. `bending`) to lead with that theme.

## 1. Find the last announcement

Announcements channel ID: `1524826274663764078`. Read the bot token from `discord-bot/.env` (`DISCORD_TOKEN`) without
printing it, and fetch the latest messages:

```
DISCORD_TOKEN=$(grep '^DISCORD_TOKEN=' discord-bot/.env | cut -d= -f2- | tr -d '\r"') && \
curl -s -H "Authorization: Bot $DISCORD_TOKEN" \
  "https://discord.com/api/v10/channels/1524826274663764078/messages?limit=10"
```

- Never echo the token, put it in a file, or pass it anywhere except this Discord API call.
- Take the timestamp of the newest announcement written by Toku (an update post, not a one-line notice). Also
  read the last two or three posts' content to refresh the tone below.
- If the call fails (token missing, 401, network), say so and ask for the date of the last announcement instead.

## 2. Collect what changed since then

```
git log --no-merges --after="<date>" --format="%h %ad %B----" --date=short
```

- Ignore `chore: add ticket attachment ...` commits, `.claude/` tooling, code style, refactors and version bumps.
- Use the changelog bullets (`src/main/resources/changelog/changelog v.X.Y.txt`, and the previous version's file
  if the range spans a release) for player-facing wording and categories.
- Skip routine bug fixes unless one was a major or widely felt problem (an outage, lost items, a dupe fix).

## 3. Pick the headline items

Be selective: aim for about 10 entries at most. Headline items are new skills, combos and abilities, new systems,
big Dominion features, new languages, command renames and notable item or Aranarthium buffs. Small tweaks
(single-ability sourcing, arena binding, minor tool tweaks, niche QoL) roll into a closing "Plus plenty of smaller
changes and bug fixes" line.

## 4. Write it in Toku's style

- Opens with `Hello hello!` or `Hi everybody!` and one warm intro line.
- Warm, casual and friendly, with light emoji (😄 ❤️ 🙂).
- Each item is a `**Bold Title**` followed by a single-sentence description. **No bullet points**: flat bold title
  + description lines.
- With many items, group them by theme (Bending, Dominion, Aranarthium, Quality of Life ...) with a short bold
  theme line.
- Ends with a thank-you line, then `~Toku`, then the role ping `<@&1516255725205192855>` on its own line.
- Player-facing names and commands, no issue numbers, no developer terms.

## 5. Respect Discord's 2000-character limit

Each message must be under 2000 characters. If the post is longer, split it into sections headed
`===== MESSAGE 1 =====`, `===== MESSAGE 2 =====`, ... with the greeting only in the first and the sign-off + role
ping only in the last. Verify every section's length with a script (count characters, not bytes, e.g. with
`node`) before handing it over.

## 6. Save and report

Overwrite `temp/announcement_draft.txt` without asking (the gitignored `temp/` folder at the repo root, never the
repo root itself). Reply with the path, the date range covered, the headline item titles, and each message's
character count. Do not paste the whole post into the reply.
