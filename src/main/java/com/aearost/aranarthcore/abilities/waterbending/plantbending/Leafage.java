package com.aearost.aranarthcore.abilities.waterbending.plantbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.RootDisplayUtils;
import com.aearost.aranarthcore.utils.WoodUtils;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.ability.util.PassiveManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Represents the Leafage plant passive, which catches a plantbender who falls near trees on a cushion of the trees'
 * leaves and roots, so the landing does not hurt them.
 */
public class Leafage extends PlantAbility implements AddonAbility, PassiveAbility {

    /**
     * Creates the passive. It is never started, as landings are caught through {@link #catchLanding}.
     *
     * @param player The player.
     */
    public Leafage(Player player) {
        super(player);
    }

    /**
     * Negates the fall damage of a plantbender who lands near enough trees, and shows the leaves and roots of the
     * nearest tree catching them.
     *
     * @param e The event.
     */
    public static void catchLanding(EntityDamageEvent e) {
        // Ender Pearls also deal fall damage, but teleporting is not a landing
        if (!(e.getEntity() instanceof Player player) || e.getCause() != EntityDamageEvent.DamageCause.FALL
                || e.getDamageSource().getDamageType() == DamageType.ENDER_PEARL) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        CoreAbility passive = CoreAbility.getAbility(Leafage.class);
        if (Objects.isNull(bendingPlayer) || !PassiveManager.hasPassive(player, passive) || !bendingPlayer.canUsePassive(passive)) {
            return;
        }

        Location location = player.getLocation();
        List<Block> trunks = AranarthBendingUtils.findTreeTrunks(location, AbilityConfig.getDouble("Leafage.SourceRange"));
        if (trunks.isEmpty() || trunks.size() < AbilityConfig.getInt("Leafage.MinWoodPillars")) {
            return;
        }

        e.setCancelled(true);
        trunks.sort(Comparator.comparingDouble(trunk -> trunk.getLocation().distanceSquared(location)));
        Material leaves = WoodUtils.getLeavesVariant(trunks.getFirst().getType());
        RootDisplayUtils.cushionLanding(location, Objects.nonNull(leaves) ? leaves : Material.OAK_LEAVES,
                AbilityConfig.getLong("Leafage.CushionDuration"));
    }

    @Override
    public void progress() {
    }

    @Override
    public boolean isInstantiable() {
        return false;
    }

    @Override
    public boolean isProgressable() {
        return false;
    }

    @Override
    public boolean isSneakAbility() {
        return false;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return 0;
    }

    @Override
    public Location getLocation() {
        return null;
    }

    @Override
    public String getName() {
        return "Leafage";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "The forest looks after its own. When you fall near trees, their leaves and roots spring up to catch you, "
                + "negating all fall damage.";
    }
}
