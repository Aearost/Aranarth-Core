package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.enums.DrinkwareType;
import com.aearost.aranarthcore.enums.PastryType;
import com.aearost.aranarthcore.enums.SimonSaysTask;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.items.Drinkware;
import com.aearost.aranarthcore.items.Plate;
import com.aearost.aranarthcore.items.pastry.Pastry;
import com.aearost.aranarthcore.items.produce.FruitSapling;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.SchematicUtils;
import com.aearost.aranarthcore.utils.UnscrambleUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/**
 * Handles the auto complete functionality while using the /ac command.
 */
public class CommandACCompleter implements TabCompleter {

    private static final List<String> COUNCIL_OPTIONS = List.of(
            "admin", "architect", "ban", "broadcast", "clearchat", "dateset", "disable", "discordreload", "dominionrank",
            "enable", "fullsnow", "give", "home", "invsee", "invswap", "msg", "mute", "og", "perks", "punishments", "questnpc", "rankset",
            "reload", "resetquest", "schemtransfer", "spawnmob", "speed", "spy", "sudo", "time", "tp", "tpf", "tpw", "u", "unban", "unmute",
            "unscramble", "user", "vanish", "vpedit", "warn", "weather", "whereis", "worldevent"
    );

    private static final List<String> ITEM_NAMES;

