# Aranarthium set interactions - checklist for new abilities

Each Aranarthium armor set boosts one bending sub-element as a whole. Some boosts hook ProjectKorra events and reach
every ability of the sub-element on their own, including addon abilities (JedCore, ProjectAddons, Hyperion). Others
change how an ability sources, targets or applies effects, so each ability has to call the set's Utils itself.

Whenever an ability of one of these sub-elements is **created in AranarthCore** or **enabled in an addon plugin**, go
through its row below. Mention the set interaction to the user and say which calls were added.

## Rules for every sub-element

- **Extend the sub-element's ability class** (`CombustionAbility`, `BloodAbility`, `SoundAbility`, ...). Every generic
  hook checks the class (`instanceof XAbility`), never the ability's name.
- **Attributes:** the stat boosts that scale abilities (Scorched Nether pressure, Soulbound Night reach) change
  `@Attribute` fields while PK recalculates them in `start()`. A stat only gets the boost if it is an `@Attribute` field
  with one of the standard names below, and the ability reads it only after `start()`. Anything applied before `start()`
  misses the boost (EnergyBurst's fall burst had to be reordered for this). An ability that has to pick its target or
  source first calls `AranarthBendingUtils.calculateAttributesEarly(this)` right after reading its config. The rank scaling
  (`RankBoostUtils`) works the same way for every element, grouping stats by the end of their name (`...Range`,
  `...Radius`, `...Speed`, `...Duration`), so check that a new name lands in the right group.
- **Damage through `DamageHandler.damageEntity(target, damage, this)`**, which fires `AbilityDamageEntityEvent`. The
  damage hooks (Ardent, Elven, Scorched Blast-proof) never see a direct `entity.damage()` or `setHealth()`.
- **Gate checks:** `AranarthiumUtils.hasSubElement(player, Element.X)`, which wraps `BendingPlayer.hasSubElement`
  (temporary sub-elements count, e.g. the Avatar). Every bending bonus skips `arena*` worlds through
  `AranarthiumUtils.isInArena(player)`, except Fae Potion-infused.
- **Cooldown changes:** `AranarthBendingUtils.shortenCooldowns`, never `addCooldown`.

## Per sub-element

| Set / sub-element | Automatic (nothing to do) | A new ability must |
|---|---|---|
| **Aquatic / Blood** | Nothing, the set works through the ability | Call `BloodbendingUtils.canBloodbendNow(bPlayer)` next to `canBend` (night rule). Right after `start()`, on the target: `if (isStarted() && AquaticArmorUtils.consumeMark(player, target))` skip the charge-up. When the target is released: `AquaticArmorUtils.slowToRecover(player, target)` (if the ability clears slowness on release afterwards, keep the returned time and call `reapplySlowToRecover`). On the cooldown: `bPlayer.addCooldown(this, AquaticArmorUtils.getEbbCooldown(player, cooldown, brokeFree))`, where `brokeFree` is true when the target died or escaped early. |
| **Ardent / Metal** | Spiked strikes and Momentum, on every hit through `DamageHandler` | Nothing more. Shrapnel is a sword input, not an ability hook. |
| **Dwarven / Lava** | Heat-forged on `AbilityStartEvent` (not passives), Smith's strikes on melee | Nothing more. |
| **Echo / Sound** | Echoing cooldowns shortens every ability whose element is `SoundAbility.SOUND` | Extend AranarthCore's `SoundAbility` (ProjectAddons has its own unrelated `SoundAbility`). Resonance only holds Amplification, by design. |
| **Elven / Plant** | Trail of bloom, on every hit through `DamageHandler` | Nothing more. Ingrained only starts Regrowth, by design. |
| **Fae / Healing** | Splash and lingering potions, PK HealingWaters (its own hook, excluded from Potion-infused) | Heal through `FaeArmorUtils.heal(player, target, amount)` instead of `setHealth` (Grove healing, Mutual mending, Shared blessings). Absorption or Regeneration durations go through `FaeArmorUtils.getLastingCareTicks(player, ticks)`. If the ability needs a water source: when there is none, `FaeArmorUtils.findInfusingPotion(player, isHarmful)` (null = no source, stop), then on landing `FaeArmorUtils.deliverInfusedPotion(player, target, potion, isHarmful)`. A channelled ability waits for `FaeArmorUtils.hasInfusionFocus(castStart)` first. See HealingHelix, MendingWaters, CorruptingHelix (`isHarmful = true`). |
| **Scorched / Combustion** | Blast-proof on its own hits through `DamageHandler`, fire put out when the ability ends, Nether pressure on matching attributes (Range; Speed, SmokeSpeed, FlightSpeed; Damage; AoeRadius, BlockDamageRadius, DamageRadius, ExplosionRadius, Power, Radius) and Thick smoke (PuffLifespan) | Guard any direct self-damage or self-ignite: `if (!ScorchedArmorUtils.isBlastProof(player)) { player.damage(misfireDamage); }` (Barrage, CombustiveStrike). If it needs a fire source: also accept `ScorchedArmorUtils.hasBurningSource(player, radius)`, or `findBurningSource` to launch from that entity (JetFumes, NoxiousFumes). Smoke that blinds or nauseates: skip those effects when `ScorchedArmorUtils.isSmokeImmune(living)`; a `SmokeField` already does. Where it explodes on something, call `CombustionSmokeUtils.leaveSmoke(this, center)` (Barrage, CombustiveStrike); addon abilities leave that smoke through a generic hook. How long it lingers follows the `Damage` attribute, and its number of clouds and spread follow the largest blast radius attribute. An addon ability that explodes in mid-air on release goes in `AIMED_EXPLOSIONS`. |
| **Soulbound / Spiritual** | Night reach on matching attributes (Range, MinRange, MaxRange, PossessRange, Radius, AuraRadius, ScreamRadius) | Every debuff duration on a target goes through `SoulboundArmorUtils.extendCurse(player, ticks)`, e.g. `new PotionEffect(SLOWNESS, SoulboundArmorUtils.extendCurse(player, 60), 1)`. `AranarthBendingUtils.applyRandomSpiritEffect` already does. Buffs on the caster are not curses. This stays per-ability on purpose: most debuffs land outside a damage event, so a generic hook could not tell which ability applied them without risking a double extension. |

New stat names: if a new ability's range, speed, damage or blast/area radius uses a name not listed above, add it to
the set's `*_ATTRIBUTES` in `ScorchedArmorUtils` / `SoulboundArmorUtils`. First check that no existing ability of the
sub-element uses that name for something else.

## Enabled addon abilities (audit 2026-12-11)

All of them get their set's interactions through the generic hooks. Nothing in the addon plugins was changed.

| Sub-element | Enabled addon abilities | Notes |
|---|---|---|
| Blood | none | PK/JedCore Bloodbending, BloodPuppet are disabled; ProjectAddons BloodGrip has no config entry |
| Metal | PK Extraction, FerroControl; JedCore MetalFragments; Hyperion MetalCable | Only MetalFragments deals damage (DamageHandler). JedCore MagnetShield is disabled, replaced by AranarthCore's MagneticField passive (no damage) |
| Lava | PK LavaFlow; JedCore Fissure, LavaDisc, LavaFlux, LavaThrow; ProjectAddons LavaSurge, MagmaSlap | Heat-forged on start |
| Sound | none | ProjectAddons Deafen, SonicWave, VocalMimicry are disabled and use ProjectAddons' own Sound class |
| Plant | none | |
| Healing | PK HealingWaters | Own Fae hook; Potion-infused excluded on purpose |
| Combustion | Hyperion Combustion; ProjectAddons Explode | PK/JedCore Combustion disabled. Explode's `Radius` was added to Nether pressure |
| Spiritual | JedCore Meditate | Self-buffs only: no curse, no reach stats |
