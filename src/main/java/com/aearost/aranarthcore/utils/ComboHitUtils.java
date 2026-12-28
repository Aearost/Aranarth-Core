package com.aearost.aranarthcore.utils;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.util.ComboManager;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.util.ClickType;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Provides the combo steps of left-clicks that hit an entity. PK only records a left-click from its interact event, which
 * the server does not fire when the click lands on an entity within reach, so those clicks would not count towards combos.
 */
public class ComboHitUtils {

    /** Stands in for the ability name of a step that PK must not match while it records the same click again. */
    private static final String HIDDEN_ABILITY_NAME = "";

    /** Player UUID - the last hit that was recorded as a combo step. */
    private static final Map<UUID, RecordedHit> recordedHits = new HashMap<>();

    /**
     * Records a left-click on a living entity as a combo step, starting the combo if the step completes one.
     *
     * @param e The event.
     */
    public static void recordHit(PrePlayerAttackEntityEvent e) {
        Player player = e.getPlayer();
        if (!(e.getAttacked() instanceof LivingEntity) || BendingPlayer.isWorldDisabled(player.getWorld())) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.canCurrentlyBendWithWeapons()) {
            return;
        }

        ComboManager.addComboAbility(player, ClickType.LEFT_CLICK_ENTITY);
        AbilityInformation step = getLastStep(player);
        if (Objects.isNull(step)) {
            return;
        }
        recordedHits.put(player.getUniqueId(), new RecordedHit(step, step.getAbilityName(), Bukkit.getCurrentTick()));
        ComboAliasUtils.applyAliases(player);
    }

    /**
     * Hides the step of a hit from PK while PK handles the interact event of the same click. The server still fires that
     * event when its own ray trace misses the entity, such as with a moving target, and counting the click twice could
     * complete a combo too early.
     *
     * @param e The event.
     */
    public static void hideRecordedHit(PlayerInteractEvent e) {
        RecordedHit hit = getHitOfClick(e);
        if (Objects.nonNull(hit)) {
            hit.step().setAbilityName(HIDDEN_ABILITY_NAME);
        }
    }

    /**
     * Removes the second step that PK recorded for a click that was already recorded as a hit, and restores the hit's step.
     *
     * @param e The event.
     */
    public static void restoreRecordedHit(PlayerInteractEvent e) {
        RecordedHit hit = getHitOfClick(e);
        if (Objects.isNull(hit)) {
            return;
        }

        Player player = e.getPlayer();
        recordedHits.remove(player.getUniqueId());
        if (getLastStep(player) != hit.step()) {
            ComboManager.removeRecentType(player, ClickType.LEFT_CLICK);
        }
        if (getLastStep(player) != hit.step()) {
            ComboManager.removeRecentType(player, ClickType.LEFT_CLICK_ENTITY);
        }
        hit.step().setAbilityName(hit.abilityName());
        ComboAliasUtils.applyAliases(player);
    }

    /**
     * Forgets the last recorded hit of a player.
     *
     * @param uuid The player's UUID.
     */
    public static void clear(UUID uuid) {
        recordedHits.remove(uuid);
    }

    /**
     * Provides the recorded hit that a left-click belongs to. A hit is handled before its swing, in the same tick.
     */
    private static RecordedHit getHitOfClick(PlayerInteractEvent e) {
        boolean isLeftClick = e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK;
        if (!isLeftClick || e.getHand() != EquipmentSlot.HAND) {
            return null;
        }
        RecordedHit hit = recordedHits.get(e.getPlayer().getUniqueId());
        return Objects.nonNull(hit) && hit.tick() == Bukkit.getCurrentTick() ? hit : null;
    }

    private static AbilityInformation getLastStep(Player player) {
        List<AbilityInformation> steps = ComboManager.getRecentlyUsedAbilities(player, 1);
        return steps.isEmpty() ? null : steps.getLast();
    }

    /**
     * Represents a hit that was recorded as a combo step.
     *
     * @param step The step that PK keeps.
     * @param abilityName The ability name of the step.
     * @param tick The server tick of the hit.
     */
    private record RecordedHit(AbilityInformation step, String abilityName, int tick) {
    }
}
