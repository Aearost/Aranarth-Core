package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicDestroyCause;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.gui.GuiRelics;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.RelicUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Allows the player to browse the Avatar relics, and admins to give, take, destroy and unlock them.
 */
public class CommandRelic implements CommandExecutor {

    /** The admin subcommands, which need {@code aranarth.relic.admin}. */
    public static final List<String> ADMIN_SUBCOMMANDS = List.of("give", "take", "destroy", "setowner", "unlock", "resetunlock", "progress",
            "refill");

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        boolean isAdmin = sender.hasPermission("aranarth.relic.admin");
        if (args.length > 0 && isAdmin && ADMIN_SUBCOMMANDS.contains(args[0].toLowerCase())) {
            runAdminSubcommand(sender, args);
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
        if (!player.hasPermission("aranarth.relic")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
            return true;
        }

        UUID targetUuid = player.getUniqueId();
        if (args.length > 0) {
            // A player whose name is also a subcommand is still reachable with /relic player <name>
            String name = args[0].equalsIgnoreCase("player") && args.length > 1 ? args[1] : args[0];
            targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(name);
            if (Objects.isNull(targetUuid)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.not_found", "name", name)));
                return true;
            }
        }
        new GuiRelics(player, targetUuid).openGui();
        return true;
    }

    /**
     * Runs one of the admin subcommands. Actions on a player who is online on the other server are run there.
     */
    private void runAdminSubcommand(CommandSender sender, String[] args) {
        String subcommand = args[0].toLowerCase();
        switch (subcommand) {
            case "destroy" -> destroy(sender, args);
            case "setowner" -> setOwner(sender, args);
            case "refill" -> runOnPlayer(sender, args, 2, null);
            default -> runTypedAction(sender, subcommand, args);
        }
    }

    private void destroy(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendUsage(sender, args[0]);
            return;
        }
        Relic relic = RelicUtils.findRelic(args[1]);
        if (Objects.isNull(relic) || relic.isDestroyed()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_unknown_id", "id", args[1])));
            return;
        }

