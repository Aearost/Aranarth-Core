# ProjectKorra abilities - Earth

Refreshed: 2026-12-13. Sources checked: PK core source, JedCore-1.21.11 source + Survival config, Hyperion source + config, ProjectAddons.jar (class strings, no config shipped), AranarthCore abilities + abilities.yml, Survival ProjectKorra config.yml, projectkorra.com forum resources, GitHub (CozmycDev, EmreNtm gist). Total: 104 abilities (59 installed, 15 disabled).

Notes: Installed = yes means present and enabled in the Survival test config. ProjectAddons has no data folder on the test server, so its abilities are listed as installed without a config check. Core hidden helper classes (CollapseWall, RaiseEarthWall, Ripple, EarthDome helper, LavaSurge, LavaSurgeWall/Wave, EarthPassive) are not listed. Hyperion EarthCling is gated by the disabled EarthGlove section but its own ClingPassive flag is true. The forum category listing (215 resources, 11 pages) was only partly read, so the Installed: no list is not exhaustive.

## Earth

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Accretion | ProjectAddons | Click+Sneak | yes | Lifts several nearby earth blocks (Blocks, SelectRange) as falling-block projectiles that deal damage and revert after RevertTime | - | me/simplicitee/project/addons/ability/earth/Accretion.class |
| Bulwark | ProjectAddons | Sneak | yes | Raises a shield of earth in front of you that lowers when you release sneak, and can be thrown (ThrowSpeed) | Temporary cover or blocking mobs | me/simplicitee/project/addons/ability/earth/Bulwark.class |
| Burrow | Burrow (DreamerBoy) | Combo | no | Self: burrow to dodge attacks; target: sinks an enemy into the ground; wave: sinks all enemies around you (Collapse, Shockwave based) | - | https://projectkorra.com/forum/resources/burrow-combo.380/ |
| Catapult | ProjectKorra | Sneak | yes | Hold sneak then release to launch yourself in the look direction with an earth push, or left-click for a weaker launch | Fast travel, climbing | earthbending/Catapult.java |
| Collapse | ProjectKorra | Click+Sneak | yes | Left-click collapses the earth block above a gap, tap sneak collapses several at once, trapping or killing entities inside | Digging out cave ceilings, clearing blocks | earthbending/Collapse.java |
| Crumble | ProjectAddons | Click+Sneak | yes | Crumbles an earth block into sand (SelectRange, RevertTime), left-click or sneak | Turns stone into sand for building | me/simplicitee/project/addons/ability/earth/Crumble.class |
| CrystalPrison | LumosBends Move Pack | Click | no | Earth ability, mechanic unknown (reviewers mention heavy particles) | - | https://projectkorra.com/forum/resources/lumosbends-move-pack.421/ |
| DensityShift | ProjectKorra | Passive | yes | Negates all fall damage when landing on an earthbendable surface | Safe fall during travel and mining | earthbending/passive/DensityShift.java |
| Dig | ProjectAddons | Sneak | yes | Swim through earth while sneaking on earthbendable ground, digging a path that reverts (Duration, Speed, RevertTime); you must look at earthbendable blocks | Tunnelling, underground travel, escape | me/simplicitee/project/addons/ability/earth/Dig.class |
| EarthArmor | ProjectKorra | Sneak | disabled | Tap sneak at an earthbendable block to pull it onto you as armor giving absorption hearts; JedCore config adds metal armor for metal sources | - | earthbending/EarthArmor.java |
| EarthBlast | ProjectKorra | Click+Sneak | yes | Tap sneak to raise a block, left-click to fire it for damage and knockback, click again to redirect, can redirect others' blasts | Moving loose earth blocks | earthbending/EarthBlast.java |
| EarthCling | Hyperion | Passive | yes | Hold sneak against an earthbendable wall to slow or stop your fall | Cliff and shaft descent | me/moros/hyperion/abilities/earthbending/passive/EarthCling.java |
| EarthDisc | EarthDisc (DreamerBoy) | Click+Sneak | no | Tap sneak to select an earth source, left-click to throw a steerable disc that damages entities and explodes when two discs collide | - | https://projectkorra.com/forum/resources/earthdisc.379/ |
| EarthDome | ProjectKorra | Combo | yes | Self: RaiseEarth then Shockwave right-click encloses you in an earth dome; projection variant encloses another entity | Instant shelter | earthbending/combo/EarthDomeSelf.java |
| EarthGlove | Hyperion | Click | disabled | Launches an earth glove that grabs a target, sneak recalls it, tap sneak destroys others' gloves | Pulling targets | me/moros/hyperion/abilities/earthbending/EarthGlove.java |
| EarthGrab | ProjectKorra | Click+Sneak | disabled | Left-click roots a target in earth; sneak drags nearby items, arrows and crops across earthbendable ground to you | Item and crop collection | earthbending/EarthGrab.java |
| EarthGuard | Hyperion | Click+Sneak | disabled | Click an earth block to fly it onto you as temporary armor with damage reduction (metal gives metal armor); tap sneak raises a short wall | - | me/moros/hyperion/abilities/earthbending/EarthGuard.java |
| EarthKick | JedCore | Sneak | yes | Sneak at an earth source to raise and launch a cluster of earth blocks at the foe | - | ability/earthbending/EarthKick.java |
| EarthKick | ProjectAddons | Click | yes | Kicks the earth in front of you, sending shards flying at enemies (Damage, MaxBlocks, LavaMultiplier) | - | me/simplicitee/project/addons/ability/earth/EarthKick.class |
| EarthLine | JedCore | Click+Sneak | yes | Sneak selects a ground block, left-click sends a thin line of earth that damages and knocks back, hold sneak to steer | - | ability/earthbending/EarthLine.java |
| EarthLine | Hyperion | Click+Sneak | disabled | Same idea as JedCore with optional spikes along the line and a right-click prison that traps the target without damage | - | me/moros/hyperion/abilities/earthbending/EarthLine.java |
| EarthMole | EarthMole (EmreNtm gist) | Sneak | no | Hold sneak on the ground to move horizontally underground like Bumi (default 10 s, 5 s cooldown), release to dig out | Tunnelling, travel | https://gist.github.com/EmreNtm/86a73bafa1873cdd2f92f358e2b691d5 |
| EarthPillar | JedCore | Sneak | disabled | Tap sneak on an earthbendable surface to raise a pillar in the block face direction (Height 6, Range 10) | Scaffolding, climbing | ability/earthbending/EarthPillar.java |
| EarthPillars | ProjectKorra | Combo | yes | Shockwave tap, Shockwave hold, Catapult release raises pillars under nearby entities launching and stunning them; also triggers on landing from a height | - | earthbending/combo/EarthPillars.java |
| EarthPulse | TerraSense (Redone) | Click | no | Toggles TerraSense on and off and can grant blindness protection | - | https://projectkorra.com/forum/resources/terrasense-redone.369/ |
| EarthRing | EarthRing | Click+Sneak | no | Sneak forms a ring of earth orbiting you that blocks basic abilities and damages nearby entities, click shoots earth from it | - | https://projectkorra.com/forum/resources/earthring.252 |
| EarthRush | AranarthCore | Combo | yes | Raises a large boulder and fires it along the ground, up to 3 boulders in the combo window | - | abilities/earthbending/combo/EarthRush.java |
| EarthShard | JedCore | Click+Sneak | yes | Sneak raises a block to eye height, click launches it at the target for rapid-fire damage | - | ability/earthbending/EarthShard.java |
| EarthShards | Hyperion | Combo | disabled | Disintegrates earth gloves into up to 10 rock shards thrown at an enemy | - | me/moros/hyperion/abilities/earthbending/combo/EarthShards.java |
| EarthShot | Hyperion | Click+Sneak | disabled | Tap sneak lifts a nearby earth block to eye height, click launches it (range 60), hold sneak steers, lavabenders can charge it into MagmaShot | - | me/moros/hyperion/abilities/earthbending/EarthShot.java |
| EarthSmash | ProjectKorra | Click+Sneak | yes | Hold sneak to raise a boulder, control it, left-click to fire it, or ride it; combos with Shockwave | Boulder ride for travel, block moving | earthbending/EarthSmash.java |
| EarthSurf | JedCore | Click | yes | Left-click just above ground to ride a wave of earth faster than walking, carrying caught entities | Faster overland travel | ability/earthbending/EarthSurf.java |
| EarthTunnel | ProjectKorra | Sneak | yes | Hold sneak at an earthbendable block to dig a tunnel that lowers you as you go | Mining, tunnelling, cave making | earthbending/EarthTunnel.java |
| Earthquake | Earthquake | Sneak | no | Hold sneak to channel a radius, release to trigger random quakes and rock spews that damage targets in range | - | https://projectkorra.com/forum/resources/earthquake.373 |
| LandLaunch | ProjectAddons | Passive | yes | Boosts your jumps by bending the earth under your feet (Power) | Higher jumps for travel | me/simplicitee/project/addons/ability/earth/LandLaunch.class |
| MudSurge | JedCore | Click | yes | Select an earth source and click to send a surge of mud (5 waves) that damages, knocks back and may blind | - | ability/earthbending/MudSurge.java |
| RaiseEarth | ProjectKorra | Click+Sneak | yes | Left-click raises a pillar of earth, tap sneak raises a wall | Bridges, stairs, quick walls | earthbending/RaiseEarth.java |
| RockSlide | ProjectAddons | Combo | yes | Sends rocks sliding forward that turn (TurningSpeed) and knock back entities, needs RequiredRockCount | - | me/simplicitee/project/addons/ability/earth/RockSlide.class |
| SeismicWave | TerraSense (Redone) | Combo | no | Sends surface-only waves that reveal the surrounding terrain | Cave and terrain scouting | https://projectkorra.com/forum/resources/terrasense-redone.369/ |
| Shockwave | ProjectKorra | Click+Sneak | yes | Hold sneak then release for a ring of earth that damages and knocks back, or left-click for a cone; auto-triggers on long falls | - | earthbending/Shockwave.java |
| TerraSense | TerraSense (Redone) | Passive | no | While sneaking on earth you see nearby living creatures also on earth (blindness extends range and senses earthbending); needs ProtocolLib | Mob detection | https://projectkorra.com/forum/resources/terrasense-redone.369/ |
| Tremorsense | AranarthCore | Passive | yes | In dark areas the ground glows underfoot; sneak and left-click with an unbound slot reveals hollow spaces with smoke and makes enemies glow up to 50 blocks | Finding caves and hidden hollows, light | abilities/earthbending/Tremorsense.java |
| Tremorsense | ProjectKorra | Passive | yes | Left-click on earthbendable ground in low light turns the block into glowstone visible only to you | Light source | earthbending/Tremorsense.java |

