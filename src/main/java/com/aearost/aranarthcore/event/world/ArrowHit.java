package com.aearost.aranarthcore.event.world;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Weather;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RootDisplayUtils;
import com.aearost.aranarthcore.utils.SpecialArrowUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.Objects;
import java.util.Random;

import static com.aearost.aranarthcore.objects.CustomKeys.ARROW;

/**
 * Overrides behaviour of custom arrows hitting blocks.
 */
public class ArrowHit {

    private static final int ROOTING_DURATION_TICKS = 30; // 1.5 seconds

    /**
     * Applies custom arrow effects and breaks glass or ice hit by any arrow, spectral arrows included.
     *
     * @param e The event.
     */
    public void execute(ProjectileHitEvent e) {
        AbstractArrow arrow = (AbstractArrow) e.getEntity();
        Block block = e.getHitBlock();

        if (arrow.getPersistentDataContainer().has(ARROW)) {
            ItemStack pickup = AranarthUtils.getArrowFromType(arrow.getPersistentDataContainer().get(ARROW, PersistentDataType.STRING));
            // Arrows of a removed type (i.e Sonar) are picked back up as plain arrows
            arrow.setItemStack(Objects.nonNull(pickup) ? pickup : new ItemStack(Material.ARROW));
            String type = arrow.getPersistentDataContainer().get(ARROW, PersistentDataType.STRING);
            if (type.equals("obsidian") || type.equals("dragon")) {
                boolean isSpawningBreath = false;
                if (type.equals("dragon")) {
                    // 20% chance of spawning dragon's breath cloud
                    if (Objects.nonNull(block)) {
                        if (new Random().nextInt(5) == 0) {
                            isSpawningBreath = true;
                        }
                    } else if (Objects.nonNull(e.getHitEntity())) {
                        // Will always spawn dragon's breath
                        isSpawningBreath = true;
                    }
                }

                if (isSpawningBreath) {
                    AreaEffectCloud cloud = (AreaEffectCloud) arrow.getWorld().spawnEntity(
                            arrow.getLocation(), EntityType.AREA_EFFECT_CLOUD);

                    cloud.setParticle(Particle.ENTITY_EFFECT, Color.fromRGB(170, 0, 255));

                    cloud.setRadius(3.0F);
                    cloud.setDuration(100);
                    cloud.setRadiusPerTick(-0.03F);
                    cloud.setWaitTime(10);
                    cloud.setReapplicationDelay(20);

                    cloud.clearCustomEffects();
                    cloud.addCustomEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 1), true);
                }

                // 60% chance of breaking
                if (new Random().nextInt(10) >= 4) {
                    e.getEntity().remove();
                }
            } else if (type.equals("explosive")) {
                if (Objects.nonNull(block)) {
                    if (arrow.getShooter() instanceof Player shooter) {
                        Dominion shooterDominion = DominionUtils.getPlayerDominion(shooter.getUniqueId());
                        Dominion chunkDominion = DominionUtils.getDominionOfChunk(block.getChunk());
                        if (Objects.isNull(chunkDominion)
                                || (Objects.nonNull(shooterDominion) && shooterDominion.isSameDominion(chunkDominion))) {
                            int radius = 1; // 3x3 area (1 block in each direction)
                            int power = 5;
                            Location center = block.getLocation();

                            for (int x = -radius; x <= radius; x++) {
                                for (int y = -radius; y <= radius; y++) {
                                    for (int z = -radius; z <= radius; z++) {
                                        Location loc = center.clone().add(x, y, z);
                                        Block iteratedBlock = loc.getBlock();

                                        if (iteratedBlock.getType().isAir()) {
                                            continue;
                                        }

                                        double distance = center.distance(loc);

                                        // Make it spherical instead of cube
                                        if (distance > radius + 0.5) {
                                            continue;
                                        }

                                        float blastResistance = iteratedBlock.getType().getBlastResistance();

                                        // TNT power is normally 4.0
                                        // We simulate block survival chance based on resistance
                                        float resistanceFactor = blastResistance / 5.0f;

                                        // If resistance is too high/unbreaking
                                        if (resistanceFactor > power) {
                                            continue;
                                        }

                                        // Random chance like TNT
                                        float random = new Random().nextFloat();
                                        if (random * power > resistanceFactor) {
                                            center.getWorld().spawnParticle(Particle.EXPLOSION, loc, 1);
                                            iteratedBlock.breakNaturally();
                                        }
                                    }
                                }
                            }
                            center.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
                            center.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                        } else {
                            shooter.sendMessage(ChatUtils.chatMessage(Lang.getFor(shooter, "arrow.not_in_dominion", "name", chunkDominion.getName())));
                        }
                        arrow.remove();
                    }
                }
            } else if (type.equals("lightning")) {
                Location loc = arrow.getLocation().clone();
                arrow.remove();
                if (AranarthUtils.getWeather() == Weather.RAIN) {
                    // 25% chance of striking lightning
                    if (new Random().nextInt(100) < 25) {
                        loc.getWorld().strikeLightning(loc);
                    }
                } else if (AranarthUtils.getWeather() == Weather.THUNDER) {
                    // 100% chance of striking lightning
                    loc.getWorld().strikeLightning(loc);
                }
            } else if (type.equals("rooting")) {
                if (Objects.nonNull(e.getHitEntity())) {
                    e.getHitEntity().getPersistentDataContainer().set(ARROW, PersistentDataType.STRING, "rooting");
                    if (e.getHitEntity() instanceof Player player) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "bending.rooted")));
                    }

                    // The same roots as every plantbending root, holding for as long as the target cannot move
                    if (e.getHitEntity() instanceof LivingEntity living) {
                        RootDisplayUtils.bindLegs(living, ROOTING_DURATION_TICKS * 50L);
                    }

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            e.getHitEntity().getPersistentDataContainer().remove(ARROW);
                        }
                    }.runTaskLater(AranarthCore.getInstance(), ROOTING_DURATION_TICKS);
                }
            } else if (type.equals("gust")) {
                Location loc = arrow.getLocation();
                loc.add(0, 1, 0);
                WindCharge charge = (WindCharge) loc.getWorld().spawnEntity(loc, EntityType.WIND_CHARGE);
                charge.explode();
                arrow.remove();

                Location impact = arrow.getLocation().clone();

                // Radius from the landed location of the arrow
                for (Entity entity : arrow.getLocation().getNearbyEntities(1, 1, 1)) {
                    if (!(entity instanceof LivingEntity)) {
                        continue;
                    }

                    Vector direction = entity.getLocation().toVector().subtract(impact.toVector()).normalize();
                    direction.multiply(2.5); // Changes the movement and direction
                    direction.setY(1); // Lifts the entity slightly
                    entity.setVelocity(direction);
                    entity.setFallDistance(0); // Prevents weird fall damage
                }
            } else if (type.equals("grapple")) {
                // Never damages entities, it passes straight through them
                if (Objects.nonNull(e.getHitEntity())) {
                    e.setCancelled(true);
                    return;
                }
                if (Objects.nonNull(block) && arrow instanceof Arrow grappleArrow && arrow.getShooter() instanceof Player shooter) {
                    SpecialArrowUtils.setGrappleAnchor(shooter, grappleArrow);
                }
                // Never breaks blocks such as glass or ice
                return;
            } else if (type.equals("smoke")) {
                if (arrow.getShooter() instanceof Player shooter) {
                    SpecialArrowUtils.smokeCloud(shooter, arrow.getLocation());
                }
                arrow.remove();
            } else if (type.equals("shifting")) {
                Entity hitEntity = e.getHitEntity();
                if (Objects.nonNull(hitEntity) && arrow.getShooter() instanceof Player shooter) {
                    // Remembered now in case the arrow kills the target
                    Location hitLocation = hitEntity.getLocation().clone();
                    // A tick later so the hit and its damage resolve before anyone moves
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            if (shooter.isOnline() && !shooter.isDead()) {
                                SpecialArrowUtils.shift(shooter, hitEntity, hitLocation);
                            }
                        }
                    }.runTaskLater(AranarthCore.getInstance(), 1L);
                }
            } else if (type.equals("tether")) {
                if (Objects.nonNull(e.getHitEntity()) && arrow.getShooter() instanceof Player shooter) {
                    SpecialArrowUtils.setTetherAnchor(shooter, e.getHitEntity());
                }
            }
        }

        if (Objects.nonNull(block)) {
            if (arrow.getShooter() instanceof Player shooter) {
                // Will bypass functionality to break glass/ice if arrow is from MetalCable
                BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(shooter);
                if (Objects.nonNull(bendingPlayer)) {
                    CoreAbility ability = bendingPlayer.getBoundAbility();
                    if (Objects.nonNull(ability)) {
                        if (ability.getName().equalsIgnoreCase("metalcable")) {
                            if (ability.getRunningTicks() > 0) {
                                return;
                            }
                        }
                    }
                }

                // Functionality to break glass/ice with arrows
                if (block.getType().name().endsWith("GLASS") || block.getType().name().endsWith("GLASS_PANE")
                        || block.getType() == Material.ICE) {
                    Dominion shooterDominion = DominionUtils.getPlayerDominion(shooter.getUniqueId());
                    Dominion chunkDominion = DominionUtils.getDominionOfChunk(block.getChunk());
                    if (Objects.isNull(chunkDominion) || (Objects.isNull(shooterDominion) && Objects.isNull(chunkDominion))
                            || (Objects.nonNull(shooterDominion) && shooterDominion.isSameDominion(chunkDominion))) {
                        boolean isIce = block.getType() == Material.ICE;
                        new BukkitRunnable() {
                            @Override
                            public void run() {
                                block.breakNaturally();
                                block.getWorld().playSound(block.getLocation(), Sound.BLOCK_GLASS_BREAK, 1F, 1F);
                                // Will replace the ice with water without this
                                if (isIce) {
                                    block.setType(Material.AIR);
                                }
                            }
                        }.runTaskLater(AranarthCore.getInstance(), 1L);
                    }
                }
            }
        }
    }
}
