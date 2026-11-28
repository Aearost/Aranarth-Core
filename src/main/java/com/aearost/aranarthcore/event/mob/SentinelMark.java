package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Sentinel;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.MusicInstrument;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.MusicInstrumentMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * Marks the entity as one of the player's Sentinels to be summoned by a Goat Horn.
 */
public class SentinelMark {

    public void execute(PlayerInteractEntityEvent e) {
        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        HashMap<EntityType, List<Sentinel>> sentinels = aranarthPlayer.getSentinels();
        if (e.getHand() == EquipmentSlot.HAND) {
            if (player.getInventory().getItemInMainHand().hasItemMeta()) {
                if (player.getInventory().getItemInMainHand().getItemMeta() instanceof MusicInstrumentMeta meta) {
                    // Iron Golem sentinels
                    if (e.getRightClicked() instanceof IronGolem ironGolem) {
                        if (meta.getInstrument() == MusicInstrument.ADMIRE_GOAT_HORN) {
                            e.setCancelled(true);
                            List<Sentinel> ironGolemSentinels = sentinels.get(EntityType.IRON_GOLEM);
                            if (Objects.isNull(ironGolemSentinels)) {
                                ironGolemSentinels = new ArrayList<>();
                            }

                            Sentinel sentinelToUnmark = null;
                            for (Sentinel sentinel : ironGolemSentinels) {
                                if (sentinel.getUuid().equals(ironGolem.getUniqueId())) {
                                    sentinelToUnmark = sentinel;
                                }
                            }
                            if (Objects.nonNull(sentinelToUnmark)) {
                                ironGolemSentinels.remove(sentinelToUnmark);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.unmarked_golem")));
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                                return;
                            }

                            if (ironGolemSentinels.size() < 2) {
                                Sentinel newGolem = new Sentinel(ironGolem.getUniqueId(), EntityType.IRON_GOLEM, ironGolem.getLocation());
                                if (NetworkManager.isActive()) {
                                    newGolem.setServerName(NetworkManager.getInstance().getThisServer());
                                }
                                ironGolemSentinels.add(newGolem);
                                sentinels.put(EntityType.IRON_GOLEM, ironGolemSentinels);
                                aranarthPlayer.setSentinels(sentinels);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.marked_golem")));
                                player.playSound(player, Sound.BLOCK_BELL_RESONATE, 1F, 2F);
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.max_golem")));
                            }
                        }
                    } else if (e.getRightClicked() instanceof Wolf wolf) {
                        // Wolf sentinels
                        if (meta.getInstrument() == MusicInstrument.CALL_GOAT_HORN) {
                            e.setCancelled(true);

                            if (!wolf.isTamed() || !wolf.getOwnerUniqueId().equals(player.getUniqueId())) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.not_owner_wolf")));
                                return;
                            }

                            List<Sentinel> wolfSentinels = sentinels.get(EntityType.WOLF);
                            if (Objects.isNull(wolfSentinels)) {
                                wolfSentinels = new ArrayList<>();
                            }

                            Sentinel sentinelToUnmark = null;
                            for (Sentinel sentinel : wolfSentinels) {
                                if (sentinel.getUuid().equals(wolf.getUniqueId())) {
                                    sentinelToUnmark = sentinel;
                                }
                            }
                            if (Objects.nonNull(sentinelToUnmark)) {
                                wolfSentinels.remove(sentinelToUnmark);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.unmarked_wolf")));
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                                return;
                            }

                            if (wolfSentinels.size() < 8) {
                                Sentinel newWolf = new Sentinel(wolf.getUniqueId(), EntityType.WOLF, wolf.getLocation());
                                if (NetworkManager.isActive()) {
                                    newWolf.setServerName(NetworkManager.getInstance().getThisServer());
                                }
                                wolfSentinels.add(newWolf);
                                sentinels.put(EntityType.WOLF, wolfSentinels);
                                aranarthPlayer.setSentinels(sentinels);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.marked_wolf")));
                                player.playSound(player, Sound.BLOCK_BELL_RESONATE, 1F, 2F);
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.max_wolf")));
                            }
                        }
                    } else if (e.getRightClicked() instanceof AbstractHorse horse) {
                        // Horse sentinel
                        if (meta.getInstrument() == MusicInstrument.YEARN_GOAT_HORN) {
                            e.setCancelled(true);

                            if (!horse.isTamed() || (Objects.nonNull(horse.getOwnerUniqueId()) && !horse.getOwnerUniqueId().equals(player.getUniqueId()))) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.not_owner_horse")));
                                return;
                            }

                            List<Sentinel> horseSentinel = sentinels.get(EntityType.HORSE);
                            if (Objects.isNull(horseSentinel)) {
                                horseSentinel = new ArrayList<>();
                            }

                            Sentinel sentinelToUnmark = null;
                            for (Sentinel sentinel : horseSentinel) {
                                if (sentinel.getUuid().equals(horse.getUniqueId())) {
                                    sentinelToUnmark = sentinel;
                                }
                            }
                            if (Objects.nonNull(sentinelToUnmark)) {
                                horseSentinel.remove(sentinelToUnmark);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.unmarked_horse")));
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                                return;
                            }

                            if (horseSentinel.isEmpty()) {
                                Sentinel newHorse = new Sentinel(horse.getUniqueId(), EntityType.HORSE, horse.getLocation());
                                if (NetworkManager.isActive()) {
                                    newHorse.setServerName(NetworkManager.getInstance().getThisServer());
                                }
                                horseSentinel.add(newHorse);
                                sentinels.put(EntityType.HORSE, horseSentinel);
                                aranarthPlayer.setSentinels(sentinels);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.marked_horse")));
                                player.playSound(player, Sound.BLOCK_BELL_RESONATE, 1F, 2F);
                                PersistenceUtils.syncPlayerSentinelsToDatabase(player.getUniqueId());
                            } else {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "sentinel.max_horse")));
                            }
                        }
                    }
                }
            }
        }
    }
}
