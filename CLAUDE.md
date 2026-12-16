# AranarthCore

Paper/Bukkit plugin (Java) for the Aranarth network: Survival + SMP backends behind a Velocity proxy.
Build: IntelliJ's bundled Maven, offline: `"/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4/plugins/maven/lib/maven3/bin/mvn" -q -o compile`.

These rules apply to every new file AND every line added to an existing file. When you touch a file, the code you
write must follow them even if the surrounding code has not been cleaned up yet.

## Never rename persisted strings

Style work never changes PDC keys or values, config paths, lang keys, DB tables/columns, permission nodes, command
names or aliases, item model keys, resource pack paths or anything else that is stored or typed by players. Rename the
Java identifier, keep the string.

## Formatting

The shared settings live in `.editorconfig` and `.idea/codeStyles/Project.xml`, so IntelliJ's Reformat Code
(Ctrl+Alt+L) and Optimize Imports (Ctrl+Alt+O) produce exactly these rules.

- **Indent:** 4 spaces, never tabs.
- **Continuation indent:** 8 spaces relative to the statement. Every wrapped line of the same statement sits at that
  same +8 level - no stair-stepping, never aligned under an opening parenthesis.
- **Braces:** always, on every `if`, `else`, `for`, `while` and `do`, with the body on its own line. No one-liners,
  not even `if (x) return;`.
- **else / catch / finally:** on the same line as the closing brace: `} else {`, `} else if (...) {`, `} catch (...) {`.
- **Class body:** one blank line after the class's opening brace, no blank line before its closing brace. One blank
  line between members. Never two blank lines in a row anywhere.
- **Method bodies:** one blank line between logical steps and after a block of guard clauses. No blank line directly
  after a method's `{` or before its `}`.
- **Line length:** wrap at 160 characters.
- **No alignment padding:** one space where one space belongs. Never pad to line up columns, values or `@param` text.
- **Whitespace:** no trailing whitespace, every file ends with a newline, always `) {` never `){`.

## Imports and syntax

- **Imports:** explicit only, never wildcards (including `static ...CustomKeys.*`). Order: all other imports, blank
  line, `java.*`/`javax.*`, blank line, static imports. Alphabetical within each group.
- **Fully qualified names:** always import and use the simple name. Only when two classes with the same simple name
  are used in one file, write BOTH fully qualified and import neither.
- **var:** never. Always write the type.
- **Null checks:** `Objects.nonNull(x)` / `Objects.isNull(x)`, never `x != null` / `x == null`.
  Check before use: never call a method on a value and null-check it afterwards.
- **switch:** arrow form only (`case X -> ...`). No colon-and-break switches.
- **final:** on fields whenever possible. Never on parameters or local variables.
- **ASCII only** in code and comments: no em/en dashes, no arrows (`→`, and avoid `->` as an arrow in prose). Use a
  plain `-` (e.g. `// Player UUID - cushion entity UUID`, `// 5-10 screams`). Player-facing text (lang files, string
  literals shown to players) is exempt.
- **Logging:** `AranarthCore.getInstance().getLogger()` (it already prefixes `[AranarthCore]`, so never add `[AC] `).
  Never `Bukkit.getLogger()`. IntelliJ live template: type `log` + Tab.
- **Colors:** always `&` codes through ChatUtils, never raw `§`. `ChatUtils.chatMessage()` (adds the `[AC]` prefix)
  only for the first component of each chat line, including the first after `Component.newline()`; every appended
  component on the same line, and all GUI names/lore, use `ChatUtils.translateToColor()`. Adventure:
  `LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor("&7..."))`.
  Color helper methods return `&`-prefixed strings. When adding a lang key, every locale file uses exactly the same color codes as
  en_US.

## Naming

- **Constants:** `UPPER_SNAKE` only for values that never change (primitives, strings, immutable collections). A
  `static final` mutable map/set/list is state and is `camelCase`.
- **Event parameter:** `e`.
- **Exception variable:** `e`; `ex` when `e` is already the event; `ignored` when deliberately swallowed, with a short
  comment saying why.
- **Variables:** full descriptive names. `AranarthPlayer` is always `aranarthPlayer`; `worldName` not `wn`,
  `inventory` not `inv`, `location` not `loc`. Single letters only for a plain loop counter that carries no meaning
  (`i`, `j`); a loop over specific coordinates or slots gets a descriptive name (`slot`, `offsetX`). `x`/`y`/`z`,
  `dx`/`dy`/`dz` are fine for actual coordinates.
- **Armor:** always "Armor", never "Armour" - in identifiers, comments and en_US text alike (US English). Stored keys
  keep their existing spelling (see "Never rename persisted strings").
