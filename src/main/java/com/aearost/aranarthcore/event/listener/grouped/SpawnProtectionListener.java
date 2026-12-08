package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PlotUtils;
import com.aearost.aranarthcore.utils.ResourceWorldUtils;
import com.aearost.aranarthcore.utils.ShopUtils;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;

import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Centralizes all protections to the world to be done at Spawn.
 */
public class SpawnProtectionListener implements Listener {

    public SpawnProtectionListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Provides whether the player bypasses the spawn protections at the location.
     * Players in architect mode can build in the spawn world, the Creative spawn plots and the arena spawn.
     */
    private boolean canModify(Player player, Location loc) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return aranarthPlayer.isInAdminMode()
                || (aranarthPlayer.isInArchitectMode()
                && (loc.getWorld().getName().equals("spawn") || PlotUtils.isSpawnPlotLocation(loc)
                || AranarthUtils.isArenaSpawnLocation(loc)));
    }

    /**
     * Prevents players from placing blocks at spawn.
     */
    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            if (!canModify(e.getPlayer(), e.getBlock().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from emptying buckets at spawn.
     */
    @EventHandler
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            if (!canModify(e.getPlayer(), e.getBlock().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from picking up water, lava, or powder snow at spawn.
     */
    @EventHandler
    public void onBucketFill(PlayerBucketFillEvent e) {
        Material blockType = e.getBlock().getType();
        if (blockType != Material.WATER && blockType != Material.LAVA && blockType != Material.POWDER_SNOW) {
            return;
        }
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            if (!canModify(e.getPlayer(), e.getBlock().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from breaking blocks at spawn.
     */
    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            if (!canModify(e.getPlayer(), e.getBlock().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from interacting with non-alive entities at spawn.
     */
    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (Objects.nonNull(e.getRightClicked())) {
            if (AranarthUtils.isProtectedSpawnLocation(e.getRightClicked().getLocation())) {
                if (!canModify(e.getPlayer(), e.getRightClicked().getLocation())) {
                    e.setCancelled(true);
                }
            }
        }
    }

    /**
     * Prevents players from taking or placing items on armor stands at spawn.
     */
    @EventHandler
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getRightClicked().getLocation())) {
            if (!canModify(e.getPlayer(), e.getRightClicked().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from placing entities at spawn.
     */
    @EventHandler
    public void onPlaceEntity(EntityPlaceEvent e) {
        if (Objects.nonNull(e.getEntity())) {
            if (AranarthUtils.isProtectedSpawnLocation(e.getEntity().getLocation())) {
                if (Objects.nonNull(e.getPlayer()) && !canModify(e.getPlayer(), e.getEntity().getLocation())) {
                    e.setCancelled(true);
                }
            }
        }
    }

    /**
     * Prevents players from attacking non-alive entities at spawn.
     */
    @EventHandler
    public void onAttackEntity(EntityDamageEvent e) {
        if (Objects.nonNull(e.getEntity())) {
            if (AranarthUtils.isProtectedSpawnLocation(e.getEntity().getLocation())) {
                if (e.getDamageSource().getCausingEntity() instanceof Player player) {
                    if (!canModify(player, e.getEntity().getLocation())) {
                        e.setCancelled(true);
                    }
                }
            }
        }
    }

    /**
     * Prevents players from breaking paintings and item frames at spawn.
     */
    @EventHandler
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getEntity().getLocation())) {
            if (e.getRemover() instanceof Player player) {
                if (!canModify(player, e.getEntity().getLocation())) {
                    e.setCancelled(true);
                }
            }
        }
    }

    /**
     * Prevents players from placing item frames and paintings at spawn.
     */
    @EventHandler
    public void onEntityPlace(HangingPlaceEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getEntity().getLocation())) {
            if (Objects.nonNull(e.getPlayer()) && !canModify(e.getPlayer(), e.getEntity().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from modifying signs at spawn.
     */
    @EventHandler
    public void onSignOpen(PlayerOpenSignEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getSign().getLocation())) {
            if (!canModify(e.getPlayer(), e.getSign().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents dynamic fire from spreading at spawn and prevents lightning fire from spawning.
     */
    @EventHandler
    public void onFireCreate(BlockIgniteEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents mobs from spawning at spawn.
     */
    @EventHandler
    public void onMobSpawn(CreatureSpawnEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getLocation())) {
            if (e.getEntityType() != EntityType.ARMOR_STAND && e.getEntityType() != EntityType.MANNEQUIN) {
                // Allow the spawning of the Quest NPC
                if (e.getEntity() instanceof Villager villager) {
                    if (!ChatUtils.stripColorFormatting(villager.getCustomName()).equals("Quest Master")) {
                        e.setCancelled(true);
                    } else {
                        return;
                    }
                }

                // Cannot get the player who placed it but can get nearby players and prevent
                List<Entity> nearby = e.getEntity().getNearbyEntities(8, 8, 8);
                for (Entity entity : nearby) {
                    if (entity instanceof Player player) {
                        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        if (!aranarthPlayer.isInAdminMode()) {
                            e.setCancelled(true);
                        }
                    }
                }
            }
        }
    }

    /**
     * Prevents containers from being opened at spawn.
     */
    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        if (Objects.nonNull(block)) {
            if (AranarthUtils.isProtectedSpawnLocation(block.getLocation())) {
                if (AranarthUtils.isContainerBlock(block) || block.getType().name().endsWith("_SIGN") || block.getType() == Material.NOTE_BLOCK
                        || block.getType() == Material.SMOKER || block.getType() == Material.BLAST_FURNACE || block.getType() == Material.FURNACE
                        || block.getType() == Material.JUKEBOX || block.getType() == Material.LEVER || block.getType().name().endsWith("_TRAPDOOR")
                        || block.getType().name().endsWith("_DOOR") || block.getType().name().endsWith("_GATE")
                        || block.getType() == Material.CRAFTER || block.getType() == Material.HOPPER || block.getType().name().endsWith("_SHELF")
                        || block.getType() == Material.DECORATED_POT || block.getType() == Material.FLOWER_POT || block.getType() == Material.CHISELED_BOOKSHELF
                        || block.getType() == Material.SWEET_BERRY_BUSH || block.getType() == Material.CAVE_VINES ||
                        block.getType() == Material.CAVE_VINES_PLANT) {
                    if (!canModify(e.getPlayer(), block.getLocation())) {
                        // Allow server shops to be used at spawn
                        if (block.getType().name().endsWith("_SIGN") && Objects.nonNull(ShopUtils.getShopFromLocation(block.getLocation()))) {
                            return;
                        }

                        e.setCancelled(true);
                    }
                }
            }
        }
    }

    /**
     * Prevents players from taking books from lecterns at spawn while still allowing them to view the contents.
     */
    @EventHandler
    public void onTakeLecternBook(PlayerTakeLecternBookEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getLectern().getLocation())) {
            if (!canModify(e.getPlayer(), e.getLectern().getLocation())) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents ender pearls from being thrown in the spawn world.
     */
    @EventHandler
    private void onEnderPearlThrow(ProjectileLaunchEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getLocation())) {
            if (e.getEntityType() == EntityType.ENDER_PEARL || e.getEntityType() == EntityType.ARROW
                    || e.getEntityType() == EntityType.SPECTRAL_ARROW || e.getEntityType() == EntityType.TRIDENT
                    || e.getEntityType() == EntityType.FIREBALL || e.getEntityType() == EntityType.SMALL_FIREBALL
                    || e.getEntityType() == EntityType.DRAGON_FIREBALL || e.getEntityType() == EntityType.WITHER_SKULL
                    || e.getEntityType() == EntityType.SPLASH_POTION || e.getEntityType() == EntityType.LINGERING_POTION
                    || e.getEntityType() == EntityType.FISHING_BOBBER || e.getEntityType() == EntityType.WIND_CHARGE) {
                if (e.getEntity().getShooter() instanceof Player player && !AranarthUtils.getPlayer(player.getUniqueId()).isInAdminMode()) {
                    e.setCancelled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "spawn.no_item_use")));
                }
            }
        }
    }

    /**
     * Prevents chorus fruits from being eaten in the spawn world.
     */
    @EventHandler
    private void onChorusFruitEat(PlayerItemConsumeEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getPlayer().getLocation())) {
            if (e.getItem().getType() == Material.CHORUS_FRUIT && !AranarthUtils.getPlayer(e.getPlayer().getUniqueId()).isInAdminMode()) {
                e.setCancelled(true);
                e.getPlayer().sendMessage(ChatUtils.chatMessage(Lang.getFor(e.getPlayer(), "spawn.no_item_use")));
            }
        }
    }

    /**
     * Prevents players from dealing and taking damage at spawn.
     */
    @EventHandler
    private void onDamage(EntityDamageEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getEntity().getLocation())) {
            if (e.getEntity() instanceof Player target) {
                if (e.getDamageSource().getCausingEntity() instanceof Player attacker) {
                    attacker.sendMessage(ChatUtils.chatMessage(Lang.getFor(attacker, "spawn.no_harm_players")));
                }
                // Additionally prevents the target from being damaged, regardless of the source of damage
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents players from losing hunger in the spawn world, while still letting them eat to restore it.
     *
     * @param e The event.
     */
    @EventHandler
    public void onHungerDeplete(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player player) || !player.getWorld().getName().equals("spawn")) {
            return;
        }

        if (e.getFoodLevel() < player.getFoodLevel()) {
            e.setCancelled(true);
        }
    }

    /**
     * Handles teleporting a player back to spawn when they fall into the void of the spawn world.
     */
    @EventHandler
    private void onMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (player.getWorld().getName().equals("spawn")) {
            // If they did not move to a different coordinate and only their mouse
            if (Objects.isNull(e.getTo())) {
                return;
            }

            int x = e.getTo().getBlockX();
            int y = e.getTo().getBlockY();
            int z = e.getTo().getBlockZ();

            // World portals
            boolean isEnteringSurvivalPortal = (x >= -4 && x <= 5) && (y >= 101 && y <= 111) && (z == -100);
            boolean isEnteringResourcePortal = (x >= -24 && x <= -15) && (y >= 107 && y <= 117) && (z == -109);
            boolean isEnteringArenaPortal = (x >= 16 && x <= 24) && (y >= 112 && y <= 121) && (z == -97);

            // Tutorial entry portals
            boolean isEnteringBendingPortal = (x >= 50 && x <= 52) && (y >= 103 && y <= 106) && z == -59;
            boolean isEnteringAranarthiumPortal = (x >= 55 && x <= 57) && (y >= 105 && y <= 108) && z == -49;
            boolean isEnteringRecipePortal = (z >= -59 && z <= -57) && (y >= 107 && y <= 110) && x == 65;
            boolean isEnteringCalendarPortal = (z >= -69 && z <= -67) && (y >= 109 && y <= 112) && x == 65;
            boolean isEnteringShopsPortal = (z >= -68 && z <= -66) && (y >= 111 && y <= 114) && x == 47;
            boolean isEnteringRanksPortal = (z >= -76 && z <= -74) && (y >= 111 && y <= 114) && x == 51;
            boolean isEnteringDominionsPortal = (x >= 56 && x <= 58) && (y >= 112 && y <= 115) && z == -79;

            // Tutorial exit portals
            boolean isExitingBendingPortal = (x >= 2999 && x <= 3001) && (y >= 100 && y <= 102) && z == 65;
            boolean isExitingAranarthiumPortal = (x >= 3999 && x <= 4001) && (y >= 100 && y <= 102) && z == 89;
            boolean isExitingRecipesPortal = (x >= 8999 && x <= 9001) && (y >= 100 && y <= 102) && z == 143;
            boolean isExitingCalendarPortal = (x >= 4999 && x <= 5001) && (y >= 100 && y <= 102) && z == 107;
            boolean isExitingShopsPortal = (x >= 5999 && x <= 6001) && (y >= 100 && y <= 102) && z == 89;
            boolean isExitingRanksPortal = (x >= 6999 && x <= 7001) && (y >= 100 && y <= 102) && z == 89;
            boolean isExitingDominionsPortal = (x >= 7999 && x <= 8001) && (y >= 100 && y <= 102) && z == 95;

            // World portals
            if (isEnteringSurvivalPortal) {
                teleportPlayerToWorld(player, "world");
                return;
            } else if (isEnteringResourcePortal) {
                teleportPlayerToWorld(player, "resource");
                return;
            } else if (isEnteringArenaPortal) {
                teleportPlayerToWorld(player, "arena");
                return;
            } else if (isEnteringBendingPortal) {
                // Tutorial entry portals
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 3000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&5Bending Tutorial",
                        Lang.getFor(player, "tutorial.bending_enter"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.bending_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringAranarthiumPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 4000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&bAranarthium Tutorial",
                        Lang.getFor(player, "tutorial.aranarthium_enter"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.aranarthium_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringRecipePortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 9000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&fRecipe Tutorial", Lang.getFor(player, "tutorial.recipe_enter"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.recipe_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringCalendarPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 5000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&eCalendar Tutorial",
                        Lang.getFor(player, "tutorial.calendar_enter"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.calendar_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringShopsPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 6000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&aShops Tutorial", Lang.getFor(player, "tutorial.shops_enter"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.shops_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringRanksPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 7000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&4Ranks Tutorial", Lang.getFor(player, "tutorial.ranks_enter"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.ranks_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isEnteringDominionsPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 8000.5, 100, 0.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&6Dominions Tutorial",
                        Lang.getFor(player, "tutorial.dominion_enter"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.dominion_enter")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.disabled")));
                            }
                        });
                return;
            } else if (isExitingBendingPortal) {
                // Tutorial exit portals
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 51.5, 103, -56.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&5Bending Tutorial",
                        Lang.getFor(player, "tutorial.bending_exit"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.bending_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingAranarthiumPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 56.5, 104, -51.5, 180, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&bAranarthium Tutorial",
                        Lang.getFor(player, "tutorial.aranarthium_exit"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.aranarthium_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingRecipesPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 62.5, 106, -57.5, 90, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&fRecipe Tutorial", Lang.getFor(player, "tutorial.recipe_exit"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.recipe_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingCalendarPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 63.5, 109, -67.5, 90, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&eCalendar Tutorial",
                        Lang.getFor(player, "tutorial.calendar_exit"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.calendar_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingShopsPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 50.5, 110, -66.5, -90, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&aShops Tutorial", Lang.getFor(player, "tutorial.shops_exit"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.shops_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingRanksPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 55, 110, -74.5, -45, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&4Ranks Tutorial", Lang.getFor(player, "tutorial.ranks_exit"),
                        success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.ranks_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else if (isExitingDominionsPortal) {
                Location tutorialLoc = new Location(Bukkit.getWorld("spawn"), 57.5, 111, -74.5, 0, 0);
                AranarthUtils.teleportPlayer(player, player.getLocation(), tutorialLoc, true, "&6Dominions Tutorial",
                        Lang.getFor(player, "tutorial.dominion_exit"), success -> {
                            if (success) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "tutorial.dominion_exit")));
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_use_spawn")));
                            }
                        });
                return;
            } else {
                boolean inSpawn = (x >= -170 && x <= 170) && (z >= -220 && z <= 130);
                boolean inOuterBounds = (x >= -250 && x <= 250) && (z >= -300 && z <= 200);
                boolean inBufferZone = inOuterBounds && !inSpawn;
                boolean isTooLow = e.getTo().getY() <= 50;

                if (isTooLow || inBufferZone) {
                    boolean inDockRegion = (x >= -90 && x <= -54) && (z >= -34 && z <= 0);
                    Location locToTeleportTo;
                    if (isTooLow && inDockRegion) {
                        locToTeleportTo = new Location(Bukkit.getWorld("spawn"), -63.5, 109, -10.5, 90, 0);
                    } else {
                        Location spawn = new Location(Bukkit.getWorld("spawn"), 0, 100, 0, 180, 0);
                        locToTeleportTo = AranarthUtils.getSafeTeleportLocation(spawn);
                    }
                    e.getPlayer().teleport(locToTeleportTo);
                    int tpVol = AranarthUtils.getPlayer(e.getPlayer().getUniqueId()).getTeleportSoundVolume();
                    if (tpVol > 0) {
                        e.getPlayer().playSound(e.getPlayer(), Sound.ENTITY_ENDERMAN_TELEPORT, tpVol / 100f, 0.9F);
                    }
                }
            }
        }
    }

    /**
     * Teleports the player to the input world name.
     *
     * @param player The player.
     * @param worldName The name of the world the player is teleporting to.
     */
    private void teleportPlayerToWorld(Player player, String worldName) {
        if (Objects.nonNull(AranarthUtils.getTeleportTask(player.getUniqueId()))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.already_teleporting")));
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (System.currentTimeMillis() < aranarthPlayer.getLastWorldCommandUse() + 60000) {
            if (!aranarthPlayer.isInAdminMode()) {
                int wait = (int) ((aranarthPlayer.getLastWorldCommandUse() + 60000) - System.currentTimeMillis()) / 1000;
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "spawn.wait", "seconds", wait)));
                return;
            }
        }

        // The resource world is still being reset and pre-generated
        if (ResourceWorldUtils.isLockedFor(player, worldName)) {
            ResourceWorldUtils.sendLockedMessage(player);
            return;
        }

        String adjustedName = Lang.getFor(player, "teleport.dest_survival");
        String adjustedTitle = Lang.getFor(player, "teleport.title_survival");
        World world = Bukkit.getWorld(worldName);
        if (Objects.nonNull(world)) {
            Random random = new Random();
            Location selectedLocation = null;
            boolean isLocationFound = false;
            while (!isLocationFound) {
                int x = 0;
                int z = 0;

                if (worldName.equals("world")) {
                    x = random.nextInt(24501) - 12250;
                    z = random.nextInt(24501) - 12250;
                } else if (worldName.equals("resource")) {
                    x = random.nextInt(5001) - 2500;
                    z = random.nextInt(5001) - 2500;
                    adjustedName = Lang.getFor(player, "teleport.dest_resource");
                    adjustedTitle = Lang.getFor(player, "teleport.title_resource");
                } else if (worldName.equals("arena")) {
                    selectedLocation = AranarthUtils.getArenaSpawnLocation();
                    adjustedName = Lang.getFor(player, "teleport.dest_arena");
                    adjustedTitle = Lang.getFor(player, "teleport.title_arena");
                    break;
                }

                if (world.getHighestBlockAt(x, z).getType() != Material.WATER
                        && (!worldName.equals("world") || Objects.isNull(DominionUtils.getDominionOfChunk(world.getChunkAt(x >> 4, z >> 4))))) {
                    isLocationFound = true;
                    selectedLocation = world.getHighestBlockAt(x, z).getLocation();
                    selectedLocation.add(0, 1, 0);
                }
            }

            String finalAdjustedName = adjustedName;
            String finalAdjustedTitle = adjustedTitle;
            AranarthUtils.teleportPlayer(player, player.getLocation(), selectedLocation, true, finalAdjustedTitle,
                    Lang.getFor(player, "spawn.teleported", "name", finalAdjustedName), success -> {
                        if (success) {
                            aranarthPlayer.setLastWorldCommandUse(System.currentTimeMillis());
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "spawn.teleported", "name", finalAdjustedName)));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "spawn.could_not", "name", finalAdjustedName)));
                        }
                    });
        }
    }

    /**
     * Prevents explosions from destroying blocks in the spawn world.
     */
    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        if (e.getEntity().getWorld().getName().equals("spawn")) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents water from flowing at spawn.
     */
    @EventHandler
    private void onWaterFlow(BlockFromToEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            if (e.getBlock().getType() == Material.WATER) {
                e.setCancelled(true);
            }
        }
    }

    /**
     * Prevents vines from being grown in the spawn world.
     */
    @EventHandler
    public void onVineGrow(BlockSpreadEvent e) {
        if (e.getBlock().getWorld().getName().equalsIgnoreCase("spawn")) {
            Material material = e.getSource().getType();
            if (material == Material.VINE || material == Material.CAVE_VINES_PLANT) {
                e.setCancelled(true);
            }
        }
    }
}
