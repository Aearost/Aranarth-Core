package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.LifeRip;
import com.aearost.aranarthcore.event.mob.MountListener;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkPlayer;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Mount;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MountUtils;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.UUID;

/**
 * Handles preventing or adding custom logic to commands being executed by players.
 */
public class CommandOverrides {

    public void execute(PlayerCommandPreprocessEvent e) {
        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        String[] parts = e.getMessage().split(" ");

        if (!parts[0].equals("/afk")) {
            if (Objects.nonNull(aranarthPlayer.getAfkLocation())) {
                if (AranarthUtils.isAfk(aranarthPlayer)) {
                    Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), new Runnable() {
                        @Override
                        public void run() {
                            AranarthUtils.toggleAfkStatus(player.getUniqueId(), false);
                        }
                    }, 1);
                } else {
                    aranarthPlayer.setAfkLocation(null);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                }
            }
        }

        if (parts[0].equals("/plugins") || parts[0].equals("/pl")) {
            Plugin[] plugins = Bukkit.getPluginManager().getPlugins();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < plugins.length; i++) {
                if (i > 0) {
                    sb.append("&r, ");
                }
                sb.append(plugins[i].isEnabled() ? "&7" : "&c");
                sb.append(plugins[i].getName());
            }
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "plugins.list", "count", plugins.length, "list", sb)));
            e.setCancelled(true);
            return;
        }

        // The vanilla /give runs on the other server when the target is online there
        if ((parts[0].equalsIgnoreCase("/give") || parts[0].equalsIgnoreCase("/minecraft:give"))
                && parts.length >= 3 && player.hasPermission("minecraft.command.give")
                && !parts[1].startsWith("@") && Objects.isNull(Bukkit.getPlayerExact(parts[1])) && NetworkManager.isActive()) {
            NetworkPlayer remote = NetworkManager.getInstance().getRemoteRoster().values().stream()
                    .filter(np -> np.getUsername().equalsIgnoreCase(parts[1]))
                    .findFirst().orElse(null);
            if (Objects.nonNull(remote)) {
                e.setCancelled(true);
                // Everything after the player's name, kept whole so item components are passed on unchanged
                String arguments = e.getMessage().split(" ", 3)[2];
                NetworkManager.getInstance().publishVanillaGive(remote.getUuid(), arguments);

                // Components can contain spaces, so the quantity is only ever the last argument
                String quantity = "1";
                if (parts.length >= 4 && parts[parts.length - 1].matches("\\d+")) {
                    quantity = parts[parts.length - 1];
                }
                String itemName = parts[2].split("[\\[{]")[0].replace("minecraft:", "");
                AranarthPlayer targetAranarthPlayer = AranarthUtils.getPlayer(remote.getUuid());
                String nickname = Objects.nonNull(targetAranarthPlayer) ? targetAranarthPlayer.getNickname() : remote.getUsername();
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "give.remote_success",
                        "player", nickname, "quantity", quantity, "item", itemName)));
                return;
            }
        }

        if (!player.hasPermission("aranarth.whisper")) {
            if (parts[0].equals("/w")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                e.setCancelled(true);
                return;
            }
        }

        // Prevent the command entirely
        if (parts[0].equals("/time") && AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            if (!player.hasPermission("aranarth.time")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "commands.use_ac_time")));
            }
            e.setCancelled(true);
            return;
        }

        // Architects can only change their own game mode, and only in architect mode in spawn and the non-Survival worlds
        if ((parts[0].equalsIgnoreCase("/gamemode") || parts[0].equalsIgnoreCase("/minecraft:gamemode"))
                && !AranarthUtils.hasUnrestrictedGameMode(player)) {
            boolean isTargetingOther = parts.length > 2 && !parts[2].equalsIgnoreCase(player.getName()) && !parts[2].equals("@s");
            if (isTargetingOther || !aranarthPlayer.isInArchitectMode()
                    || !AranarthUtils.canArchitectChangeGameMode(player.getWorld().getName())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                e.setCancelled(true);
                return;
            }
        }

        // Prevent the command entirely
        if (parts[0].equals("/me")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            e.setCancelled(true);
            return;
        }

        // Prevent table commands (and their aliases) in the arena world unless in admin mode
        if (player.getWorld().getName().equalsIgnoreCase("arena") && !aranarthPlayer.isInAdminMode()) {
            PluginCommand pluginCommand = Bukkit.getPluginCommand(parts[0].substring(1).toLowerCase());
            if (Objects.nonNull(pluginCommand) && "aranarth.tables".equals(pluginCommand.getPermission())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "arena.no_tables")));
                e.setCancelled(true);
                return;
            }
        }

        // Adding and removing the sub-elements upon changing element without relogging
        if (parts[0].startsWith("/b")) {
            if (parts[0].equalsIgnoreCase("/b") || parts[0].toLowerCase().startsWith("/bend")) {
                if (parts.length > 1) {
                    if (parts[1].equalsIgnoreCase("ch") || parts[1].equalsIgnoreCase("choose")) {
                        // Player executing this in the arena world prevents sub-elements from being removed when changing world
                        if (!player.getWorld().getName().equalsIgnoreCase("arena")) {
                            PermissionUtils.evaluatePlayerPermissions(player);
                        }
                        // Saints always get their element change cooldown reset
                        if (player.hasPermission("aranarth.element.cooldown")) {
                            BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
                            if (Objects.nonNull(bendingPlayer)) {
                                bendingPlayer.removeCooldown("ChooseElement");
                            }
                        }
                        // Dismiss any active mount as the new element may have a different mount
                        dismissActiveMountIfPresent(player);
                        // Strip any LifeRip health bonus
                        LifeRip.resetCasterGain(player);
                    }
                }
            }
        }
    }

    private void dismissActiveMountIfPresent(Player player) {
        UUID mountId = MountUtils.getActiveMountEntityUUID(player.getUniqueId());
        if (Objects.isNull(mountId)) {
            return;
        }

        String[] info = MountUtils.getActiveMountInfo(mountId);
        Entity entity = Bukkit.getEntity(mountId);

        if (entity instanceof LivingEntity mount) {
            if (Objects.nonNull(info)) {
                Mount mountData = MountUtils.get(player.getUniqueId(), info[1]);
                if (Objects.nonNull(mountData)) {
                    mountData.setCurrentHealth(mount.getHealth());
                }
            }
            MountListener ml = MountListener.getInstance();
            if (Objects.nonNull(ml)) {
                ml.cleanupMountPublic(mountId);
            }
            mount.eject();
            mount.remove();
        } else {
            MountUtils.unregisterActive(mountId);
        }

        if (Objects.nonNull(info)) {
            String displayName = MountUtils.getDisplayName(player.getUniqueId(), info[1]);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mount.returned", "mount", MountUtils.getElementColor(info[1]) + displayName)));
        }
    }
}
