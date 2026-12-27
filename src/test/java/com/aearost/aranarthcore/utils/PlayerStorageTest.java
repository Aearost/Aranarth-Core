package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests that no failure while loading players can lead to their stored data being replaced or lost.
 */
class PlayerStorageTest extends PersistenceTestSupport {

    private static final String FILE = "aranarth_players.txt";
    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID THIRD = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private static String damagedRow(UUID uuid) {
        return playerRow(uuid, "not a number");
    }

    @Test
    void theFileIsTheSameAfterLoadingAndSaving() throws Exception {
        write(FILE, "#header", playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0"));

        PersistenceUtils.loadAranarthPlayers();
        DataSafetyUtils.finishLoading();
        PersistenceUtils.saveAranarthPlayers();

        assertEquals(Set.of(playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0")), Set.copyOf(readRows(FILE)));
    }

    @Test
    void oneDamagedFileRowIsKeptExactlyAsItWas() throws Exception {
        write(FILE, playerRow(FIRST, "1.0"), damagedRow(SECOND));

        PersistenceUtils.loadAranarthPlayers();
        DataSafetyUtils.finishLoading();
        PersistenceUtils.saveAranarthPlayers();

        assertEquals(Set.of(playerRow(FIRST, "1.0"), damagedRow(SECOND)), Set.copyOf(readRows(FILE)));
        assertFalse(PersistenceUtils.isPlayerDataReadable(SECOND));
    }

    @Test
    void aBrokenFormatStopsTheStartupAndLeavesTheFileAlone() throws Exception {
        write(FILE, damagedRow(FIRST), damagedRow(SECOND), damagedRow(THIRD));

        PersistenceUtils.loadAranarthPlayers();
        assertThrows(IllegalStateException.class, DataSafetyUtils::finishLoading);
        AranarthUtils.addPlayer(UUID.randomUUID(), new AranarthPlayer("Newcomer"));
        PersistenceUtils.saveAranarthPlayers();

        assertEquals(List.of(damagedRow(FIRST), damagedRow(SECOND), damagedRow(THIRD)), readRows(FILE));
    }

    @Test
    void nothingIsSavedWhenTheStartupNeverFinished() throws Exception {
        write(FILE, playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0"));
        AranarthUtils.addPlayer(FIRST, new AranarthPlayer("Tester"));

        PersistenceUtils.saveAranarthPlayers();

        assertEquals(List.of(playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0")), readRows(FILE));
    }

    @Test
    void aPlayerWhoseNewRowIsUnsafeKeepsTheStoredOne() throws Exception {
        write(FILE, playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0"));
        PersistenceUtils.loadAranarthPlayers();
        DataSafetyUtils.finishLoading();
        AranarthUtils.getLoadedPlayer(FIRST).setSurvivalEnderChest("ZW5k|ZXI=");
        AranarthUtils.getLoadedPlayer(SECOND).setBalance(3.0);

        PersistenceUtils.saveAranarthPlayers();

        assertEquals(Set.of(playerRow(FIRST, "1.0"), playerRow(SECOND, "3.0")), Set.copyOf(readRows(FILE)));
    }

    @Test
    void losingPlayersKeepsACopyOfTheFile() throws Exception {
        write(FILE, playerRow(FIRST, "1.0"), playerRow(SECOND, "2.0"));
        PersistenceUtils.loadAranarthPlayers();
        DataSafetyUtils.finishLoading();
        AranarthUtils.getAranarthPlayers().remove(SECOND);

        PersistenceUtils.saveAranarthPlayers();

        File[] copies = dataFolder.toFile().listFiles((folder, name) -> name.endsWith(".bak"));
        assertNotNull(copies);
        assertEquals(1, copies.length);
        assertTrue(Files.readString(copies[0].toPath()).contains(playerRow(SECOND, "2.0")));
    }

    @Test
    void aDamagedDatabaseRowIsNeverReplacedByTheOlderFile() throws Exception {
        DatabaseManager database = connectFakeDatabase();
        when(database.loadAllAranarthPlayersRaw()).thenReturn(Map.of(FIRST, playerRow(FIRST, "1.0"), SECOND, damagedRow(SECOND)));
        write(FILE, playerRow(SECOND, "0.5"));

        PersistenceUtils.loadAranarthPlayersFromDatabase();

        verify(database, never()).saveAranarthPlayerRaw(eq(SECOND), any(), any());
        assertNotNull(AranarthUtils.getLoadedPlayer(FIRST));
        assertNull(AranarthUtils.getLoadedPlayer(SECOND));
        assertTrue(DataSafetyUtils.isPlayerHeld(SECOND));
        try (var copies = Files.list(dataFolder.resolve(DataSafetyUtils.UNREADABLE_DATA_FOLDER))) {
            assertEquals(damagedRow(SECOND), Files.readString(copies.findFirst().orElseThrow()));
        }
    }

    @Test
    void aFailedQueryStopsTheStartup() throws Exception {
        DatabaseManager database = connectFakeDatabase();
        HikariDataSource source = mock(HikariDataSource.class);
        when(source.getConnection()).thenThrow(new SQLException("Connection lost"));
        setField(DatabaseManager.class, database, "dataSource", source);
        when(database.loadAllAranarthPlayersRaw()).thenCallRealMethod();

        assertTrue(database.loadAllAranarthPlayersRaw().isEmpty());
        assertThrows(IllegalStateException.class, DataSafetyUtils::finishLoading);
        assertFalse(DataSafetyUtils.isSavingAllowed());
    }

    @Test
    void aPlayerIsNotTreatedAsNewWhenTheDatabaseFails() throws Exception {
        DatabaseManager database = connectFakeDatabase();
        when(database.findAranarthPlayerRaw(FIRST)).thenThrow(new SQLException("Connection lost"));

        assertFalse(PersistenceUtils.isPlayerDataReadable(FIRST));
        assertFalse(PersistenceUtils.loadJoiningPlayer(FIRST));
        assertTrue(DataSafetyUtils.isPlayerHeld(FIRST));
    }

    @Test
    void aHeldPlayerCanJoinOnceTheirRowIsFixed() throws Exception {
        DatabaseManager database = connectFakeDatabase();
        when(database.findAranarthPlayerRaw(FIRST)).thenReturn(damagedRow(FIRST));
        assertFalse(PersistenceUtils.loadJoiningPlayer(FIRST));

        when(database.findAranarthPlayerRaw(FIRST)).thenReturn(playerRow(FIRST, "9.0"));

        assertTrue(PersistenceUtils.isPlayerDataReadable(FIRST));
        assertTrue(PersistenceUtils.loadJoiningPlayer(FIRST));
        assertFalse(DataSafetyUtils.isPlayerHeld(FIRST));
        assertEquals(9.0, AranarthUtils.getLoadedPlayer(FIRST).getBalance());
    }

    @Test
    void aTrulyNewPlayerMayJoin() throws Exception {
        connectFakeDatabase();

        assertTrue(PersistenceUtils.isPlayerDataReadable(FIRST));
        assertTrue(PersistenceUtils.loadJoiningPlayer(FIRST));
        assertNull(AranarthUtils.getLoadedPlayer(FIRST));
    }

    @Test
    void theDatabaseOnlyAcceptsSafeRows() throws Exception {
        DatabaseManager database = realMethodsOf(DatabaseManager.class);
        HikariDataSource source = mock(HikariDataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        setField(DatabaseManager.class, database, "dataSource", source);

        database.saveAranarthPlayerRaw(FIRST, "Tester", damagedRow(FIRST));
        database.saveAranarthPlayerRaw(FIRST, "Tester", playerRow(SECOND, "1.0"));
        DataSafetyUtils.holdPlayer(FIRST, damagedRow(FIRST));
        database.saveAranarthPlayerRaw(FIRST, "Tester", playerRow(FIRST, "1.0"));
        verify(statement, never()).executeUpdate();

        DataSafetyUtils.releasePlayer(FIRST);
        database.saveAranarthPlayerRaw(FIRST, "Tester", playerRow(FIRST, "1.0"));
        verify(statement).executeUpdate();
    }
}
