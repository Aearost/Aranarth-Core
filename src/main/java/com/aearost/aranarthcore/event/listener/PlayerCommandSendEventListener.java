package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

import java.util.Objects;
import java.util.Set;

/**
 * Filters the command list sent to each player so that only commands they have
 * permission to use appear in tab completion.
 */
public class PlayerCommandSendEventListener implements Listener {

    private static final Set<String> HIDDEN_ALIASES = Set.of("keyclaim", "aranarthcore:keyclaim");

    public PlayerCommandSendEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onPlayerCommandSend(PlayerCommandSendEvent event) {
        Player player = event.getPlayer();
        event.getCommands().removeIf(label -> {
            // Old command names kept as aliases so they still work, but no longer suggested
            if (HIDDEN_ALIASES.contains(label)) {
                return true;
            }
            Command command = Bukkit.getCommandMap().getCommand(label);
            if (Objects.isNull(command)) {
                return false;
            }
            // testPermissionSilent defers to the owning plugin's own permission logic, which is required
            // for WorldEdit since its commands store ';'-joined nodes and rely on worldedit.* wildcards
            return !command.testPermissionSilent(player);
        });
    }
}
