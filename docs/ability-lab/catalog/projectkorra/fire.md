# ProjectKorra abilities - Fire

Refreshed: 2026-12-13. Sources checked: PK core source and ConfigManager lang defaults, JedCore-1.21.11 source, Hyperion source, ProjectAddons.jar (class strings only, no config in jar), AranarthCore abilities, Survival test server configs (ProjectKorra/config.yml, project_addons.yml, JedCore/config.yml, Hyperion/config.yml, ProjectKorra/Abilities), projectkorra.com forum, GitHub (Simplicitee/ProjectAddons, plushmonkey/JedCore). Total: 53 abilities (38 installed).

Notes: "Installed: yes" means present and enabled in the Survival test server config. PK core Illumination, Lightning and Combustion are disabled there (AranarthCore and Hyperion replace them). Combo and passive Enabled flags for PK core combos were not individually disabled in the config.

## Combos

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| FireBomb | FireBomb 1.0.4 (greenwolf5, Abilities folder of test server) | Combo | yes | Launches the bender upward with velocity based on look direction, negates fall damage, knockback/damage on landing. FireBlast > FireBlast > FireShield (all tap sneak) | Safe descent from heights, vertical travel | ProjectKorra/Abilities/FireBomb-1.0.4.jar |
| FireKick | ProjectKorra | Combo | yes | Short-range arc of fire from the feet for moderate damage. FireBlast > FireBlast > (hold sneak) > FireBlast | - | firebending/combo/FireKick.java |
| FireSpin | ProjectKorra | Combo | yes | Circular ring of fire around the player with heavy knockback. FireBlast > FireBlast > FireShield (click) > FireShield (tap sneak) | Crowd control against mobs | firebending/combo/FireSpin.java |
| FireWave | Hyperion | Combo | yes | Wave of fire that grows in width/height (max 4 high, 5 wide, 20 range) as it advances. HeatControl tap sneak x2 > WallOfFire hold sneak | Could clear brush/webs in a wide path | Hyperion abilities/firebending/combo/FireWave.java |
| FireWheel | ProjectKorra | Combo | yes | High-speed wheel of fire rolling along the ground for long range and high damage. FireShield (hold) > right click block twice > Blaze > release | - | firebending/combo/FireWheel.java |
| FlameBreath | ProjectAddons | Combo | disabled | Breathes super-hot air that ignites entities and the ground for a few seconds. FireBlast (tap sneak) > HeatControl (hold sneak) | Could light ground fires / burn off crops | Combos.Fire.FlameBreath in project_addons.yml |
| JetBlast | ProjectKorra | Combo | yes | Explosive blast that boosts FireJet to a much higher speed. FireJet tap x2 > FireShield tap > FireJet | Fast travel | firebending/combo/JetBlast.java |
| JetBlaze | ProjectKorra | Combo | yes | Burns and damages all entities near the player while FireJet-ing. FireJet tap x2 > Blaze tap > FireJet | Fast travel with area ignite | firebending/combo/JetBlaze.java |
| TurboJet | ProjectAddons | Combo | disabled | Releases stored power to make Jets fly at turbo speed. HeatControl (hold) > Jets (release) | Fast travel | Combos.Fire.TurboJet in project_addons.yml |

## Combustion

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Barrage | AranarthCore | Sneak | yes | Fires three consecutive combustive bursts that each detonate on impact. Tap sneak | Block-breaking explosions | abilities/firebending/combustion/Barrage.java |
| CombustBeam | ProjectAddons | Click+Sneak | disabled | Charged beam from the forehead; longer charge adds power and speed but reduces control; explodes on impact and evaporates nearby water | Mining/clearing blasts | me/simplicitee/project/addons/ability/fire/CombustBeam.class |
| Combustion | Hyperion | Click+Sneak | yes | Hold sneak to charge, release to fire a steerable beam (8 damage, 50 range), left click detonates early | Mining/clearing blasts | Hyperion abilities/firebending/Combustion.java |
| Combustion | JedCore | Click+Sneak | disabled | Hold sneak to charge, release for a steerable beam, left click to detonate manually | Mining/clearing blasts | JedCore ability/firebending/Combustion.java |
| Combustion | ProjectKorra | Sneak | disabled | Tap sneak to send a blast that explodes on impact or on left click, damaging players in radius | Mining/clearing blasts | firebending/combustion/Combustion.java |
| Combustion Rework | Forum resource (SuperBower118) | Unknown | no | Curvable Combustion variant, later adds water evaporation, misfire if hit, explosion on second hit | Mining/clearing blasts | https://projectkorra.com/forum/resources/combustion-rework.353 |
| CombustiveStrike | AranarthCore | Click+Sneak | yes | Hold sneak to charge until smoke, release to fire a straight bolt that explodes massively on impact | Mining/clearing blasts | abilities/firebending/combustion/CombustiveStrike.java |
| JetFumes | AranarthCore | Combo | yes | Uses a nearby fire or lava source to launch the player through the air, leaving poisonous smoke trail. FireJet tap x2 > NoxiousFumes hold > FireJet click | Travel | abilities/firebending/combustion/JetFumes.java |
| NoxiousFumes | AranarthCore | Click+Sneak | yes | Draws smoke from nearby fire/lava sources into one hand and paints dense clouds that blind, nauseate and poison. Hold sneak > left click | Mob control, fumigation | abilities/firebending/combustion/NoxiousFumes.java |

