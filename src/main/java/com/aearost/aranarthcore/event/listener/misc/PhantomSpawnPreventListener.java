package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.destroystokyo.paper.event.entity.PhantomPreSpawnEvent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class PhantomSpawnPreventListener implements Listener {

    public PhantomSpawnPreventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Prevents phantoms from spawning in non-overworld dimensions, when the target is wearing Fae Aranarthium or when the
     * target is a visitor on the SMP.
     */
    @EventHandler
    public void onPhantomPreSpawn(PhantomPreSpawnEvent e) {
        if (e.getSpawnLocation().getWorld().getEnvironment() != World.Environment.NORMAL) {
            e.setCancelled(true);
            return;
        }
        if (e.getSpawningEntity() instanceof Player player && AranarthUtils.isWearingArmorType(player, "fae")) {
            e.setCancelled(true);
            return;
        }
        // Visitors on the SMP cannot sleep, so they would otherwise bring phantoms down on everyone around them
        if (e.getSpawningEntity() instanceof Player player && SmpVisitorUtils.isVisitor(player)) {
            e.setCancelled(true);
        }
    }
}
