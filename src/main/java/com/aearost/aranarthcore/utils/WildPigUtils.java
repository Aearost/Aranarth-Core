package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Pig;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Provides what the custom animals that are a pig underneath have in common: hiding the pig under their body and refusing a saddle.
 */
public class WildPigUtils {

    /**
     * Hides a pig under its body with a see-through skin. The server only knows that skin once it restarted with the
     * datapack, so the pig is made invisible until then.
     *
     * @param pig The pig.
     * @param variantName The name of the pig variant with the see-through skin.
     */
    public static void hide(Pig pig, String variantName) {
        Pig.Variant variant = getVariant(variantName);
        if (Objects.nonNull(variant)) {
            pig.setVariant(variant);
        }
        pig.setInvisible(Objects.isNull(variant));
    }

    /**
     * Makes a pig without a body look like a regular one.
     *
     * @param pig The pig.
     * @param variantName The name of the pig variant with the see-through skin.
     */
    public static void show(Pig pig, String variantName) {
        pig.setInvisible(false);
        if (pig.getVariant().equals(getVariant(variantName))) {
            pig.setVariant(Pig.Variant.WARM);
        }
    }

    private static Pig.Variant getVariant(String variantName) {
        NamespacedKey key = new NamespacedKey(AranarthCore.getInstance(), variantName);
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PIG_VARIANT).get(key);
    }

    /**
     * Drops a saddle that a dispenser put on the animal.
     *
     * @param pig The pig.
     */
    public static void dropSaddle(Pig pig) {
        if (pig.hasSaddle()) {
            pig.setSaddle(false);
            pig.getWorld().dropItemNaturally(pig.getLocation(), new ItemStack(Material.SADDLE));
        }
    }
}
