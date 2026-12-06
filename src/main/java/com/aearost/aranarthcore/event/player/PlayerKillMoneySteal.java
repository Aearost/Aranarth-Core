package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Objects;
import java.util.Random;

/**
 * Handles logic to steal a portion of the victim's money when killed by another player.
 */
public class PlayerKillMoneySteal {

    public void execute(EntityDeathEvent e) {
        Player victim = (Player) e.getEntity();
        if (!victim.getWorld().getName().startsWith("world")) {
            return;
        }
        Player killer = AranarthUtils.getKillingPlayer(e);
        if (Objects.isNull(killer)) {
            return;
        }

        AranarthPlayer victimAranarthPlayer = AranarthUtils.getPlayer(victim.getUniqueId());
        AranarthPlayer killerAranarthPlayer = AranarthUtils.getPlayer(killer.getUniqueId());

        double victimBalance = victimAranarthPlayer.getBalance();
        if (victimBalance <= 0) {
            return;
        }

        double percentage = 2.5 + new Random().nextDouble() * 2.5;
        DecimalFormat df = new DecimalFormat("0.00");
        int warMultiplier = DominionUtils.getDeathPenaltyMultiplier(victim.getUniqueId(), killer.getUniqueId());
        double stolenAmount = Double.parseDouble(df.format(victimBalance * percentage / 100.0 * warMultiplier));

        victimAranarthPlayer.setBalance(victimBalance - stolenAmount);
        killerAranarthPlayer.setBalance(killerAranarthPlayer.getBalance() + stolenAmount);
        PersistenceUtils.saveAranarthPlayerImmediately(victim.getUniqueId());
        PersistenceUtils.saveAranarthPlayerImmediately(killer.getUniqueId());
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(victim.getUniqueId(), -stolenAmount);
            NetworkManager.getInstance().publishBalanceAdjust(killer.getUniqueId(), stolenAmount);
        }

        NumberFormat formatter = NumberFormat.getCurrencyInstance();
        String formattedAmount = formatter.format(stolenAmount);
        killer.sendMessage(ChatUtils.chatMessage(Lang.getFor(killer, "pvp.stolen_from", "amount", formattedAmount, "player", victimAranarthPlayer.getNickname(),
                "suffix", warMultiplier > 1 ? Lang.getFor(killer, "dominion.war_penalty_suffix", "multiplier", warMultiplier) : "")));
        killer.playSound(killer, Sound.ENTITY_PLAYER_LEVELUP, 1F, 1F);
        // A Blue Spirit Mask wearer's victim never learns who killed them
        String killerName = MaskRelicUtils.isWearer(killer) ? Lang.getFor(victim, "relic.mask_killer_name") : killerAranarthPlayer.getNickname();
        victim.sendMessage(ChatUtils.chatMessage(Lang.getFor(victim, "pvp.stolen_by", "player", killerName, "amount", formattedAmount,
                "suffix", warMultiplier > 1 ? Lang.getFor(victim, "dominion.war_penalty_suffix", "multiplier", warMultiplier) : "")));
    }
}
