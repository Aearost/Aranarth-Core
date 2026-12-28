package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.crops.Crops;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.event.block.ArmorStandFallOnBreak;
import com.aearost.aranarthcore.event.block.BuddingAmethystBreak;
import com.aearost.aranarthcore.event.block.ContainerBreak;
import com.aearost.aranarthcore.event.block.CropHarvest;
import com.aearost.aranarthcore.event.block.EssenceMagnetismBlockBreak;
import com.aearost.aranarthcore.event.block.EssencePlentifulBlockBreak;
import com.aearost.aranarthcore.event.block.EssencePreservationBlockBreak;
import com.aearost.aranarthcore.event.block.EyeblossomBreak;
import com.aearost.aranarthcore.event.block.FlowerDestroy;
import com.aearost.aranarthcore.event.block.GildedBlackstoneBreak;
import com.aearost.aranarthcore.event.block.LogExtraDrops;
import com.aearost.aranarthcore.event.block.OreClusterDrops;
import com.aearost.aranarthcore.event.block.OreExtraDrops;
import com.aearost.aranarthcore.event.block.PitcherPlantBreak;
import com.aearost.aranarthcore.event.block.TorchflowerBreak;
import com.aearost.aranarthcore.event.player.HomepadBreak;
import com.aearost.aranarthcore.event.player.ShopDestroy;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.SpecialistFurnaceUtils;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.UUID;

/**
 * Centralizes all logic to be called by blocks being broken.
 */
public class BlockBreakEventListener implements Listener {

