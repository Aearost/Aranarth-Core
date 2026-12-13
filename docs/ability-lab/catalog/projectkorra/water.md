# ProjectKorra abilities - Water

Refreshed: 2026-12-13. Sources checked: PK core source + Survival test-server language.yml/config.yml, JedCore-1.21.11 source + config, Hyperion source + config, ProjectAddons.jar (class list + project_addons.yml), TorrentRedirection jar, AranarthCore abilities/, CozmycDev PK-Addons index (forum.json/github.json) and the linked forum/GitHub pages. Total: 112 abilities (48 installed).

Notes: Hidden helper abilities (WaterBlast, WaterReturn, PlantRegrowth, IceSpikePillar) and the Avatar-scope ElementSphere (ESWater) are not listed. "disabled" means shipped but turned off in the Survival test-server config (PK config.yml, JedCore config.yml, project_addons.yml). Forum/GitHub entries marked "no" were not verified against the current PK version; many are PK 1.8-1.12 era. ProjectAddons has no description text in the jar, so its rows use config keys only.

## Blood

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| BloodFreeze | AranarthCore | Sneak | yes | Hold sneak on a player to pulse-slow and freeze them from the inside, thawing after release | - | abilities/waterbending/bloodbending/BloodFreeze.java |
| BloodGrip | AranarthCore | Click+Sneak | yes | Sneak on a target to freeze and drag it where you look (heavier armor drags slower), left-click throws | Mob handling (move mobs) | abilities/waterbending/bloodbending/BloodGrip.java |
| BloodGrip | ProjectAddons | Sneak | yes | Mechanic unknown (class exists; no description in jar; absent from project_addons.yml so enabled state unverified) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/water/BloodGrip.class |
| BloodManipulation | Seabarrel (forum) | Click+Sneak | no | Shift-click numbs a target's arms (less bending damage), click numbs legs (slowness) | - | https://projectkorra.com/forum/resources/bloodmanipulation.429 |
| BloodPuppet | JedCore | Sneak | disabled | Control a mob or player's limbs and force it to attack your chosen target; click to attack, release sneak to free | Mob handling | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/BloodPuppet.java |
| BloodRip | StrangeOne101 (forum) | Sneak | no | Charge by sneaking on a target, release for heavy damage; taking damage interrupts | - | https://projectkorra.com/forum/resources/bloodrip.272 |
| BloodShards | Viridescent (forum) | Mechanic unknown | no | Extract your own blood and freeze it into pellets shot at opponents (controls not documented) | - | https://projectkorra.com/forum/resources/bloodshards.463 |
| BloodShock | CozmycDev | Click+Sneak | no | Bloodbend every nearby entity at once; click lifts them, release sneak throws them | Mob handling (mass move) | https://github.com/CozmycDev/PK-BloodShock |
| Bloodbending | JedCore | Click+Sneak | disabled | Sneak at an entity to control its limbs and move it with your aim; click launches it | Mob handling | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/Bloodbending.java |
| Bloodbending | ProjectKorra | Click+Sneak | disabled | Hold sneak at an entity to control it by aim, left-click throws it; bloodbenders are immune | Mob handling | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/blood/Bloodbending.java |
| BloodbendingRemove | AlexTheCoder (forum) | Click+Sneak | no | Shift + right-click a player to remove their elements | - | https://projectkorra.com/forum/resources/bloodbendingremove.9 |
| Cleanse | Sobki (forum) | Click+Sneak | no | Shift + right-click a player to temporarily suppress their bending | - | https://projectkorra.com/forum/resources/cleanse.250 |
| Cleanse | u_u (forum) | Mechanic unknown | no | Severs another bender's chi paths so they cannot bend; non-benders immune (health-threshold rule) | - | https://projectkorra.com/forum/resources/cleanse-covertbending.489 |
| CovertBending | u_u (forum) | Passive | no | Off-hand key interrupts a victim's bending and makes them stumble briefly; toggled by BloodPassives | - | https://projectkorra.com/forum/resources/cleanse-covertbending.489 |
| Disalignment | AranarthCore | Click+Sneak | yes | Hold sneak to charge, left-click to sever a target's connection to its bending for a long time | - | abilities/waterbending/bloodbending/Disalignment.java |
| LifeRip | AranarthCore | Sneak | yes | Hold sneak to siphon a portion of a target's max health permanently into your own | - | abilities/waterbending/bloodbending/LifeRip.java |