        log(sender, "destroyed relic " + relic.getId() + " (" + relic.getType().getCommandName() + ")");
        RelicUtils.destroy(relic, RelicDestroyCause.ADMIN);
    }

    private void setOwner(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendUsage(sender, args[0]);
            return;
        }
        Relic relic = RelicUtils.findRelic(args[1]);
        if (Objects.isNull(relic) || relic.isDestroyed()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_unknown_id", "id", args[1])));
            return;
        }
        UUID ownerUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[2]);
        if (Objects.isNull(ownerUuid)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[2])));
            return;
        }

        RelicUtils.setOwner(relic, ownerUuid);
        log(sender, "set the owner of relic " + relic.getId() + " (" + relic.getType().getCommandName() + ") to " + args[2]);
        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_done")));
    }

    /**
     * Runs a subcommand of the form {@code <player> <type> [value]}.
     */
    private void runTypedAction(CommandSender sender, String subcommand, String[] args) {
        int neededArgs = subcommand.equals("progress") ? 4 : 3;
        if (args.length < neededArgs) {
            sendUsage(sender, args[0]);
            return;
        }
        RelicType type = RelicType.fromId(args[2]);
        if (Objects.isNull(type)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_unknown_type", "type", args[2])));
            return;
        }
        if (!subcommand.equals("progress")) {
            runOnPlayer(sender, args, neededArgs, type);
            return;
        }

        try {
            double value = Double.parseDouble(args[3]);
            if (value < 0 || Double.isNaN(value) || Double.isInfinite(value)) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ignored) {
            // Shown as a usage error rather than a stack trace
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_invalid_number", "value", args[3])));
            return;
        }
        runOnPlayer(sender, args, neededArgs, type);
    }

    /**
     * Runs the action on the target: here if they are online here or offline, otherwise on the server they are on.
     */
    private void runOnPlayer(CommandSender sender, String[] args, int neededArgs, RelicType type) {
        if (args.length < neededArgs) {
            sendUsage(sender, args[0]);
            return;
        }
        String subcommand = args[0].toLowerCase();
        UUID targetUuid = AranarthUtils.getUUIDFromUsernameOrNickname(args[1]);
        if (Objects.isNull(targetUuid)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", args[1])));
            return;
        }

        Player target = Bukkit.getPlayer(targetUuid);
        boolean isOnOtherServer = Objects.isNull(target) && NetworkManager.isActive()
                && Objects.nonNull(NetworkManager.getInstance().getRemotePlayer(targetUuid));
        String argument = Objects.isNull(type) ? "" : type.getId();
        if (subcommand.equals("progress")) {
            argument = argument + ":" + args[3];
        }
        log(sender, "ran /relic " + String.join(" ", args));

        // Resetting only changes stored progress, so it never needs the player
        if (subcommand.equals("resetunlock")) {
            RelicMissionUtils.resetUnlock(targetUuid, type);
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_done")));
            return;
        }
        if (isOnOtherServer && !subcommand.equals("take")) {
            NetworkManager.getInstance().publishRelicAdmin(subcommand, targetUuid, argument, sender.getName());
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_sent")));
            return;
        }
        if (Objects.isNull(target) && (subcommand.equals("give") || subcommand.equals("take") || subcommand.equals("refill"))) {
            String key = isOnOtherServer ? "relic.admin_take_other_server" : "relic.admin_not_online";
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, key, "player", args[1])));
            return;
        }

        switch (subcommand) {
            case "give" -> {
                String key = RelicMissionUtils.giveRelic(target, type) ? "relic.admin_done" : "relic.admin_inventory_full";
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, key, "player", args[1])));
            }
            case "take" -> take(sender, target, type);
            case "refill" -> sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_refilled", "count",
                    RelicMissionUtils.refillKnives(target))));
            case "unlock" -> unlock(sender, targetUuid, target, type);
            case "progress" -> {
                RelicMissionUtils.setProgress(targetUuid, type, Double.parseDouble(args[3]));
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_done")));
            }
            default -> sendUsage(sender, subcommand);
        }
    }

    /**
     * Moves the first relic of the type from the target's inventory into the admin's.
     */
    private void take(CommandSender sender, Player target, RelicType type) {
        if (!(sender instanceof Player admin)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return;
        }
        if (!RelicUtils.isInventoryAvailable(target) || !RelicUtils.isInventoryAvailable(admin) || admin.getInventory().firstEmpty() == -1) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_inventory_full", "player", admin.getName())));
            return;
        }

        ItemStack taken = RelicUtils.takeRelic(target, type);
        if (Objects.isNull(taken)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_not_holding", "player", target.getName(),
                    "relic", Lang.getFor(sender, type.getNameKey()))));
            return;
        }
        admin.getInventory().addItem(taken);
        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "relic.admin_taken", "relic", Lang.getFor(sender, type.getNameKey()))));
    }

    private void unlock(CommandSender sender, UUID targetUuid, Player target, RelicType type) {
        boolean isUnlocked;
        if (Objects.nonNull(target)) {
            isUnlocked = RelicMissionUtils.completeMission(target, type, false);
        } else {
            isUnlocked = !RelicUtils.getProgress(targetUuid, type).isUnlocked();
            if (isUnlocked) {
                RelicMissionUtils.setProgress(targetUuid, type, RelicMissionUtils.getTarget(type));
            }
        }
        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, isUnlocked ? "relic.admin_done" : "relic.admin_already_unlocked")));
    }

    /**
     * Tells the sender the right syntax of the subcommand they got wrong.
     */
    private void sendUsage(CommandSender sender, String subcommand) {
        String usage = switch (subcommand.toLowerCase()) {
            case "destroy" -> "relic destroy <id>";
            case "setowner" -> "relic setowner <id> <player>";
            case "progress" -> "relic progress <player> <relic> <value>";
            case "refill" -> "relic refill <player>";
            default -> "relic " + subcommand.toLowerCase() + " <player> <relic>";
        };
        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", usage)));
    }

    private void log(CommandSender sender, String action) {
        AranarthCore.getInstance().getLogger().info("[RELIC] " + sender.getName() + " " + action);
    }
}
