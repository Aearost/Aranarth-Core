package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.ExtendedColor;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Allows the player to view every color code, each shown in its own color and copied with a click.
 */
public class CommandColors implements CommandExecutor {

    /** The vanilla color codes in display order. */
    private static final String VANILLA_CODES = "0123456789abcdef";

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
        if (!player.hasPermission("aranarth.colors")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }

        Component hover = deserialize(ChatUtils.translateToColor(Lang.getFor(player, "colors.click_copy")));

        Component vanillaLine = deserialize(ChatUtils.chatMessage(Lang.getFor(player, "colors.vanilla")));
        for (char code : VANILLA_CODES.toCharArray()) {
            vanillaLine = vanillaLine.append(Component.text(" ")).append(buildCode(code, toHex(code), hover));
        }
        player.sendMessage(vanillaLine);

        Component extendedLine = deserialize(ChatUtils.chatMessage(Lang.getFor(player, "colors.hex")));
        ExtendedColor[] extendedColors = ExtendedColor.values();
        for (int i = 0; i < extendedColors.length; i++) {
            // Pairs are spaced further apart so the light and dark shades read as one group
            extendedLine = extendedLine.append(Component.text(i % 2 == 0 ? "  " : " "));
            extendedLine = extendedLine.append(buildCode(extendedColors[i].getCode(), extendedColors[i].getHex(), hover));
        }
        if (!player.hasPermission("aranarth.chat.gradient")) {
            extendedLine = extendedLine.append(Component.text(" "))
                    .append(deserialize(ChatUtils.translateToColor(Lang.getFor(player, "colors.hex_locked"))));
        }
        player.sendMessage(extendedLine);

        player.sendMessage(deserialize(ChatUtils.chatMessage(Lang.getFor(player, "colors.pairs_hint"))));
        return true;
    }

    /**
     * Builds the literal code (such as {@code &4}) shown in its own color, which copies the code when clicked.
     *
     * @param code The character that follows the {@code &}.
     * @param hex The color of the code, as {@code #RRGGBB}.
     * @param hover The text shown when hovering over the code.
     * @return The code component.
     */
    private Component buildCode(char code, String hex, Component hover) {
        String text = "&" + code;
        return Component.text(text)
                .color(TextColor.fromHexString(hex))
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.copyToClipboard(text));
    }

    private String toHex(char code) {
        return String.format("#%06X", ChatColor.getByChar(code).getColor().getRGB() & 0xFFFFFF);
    }

    private Component deserialize(String legacyText) {
        return LegacyComponentSerializer.legacySection().deserialize(legacyText);
    }
}
