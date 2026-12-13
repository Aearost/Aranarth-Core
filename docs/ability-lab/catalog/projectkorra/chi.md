# ProjectKorra abilities - Chi

Refreshed: 2026-12-13. Sources checked: PK core source + ConfigManager, JedCore-1.21.11 source, Hyperion source, ProjectAddons.jar (plugin.yml, class list), AranarthCore abilities/chiblocking + abilities.yml, Survival test server configs (ProjectKorra, JedCore, Hyperion, project_addons.yml), ProjectAddons wiki, projectkorra.com DaggerThrow+ page, StrangeOne101/Paralyze repo. Total: 28 abilities (22 installed).

## Combos

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| ChiblockJab | ProjectAddons | Combo | yes | Stronger jab that chiblocks the target (Right, Left, Right on Jab; 5s cooldown, 2s block) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/ChiblockJab |
| FlyingKick | ProjectAddons | Combo | yes | Launches the user through the air (LaunchPower 1.85) kicking opponents for 6 damage; sneak + click on SwiftKick | Fast gap-closing travel | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/FlyingKick |
| Immobilize | ProjectKorra | Combo | yes | QuickStrike > SwiftKick > QuickStrike > QuickStrike paralyzes the target for 2.5s (10s cooldown) | Pins a hostile mob or player in place | core chiblocking/combo/Immobilize.java |
| WeakeningJab | ProjectAddons | Combo | yes | Stronger jab that weakens the target so later attacks deal 1.5x damage for 3s (Left, Left, Right on Jab) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/WeakeningJab |

## Core

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| AcrobatStance | ProjectKorra | Click | yes | Toggle stance: Speed and Jump boost plus higher chiblock chance, drains hunger faster | Travel/parkour speed | core chiblocking/AcrobatStance.java |
| Backstab | JedCore | Click | yes | Hit a target in the back (within 90 degrees) for 10 damage and a temporary chiblock, 5s cooldown | - | JedCore-1.21.11 ability/chiblocking/Backstab.java |
| DaggerThrow | AranarthCore | Click | yes | Rapid left-clicks (up to 5 in 750ms) fire arrows from inventory or Quiver as daggers | Uses stored arrows; ranged mob handling | abilities/chiblocking/DaggerThrow.java |
| DaggerThrow | JedCore | Click | disabled | Rapid left-clicks shoot arrows from the inventory at the target, max 6 daggers; disabled in Survival config | - | JedCore-1.21.11 ability/chiblocking/DaggerThrow.java |
| DaggerVolley | AranarthCore | Click | yes | Fires a tight fanning spread of 3 daggers, growing by 3 per successive use up to 9, then resets | Ranged mob clearing | abilities/chiblocking/DaggerVolley.java |
| HighJump | AranarthCore | Click+Sneak | yes | Four moves: high jump (click), double jump (sneak mid-air), backflip evade (sneak on ground), forward lunge (sprint + click) | Climbing, cliff and terrain travel | abilities/chiblocking/HighJump.java |
| HighJump | ProjectKorra | Click | disabled | Single leap into the air (Height 1.3, 3s cooldown); disabled in favor of AranarthCore version | Terrain travel | core chiblocking/HighJump.java |
| Jab | ProjectAddons | Click | yes | Quick strike (left or right click) that can weaken or chiblock; cooldown after 3-4 uses; base of the Jab combos | - | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/Jab |
| NinjaStance | ProjectAddons | Click+Sneak | disabled | Stance boosting speed and jump while cutting damage 25 percent; hold then release sneak to turn invisible until you damage something | Stealth travel | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/NinjaStance |
| Paralyze | ProjectKorra | Click | yes | Punch a player to paralyze them (1.5s, 10s cooldown) | - | core chiblocking/Paralyze.java |
| QuickStrike | ProjectKorra | Click | yes | Left click a player for 3 damage with a 15 percent chance to chiblock; 2s cooldown | - | core chiblocking/QuickStrike.java |
| RapidPunch | ProjectKorra | Click | yes | Punch a player to land a burst of 7 punches (1 damage each, 500ms apart); 5s cooldown | - | core chiblocking/RapidPunch.java |
| Smokescreen | Hyperion | Click | yes | Launches a snowball that bursts into a black blindness cloud (radius 4, 16s cooldown) | Escape from mobs | Hyperion abilities/chiblocking/Smokescreen.java |
| Smokescreen | ProjectKorra | Click | disabled | Fires a smoke bomb that blinds everyone in a 4 block radius on explosion; disabled in Survival config | Escape from mobs | core chiblocking/Smokescreen.java |
| SwiftKick | ProjectKorra | Click | yes | Jump and left click a player for 4 damage with a 20 percent chance to chiblock; 3.5s cooldown | - | core chiblocking/SwiftKick.java |
| WarriorStance | ProjectKorra | Click | yes | Toggle stance: Strength II damage boost but Resistance penalty | Tougher melee against mobs | core chiblocking/WarriorStance.java |

## Not installed

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| DaggerThrow+ | DreamerBoy addon | Click+Sneak | no | Reworked DaggerThrow adding a Daggers chi sub-element: click to throw, tap sneak to cycle normal, poisonous, explosive, forcefield and electro daggers | Explosive daggers could break blocks (unverified) | https://www.projectkorra.com/forum/resources/daggerthrow.468 |
| Realistic Paralyze | StrangeOne101 | Click | no | Hitting a bender blocks their actions instead of their chi: sneaking disabled if you sneak, clicking disabled otherwise, plus optional Slowness (6.5s, 9s cooldown) | - | https://github.com/StrangeOne101/Paralyze |

## Passives

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Acrobatics | ProjectKorra | Passive | yes | Chance-based negation of fall damage (reduction factor configured) | Safe falls | core chiblocking/passive/Acrobatics.java |
| Camouflage | ProjectAddons | Passive | yes | Mechanic unknown beyond name; enabled in Survival config | unknown | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/Camouflage |
| ChiAgility | ProjectKorra | Passive | yes | Chiblockers run faster and jump higher | Faster travel | core chiblocking/passive/ChiAgility.java |
| ChiSaturation | ProjectKorra | Passive | yes | Hunger depletes more slowly | Food saving | core chiblocking/passive/ChiSaturation.java |
| Dodging | ProjectAddons | Passive | yes | Chance (18 percent) to dodge incoming attacks | - | ProjectAddons.jar me/simplicitee/project/addons/ability/chi/Dodging |
| WallRun | JedCore | Passive | yes | Run up and along walls for up to 30s (6s cooldown in defaults, 500ms in Survival) with particles | Climbing, building access, travel | JedCore-1.21.11 ability/passive/WallRun.java |
