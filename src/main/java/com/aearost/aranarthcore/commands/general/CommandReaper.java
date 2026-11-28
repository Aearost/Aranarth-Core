package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.gui.GuiReaper;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.ReaperManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Opens the Reaper Inventory GUI, allowing the player to purchase back items lost on their last death.
 */
public class CommandReaper implements CommandExecutor {

    // 24 hours in milliseconds
    private static final long EXPIRY_MS = 24L * 60 * 60 * 1000;
    private static final long CACHE_GRACE_MS = 10_000L;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            // The database is the only copy both servers share, so it decides whether a Reaper
            // Inventory still exists. The local cache only covers the moment right after a death,
            // before the database write has landed.
            String[] cached = ReaperManager.get(player.getUniqueId());
            String[] loaded;
            if (DatabaseManager.isActive()) {
                loaded = DatabaseManager.getInstance().loadReaperInventory(player.getUniqueId());
                if (Objects.isNull(loaded) && Objects.nonNull(cached) && System.currentTimeMillis() - Long.parseLong(cached[1]) < CACHE_GRACE_MS) {
                    loaded = cached;
                } else if (Objects.isNull(loaded) && Objects.nonNull(cached)) {
                    ReaperManager.remove(player.getUniqueId());
                }
            } else {
                loaded = cached;
            }
            String[] finalData = loaded;

            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                if (Objects.isNull(finalData)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "reaper.no_inventory")));
                    return;
                }

                long deathTime = Long.parseLong(finalData[1]);
                if (System.currentTimeMillis() - deathTime > EXPIRY_MS) {
                    ReaperManager.remove(player.getUniqueId());
                    Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                            DatabaseManager.getInstance().deleteReaperInventory(player.getUniqueId()));
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "reaper.expired")));
                    return;
                }

                ItemStack[] drops;
                try {
                    drops = ItemUtils.itemStackArrayFromBase64(finalData[0]);
                } catch (IOException e) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "reaper.load_failed")));
                    AranarthCore.getInstance().getLogger().warning("Failed to deserialize reaper drops for " + player.getName() + ": " + e.getMessage());
                    return;
                }

                // Parse death location - fall back to player's current location for old entries without location data
                Location deathLocation = player.getLocation();
                boolean deathLocationKnown = false;
                // Both servers have worlds with the same names, so the death must also have been on this server
                String thisServer = AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");
                boolean diedOnThisServer = finalData.length < 7 || Objects.isNull(finalData[6]) || finalData[6].equals(thisServer);
                if (diedOnThisServer && finalData.length >= 6 && Objects.nonNull(finalData[2]) && !finalData[2].isEmpty()) {
                    World deathWorld = Bukkit.getWorld(finalData[2]);
                    if (Objects.nonNull(deathWorld)) {
                        try {
                            double x = Double.parseDouble(finalData[3]);
                            double y = Double.parseDouble(finalData[4]);
                            double z = Double.parseDouble(finalData[5]);
                            deathLocation = new Location(deathWorld, x, y, z);
                            deathLocationKnown = true;
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }

                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                double cost = getReaperCost(aranarthPlayer.getRank());

                GuiReaper gui = new GuiReaper(player, drops, cost, deathTime, deathLocation, deathLocationKnown, finalData);
                gui.openGui(player);
            });
        });

        return true;
    }

    /**
     * Returns the flat reaper cost for the given rank (0-8), read from config under economy.reaper-costs.
     */
    public static double getReaperCost(int rank) {
        List<Double> costs = AranarthCore.getInstance().getConfig().getDoubleList("economy.reaper-costs");
        if (Objects.nonNull(costs) && rank < costs.size()) {
            return costs.get(rank);
        }
        // Fallback defaults if config entry is missing
        double[] defaults = {500, 2000, 5000, 15000, 30000, 100000, 400000, 700000, 1000000};
        return rank < defaults.length ? defaults[rank] : defaults[defaults.length - 1];
    }
}
