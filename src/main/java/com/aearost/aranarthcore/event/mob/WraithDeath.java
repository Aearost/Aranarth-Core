package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.event.block.StructureWraith.WraithType;
import com.aearost.aranarthcore.items.aranarthium.clusters.CopperCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.DiamondCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.EmeraldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.GoldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.IronCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.LapisCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.QuartzCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.RedstoneCluster;
import com.aearost.aranarthcore.objects.CustomKeys;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

public class WraithDeath {

    public void execute(EntityDeathEvent e) {
        LivingEntity entity = e.getEntity();
        PersistentDataContainer pdc = entity.getPersistentDataContainer();

        String typeRaw = pdc.get(CustomKeys.WRAITH_TYPE, PersistentDataType.STRING);
        if (Objects.isNull(typeRaw)) {
            return;
        }

        WraithType wraithType;
        try {
            wraithType = WraithType.valueOf(typeRaw);
        } catch (IllegalArgumentException ex) {
            return;
        }

        e.getDrops().add(switch (wraithType) {
            case ANCIENT_CITY -> new DiamondCluster().getItem();
            case MINESHAFT -> new GoldCluster().getItem();
            case STRONGHOLD -> new IronCluster().getItem();
            case DESERT_PYRAMID -> new RedstoneCluster().getItem();
            case FORTRESS -> new QuartzCluster().getItem();
            case JUNGLE_PYRAMID -> new EmeraldCluster().getItem();
            case OCEAN_RUINS -> new LapisCluster().getItem();
            case SHIPWRECK -> new CopperCluster().getItem();
        });
    }
}
