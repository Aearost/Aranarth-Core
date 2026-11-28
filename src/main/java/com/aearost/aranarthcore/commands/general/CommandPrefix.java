package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.gui.GuiPrefix;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Allows players to choose whether everyone's council, saint, and rank prefixes are displayed
 * to them as full text, a single letter, or a symbol. This only changes what the player sees.
 */
public class CommandPrefix implements CommandExecutor {

    private static final String USAGE = "prefix <council|saint|rank> <full|short|symbol>";

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        if (args.length == 0) {
            new GuiPrefix(player).openGui();
            return true;
        }

        PrefixStyle style = args.length >= 2 ? PrefixStyle.fromString(args[1], null) : null;
        String type = args[0].toLowerCase();
        if (Objects.isNull(style) || !(type.equals("council") || type.equals("saint") || type.equals("rank"))) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", USAGE)));
            return true;
        }

        applyStyle(player, type, style);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "prefix.updated",
                "type", type, "style", style.name().toLowerCase())));
        player.sendMessage(ChatUtils.translateToColor(Lang.getFor(player, "prefix.preview",
                "preview", ChatUtils.formatChatPrefix(player, player))));
        return true;
    }

    /**
     * Applies a prefix style to the player, then persists and syncs it across servers.
     *
     * @param player The player whose prefix style is being changed.
     * @param type The prefix type, being council, saint, or rank.
     * @param style The new style of the prefix type.
     */
    public static void applyStyle(Player player, String type, PrefixStyle style) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        switch (type) {
            case "council" -> aranarthPlayer.setCouncilPrefixStyle(style);
            case "saint" -> aranarthPlayer.setSaintPrefixStyle(style);
            default -> aranarthPlayer.setRankPrefixStyle(style);
        }
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        // Immediately re-sends every tab name to this player in their new styles
        AranarthUtils.updateTab();
        // Immediately persist to MySQL so the styles are not reverted on the next join or server transfer
        if (DatabaseManager.isActive()) {
            String toggleJson = PersistenceUtils.buildPlayerToggleJson(player.getUniqueId());
            if (Objects.nonNull(toggleJson)) {
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () ->
                        DatabaseManager.getInstance().savePlayerToggles(player.getUniqueId(), toggleJson));
            }
        }
        // Keeps the other server's copy of the player in sync so the styles carry over on a server transfer
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishPrefixUpdate(player.getUniqueId(), aranarthPlayer.getEncodedPrefixStyles());
        }
    }
}
