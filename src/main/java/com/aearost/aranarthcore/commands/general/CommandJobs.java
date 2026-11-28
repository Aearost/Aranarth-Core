package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.event.player.GuiJobsStatsClick;
import com.aearost.aranarthcore.gui.GuiJobs;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.JobData;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

public class CommandJobs implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }

        if (args.length == 0) {
            new GuiJobs(player).openGui();
            return true;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return true;
        }
        JobData jobData = ap.getJobData();

        String sub = args[0].toLowerCase();

        if (sub.equals("join")) {
            if (args.length < 2) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs join <job>")));
                return true;
            }
            JobType job = parseJobType(args[1]);
            if (Objects.isNull(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.not_found", "name", args[1])));
                return true;
            }
            int maxJobs = JobUtils.getMaxJobs(ap.getRank());
            if (jobData.hasJob(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.already_have", "job", Lang.key(job.getNameKey()))));
                return true;
            }
            if (jobData.getActiveJobs().size() >= maxJobs) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.max_jobs", "max", String.valueOf(maxJobs))));
                return true;
            }
            long cooldown = JobUtils.getJoinCooldownRemaining(ap);
            if (cooldown > 0) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.join_cooldown", "time", JobUtils.formatCooldown(cooldown))));
                return true;
            }
            jobData.addJob(job);
            ap.setJobDataLoaded(true);
            AranarthUtils.setPlayer(player.getUniqueId(), ap);
            AranarthCore.getInstance().getLogger().info("[Jobs] " + player.getName() + " joined job (cmd) " + job.name()
                    + " - active=" + jobData.getActiveJobs());
            // Sync save and publish, as the GUI does, so the other server sees the change before a transfer
            PersistenceUtils.saveJobDataSync(player.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishJobUpdate(player.getUniqueId());
            }
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.joined", "job", Lang.key(job.getNameKey()))));
            return true;
        }

        if (sub.equals("quit") || sub.equals("leave")) {
            if (args.length < 2) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs quit <job>")));
                return true;
            }
            JobType job = parseJobType(args[1]);
            if (Objects.isNull(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.not_found", "name", args[1])));
                return true;
            }
            if (!jobData.hasJob(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.not_have", "job", Lang.key(job.getNameKey()))));
                return true;
            }
            // Leaving is always allowed, and starts the cooldown before joining another job
            jobData.removeJob(job);
            jobData.setLastLeftAt(System.currentTimeMillis());
            ap.setJobDataLoaded(true);
            AranarthUtils.setPlayer(player.getUniqueId(), ap);
            AranarthCore.getInstance().getLogger().info("[Jobs] " + player.getName() + " left job (cmd) " + job.name()
                    + " - active=" + jobData.getActiveJobs());
            PersistenceUtils.saveJobDataSync(player.getUniqueId());
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishJobUpdate(player.getUniqueId());
            }
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.quit", "job", Lang.key(job.getNameKey()))));
            return true;
        }

        if (sub.equals("stats")) {
            if (args.length < 2) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs stats <job>")));
                return true;
            }
            JobType job = parseJobType(args[1]);
            if (Objects.isNull(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.not_found", "name", args[1])));
                return true;
            }
            GuiJobsStatsClick.sendStatsToChat(player, job, jobData);
            return true;
        }

        if (sub.equals("top")) {
            if (args.length < 2) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs top <job>")));
                return true;
            }
            JobType job = parseJobType(args[1]);
            if (Objects.isNull(job)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.not_found", "name", args[1])));
                return true;
            }
            handleTop(player, job);
            return true;
        }

        if (sub.equals("who")) {
            if (args.length < 2) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs who <player>")));
                return true;
            }
            handleWho(player, args[1]);
            return true;
        }

        // Admin commands - council rank 3 only
        if (sub.equals("xp") || sub.equals("remove") || sub.equals("reset") || sub.equals("add")) {
            if (!player.hasPermission("aranarth.jobs.admin")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs [join|quit|stats|top|who] [args]")));
                return true;
            }
            return handleAdminCommand(player, sub, args);
        }

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "jobs [join|quit|stats|top|who] [args]")));
        return true;
    }

    private void handleTop(Player player, JobType job) {
        // Job XP is only saved periodically, so players on the other server are fetched live from it
        Consumer<Map<UUID, String>> withRemoteData = remoteJobData ->
                // Read off the main thread and reused for a minute, as this reads every player's job data
                DatabaseManager.getInstance().getCachedJobEntries(entries -> showTop(player, job, entries, remoteJobData));
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().requestRemoteJobData(withRemoteData);
        } else {
            withRemoteData.accept(Collections.emptyMap());
        }
    }

    private void showTop(Player player, JobType job, List<DatabaseManager.JobTopEntry> entries, Map<UUID, String> remoteJobData) {
        if (!player.isOnline()) {
            return;
        }

        // Most current source wins: online here, then online on the other server, then the database
        Map<UUID, JobData> jobDataByUuid = new HashMap<>();
        Map<UUID, String> usernames = new HashMap<>();
        for (DatabaseManager.JobTopEntry entry : entries) {
            jobDataByUuid.put(entry.uuid(), PersistenceUtils.deserializeJobData(entry.jobDataJson()));
            usernames.put(entry.uuid(), entry.username());
        }
        for (Map.Entry<UUID, String> remote : remoteJobData.entrySet()) {
            jobDataByUuid.put(remote.getKey(), PersistenceUtils.deserializeJobData(remote.getValue()));
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            AranarthPlayer onlineAp = AranarthUtils.getPlayer(online.getUniqueId());
            if (Objects.nonNull(onlineAp) && onlineAp.isJobDataLoaded()) {
                jobDataByUuid.put(online.getUniqueId(), onlineAp.getJobData());
            }
        }

        record RankedEntry(String name, double totalXp) {

        }
        List<RankedEntry> ranked = new ArrayList<>();

        for (Map.Entry<UUID, JobData> entry : jobDataByUuid.entrySet()) {
            double xp = entry.getValue().getTotalXp(job);
            if (xp <= 0) {
                continue;
            }

            AranarthPlayer knownAp = AranarthUtils.getAranarthPlayers().get(entry.getKey());
            String displayName = Objects.nonNull(knownAp) ? knownAp.getUsername() : usernames.getOrDefault(entry.getKey(), "");
            if (Objects.isNull(displayName) || displayName.isEmpty()) {
                displayName = Lang.getFor(player, "info.unknown");
            }
            ranked.add(new RankedEntry(displayName, xp));
        }

        ranked.sort((a, b) -> Double.compare(b.totalXp(), a.totalXp()));

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.leaderboard_header", "job", Lang.key(job.getNameKey()))));
        if (ranked.isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.none_worked")));
            return;
        }
        NumberFormat nf = NumberFormat.getInstance();
        int limit = Math.min(10, ranked.size());
        for (int i = 0; i < limit; i++) {
            RankedEntry e = ranked.get(i);
            JobData temp = new JobData();
            temp.setTotalXp(job, e.totalXp());
            int level = temp.getLevel(job);
            double currentXp = temp.getCurrentXp(job);
            long required = JobUtils.getXpRequired(level);
            // Max level players are ranked by total XP, so it is shown instead of "Max Level"
            String xpStr = level >= 10 ? nf.format((long) e.totalXp()) + " XP"
                    : nf.format((long) currentXp) + " / " + nf.format(required) + " XP";
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.list_entry", "number", (i + 1), "job", e.name())
                    + Lang.getFor(player, "jobs.level_suffix", "level", level, "xp", xpStr)));
        }
    }

    private void handleWho(Player sender, String username) {
        UUID uuid = AranarthUtils.getUUIDFromUsername(username);
        JobData jobData = null;
        String displayName = username;

        if (Objects.nonNull(uuid)) {
            AranarthPlayer target = AranarthUtils.getPlayer(uuid);
            if (Objects.nonNull(target)) {
                jobData = target.getJobData();
                displayName = target.getUsername();
            }
        }

        // Fallback to DB for players not in memory this session
        if (Objects.isNull(jobData) && DatabaseManager.isActive()) {
            String json = DatabaseManager.getInstance().loadJobDataByUsername(username);
            if (Objects.nonNull(json)) {
                jobData = PersistenceUtils.deserializeJobData(json);
            }
        }

        if (Objects.isNull(jobData)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", username)));
            return;
        }

        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.who_header", "player", displayName)));

        List<JobType> activeJobs = jobData.getActiveJobs();
        if (!activeJobs.isEmpty()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.who_active")));
            for (JobType job : activeJobs) {
                sender.sendMessage(ChatUtils.chatMessage("  " + formatJobProgress(sender, job, jobData, true)));
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.no_active")));
        }

        List<JobType> inactiveJobs = new ArrayList<>();
        for (JobType job : JobType.values()) {
            if (!activeJobs.contains(job)) {
                inactiveJobs.add(job);
            }
        }
        if (!inactiveJobs.isEmpty()) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.who_inactive")));
            for (JobType job : inactiveJobs) {
                sender.sendMessage(ChatUtils.chatMessage("  " + formatJobProgress(sender, job, jobData, false)));
            }
        }
    }

    private String formatJobProgress(CommandSender sender, JobType job, JobData jobData, boolean active) {
        int level = jobData.getLevel(job);
        double currentXp = jobData.getCurrentXp(job);
        long required = JobUtils.getXpRequired(level);
        NumberFormat nf = NumberFormat.getInstance();
        String xpStr = level >= 10 ? Lang.getFor(sender, "jobs.max_level")
                : nf.format((long) currentXp) + " / " + nf.format(required) + " XP";
        String nameColor = active ? "&e" : "&7";
        return nameColor + Lang.getFor(sender, job.getNameKey()) + Lang.getFor(sender, "jobs.level_suffix", "level", level, "xp", xpStr);
    }

    private boolean handleAdminCommand(Player sender, String sub, String[] args) {
        if (sub.equals("xp")) {
            if (args.length < 4) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "jobs xp <player> <job> <amount>")));
                return true;
            }
            TargetResult tr = findTarget(sender, args[1]);
            if (Objects.isNull(tr)) {
                return true;
            }
            JobType job = parseJobType(args[2]);
            if (Objects.isNull(job)) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.not_found", "name", args[2])));
                return true;
            }
            try {
                String amountArg = args[3];
                double currentXp = tr.ap().getJobData().getTotalXp(job);
                double newXp;
                NumberFormat nf = NumberFormat.getInstance();
                if (amountArg.startsWith("+")) {
                    double delta = Double.parseDouble(amountArg.substring(1));
                    newXp = currentXp + delta;
                    sender.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(sender, "jobs.xp_increased", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()), "amount",
                                    nf.format((long) delta))));
                } else if (amountArg.startsWith("-")) {
                    double delta = Double.parseDouble(amountArg.substring(1));
                    newXp = Math.max(0, currentXp - delta);
                    sender.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(sender, "jobs.xp_decreased", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()), "amount",
                                    nf.format((long) delta))));
                } else {
                    newXp = Double.parseDouble(amountArg);
                    sender.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(sender, "jobs.xp_set", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()), "amount",
                                    nf.format((long) newXp))));
                }
                newXp = Math.max(0, newXp);
                tr.ap().getJobData().setTotalXp(job, newXp);
                tr.ap().setJobDataLoaded(true);
                AranarthUtils.setPlayer(tr.uuid(), tr.ap());
                PersistenceUtils.saveJobData(tr.uuid());
                AranarthCore.getInstance().getLogger().info(
                        "[Jobs] Admin " + sender.getName() + " set " + tr.ap().getUsername() + "'s " + job.name() + " XP to " + newXp);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_number")));
            }
            return true;
        }

        if (sub.equals("remove")) {
            if (args.length < 3) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "jobs remove <player> <job>")));
                return true;
            }
            TargetResult tr = findTarget(sender, args[1]);
            if (Objects.isNull(tr)) {
                return true;
            }
            JobType job = parseJobType(args[2]);
            if (Objects.isNull(job)) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.not_found", "name", args[2])));
                return true;
            }
            if (!tr.ap().getJobData().hasJob(job)) {
                sender.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(sender, "jobs.admin_not_have", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()))));
                return true;
            }
            tr.ap().getJobData().removeJob(job);
            tr.ap().setJobDataLoaded(true);
            AranarthUtils.setPlayer(tr.uuid(), tr.ap());
            PersistenceUtils.saveJobData(tr.uuid());
            sender.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(sender, "jobs.admin_removed", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()))));
            AranarthCore.getInstance().getLogger().info("[Jobs] Admin " + sender.getName() + " removed " + tr.ap().getUsername() + " from " + job.name());
            return true;
        }

        if (sub.equals("reset")) {
            if (args.length < 3) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "jobs reset <player> <job>")));
                return true;
            }
            TargetResult tr = findTarget(sender, args[1]);
            if (Objects.isNull(tr)) {
                return true;
            }
            JobType job = parseJobType(args[2]);
            if (Objects.isNull(job)) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.not_found", "name", args[2])));
                return true;
            }
            tr.ap().getJobData().setTotalXp(job, 0.0);
            tr.ap().getJobData().removeJob(job);
            tr.ap().setJobDataLoaded(true);
            AranarthUtils.setPlayer(tr.uuid(), tr.ap());
            PersistenceUtils.saveJobData(tr.uuid());
            sender.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(sender, "jobs.admin_reset", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()))));
            AranarthCore.getInstance().getLogger().info("[Jobs] Admin " + sender.getName() + " reset " + tr.ap().getUsername() + "'s " + job.name());
            return true;
        }

        if (sub.equals("add")) {
            if (args.length < 3) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "jobs add <player> <job>")));
                return true;
            }
            TargetResult tr = findTarget(sender, args[1]);
            if (Objects.isNull(tr)) {
                return true;
            }
            JobType job = parseJobType(args[2]);
            if (Objects.isNull(job)) {
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "jobs.not_found", "name", args[2])));
                return true;
            }
            if (tr.ap().getJobData().hasJob(job)) {
                sender.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(sender, "jobs.admin_already_have", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()))));
                return true;
            }
            int maxJobs = JobUtils.getMaxJobs(tr.ap().getRank());
            if (tr.ap().getJobData().getActiveJobs().size() >= maxJobs) {
                sender.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(sender, "jobs.admin_max_jobs", "player", tr.ap().getUsername(), "max", String.valueOf(maxJobs))));
                return true;
            }
            tr.ap().getJobData().addJob(job);
            tr.ap().setJobDataLoaded(true);
            AranarthUtils.setPlayer(tr.uuid(), tr.ap());
            PersistenceUtils.saveJobData(tr.uuid());
            sender.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(sender, "jobs.admin_added", "player", tr.ap().getUsername(), "job", Lang.key(job.getNameKey()))));
            AranarthCore.getInstance().getLogger().info("[Jobs] Admin " + sender.getName() + " added " + tr.ap().getUsername() + " to " + job.name());
            return true;
        }

        return true;
    }

    private record TargetResult(UUID uuid, AranarthPlayer ap) {

    }

    private TargetResult findTarget(Player sender, String username) {
        UUID uuid = AranarthUtils.getUUIDFromUsername(username);
        if (Objects.isNull(uuid)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", username)));
            return null;
        }
        AranarthPlayer target = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(target)) {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", username)));
            return null;
        }
        return new TargetResult(uuid, target);
    }

    private JobType parseJobType(String name) {
        for (JobType job : JobType.values()) {
            if (job.name().equalsIgnoreCase(name) || job.getDisplayName().equalsIgnoreCase(name)) {
                return job;
            }
        }
        return null;
    }
}
