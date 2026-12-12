package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.SoulboundArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.io.IOException;
import java.util.Objects;

/**
 * Overrides spawning behaviour in Survival and SMP worlds.
 */
public class RespawnSurvival {

    public void execute(PlayerRespawnEvent e) {
        Player player = e.getPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        try {
            AranarthUtils.switchInventory(player, player.getLocation().getWorld().getName(), player.getLocation().getWorld().getName());
        } catch (IOException ex) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error_changing_world")));
            return;
        }

        if (!e.isBedSpawn() && !e.isAnchorSpawn()) {
            String deathWorld = e.getPlayer().getLastDeathLocation().getWorld().getName();
            // SMP check must come first, as the SMP server's worlds are also named "world"
            if (AranarthUtils.isSmpWorld(deathWorld)) {
                e.setRespawnLocation(new Location(Bukkit.getWorld(AranarthCore.getSmpMainWorldName()), 0.5, 120, 3.5, 180, 0));
            } else if (deathWorld.startsWith("world") || deathWorld.startsWith("resource")) {
                e.setRespawnLocation(new Location(Bukkit.getWorld("spawn"), 0.5, 101, 0.5, 180, 0));
            }
        }

        // Never respawn in a world with another inventory (i.e a bed in a Creative plot), as the inventory would not be switched
        World respawnWorld = e.getRespawnLocation().getWorld();
        if (Objects.nonNull(respawnWorld) && !AranarthUtils.getInventoryGroup(respawnWorld.getName()).equals("world")) {
            if (AranarthCore.isSmpServer()) {
                e.setRespawnLocation(new Location(Bukkit.getWorld(AranarthCore.getSmpMainWorldName()), 0.5, 120, 3.5, 180, 0));
            } else {
                e.setRespawnLocation(new Location(Bukkit.getWorld("spawn"), 0.5, 101, 0.5, 180, 0));
            }
        }

        SoulboundArmorUtils.restoreOnRespawn(player);
    }
}
