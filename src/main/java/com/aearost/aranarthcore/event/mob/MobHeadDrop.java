package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.MobHeadUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.Random;

/**
 * Drops a mob-specific head when killed by a player using the Beheading essence.
 */
public class MobHeadDrop {

    private static final Random RANDOM = new Random();

    public void execute(EntityDeathEvent e) {
        EntityType type = e.getEntityType();
        if (!MobHeadUtils.hasHead(type) || isSummoned(e.getEntity())) {
            return;
        }

        if (Objects.isNull(e.getDamageSource().getCausingEntity())
                || !(e.getDamageSource().getCausingEntity() instanceof Player attacker)) {
            return;
        }

        // Must be in a survival or SMP world
        String worldName = e.getEntity().getWorld().getName();
        if (!worldName.startsWith("world") && !AranarthUtils.isSmpWorld(worldName)) {
            return;
        }

        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        boolean hasBeheading = AranarthUtils.hasEssence(weapon, "essence_beheading");

        int threshold;
        int range;
        if (type == EntityType.WITHER_SKELETON) {
            // Wither skeleton skulls are already rare in vanilla - keep Beheading rates lower
            if (!hasBeheading) {
                threshold = 1;
                range = 200; // 0.5%
            } else {
                int level = AranarthUtils.getEssenceLevel(weapon);
                if (level == 1) {
                    threshold = 1;
                    range = 20; // 5%
                } else if (level == 2) {
                    threshold = 1;
                    range = 10; // 10%
                } else if (level == 3) {
                    threshold = 1;
                    range = 5; // 20%
                } else {
                    return;
                }
            }
        } else {
            if (!hasBeheading) {
                threshold = 1;
                range = 200; // 0.5%
            } else {
                int level = AranarthUtils.getEssenceLevel(weapon);
                if (level == 1) {
                    threshold = 1;
                    range = 10; // 10%
                } else if (level == 2) {
                    threshold = 1;
                    range = 5; // 20%
                } else if (level == 3) {
                    threshold = 3;
                    range = 10; // 30%
                } else {
                    return;
                }
            }
        }

        int roll = RANDOM.nextInt(range) + 1;
        if (roll > threshold) {
            return;
        }

        ItemStack head = MobHeadUtils.createHead(type);
        if (Objects.nonNull(head)) {
            e.getDrops().add(head);
            QuestUtils.progress(attacker, QuestTrigger.MOB_HEAD, type.name(), 1);
        }
    }

    /**
     * Provides whether the mob is a mount, a Dominion defender or the dragon of the Roku form. Their heads can be sold,
     * so killing them over and over must never drop any.
     */
    private boolean isSummoned(LivingEntity entity) {
        PersistentDataContainer container = entity.getPersistentDataContainer();
        return container.has(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)
                || container.has(CustomKeys.FANG_OWNER, PersistentDataType.STRING)
                || DefenderUtils.isDefender(entity.getUniqueId());
    }
}
