package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.OutpostUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Handles the auto complete functionality while using the /dominion command.
 */
public class CommandDominionCompleter implements TabCompleter {

    private static final List<String> DOMINION_OPTIONS = List.of(
            "accept", "ally", "autoclaim", "balance", "buychunks", "claim", "conquer", "create",
            "defender", "deposit", "disband", "enemy", "food", "guide", "home", "info", "invite",
            "leave", "list", "map", "mapcolor", "msg", "neutral", "outpost", "rank", "region", "setrank",
            "rebel", "remove", "rename", "resources", "retreat", "sethome", "setleader",
            "surrender", "truce", "unclaim", "who", "withdraw"
    );

    private static final List<String> MAP_COLOR_OPTIONS = List.of(
            "white", "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow",
            "navy", "teal", "maroon", "purple", "orange", "grey", "dark_grey", "cyan", "magenta", "pink",
            "reset"
    );

    private static final List<String> OUTPOST_OPTIONS = List.of("create", "disband", "home", "rename", "sethome", "buychunks");

    private static final List<String> DOMINION_CHAT_TYPES = List.of("dominion", "ally", "truce", "allytruce");

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            if (isDominionAdmin(sender)) {
                List<String> adminOptions = new ArrayList<>(DOMINION_OPTIONS);
                adminOptions.add("add");
                adminOptions.add("onslaught");
                adminOptions.sort(String::compareTo);
                return filter(adminOptions, args[0]);
            }
            return filter(DOMINION_OPTIONS, args[0]);
        }
        return switch (args[0].toLowerCase()) {
            case "add" -> {
                if (!isDominionAdmin(sender)) {
                    yield List.of();
                }
                if (args.length == 2) {
                    yield filterPlayers(args[1]);
                }
                String query = String.join(" ", Arrays.copyOfRange(args, 2, args.length)).toLowerCase();
                yield DominionUtils.getDominions().stream()
                        .map(d -> ChatUtils.stripColorFormatting(d.getName()))
                        .filter(name -> name.toLowerCase().startsWith(query))
                        .collect(Collectors.toList());
            }
            case "onslaught" -> {
                if (!isDominionAdmin(sender)) {
                    yield List.of();
                }
                String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).toLowerCase();
                yield DominionUtils.getDominions().stream()
                        .map(d -> ChatUtils.stripColorFormatting(d.getName()))
                        .filter(name -> name.toLowerCase().startsWith(query))
                        .collect(Collectors.toList());
            }
            case "invite", "who" -> filterPlayers(args[1]);
            case "home" -> {
                if (sender instanceof Player player) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                    boolean isAdmin = Objects.nonNull(aranarthPlayer) && aranarthPlayer.isInAdminMode();

                    List<String> results = new ArrayList<>();

                    // Try every possible split point as outpost query
                    if (args.length >= 3) {
                        for (int split = 2; split < args.length; split++) {
                            String dominionPart = String.join(" ", Arrays.copyOfRange(args, 1, split));
                            Dominion target = DominionUtils.getDominions().stream()
                                    .filter(d -> ChatUtils.stripColorFormatting(d.getName()).equalsIgnoreCase(dominionPart))
                                    .findFirst().orElse(null);
                            if (Objects.isNull(target)) {
                                continue;
                            }

                            boolean canAccess = isAdmin;
                            if (!canAccess && Objects.nonNull(playerDominion)) {
                                DominionRank relationRank = DominionUtils.getRelationKey(playerDominion, target);
                                canAccess = target.getDominionPermissions().hasPermission(relationRank, DominionPermission.OUTPOST_HOME)
                                        || playerDominion.getConquered().contains(target.getLeader());
                            }
                            if (!canAccess) {
                                continue;
                            }

                            String outpostQuery = String.join(" ", Arrays.copyOfRange(args, split, args.length)).trim();
                            boolean lastArgEmpty = args[args.length - 1].isEmpty();
                            OutpostUtils.getDominionOutposts(target.getId()).stream()
                                    .map(o -> ChatUtils.stripColorFormatting(o.getName()))
                                    .filter(name -> {
                                        if (!outpostQuery.isEmpty() && !name.toLowerCase().startsWith(outpostQuery.toLowerCase())) {
                                            return false;
                                        }
                                        if (lastArgEmpty && name.equalsIgnoreCase(outpostQuery)) {
                                            return false;
                                        }
                                        return true;
                                    })
                                    .forEach(results::add);
                        }
                    }

                    // Always also suggest dominion names for the full typed query
                    String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                    Stream<String> dominionNames;
                    if (isAdmin) {
                        dominionNames = DominionUtils.getDominions().stream()
                                .map(d -> ChatUtils.stripColorFormatting(d.getName()));
                    } else if (Objects.nonNull(playerDominion)) {
                        Stream<String> alliedStream = DominionUtils.getDominions().stream()
                                .filter(d -> {
                                    DominionRank rel = DominionUtils.getRelationKey(playerDominion, d);
                                    return d.getDominionPermissions().hasPermission(rel, DominionPermission.HOME)
                                            || d.getDominionPermissions().hasPermission(rel, DominionPermission.OUTPOST_HOME);
                                })
                                .map(d -> ChatUtils.stripColorFormatting(d.getName()));
                        Stream<String> conqueredStream = playerDominion.getConquered().stream()
                                .map(DominionUtils::getPlayerDominion)
                                .filter(d -> Objects.nonNull(d))
                                .map(d -> ChatUtils.stripColorFormatting(d.getName()));
                        dominionNames = Stream.concat(alliedStream, conqueredStream).distinct();
                    } else {
                        dominionNames = Stream.empty();
                    }
                    dominionNames
                            .filter(name -> query.isEmpty() || name.toLowerCase().startsWith(query.toLowerCase()))
                            .forEach(results::add);

                    yield results.stream().distinct().collect(Collectors.toList());
                }
                yield List.of();
            }
            case "remove", "setleader" -> {
                if (sender instanceof Player player) {
                    Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                    if (Objects.nonNull(dominion)) {
                        yield dominion.getMembers().stream()
                                .map(uuid -> Bukkit.getOfflinePlayer(uuid).getName())
                                .filter(name -> Objects.nonNull(name) && (args[1].isEmpty() || name.toLowerCase().startsWith(args[1].toLowerCase())))
                                .collect(Collectors.toList());
                    }
                }
                yield List.of();
            }
            case "autoclaim" -> {
                if (args.length == 2) {
                    yield filter(List.of("region"), args[1]);
                }
                if (args[1].equalsIgnoreCase("region")) {
                    yield filterRegionNames(sender, args, 2);
                }
                yield List.of();
            }
            case "region", "r" -> {
                if (args.length == 2) {
                    yield filter(List.of("add", "claim", "create", "mapcolor", "private", "public", "remove", "rename", "unclaim"), args[1]);
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("mapcolor")) {
                    List<String> opts = new ArrayList<>(MAP_COLOR_OPTIONS);
                    if (sender.hasPermission("aranarth.chat.gradient")) {
                        opts.add("#RRGGBB");
                    }
                    yield filter(opts, args[2]);
                }
                // The region name after the color is optional
                if (args.length > 3 && args[1].equalsIgnoreCase("mapcolor")) {
                    yield filterRegionNames(sender, args, 3);
                }
                // Region names can be multiple words
                if (args.length > 3 && args[1].equalsIgnoreCase("claim")) {
                    yield filterRegionNames(sender, args, 2);
                }
                if (args.length == 3) {
                    String regionSub = args[1].toLowerCase();
                    if (sender instanceof Player player) {
                        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                        if (Objects.nonNull(dominion)) {
                            yield switch (regionSub) {
                                case "add", "remove" -> getRegionPlayerUuids(player, dominion).stream()
                                        .map(uuid -> Bukkit.getOfflinePlayer(uuid).getName())
                                        .filter(name -> Objects.nonNull(name) && (args[2].isEmpty() || name.toLowerCase().startsWith(args[2].toLowerCase())))
                                        .collect(Collectors.toList());
                                case "claim", "rename" -> dominion.getRegionMembers().keySet().stream()
                                        .filter(name -> args[2].isEmpty() || name.toLowerCase().startsWith(args[2].toLowerCase()))
                                        .collect(Collectors.toList());
                                case "create" -> args[2].isEmpty() ? List.of("name") : List.of();
                                default -> List.of();
                            };
                        }
                    }
                }
                yield List.of();
            }
            case "rank" -> {
                if (args.length == 2 && sender instanceof Player player) {
                    if (player.hasPermission("aranarth.dominion.admin")) {
                        yield filter(List.of("scan"), args[1]);
                    }
                }
                yield List.of();
            }
            case "setrank" -> {
                if (args.length == 2) {
                    if (sender instanceof Player player) {
                        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                        if (Objects.nonNull(dominion)) {
                            yield dominion.getMembers().stream()
                                    .map(uuid -> Bukkit.getOfflinePlayer(uuid).getName())
                                    .filter(name -> Objects.nonNull(name) && (args[1].isEmpty() || name.toLowerCase().startsWith(args[1].toLowerCase())))
                                    .collect(Collectors.toList());
                        }
                    }
                    yield List.of();
                }
                if (args.length == 3) {
                    yield filter(List.of("Newcomer", "Citizen", "Lieutenant"), args[2]);
                }
                yield List.of();
            }
            case "msg" -> filter(DOMINION_CHAT_TYPES, args[1]);
            case "disband" -> {
                if (sender instanceof Player player) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    if (Objects.nonNull(aranarthPlayer) && aranarthPlayer.isInAdminMode() && player.hasPermission("aranarth.dominion.admin")) {
                        String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                        yield DominionUtils.getDominions().stream()
                                .map(d -> ChatUtils.stripColorFormatting(d.getName()))
                                .filter(name -> query.isEmpty() || name.toLowerCase().startsWith(query.toLowerCase()))
                                .collect(Collectors.toList());
                    }
                }
                yield List.of();
            }
            case "info", "ally", "truce", "enemy", "neutral", "conquer", "surrender", "rebel", "retreat" -> {
                String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                yield DominionUtils.getDominions().stream()
                        .map(d -> ChatUtils.stripColorFormatting(d.getName()))
                        .filter(name -> query.isEmpty() || name.toLowerCase().startsWith(query.toLowerCase()))
                        .collect(Collectors.toList());
            }
            case "buychunks" -> args[1].isEmpty() ? List.of("amount") : List.of();
            case "create" -> {
                if (args.length == 2) {
                    List<String> opts = new ArrayList<>(List.of("name"));
                    if (sender.hasPermission("aranarth.chat.gradient")) {
                        opts.add("gradient");
                    }
                    if (sender.hasPermission("aranarth.chat.gradientbold")) {
                        opts.add("gradientbold");
                    }
                    yield filter(opts, args[1]);
                }
                if (args.length >= 3 && (args[1].equalsIgnoreCase("gradient") || args[1].equalsIgnoreCase("gradientbold"))) {
                    yield args[2].isEmpty() ? List.of("name") : List.of();
                }
                yield List.of();
            }
            case "rename" -> {
                if (args.length == 2) {
                    List<String> opts = new ArrayList<>(List.of("name"));
                    if (sender.hasPermission("aranarth.chat.gradient")) {
                        opts.add("gradient");
                    }
                    if (sender.hasPermission("aranarth.chat.gradientbold")) {
                        opts.add("gradientbold");
                    }
                    yield filter(opts, args[1]);
                }
                if (args.length >= 3 && (args[1].equalsIgnoreCase("gradient") || args[1].equalsIgnoreCase("gradientbold"))) {
                    yield args[2].isEmpty() ? List.of("name") : List.of();
                }
                yield List.of();
            }
            case "mapcolor" -> {
                if (args.length == 2) {
                    List<String> opts = new ArrayList<>(MAP_COLOR_OPTIONS);
                    if (sender.hasPermission("aranarth.chat.gradient")) {
                        opts.add("#RRGGBB");
                    }
                    yield filter(opts, args[1]);
                }
                yield List.of();
            }
            case "outpost" -> {
                if (args.length == 2) {
                    yield filter(OUTPOST_OPTIONS, args[1]);
                }
                if (args.length == 3) {
                    String sub = args[1].toLowerCase();
                    yield switch (sub) {
                        case "create", "rename" -> args[2].isEmpty() ? List.of("name") : List.of();
                        case "buychunks" -> args[2].isEmpty() ? List.of("amount") : List.of();
                        case "home", "disband" -> {
                            if (sender instanceof Player player) {
                                Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                                if (Objects.nonNull(dominion)) {
                                    String query = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                                    yield OutpostUtils.getDominionOutposts(dominion.getId()).stream()
                                            .map(o -> ChatUtils.stripColorFormatting(o.getName()))
                                            .filter(name -> query.isEmpty() || name.toLowerCase().startsWith(query.toLowerCase()))
                                            .collect(Collectors.toList());
                                }
                            }
                            yield List.of();
                        }
                        default -> List.of();
                    };
                }
                yield List.of();
            }
            default -> List.of();
        };
    }

    /**
     * Checks whether the sender may use admin-only Dominion sub-commands right now.
     *
     * @param sender The sender of the command.
     * @return True if the sender is a player in admin mode with {@code aranarth.dominion.admin}.
     */
    private static boolean isDominionAdmin(CommandSender sender) {
        if (!(sender instanceof Player player) || !player.hasPermission("aranarth.dominion.admin")) {
            return false;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isInAdminMode();
    }

    private static List<String> filter(List<String> options, String input) {
        if (input.isEmpty()) {
            return new ArrayList<>(options);
        }
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(input.toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * Suggests the player's Dominion region names, matching every argument from the given index onward as one name.
     */
    private static List<String> filterRegionNames(CommandSender sender, String[] args, int from) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(dominion)) {
            return List.of();
        }
        String query = String.join(" ", Arrays.copyOfRange(args, from, args.length)).toLowerCase();
        return dominion.getRegionMembers().keySet().stream()
                .filter(name -> name.toLowerCase().startsWith(query))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    /**
     * Provides the players that can be added to or removed from a region: the Dominion's members and its current region
     * guests, plus every online player while in the SMP, where anyone can be added as a guest.
     *
     * @param player The player completing the command.
     * @param dominion The player's Dominion.
     * @return The UUIDs of the players.
     */
    private static Set<UUID> getRegionPlayerUuids(Player player, Dominion dominion) {
        Set<UUID> uuids = new LinkedHashSet<>(dominion.getMembers());
        dominion.getRegionMembers().values().forEach(uuids::addAll);
        if (AranarthUtils.isSmpWorld(player.getWorld().getName())) {
            Bukkit.getOnlinePlayers().forEach(online -> uuids.add(online.getUniqueId()));
        }
        return uuids;
    }

    private static List<String> filterPlayers(String input) {
        return AranarthUtils.getNetworkPlayerNames(input);
    }
}
