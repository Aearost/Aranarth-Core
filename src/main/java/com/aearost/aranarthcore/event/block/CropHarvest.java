package com.aearost.aranarthcore.event.block;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Boost;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.gmail.nossr50.datatypes.player.McMMOPlayer;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.datatypes.skills.SubSkillType;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.skills.herbalism.HerbalismManager;
import com.gmail.nossr50.util.EventUtils;
import com.gmail.nossr50.util.ItemUtils;
import com.gmail.nossr50.util.Permissions;
import com.gmail.nossr50.util.random.ProbabilityUtil;
import com.gmail.nossr50.util.skills.ParticleEffectUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Allows for the full harvest of a crop and automatic re-plant.
 * Drop quantities are scaled by the current month's yield multiplier,
 * rounding up in warm months and down in cold months.
 * The re-plant is triggered by left-clicking on the crop while sneaking, or by mcMMO's Green Thumb and Green Terra when not sneaking.
 */
public class CropHarvest {

    private static final String REPLANTED_KEY = "green_thumb_replanted";
    private static final long REPLANT_PROTECTION_TICKS = 30L;

    /**
     * Handles the harvest of a crop, along with its drops, mcMMO experience, and re-plant.
     *
     * @param e The event.
     */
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

        // Some bending abilities cancel the sneak press, so player.isSneaking() can stay false while the key is held
        boolean isSneaking = AranarthUtils.isPhysicallySneaking(player.getUniqueId());

        // Prevent block destruction if sneaking (protects immature Ageable crops)
        if (isSneaking) {
            e.setCancelled(true);
        }

        // Only apply logic to fully grown crops
        if (!CropUtils.getIsMature(block)) {
            // Holding left-click would otherwise break the crop again right after Green Thumb re-plants it
            if (block.hasMetadata(REPLANTED_KEY)) {
                e.setCancelled(true);
            }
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

        for (ItemStack drop : drops) {
            int amount = drop.getAmount();
            if (isMainCropDrop(drop.getType())) {
                if (hasHarvestBoost && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
                amount += ElvenArmorUtils.getHarvestBonus(player);
            }
            double scaled = amount * multiplier;
            int base = (int) scaled;
            double frac = scaled - base;
            drop.setAmount(CropUtils.capVanillaHarvest(drop.getType(), Math.max(1, base + (ThreadLocalRandom.current().nextDouble() < frac ? 1 : 0))));
        }

        e.setCancelled(true);
        McMMOPlayer mcmmoPlayer = EventUtils.getMcMMOPlayer(player);
        boolean isGreenThumb = !isSneaking && Objects.nonNull(mcmmoPlayer) && rollGreenThumb(mcmmoPlayer, block.getType());
        boolean isReplanting = isSneaking || isGreenThumb;

        if (isReplanting) {
            // Consume one seed from the drops for replanting
            Material seedMaterial = CropUtils.getSeedMaterial(block.getType());
            for (ItemStack drop : drops) {
                if (drop.getType() == seedMaterial) {
                    drop.setAmount(drop.getAmount() - 1);
                    break;
                }
            }
        }

        for (ItemStack drop : drops) {
            if (drop.getAmount() > 0) {
                block.getWorld().dropItemNaturally(block.getLocation(), drop);
            }
        }

        // The experience is based on the ripe crop, so it must be awarded before the block changes
        if (Objects.nonNull(mcmmoPlayer)) {
            HerbalismManager herbalismManager = new HerbalismManager(mcmmoPlayer);
            HashSet<Block> brokenBlocks = new HashSet<>();
            brokenBlocks.add(block);
            herbalismManager.awardXPForPlantBlocks(brokenBlocks);
        }

        if (!isReplanting) {
            block.setType(Material.AIR);
            return;
        }

        block.getWorld().playSound(block.getLocation(), Sound.BLOCK_CROP_BREAK, 1.3F, 2.0F);
        crop.setAge(0);
        block.setBlockData(crop);

        if (isGreenThumb) {
            ParticleEffectUtils.playGreenThumbEffect(block.getLocation());
            protectReplantedCrop(block);
        }
    }

    /**
     * Determines whether mcMMO's Green Thumb re-plants the crop, which Green Terra guarantees.
     * mcMMO ignores the harvest because its event is cancelled, so its own checks and the Green Terra activation are repeated here.
     *
     * @param mcmmoPlayer The mcMMO profile of the player harvesting the crop.
     * @param cropType The block type of the crop.
     * @return True if the crop should be re-planted.
     */
    private boolean rollGreenThumb(McMMOPlayer mcmmoPlayer, Material cropType) {
        Player player = mcmmoPlayer.getPlayer();
        HerbalismManager herbalismManager = mcmmoPlayer.getHerbalismManager();
        if (herbalismManager.canActivateAbility()) {
            mcmmoPlayer.checkAbilityActivation(PrimarySkillType.HERBALISM);
        }

        ItemStack heldItem = player.getInventory().getItemInMainHand();
        boolean isValidTool = ItemUtils.isHoe(heldItem) || (cropType == Material.COCOA && ItemUtils.isAxe(heldItem));
        if (!isValidTool || !Permissions.greenThumbPlant(player, cropType) || !mcMMO.p.getGeneralConfig().isGreenThumbReplantableCrop(cropType)) {
            return false;
        }

        return herbalismManager.isGreenTerraActive() || ProbabilityUtil.isSkillRNGSuccessful(SubSkillType.HERBALISM_GREEN_THUMB, mcmmoPlayer);
    }

    /**
     * Prevents a crop that Green Thumb just re-planted from being broken for a short moment.
     *
     * @param block The re-planted crop.
     */
    private void protectReplantedCrop(Block block) {
        AranarthCore plugin = AranarthCore.getInstance();
        block.setMetadata(REPLANTED_KEY, new FixedMetadataValue(plugin, true));
        Bukkit.getScheduler().runTaskLater(plugin, () -> block.removeMetadata(REPLANTED_KEY, plugin), REPLANT_PROTECTION_TICKS);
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

        for (ItemStack drop : drops) {
            int amount = drop.getAmount();
            if (isMainCropDrop(drop.getType())) {
                if (hasHarvestBoost && ThreadLocalRandom.current().nextBoolean()) {
                    amount += 1;
                }
                amount += ElvenArmorUtils.getHarvestBonus(player);
            }
            double scaled = amount * multiplier;
            int base = (int) scaled;
            double frac = scaled - base;
            drop.setAmount(CropUtils.capVanillaHarvest(drop.getType(), Math.max(1, base + (ThreadLocalRandom.current().nextDouble() < frac ? 1 : 0))));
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
