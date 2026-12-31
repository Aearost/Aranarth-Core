package com.aearost.aranarthcore.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that custom mobs, which have no name of their own, are still named in death messages, and who can meet the monsters.
 */
class CustomMobUtilsTest {

    private static final String ZOMBIE_KEY = "entity.minecraft.zombie";

    /**
     * Checks that the custom name replaces that of the vanilla mob and the health bar of mcMMO, but not one from a player.
     */
    @Test
    void killerIsNamed() {
        assertEquals("Hulkling", getKillerName(Component.translatable(ZOMBIE_KEY)));
        assertEquals("Hulkling", getKillerName(Component.text("\u2764\u2764\u2764")));
        assertEquals("Hulkling", getKillerName(Component.text("\u00A74\u2764\u00A78\u2764")));
        assertEquals("Bob", getKillerName(Component.text("Bob")));
    }

    /**
     * Checks that monsters wait until a player is an Esquire or in a Dominion of level 2.
     */
    @Test
    void newPlayersMeetNoMonsters() {
        assertFalse(CustomMobUtils.isReadyForMonsters(0, 0));
        assertFalse(CustomMobUtils.isReadyForMonsters(0, 1));
        assertTrue(CustomMobUtils.isReadyForMonsters(0, 2));
        assertTrue(CustomMobUtils.isReadyForMonsters(1, 0));
    }

    private static String getKillerName(Component killer) {
        TranslatableComponent message = Component.translatable("death.attack.mob", Component.text("Steve"), killer);
        TranslatableComponent named = (TranslatableComponent) CustomMobUtils.nameKiller(message, ZOMBIE_KEY, "Hulkling");
        assertEquals("Steve", PlainTextComponentSerializer.plainText().serialize(named.arguments().getFirst().asComponent()));
        return PlainTextComponentSerializer.plainText().serialize(named.arguments().getLast().asComponent());
    }
}
