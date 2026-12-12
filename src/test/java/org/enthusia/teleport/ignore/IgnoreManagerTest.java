package org.enthusia.teleport.ignore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import org.enthusia.teleport.EnthusiaTeleportPlugin;
import org.enthusia.teleport.debug.PerformanceMonitor;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IgnoreManagerTest {
    private static final UUID RECEIVER = new UUID(0L, 1L);
    private static final UUID SENDER = new UUID(0L, 2L);
    private static final UUID OTHER_RECEIVER = new UUID(0L, 3L);
    private static final UUID OTHER_SENDER = new UUID(0L, 4L);

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void failedPreflushPreservesPendingChangeUntilRetry(boolean desired, @TempDir Path data) throws IOException {
        EnthusiaTeleportPlugin plugin = mock(EnthusiaTeleportPlugin.class);
        PerformanceMonitor monitor = new PerformanceMonitor(plugin);
        when(plugin.getDataFolder()).thenReturn(data.toFile());
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(plugin.getPerformanceMonitor()).thenReturn(monitor);

        IgnoreManager manager = new IgnoreManager(plugin);
        manager.setIgnoring(OTHER_RECEIVER, OTHER_SENDER, true);
        manager.setIgnoring(RECEIVER, SENDER, !desired);

        // Fail both the immediate write and reloadPlugin's preflush without touching the saved file.
        Path obstruction = Files.createDirectory(data.resolve("ignore.yml.tmp"));
        manager.setIgnoring(RECEIVER, SENDER, desired);
        manager.flushBlocking();
        assertEquals(2L, monitor.get("yaml.ignore.failed"));
        assertState(new IgnoreManager(plugin), !desired);
        manager.reload();
        assertState(manager, desired);

        Files.delete(obstruction);
        manager.flushIfDirtyAsync();
        IgnoreManager fromDisk = new IgnoreManager(plugin);
        assertState(fromDisk, desired);

        // A clean reload must still accept subsequent changes from disk.
        fromDisk.setIgnoring(RECEIVER, SENDER, !desired);
        manager.reload();
        assertState(manager, !desired);
    }

    private static void assertState(IgnoreManager manager, boolean expected) {
        assertEquals(expected, manager.isIgnoring(RECEIVER, SENDER));
        assertTrue(manager.isIgnoring(OTHER_RECEIVER, OTHER_SENDER));
    }
}