- **Class suffixes:**
  - `...Listener` for every class that implements `Listener` (central dispatchers are `...EventListener`).
  - `...Utils` for static helper classes.
  - `...Manager` only for classes with instances and a start/stop lifecycle (NetworkManager, DatabaseManager).
  - Prefixes as today: `Command...`, `Command...Completer`, `Gui...`.
- **Enums:** every top-level enum lives in `enums/`. A small enum used only by one class may stay nested in it.

## Javadoc

- **Every class** gets a one or two sentence summary starting with a third-person verb (Handles, Provides,
  Represents, Stores) and ending with a period.
- **Methods:** every non-private method, and every private method whose purpose is not obvious from a one-line
  read. Simple getters and setters get NO Javadoc (remove existing ones).
- **Overrides:** skip trivial `@Override` methods (`getName()`, `isSneakAbility()`, `getItem()`). Document overrides
  with real logic (`progress()`). Keep the `onCommand` template (below). Every `@EventHandler` gets a one-sentence doc
  of what it handles.
- **Layout:** summary, blank ` *` line, then tags in the order `@param`, `@return`, `@throws`. No dash after the
  parameter name, no column alignment.
- **Tag text:** capitalized and ending with a period. Boolean returns read "True if ...". Nullable returns say when
  null is returned.
- **Wording:** first sentence is a third-person summary ("Sits the player...", not "Sit the player"). Identifiers
  and literals in `{@code}`. `{@link}` only when the reader would want to jump there. No HTML except `<p>`.
- **One-line `/** ... */`** only for fields and constants. Methods always use the multi-line block.
- **Fields** that need explaining get `/** */`, never a `//` comment. Obvious fields need nothing.
- **No `@author`** tags.

```java
/**
 * Sits the player down on a cushion at their current location.
 *
 * @param player The player.
 * @return True if the player was sat down.
 */
```

## Inline comments

- `// ` with a space, capital first letter, no trailing period. Periods stay between sentences of a multi-sentence
  comment, but not after the last one.
- End-of-line comments only for short unit/value notes (`// 3 hearts`, `// ticks`, `// slot 13`). Anything explaining
  logic goes on its own line above.
- Comment the why and the non-obvious, not the what. No commented-out code, no issue numbers, past bugs or who
  changed something. `//` only, no `/* */` block comments. Section labels in long methods are fine when they help
  scanning.
- **No banner comments:** never put section labels or dashed banners (`// ------` / `// Title` / `// ------`) between
  class members. The Javadoc and member order give a class its structure. A note about a group of members goes in the
  Javadoc of the first one; a nested class's description goes in its class Javadoc.

## Code structure

- **Member order** (applies to new files AND to where new members are inserted in existing files):
  1. static constants
  2. static fields
  3. instance fields
  4. constructors
  5. methods, each public method followed directly by the private helpers it uses
  6. getters and setters
  7. nested types
- **Guard clauses:** return early for invalid cases so the main path reads straight down. No
  `if (sender instanceof Player player) { ...whole body... } else { ... }`; invert it:
  `if (!(sender instanceof Player player)) { ...; return true; }`.
- **Magic numbers:** a named constant when the value repeats or its meaning is not obvious. Ability tunables always go
  in `abilities.yml` via `AbilityConfig`. One-off obvious values (a 0.5 block offset) stay inline.

## Architecture

- **When to create `XUtils`:** as soon as a feature has shared logic (two or more classes call it), static state (maps
  of players, cooldowns, active entities) or a lifecycle (tick/refresh/disable hooks). Handler classes only check the
  event and call into the Utils.
- **Reuse before writing a helper:** before adding any helper method (a lookup, conversion, key/tag format, finder,
  drop, seeded random, math step...), search the whole codebase, the Paper API and the libraries already in use for
  something that takes the same or similar input and gives the same or similar result. Search by what it does, not
  only by name: copies hide under other names (`toLocationKey` and `pack`). If a match exists, do the full evaluation:
  call it as is; generalize it with a parameter (a salt, a key, a location instead of a block); or, when two or more
  features would share it, move it to a common home: the feature family's Utils when only that family uses it,
  otherwise a small general Utils named for its subject (e.g. `BlockPositionUtils`), never `AranarthUtils`. Replace
  every copy you find, not only the new one, and say in the response what was reused, moved or merged and why. Never
  change a persisted format while merging: the shared version keeps the stored format exactly. Avoid deprecated API
  even when it would save a helper.
- **Nothing feature-specific goes into `AranarthUtils` or `PersistenceUtils`.** AranarthUtils is being split into
  feature Utils; PersistenceUtils is frozen (no new feature code).
