package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.gui.GuiBrewBook;
import com.aearost.aranarthcore.items.brew.BrewRecipe;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BrewRecipeUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.QuestUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/**
 * Opens the player's Brew Book, showing all unlocked BreweryX recipes.
 * Also handles the council-only 'unlock' subcommand.
 */
public class CommandBrewBook implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("unlock")) {
            return handleUnlock(sender, args);
        }
        if (sender instanceof Player player) {
            new GuiBrewBook(player, 0).openGui();
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
        }
        return true;
    }

    private boolean handleUnlock(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.brewbook.unlock")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }
        }

        if (args.length < 3) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "brewbook unlock <player> <brew name>")));
            return true;
        }

        String targetName = args[1];
        UUID targetUuid = AranarthUtils.getUUIDFromUsername(targetName);
        if (Objects.isNull(targetUuid)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", targetName)));
            return true;
        }

        String brewName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        BrewRecipe recipe = null;
        for (BrewRecipe r : BrewRecipe.values()) {
            if (Objects.nonNull(r.getDisplayName()) && r.getDisplayName().equalsIgnoreCase(brewName)) {
                recipe = r;
                break;
            }
        }

        if (Objects.isNull(recipe)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "brew.recipe_not_found", "name", brewName)));
            return true;
        }

        if (BrewRecipeUtils.isUnlocked(targetUuid, recipe)) {
            sender.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(sender, "brew.already_unlocked_admin", "player", targetName, "recipe", recipe.getDisplayName())));
            return true;
        }

        BrewRecipeUtils.unlock(targetUuid, recipe.getId());

        AranarthPlayer targetAp = AranarthUtils.getPlayer(targetUuid);
        if (Objects.nonNull(targetAp)) {
            boolean questUpdated = QuestUtils.regenerateWeeklyQuestIfBrewReward(targetUuid, recipe.getId());
            if (questUpdated) {
                Player targetOnline = Bukkit.getPlayer(targetUuid);
                if (Objects.nonNull(targetOnline)) {
                    targetOnline.sendMessage(ChatUtils.chatMessage(Lang.getFor(targetOnline, "quest.weekly_reward_updated")));
                }
            }
        }

        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "brew.recipe_unlocked_admin", "recipe", recipe.getDisplayName(), "player", targetName)));
        Player targetOnline = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(targetOnline)) {
            targetOnline.sendMessage(ChatUtils.chatMessage(Lang.getFor(targetOnline, "brew.recipe_unlocked", "recipe", recipe.getDisplayName())));
            targetOnline.sendMessage(ChatUtils.chatMessage(Lang.getFor(targetOnline, "brew.use_brewbook")));
        }

        return true;
    }
}
