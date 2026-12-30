package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.CustomMobType;
import com.aearost.aranarthcore.enums.DartFrogColor;
import com.aearost.aranarthcore.objects.CustomKeys;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the Dart Frogs: their colors and the poison on their skin.
 */
public class DartFrogUtils {

    private static final int POISON_DURATION = 60; // ticks
    /** How close a player has to be to touch a frog, as mobs and players push each other apart. */
    private static final double TOUCH_DISTANCE = 0.15;
    /** Bending hits look like punches to the server, so anything from further than an arm's length is not a touch. */
    private static final double REACH_LEEWAY = 1;

    /**
     * Checks whether the server knows the Dart Frog colors, which it only does once it restarted with the datapack.
     *
     * @return True if Dart Frogs can be spawned.
     */
    public static boolean isAvailable() {
        for (DartFrogColor color : DartFrogColor.values()) {
            if (Objects.isNull(getVariant(color.getVariantName()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Gives a frog a random Dart Frog color, and remembers it in case the server ever forgets the variant.
     *
     * @param frog The frog.
     */
    public static void applyRandomColor(Frog frog) {
        DartFrogColor[] colors = DartFrogColor.values();
        DartFrogColor color = colors[ThreadLocalRandom.current().nextInt(colors.length)];
        frog.getPersistentDataContainer().set(CustomKeys.DART_FROG_COLOR, PersistentDataType.STRING, color.name());
        applyColor(frog, color);
    }

    /**
     * Gives a Dart Frog its color back. The game turns it into a regular frog for good if it was ever loaded while the
     * datapack was missing.
     *
     * @param frog The frog.
     */
    public static void restoreColor(Frog frog) {
        String colorName = frog.getPersistentDataContainer().get(CustomKeys.DART_FROG_COLOR, PersistentDataType.STRING);
        for (DartFrogColor color : DartFrogColor.values()) {
            if (color.name().equals(colorName)) {
                applyColor(frog, color);
                return;
            }
        }
    }

    /**
     * Poisons every player who touches a Dart Frog.
     *
     * @param frog The frog.
     */
    public static void poisonTouchingPlayers(Frog frog) {
        BoundingBox box = frog.getBoundingBox().expand(TOUCH_DISTANCE);
        for (Player player : frog.getTrackedBy()) {
            if (player.getBoundingBox().overlaps(box)) {
                poison(player);
            }
        }
    }

    /**
     * Poisons a player who hits a Dart Frog up close. Arrows and bending from a distance are safe.
     *
     * @param e The event, already known to go through.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Frog frog) || !(e.getDamager() instanceof Player player)
                || e.getDamageSource().getDamageType() != DamageType.PLAYER_ATTACK
                || CustomMobUtils.getType(frog) != CustomMobType.DART_FROG) {
            return;
        }

        AttributeInstance reach = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double maxDistance = (Objects.isNull(reach) ? 3 : reach.getValue()) + REACH_LEEWAY;
        if (player.getEyeLocation().distanceSquared(frog.getLocation()) <= maxDistance * maxDistance) {
            poison(player);
        }
    }

    private static void poison(Player player) {
        boolean isVulnerable = player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
        // A running poison is left alone, as restarting it over and over would keep it from ever dealing damage
        if (!isVulnerable || player.hasPotionEffect(PotionEffectType.POISON) || SmpVisitorUtils.isVisitor(player)) {
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.POISON, POISON_DURATION, 0));
    }

    private static void applyColor(Frog frog, DartFrogColor color) {
        Frog.Variant variant = getVariant(color.getVariantName());
        if (Objects.nonNull(variant)) {
            frog.setVariant(variant);
        }
    }

    /**
     * Provides a frog variant of the server datapack.
     *
     * @param variantName The name of the variant.
     * @return The variant, or null if the server does not know it until it restarts.
     */
    public static Frog.Variant getVariant(String variantName) {
        NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), variantName);
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.FROG_VARIANT).get(key);
    }
}