## Core

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| Blaze | ProjectKorra | Click+Sneak | yes | Click sends an arc of fire that burns entities in its path; tap sneak sends a ring of fire around you | Burns grass/webs, lights fires | firebending/Blaze.java |
| Explode | ProjectAddons | Sneak | yes | Hold sneak to aim, release to cause a spontaneous explosion where you look | Mining/clearing blasts | me/simplicitee/project/addons/ability/fire/Explode.class |
| FieryRage | Forum resource (Manu) | Passive | no | Passive that scales speed, damage, range and cooldown reduction of firebending as health drops below a threshold | - | https://www.projectkorra.com/forum/resources/fieryrage.438 |
| FireBall | JedCore | Click | yes | Left click shoots a fireball at the target | Ignites targets, lights fires | JedCore ability/firebending/FireBall.java |
| FireBlast | ProjectKorra | Click+Sneak | yes | Click shoots a fire ball that damages and knocks back; hold sneak then release for a charged exploding blast | Refuels furnaces when it hits one | firebending/FireBlast.java, FireBlastCharged.java |
| FireBreath | JedCore | Sneak | yes | Hold sneak to breathe a cone of fire (rainbow color option via chat phrase) | Burns ground, lights fires | JedCore ability/firebending/FireBreath.java |
| FireBurst | ProjectKorra | Click+Sneak | yes | Hold sneak then release for an expanding sphere of fire, or click for a single-direction cone | Crowd clearing | firebending/FireBurst.java |
| FireComet | JedCore | Sneak | yes | Only during Sozin's Comet or Avatar State; hold sneak to charge a huge aimed fireball, release to launch | - | JedCore ability/firebending/FireComet.java |
| FireDisc | ProjectAddons | Click | yes | Throws a spinning fire disc that cuts through some blocks and enemies | Cuts leaves/soft blocks | me/simplicitee/project/addons/ability/fire/FireDisc.class |
| FireJet | ProjectKorra | Click | yes | Click to propel yourself in the look direction, no fall damage; click again to cancel | Travel, fall-damage prevention | firebending/FireJet.java |
| FireManipulation | ProjectKorra | Click+Sneak | yes | Hold sneak to build a stream/shield of fire where you look, click to launch the stream | - | firebending/FireManipulation.java |
| FirePunch | JedCore | Click | yes | A punch that ignites and damages the victim | Ignites mobs for cooked drops | JedCore ability/firebending/FirePunch.java |
| FireShield | ProjectKorra | Click+Sneak | yes | Hold sneak for a shield that blocks projectiles and bending; click for a brief shield; ignites entities inside | Projectile defense | firebending/FireShield.java |
| FireShots | JedCore | Click+Sneak | yes | Tap sneak to summon fireballs at the hand, click to fire each (homing toward cursor); tap sneak to switch hand | - | JedCore ability/firebending/FireShots.java |
| FireSki | JedCore | Click | yes | Skims along the ground on jets of fire (punch-activated, 6s duration), igniting entities touched. Description in code is null; inferred from config | Fast ground travel | JedCore ability/firebending/FireSki.java |
| FlameRush | Hyperion | Click+Sneak | yes | Hold sneak to charge, release for a dual fire stream with knockback (smoke particles mean fully charged) | - | Hyperion abilities/firebending/FlameRush.java |
| HeatControl | ProjectKorra | Click+Sneak | yes | Click melts ice; hold sneak at lava solidifies pool; tap sneak extinguishes fire or you; hold sneak with raw food in slot cooks it | Smelting/cooking, lava safety, fire safety | firebending/HeatControl.java |
| Illumination | AranarthCore | Passive | yes | Held flame by the hand, lit by repeated left clicks while sneaking in the dark with an unbound slot; fades after 5 seconds idle | Light source | abilities/firebending/Illumination.java |
| Illumination | ProjectKorra | Click | disabled | Left click toggles a light source around the player; also auto-activates in low light via passive | Light source | firebending/Illumination.java, passive/FirePassive.java |
| Jets | ProjectAddons | Click | disabled | Jets of flame from the feet to hover or fly; click to activate and switch modes, sneak+click cancels | Flight/travel | me/simplicitee/project/addons/ability/fire/Jets.class |
| WallOfFire | ProjectKorra | Click | yes | Click to create a fire wall that damages and knocks back entities | Blocks mobs, area denial | firebending/WallOfFire.java |

