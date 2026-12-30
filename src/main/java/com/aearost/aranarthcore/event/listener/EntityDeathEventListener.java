package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.event.listener.grouped.PlayerRespawnEventListener;
import com.aearost.aranarthcore.event.mob.DefenderDeath;
import com.aearost.aranarthcore.event.mob.FaunivorExtraDeathDrops;
import com.aearost.aranarthcore.event.mob.FrogDeath;
import com.aearost.aranarthcore.event.mob.GoatDeath;
import com.aearost.aranarthcore.event.mob.MobHeadDrop;
import com.aearost.aranarthcore.event.mob.PhantomSpawnNotify;
import com.aearost.aranarthcore.event.mob.SentinelDeath;
import com.aearost.aranarthcore.event.mob.WanderingTraderDeath;
import com.aearost.aranarthcore.event.mob.WraithDeath;
import com.aearost.aranarthcore.event.mob.ZombieHorseSpawn;
import com.aearost.aranarthcore.event.player.ArenaPlayerKill;
import com.aearost.aranarthcore.event.player.DefenderKillDeathMessage;
import com.aearost.aranarthcore.event.player.DominionDeath;
import com.aearost.aranarthcore.event.player.MountKillDeathMessage;
import com.aearost.aranarthcore.event.player.PlayerHeadDrop;
import com.aearost.aranarthcore.event.player.PlayerKillDeathStats;
import com.aearost.aranarthcore.event.player.PlayerKillMoneySteal;
import com.aearost.aranarthcore.event.player.PlayerReaperCapture;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ArdentArmorUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DuelUtils;
import com.aearost.aranarthcore.utils.IllagerOnslaughtUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Animals;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.Objects;

public class EntityDeathEventListener implements Listener {

    public EntityDeathEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by an entity dying.
     */
    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        if (IllagerOnslaughtUtils.handleMobDeath(e)) {
            return;
        }
        IllagerOnslaughtUtils.handleCaptainDeath(e);

        if (e.getEntityType() == EntityType.HORSE) {
            new ZombieHorseSpawn().execute(e);
        } else if (e.getEntityType() == EntityType.WANDERING_TRADER) {
            new WanderingTraderDeath().execute(e);
        } else if (e.getEntityType() == EntityType.GOAT) {
            new GoatDeath().execute(e);
        } else if (e.getEntityType() == EntityType.FROG) {
            new FrogDeath().execute(e);
        } else if (e.getEntityType() == EntityType.PHANTOM) {
            new PhantomSpawnNotify().execute(e);
        } else if (e.getEntityType() == EntityType.PLAYER
                && !PlayerRespawnEventListener.isDuplicateDeath(e.getEntity().getUniqueId())) {
            // Runs first so the victor's hearts are read before the arena restores their health
            DuelUtils.handleDeath((PlayerDeathEvent) e);
            MaskRelicUtils.handleDeath((PlayerDeathEvent) e);
            new PlayerHeadDrop().execute(e);
            new DominionDeath().execute(e);
            new PlayerKillDeathStats().execute(e);
            new PlayerKillMoneySteal().execute(e);
            new MountKillDeathMessage().execute((PlayerDeathEvent) e);
            new DefenderKillDeathMessage().execute((PlayerDeathEvent) e);
            CustomMobUtils.nameKillerInDeathMessage((PlayerDeathEvent) e);
            new PlayerReaperCapture().execute((PlayerDeathEvent) e);
            MaskRelicUtils.hideKillerInDeathMessage((PlayerDeathEvent) e);
            if (e.getEntity().getWorld().getName().equalsIgnoreCase("arena")) {
                new ArenaPlayerKill().execute((PlayerDeathEvent) e);
            }
            PlayerDeathEvent playerDeath = (PlayerDeathEvent) e;
            String deathMessage = playerDeath.getDeathMessage();
            if (Objects.nonNull(deathMessage) && NetworkManager.isActive()) {
                NetworkManager.getInstance().publishDeath(deathMessage);
            }
        }

        // If the mob was a sentinel
        if (e.getEntityType() == EntityType.HORSE || e.getEntityType() == EntityType.IRON_GOLEM
                || e.getEntityType() == EntityType.WOLF) {
            new SentinelDeath().execute(e);
        }

        if (e.getEntity() instanceof Animals) {
            if (AranarthUtils.getMonth() == Month.FAUNIVOR) {
                new FaunivorExtraDeathDrops().execute(e);
            }
        }

        if (e.getEntityType() != EntityType.PLAYER) {
            ArdentArmorUtils.applyExtraMobDrops(e);
            new MobHeadDrop().execute(e);
            CustomMobUtils.handleDeath(e);
        }

        if (DefenderUtils.isDefender(e.getEntity().getUniqueId())) {
            new DefenderDeath().execute(e);
        }

        new WraithDeath().execute(e);
        RelicMissionUtils.handleEntityDeath(e);
    }
}
