package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Provides a fake server, plugin and plugin folder so that saving and loading can be tested without Minecraft.
 */
abstract class PersistenceTestSupport {

    @TempDir
    Path serverFolder;
    Path dataFolder;
    Server server;
    private String originalFolder;

    @BeforeEach
    void startFakeServer() throws Exception {
        originalFolder = System.getProperty("user.dir");
        System.setProperty("user.dir", serverFolder.toString());
        dataFolder = Files.createDirectories(serverFolder.resolve("plugins").resolve("AranarthCore"));

        server = mock(Server.class);
        when(server.getOfflinePlayer(any(UUID.class))).thenAnswer(call -> {
            OfflinePlayer player = mock(OfflinePlayer.class);
            when(player.getName()).thenReturn("Tester");
            return player;
        });
        setStatic(Bukkit.class, "server", server);

        AranarthCore plugin = mock(AranarthCore.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("AranarthCoreTest"));
        when(plugin.getName()).thenReturn("AranarthCore");
        when(plugin.namespace()).thenReturn("aranarthcore");
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        setStatic(AranarthCore.class, "plugin", plugin);

        AranarthUtils.getAranarthPlayers().clear();
        DataSafetyUtils.beginLoading();
    }

    @AfterEach
    void stopFakeServer() throws Exception {
        System.setProperty("user.dir", originalFolder);
        AranarthUtils.getAranarthPlayers().clear();
        setStatic(DatabaseManager.class, "instance", null);
    }

    /**
     * Connects a fake database whose methods all do nothing until a test says otherwise.
     */
    DatabaseManager connectFakeDatabase() throws Exception {
        DatabaseManager database = mock(DatabaseManager.class);
        setField(DatabaseManager.class, database, "dataSource", mock(HikariDataSource.class));
        setStatic(DatabaseManager.class, "instance", database);
        return database;
    }

    static void setStatic(Class<?> type, String name, Object value) throws Exception {
        setField(type, null, name, value);
    }

    static void setField(Class<?> type, Object target, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    void write(String fileName, String... lines) throws IOException {
        Files.write(dataFolder.resolve(fileName), List.of(lines));
    }

    /**
     * Reads the rows of a data file, leaving out its header.
     */
    List<String> readRows(String fileName) throws IOException {
        return Files.readAllLines(dataFolder.resolve(fileName)).stream().filter(row -> !row.startsWith("#")).toList();
    }

    /**
     * Builds a valid player row that has a value in every field that does not need a real item.
     */
    static String playerRow(UUID uuid, String balance) {
        return uuid + "|&aNick|c3Vydml2YWw=|YXJlbmE=|Y3JlYXRpdmU=||||-1|" + balance + "|5|2|1|3"
                + "|Base*world*1.5*64.0*-2.5*90.0*10.0*OAK_LOG***Smp Home*smp:world*7.0*70.0*7.0*0.0*0.0*BARRIER"
                + "|none|80|" + PersistenceUtils.serializePerks(null) + "|1700000000000|1|12|1|3/14/2025|1800000000000|ZW5kZXI="
                + "|17.5|15|3.5|42|0.25|1|1900000000000|1|minecraft:speed,200,1,0,1,1|0.5|1.5|N";
    }

    static <T> T realMethodsOf(Class<T> type) {
        return mock(type, Mockito.CALLS_REAL_METHODS);
    }
}