## Lightning

| Ability | Plugin | Type | Installed | Mechanic | Survival use | Source |
| --- | --- | --- | --- | --- | --- | --- |
| ArcSpark | ProjectAddons | Click+Sneak | disabled | Hold sneak to charge, click to shoot arcs attracted to blocks and entities; hitting metal or water electrifies it | - | me/simplicitee/project/addons/ability/fire/ArcSpark.class |
| Bolt | Hyperion | Click+Sneak | yes | Hold sneak to charge, release to strike the targeted location (up to 30 blocks, 4 damage) | Can strike mobs/blocks at range | Hyperion abilities/firebending/Bolt.java |
| ChargeBolt | ProjectAddons | Click+Sneak | disabled | Sneak to charge, click to shoot bolts one at a time or release sneak to discharge a ring of bolts | - | me/simplicitee/project/addons/ability/fire/ChargeBolt.class |
| Discharge | AranarthCore | Click | yes | Branching bolt from the fingertips; direct hits have 25% chance to stun for 1 second | - | abilities/firebending/lightningbending/Discharge.java |
| Discharge | JedCore | Click | disabled | Left click shoots bolts of electricity from the fingertips | - | JedCore ability/firebending/Discharge.java |
| ElectricStrike | AranarthCore | Click+Sneak | yes | Hold sneak to charge a bolt at the hand, release for a precise electric strike | - | abilities/firebending/lightningbending/ElectricStrike.java |
| Electrify | ProjectAddons | Click | disabled | Right click a block to electrify water and metal blocks, slowing and weakening entities and damaging those in water | - | me/simplicitee/project/addons/ability/fire/Electrify.class |
| JetBolt | AranarthCore | Combo | yes | Surges the player through the air at high speed leaving a trail of lightning strikes. FireJet tap x2 > Lightning hold > FireJet click | Fast travel | abilities/firebending/lightningbending/JetBolt.java |
| Jolt | AranarthCore | Click+Sneak | yes | Hold sneak to charge at the right hand, click to launch a jolt with 50% chance to electrocute and stun for 1 second | - | abilities/firebending/lightningbending/Jolt.java |
| Lightning | AranarthCore | Click+Sneak | yes | Hold sneak to charge, release for a branching bolt that chains between entities, conducts through water and copper and interacts with lightning rods; may stun | Lightning rods and copper interaction | abilities/firebending/lightningbending/Lightning.java |
| Lightning | ProjectKorra | Click+Sneak | disabled | Hold sneak to charge, release to send lightning that damages and may stun; can redirect incoming lightning | Attracted to copper/lightning rods, transforms vanilla mobs | firebending/lightning/Lightning.java |
| LightningBurst | AranarthCore | Click+Sneak | yes | Hold sneak to charge, release for a sphere of electricity around the player | - | abilities/firebending/lightningbending/LightningBurst.java |
| LightningBurst | JedCore | Click+Sneak | disabled | Hold sneak until blue sparks appear, release for an electrical sphere that shocks nearby entities | - | JedCore ability/firebending/LightningBurst.java |
| Static | AranarthCore | Click | yes | Jagged bolt that chains between up to 6 targets within 3 blocks of each other, stunning them; non-players take triple damage | Mob clearing | abilities/firebending/lightningbending/Static.java |