## Lava

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Crevice | JedCore | Combo | yes | Fissure then Shockwave closes the crevice; tears open a lava-lined crack that swallows enemies | - | ability/earthbending/combo/Crevice.java |
| Eruption | AranarthCore | Sneak | yes | Hold sneak then left-click up to 3 times to raise lava geysers that throw targets upward, taller means stronger | - | abilities/earthbending/lavabending/Eruption.java |
| Eruption | Molten pack | Click | no | Lava eruption, controls unknown | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |
| Fissure | JedCore | Click+Sneak | yes | Swing at an enemy to crack open a line of lava, tap sneak to widen it up to MaxWidth, sneak at it to close | - | ability/earthbending/Fissure.java |
| LavaDisc | JedCore | Sneak | yes | Hold sneak on a lava source to form a disc, release to shoot it, sneak again to recall it | - | ability/earthbending/LavaDisc.java |
| LavaDisk | Hyperion | Click+Sneak | disabled | Tap sneak selects an earth or lava source and spins a molten disc that destroys earthbendable and soft blocks, damage rises as it nears you | Mining through soft blocks | me/moros/hyperion/abilities/earthbending/LavaDisk.java |
| LavaFlow | ProjectKorra | Click+Sneak | yes | Hold sneak to spread lava around you, left-click makes a lava pool or solidifies existing lava, tap sneak reverts | Lava pools for smelting or traps, solidify lava safely | earthbending/lava/LavaFlow.java |
| LavaFlux | JedCore | Click | yes | Swing toward a target to send a wave of lava forward that hurts and burns (Range 12) | - | ability/earthbending/LavaFlux.java |
| LavaManipulation | Molten pack | Unknown | no | Mechanic unknown | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |
| LavaMortar | Molten pack | Combo | no | Mechanic unknown | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |
| LavaSurge | ProjectAddons | Click+Sneak | yes | Raises lava and sends it forward as a damaging surge with optional burning (Speed, Burn.Duration) | - | me/simplicitee/project/addons/ability/earth/LavaSurge.class |
| LavaThrow | JedCore | Click+Sneak | yes | Sneak at a lava pool then left-click to splash lava at the target, rapid fire for multiple streams | - | ability/earthbending/LavaThrow.java |
| LavaWave | Molten pack | Click | no | Mechanic unknown | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |
| MagmaBlast | JedCore | Combo | disabled | Hold sneak, LavaFlow right-click, then LavaFlow left-click repeatedly to fire magma | - | ability/earthbending/combo/MagmaBlast.java |
| MagmaGlaives | AranarthCore | Click+Sneak | yes | Forge two spinning magma glaives from a block that sit at your sides, left-click throws them | - | abilities/earthbending/lavabending/MagmaGlaives.java |
| MagmaShot | Molten pack | Click | no | Mechanic unknown (config has MaxShots and FireTicks) | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |
| MagmaSlap | ProjectAddons | Click | yes | Slaps a line of earth as magma falling blocks (Length, Width, RevertTime) that damage hit entities | - | me/simplicitee/project/addons/ability/earth/MagmaSlap.class |
| MagmaTrails | MagmaTrails | Sneak | no | Sneak places magma clusters at 6, 12, 18 and 20 blocks; stepping on one erupts a lava wave for 5 damage and 5 s of fire, sneak+click detonates all | Area denial | https://projectkorra.com/forum/resources/magmatrails.531/ |
| MagmaWave | AranarthCore | Click+Sneak | yes | Tap sneak on lava then left-click to control a heavy lava wave, hold sneak to pull it back | - | abilities/earthbending/lavabending/MagmaWave.java |
| MoltenBlast | AranarthCore | Combo | yes | Pulls a large sphere of lava and magma from the ground, charge then throw to splatter on impact | - | abilities/earthbending/lavabending/combo/MoltenBlast.java |
| VolcanicFlow | Molten pack | Combo | no | Mechanic unknown | - | https://projectkorra.com/forum/resources/lavabending-ability-pack-molten.530/ |

