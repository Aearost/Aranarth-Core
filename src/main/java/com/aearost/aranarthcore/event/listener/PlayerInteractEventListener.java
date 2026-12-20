package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.block.BoneMealSapling;
import com.aearost.aranarthcore.event.block.BoneMealWood;
import com.aearost.aranarthcore.event.block.CauldronFillBottle;
import com.aearost.aranarthcore.event.block.CaveVineHarvest;
import com.aearost.aranarthcore.event.block.ChestSort;
import com.aearost.aranarthcore.event.block.ContainerInteract;
import com.aearost.aranarthcore.event.block.CrateOpen;
import com.aearost.aranarthcore.event.block.DoubleDoorOpen;
import com.aearost.aranarthcore.event.block.DragonHeadClick;
import com.aearost.aranarthcore.event.block.EnderChestOpenPrevent;
import com.aearost.aranarthcore.event.block.FletchingTableClick;
import com.aearost.aranarthcore.event.block.HoeTillArea;
import com.aearost.aranarthcore.event.block.LightLevelCycle;
import com.aearost.aranarthcore.event.block.LogWoodStripPrevent;
import com.aearost.aranarthcore.event.block.MangroveRootShear;
import com.aearost.aranarthcore.event.block.ShulkerBoxDye;
import com.aearost.aranarthcore.event.block.SignDye;
import com.aearost.aranarthcore.event.block.SingleDoorOpen;
import com.aearost.aranarthcore.event.block.StructureWraith;
import com.aearost.aranarthcore.event.block.SweetBerryHarvest;
import com.aearost.aranarthcore.event.block.WrenchInteract;
import com.aearost.aranarthcore.event.player.CouponRedeem;
import com.aearost.aranarthcore.event.player.EssenceTransfer;
import com.aearost.aranarthcore.event.player.ExpStore;
import com.aearost.aranarthcore.event.player.GluttonyEat;
import com.aearost.aranarthcore.event.player.GoatHornUse;
import com.aearost.aranarthcore.event.player.PlayerAutoReplenishSlot;
import com.aearost.aranarthcore.event.player.QuiverClick;
import com.aearost.aranarthcore.event.player.SawmillInteract;
import com.aearost.aranarthcore.event.player.ShopBulkTransaction;
import com.aearost.aranarthcore.event.player.ShopInteract;
import com.aearost.aranarthcore.event.player.ShulkerClick;
import com.aearost.aranarthcore.event.player.ShulkerDump;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.DominionLevelUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.ElvenArmorUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import com.aearost.aranarthcore.utils.FansRelicUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.GodAppleFragmentUtils;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.KnivesRelicUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.PastryUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.MusicInstrumentMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

public class PlayerInteractEventListener implements Listener {

    private final AranarthCore plugin;