## Core

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| AfterRain | Prride (Tyson's Pride Pack, forum) | Mechanic unknown | no | Water ability in a pride-colored pack; page gives no description | - | https://projectkorra.com/forum/resources/tysons-pride-bending-move-pack.433 |
| BubbleBlast | dookoo782 (forum) | Click | no | Left-click underwater to fire a bubble pulse at enemies (abandoned, 1.8 era) | - | https://projectkorra.com/forum/resources/bubbleblast.83 |
| COCO | Sammycocobear (forum) | Mechanic unknown | no | Spawns a "coco" you sneak next to to receive hearts | Healing | https://projectkorra.com/forum/resources/coco.448 |
| Drain | JedCore | Sneak | yes | Sneak near plants to pull their water into your bottles/buckets, else fires a water blast | Fills bottles and buckets from plants | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/Drain.java |
| FastSwim | ProjectKorra | Passive | yes | Hold sneak underwater to propel yourself forward quickly | Fast ocean travel | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/passive/FastSwim.java |
| Geyser | DreamerBoy (forum) | Sneak | no | Look at a water source and sneak to send water upward, damaging and lifting nearby entities | Launching mobs/self upward | https://projectkorra.com/forum/resources/geyser.403 |
| Hydrojet | ProjectAddons | Passive | disabled | Water propulsion passive; config has only Speed 8 (no description in jar) | Water travel | ProjectAddons.jar me/simplicitee/project/addons/ability/water/Hydrojet.class |
| HydroSink | ProjectKorra | Passive | yes | Land softly on any waterbendable surface, cancelling fall damage | Safe landing | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/passive/HydroSink.java |
| Maelstrom | JedCore | Combo | yes | Swirling whirlpool (up to 15 deep) that drags entering entities to the bottom; PhaseChange(hold) > Torrent > Torrent | - | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/combo/Maelstrom.java |
| Mist | Hiro3 (forum) | Combo | no | Turns water into a gas cloud that hides and blinds players inside; PhaseChange tap > hold > Torrent click | Concealment | https://projectkorra.com/forum/resources/mist-combo-ability.370 |
| OctopusForm | ProjectKorra | Click+Sneak | yes | Hold sneak at a water source to form tentacles around you; left-click whips targets for damage and knockback | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/OctopusForm.java |
| Respiration | Sc1_original | Mechanic unknown | no | Lets the bender breathe underwater | Underwater building/exploring | https://github.com/Sc1original/Respiration |
| Sprinkle | Hiro3 (forum) | Combo | no | Turn another player's WaterManipulation into raindrops, then shape them into a water sphere that launches ice pieces | - | https://projectkorra.com/forum/resources/sprinkle.469 |
| Stream | NickC1211 (forum) | Click+Sneak | no | Hold sneak to pick a water source, click to raise a controllable stream, release to fire, hold again to whip back; pulls dropped items | Item pickup at range | https://projectkorra.com/forum/resources/stream.374 |
| Surge | ProjectKorra | Click+Sneak | yes | Shield of water that follows your look, or a surge wave that knocks back entities and can freeze them on a second tap | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/SurgeWall.java |
| Torrent | ProjectKorra | Click+Sneak | yes | Forms a water ring around you; left-click shoots it to drag and damage targets, or release sneak for an outward wave | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/Torrent.java |
| TorrentRedirection | TorrentRedirection (StrangeOne101) | Sneak | yes | Hold sneak as a torrent approaches, let it spin around you, click to send it back | - | TorrentRedirection-1.1.jar (https://projectkorra.com/forum/resources/torrentredirection.348) |
| WakeFishing | JedCore | Sneak | yes | Hold sneak at a water block until fish swim out toward you | Spawns fish for food | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/WakeFishing.java |
| WaterArms | ProjectKorra | Multi-ability | yes | Water tendrils from the arms with Pull, Punch, Grapple, Grab, Freeze and Spear sub-modes | Grapple travel | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/multiabilities/WaterArms.java |
| WaterBlock | DreamerBoy and Hiro (forum) | Combo | no | Redirects incoming water abilities in your line of sight into a knockback wave; hold sneak then left-click PhaseChange | - | https://projectkorra.com/forum/resources/waterblock-by-dreamerboy-and-hiro.396 |
| WaterBlock | DreamerrBoy (GitHub) | Combo | no | Blocks configured abilities within a wave range for a limited number of hits | - | https://github.com/DreamerrBoy/WaterBlock |
| WaterBubble | ProjectKorra | Click+Sneak | yes | Hold sneak to push water back and make an air pocket; click for a short bubble | Underwater building | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/WaterBubble.java |
| WaterControl | AlexTheCoder (forum) | Sneak | no | Hold crouch at a waterbendable block to shift it around (abandoned) | Moving water | https://projectkorra.com/forum/resources/watercontrol.12 |
| WaterEnergy | _Hetag1216_ (forum) | Sneak | no | Hold sneak to charge energy, release to fire a powerful beam | - | https://projectkorra.com/forum/resources/waterenergy.291 |
| WaterFlow | JedCore | Combo | yes | Strong torrent stream that carries you and others, can freeze whole stream; WaterManipulation > Torrent > Torrent > WaterManipulation | Water-surface travel | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/combo/WaterFlow.java |
| WaterGimbal | JedCore | Combo | yes | Two spinning water rings around you for defense, then click to fire them; Torrent tap x2 > WaterManipulation | - | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/combo/WaterGimbal.java |
| WaterManipulation | ProjectKorra | Click+Sneak | yes | Take a water source and fire it to a clicked point; click again to redirect, even others' | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/WaterManipulation.java |
| WaterRestore | Azarattum (forum) | Combo | no | Pulls a nearby water source into your supply; WaterManipulation tap > Surge tap | Water refill | https://projectkorra.com/forum/resources/waterrestore-combo.209 |
| WaterRing | FinnBueno | Mechanic unknown | no | No description in repository | - | https://github.com/FinnBueno/WaterRing |
| WaterSpout | ProjectKorra | Click | yes | Column of water under you that rises/lowers with jump/sneak, or ride a water wave | Water travel, stair-free climbing | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/WaterSpout.java |
| Whip | HiHelloy (forum) | Mechanic unknown | no | Water whip attack for PK 1.12; config 2000 cooldown, 20 range, 4 damage | - | https://projectkorra.com/forum/resources/whip.511/ |
| Whip | NickC1211 (forum) | Click+Sneak | no | Lash an opponent with water, ice, plant or snow from a source; tap, hold sneak, then left-click | - | https://projectkorra.com/forum/resources/whip.312 |

## Healing

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Aromatherapy | Pride (forum) | Sneak | no | Hold sneak on a plant or flower to give nearby players Regeneration (flowers II, plants I) | Group healing | https://projectkorra.com/forum/resources/aromatherapy.394 |
| CorruptingHelix | AranarthCore | Click+Sneak | yes | Dark helix on a target that increasingly slows it to a stop while draining its health | - | abilities/waterbending/healing/CorruptingHelix.java |
| HealingColds | PrideInt (PridesArchives) | Click | no | Puts targets in a cold state (slow, no health gain); below a health threshold right-click freezes the heart for a kill | - | https://github.com/PridesArchives/HealingColds |
| HealingHelix | AranarthCore | Click+Sneak | yes | Double-helix of water around a target: heals, grants absorption and cleanses negative effects | Healing allies | abilities/waterbending/healing/HealingHelix.java |
| HealingSpores | CozmycDev | Sneak | no | Hold sneak to place a temporary spore blossom giving nearby players Regeneration | Area healing | https://github.com/CozmycDev/PK-HealingSpores |
| HealingWaters | JedCore | Sneak | disabled | Auto-heals you while in water or holding water; sneak at another entity to heal it | Healing | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/HealingWaters.java |
| HealingWaters | ProjectKorra | Sneak | yes | Hold sneak in water (or with water bottles) to heal yourself, or right-click-sneak to heal another player | Healing | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/healing/HealingWaters.java |
| Mend | EmeraldJelly (forum) | Sneak | no | Hold sneak to swirl water drawn from the air, release to heal your wounds | Healing | https://projectkorra.com/forum/resources/mend.256 |
| MendingWaters | AranarthCore | Click+Sneak | yes | Charge and fire up to 5 water streams that heal allies from range (you gain half) | Healing allies | abilities/waterbending/healing/MendingWaters.java |

## Ice

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Blizzard | Vahagn (forum) | Click | no | Left-click to pull on nearby sources and pelt enemies with ice shards (snowbending) | - | https://projectkorra.com/forum/resources/blizzard.263 |
| FrostBreath | JedCore | Sneak | yes | Hold sneak to breathe frost that freezes whatever it touches | Freezing water/lava surfaces | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/FrostBreath.java |
| FrostBreath | ProjectKorra | Sneak | disabled | Hold sneak and look at a target to freeze it with a cold breath | Freezing water | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/ice/FrostBreath.java |
| GlacialShards | ReleasedSnow (Hackathon Pack) | Click | no | Ice shards that travel a range, damaging and freezing hits; can source from plants | - | https://github.com/ReleasedSnow/HackathonPack |
| IceBlast | ProjectKorra | Click+Sneak | yes | Tap sneak at ice, click to send a fast ice projectile that damages | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/ice/IceBlast.java |
| IceBreath | Hyperion | Sneak | yes | Hold sneak to charge, release a breath of ice that freezes water and nearby entities (range 5) | Freezing water | Hyperion/src/main/java/me/moros/hyperion/abilities/waterbending/IceBreath.java |
| IceBullet | ProjectKorra | Combo | yes | Make a large ice cavern with OctopusForm and punch ice shards at targets | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/combo/IceBullet.java |
| IceCatapult | DreamerBoy (forum) | Combo | no | Launches you up on an ice column while spiking nearby entities; WaterSpout tap > IceSpike tap | Vertical travel | https://projectkorra.com/forum/resources/icecatapult-combo.376 |
| IceClaws | JedCore | Sneak | yes | Hold sneak to pull water out of the air into claws; hits slow and damage, can be thrown | - | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/IceClaws.java |
| IceCrawl | Hyperion | Click+Sneak | yes | Tap sneak at water/ice, click to send a narrow line of ice that damages and freezes feet (range 18) | Ice bridge over water | Hyperion/src/main/java/me/moros/hyperion/abilities/waterbending/IceCrawl.java |
| IceDisc | ReleasedSnow (Hackathon Pack) | Click | no | Ice disc that travels a range, damaging and freezing; stays until thrown | - | https://github.com/ReleasedSnow/HackathonPack |
| IceDiscs | AranarthCore | Combo | yes | Pillar of compressed snow that fires ice discs one layer at a time per left-click | - | abilities/waterbending/combo/IceDiscs.java |
| IceDiscs | Lord_Cacetus_ (forum) | Click+Sneak | no | Create an ice block from water then throw ice discs that deal damage | - | https://projectkorra.com/forum/resources/icediscs.493 |
| IceDiscs | Shookified (forum) | Click+Sneak | no | Shift-click ice/packed/blue ice to launch steerable discs | - | https://projectkorra.com/forum/resources/icediscs.397 |
| IceDrill | DreamerBoy (forum) | Combo | no | While airborne, creates an ice drill that breaks soft blocks and damages entities below; WaterArms Grapple tap > Freeze hold | Digging | https://projectkorra.com/forum/resources/icedrill-combo.375 |
| IceDrill | Hyperion | Combo | yes | Vast ice spike from a large water/ice source that drills through blocks (regens after 2 min); IceBreath > IceCrawl | Mining/tunneling | Hyperion/src/main/java/me/moros/hyperion/abilities/waterbending/combo/IceDrill.java |
| IceShards | AranarthCore | Combo | yes | Stops rain, forms a rain-water dome that freezes, then launches ice shards | Rain shelter | abilities/waterbending/combo/IceShards.java |
| IceShards | Lord_Cacetus_ (forum) | Combo | no | Forms a water ring and launches icicles from it (PK 1.12, MC 1.21.5+) | - | https://projectkorra.com/forum/resources/iceshots-combo.498 |
| IceSkate | JedCore | Passive | yes | Skate faster over ice (SpeedFactor 4, lingers after leaving ice) | Fast travel on ice | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/passive/IcePassive.java |
| IceSkates | Sc1_original | Passive | no | Limited form of ice skiing away from ice surfaces | Travel | https://github.com/Sc1original/IceSkates |
| IceSlice | dookoo782 (forum) | Click+Sneak | no | Sneak at ice to raise up to 5 blocks, click to launch a disc steered by your cursor (1.8 era) | - | https://projectkorra.com/forum/resources/iceslice.67 |
| IceSpike | ProjectKorra | Click+Sneak | yes | Fire an ice blast from water, or raise ice pillars/spikes that launch and slow entities | - | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/ice/IceSpikeBlast.java |
| IceWalk | Shookified (forum) | Passive | no | Walking or running across water freezes it temporarily, includes fast swim | Walk on water | https://projectkorra.com/forum/resources/icewalk.398 |
| IceWall | JedCore | Sneak | yes | Sneak at water/ice/snow to raise a wall of ice; sneak again to break it | Wall/bridge building | JedCore-1.21.11/src/com/jedk1/jedcore/ability/waterbending/IceWall.java |
| IceWave | ProjectKorra | Combo | yes | PhaseChange a WaterSpout wave into an ice wave that freezes and damages | Freezing water | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/combo/IceWave.java |
| MistShards | ProjectAddons | Combo | disabled | Fires a spread of icicles (config: 8 icicles, range 20, damage 1) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/water/MistShards.class |
| PhaseChange | ProjectKorra | Click+Sneak | yes | Left-click freezes top layer of water into temporary ice; sneak at ice melts it | Ice bridge, melting ice | ProjectKorra-wip/core/src/com/projectkorra/projectkorra/waterbending/ice/PhaseChange.java |
| Shatter | DreamerBoy (forum) | Combo | no | Forms an ice dome and shatters it at enemies; PhaseChange > Torrent hold > IceSpike release | - | https://projectkorra.com/forum/resources/shatter-combo.377 |
| SnowStorm | dookoo782 (forum) | Sneak | no | Hold sneak to create damaging snow around you (defensive, 1.8 era) | - | https://projectkorra.com/forum/resources/snowstorm.71 |

## Plant

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Blossom | Shookified (forum) | Sneak | no | Hold sneak to grow grass, flowers and mushrooms, mature nether wart and sugar cane, spawn kelp/seagrass underwater | Crop/plant growth | https://projectkorra.com/forum/resources/blossom.390 |
| CactusBlast | StrangeOne101 (forum) | Click+Sneak | no | Sneak at a cactus then click to hurl it with impact and splash damage | - | https://projectkorra.com/forum/resources/cactusblast.169 |
| Implant | Shookified (forum) | Passive | no | Standing on a plant prevents knockback | - | https://projectkorra.com/forum/resources/implant.409 |
| LeafScythe | AranarthCore | Click+Sneak | yes | Sweeping scythe of leaves hits all targets in an arc; pointed tip does more damage | Harvests crops in an arc | abilities/waterbending/plantbending/LeafScythe.java |
| LeafStorm | ProjectAddons | Combo | disabled | Leaf barrage requiring PlantArmor (config: 10 leaves, radius 6, damage 0.5) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/water/LeafStorm.class |
| PetalRush | AranarthCore | Sneak | yes | Draw petals from up to 9 flowers and rush them forward, slashing entities (more flowers, more reach and cooldown) | - | abilities/waterbending/plantbending/PetalRush.java |
| PetalShots | AranarthCore | Click+Sneak | yes | Pull a flower's petals to you and fire up to 5 controllable petal shots in the flower's color | - | abilities/waterbending/plantbending/PetalShots.java |
| PetalStorm | AranarthCore | Combo | yes | PetalRush then PetalShots: rapid volley of colored petals in a chosen direction | - | abilities/waterbending/plantbending/PetalStorm.java |
| PlantArmor | ProjectAddons | Click+Sneak | disabled | Cover yourself in plant armor (needs 14 plants, durability 2000) with swim/speed/jump boosts and sub-abilities (VineWhip, LeafShield, Tangle, Leap, Grapple, LeafDome, Regenerate) | Movement boost, defense | ProjectAddons.jar me/simplicitee/project/addons/ability/water/PlantArmor.class |
| PlantArmor | NickC1211 (forum) | Click+Sneak | no | Tap sneak on a plant source, click to cover yourself in armor giving extra hearts, absorption, strength and slowness | Defense | https://projectkorra.com/forum/resources/plantarmor.339 |
| PlantBlast | NickC1211 (forum) | Click+Sneak | no | Select plant source, click to fire a steerable blast that damages and slows | - | https://projectkorra.com/forum/resources/plantblast.342 |
| PlantBurst | Shookified (forum) | Sneak | no | Hold sneak at plants and release when they reach you to burst them in an explosion | - | https://projectkorra.com/forum/resources/plantburst.381 |
| PlantWalk | Hiro3 (forum) | Combo | no | Select plant sources, wait for a tentacle to extend back to you, then fly within its reach | Travel | https://projectkorra.com/forum/resources/plantwalk.399 |
| PlantWhip | StrangeOne101 (forum) | Click+Sneak | no | Whip a vine from a plant at a target and optionally trap it in a dome | Mob trapping | https://projectkorra.com/forum/resources/plantwhip.472 |
| RazorLeaf | ProjectAddons | Click | disabled | Fires a sharp plant disc while in PlantArmor (config: range 24, damage 2, up to 3 recalls) | - | ProjectAddons.jar me/simplicitee/project/addons/ability/water/RazorLeaf.class |
| RazorLeaves | AranarthCore | Click+Sneak | yes | Source a nearby plant and fire up to 5 straight razor leaves; leaves are lost if you stray | - | abilities/waterbending/plantbending/RazorLeaves.java |
| Regrowth | AranarthCore | Sneak | yes | Hold sneak to grow grass and flowers into bloom around you, or use a water source to speed up nearby crops | Crop and flower growth | abilities/waterbending/plantbending/Regrowth.java |
| RootRush | Pride (forum) | Click+Sneak | no | Left-click summons roots at the target spot that root and damage; sneak rides the roots there | Travel | https://projectkorra.com/forum/resources/rootrush.340 |
| RootSnare | AranarthCore | Sneak | yes | Draw power from nearby trees, then release sneak to snare nearby enemies | - | abilities/waterbending/plantbending/RootSnare.java |
| SapStrike | AranarthCore | Click+Sneak | yes | Draw sap from a log into a volley of hardened darts that damage and slow | - | abilities/waterbending/plantbending/SapStrike.java |
| Spores | AranarthCore | Click+Sneak | yes | Take spores from a flower and release a lingering cloud that nauseates and poisons | - | abilities/waterbending/plantbending/Spores.java |
| Sprout | CozmycDev | Click+Sneak | no | Trail of plants over connected dirt/grass that snares distant foes standing on fertile ground | - | https://github.com/CozmycDev/PK-Sprout |
| Sprout | NickC1211 (forum) | Click+Sneak | no | While on grass, hold shift and click to launch underground roots that damage and ensnare a target up to 20 blocks | - | https://projectkorra.com/forum/resources/sprout.314 |
| VineManipulation | CozmycDev | Click+Sneak | no | Shoot a vine to a plant block within 18 blocks and pull yourself toward it; can hang from plants | Grappling travel | https://github.com/CozmycDev/PK-Vine |
| VineManipulation | Pride (forum) | Click+Sneak | no | Sneak on plants, release to launch them as vine attacks, click while wrapped to form armor | - | https://projectkorra.com/forum/resources/vinemanipulation.344 |
| VineWhip | AranarthCore | Click+Sneak | yes | Latch onto a plant and launch a curving vine that snaps back on hit or limit; left-click early pulls the mob to you | Mob pulling | abilities/waterbending/plantbending/VineWhip.java |