## Metal

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| CableSlash | AranarthCore | Combo | yes | Sweeps a metal cable in a slash directed by mouse movement | - | abilities/earthbending/combo/CableSlash.java |
| CableThrash | AranarthCore | Sneak | yes | Hold sneak to whip two metal cables around you, damaging targets in a 4-block radius | - | abilities/earthbending/metalbending/CableThrash.java |
| CableWhip | AranarthCore | Click+Sneak | yes | Charge with sneak then left-click up to 3 times to crack cables downward and lash nearby enemies | - | abilities/earthbending/metalbending/CableWhip.java |
| Extraction | ProjectKorra | Sneak | yes | Tap sneak at an ore to extract it with a chance of double or triple drops | Ore mining yield boost | earthbending/metal/Extraction.java |
| FerroControl | ProjectKorra | Passive | yes | Sneak to open and close iron doors | Iron door access | earthbending/passive/FerroControl.java |
| Locksmithing | Hyperion | Passive | disabled | Right-click a container with an ingot to forge a key and lock it, sneak right-click with the key to unlock | Container locking | me/moros/hyperion/abilities/earthbending/passive/Locksmithing.java |
| MagneticField | AranarthCore | Passive | yes | Double-tap sneak looking up to raise a field; Pull draws nearby metal items, blocks and gear into your inventory, Repel pushes away metal items, arrows and carriers | Collects metal items and ores from range | abilities/earthbending/metalbending/MagneticField.java |
| MagnetShield | JedCore | Sneak | disabled | Hold sneak to repel metal projectiles with a magnetic shield | - | ability/earthbending/MagnetShield.java |
| MetalArmor | JedCore | Sneak | yes | Metal variant of earth armor used when the source block is metal; no description in source, mechanic unconfirmed | - | ability/earthbending/MetalArmor.java |
| MetalBlade | AranarthCore | Click+Sneak | yes | Charge a blade along your arm, empowering your next 3 melee strikes | - | abilities/earthbending/metalbending/MetalBlade.java |
| MetalCable | Hyperion | Click+Sneak | yes | Left-click fires a cable that pulls you to a block or entity, hold sneak pulls the target to you, click again throws it | Grapple travel and block moving | me/moros/hyperion/abilities/earthbending/MetalCable.java |
| MetalCables | MetalCables (Finn_Bueno_) | Multi-ability | no | Grapple, Grapple Both, Grab, Slam and Clear sub-moves with left/right-hand cables | Grapple travel | https://projectkorra.com/forum/resources/metalcables.271/ |
| MetalClips | ProjectKorra | Click+Sneak | disabled | Throw an iron ingot to armor-wrap an entity, then hold sneak to drag it around, crush or throw | Mob handling | earthbending/metal/MetalClips.java |
| MetalDetector | MetalDetector (Unprankable) | Unknown | no | Senses metal within a configurable range, ores glow by type; controls unlisted | Ore finding | https://projectkorra.com/forum/resources/metaldetector.503/ |
| MetalFragments | JedCore | Click+Sneak | yes | Tap sneak at a metal block so it floats, click to fling multiple metal fragments at the target | - | ability/earthbending/MetalFragments.java |
| MetalHook | JedCore | Click | disabled | Fires grappling hooks (needs iron in inventory or iron/chain chestplate), several hooks let you hang in place | Grapple travel | ability/earthbending/MetalHook.java |
| Metallokinesis | ProjectAddons | Passive | yes | Checks worn metallic armor (MetallicType) and applies effects; no description in jar, mechanic unconfirmed | - | me/simplicitee/project/addons/ability/earth/Metallokinesis.class |
| MetalShots | AranarthCore | Click+Sneak | yes | Raise up to 3 metal blocks around you and fire projectiles from each with left-click | - | abilities/earthbending/metalbending/MetalShots.java |
| MetalShots | LumosBends Move Pack | Unknown | no | Metal ability, mechanic unknown | - | https://projectkorra.com/forum/resources/lumosbends-move-pack.421/ |
| MetalShred | AranarthCore | Click+Sneak | yes | Tap sneak on a metal wall, sprint alongside to coil its surface, left-click and drag to unleash the coil | Opens metal walls | abilities/earthbending/metalbending/MetalShred.java |
| MetalShred | JedCore | Click+Sneak | disabled | Tear a hole in a flat metal surface to sneak through, then unfold the sheet in any direction | Opens metal walls | ability/earthbending/MetalShred.java |
| MetalStrips | AranarthCore | Click | yes | Fire iron, gold, copper, quartz or netherite ingots from your inventory as projectiles, burst of up to 8 | - | abilities/earthbending/metalbending/MetalStrips.java |
| MetalWhip | LumosBends Move Pack | Unknown | no | Metal ability, mechanic unknown | - | https://projectkorra.com/forum/resources/lumosbends-move-pack.421/ |
| QuickWeld | ProjectAddons | Sneak | yes | Repairs damaged iron weapons and tools using iron ingots from your inventory (RepairAmount, RepairInterval) | Repairs tools | me/simplicitee/project/addons/ability/earth/QuickWeld.class |
| ShrapnelBlast | ProjectAddons | Click | yes | Shotgun spread of gold or iron nuggets thrown as shrapnel (Shots, Spread) | - | me/simplicitee/project/addons/ability/earth/ShrapnelBlast.class |
| ShrapnelShot | ProjectAddons | Click | yes | Throws a single gold or iron nugget at high velocity, click while sneaking for the shotgun version | - | me/simplicitee/project/addons/ability/earth/ShrapnelShot.class |

