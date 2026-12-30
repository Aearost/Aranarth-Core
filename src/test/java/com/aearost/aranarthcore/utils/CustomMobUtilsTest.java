package com.aearost.aranarthcore.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks that custom mobs, which have no name of their own, are still named in death messages.
 */
class CustomMobUtilsTest {

    private static final String ZOMBIE_KEY = "entity.minecraft.zombie";

    /**
     * Checks that the custom name replaces that of the vanilla mob and the health bar of mcMMO, but not one from a player.
     */
    @Test
    void killerIsNamed() {
        assertEquals("Hulking Zombie", getKillerName(Component.translatable(ZOMBIE_KEY)));
        assertEquals("Hulking Zombie", getKillerName(Component.text("\u2764\u2764\u2764")));
        assertEquals("Hulking Zombie", getKillerName(Component.text("\u00A74\u2764\u00A78\u2764")));
        assertEquals("Bob", getKillerName(Component.text("Bob")));
    }

    private static String getKillerName(Component killer) {
        TranslatableComponent message = Component.translatable("death.attack.mob", Component.text("Steve"), killer);
        TranslatableComponent named = (TranslatableComponent) CustomMobUtils.nameKiller(message, ZOMBIE_KEY, "Hulking Zombie");
        assertEquals("Steve", PlainTextComponentSerializer.plainText().serialize(named.arguments().getFirst().asComponent()));
        return PlainTextComponentSerializer.plainText().serialize(named.arguments().getLast().asComponent());
    }
}
