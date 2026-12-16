package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

/**
 * Provides the Spawn boost, the Speed and Jump Boost given to players in the Spawn world, the Creative spawn plots and
 * the arena spawn.
 */
public class SpawnBoostUtils {

    /** Outlasts the 5 second refresh so the boost never flickers off. */
    private static final int EFFECT_TICKS = 100;
    private static final int SPEED_AMPLIFIER = 4;
    private static final int JUMP_BOOST_AMPLIFIER = 2;

    /**
     * Applies the Spawn boost to every online player that is in a Spawn area.
     */
    public static void applySpawnBoosts() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applySpawnBoost(player);
        }
    }

    /**
     * Applies the Spawn boost to the player if they are in a Spawn area and have it toggled on.
     *
     * @param player The player.
     */
    public static void applySpawnBoost(Player player) {
        if (AranarthUtils.isProtectedSpawnLocation(player.getLocation())) {
            giveSpawnBoost(player);
        }
    }

    /**
     * Gives the player the Spawn boost effects if they have it toggled on, without checking where they are.
     */
    private static void giveSpawnBoost(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || !aranarthPlayer.isUsingSpawnBoost()) {
            return;
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, EFFECT_TICKS, SPEED_AMPLIFIER));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, EFFECT_TICKS, JUMP_BOOST_AMPLIFIER));
    }

    /**
     * Applies the Spawn boost to the player on the next tick, once a teleport, respawn or inventory switch that may
     * clear their potion effects has finished.
     *
     * @param player The player.
     */
    public static void applySpawnBoostNextTick(Player player) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline()) {
                applySpawnBoost(player);
            }
        }, 1L);
    }

    /**
     * Applies the Spawn boost the moment a player walks into a Spawn area.
     *
     * @param e The event.
     */
    public static void handleMove(PlayerMoveEvent e) {
        if (e.isCancelled()) {
            return;
        }
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        if (AranarthUtils.isProtectedSpawnLocation(from) || !AranarthUtils.isProtectedSpawnLocation(to)) {
            return;
        }

        // The player is still at the from location while the event runs
        giveSpawnBoost(e.getPlayer());
    }
}