    public PlayerInteractEventListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by a player interacting with blocks.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isBlockedInteraction(e)) {
            return;
        }

        // A relic twin can never be put into a block, such as a decorated pot or a shelf
        if (RelicTwinUtils.isOffHandTwinUse(e.getPlayer(), e.getHand())) {
            e.setCancelled(true);
            return;
        }
        // A player stunned by the Equalist Gauntlet can only eat and drink
        if (GauntletRelicUtils.handleStunnedInteract(e)) {
            return;
        }
        // Sneaking and right-clicking a ship's helm with an empty hand shows the build as a ship ready to launch
        if (ShipUtils.handleHelmClick(e)) {
            return;
        }
        // Off-hand rockets never boost Aang's Glider, as holding right-click is what keeps it open
        if (GliderRelicUtils.handleOffHandRocket(e)) {
            return;
        }
        // Holding right-click with the Equalist Gauntlet charges it
        GauntletRelicUtils.handleInteract(e);
        // Holding right-click with Aang's Glider in the air keeps it open
        GliderRelicUtils.handleInteract(e);
        FaeArmorUtils.eatMushroom(e);
        // An old God Apple Fragment or pastry that reached the hand without passing a migration is updated before it is used
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            GodAppleFragmentUtils.migrateItem(e.getItem());
            PastryUtils.migrateItem(e.getItem());
        }
        new GluttonyEat().execute(e);

        // Must run before any block interaction so the Essence never opens or uses the clicked block
        if (EssenceTransfer.isTransferAttempt(e)) {
            new EssenceTransfer().execute(e);
            return;
        }

        // Throwing knives is the only thing a right-click with Mai's Knives does
        if (KnivesRelicUtils.isKnives(e.getItem())) {
            KnivesRelicUtils.handleInteract(e);
            if (e.useItemInHand() == Event.Result.DENY) {
                return;
            }
        }
        // The grapple and the hook pull of Jet's Hook Swords
        if (HookSwordsRelicUtils.isHookSwords(e.getItem())) {
            HookSwordsRelicUtils.handleInteract(e);
            if (e.useItemInHand() == Event.Result.DENY) {
                return;
            }
        }
        // A right-click with Kyoshi's Fans swings the main-hand fan
        if (FansRelicUtils.isFans(e.getItem())) {
            FansRelicUtils.handleInteract(e);
        }
        // A right-click by the Blue Spirit with a sword in each hand swings the main-hand sword
        MaskRelicUtils.handleInteract(e);

        if (Objects.nonNull(e.getItem())) {
            if (e.getItem().getType().name().equals("LEATHER")) {
                new QuiverClick().execute(e);
            } else if (e.getItem().getType().name().contains("SHULKER_BOX")) {
                new ShulkerClick().execute(e);
            } else if (e.getItem().getType().name().equals("PAPER")) {
                new CouponRedeem().execute(e);
            } else if (e.getItem().hasItemMeta()) {
                if (e.getItem().getItemMeta() instanceof MusicInstrumentMeta) {
                    new GoatHornUse().execute(e);
                    return;
                }
            }
        }

        // Hoe used on till-able block - check 1 tick later
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK
                && Objects.nonNull(e.getItem())
                && e.getItem().getType().name().endsWith("_HOE")
                && Objects.nonNull(e.getClickedBlock())) {
            Block clickedBlock = e.getClickedBlock();
            Material type = clickedBlock.getType();
            if (type == Material.DIRT || type == Material.GRASS_BLOCK
                    || type == Material.DIRT_PATH || type == Material.COARSE_DIRT) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (clickedBlock.getType() == Material.FARMLAND) {
                        Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(clickedBlock.getChunk());
                        if (Objects.nonNull(dominion)) {
                            dominion.setCachedFarmlandCount(dominion.getCachedFarmlandCount() + 1);
                            DominionLevelUtils.reevaluateDominion(dominion);
                        }
                    }
                }, 1L);
            }
            // 3x3 till of dirt
            if (type == Material.DIRT || type == Material.GRASS_BLOCK) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> new HoeTillArea().execute(e), 1L);
            }
        }

        // Wrench must run before any other RIGHT_CLICK_BLOCK logic
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK
                && Objects.nonNull(e.getItem())
                && e.getItem().hasItemMeta()
                && e.getItem().getItemMeta().getPersistentDataContainer()
                .has(CustomKeys.WRENCH, PersistentDataType.STRING)) {
            new WrenchInteract().execute(e);
            return;
        }

        if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            new SawmillInteract().execute(e);
            if (e.isCancelled()) {
                return;
            }
            new PlayerAutoReplenishSlot().execute(e, plugin);
            new CauldronFillBottle().execute(e);
            new SweetBerryHarvest().execute(e);
            new CaveVineHarvest().execute(e);
            ElvenArmorUtils.markHoneyHarvest(e);
            new LogWoodStripPrevent().execute(e);
            new BoneMealSapling().execute(e);
            new BoneMealWood().execute(e);
            new SignDye().execute(e);
            new DragonHeadClick().execute(e);
            new MangroveRootShear().execute(e);
            new DoubleDoorOpen().execute(e);
            new EnderChestOpenPrevent().execute(e);
            new FletchingTableClick().execute(e);
            new StructureWraith().execute(e);
            new ShulkerBoxDye().execute(e);
            new ContainerInteract().execute(e);
            new ExpStore().execute(e);
            new CrateOpen().execute(e);
            new LightLevelCycle().execute(e);
        } else if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            new ShulkerDump().execute(e);
            new ChestSort().execute(e);
            new SingleDoorOpen().execute(e);
        } else if (e.getAction() == Action.RIGHT_CLICK_AIR) {
            new ExpStore().execute(e);
        }

        // Ensures the event is only called once
        if (e.getHand() == EquipmentSlot.HAND) {
            if (Objects.nonNull(e.getClickedBlock())) {
                new ShopInteract().execute(e);
                new ShopBulkTransaction().execute(e);
            }
        }
    }
}
