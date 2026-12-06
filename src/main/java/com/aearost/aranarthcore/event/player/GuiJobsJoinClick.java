package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.JobType;
import com.aearost.aranarthcore.gui.GuiJobs;
import com.aearost.aranarthcore.gui.GuiJobsJoin;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.JobData;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.JobUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;

public class GuiJobsJoinClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }
        if (!e.getClickedInventory().equals(e.getView().getTopInventory())) {
            return;
        }

        int slot = e.getRawSlot();

        // Back button
        if (slot == 40) {
            player.closeInventory();
            new GuiJobs(player).openGui();
            return;
        }

        // Find which job was clicked
        JobType job = getJobForSlot(slot);
        if (Objects.isNull(job)) {
            return;
        }

        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(ap)) {
            return;
        }
        JobData jobData = ap.getJobData();
        int maxJobs = JobUtils.getMaxJobs(ap.getRank());

        if (jobData.hasJob(job)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.already_have", "job", Lang.key(job.getNameKey()))));
            return;
        }

        if (jobData.getActiveJobs().size() >= maxJobs) {
            String maxKey = maxJobs == 1 ? "jobs.max_reached_singular" : "jobs.max_reached";
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, maxKey, "count", maxJobs)));
            return;
        }

        long cooldown = JobUtils.getJoinCooldownRemaining(ap);
        if (cooldown > 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.join_cooldown", "time", JobUtils.formatCooldown(cooldown))));
            return;
        }

        jobData.addJob(job);
        ap.setJobDataLoaded(true);
        AranarthUtils.setPlayer(player.getUniqueId(), ap);
        AranarthCore.getInstance().getLogger().info("[Jobs] " + player.getName() + " joined job " + job.name()
                + " - active=" + jobData.getActiveJobs());
        // Sync save ensures the DB row is committed before the player can switch servers.
        // An async save would race with Velocity's join-before-quit ordering: the destination
        // server loads from DB before the source server's quit handler fires, so an async
        // save dispatched here may not reach the DB in time.
        PersistenceUtils.saveJobDataSync(player.getUniqueId());
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishJobUpdate(player.getUniqueId());
        }

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "jobs.joined", "job", Lang.key(job.getNameKey()))));
        int jobsVol = AranarthUtils.getPlayer(player.getUniqueId()).getJobsSoundVolume();
        if (jobsVol > 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, jobsVol / 100f, 1.0f);
        }

        new GuiJobsJoin(player).populateInto(player.getOpenInventory().getTopInventory());
    }

    private JobType getJobForSlot(int slot) {
        int[] slots = GuiJobsJoin.JOB_SLOTS;
        JobType[] jobs = GuiJobsJoin.JOB_ORDER;
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) {
                return jobs[i];
            }
        }
        return null;
    }
}
