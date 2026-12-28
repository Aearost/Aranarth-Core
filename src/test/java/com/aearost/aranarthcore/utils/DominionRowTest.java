package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.objects.Dominion;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests that dominion rows survive being saved and loaded, and that damaged ones are refused.
 */
class DominionRowTest extends PersistenceTestSupport {

    private static final String LEADER = "00000000-0000-0000-0000-00000000000a";
    private static final String MEMBER = "00000000-0000-0000-0000-00000000000b";
    private static final String ALLY = "00000000-0000-0000-0000-00000000000c";
    private static final String ROW = "00000000-0000-0000-0000-000000000001|&aHaven|" + LEADER + "|" + LEADER + "***" + MEMBER + "|" + ALLY
            + "|||world|1,2***-3,4|10.5|64.0|-20.5|90.0|0.0|Zm9vZA==|7|" + ALLY + "|5000.25|" + LEADER + ":LEADER***" + MEMBER + ":CITIZEN"
            + "|1|0|0|0|0|0|0|0|0|4|2|100|20|350|0|0|world=20|1|||#AABBCC|0|1.5000,0.2500||3|";

    @BeforeEach
    void createWorld() {
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(world.getChunkAt(anyInt(), anyInt())).thenAnswer(call -> {
            Chunk chunk = mock(Chunk.class);
            when(chunk.getX()).thenReturn(call.getArgument(0));
            when(chunk.getZ()).thenReturn(call.getArgument(1));
            when(chunk.getWorld()).thenReturn(world);
            return chunk;
        });
        when(server.getWorld("world")).thenReturn(world);
    }

    private static Dominion parse(String row) throws Exception {
        try (MockedStatic<ItemUtils> items = Mockito.mockStatic(ItemUtils.class)) {
            items.when(() -> ItemUtils.itemStackArrayFromBase64(any())).thenReturn(new ItemStack[54]);
            return PersistenceUtils.parseDominionRow(row, true);
        }
    }

    private static String build(Dominion dominion) {
        try (MockedStatic<ItemUtils> items = Mockito.mockStatic(ItemUtils.class)) {
            items.when(() -> ItemUtils.itemStackArrayToBase64(any())).thenReturn("Zm9vZA==");
            return PersistenceUtils.buildDominionRow(dominion);
        }
    }

    @Test
    void savingALoadedRowChangesNothing() throws Exception {
        String saved = build(parse(ROW));

        // The member ranks are unordered, so they are compared after a second pass
        assertEquals(ROW.length(), saved.length());
        assertEquals(saved, build(parse(saved)));
        assertEquals(5000.25, parse(saved).getBalance());
        assertEquals(2, parse(saved).getChunks().size());
        assertEquals(2, parse(saved).getMembers().size());
        assertEquals("#AABBCC", parse(saved).getMapColor());
    }

    @Test
    void theLanguageOfTheServerDoesNotChangeTheRow() throws Exception {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals(2, parse(build(parse(ROW))).getClaimFoodYields().size());
        } finally {
            Locale.setDefault(original);
        }
    }

    @ParameterizedTest
    @CsvSource({"0,x", "2,nobody", "8,1;2", "9,far", "15,lots", "17,rich", "28,few", "29,top"})
    void damagedRowsAreRefused(int field, String value) {
        String[] fields = ROW.split("\\|", -1);
        fields[field] = value;

        assertThrows(Exception.class, () -> parse(String.join("|", fields)));
    }

    @Test
    void aDamagedFileRowStopsTheStartup() throws Exception {
        write("dominions.txt", ROW.replace("5000.25", "rich"));

        PersistenceUtils.loadDominions();

        assertThrows(IllegalStateException.class, DataSafetyUtils::finishLoading);
    }
}
