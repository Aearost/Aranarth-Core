package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;

import java.util.UUID;

/**
 * Provides the shared way of changing a player's balance.
 */
public class BalanceUtils {

    /**
     * Adds money to or takes money from a player's balance, saves it and syncs it to the other servers.
     *
     * @param uuid The UUID of the player, who must be loaded on this server.
     * @param delta The amount to add, or a negative amount to take.
     */
    public static void adjustBalance(UUID uuid, double delta) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        aranarthPlayer.setBalance(aranarthPlayer.getBalance() + delta);
        AranarthUtils.setPlayer(uuid, aranarthPlayer);
        PersistenceUtils.saveAranarthPlayerImmediately(uuid);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(uuid, delta);
        }
    }
}
