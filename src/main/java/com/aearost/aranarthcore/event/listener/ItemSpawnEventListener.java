package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.block.EssenceMagnetismBlockBreak;
import com.aearost.aranarthcore.event.block.TrialChamberLuck;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.DwarvenArmorUtils;
import com.aearost.aranarthcore.utils.FansRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.GodAppleFragmentUtils;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.PastryUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.MAGNETISM_TAG;

/**
 * Centralizes all logic to be called by an item being spawned.
 */
public class ItemSpawnEventListener implements Listener {

    public ItemSpawnEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        RelicTwinUtils.handleItemSpawn(e);
        if (e.isCancelled()) {
            return;
        }

        // Dropped vanilla berries, Apples, Melon Slices and Cookies are eaten as fast as the matching custom produce, and Cakes whole
        ItemStack food = e.getEntity().getItemStack();
        if (CropUtils.hasVanillaEatSpeed(food)) {
            CropUtils.applyVanillaEatSpeed(food);
            e.getEntity().setItemStack(food);
        } else if (GodAppleFragmentUtils.migrateItem(food) || PastryUtils.migrateItem(food)) {
            e.getEntity().setItemStack(food);
        }
        DwarvenArmorUtils.smeltDrop(e);
        if (CropUtils.hasSeasonalLore(e.getEntity().getItemStack())) {
            CropUtils.updateSeedLore(e.getEntity().getItemStack(), e.getLocation().getWorld());
        }

        // Tag any item spawning at an active magnetism break location so it can be pulled later.
        String toolId = EssenceMagnetismBlockBreak.getToolIdForSpawn(e.getLocation());
        if (Objects.nonNull(toolId)) {
            e.getEntity().getPersistentDataContainer().set(MAGNETISM_TAG, PersistentDataType.STRING, toolId);
        }

        new TrialChamberLuck().execute(e);
        GliderRelicUtils.handleItemSpawn(e.getEntity());
        FansRelicUtils.handleItemSpawn(e.getEntity());
        HookSwordsRelicUtils.handleItemSpawn(e.getEntity());
        MaskRelicUtils.handleItemSpawn(e.getEntity());
        RelicUtils.handleItemSpawn(e.getEntity());
    }
}
