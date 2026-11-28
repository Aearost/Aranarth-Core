package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiMctop;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.gmail.nossr50.api.exceptions.InvalidSkillException;
import com.gmail.nossr50.datatypes.database.PlayerStat;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.skills.SkillTools;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Opens a GUI showing the top players in a given mcMMO skill.
 */
public class CommandMctop implements CommandExecutor {

    private static final ExecutorService SKIN_EXECUTOR = Executors.newFixedThreadPool(8);

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        PrimarySkillType skill = null;
        if (args.length > 0 && !args[0].equalsIgnoreCase("overall")) {
            try {
                skill = PrimarySkillType.valueOf(args[0].toUpperCase());
            } catch (IllegalArgumentException e) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mctop.unknown_skill", "skill", args[0])));
                return true;
            }

            if (SkillTools.isChildSkill(skill)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mctop.child_skill", "skill", args[0])));
                return true;
            }
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        aranarthPlayer.setCurrentGuiPageNum(0);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);

        openGui(player, skill, 0);
        return true;
    }

    /**
     * Fetches the leaderboard of the input skill and the page number.
     */
    public static void openGui(Player player, @Nullable PrimarySkillType skill, int pageNum) {
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            List<PlayerStat> leaderboard = new ArrayList<>();
            try {
                leaderboard = mcMMO.getDatabaseManager().readLeaderboard(skill, pageNum + 1, 45);
            } catch (InvalidSkillException ignored) {
            }

            // Filter out players below the minimum level threshold or with null names
            int minLevel = (Objects.isNull(skill)) ? 100 : 25;
            leaderboard = leaderboard.stream()
                    .filter(stat -> stat.value() > minLevel)
                    .filter(stat -> Objects.nonNull(stat.playerName()))
                    .collect(Collectors.toList());

            // If the requested page is empty and it's not page 0, wrap to the first page
            if (leaderboard.isEmpty() && pageNum > 0) {
                openGui(player, skill, 0);
                return;
            }

            // Complete each player's profile in parallel
            List<PlayerStat> finalLeaderboard = leaderboard;
            List<CompletableFuture<Map.Entry<String, PlayerProfile>>> futures = new ArrayList<>();
            for (PlayerStat stat : finalLeaderboard) {
                futures.add(CompletableFuture.supplyAsync(() -> {
                    PlayerProfile profile = Bukkit.createProfile(null, stat.playerName());
                    profile.complete(true);
                    return Map.entry(stat.playerName(), profile);
                }, SKIN_EXECUTOR));
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).thenRun(() -> {
                Map<String, PlayerProfile> profiles = new LinkedHashMap<>();
                for (CompletableFuture<Map.Entry<String, PlayerProfile>> f : futures) {
                    Map.Entry<String, PlayerProfile> entry = f.join();
                    profiles.put(entry.getKey(), entry.getValue());
                }
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    aranarthPlayer.setCurrentGuiPageNum(pageNum);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    String skillDisplay = Objects.isNull(skill) ? Lang.getFor(player, "mcmmo.overall") :
                            skill.name().charAt(0) + skill.name().substring(1).toLowerCase();
                    String expectedTitle = ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.mctop.title", "skill", skillDisplay));
                    String openTitle = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
                    if (player.isOnline() && GuiHolder.isGui(player.getOpenInventory()) && openTitle.equals(expectedTitle)) {
                        GuiMctop.populate(player, player.getOpenInventory().getTopInventory(), skill, finalLeaderboard, profiles);
                    } else {
                        new GuiMctop(player, skill, pageNum, finalLeaderboard, profiles).openGui();
                    }
                });
            });
        });
    }
}
