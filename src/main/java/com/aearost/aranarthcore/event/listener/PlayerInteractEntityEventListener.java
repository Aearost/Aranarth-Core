package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.CaveSpiderPoisonExtract;
import com.aearost.aranarthcore.event.mob.MountStats;
import com.aearost.aranarthcore.event.mob.PetTransferOwnership;
import com.aearost.aranarthcore.event.mob.SentinelMark;
import com.aearost.aranarthcore.event.mob.VillagerCamelPickup;
import com.aearost.aranarthcore.event.mob.VillagerInventoryViewClick;
import com.aearost.aranarthcore.event.mob.VillagerTradeOverrides;
import com.aearost.aranarthcore.event.player.DefenderInteract;
import com.aearost.aranarthcore.event.player.PlayerAutoReplenishSlot;
import com.aearost.aranarthcore.event.player.QuestNpcInteract;
import com.aearost.aranarthcore.gui.GuiPetFood;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BroodmotherUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.FansRelicUtils;
import com.aearost.aranarthcore.utils.GauntletRelicUtils;
import com.aearost.aranarthcore.utils.GliderRelicUtils;
import com.aearost.aranarthcore.utils.HookSwordsRelicUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.MonkeyUtils;
import com.aearost.aranarthcore.utils.PastryUtils;
import com.aearost.aranarthcore.utils.PetInventoryUtils;
import com.aearost.aranarthcore.utils.ProduceTradeUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.RelicTwinUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.TurtleDuckUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Camel;
import org.bukkit.entity.CaveSpider;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.PolarBear;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Sniffer;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Objects;

public class PlayerInteractEntityEventListener implements Listener {

    public PlayerInteractEntityEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Centralizes all logic to be called by a player interacting with an entity.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEntityEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        // A ship's invisible deck seats the clicker at the helm or on a bench, and nothing else may react to it
        if (ShipUtils.handleInteract(e)) {
            return;
        }

        // A relic twin can never be given to an entity, such as an item frame or an allay
        if (RelicTwinUtils.isOffHandTwinUse(e.getPlayer(), e.getHand())) {
            e.setCancelled(true);
            return;
        }
        // Holding right-click with the Equalist Gauntlet charges it, even while looking at the target
        GauntletRelicUtils.handleInteractEntity(e);
        // Holding right-click with Aang's Glider keeps it open, even while looking at an entity
        GliderRelicUtils.handleInteractEntity(e);
        // Right-click with Jet's Hook Swords swings the main-hand sword at a foe, and sneak + right-click pulls the entity
        if (HookSwordsRelicUtils.handleInteractEntity(e)) {
            return;
        }
        // Right-click with Kyoshi's Fans swings the main-hand fan at a foe
        if (FansRelicUtils.handleInteractEntity(e)) {
            return;
        }
        // Right-click by the Blue Spirit with a sword in each hand swings the main-hand sword at a foe
        if (MaskRelicUtils.handleInteractEntity(e)) {
            return;
        }
        if (MonkeyUtils.handleFeeding(e) || TurtleDuckUtils.handleFeeding(e) || CustomMobUtils.preventTaming(e)) {
            return;
        }
        // Checked a tick later, so it only replenishes if the mob actually took the last item
        new PlayerAutoReplenishSlot().execute(e);
        if (Objects.nonNull(e.getRightClicked())) {
            if (DefenderUtils.isDefender(e.getRightClicked().getUniqueId())) {
                new DefenderInteract().execute(e);
                return;
            }

            // Sneak + right-click on an owned pet opens its food inventory
            if (e.getHand() == EquipmentSlot.HAND
                    && AranarthUtils.isPhysicallySneaking(e.getPlayer().getUniqueId())
                    && PetInventoryUtils.isPetType(e.getRightClicked())
                    && PetInventoryUtils.isOwnedBy(e.getRightClicked(), e.getPlayer().getUniqueId())) {
                new GuiPetFood(e.getPlayer(), e.getRightClicked()).openGui();
                e.setCancelled(true);
                return;
            }
            if (e.getRightClicked() instanceof Villager) {
                // Quest NPC check must come first to prevent trade GUI from opening
                if (QuestUtils.isQuestNpc(e.getRightClicked())) {
                    new QuestNpcInteract().execute(e);
                    return;
                }
                new VillagerTradeOverrides().execute(e);
                ProduceTradeUtils.ensureFarmerTrades((Villager) e.getRightClicked());
                PastryUtils.ensureFarmerTrades((Villager) e.getRightClicked());
                ProduceTradeUtils.refreshProduceTrades((Villager) e.getRightClicked());
                new VillagerInventoryViewClick().execute(e);
                new VillagerCamelPickup().execute(e);
            } else if (e.getRightClicked() instanceof WanderingTrader trader) {
                ProduceTradeUtils.refreshProduceTrades(trader);
            } else if (e.getRightClicked() instanceof AbstractHorse || e.getRightClicked() instanceof Wolf
                    || e.getRightClicked() instanceof IronGolem) {
                new SentinelMark().execute(e);
                new MountStats().execute(e);
            } else if (e.getRightClicked() instanceof Camel || e.getRightClicked() instanceof Sniffer
                    || e.getRightClicked() instanceof Ravager || e.getRightClicked() instanceof HappyGhast
                    || e.getRightClicked() instanceof PolarBear) {
                new MountStats().execute(e);
            } else if (e.getRightClicked() instanceof CaveSpider || BroodmotherUtils.isBroodmother(e.getRightClicked())) {
                new CaveSpiderPoisonExtract().execute(e);
            }

            if (e.getRightClicked() instanceof Tameable) {
                new PetTransferOwnership().execute(e);
            } else if (e.getRightClicked() instanceof Sniffer) {
                new PetTransferOwnership().execute(e);
            }
        }
    }
}