    static {
        List<String> names = new ArrayList<>();
        String packagePath = "com/aearost/aranarthcore/items/";
        try {
            URL location = CommandACCompleter.class.getProtectionDomain().getCodeSource().getLocation();
            try (JarFile jar = new JarFile(new File(location.toURI()))) {
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String entryName = entries.nextElement().getName();
                    if (entryName.startsWith(packagePath) && entryName.endsWith(".class") && !entryName.contains("$")) {
                        String className = entryName.replace('/', '.').replace(".class", "");
                        try {
                            Class<?> clazz = Class.forName(className);
                            if (!clazz.isInterface() && !Modifier.isAbstract(clazz.getModifiers())) {
                                names.add(clazz.getSimpleName());
                            }
                        } catch (ClassNotFoundException ignored) {
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        // Produce, pastries, Plates and cups are one class each picked by type, so list each type instead of the classes
        names.remove(Produce.class.getSimpleName());
        names.remove(Pastry.class.getSimpleName());
        names.remove(ProduceType.class.getSimpleName());
        names.remove(ProduceType.Kind.class.getSimpleName());
        names.remove(FruitSapling.class.getSimpleName());
        names.remove(Plate.class.getSimpleName());
        names.remove(Drinkware.class.getSimpleName());
        names.addAll(ProduceType.getGiveNames());
        names.addAll(PastryType.getGiveNames());
        names.addAll(FruitSapling.getGiveNames());
        names.addAll(List.of("Plate", "PlateUnglazed", Plate.GIVE_OTHER));
        names.addAll(DrinkwareType.getGiveNames());
        Collections.sort(names);
        ITEM_NAMES = Collections.unmodifiableList(names);
    }

    private static final List<String> PERK_OPTIONS = List.of(
            "blacklist", "bluefire", "chat", "compressor", "discord",
            "homes", "inventory", "invisiblearmor", "itemframe", "itemname",
            "nickname", "prismaticfire", "randomizer", "shulker", "tables", "whitefire"
    );

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean isAuthorized = false;
        List<String> nonCouncilOptions = null;
        if (sender instanceof Player player) {
            isAuthorized = player.hasPermission("aranarth.ac");
            if (isAuthorized && !player.hasPermission("aranarth.ac.council")) {
                // Architects and OG players only see the sub-commands they can use
                nonCouncilOptions = new ArrayList<>();
                if (player.hasPermission("aranarth.architect")) {
                    nonCouncilOptions.add("architect");
                }
                if (player.hasPermission("aranarth.councilchat")) {
                    nonCouncilOptions.add("msg");
                }
                if (player.hasPermission("aranarth.schemtransfer")) {
                    nonCouncilOptions.add("schemtransfer");
                }
            }
        } else if (sender instanceof ConsoleCommandSender) {
            isAuthorized = true;
        }
        if (!isAuthorized) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Objects.nonNull(nonCouncilOptions) ? nonCouncilOptions : COUNCIL_OPTIONS, args[0]);
        }
        return councilArgs(sender, args);
    }

    /**
     * Provides completions for the second argument and beyond based on the sub-command.
     *
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return The list of completions to display.
     */
    private List<String> councilArgs(CommandSender sender, String[] args) {
        return switch (args[0].toLowerCase()) {
            case "resetquest" -> {
                if (args.length == 2) {
                    yield filterPlayers(args[1]);
                }
                if (args.length == 3) {
                    yield filter(List.of("daily", "weekly"), args[2]);
                }
                yield List.of();
            }
            case "user", "u" -> args.length == 2 ? filterPlayers(args[1]) : List.of();
            case "whereis", "give", "mute", "unmute", "ban", "unban", "invsee", "warn", "punishments", "perks",
                 "sudo" -> {
                if (args.length == 2) {
                    yield filterPlayers(args[1]);
                }
                yield switch (args[0].toLowerCase()) {
                    case "give" -> {
                        if (args.length == 4 && args[2].equals("EssenceBlank")) {
                            yield filter(List.of("0", "10", "30", "100"), args[3]);
                        }
                        // A dyed Plate takes its colour and an optional sherd motif instead of an amount
                        if (args.length == 4 && args[2].equals(Plate.GIVE_OTHER)) {
                            yield filter(Plate.getGiveColours(), args[3]);
                        }
                        if (args.length == 5 && args[2].equals(Plate.GIVE_OTHER)) {
                            yield filter(Plate.getGiveSherds(), args[4]);
                        }
                        if (args.length != 3) {
                            yield List.of();
                        }
                        List<String> giveItems = new ArrayList<>(ITEM_NAMES);
                        if (sender instanceof Player givePlayer) {
                            if (givePlayer.hasPermission("aranarth.give.coupon")) {
                                giveItems.add("Coupon10");
                                giveItems.add("Coupon30");
                                Collections.sort(giveItems);
                            }
                        }
                        yield filter(giveItems, args[2]);
                    }
                    case "mute", "ban" -> {
                        if (args.length == 3) {
                            yield args[2].isEmpty() ? List.of("1m", "1h", "1d", "1w", "-1") : List.of();
                        }
                        if (args.length == 4) {
                            yield args[3].isEmpty() ? List.of("reason") : List.of();
                        }
                        yield List.of();
                    }
                    case "warn" -> args[2].isEmpty() ? List.of("reason") : List.of();
                    case "punishments" -> {
                        if (args.length == 3) {
                            yield List.of("remove");
                        }
                        if (args.length == 4) {
                            yield args[3].isEmpty() ? List.of("number") : List.of();
                        }
                        yield List.of();
                    }
                    case "perks" -> args.length == 3 ? filter(PERK_OPTIONS, args[2]) : List.of();
                    case "sudo" -> args[2].isEmpty() ? List.of("command") : List.of();
                    default -> List.of();
                };
            }
            case "avatar" -> filter(List.of("set"), args[1]);
            case "broadcast" -> args[1].isEmpty() ? List.of("msg") : List.of();
            case "boosts" -> {
                if (args.length == 2) {
                    yield filter(List.of("add", "remove"), args[1]);
                }
                if (args.length == 3) {
                    yield new ArrayList<>(List.of("CHI", "HARVEST", "HUNTER", "MINER"));
                }
                if (args.length == 4) {
                    yield filterPlayers(args[3]);
                }
                yield List.of();
            }
            case "home" -> {
                if (args.length == 2) {
                    yield filterPlayers(args[1]);
                }
                if (args.length >= 3) {
                    OfflinePlayer homeTarget = Bukkit.getOfflinePlayer(AranarthUtils.getUUIDFromUsername(args[1]));
                    if (Objects.nonNull(homeTarget)) {
                        AranarthPlayer homeTargetAranarthPlayer = AranarthUtils.getPlayer(homeTarget.getUniqueId());
                        if (Objects.nonNull(homeTargetAranarthPlayer)) {
                            String query = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                            yield homeTargetAranarthPlayer.getHomes().stream()
                                    .map(h -> ChatUtils.stripColorFormatting(h.getName()))
                                    .filter(name -> query.isEmpty() || name.toLowerCase().startsWith(query.toLowerCase()))
                                    .collect(Collectors.toList());
                        }
                    }
                }
                yield List.of();
            }
            case "invswap" -> {
                if (args.length == 2) {
                    yield filter(List.of("ARENA", "CREATIVE", "SURVIVAL"), args[1]);
                }
                if (args.length == 3) {
                    yield filterPlayers(args[2]);
                }
                yield List.of();
            }
            case "og" -> {
                if (args.length == 2) {
                    yield filter(List.of("add", "remove"), args[1]);
                }
                if (args.length == 3) {
                    yield filterPlayers(args[2]);
                }
                yield List.of();
            }
            case "dominionrank" -> {
                // Dominion names may contain spaces, so complete the name word by word, then the rank
                String typedName = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
                List<String> names = DominionUtils.getDominions().stream()
                        .map(d -> ChatUtils.stripColorFormatting(d.getName()))
                        .toList();
                if (args.length >= 3 && names.stream().anyMatch(name -> name.equalsIgnoreCase(typedName))) {
                    yield filter(List.of("1", "2", "3", "4", "5"), args[args.length - 1]);
                }
                String prefix = args.length == 2 ? "" : typedName + " ";
                int wordIndex = args.length - 2;
                yield names.stream()
                        .filter(name -> name.toLowerCase().startsWith(prefix.toLowerCase()))
                        .map(name -> name.split(" "))
                        .filter(words -> words.length > wordIndex)
                        .map(words -> words[wordIndex])
                        .filter(word -> word.toLowerCase().startsWith(args[args.length - 1].toLowerCase()))
                        .distinct()
                        .collect(Collectors.toList());
            }
            case "questnpc" -> args.length == 2 ? filter(List.of("spawn", "remove"), args[1]) : List.of();
            case "schemtransfer" -> {
                if (sender instanceof Player player && !player.hasPermission("aranarth.schemtransfer")) {
                    yield List.of();
                }
                if (args.length == 2) {
                    yield filter(SchematicUtils.getSchematicNames(), args[1]);
                }
                if (args.length == 3) {
                    yield filter(List.of("override"), args[2]);
                }
                yield List.of();
            }
            case "unscramble" -> {
                if (args.length == 2) {
                    yield filter(List.of("add", "remove", "start"), args[1]);
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
                    yield filter(UnscrambleUtils.getWords(), args[2]);
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("start")) {
                    yield filter(Arrays.stream(ChatGameType.values()).map(ChatGameType::getCommandName).toList(), args[2]);
                }
                if (args.length == 4 && args[1].equalsIgnoreCase("start") && args[2].equalsIgnoreCase("simon_says")) {
                    yield filter(Arrays.stream(SimonSaysTask.values()).map(task -> task.name().toLowerCase(Locale.ROOT)).toList(), args[3]);
                }
                yield List.of();
            }
            case "vote" -> args.length == 2 ? filter(List.of("test"), args[1]) : List.of();
            case "vpedit" -> {
                if (args.length == 2) {
                    yield filterPlayers(args[1]);
                }
                if (args.length == 3) {
                    yield args[2].isEmpty() ? List.of("+10", "-10") : List.of();
                }
                yield List.of();
            }

            case "msg" -> args[1].isEmpty() ? List.of("message") : List.of();
            case "speed" -> args.length == 2 ? filter(List.of("1", "10"), args[1]) : List.of();
            case "time" -> args.length == 2 ? filter(List.of("day", "midnight", "night", "noon"), args[1]) : List.of();
            case "dateset" -> args.length == 2 ? filter(List.of("day", "month", "weekday", "year"), args[1]) : List.of();
            case "weather" -> {
                if (args.length == 2) {
                    yield filter(List.of("CLEAR", "DELAY", "DURATION", "RAIN", "THUNDER"), args[1]);
                }
                if (args.length == 3 && (args[1].equalsIgnoreCase("DURATION") || args[1].equalsIgnoreCase("DELAY"))) {
                    yield args[2].isEmpty() ? List.of("100", "1200", "6000") : List.of();
                }
                yield List.of();
            }
            case "tpw" -> {
                if (args.length == 2) {
                    yield Bukkit.getWorlds().stream()
                            .map(w -> w.getName())
                            .filter(name -> args[1].isEmpty() || name.toLowerCase().startsWith(args[1].toLowerCase()))
                            .collect(Collectors.toList());
                }
                yield List.of();
            }
            case "disable" -> {
                if (args.length == 2) {
                    yield filter(Bukkit.getWorlds().stream()
                            .map(World::getName)
                            .filter(name -> !AranarthUtils.isWorldDisabled(name))
                            .collect(Collectors.toList()), args[1]);
                }
                yield List.of();
            }
            case "enable" -> args.length == 2 ? filter(AranarthUtils.getDisabledWorlds(), args[1]) : List.of();
            case "tp", "tpf" -> {
                if (args.length == 2) {
                    yield List.of("username", "x");
                }
                if (args.length == 3) {
                    if (isOnlinePlayer(args[1])) {
                        List<String> options = new ArrayList<>();
                        if (args[0].equalsIgnoreCase("tp")) {
                            options.add("username");
                        }
                        options.add("x");
                        yield options;
                    }
                    yield List.of("y");
                }
                if (args.length == 4) {
                    if (isOnlinePlayer(args[1])) {
                        yield !isOnlinePlayer(args[2]) ? List.of("y") : List.of();
                    }
                    yield List.of("z");
                }
                if (args.length == 5) {
                    yield isOnlinePlayer(args[1]) ? List.of("z") : List.of("yaw");
                }
                if (args.length == 6) {
                    yield isOnlinePlayer(args[1]) ? List.of("yaw") : List.of("pitch");
                }
                if (args.length == 7) {
                    yield isOnlinePlayer(args[1]) ? List.of("pitch") : List.of();
                }
                yield List.of();
            }
            case "spawnmob" -> {
                if (args.length == 2) {
                    yield filter(Arrays.stream(CustomMobType.values()).map(Enum::name).collect(Collectors.toList()), args[1]);
                }
                boolean hasBaby = args.length == 3 && Arrays.stream(CustomMobType.values())
                        .anyMatch(type -> type.hasBaby() && type.name().equalsIgnoreCase(args[1]));
                yield hasBaby ? filter(List.of("baby"), args[2]) : List.of();
            }
            case "worldevent" -> {
                if (args.length == 2) {
                    List<String> eventNames = Arrays.stream(WorldEvent.values())
                            .map(Enum::name)
                            .collect(Collectors.toList());
                    yield filter(eventNames, args[1]);
                }
                if (args.length == 3) {
                    yield filter(List.of("1", "2", "3"), args[2]);
                }
                yield List.of();
            }
            default -> List.of();
        };
    }

    private static boolean isOnlinePlayer(String name) {
        if (Bukkit.getOnlinePlayers().stream().anyMatch(p -> p.getName().equalsIgnoreCase(name))) {
            return true;
        }
        if (NetworkManager.isActive()) {
            return NetworkManager.getInstance().getRemoteRoster().values().stream()
                    .anyMatch(np -> np.getUsername().equalsIgnoreCase(name));
        }
        return false;
    }

    private static List<String> filter(List<String> options, String input) {
        if (input.isEmpty()) {
            return new ArrayList<>(options);
        }
        return options.stream()
                .filter(s -> s.toLowerCase().startsWith(input.toLowerCase()))
                .collect(Collectors.toList());
    }

    private static List<String> filterPlayers(String input) {
        return AranarthUtils.getNetworkPlayerNames(input);
    }
}