- **Feature families look alike:** if one member of a family has a Utils class, every member gets one with the same
  shape. Each Aranarthium set has `<Set>ArmorUtils` with `isWearer(Player)` plus one method per effect; shared set
  logic stays shared: `AranarthiumUtils` (piece/set detection, wearer refresh, `isInArena`, `hasSubElement`, set
  effects, scale, and the `spawn` / `playSound` / `playWearerSound` cues every Aranarthium particle and sound goes
  through), `AranarthiumEffectsUtils` (armor animations) and `AranarthiumAppearanceUtils`.
- **Listeners:** never create a new Listener class when an existing one can take the handler. Central per-event
  dispatchers live in `event/listener` (`*EventListener`, delegating to `new X().execute(e)` or a Utils method);
  feature listeners live in `event/listener/grouped`. Say why in the response if a new listener is truly needed.

## Templates

### Command

```java
/**
 * Allows the player to <what the command does>.
 */
public class CommandX implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!player.hasPermission("aranarth.x")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }

        // ...
        return true;
    }
}
```

Commands must work cross-server (state changes propagate through NetworkManager). Ask for the permission node if it
was not given. Completers are `CommandXCompleter implements TabCompleter` with the same class Javadoc shape.

### GUI

```java
/**
 * Displays the <name> GUI, which lets the player <purpose>.
 */
public class GuiX {

    private final Player player;
    private final Inventory gui;

    /**
     * Creates the GUI for the given player.
     *
     * @param player The player viewing the GUI.
     */
    public GuiX(Player player) {
        // ...
    }

    /**
     * Opens the GUI for the player.
     */
    public void openGui() {
        // ...
    }

    private Inventory initializeGui() {
        // ...
    }
}
```

Never close and reopen to refresh a GUI; update slots in place through
`getOpenInventory().getTopInventory().setItem()`. Clicks are handled in a `GuiXClick` handler routed from the central
InventoryClickEventListener.

### Custom item

```java
/**
 * Represents the <name>, <one line on what it does>.
 */
public class X implements AranarthItem {

    @Override
    public ItemStack getItem() {
        ItemStack item = new ItemStack(Material.X, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        // ...
        item.setItemMeta(meta);
        return item;
    }

    @Override
    public String getName() {
        return "&8&lX";
    }
}
```

Every new custom item also needs: the two resource pack JSON files under `src/main/resources/pack/assets/aranarthcore/`
(the user uploads the PNG), a usage rule in CustomItemUtils (ask which recipes/stations it may be used in) and an entry
in the `/creative items` GUI (GuiCreativeItems).

### Event handler

```java
/**
 * Handles <what> when <trigger>.
 */
public class X {

    /**
     * <One sentence on what this handles>.
     *
     * @param e The event.
     */
    public void execute(BlockBreakEvent e) {
        // Replace with the real relevance check
        if (!isRelevant(e)) {
            return;
        }

        XUtils.doTheThing(e);
    }
}
```

### Ability

- Read 2-3 existing abilities of the same element first and match their naming, comments and structure.
- Every tunable (damage, cooldown, range, duration, speed, radius, knockback, stun, effect ticks, thresholds) goes in
  `abilities.yml` under the ability's section and is read with `AbilityConfig.getX("Ability.Key")`. Prefer adding a new
  key over changing an existing default.
- Register permissions in PermissionUtils following the existing node patterns.
- Reuse existing utils (e.g. `AranarthUtils.isSurvivalWorld()`) instead of one-off helpers.
- Credit a player who suggested the ability: check the issue author with `gh issue view` (skip if Aearost opened it) and
  append `<IGN> (Inspiration)` to `getAuthor()`, e.g. `"Aearost (Maintainer), jedk1 (Inspiration)"`. Use the in-game name if
  the issue states it, otherwise ask which name to credit.
- If the ability unlocks at a later rank than its sub-element, add it to the /ranks GUI in F-A-W-E-C order.
- Rank-gated abilities (combos included) are locked by rank in Survival but unlocked for everyone in the arena: add the
  rank to `RankCanBindHook` (which already lets everything through in the arena), the node to its rank's block in
  `PermissionUtils.setRankPermissions()` and to the arena list in `toggleArenaBendingPermissions()`.
- **Aranarthium set interactions:** a Blood, Metal, Lava, Sound, Plant, Healing, Combustion or Spiritual ability (new
  in AranarthCore or newly enabled in an addon) must respect its set's boosts. Follow
  `docs/aranarthium-ability-interactions.md`: extend the sub-element's ability class, deal damage through
  `DamageHandler`, keep scaled stats as standard-named `@Attribute` fields read after `start()`, and add the per-ability
  calls in its row (e.g. `SoulboundArmorUtils.extendCurse` on every Spiritual debuff). Say in the response which
  interactions apply.
- Ask before deciding anything ambiguous.