## Sand

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Burial | AranarthCore | Click+Sneak | yes | Hold sneak and left-click a target to drag them under the sand, dealing suffocation damage and possibly blinding | - | abilities/earthbending/sandbending/Burial.java |
| DuneDrift | SandDefense | Combo | no | Left-click on sand to dash, sneak to surf across sand, red sand and sandstone | Sand-terrain travel | https://projectkorra.com/forum/resources/sanddefense.534/ |
| DuneDrift | OverSandAddon (More sand abilities) | Click+Sneak | no | Left-click on sand for a forward pulse dash, hold sneak to surf and auto-climb ledges, leaves a temporary sand path off sand | Travel | https://projectkorra.com/forum/resources/more-sand-abilities.529/ |
| DustDevils | LumosBends Move Pack | Unknown | no | Sand ability, mechanic unknown | - | https://projectkorra.com/forum/resources/lumosbends-move-pack.421/ |
| DustVeil | SandDefense | Click | no | Raises a curved dust wall that slows projectiles and blinds and slows entities passing through | - | https://projectkorra.com/forum/resources/sanddefense.534/ |
| SandArmor | SandDefense | Sneak | no | While on sand or sandstone gives sand armor plus Speed and Resistance for 30 s | - | https://projectkorra.com/forum/resources/sanddefense.534/ |
| SandBarrage | OverSandAddon (More sand abilities) | Click+Sneak | no | Four sand orbs orbit your head, click launches one (damage, blind, slow), sneak merges the rest into a piercing drill | - | https://projectkorra.com/forum/resources/more-sand-abilities.529/ |
| SandBlast | JedCore | Click+Sneak | yes | Sneak at a sand source, left-click to shoot sand that damages and blinds | - | ability/earthbending/SandBlast.java |
| SandJetDash | OverSandAddon (More sand abilities) | Click+Sneak | no | Left-click on sand for a jet blast, sneak on sand for a vertical tornado launch, hold sneak on dirt or stone to build a sand pile that launches you | Mobility | https://projectkorra.com/forum/resources/more-sand-abilities.529/ |
| SandShield | SandDefense | Combo | no | Hold sneak for a projectile-blocking dome, left-click throws a disc that pushes entities away | - | https://projectkorra.com/forum/resources/sanddefense.534/ |
| SandSpout | SandSpout (CozmycDev) | Click+Sneak | no | Left-click on sand to start a sand column, hold jump to rise, sneak to descend; damages and blinds entities in it | Vertical travel | https://github.com/CozmycDev/PK-SandSpout |
| Sandstorm | AranarthCore | Click+Sneak | yes | Left-click a sand source then hold sneak for an expanding dome of sand with ticking damage, slowness and blindness | - | abilities/earthbending/sandbending/Sandstorm.java |
| SandWave | AranarthCore | Click+Sneak | yes | Tap sneak on sand then left-click for a wave that blinds and knocks back | - | abilities/earthbending/sandbending/SandWave.java |
| SandWorm | SandWorm | Sneak | no | Tap sneak on sand to burrow hidden in the look direction (about 12 blocks), then burst out damaging and blinding nearby players | Hidden travel | https://projectkorra.com/forum/resources/sandworm.522/ |
