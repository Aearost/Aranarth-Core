package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.Pronouns;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Perk;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;

/**
 * Tests that player rows survive being saved and loaded, and that damaged ones are refused.
 */
class PlayerRowTest extends PersistenceTestSupport {

    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void savingALoadedRowChangesNothing() throws Exception {
        String row = playerRow(PLAYER, "1234.56");

        assertEquals(row, PersistenceUtils.buildAranarthPlayerRow(PLAYER, PersistenceUtils.parseAranarthPlayer(row, "")));
    }

    @Test
    void everyFieldLoadsIntoTheRightPlace() throws Exception {
        AranarthPlayer player = PersistenceUtils.parseAranarthPlayer(playerRow(PLAYER, "1234.56"), "");

        assertEquals("&aNick", player.getNickname());
        assertEquals("c3Vydml2YWw=", player.getSurvivalInventory());
        assertEquals("YXJlbmE=", player.getArenaInventory());
        assertEquals("Y3JlYXRpdmU=", player.getCreativeInventory());
        assertEquals(1234.56, player.getBalance());
        assertEquals(1234.56, player.getBalanceSnapshot());
        assertEquals(5, player.getRank());
        assertEquals(2, player.getSaintRank());
        assertEquals(1, player.getCouncilRank());
        assertEquals(3, player.getArchitectRank());
        assertEquals(2, player.getHomes().size());
        assertEquals("smp:world", player.getHomes().get(1).getWorldName());
        assertEquals(Material.OAK_LOG, player.getHomes().getFirst().getIcon());
        assertEquals("none", player.getMuteEndDate());
        assertEquals("ZW5kZXI=", player.getSurvivalEnderChest());
        assertEquals(17.5, player.getSurvivalHealth());
        assertEquals(42, player.getSurvivalExpLevel());
        assertTrue(player.isBarbarian());
        assertEquals(1, player.getPermanentSaintRank());
        assertEquals("minecraft:speed,200,1,0,1,1", player.getSurvivalEffects());
        assertEquals(1.5, player.getLifeRipGain());
        assertEquals(Pronouns.NEUTRAL, player.getPronouns());
    }

    @Test
    void aNewPlayerCanBeSavedAndLoaded() throws Exception {
        String row = PersistenceUtils.buildAranarthPlayerRow(PLAYER, new AranarthPlayer("Tester"));

        assertNull(PlayerRowUtils.findProblem(PLAYER, row));
        assertEquals(row, PersistenceUtils.buildAranarthPlayerRow(PLAYER, PersistenceUtils.parseAranarthPlayer(row, "")));
    }

    @Test
    void storedItemsKeepTheirPlaceAndAmount() throws Exception {
        ItemStack item = Mockito.mock(ItemStack.class);
        try (MockedStatic<ItemUtils> items = Mockito.mockStatic(ItemUtils.class)) {
            items.when(() -> ItemUtils.itemStackArrayToBase64(any())).thenReturn("aXRlbQ==");
            items.when(() -> ItemUtils.itemStackArrayFromBase64("aXRlbQ==")).thenReturn(new ItemStack[]{item});
            AranarthPlayer player = new AranarthPlayer("Tester");
            player.setPotions(new HashMap<>(Map.of(item, 250)));
            player.setArrows(new LinkedList<>(List.of(item)));
            player.setBlacklist(new LinkedList<>(List.of(item)));

            AranarthPlayer loaded = PersistenceUtils.parseAranarthPlayer(PersistenceUtils.buildAranarthPlayerRow(PLAYER, player), "");

            assertEquals(250, loaded.getPotions().get(item));
            assertEquals(List.of(item), loaded.getArrows());
            assertEquals(List.of(item), loaded.getBlacklist());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {16, 20, 24, 30, 36})
    void olderAndShorterRowsStillLoad(int fieldCount) throws Exception {
        String[] fields = playerRow(PLAYER, "77.0").split("\\|", -1);
        // Older rows end with the pronouns wherever the row stopped at the time
        String row = String.join("|", Arrays.copyOf(fields, fieldCount - 1)) + "|N";

        AranarthPlayer player = PersistenceUtils.parseAranarthPlayer(row, "");

        assertEquals(77.0, player.getBalance());
        assertEquals("c3Vydml2YWw=", player.getSurvivalInventory());
    }

    @ParameterizedTest
    @CsvSource({"0,not-a-uuid", "8,x", "9,abc", "10,", "12,1.5", "16,many", "17,1*x", "18,soon", "23,never", "25,full", "28,ten", "35,?"})
    void aDamagedFieldNeverReplacesThePlayerInMemory(int field, String value) {
        AranarthPlayer existing = new AranarthPlayer("Tester");
        AranarthUtils.addPlayer(PLAYER, existing);
        String[] fields = playerRow(PLAYER, "10.0").split("\\|", -1);
        fields[field] = value == null ? "" : value;
        String row = String.join("|", fields);

        assertThrows(Exception.class, () -> PersistenceUtils.parseAndAddAranarthPlayer(row));
        assertSame(existing, AranarthUtils.getLoadedPlayer(PLAYER));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, row));
    }

    @Test
    void aRowWithAnExtraSeparatorIsRefused() {
        String row = playerRow(PLAYER, "10.0").replace("&aNick", "Ni|ck");

        assertThrows(Exception.class, () -> PersistenceUtils.parseAranarthPlayer(row, ""));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, row));
    }

    @Test
    void unsafeRowsAreNeverStored() {
        String row = playerRow(PLAYER, "10.0");

        assertNull(PlayerRowUtils.findProblem(PLAYER, row));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, null));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, ""));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, row + "\n" + row));
        assertNotNull(PlayerRowUtils.findProblem(UUID.randomUUID(), row));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, playerRow(PLAYER, "NaN")));
        assertNotNull(PlayerRowUtils.findProblem(PLAYER, row.substring(0, row.length() / 2)));
    }

    @Test
    void perksKeepTheirValues() {
        HashMap<Perk, Integer> perks = new HashMap<>();
        for (Perk perk : Perk.values()) {
            perks.put(perk, perk.ordinal() % 3);
        }

        assertEquals(perks, PersistenceUtils.deserializePerks(PersistenceUtils.serializePerks(perks)));
    }
}
