package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PlotUtils;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows the player to set a home.
 */
public class CommandSethome implements CommandExecutor {

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
            if (args.length >= 1) {
                Location loc = AranarthUtils.getSafeTeleportLocation(player.getLocation());
                String worldName = Objects.isNull(loc) ? null : loc.getWorld().getName();
                boolean isOG = AranarthUtils.isOriginalPlayer(player.getUniqueId());
                // Plots are reached with /plot home instead
                if (Objects.nonNull(worldName) && PlotUtils.isPlotWorld(worldName)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.cannot_set_plots")));
                    return true;
                }
                if (Objects.isNull(worldName)
                        || worldName.equals("arena")
                        || worldName.startsWith("resource")
                        || (!isOG && PlotUtils.isSmpCreativeWorld(worldName))
                        || (!isOG && AranarthUtils.isSmpWorld(worldName))) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.cannot_set_here")));
                    return true;
                }

                // Construct the home name from args
                StringBuilder homeNameBuilder = new StringBuilder();
                for (int i = 0; i < args.length; i++) {
                    homeNameBuilder.append(args[i]);
                    if (i < args.length - 1) {
                        homeNameBuilder.append(" ");
                    }
                }
                String homeName = homeNameBuilder.toString();

                if (player.hasPermission("aranarth.chat.hex")) {
                    homeName = ChatUtils.translateHexPlayerColor(player, homeName, "aranarth.chat.gradient");
                } else if (player.hasPermission("aranarth.chat.color")) {
                    homeName = ChatUtils.playerColorChat(homeName);
                    if (Objects.isNull(homeName)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "nickname.no_permission_color")));
                        return true;
                    }
                }

                homeName = ChatUtils.removeSpecialCharacters(homeName);
                String strippedName = ChatUtils.stripColorFormatting(homeName);

                // Ensures that more than just color codes were entered
                if (strippedName.isEmpty()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.must_enter_name")));
                    return true;
                }

                // "Bed" is reserved for /home Bed
                if (AranarthUtils.isReservedHomeName(strippedName)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.reserved_name")));
                    return true;
                }

                // Replaces the existing home
                String homeNameToDelete = "";
                for (Home home : aranarthPlayer.getHomes()) {
                    if (ChatUtils.stripColorFormatting(home.getName()).equalsIgnoreCase(strippedName)) {
                        homeNameToDelete = home.getName();
                    }
                }

                // Only enforce the max home limit when adding a new home
                if (homeNameToDelete.isEmpty()) {
                    int playerMaxHomeCount = AranarthUtils.getMaxHomeNum(player);
                    if (aranarthPlayer.getHomes().size() >= playerMaxHomeCount) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.max_homes", "max", String.valueOf(playerMaxHomeCount))));
                        return true;
                    }
                }

                if (!homeNameToDelete.isEmpty()) {
                    AranarthUtils.deletePlayerHome(player, ChatUtils.stripColorFormatting(homeNameToDelete));
                }

                // Create the home at the computed surface location
                Home home = new Home(homeName, loc, Material.BARRIER);
                AranarthUtils.addPlayerHome(player, home);

                if (homeNameToDelete.isEmpty()) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.added", "name", homeName)));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.location_updated", "name", homeName)));
                }
                return true;
            } else {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "sethome <name>")));
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }
}
