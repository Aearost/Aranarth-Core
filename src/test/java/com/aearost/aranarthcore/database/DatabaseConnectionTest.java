package com.aearost.aranarthcore.database;

import com.aearost.aranarthcore.AranarthCore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests that a slow MySQL is waited for, and that an unreachable one stops the startup.
 */
class DatabaseConnectionTest {

    @BeforeEach
    void createFakePlugin() throws Exception {
        AranarthCore plugin = mock(AranarthCore.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("AranarthCoreTest"));
        Field field = AranarthCore.class.getDeclaredField("plugin");
        field.setAccessible(true);
        field.set(null, plugin);
    }

    @Test
    void aSlowDatabaseIsWaitedFor() {
        DatabaseManager connected = mock(DatabaseManager.class);
        AtomicInteger attempts = new AtomicInteger();

        DatabaseManager result = DatabaseManager.connectWithRetry(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new RuntimeException("Connection refused");
            }
            return connected;
        }, 5000L, 1L);

        assertSame(connected, result);
        assertEquals(3, attempts.get());
    }

    @Test
    void anUnreachableDatabaseStopsTheStartup() {
        AtomicInteger attempts = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> DatabaseManager.connectWithRetry(() -> {
            attempts.incrementAndGet();
            throw new RuntimeException("Connection refused");
        }, 200L, 20L));

        assertTrue(attempts.get() > 1);
        assertFalse(DatabaseManager.isActive());
    }
}
