package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ReaperManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * On player death, captures all drops into a Reaper Inventory persisted in the database.
 */
public class PlayerReaperCapture {

    public void execute(PlayerDeathEvent e) {
        Player player = e.getEntity();

        // Only capture deaths in survival worlds - ignore arena and other non-survival worlds
        if (Objects.isNull(player.getWorld()) || !AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }

        // Soulbound armor negates all drops, so there is nothing to capture
        if (AranarthiumUtils.isWearingArmorType(player, "soulbound")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.nonNull(aranarthPlayer) && aranarthPlayer.isReaperDisabled()) {
            return;
        }

        // Dying while combat tagged drops the inventory at the death location with no Reaper option
        if (Objects.nonNull(aranarthPlayer) && !aranarthPlayer.getCombatLogTime().isEmpty()) {
            return;
        }

        List<ItemStack> drops = e.getDrops();

        if (drops.isEmpty()) {
            return;
        }

        ItemStack[] dropsArray = drops.toArray(new ItemStack[0]);
        drops.clear();

        String dropsB64;
        try {
            dropsB64 = ItemUtils.itemStackArrayToBase64(dropsArray);
        } catch (IllegalStateException ex) {
            AranarthCore.getInstance().getLogger().warning("Failed to serialize reaper drops for " + player.getName() + ": " + ex.getMessage());
            return;
        }

        long deathTime = System.currentTimeMillis();
        Location deathLocation = player.getLocation();
        String deathWorld = Objects.nonNull(deathLocation.getWorld()) ? deathLocation.getWorld().getName() : "world";
        double deathX = deathLocation.getX();
        double deathY = deathLocation.getY();
        double deathZ = deathLocation.getZ();
        // Both servers have worlds with the same names, so the server is needed to know where the death was
        String deathServer = AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");

        ReaperManager.put(player.getUniqueId(), dropsB64, deathTime, deathWorld, deathX, deathY, deathZ, deathServer);
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            if (Objects.nonNull(DatabaseManager.getInstance())) {
                DatabaseManager.getInstance().upsertReaperInventory(player.getUniqueId(), dropsB64, deathTime, deathWorld, deathX, deathY, deathZ, deathServer);
            }
        });

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () ->
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "reaper.purchase_back"))), 1L);
    }
}
