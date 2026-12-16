# ProjectKorra abilities - Avatar

Refreshed: 2026-12-13. Sources checked: PK core source, JedCore-1.21.11 source, Hyperion source (no avatar abilities), ProjectAddons.jar (class list and strings), AranarthCore abilities/ and abilities.yml, Survival test server configs, projectkorra.com Spirits resource page, GitHub (xNuminousx/Spirits, cozmycdev/pk-guidance). Total: 26 abilities (9 installed, 1 disabled).

Notes: the four AranarthCore Spiritual abilities live in the airbending package and are cross-listed here because they are spirit/energy abilities (Installed: yes). Hyperion ships no avatar, spirit or energy abilities. Spirits ability list comes from the forum resource page only; the repo README lists no abilities, so the list may be incomplete. No other avatar-element addon was found on the PK forum or GitHub searches.

## Avatar

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| AvatarState | ProjectKorra core | Click | yes | Toggle (left click) granting Regeneration III, Speed V, Resistance III and Fire Resistance III for 120 s (avatarstate.yml), with all abilities amplified (damage x2, cooldown x0.5, range x2) | Speed and regeneration for travel and mob handling | ../ProjectKorra-wip/core/src/com/projectkorra/projectkorra/avatar/AvatarState.java |
| ElementSphere | JedCore | Click+Sneak | yes | Rings of air, earth, fire and water orbit the Avatar; hotbar slots 1-4 pick an element to fire (20 uses each, 3-4 damage), sneak flies (max 40 blocks height, speed 1.5), and 10 uses of one element in Stream mode fires a 12 damage beam | Flight; earth shots leave a 3-block crater that reverts after 15 s | JedCore-1.21.11/src/com/jedk1/jedcore/ability/avatar/elementsphere/ElementSphere.java |
| LightOfRaava | AranarthCore | Sneak | yes | Hold sneak to charge a sphere of light, release to burst (7 blocks, 13 in Avatar State): heals and gives Regeneration to protected allies and passive mobs, damages hostiles and applies Wither | Group healing | abilities/avatar/LightOfRaava.java |
| PastLives | AranarthCore | Multi-ability | yes | Hold sneak and pick slot 1-8 to channel a past Avatar for 2 minutes (Wan strength, Szeto stronger buffs, Yangchen debuffs to buffs, Kuruk combo damage, Kyoshi extra hearts, Roku rideable dragon Fang, Aang speed and faster cooldowns, Korra strength and speed) | Roku's dragon is a flight mount; buffs aid mining and travel | abilities/avatar/PastLives.java |

## Dark Spirit

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Infest | Spirits | Combo | no | Marks a ground area that damages entities and gives Strength to monsters (Intoxicate shift, right-click block, release) | - | https://projectkorra.com/forum/resources/spirits.323/ |
| Intoxicate | Spirits | Sneak | no | Strips nearby enemies' positive potion effects and applies negative ones, costing the user some energy | - | https://projectkorra.com/forum/resources/spirits.323/ |
| Shackle | Spirits | Click | no | Temporarily immobilizes a target, even one the user cannot see | Holds mobs in place | https://projectkorra.com/forum/resources/spirits.323/ |
| Strike | Spirits | Click | no | Left click shows a target zone, then rushes the user to a target inside it and deals damage | Fast short-range dash | https://projectkorra.com/forum/resources/spirits.323/ |

## Energy

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| EnergyBeam | ProjectAddons | Sneak | disabled | Hold sneak to fire a coloured energy beam for 10 s (range 40, 3 damage, 12 s cooldown) with an optional rainbow Easter-egg mode; disabled in project_addons.yml | - | ProjectAddons.jar me/simplicitee/project/addons/ability/avatar/EnergyBeam.class |
| EnergyBurst | AranarthCore | Sneak | yes | Hold sneak to condense spiritual energy until particles show, release for an 8-block burst (10 damage, 12 s cooldown) that hits every target with a different negative potion effect; auto-triggers on landing after a fall of 15+ blocks | Fall-landing shockwave | abilities/airbending/spiritual/EnergyBurst.java |
| SpiritBeam | JedCore | Sneak | yes | Avatar State only: hold sneak to fire a 40-block beam for about 1 s (10 damage, 15 s cooldown) that destroys blocks in a 3-block radius, which regenerate after 20 s | Bulk block clearing (regenerates) | JedCore-1.21.11/src/com/jedk1/jedcore/ability/avatar/SpiritBeam.java |