    public BlockBreakEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Prevents breaking of TempBlocks placed by the Fae Aranarthium flower trail.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFaeTrailBlockBreak(BlockBreakEvent e) {
        if (TempBlock.isTempBlock(e.getBlock())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        // Custom crops are made of vanilla blocks such as beetroots and pitcher pods, so only CropListener handles them
        if (Crops.isCropBlock(e.getBlock())) {
            return;
        }
        // Its contents drop once the block is really gone
        SpecialistFurnaceUtils.wake(e.getBlock());
        handlePlentifulBreak(e);
        if (e.isCancelled()) {
            return;
        }
        handleMagnetismBreak(e);
        handlePreservationBreak(e);
        if (e.isCancelled()) {
            return;
        }

        // Track farmland breaks for dominion level criteria
        if (e.getBlock().getType() == Material.FARMLAND) {
            Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(e.getBlock().getChunk());
            if (Objects.nonNull(dominion)) {
                dominion.setCachedFarmlandCount(Math.max(0, dominion.getCachedFarmlandCount() - 1));
                DominionLevelUtils.reevaluateDominion(dominion);
            }
        }

        // Blocks that are not necessarily destroyed
        if (AranarthUtils.isBlockCrop(e.getBlock().getType())) {
            new CropHarvest().execute(e);
        } else {
            Material type = e.getBlock().getType();

            if (type == Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
                new HomepadBreak().execute(e);
            } else if (type == Material.BUDDING_AMETHYST) {
                new BuddingAmethystBreak().execute(e);
            } else if (type == Material.TORCHFLOWER || type == Material.TORCHFLOWER_CROP || hasLightCropAbove(e.getBlock(), "TORCHFLOWER")) {
                new TorchflowerBreak().execute(e);
            } else if (type == Material.PITCHER_PLANT || type == Material.PITCHER_CROP || hasLightCropAbove(e.getBlock(), "PITCHER_PLANT")) {
                new PitcherPlantBreak().execute(e);
            } else if (type == Material.OPEN_EYEBLOSSOM || hasLightCropAbove(e.getBlock(), "EYEBLOSSOM")) {
                new EyeblossomBreak().execute(e);
            } else {
                if (e.getBlock().getType().name().endsWith("_ORE") || e.getBlock().getType() == Material.ANCIENT_DEBRIS) {
                    // Marked before the extra drops spawn, so they are smelted along with the vanilla ones
                    DwarvenArmorUtils.markAutosmelt(e);
                    new OreClusterDrops().execute(e);
                    new OreExtraDrops().execute(e);
                }

                if (type == Material.GILDED_BLACKSTONE) {
                    new GildedBlackstoneBreak().execute(e);
                }
            }

            new ContainerBreak().execute(e);
            new ShopDestroy().execute(e);
            new ArmorStandFallOnBreak().execute(e);

            if (AranarthUtils.getMonth() == Month.FOLLIVOR) {
                new LogExtraDrops().execute(e);
            }
            if (AranarthUtils.getMonth() == Month.FLORIVOR) {
                new FlowerDestroy().execute(e);
            }
        }
    }

    /**
     * Handles the logic for an Essence of Plentiful block break.
     *
     * @param e The event.
     */
    private void handlePlentifulBreak(BlockBreakEvent e) {
        String worldName = e.getBlock().getWorld().getName();
        if (worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName) || worldName.startsWith("resource")) {
            UUID uuid = e.getPlayer().getUniqueId();
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);

            // Prevents recursive calls, limits special functionality i.e extra ore drops to only the destroyed block itself
            if (aranarthPlayer.getPlentifulBlocksToDestroy() > 0) {
                aranarthPlayer.setPlentifulBlocksToDestroy(aranarthPlayer.getPlentifulBlocksToDestroy() - 1);
            } else {
                ItemStack heldItem = e.getPlayer().getInventory().getItemInMainHand();
                String type = AranarthUtils.getEssenceType(heldItem);
                if ("essence_plentiful".equals(type)) {
                    // Only activate plentiful for fully matured crops to avoid durability draining
                    if (heldItem.getType().name().endsWith("_HOE")) {
                        Block block = e.getBlock();
                        if (block.getBlockData() instanceof Ageable ageable) {
                            if (ageable.getAge() < ageable.getMaximumAge()) {
                                e.setCancelled(true);
                                AranarthUtils.setPlayer(uuid, aranarthPlayer);
                                return;
                            }
                        }
                    }
                    aranarthPlayer.setPlentifulBlocksToDestroy(9);
                    new EssencePlentifulBlockBreak().execute(e);
                }
            }
            AranarthUtils.setPlayer(uuid, aranarthPlayer);
        }
    }

    /**
     * Handles the logic for an Essence of Preservation block break.
     *
     * @param e The event.
     */
    private void handlePreservationBreak(BlockBreakEvent e) {
        String worldName = e.getBlock().getWorld().getName();
        if (worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName) || worldName.startsWith("resource")) {
            ItemStack heldItem = e.getPlayer().getInventory().getItemInMainHand();
            if ("essence_preservation".equals(AranarthUtils.getEssenceType(heldItem))) {
                new EssencePreservationBlockBreak().execute(e);
            }
        }
    }

    /**
     * Handles the logic for an Essence of Magnetism block break.
     *
     * @param e The event.
     */
    private void handleMagnetismBreak(BlockBreakEvent e) {
        String worldName = e.getBlock().getWorld().getName();
        if (worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName) || worldName.startsWith("resource")) {
            ItemStack heldItem = e.getPlayer().getInventory().getItemInMainHand();
            if ("essence_magnetism".equals(AranarthUtils.getEssenceType(heldItem))) {
                new EssenceMagnetismBlockBreak().execute(e);
            }
        }
    }

    private boolean hasLightCropAbove(Block block, String name) {
        Location location = block.getLocation();
        Location locationAbove = new Location(location.getWorld(), location.getX(), location.getY() + 1, location.getZ());
        if (name.equals("TORCHFLOWER") &&
                (locationAbove.getBlock().getType() == Material.TORCHFLOWER || locationAbove.getBlock().getType() == Material.TORCHFLOWER_CROP)) {
            return true;
        } else if (name.equals("PITCHER_PLANT") &&
                (locationAbove.getBlock().getType() == Material.PITCHER_PLANT || locationAbove.getBlock().getType() == Material.PITCHER_CROP)) {
            return true;
        } else if (name.equals("EYEBLOSSOM") && (locationAbove.getBlock().getType() == Material.OPEN_EYEBLOSSOM)) {
            return true;
        }
        return false;
    }
}
