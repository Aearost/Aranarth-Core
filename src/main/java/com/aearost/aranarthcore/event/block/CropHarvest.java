package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.skills.herbalism.HerbalismManager;
import com.gmail.nossr50.util.EventUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Allows for the full harvest of a crop and automatic re-plant.
 * Drop quantities are scaled by the current month's yield multiplier,
 * rounding up in warm months and down in cold months.
 * This can be triggered by left-clicking on the crop while sneaking.
 */
public class CropHarvest {

    public void execute(BlockBreakEvent e) {
        if (AranarthUtils.isProtectedSpawnLocation(e.getBlock().getLocation())) {
            return;
        }

        Player player = e.getPlayer();
        Dominion blockDominion = DominionUtils.getDominionOfChunk(e.getBlock().getChunk());
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());

        if (Objects.nonNull(blockDominion)) {
            if (Objects.isNull(playerDominion) || !playerDominion.isSameDominion(blockDominion)) {
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                boolean isEnemied = Objects.nonNull(playerDominion) && playerDominion.isEnemied(blockDominion);
                if (!aranarthPlayer.isInAdminMode() && !isEnemied) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        Block block = e.getBlock();

        // Non-Ageable crops have no maturity stages and no replanting behaviour
        if (!(block.getBlockData() instanceof Ageable crop)) {
            handleNonAgeableCrop(e, player, block);
            return;
        }

        // A bending-disabled Dominion cancels the sneak press, so player.isSneaking() would stay false there
        boolean isSneaking = AranarthUtils.isPhysicallySneaking(player.getUniqueId());

        // Prevent block destruction if sneaking (protects immature Ageable crops)
        if (isSneaking) {
            e.setCancelled(true);
        }

        // Only apply logic to fully grown crops
        if (!CropUtils.getIsMature(block)) {
            return;
        }

        // Award Farmer job pay and quest progress - CropHarvest cancels the BlockBreakEvent so those listeners never see crop breaks
        JobUtils.awardFarmerCropHarvest(player, block.getType());
        QuestUtils.progress(player, QuestTrigger.HARVEST, block.getType().name(), 1);

        // Get vanilla fortune-based drops, then scale each by the seasonal yield multiplier
        ArrayList<ItemStack> drops = new ArrayList<>(block.getDrops(player.getInventory().getItemInMainHand()));
        Month month = AranarthUtils.getMonth();
        double multiplier = CropUtils.getCropYieldMultiplier(month, CropUtils.getSeedMaterial(block.getType()));

        // Yield should not go below 1x in the nether
        if (block.getType() == Material.NETHER_WART && block.getWorld().getName().endsWith("_nether")) {
            if (multiplier < 1) {
                multiplier = 1;
            }
        }

        boolean hasHarvestBoost = AranarthUtils.getServerBoosts().containsKey(Boost.HARVEST);
        boolean hasElvenArmor = AranarthUtils.isWearingArmorType(player, "elven");

        for (ItemStack drop : drops) {
            int amount = drop.getAmount();
            if (isMainCropDrop(drop.getType())) {
                if (hasHarvestBoost && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
                if (hasElvenArmor && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
            }
            double scaled = amount * multiplier;
            int base = (int) scaled;
            double frac = scaled - base;
            drop.setAmount(Math.max(1, base + (ThreadLocalRandom.current().nextDouble() < frac ? 1 : 0)));
        }

        // Auto-replant functionality
        if (isSneaking) {
            // Consume one seed from the drops for replanting
            Material seedMaterial = CropUtils.getSeedMaterial(block.getType());
            for (ItemStack drop : drops) {
                if (drop.getType() == seedMaterial) {
                    drop.setAmount(drop.getAmount() - 1);
                    break;
                }
            }

            for (ItemStack drop : drops) {
                if (drop.getAmount() > 0) {
                    block.getWorld().dropItemNaturally(block.getLocation(), drop);
                }
            }
            block.getWorld().playSound(block.getLocation(), Sound.BLOCK_CROP_BREAK, 1.3F, 2.0F);
            crop.setAge(0);

            McMMOPlayer mcmmoPlayer = EventUtils.getMcMMOPlayer(player);
            if (Objects.nonNull(mcmmoPlayer)) {
                HerbalismManager herbalismManager = new HerbalismManager(mcmmoPlayer);
                HashSet<Block> brokenBlocks = new HashSet<>();
                brokenBlocks.add(e.getBlock());
                herbalismManager.awardXPForPlantBlocks(brokenBlocks);
            }

            // The event is cancelled, so the crop must be reset even without an mcMMO profile or it would stay ripe
            block.setBlockData(crop);
        } else {
            // Non-sneaking crop destruction
            e.setCancelled(true);

            for (ItemStack drop : drops) {
                block.getWorld().dropItemNaturally(block.getLocation(), drop);
            }

            McMMOPlayer mcmmoPlayer = EventUtils.getMcMMOPlayer(player);
            if (Objects.nonNull(mcmmoPlayer)) {
                HerbalismManager herbalismManager = new HerbalismManager(mcmmoPlayer);
                HashSet<Block> brokenBlocks = new HashSet<>();
                brokenBlocks.add(e.getBlock());
                herbalismManager.awardXPForPlantBlocks(brokenBlocks);
            }
            block.setType(Material.AIR);
        }
    }

    /**
     * Handles scaling for non-Ageable crops (cactus, sugar cane, melon, pumpkin).
     * These have no maturity stage and no auto-replant behaviour.
     */
    private void handleNonAgeableCrop(BlockBreakEvent e, Player player, Block block) {
        // Player-placed blocks are not eligible
        if (!mcMMO.getChunkManager().isEligible(block)) {
            return;
        }

        // Award Farmer job pay and quest progress for naturally generated non-Ageable crops
        JobUtils.awardFarmerCropHarvest(player, block.getType());
        QuestUtils.progress(player, QuestTrigger.HARVEST, block.getType().name(), 1);

        e.setCancelled(true);

        ArrayList<ItemStack> drops = new ArrayList<>(block.getDrops(player.getInventory().getItemInMainHand()));
        Month month = AranarthUtils.getMonth();
        double multiplier = CropUtils.getCropYieldMultiplier(month, CropUtils.getSeedMaterial(block.getType()));
        boolean hasHarvestBoost = AranarthUtils.getServerBoosts().containsKey(Boost.HARVEST);
        boolean hasElvenArmor = AranarthUtils.isWearingArmorType(player, "elven");

        for (ItemStack drop : drops) {
            int amount = drop.getAmount();
            if (isMainCropDrop(drop.getType())) {
                if (hasHarvestBoost && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
                if (hasElvenArmor && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
            }
            double scaled = amount * multiplier;
            int base = (int) scaled;
            double frac = scaled - base;
            drop.setAmount(Math.max(1, base + (ThreadLocalRandom.current().nextDouble() < frac ? 1 : 0)));
        }

        for (ItemStack drop : drops) {
            block.getWorld().dropItemNaturally(block.getLocation(), drop);
        }

        McMMOPlayer mcmmoPlayer = EventUtils.getMcMMOPlayer(player);
        if (Objects.nonNull(mcmmoPlayer)) {
            HerbalismManager herbalismManager = new HerbalismManager(mcmmoPlayer);
            HashSet<Block> brokenBlocks = new HashSet<>();
            brokenBlocks.add(block);
            herbalismManager.awardXPForPlantBlocks(brokenBlocks);
        }

        block.setType(Material.AIR);
    }

    /**
     * Returns true if the drop is the main crop yield, not a seed-only item.
     * Harvest boost and Elven armor bonuses apply only to main crop drops.
     */
    private boolean isMainCropDrop(Material type) {
        return type != Material.WHEAT_SEEDS && type != Material.BEETROOT_SEEDS;
    }
}