## Light Spirit

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Alleviate | Spirits | Sneak | no | Hold sneak at a target (or away to self-heal) to remove negative potion effects and grant Regeneration | Healing and cleansing | https://projectkorra.com/forum/resources/spirits.323/ |
| Orb | Spirits | Sneak | no | Hold sneak until particles appear, release at a nearby ground spot to plant an expanding orb that harms entities passing it | - | https://projectkorra.com/forum/resources/spirits.323/ |
| Rejuvenate | Spirits | Combo | no | Marks a ground area that heals entities and harms dark creatures (Alleviate shift, right-click block, release) | Healing zone | https://projectkorra.com/forum/resources/spirits.323/ |
| Shelter | Spirits | Click+Sneak | no | Left click shields another entity (even an enemy), hold sneak shields yourself, temporarily | Protection for allies | https://projectkorra.com/forum/resources/spirits.323/ |

## Spirit

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Agility | Spirits | Click+Sneak | no | Left click dashes forward, holding sneak soars with no gravity | Travel | https://projectkorra.com/forum/resources/spirits.323/ |
| AngeredSpirits | AranarthCore | Sneak | yes | Hold sneak to summon four spirits, release then left-click four times to launch them one at a time (3 damage, 6 s cooldown), each applying a different negative effect | - | abilities/airbending/spiritual/AngeredSpirits.java |
| AstralProjection | AranarthCore | Multi-ability | yes | Hold sneak to leave the body as a flying, invisible, invulnerable form (30 s, range 50) with 5 uses of Aura (Slowness and Nausea), Scream (soul burst damage) and Possess (disorients a player); damage to the body snaps you back | Scouting and flight | abilities/airbending/spiritual/AstralProjection.java |
| AstralShot | AranarthCore | Combo | yes | AstralProjection (tap sneak), AstralProjection (hold sneak), AirBlast (click) fires a piercing spectral shot (24 range, 7 damage) that slows, poisons and disorients | - | abilities/airbending/spiritual/AstralShot.java |
| Guidance | cozmycdev (pk-guidance) | Passive | no | Summons a friendly Spirit Buddy that follows the player as a moving light source and cures Blindness and Darkness nearby; left click toggles, sneak sends it to a spot, sneak plus scroll sets follow distance (1-10) | Portable light in caves, cures darkness | https://github.com/cozmycdev/pk-guidance |
| Phase | Spirits | Combo | no | Vanish (click twice), Possess (tap sneak), Vanish (click) lets the user walk through walls and fly within a set radius; exit with Vanish (tap sneak) | Passing through terrain, scouting | https://projectkorra.com/forum/resources/spirits.323/ |
| Possess | Spirits | Sneak | no | Hold sneak looking at a human to possess them briefly and deal damage; both stay motionless | - | https://projectkorra.com/forum/resources/spirits.323/ |
| Vanish | Spirits | Sneak | no | Hold sneak to disappear for a limited time, release to reappear elsewhere within a limited range | Short teleport | https://projectkorra.com/forum/resources/spirits.323/ |
| Weightlessness | Spirits | Passive | no | Spirits take no damage from falls | Fall immunity | https://projectkorra.com/forum/resources/spirits.323/ |

## Water cross-over (Spirits)

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Corrupt | Spirits | Sneak | no | Hold sneak at an entity to turn a LightSpirit toward darkness (chaotic) | - | https://projectkorra.com/forum/resources/spirits.323/ |
| Purify | Spirits | Sneak | no | Hold sneak at an entity to turn a DarkSpirit toward the light (peaceful) | - | https://projectkorra.com/forum/resources/spirits.323/ |
