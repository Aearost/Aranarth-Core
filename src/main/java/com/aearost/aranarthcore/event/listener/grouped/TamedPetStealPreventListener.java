package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

import java.util.Objects;

public class TamedPetStealPreventListener implements Listener {

    public TamedPetStealPreventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private boolean isAttemptingToLeash = false;

    /**
     * Deals with preventing players from leashing animals that are not their own.
     *
     * @param e The event.
     */
    @EventHandler(ignoreCancelled = true)
    public void onMobLeash(PlayerLeashEntityEvent e) {
        Player player = e.getPlayer();
        if (e.getEntity() instanceof Tameable tameable) {
            if (Objects.nonNull(tameable.getOwner()) && !tameable.getOwner().getUniqueId().equals(player.getUniqueId())) {
                isAttemptingToLeash = true;
                e.setCancelled(true);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(tameable.getOwner().getUniqueId());
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.cannot_leash", "owner", aranarthPlayer.getNickname(), "pet",
                        ChatUtils.getFormattedItemName(e.getEntity().getType().name()))));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHorseMount(VehicleEnterEvent e) {
        if (e.getEntered() instanceof Player player) {
            if (e.getVehicle() instanceof LivingEntity mob) {
                if (mob instanceof Tameable tameable) {
                    if (Objects.nonNull(tameable.getOwner())) {
                        if (!tameable.getOwner().getUniqueId().equals(player.getUniqueId())) {
                            e.setCancelled(true);
                            if (!isAttemptingToLeash) {
                                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(tameable.getOwner().getUniqueId());
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.cannot_ride", "owner", aranarthPlayer.getNickname(), "pet",
                                        ChatUtils.getFormattedItemName(mob.getType().name()))));
                            } else {
                                isAttemptingToLeash = false;
                            }
                        }
                    }
                }
            }
        }
    }
}
